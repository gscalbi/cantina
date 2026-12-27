package ar.com.cfbc.cantina.feature.kitchen.presentation.reject

import ar.com.cfbc.cantina.core.domain.DataError
import ar.com.cfbc.cantina.feature.kitchen.domain.OrderStatus
import ar.com.cfbc.cantina.feature.kitchen.domain.PaymentStatus
import ar.com.cfbc.cantina.feature.kitchen.presentation.FakeKitchenRemoteDataSource
import ar.com.cfbc.cantina.feature.kitchen.presentation.kitchenOrder
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isNotNull
import assertk.assertions.isNull
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test

@OptIn(ExperimentalCoroutinesApi::class)
class RejectViewModelTest {
    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private val server = FakeKitchenRemoteDataSource(orders = listOf(kitchenOrder(7)))

    @Test
    fun rejectingWithoutAReasonAsksForOneAndSendsNothing() =
        runTest(UnconfinedTestDispatcher()) {
            val viewModel = RejectViewModel(7, server)

            viewModel.onAction(RejectAction.OnConfirmClick)

            assertThat(viewModel.state.value.error).isNotNull()
            assertThat(server.changes).isEmpty()
        }

    @Test
    fun otherWithBlankTextIsNotAReason() =
        runTest(UnconfinedTestDispatcher()) {
            val viewModel = RejectViewModel(7, server)

            viewModel.onAction(RejectAction.OnReasonSelect(RejectReason.OTHER))
            viewModel.onAction(RejectAction.OnOtherTextChange("   "))
            viewModel.onAction(RejectAction.OnConfirmClick)

            assertThat(viewModel.state.value.error).isNotNull()
            assertThat(server.changes).isEmpty()
        }

    @Test
    fun otherSendsTheTrimmedTextAsTheReason() =
        runTest(UnconfinedTestDispatcher()) {
            val viewModel = RejectViewModel(7, server)

            val events = mutableListOf<RejectEvent>()
            backgroundScope.launch(
                UnconfinedTestDispatcher(testScheduler),
            ) { viewModel.events.collect { events += it } }

            viewModel.onAction(RejectAction.OnReasonSelect(RejectReason.OTHER))
            viewModel.onAction(RejectAction.OnOtherTextChange("  Se cortó el gas  "))
            viewModel.onAction(RejectAction.OnConfirmClick)

            assertThat(events).containsExactly(RejectEvent.Rejected)
            assertThat(server.changes.single()).isEqualTo(Triple(7L, OrderStatus.REJECTED, "Se cortó el gas"))
        }

    @Test
    fun aRevokedSessionDropsTheOrderAndLeaves() =
        runTest(UnconfinedTestDispatcher()) {
            val viewModel = RejectViewModel(7, server)
            val events = mutableListOf<RejectEvent>()
            backgroundScope.launch(
                UnconfinedTestDispatcher(testScheduler),
            ) { viewModel.events.collect { events += it } }
            assertThat(viewModel.state.value.ticket).isNotNull()

            server.changeError = DataError.Network.UNAUTHORIZED
            viewModel.onAction(RejectAction.OnReasonSelect(RejectReason.OTHER))
            viewModel.onAction(RejectAction.OnOtherTextChange("Sin gas"))
            viewModel.onAction(RejectAction.OnConfirmClick)

            assertThat(viewModel.state.value.ticket).isNull()
            assertThat(events).containsExactly(RejectEvent.AccessLost)
        }

    @Test
    fun aPaymentConfirmedWhileTheScreenIsOpenUpdatesTheTicketAndKeepsTheReason() =
        runTest {
            Dispatchers.setMain(UnconfinedTestDispatcher(testScheduler))
            server.orders = listOf(kitchenOrder(7).copy(paymentStatus = PaymentStatus.PENDING))
            val viewModel = RejectViewModel(7, server)
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.state.collect() }
            viewModel.onAction(RejectAction.OnReasonSelect(RejectReason.OTHER))

            server.orders = listOf(kitchenOrder(7).copy(paymentStatus = PaymentStatus.PAID))
            advanceTimeBy(6_000)

            assertThat(
                viewModel.state.value.ticket
                    ?.waitingPayment,
            ).isEqualTo(false)
            assertThat(viewModel.state.value.selectedReason).isEqualTo(RejectReason.OTHER)
        }

    @Test
    fun anOrderAlreadyAcceptedCannotBeRejected() =
        runTest(UnconfinedTestDispatcher()) {
            val accepted = FakeKitchenRemoteDataSource(orders = listOf(kitchenOrder(7, OrderStatus.IN_KITCHEN)))

            val viewModel = RejectViewModel(7, accepted)

            assertThat(viewModel.state.value.ticket).isNull()
            assertThat(viewModel.state.value.error).isNotNull()
        }
}
