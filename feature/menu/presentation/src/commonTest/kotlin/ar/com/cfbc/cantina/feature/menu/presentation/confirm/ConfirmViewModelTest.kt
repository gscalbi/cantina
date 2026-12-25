package ar.com.cfbc.cantina.feature.menu.presentation.confirm

import androidx.lifecycle.SavedStateHandle
import ar.com.cfbc.cantina.core.domain.DataError
import ar.com.cfbc.cantina.core.domain.Money
import ar.com.cfbc.cantina.core.domain.Result
import ar.com.cfbc.cantina.feature.menu.domain.OrderProblem
import ar.com.cfbc.cantina.feature.menu.domain.OrderQuote
import ar.com.cfbc.cantina.feature.menu.domain.QuotedLine
import ar.com.cfbc.cantina.feature.menu.domain.SubmitOrderError
import ar.com.cfbc.cantina.feature.menu.presentation.AguaLine
import ar.com.cfbc.cantina.feature.menu.presentation.FakeOrderRemoteDataSource
import ar.com.cfbc.cantina.feature.menu.presentation.InMemoryActiveOrderStore
import ar.com.cfbc.cantina.feature.menu.presentation.InMemoryOrderDraftStore
import ar.com.cfbc.cantina.feature.menu.presentation.MilanesaLine
import ar.com.cfbc.cantina.feature.menu.presentation.order.ActiveOrder
import ar.com.cfbc.cantina.feature.menu.presentation.order.OrderDraft
import ar.com.cfbc.cantina.feature.menu.presentation.placedOrder
import assertk.assertThat
import assertk.assertions.hasSize
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isNotNull
import assertk.assertions.isNull
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ConfirmViewModelTest {
    private val server = FakeOrderRemoteDataSource()
    private val draft = OrderDraft(InMemoryOrderDraftStore())
    private val activeOrderStore = InMemoryActiveOrderStore()
    private val activeOrder = ActiveOrder(activeOrderStore)

    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel(): ConfirmViewModel {
        draft.add(MilanesaLine, Money(120_000))
        return ConfirmViewModel(draft, server, activeOrder, SavedStateHandle())
    }

    private fun ConfirmViewModel.fill(
        address: String = "San Martín 124",
        phone: String = "000 000-0000",
    ) {
        onAction(ConfirmAction.OnAddressChange(address))
        onAction(ConfirmAction.OnPhoneChange(phone))
    }

    @Test
    fun retryAfterCutConnectionKeepsDataAndReusesTheKeySoItIsNotDuplicated() =
        runTest {
            val viewModel = viewModel()
            viewModel.fill()
            viewModel.onAction(ConfirmAction.OnTenderChange("30000"))
            server.createResults += Result.Failure(SubmitOrderError.Network(DataError.Network.NO_INTERNET))
            server.createResults += Result.Success(placedOrder())

            viewModel.onAction(ConfirmAction.OnConfirmClick)

            val failed = viewModel.state.value
            assertThat(failed.sendError).isNotNull()
            assertThat(failed.isSubmitting).isEqualTo(false)
            assertThat(failed.address).isEqualTo("San Martín 124")
            assertThat(failed.phone).isEqualTo("000 000-0000")
            assertThat(failed.tender).isEqualTo("30000")

            val events = mutableListOf<ConfirmEvent>()
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.events.toList(events) }
            viewModel.onAction(ConfirmAction.OnConfirmClick)

            assertThat(events).isEqualTo(listOf(ConfirmEvent.OrderPlaced(7)))

            assertThat(server.submissions).hasSize(2)
            assertThat(server.submissions[1].idempotencyKey).isEqualTo(server.submissions[0].idempotencyKey)
            assertThat(server.submissions[1]).isEqualTo(server.submissions[0])
            assertThat(server.submissions[0].tender).isEqualTo(Money(3_000_000))
            assertThat(draft.state.value.lines).isEmpty()
            assertThat(activeOrderStore.orderId).isEqualTo(7L)
        }

    @Test
    fun changingTheOrderAfterAFailureUsesANewKey() =
        runTest {
            val viewModel = viewModel()
            viewModel.fill()
            server.createResults += Result.Failure(SubmitOrderError.Network(DataError.Network.REQUEST_TIMEOUT))
            server.createResults += Result.Failure(SubmitOrderError.Network(DataError.Network.REQUEST_TIMEOUT))
            viewModel.onAction(ConfirmAction.OnConfirmClick)

            viewModel.onAction(ConfirmAction.OnPhoneChange("111 111-1111"))
            viewModel.onAction(ConfirmAction.OnConfirmClick)

            assertThat(server.submissions[1].idempotencyKey == server.submissions[0].idempotencyKey).isEqualTo(false)
        }

    @Test
    fun invalidFormIsNotSentAndPointsAtEachField() =
        runTest {
            val viewModel = viewModel()
            viewModel.onAction(ConfirmAction.OnPhoneChange("12"))

            viewModel.onAction(ConfirmAction.OnConfirmClick)

            assertThat(server.submissions).isEmpty()
            assertThat(viewModel.state.value.addressError).isNotNull()
            assertThat(viewModel.state.value.phoneError).isNotNull()
        }

    @Test
    fun pickupNeedsNoAddressAndSendsNone() =
        runTest {
            val viewModel = viewModel()
            draft.selectPickup(true)
            viewModel.onAction(ConfirmAction.OnPhoneChange("000 000-0000"))
            server.createResults += Result.Success(placedOrder(isPickup = true))

            viewModel.onAction(ConfirmAction.OnConfirmClick)

            assertThat(server.submissions).hasSize(1)
            assertThat(server.submissions[0].isPickup).isEqualTo(true)
            assertThat(server.submissions[0].expectedDeliveryFee).isEqualTo(Money.Zero)
        }

    @Test
    fun tenderBelowTheTotalIsNotSent() =
        runTest {
            val viewModel = viewModel()
            viewModel.fill()
            viewModel.onAction(ConfirmAction.OnTenderChange("100"))

            viewModel.onAction(ConfirmAction.OnConfirmClick)

            assertThat(server.submissions).isEmpty()
            assertThat(viewModel.state.value.tenderError).isNotNull()
        }

    @Test
    fun changedPriceAndSoldOutDishAreShownAndAcceptedIntoTheOrder() =
        runTest {
            val viewModel = viewModel()
            draft.add(AguaLine, Money(120_000))
            viewModel.fill()
            val quote =
                OrderQuote(
                    lines = listOf(QuotedLine(Money(1_150_000), true), QuotedLine(Money(190_000), false)),
                    deliveryFee = Money(150_000),
                )
            server.createResults +=
                Result.Failure(SubmitOrderError.Refused(OrderProblem.PRICE_CHANGED, quote))

            viewModel.onAction(ConfirmAction.OnConfirmClick)

            val changes = viewModel.state.value.changes
            assertThat(changes).isNotNull()
            assertThat(changes!!.changed.map { it.formattedNewUnitPrice }).isEqualTo(listOf("$ 11.500", null))
            assertThat(changes.remaining).hasSize(1)
            assertThat(changes.formattedNewTotal).isEqualTo("$ 24.500")

            viewModel.onAction(ConfirmAction.OnAcceptChangesClick)

            assertThat(viewModel.state.value.changes).isNull()
            assertThat(
                draft.state.value.lines
                    .map { it.product.id },
            ).isEqualTo(listOf("mila"))
            assertThat(draft.state.value.fee).isEqualTo(Money(150_000))
            assertThat(draft.state.value.subtotal).isEqualTo(Money(2_300_000))
        }

    @Test
    fun serverRefusalOfThePhoneMarksTheField() =
        runTest {
            val viewModel = viewModel()
            viewModel.fill()
            server.createResults += Result.Failure(SubmitOrderError.Refused(OrderProblem.INVALID_PHONE, null))

            viewModel.onAction(ConfirmAction.OnConfirmClick)

            assertThat(viewModel.state.value.phoneError).isNotNull()
            assertThat(viewModel.state.value.isSubmitting).isEqualTo(false)
        }
}
