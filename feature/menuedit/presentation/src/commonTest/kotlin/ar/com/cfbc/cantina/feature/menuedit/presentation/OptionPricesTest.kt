package ar.com.cfbc.cantina.feature.menuedit.presentation

import ar.com.cfbc.cantina.core.domain.DataError
import ar.com.cfbc.cantina.core.domain.Money
import ar.com.cfbc.cantina.core.presentation.toUiText
import ar.com.cfbc.cantina.feature.menuedit.domain.EditableProduct
import ar.com.cfbc.cantina.feature.menuedit.domain.OptionPrice
import ar.com.cfbc.cantina.feature.menuedit.domain.ProductEdit
import ar.com.cfbc.cantina.feature.menuedit.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.menuedit.presentation.generated.resources.product_edit_changed_by_other
import ar.com.cfbc.cantina.feature.menuedit.presentation.product.ProductEditAction
import ar.com.cfbc.cantina.feature.menuedit.presentation.product.ProductEditEvent
import ar.com.cfbc.cantina.feature.menuedit.presentation.product.ProductEditViewModel
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isNotNull
import assertk.assertions.isNull
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test

/** Editar un producto con un precio por opción: la media tiene centavos, para ver que no se redondeen. */
@OptIn(ExperimentalCoroutinesApi::class)
class OptionPricesTest {
    private val pizza =
        EditableProduct(
            id = "pizza",
            name = "Muzzarella",
            description = "Con aceitunas",
            price = Money(800_050),
            inStock = true,
            version = 1,
            optionPrices =
                listOf(
                    OptionPrice("media", "Media", Money(800_050)),
                    OptionPrice("entera", "Entera", Money(1_350_000)),
                ),
            hasExtras = true,
        )
    private val dataSource = FakeMenuEditRemoteDataSource()

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        serverHas(pizza)
    }

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private fun serverHas(product: EditableProduct) {
        dataSource.menu =
            dataSource.menu.copy(categories = dataSource.menu.categories.map { it.copy(products = listOf(product)) })
    }

    private fun editor() = ProductEditViewModel("pizza", dataSource)

    @Test
    fun everyOptionHasItsFieldInsteadOfTheProductPrice() {
        val prices = editor().state.value.prices

        assertThat(prices.map { it.optionName to it.text }).containsExactly("Media" to "8000", "Entera" to "13500")
    }

    @Test
    fun changingOneOptionSendsAllOfThemWithoutRoundingTheOthers() =
        runTest {
            val viewModel = editor()

            viewModel.onAction(ProductEditAction.OnPriceChange("14000", "entera"))
            viewModel.onAction(ProductEditAction.OnSaveClick)

            assertThat(viewModel.events.first()).isEqualTo(ProductEditEvent.Saved)
            val prices = mapOf("media" to Money(800_050), "entera" to Money(1_400_000))
            assertThat(dataSource.edits).containsExactly(Triple("pizza", 1L, ProductEdit(optionPrices = prices)))
        }

    @Test
    fun pricesDoNotTravelIfNoneChanged() {
        val viewModel = editor()

        viewModel.onAction(ProductEditAction.OnNameChange("Muzza"))
        viewModel.onAction(ProductEditAction.OnPriceChange("14000", "entera"))
        viewModel.onAction(ProductEditAction.OnPriceChange("13500", "entera"))
        viewModel.onAction(ProductEditAction.OnSaveClick)

        assertThat(dataSource.edits.single().third).isEqualTo(ProductEdit(name = "Muzza"))
    }

    @Test
    fun anInvalidPriceMarksOnlyItsFieldAndIsNotSent() {
        val viewModel = editor()

        for (invalid in listOf("", "0", "1000001")) {
            viewModel.onAction(ProductEditAction.OnPriceChange(invalid, "entera"))
            viewModel.onAction(ProductEditAction.OnSaveClick)

            val (half, whole) = viewModel.state.value.prices
            assertThat(half.error).isNull()
            assertThat(whole.error).isNotNull()
        }
        assertThat(dataSource.edits).isEmpty()
    }

    @Test
    fun aConflictKeepsTheOptionIEditedAndTakesTheOtherFromTheServer() {
        val viewModel = editor()
        val (half, whole) = pizza.optionPrices
        serverHas(pizza.copy(optionPrices = listOf(half.copy(price = Money(900_000)), whole), version = 2))
        viewModel.onAction(ProductEditAction.OnPriceChange("14000", "entera"))

        viewModel.onAction(ProductEditAction.OnSaveClick)

        val state = viewModel.state.value
        assertThat(state.saveError).isNotNull()
        assertThat(state.prices.map { it.text }).containsExactly("9000", "14000")
        assertThat(state.prices.map { it.error }).containsExactly(null, null)

        viewModel.onAction(ProductEditAction.OnSaveClick)
        assertThat(dataSource.edits.last()).isEqualTo(
            Triple(
                "pizza",
                2L,
                ProductEdit(optionPrices = mapOf("media" to Money(900_000), "entera" to Money(1_400_000))),
            ),
        )
    }

    @Test
    fun aConflictOnTheSameOptionShowsWhatTheServerSaysNow() {
        val viewModel = editor()
        val (half, whole) = pizza.optionPrices
        serverHas(pizza.copy(optionPrices = listOf(half, whole.copy(price = Money(1_500_000))), version = 2))
        viewModel.onAction(ProductEditAction.OnPriceChange("14000", "entera"))

        viewModel.onAction(ProductEditAction.OnSaveClick)

        val (halfField, wholeField) = viewModel.state.value.prices
        assertThat(halfField.error).isNull()
        assertThat(wholeField.text).isEqualTo("14000")
        assertThat(wholeField.error.resource().id).isEqualTo(Res.string.product_edit_changed_by_other)
        assertThat(wholeField.error.resource().args).isEqualTo(listOf("$\u00A015.000"))
    }

    @Test
    fun aConflictThatCannotBeReloadedShowsWhy() {
        val viewModel = editor()
        serverHas(pizza.copy(version = 2))
        dataSource.loadFailure = DataError.Network.NO_INTERNET
        viewModel.onAction(ProductEditAction.OnPriceChange("14000", "entera"))

        viewModel.onAction(ProductEditAction.OnSaveClick)

        assertThat(
            viewModel.state.value.saveError
                .resource()
                .id,
        ).isEqualTo(
            DataError.Network.NO_INTERNET
                .toUiText()
                .resource()
                .id,
        )
        assertThat(
            viewModel.state.value.prices
                .last()
                .text,
        ).isEqualTo("14000")
    }
}
