package ar.com.cfbc.cantina.server.menu

import ar.com.cfbc.cantina.server.TestDatabase
import ar.com.cfbc.cantina.server.auth.AuthConfig
import ar.com.cfbc.cantina.server.database.loadSampleMenu
import ar.com.cfbc.cantina.server.database.migrate
import ar.com.cfbc.cantina.server.execute
import ar.com.cfbc.cantina.server.module
import assertk.assertFailure
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isTrue
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.get
import io.ktor.http.HttpStatusCode
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.server.testing.testApplication
import kotlin.test.Test

class MenuRoutesTest {
    private val dataSource = TestDatabase.create()

    private fun withMenu(block: suspend (getMenu: suspend () -> MenuDto) -> Unit) =
        testApplication {
            application { module(dataSource, AuthConfig()) }
            val client = jsonClient()
            block { client.get("/menu").also { assertThat(it.status).isEqualTo(HttpStatusCode.OK) }.body() }
        }

    @Test
    fun menuIsPublicAndHasTheSampleStateAndFee() =
        withMenu { getMenu ->
            val menu = getMenu()

            assertThat(menu.isOpen).isTrue()
            assertThat(menu.deliveryFeeCents).isEqualTo(120_000)
        }

    @Test
    fun categoriesAndProductsComeInMenuOrderWithPricesInCents() =
        withMenu { getMenu ->
            val menu = getMenu()

            assertThat(menu.categories.map { it.name }).containsExactly("Platos", "Pizzas", "Para picar", "Bebidas")
            assertThat(menu.categories[0].products.map { it.name })
                .containsExactly("Milanesa napolitana", "Ravioles caseros", "Pollo al limón", "Bife a caballo")
            assertThat(menu.categories.flatMap { it.products }.associate { it.id to it.priceCents })
                .isEqualTo(
                    mapOf(
                        "mila" to 980_000L,
                        "ravioli" to 830_000L,
                        "pollo" to 790_000L,
                        "bife" to 1_050_000L,
                        "pizza" to 750_000L,
                        "nape" to 840_000L,
                        "emp" to 160_000L,
                        "fritas" to 430_000L,
                        "cola" to 350_000L,
                        "agua" to 160_000L,
                    ),
                )
        }

    @Test
    fun productsCarryTheirOptionGroupsWithExtras() =
        withMenu { getMenu ->
            val products = getMenu().categories.flatMap { it.products }.associateBy { it.id }

            val mila = products.getValue("mila")
            assertThat(mila.optionGroups.map { it.name to it.setsPrice })
                .containsExactly("Guarnición" to false, "Tamaño" to true)
            assertThat(mila.optionGroups[0].options.map { it.name to it.extraCents })
                .containsExactly("Papas fritas" to 0L, "Ensalada mixta" to 0L, "Puré de papas" to 50_000L)
            assertThat(mila.optionGroups[1].options.map { it.name to it.extraCents })
                .containsExactly("Individual" to 0L, "Para compartir" to 550_000L)
            assertThat(
                products
                    .getValue("nape")
                    .optionGroups
                    .single()
                    .options
                    .map { it.name to it.extraCents },
            ).containsExactly("Chica · 4 porciones" to 0L, "Grande · 8 porciones" to 320_000L)
            assertThat(products.getValue("agua").optionGroups).isEmpty()
        }

    @Test
    fun aProductHasAtMostOneGroupThatSetsItsPrice() {
        assertFailure { dataSource.execute("UPDATE option_group SET sets_price = true WHERE product_id = 'mila'") }
    }

    @Test
    fun menuReflectsPriceStockAndClosingChangesWhileRunning() =
        withMenu { getMenu ->
            val before = getMenu()
            val productsBefore = before.categories.flatMap { it.products }.associateBy { it.id }
            assertThat(before.isOpen).isTrue()
            assertThat(productsBefore.getValue("mila").priceCents).isEqualTo(980_000)
            assertThat(productsBefore.getValue("cola").inStock).isTrue()

            dataSource.execute("UPDATE product SET price_cents = 1000000 WHERE id = 'mila'")
            dataSource.execute("UPDATE product SET in_stock = false WHERE id = 'cola'")
            dataSource.execute("UPDATE shop SET is_open = false")

            val after = getMenu()
            val products = after.categories.flatMap { it.products }.associateBy { it.id }
            assertThat(after.isOpen).isFalse()
            assertThat(products.getValue("mila").priceCents).isEqualTo(1_000_000)
            assertThat(products.getValue("cola").inStock).isFalse()
            assertThat(products.getValue("agua").inStock).isTrue()
        }

    @Test
    fun databaseCreatedWithSampleAsMigrationV1000KeepsItsMenuAndMigratesAgain() =
        withMenu { getMenu ->
            dataSource.execute("UPDATE product SET price_cents = 1000000 WHERE id = 'mila'")
            dataSource.execute(
                "INSERT INTO flyway_schema_history (installed_rank, version, description, type, script, " +
                    "checksum, installed_by, execution_time, success) " +
                    "SELECT max(installed_rank) + 1, '1000', 'sample menu', 'SQL', 'V1000__sample_menu.sql', 0, " +
                    "'test', 0, true FROM flyway_schema_history",
            )

            dataSource.migrate()
            dataSource.loadSampleMenu()

            val mila = getMenu().categories.flatMap { it.products }.single { it.id == "mila" }
            assertThat(mila.priceCents).isEqualTo(1_000_000)
        }

    @Test
    fun loadingTheSampleMenuTwiceDoesNotDuplicateIt() =
        withMenu { getMenu ->
            dataSource.loadSampleMenu()

            assertThat(getMenu().categories.flatMap { it.products }.size).isEqualTo(10)
        }
}

private fun ApplicationTestBuilder.jsonClient(): HttpClient = createClient { install(ContentNegotiation) { json() } }
