package ar.com.cfbc.cantina.feature.kitchen.presentation.kitchen

import ar.com.cfbc.cantina.core.domain.DataError
import ar.com.cfbc.cantina.core.domain.Money
import ar.com.cfbc.cantina.core.domain.NotificationStatus
import ar.com.cfbc.cantina.feature.kitchen.domain.FailedRefund
import ar.com.cfbc.cantina.feature.kitchen.domain.OrderStatus
import ar.com.cfbc.cantina.feature.kitchen.domain.PaymentStatus
import ar.com.cfbc.cantina.feature.kitchen.presentation.FakeKitchenRemoteDataSource
import ar.com.cfbc.cantina.feature.kitchen.presentation.FakePushNotifications
import ar.com.cfbc.cantina.feature.kitchen.presentation.KitchenTab
import ar.com.cfbc.cantina.feature.kitchen.presentation.kitchenOrder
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
import kotlinx.coroutines.flow.collect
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
class KitchenViewModelTest {
    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    /** Mirar la pantalla es lo que arranca la lectura periódica; el scope de fondo deja de mirar al terminar. */
    private fun TestScope.watch(viewModel: KitchenViewModel) {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.state.collect { } }
    }

    @Test
    fun failedRefundsFollowTheServerAndALostQueryKeepsTheOrders() =
        runTest(UnconfinedTestDispatcher()) {
            val server = FakeKitchenRemoteDataSource(orders = listOf(kitchenOrder(1)))
            val viewModel = KitchenViewModel(server, FakePushNotifications())
            watch(viewModel)

            fun shown() =
                viewModel.state.value.failedRefunds
                    .map { it.orderId }

            fun refresh() = viewModel.onAction(KitchenAction.OnRetryClick)
            assertThat(shown().isEmpty()).isTrue()

            server.failedRefunds = listOf(FailedRefund(7, Money(1_100_000)))
            refresh()
            assertThat(shown()).containsExactly(7L)

            server.failedRefunds += FailedRefund(9, Money(980_000))
            refresh()
            assertThat(shown()).containsExactly(7L, 9L)

            server.refundsError = DataError.Network.SERVER_ERROR
            server.orders += kitchenOrder(2)
            refresh()
            assertThat(shown()).containsExactly(7L, 9L)
            assertThat(
                viewModel.state.value.orders
                    .map { it.id },
            ).containsExactly(1L, 2L)
            assertThat(viewModel.state.value.error).isNull()

            server.refundsError = null
            server.failedRefunds = emptyList()
            refresh()
            assertThat(shown().isEmpty()).isTrue()
        }

    @Test
    fun ordersAreGroupedByWhatTheShopHasToDoNext() =
        runTest(UnconfinedTestDispatcher()) {
            val server =
                FakeKitchenRemoteDataSource(
                    orders =
                        listOf(
                            kitchenOrder(1),
                            kitchenOrder(2, OrderStatus.IN_KITCHEN),
                            kitchenOrder(3, OrderStatus.READY_FOR_PICKUP, isPickup = true),
                            kitchenOrder(4, OrderStatus.ON_THE_WAY),
                        ),
                )

            val viewModel = KitchenViewModel(server, FakePushNotifications())
            watch(viewModel)
            run {
                val state = viewModel.state.value
                assertThat(state.ordersIn(KitchenTab.NEW).map { it.id }).containsExactly(1L)
                assertThat(state.ordersIn(KitchenTab.IN_KITCHEN).map { it.id }).containsExactly(2L)
                assertThat(state.ordersIn(KitchenTab.READY).map { it.id }).containsExactly(3L, 4L)
            }
        }

    @Test
    fun pendingOrderFollowsAcceptableOrdersAndBecomesAcceptableAfterRefresh() =
        runTest(UnconfinedTestDispatcher()) {
            val server =
                FakeKitchenRemoteDataSource(
                    orders = listOf(kitchenOrder(1).copy(paymentStatus = PaymentStatus.PENDING), kitchenOrder(2)),
                )
            val viewModel = KitchenViewModel(server, FakePushNotifications())
            watch(viewModel)
            assertThat(
                viewModel.state.value.orders
                    .map { it.id },
            ).containsExactly(2L, 1L)
            assertThat(
                viewModel.state.value.orders
                    .last()
                    .waitingPayment,
            ).isTrue()
            viewModel.onAction(KitchenAction.OnAdvanceClick(1))
            assertThat(server.changes.isEmpty()).isTrue()
            server.orders = server.orders.map { if (it.id == 1L) it.copy(paymentStatus = PaymentStatus.PAID) else it }
            viewModel.onAction(KitchenAction.OnRetryClick)
            assertThat(
                viewModel.state.value.orders
                    .first()
                    .waitingPayment,
            ).isFalse()
            viewModel.onAction(KitchenAction.OnAdvanceClick(1))
            assertThat(server.changes.single().second).isEqualTo(OrderStatus.IN_KITCHEN)
        }

    @Test
    fun acceptingAndAdvancingWalksADeliveryToDelivered() =
        runTest(UnconfinedTestDispatcher()) {
            val server = FakeKitchenRemoteDataSource(orders = listOf(kitchenOrder(1)))
            val viewModel = KitchenViewModel(server, FakePushNotifications())

            watch(viewModel)
            run {
                repeat(3) { viewModel.onAction(KitchenAction.OnAdvanceClick(1)) }
                val state = viewModel.state.value

                assertThat(server.changes.map { it.second })
                    .containsExactly(OrderStatus.IN_KITCHEN, OrderStatus.ON_THE_WAY, OrderStatus.DELIVERED)
                // Entregado sale de la cantina: no queda en ninguna solapa.
                assertThat(state.orders.isEmpty()).isTrue()
            }
        }

    @Test
    fun aPickupOrderIsReadyForPickupAndStaysInReady() =
        runTest(UnconfinedTestDispatcher()) {
            val server = FakeKitchenRemoteDataSource(orders = listOf(kitchenOrder(1, OrderStatus.IN_KITCHEN, true)))
            val viewModel = KitchenViewModel(server, FakePushNotifications())

            watch(viewModel)
            run {
                viewModel.onAction(KitchenAction.OnAdvanceClick(1))
                val state = viewModel.state.value

                assertThat(server.changes.single().second).isEqualTo(OrderStatus.READY_FOR_PICKUP)
                assertThat(state.selectedTab).isEqualTo(KitchenTab.READY)
            }
        }

    @Test
    fun anOrderMovedByAnotherDeviceIsReloadedInsteadOfLeftStale() =
        runTest(UnconfinedTestDispatcher()) {
            val server = FakeKitchenRemoteDataSource(orders = listOf(kitchenOrder(1)))
            val viewModel = KitchenViewModel(server, FakePushNotifications())

            watch(viewModel)
            run {
                // Otro teléfono ya lo aceptó: este todavía lo ve como nuevo.
                server.orders = listOf(kitchenOrder(1, OrderStatus.IN_KITCHEN))
                server.changeError = DataError.Network.CONFLICT
                viewModel.onAction(KitchenAction.OnAdvanceClick(1))
                val state = viewModel.state.value

                assertThat(state.ordersIn(KitchenTab.IN_KITCHEN).map { it.id }).containsExactly(1L)
                assertThat(state.busyOrderId).isNull()
            }
        }

    @Test
    fun advancingWhileRefreshIsRunningDisablesAllAdvanceButtonsImmediately() =
        runTest(UnconfinedTestDispatcher()) {
            val server = FakeKitchenRemoteDataSource(orders = listOf(kitchenOrder(1), kitchenOrder(2)))
            val viewModel = KitchenViewModel(server, FakePushNotifications())
            watch(viewModel)
            val gate = CompletableDeferred<Unit>()
            server.ordersGate = gate
            viewModel.onAction(KitchenAction.OnRetryClick)

            viewModel.onAction(KitchenAction.OnAdvanceClick(1))
            assertThat(viewModel.state.value.busyOrderId).isEqualTo(1L)
            viewModel.onAction(KitchenAction.OnAdvanceClick(2))
            gate.complete(Unit)

            assertThat(server.changes.map { it.first }).containsExactly(1L)
            assertThat(viewModel.state.value.busyOrderId).isNull()
        }

    @Test
    fun closingTheShopUsesTheVersionTheServerHas() =
        runTest(UnconfinedTestDispatcher()) {
            val server = FakeKitchenRemoteDataSource()
            val viewModel = KitchenViewModel(server, FakePushNotifications())

            watch(viewModel)
            run {
                viewModel.onAction(KitchenAction.OnShopOpenChange(false))
                assertThat(viewModel.state.value.isOpen).isFalse()
                viewModel.onAction(KitchenAction.OnShopOpenChange(true))
                assertThat(viewModel.state.value.isOpen).isTrue()
                assertThat(server.shop.version).isEqualTo(3)
            }
        }

    @Test
    fun aRevokedSessionPurgesTheOrdersAndLeavesTheScreen() =
        runTest(UnconfinedTestDispatcher()) {
            val server = FakeKitchenRemoteDataSource(orders = listOf(kitchenOrder(1)))
            val viewModel = KitchenViewModel(server, FakePushNotifications())
            val events = mutableListOf<KitchenEvent>()
            backgroundScope.launch(
                UnconfinedTestDispatcher(testScheduler),
            ) { viewModel.events.collect { events += it } }
            watch(viewModel)
            assertThat(viewModel.state.value.orders.size).isEqualTo(1)

            server.ordersError = DataError.Network.FORBIDDEN
            viewModel.onAction(KitchenAction.OnRetryClick)

            assertThat(
                viewModel.state.value.orders
                    .isEmpty(),
            ).isTrue()
            assertThat(events).containsExactly(KitchenEvent.AccessLost)
        }

    @Test
    fun theShopStateIsUnconfirmedUntilItLoadsAndCanBeRetried() =
        runTest(UnconfinedTestDispatcher()) {
            val server = FakeKitchenRemoteDataSource()
            server.shopError = DataError.Network.NO_INTERNET
            val viewModel = KitchenViewModel(server, FakePushNotifications())
            watch(viewModel)

            assertThat(viewModel.state.value.isShopKnown).isFalse()
            assertThat(viewModel.state.value.isShopFailed).isTrue()
            viewModel.onAction(KitchenAction.OnShopOpenChange(false))
            assertThat(server.shop.isOpen).isTrue()

            server.shopError = null
            viewModel.onAction(KitchenAction.OnShopRetryClick)

            assertThat(viewModel.state.value.isShopKnown).isTrue()
            assertThat(viewModel.state.value.isShopFailed).isFalse()
        }

    @Test
    fun noConnectionWithNoOrdersShowsTheErrorSoItCanBeRetried() =
        runTest(UnconfinedTestDispatcher()) {
            val server = FakeKitchenRemoteDataSource()
            server.ordersError = DataError.Network.NO_INTERNET

            val viewModel = KitchenViewModel(server, FakePushNotifications())
            watch(viewModel)
            run {
                val state = viewModel.state.value
                assertThat(state.error).isNotNull()
                assertThat(state.isOffline).isTrue()
                assertThat(state.isLoading).isFalse()
            }
        }

    @Test
    fun aTappedNotificationOpensTheTabOfItsOrder() =
        runTest(UnconfinedTestDispatcher()) {
            val server =
                FakeKitchenRemoteDataSource(
                    orders = listOf(kitchenOrder(1), kitchenOrder(2, OrderStatus.IN_KITCHEN)),
                )

            val viewModel = KitchenViewModel(server, FakePushNotifications(NotificationStatus.MUTED), pendingFocus = 2)
            watch(viewModel)

            val state = viewModel.state.value
            assertThat(state.selectedTab).isEqualTo(KitchenTab.IN_KITCHEN)
            assertThat(state.focusOrderId).isEqualTo(2L)
            assertThat(state.areNotificationsMuted).isTrue()
        }
}
