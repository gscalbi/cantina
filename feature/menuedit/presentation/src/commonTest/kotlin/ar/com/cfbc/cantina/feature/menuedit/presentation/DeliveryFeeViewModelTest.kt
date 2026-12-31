package ar.com.cfbc.cantina.feature.menuedit.presentation

import ar.com.cfbc.cantina.core.domain.DataError
import ar.com.cfbc.cantina.core.domain.Money
import ar.com.cfbc.cantina.core.presentation.toUiText
import ar.com.cfbc.cantina.feature.menuedit.presentation.fee.DeliveryFeeAction
import ar.com.cfbc.cantina.feature.menuedit.presentation.fee.DeliveryFeeEvent
import ar.com.cfbc.cantina.feature.menuedit.presentation.fee.DeliveryFeeViewModel
import ar.com.cfbc.cantina.feature.menuedit.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.menuedit.presentation.generated.resources.product_edit_changed_by_other
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isNotNull
import assertk.assertions.isNull
import assertk.assertions.isTrue
import kotlinx.coroutines.CompletableDeferred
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

@OptIn(ExperimentalCoroutinesApi::class)
class DeliveryFeeViewModelTest {
    private val dataSource = FakeMenuEditRemoteDataSource()

    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private fun DeliveryFeeViewModel.save(fee: String) {
        onAction(DeliveryFeeAction.OnFeeChange(fee))
        onAction(DeliveryFeeAction.OnSaveClick)
    }

    @Test
    fun aNewFeeIsSentInCentsAndTheScreenCloses() =
        runTest {
            val viewModel = DeliveryFeeViewModel(dataSource)
            assertThat(viewModel.state.value.feeText).isEqualTo("1200")

            viewModel.save("$ 1.500")

            assertThat(viewModel.events.first()).isEqualTo(DeliveryFeeEvent.Saved)
            assertThat(dataSource.fees).containsExactly(Money(150_000))
        }

    @Test
    fun zeroIsAFreeDelivery() {
        DeliveryFeeViewModel(dataSource).save("0")

        assertThat(dataSource.menu.deliveryFee).isEqualTo(Money.Zero)
    }

    @Test
    fun anEmptyOrHugeFeeIsNotSent() {
        val viewModel = DeliveryFeeViewModel(dataSource)

        for (invalid in listOf("", "1000001")) {
            viewModel.save(invalid)
            assertThat(viewModel.state.value.feeError).isNotNull()
        }
        assertThat(dataSource.fees).isEmpty()
    }

    @Test
    fun aFeeWithCentsThatWasNotTouchedIsNotRounded() =
        runTest {
            dataSource.menu = dataSource.menu.copy(deliveryFee = Money(120_050))
            val viewModel = DeliveryFeeViewModel(dataSource)

            viewModel.onAction(DeliveryFeeAction.OnSaveClick)

            assertThat(viewModel.events.first()).isEqualTo(DeliveryFeeEvent.Saved)
            assertThat(dataSource.fees).isEmpty()
        }

    @Test
    fun savingTwiceSendsItOnce() {
        val viewModel = DeliveryFeeViewModel(dataSource)
        val gate = CompletableDeferred<Unit>()
        dataSource.shopGate = gate

        viewModel.save("1500")
        assertThat(viewModel.state.value.isSaving).isTrue()
        viewModel.onAction(DeliveryFeeAction.OnSaveClick)
        gate.complete(Unit)

        assertThat(dataSource.fees).containsExactly(Money(150_000))
    }

    @Test
    fun aConflictKeepsWhatIWroteAndShowsWhatTheServerSaysNow() {
        val viewModel = DeliveryFeeViewModel(dataSource)
        dataSource.menu = dataSource.menu.copy(deliveryFee = Money(130_000), version = 2)

        viewModel.save("1500")

        assertThat(viewModel.state.value.feeText).isEqualTo("1500")
        assertThat(
            viewModel.state.value.feeError
                .resource()
                .id,
        ).isEqualTo(Res.string.product_edit_changed_by_other)
        assertThat(
            viewModel.state.value.feeError
                .resource()
                .args,
        ).isEqualTo(listOf("$\u00A01.300"))
        assertThat(viewModel.state.value.saveError).isNotNull()
        viewModel.onAction(DeliveryFeeAction.OnSaveClick)
        assertThat(dataSource.menu.deliveryFee).isEqualTo(Money(150_000))
    }

    @Test
    fun aConflictBecauseTheShopClosedDoesNotBlameTheFee() {
        val viewModel = DeliveryFeeViewModel(dataSource)
        dataSource.menu = dataSource.menu.copy(isOpen = false, version = 2)

        viewModel.save("1500")

        assertThat(viewModel.state.value.feeError).isNull()
        assertThat(viewModel.state.value.saveError).isNotNull()
        viewModel.onAction(DeliveryFeeAction.OnSaveClick)
        assertThat(dataSource.menu.deliveryFee).isEqualTo(Money(150_000))
        assertThat(dataSource.menu.isOpen).isFalse()
    }

    @Test
    fun aConflictThatCannotBeReloadedShowsWhyAndCanBeSavedAgain() {
        val viewModel = DeliveryFeeViewModel(dataSource)
        dataSource.menu = dataSource.menu.copy(isOpen = false, version = 2)
        dataSource.loadFailure = DataError.Network.NO_INTERNET

        viewModel.save("1500")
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

        dataSource.loadFailure = null
        viewModel.onAction(DeliveryFeeAction.OnSaveClick)
        viewModel.onAction(DeliveryFeeAction.OnSaveClick)
        assertThat(dataSource.menu.deliveryFee).isEqualTo(Money(150_000))
    }

    @Test
    fun aServerErrorKeepsWhatIWrote() {
        val viewModel = DeliveryFeeViewModel(dataSource)
        dataSource.failure = DataError.Network.SERVER_ERROR

        viewModel.save("1500")

        assertThat(viewModel.state.value.saveError).isNotNull()
        assertThat(viewModel.state.value.feeText).isEqualTo("1500")
        assertThat(viewModel.state.value.isSaving).isFalse()
    }

    @Test
    fun withoutConnectionItCanBeRetried() {
        dataSource.loadFailure = DataError.Network.NO_INTERNET
        val viewModel = DeliveryFeeViewModel(dataSource)
        assertThat(viewModel.state.value.isOffline).isTrue()

        dataSource.loadFailure = null
        viewModel.onAction(DeliveryFeeAction.OnRetryClick)

        assertThat(viewModel.state.value.error).isNull()
        assertThat(viewModel.state.value.feeText).isEqualTo("1200")
    }
}
