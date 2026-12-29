package ar.com.cfbc.cantina.feature.menu.presentation.tracking

import ar.com.cfbc.cantina.core.domain.CurrentAccount
import ar.com.cfbc.cantina.core.domain.DataError
import ar.com.cfbc.cantina.core.domain.Money
import ar.com.cfbc.cantina.core.domain.NotificationStatus
import ar.com.cfbc.cantina.core.domain.Result
import ar.com.cfbc.cantina.feature.menu.domain.Menu
import ar.com.cfbc.cantina.feature.menu.domain.MenuRemoteDataSource
import ar.com.cfbc.cantina.feature.menu.domain.OnlinePayment
import ar.com.cfbc.cantina.feature.menu.domain.OrderStatus
import ar.com.cfbc.cantina.feature.menu.domain.PaymentStatus
import ar.com.cfbc.cantina.feature.menu.domain.RefundStatus
import ar.com.cfbc.cantina.feature.menu.presentation.Accounts
import ar.com.cfbc.cantina.feature.menu.presentation.FakeAccountRemoteDataSource
import ar.com.cfbc.cantina.feature.menu.presentation.FakeOrderRemoteDataSource
import ar.com.cfbc.cantina.feature.menu.presentation.FakePushNotifications
import ar.com.cfbc.cantina.feature.menu.presentation.FakeSessionStorage
import ar.com.cfbc.cantina.feature.menu.presentation.InMemoryActiveOrderStore
import ar.com.cfbc.cantina.feature.menu.presentation.InMemoryOrderDraftStore
import ar.com.cfbc.cantina.feature.menu.presentation.order.ActiveOrder
import ar.com.cfbc.cantina.feature.menu.presentation.order.Celebration
import ar.com.cfbc.cantina.feature.menu.presentation.order.ContactSaver
import ar.com.cfbc.cantina.feature.menu.presentation.order.OrderDraft
import ar.com.cfbc.cantina.feature.menu.presentation.order.OrderDrafts
import ar.com.cfbc.cantina.feature.menu.presentation.placedOrder
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isNull
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.time.Instant

@OptIn(ExperimentalCoroutinesApi::class)
class TrackingViewModelTest {
    private val server = FakeOrderRemoteDataSource()
    private val store = InMemoryActiveOrderStore().apply { orders[Accounts.CUSTOMER_OWNER] = 7 }
    private val activeOrder = ActiveOrder(store, FakeSessionStorage())

    private val push = FakePushNotifications()
    private val celebration = Celebration()

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.viewModel(): TrackingViewModel {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val menu =
            object : MenuRemoteDataSource {
                override val latest: Menu? = null

                override suspend fun getMenu() = Result.Success(Menu(true, Money.Zero, emptyList()))
            }
        val sessions = FakeSessionStorage()
        return TrackingViewModel(
            7,
            server,
            activeOrder,
            menu,
            OrderDraft(OrderDrafts(InMemoryOrderDraftStore(), sessions)),
            push,
            celebration,
            ContactSaver(CurrentAccount(FakeAccountRemoteDataSource(), sessions), sessions),
        )
    }

    @Test
    fun celebratesOnlyOnceTheNewOrderIsPaidAndNotAgainOnReopening() =
        runTest {
            celebration.expect(7)
            val expiresAt = Instant.parse("2026-12-27T12:00:00Z")
            server.getResults +=
                Result.Success(placedOrder(payment = OnlinePayment(PaymentStatus.PENDING, expiresAt, null)))
            server.getResults +=
                Result.Success(placedOrder(payment = OnlinePayment(PaymentStatus.PAID, expiresAt, null)))
            val viewModel = viewModel()
            viewModel.state.launchIn(backgroundScope)

            runCurrent()
            assertThat(viewModel.state.value.isCelebrating).isEqualTo(false)
            advanceTimeBy(5_001)
            assertThat(viewModel.state.value.isCelebrating).isEqualTo(true)

            val reopened = viewModel()
            reopened.state.launchIn(backgroundScope)
            runCurrent()
            assertThat(reopened.state.value.isCelebrating).isEqualTo(false)
        }

    @Test
    fun showsTheKnownOrderBeforeAskingButNeverAnotherOneNorOneAwaitingPayment() =
        runTest {
            activeOrder.report(placedOrder(status = OrderStatus.IN_KITCHEN))
            assertThat(
                viewModel()
                    .state.value.order
                    ?.stage,
            ).isEqualTo(1)

            val expiresAt = Instant.parse("2026-12-27T12:00:00Z")
            activeOrder.report(placedOrder(payment = OnlinePayment(PaymentStatus.PENDING, expiresAt, null)))
            assertThat(viewModel().state.value.order).isNull()

            activeOrder.set(8)
            activeOrder.report(placedOrder(id = 8))
            assertThat(viewModel().state.value.order).isNull()
        }

    @Test
    fun asksEveryFiveSecondsOnlyWhileSomeoneWatches() =
        runTest {
            server.getResults += Result.Success(placedOrder(status = OrderStatus.RECEIVED))
            val viewModel = viewModel()

            val watching = viewModel.state.launchIn(backgroundScope)
            runCurrent()
            assertThat(server.getCalls).isEqualTo(1)
            advanceTimeBy(5_001)
            assertThat(server.getCalls).isEqualTo(2)

            watching.cancel()
            advanceTimeBy(60_000)
            assertThat(server.getCalls).isEqualTo(2)
        }

    @Test
    fun followsEveryStageUntilDeliveredAndThenStopsAsking() =
        runTest {
            server.getResults += Result.Success(placedOrder(status = OrderStatus.IN_KITCHEN))
            server.getResults += Result.Success(placedOrder(status = OrderStatus.ON_THE_WAY))
            server.getResults += Result.Success(placedOrder(status = OrderStatus.DELIVERED))
            val viewModel = viewModel()
            viewModel.state.launchIn(backgroundScope)

            runCurrent()
            assertThat(
                viewModel.state.value.order
                    ?.stage,
            ).isEqualTo(1)
            advanceTimeBy(5_001)
            assertThat(
                viewModel.state.value.order
                    ?.stage,
            ).isEqualTo(2)
            advanceTimeBy(5_001)
            assertThat(
                viewModel.state.value.order
                    ?.stage,
            ).isEqualTo(3)
            val calls = server.getCalls
            advanceTimeBy(30_000)

            assertThat(server.getCalls).isEqualTo(calls)
            assertThat(store.orders[Accounts.CUSTOMER_OWNER]).isNull()
        }

    @Test
    fun rejectedOrderShowsTheReasonAndStopsAsking() =
        runTest {
            server.getResults += Result.Success(placedOrder(status = OrderStatus.REJECTED, rejectReason = "Cerramos"))
            val viewModel = viewModel()
            viewModel.state.launchIn(backgroundScope)

            runCurrent()

            val order = viewModel.state.value.order
            assertThat(order?.isRejected).isEqualTo(true)
            assertThat(order?.rejectReason).isEqualTo("Cerramos")
            assertThat(store.orders[Accounts.CUSTOMER_OWNER]).isNull()
        }

    @Test
    fun expiredOrderIsNoLongerOfferedInTheMenu() =
        runTest {
            server.getResults += Result.Success(placedOrder(status = OrderStatus.CANCELLED))
            val viewModel = viewModel()
            viewModel.state.launchIn(backgroundScope)

            runCurrent()

            assertThat(
                viewModel.state.value.order
                    ?.isExpired,
            ).isEqualTo(true)
            assertThat(store.orders[Accounts.CUSTOMER_OWNER]).isNull()
        }

    @Test
    fun rejectedPaidOrderIsFollowedUntilTheRefundIsConfirmed() =
        runTest {
            server.getResults += Result.Success(refunded(OrderStatus.REJECTED, RefundStatus.IN_PROGRESS))
            server.getResults += Result.Success(refunded(OrderStatus.REJECTED, RefundStatus.FAILED))
            server.getResults += Result.Success(refunded(OrderStatus.REJECTED, RefundStatus.CONFIRMED))
            val viewModel = viewModel()
            viewModel.state.launchIn(backgroundScope)

            advanceTimeBy(5_001)
            assertThat(store.orders[Accounts.CUSTOMER_OWNER]).isEqualTo(7L)
            advanceTimeBy(5_001)
            val calls = server.getCalls
            advanceTimeBy(30_000)

            assertThat(server.getCalls).isEqualTo(calls)
            assertThat(
                viewModel.state.value.order
                    ?.refund,
            ).isEqualTo(RefundStatus.CONFIRMED)
            assertThat(store.orders[Accounts.CUSTOMER_OWNER]).isNull()
        }

    @Test
    fun latePaymentAfterExpiringShowsUpAndOffersTheOrderAgain() =
        runTest {
            server.getResults += Result.Success(refunded(OrderStatus.CANCELLED, refund = null))
            server.getResults += Result.Success(refunded(OrderStatus.CANCELLED, RefundStatus.IN_PROGRESS))
            val viewModel = viewModel()
            viewModel.state.launchIn(backgroundScope)

            runCurrent()
            assertThat(store.orders[Accounts.CUSTOMER_OWNER]).isNull()
            advanceTimeBy(5_001)

            assertThat(
                viewModel.state.value.order
                    ?.isLateRefund,
            ).isEqualTo(true)
            assertThat(store.orders[Accounts.CUSTOMER_OWNER]).isEqualTo(7L)
        }

    @Test
    fun aPendingRefundDoesNotReplaceANewerOrder() =
        runTest {
            store.orders[Accounts.CUSTOMER_OWNER] = 8
            server.getResults += Result.Success(refunded(OrderStatus.REJECTED, RefundStatus.IN_PROGRESS))
            val viewModel = viewModel()
            viewModel.state.launchIn(backgroundScope)

            runCurrent()

            assertThat(store.orders[Accounts.CUSTOMER_OWNER]).isEqualTo(8L)
        }

    @Test
    fun noticesAreOfferedOnceAndOnlyWhenTheOrderIsConfirmed() =
        runTest {
            push.status.value = NotificationStatus.NOT_ASKED
            val pending = OnlinePayment(PaymentStatus.PENDING, Instant.parse("2026-12-27T12:00:00Z"), null)
            server.getResults += Result.Success(placedOrder(payment = pending))
            server.getResults += Result.Success(placedOrder(payment = pending.copy(status = PaymentStatus.PAID)))
            val viewModel = viewModel()
            val events = mutableListOf<TrackingEvent>()
            backgroundScope.launch { viewModel.events.collect { events += it } }
            viewModel.state.launchIn(backgroundScope)

            runCurrent()
            assertThat(events).isEmpty()
            advanceTimeBy(15_001)

            assertThat(events).containsExactly(TrackingEvent.AskNotifications)
        }

    private fun refunded(
        status: OrderStatus,
        refund: RefundStatus?,
    ) = placedOrder(
        status = status,
        payment = OnlinePayment(PaymentStatus.UNPAID, Instant.parse("2026-12-27T12:00:00Z"), null),
        refund = refund,
    )

    @Test
    fun lostConnectionKeepsTheLastKnownOrderAndMarksItStale() =
        runTest {
            server.getResults += Result.Success(placedOrder(status = OrderStatus.IN_KITCHEN))
            server.getResults += Result.Failure(DataError.Network.NO_INTERNET)
            val viewModel = viewModel()
            viewModel.state.launchIn(backgroundScope)

            runCurrent()
            advanceTimeBy(5_001)

            assertThat(
                viewModel.state.value.order
                    ?.stage,
            ).isEqualTo(1)
            assertThat(viewModel.state.value.isStale).isEqualTo(true)
        }
}
