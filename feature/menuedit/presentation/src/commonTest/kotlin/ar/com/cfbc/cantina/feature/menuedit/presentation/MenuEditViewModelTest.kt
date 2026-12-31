package ar.com.cfbc.cantina.feature.menuedit.presentation

import ar.com.cfbc.cantina.core.domain.DataError
import ar.com.cfbc.cantina.core.domain.Money
import ar.com.cfbc.cantina.feature.menuedit.domain.ProductEdit
import ar.com.cfbc.cantina.feature.menuedit.presentation.list.MenuEditAction
import ar.com.cfbc.cantina.feature.menuedit.presentation.list.MenuEditViewModel
import ar.com.cfbc.cantina.feature.menuedit.presentation.product.ProductEditAction
import ar.com.cfbc.cantina.feature.menuedit.presentation.product.ProductEditEvent
import ar.com.cfbc.cantina.feature.menuedit.presentation.product.ProductEditViewModel
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isNotNull
import assertk.assertions.isNull
import assertk.assertions.isTrue
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test

@OptIn(ExperimentalCoroutinesApi::class)
class MenuEditViewModelTest {
    private val dataSource = FakeMenuEditRemoteDataSource()

    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private fun list() = MenuEditViewModel(dataSource).also { it.onAction(MenuEditAction.OnStart) }

    private fun editor() = ProductEditViewModel("agua", dataSource)

    private fun TestScope.collectEvents(viewModel: ProductEditViewModel): List<ProductEditEvent> =
        mutableListOf<ProductEditEvent>().also { events ->
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.events.toList(events) }
        }

    @Test
    fun runningOutOfStockSendsOnlyStockWithTheVersionTheScreenSaw() {
        val viewModel = list()

        viewModel.onAction(MenuEditAction.OnStockChange("agua", inStock = false))

        assertThat(dataSource.edits).containsExactly(Triple("agua", 1L, ProductEdit(inStock = false)))
        assertThat(
            viewModel.state.value.categories
                .single()
                .products
                .single()
                .inStock,
        ).isFalse()
    }

    @Test
    fun aSecondChangeUsesTheVersionTheFirstOneReturned() {
        val viewModel = list()

        viewModel.onAction(MenuEditAction.OnStockChange("agua", inStock = false))
        viewModel.onAction(MenuEditAction.OnStockChange("agua", inStock = true))

        assertThat(dataSource.edits.map { it.second }).containsExactly(1L, 2L)
    }

    @Test
    fun closingTheShopShowsClosedAndKeepsTheNewVersion() {
        val viewModel = list()

        viewModel.onAction(MenuEditAction.OnShopOpenChange(false))
        viewModel.onAction(MenuEditAction.OnShopOpenChange(true))

        assertThat(viewModel.state.value.isOpen).isTrue()
        assertThat(viewModel.state.value.formattedDeliveryFee).isEqualTo("$\u00A01.200")
        assertThat(dataSource.menu.version).isEqualTo(3)
    }

    @Test
    fun comingBackFromEditingTheFeeShowsTheNewOne() {
        val viewModel = list()
        dataSource.menu = dataSource.menu.copy(deliveryFee = Money(150_000), version = 2)

        viewModel.onAction(MenuEditAction.OnStart)

        assertThat(viewModel.state.value.formattedDeliveryFee).isEqualTo("$\u00A01.500")
    }

    @Test
    fun aChangeOnAnOutdatedVersionTellsAboutItAndShowsTheCurrentMenu() {
        val viewModel = list()
        dataSource.changeBehindTheScenes("agua")

        viewModel.onAction(MenuEditAction.OnStockChange("agua", inStock = false))
        assertThat(viewModel.state.value.changeError).isNotNull()

        viewModel.onAction(MenuEditAction.OnStockChange("agua", inStock = false))
        assertThat(dataSource.edits.map { it.second }).containsExactly(1L, 2L)
        assertThat(viewModel.state.value.changeError).isNull()
    }

    @Test
    fun aServerErrorKeepsTheMenuAndShowsTheError() {
        val viewModel = list()
        dataSource.failure = DataError.Network.FORBIDDEN

        viewModel.onAction(MenuEditAction.OnStockChange("agua", inStock = false))

        assertThat(viewModel.state.value.changeError).isNotNull()
        assertThat(viewModel.state.value.categories.size).isEqualTo(1)
    }

    @Test
    fun savingSendsOnlyTheFieldsThatChangedAndPriceInCents() =
        runTest {
            val viewModel = editor()
            viewModel.onAction(ProductEditAction.OnPriceChange("2000"))

            val events = collectEvents(viewModel)
            viewModel.onAction(ProductEditAction.OnSaveClick)
            assertThat(events).containsExactly(ProductEditEvent.Saved)

            assertThat(dataSource.edits).containsExactly(Triple("agua", 1L, ProductEdit(price = Money(200_000))))
        }

    @Test
    fun anInvalidFormIsNotSent() {
        val viewModel = editor()
        viewModel.onAction(ProductEditAction.OnNameChange("  "))
        viewModel.onAction(ProductEditAction.OnPriceChange("0"))

        viewModel.onAction(ProductEditAction.OnSaveClick)

        assertThat(dataSource.edits.size).isEqualTo(0)
        assertThat(viewModel.state.value.nameError).isNotNull()
        assertThat(
            viewModel.state.value.prices
                .single()
                .error,
        ).isNotNull()
    }

    @Test
    fun aPriceWithCentsThatWasNotTouchedIsNotRounded() =
        runTest {
            dataSource.menu =
                dataSource.menu.copy(
                    categories =
                        dataSource.menu.categories.map { category ->
                            category.copy(products = category.products.map { it.copy(price = Money(160_050)) })
                        },
                )
            val viewModel = editor()
            viewModel.onAction(ProductEditAction.OnNameChange("Agua mineral"))

            val events = collectEvents(viewModel)
            viewModel.onAction(ProductEditAction.OnSaveClick)
            assertThat(events).containsExactly(ProductEditEvent.Saved)

            assertThat(dataSource.edits.single().third).isEqualTo(ProductEdit(name = "Agua mineral"))
        }

    @Test
    fun afterAConflictTheNextSaveKeepsTheTextAndUsesTheCurrentVersion() =
        runTest {
            val viewModel = editor()
            dataSource.changeBehindTheScenes("agua")
            viewModel.onAction(ProductEditAction.OnNameChange("Agua mineral"))

            viewModel.onAction(ProductEditAction.OnSaveClick)
            assertThat(viewModel.state.value.saveError).isNotNull()
            assertThat(viewModel.state.value.name).isEqualTo("Agua mineral")

            val events = collectEvents(viewModel)
            viewModel.onAction(ProductEditAction.OnSaveClick)
            assertThat(events).containsExactly(ProductEditEvent.Saved)
            assertThat(dataSource.edits.map { it.second }).containsExactly(1L, 2L)
        }

    @Test
    fun typingThePesosOfAPriceWithCentsAfterAConflictStillSavesIt() =
        runTest {
            val category = dataSource.menu.categories.single()
            val withCents = category.products.single().copy(price = Money(200_050))
            dataSource.menu = dataSource.menu.copy(categories = listOf(category.copy(products = listOf(withCents))))
            val viewModel = editor()
            dataSource.changeBehindTheScenes("agua", description = "Sin gas")
            viewModel.onAction(ProductEditAction.OnNameChange("Agua mineral"))
            viewModel.onAction(ProductEditAction.OnSaveClick)
            assertThat(viewModel.state.value.saveError).isNotNull()

            viewModel.onAction(ProductEditAction.OnPriceChange("2000"))
            val events = collectEvents(viewModel)
            viewModel.onAction(ProductEditAction.OnSaveClick)

            assertThat(events).containsExactly(ProductEditEvent.Saved)
            assertThat(
                dataSource.edits
                    .last()
                    .third.price,
            ).isEqualTo(Money(200_000))
        }

    @Test
    fun aConflictKeepsWhatIEditedAndTakesTheRestFromTheServer() =
        runTest {
            val viewModel = editor()
            // A cambia el precio; B cambia la descripción y guarda primero.
            dataSource.changeBehindTheScenes("agua", description = "Sin gas")
            viewModel.onAction(ProductEditAction.OnPriceChange("2000"))

            viewModel.onAction(ProductEditAction.OnSaveClick)
            assertThat(viewModel.state.value.description).isEqualTo("Sin gas")
            assertThat(
                viewModel.state.value.prices
                    .single()
                    .text,
            ).isEqualTo("2000")
            assertThat(viewModel.state.value.descriptionError).isNull()

            val events = collectEvents(viewModel)
            viewModel.onAction(ProductEditAction.OnSaveClick)
            assertThat(events).containsExactly(ProductEditEvent.Saved)
            assertThat(dataSource.edits.last().third).isEqualTo(ProductEdit(price = Money(200_000)))
            assertThat(
                dataSource.menu.categories
                    .single()
                    .products
                    .single()
                    .description,
            ).isEqualTo("Sin gas")
        }

    @Test
    fun aConflictOnTheSameFieldShowsWhatTheServerSaysNow() =
        runTest {
            val viewModel = editor()
            dataSource.changeBehindTheScenes("agua", description = "Sin gas")
            viewModel.onAction(ProductEditAction.OnDescriptionChange("Con gas"))

            viewModel.onAction(ProductEditAction.OnSaveClick)

            assertThat(viewModel.state.value.description).isEqualTo("Con gas")
            assertThat(viewModel.state.value.descriptionError).isNotNull()
        }

    @Test
    fun aShopChangeThatAnswersLastKeepsAStockChangeThatAnsweredFirst() {
        val viewModel = list()
        val gate = CompletableDeferred<Unit>()
        dataSource.shopGate = gate

        viewModel.onAction(MenuEditAction.OnShopOpenChange(false))
        viewModel.onAction(MenuEditAction.OnStockChange("agua", inStock = false))
        gate.complete(Unit)

        val state = viewModel.state.value
        assertThat(state.isOpen).isFalse()
        assertThat(
            state.categories
                .single()
                .products
                .single()
                .inStock,
        ).isFalse()
    }

    @Test
    fun conflictWithFractionalServerPricePreservesEditedPrice() =
        runTest {
            val viewModel = editor()
            viewModel.onAction(ProductEditAction.OnPriceChange("2000"))
            val product =
                dataSource.menu.categories
                    .single()
                    .products
                    .single()
            dataSource.menu =
                dataSource.menu.copy(
                    categories =
                        dataSource.menu.categories.map { category ->
                            category.copy(products = listOf(product.copy(price = Money(200_050), version = 2)))
                        },
                )
            viewModel.onAction(ProductEditAction.OnSaveClick)
            assertThat(
                viewModel.state.value.prices
                    .single()
                    .error,
            ).isNotNull()
            val events = collectEvents(viewModel)
            viewModel.onAction(ProductEditAction.OnSaveClick)
            assertThat(events).containsExactly(ProductEditEvent.Saved)
            assertThat(
                dataSource.edits
                    .last()
                    .third.price,
            ).isEqualTo(Money(200_000))
        }

    @Test
    fun reloadKeepsNewerServerProductWhenShopWriteFinishes() {
        val viewModel = list()
        val product =
            dataSource.menu.categories
                .single()
                .products
                .single()
        dataSource.menu =
            dataSource.menu.copy(
                categories =
                    dataSource.menu.categories.map { category ->
                        category.copy(products = listOf(product.copy(name = "Agua nueva", version = 2)))
                    },
            )
        val gate = CompletableDeferred<Unit>()
        dataSource.menuGate = gate
        viewModel.onAction(MenuEditAction.OnStart)
        viewModel.onAction(MenuEditAction.OnShopOpenChange(false))
        gate.complete(Unit)
        assertThat(viewModel.state.value.isOpen).isFalse()
        assertThat(
            viewModel.state.value.categories
                .single()
                .products
                .single()
                .name,
        ).isEqualTo("Agua nueva")
    }
}
