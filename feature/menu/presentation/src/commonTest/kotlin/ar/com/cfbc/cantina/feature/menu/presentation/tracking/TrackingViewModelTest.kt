package ar.com.cfbc.cantina.feature.menu.presentation.tracking

import ar.com.cfbc.cantina.core.domain.DataError
import ar.com.cfbc.cantina.core.domain.Money
import ar.com.cfbc.cantina.core.domain.Result
import ar.com.cfbc.cantina.feature.menu.domain.Menu
import ar.com.cfbc.cantina.feature.menu.domain.MenuRemoteDataSource
import ar.com.cfbc.cantina.feature.menu.domain.OrderStatus
import ar.com.cfbc.cantina.feature.menu.presentation.Accounts
import ar.com.cfbc.cantina.feature.menu.presentation.FakeOrderRemoteDataSource
import ar.com.cfbc.cantina.feature.menu.presentation.FakeSessionStorage
import ar.com.cfbc.cantina.feature.menu.presentation.InMemoryActiveOrderStore
import ar.com.cfbc.cantina.feature.menu.presentation.InMemoryOrderDraftStore
import ar.com.cfbc.cantina.feature.menu.presentation.order.ActiveOrder
import ar.com.cfbc.cantina.feature.menu.presentation.order.OrderDraft
import ar.com.cfbc.cantina.feature.menu.presentation.placedOrder
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isNull
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.Test

@OptIn(ExperimentalCoroutinesApi::class)
class TrackingViewModelTest {
    private val server = FakeOrderRemoteDataSource()
    private val store = InMemoryActiveOrderStore().apply { orders[Accounts.CUSTOMER_OWNER] = 7 }
    private val activeOrder = ActiveOrder(store, FakeSessionStorage())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.viewModel(): TrackingViewModel {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val menu =
            object : MenuRemoteDataSource {
                override suspend fun getMenu() = Result.Success(Menu(true, Money.Zero, emptyList()))
            }
        return TrackingViewModel(7, server, activeOrder, menu, OrderDraft(InMemoryOrderDraftStore()))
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
