package ar.com.cfbc.cantina.feature.menu.presentation.order

import ar.com.cfbc.cantina.feature.menu.domain.OrderStatus
import ar.com.cfbc.cantina.feature.menu.presentation.Accounts
import ar.com.cfbc.cantina.feature.menu.presentation.FakeSessionStorage
import ar.com.cfbc.cantina.feature.menu.presentation.InMemoryActiveOrderStore
import ar.com.cfbc.cantina.feature.menu.presentation.placedOrder
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.Test

class ActiveOrderTest {
    private val sessions = FakeSessionStorage()
    private val store = InMemoryActiveOrderStore()
    private val activeOrder = ActiveOrder(store, sessions)

    @Test
    fun anotherAccountDoesNotSeeTheOrderAndTheOwnerGetsItBack() =
        runTest {
            activeOrder.set(7)
            val order = placedOrder(status = OrderStatus.IN_KITCHEN)
            activeOrder.report(order)
            assertThat(activeOrder.followed.first()).isEqualTo(FollowedOrder(7, order))

            sessions.signInAs(Accounts.OTHER_ID)
            assertThat(activeOrder.followed.first()).isNull()

            sessions.signInAs(Accounts.CUSTOMER_ID)
            assertThat(activeOrder.followed.first()?.id).isEqualTo(7)
        }

    @Test
    fun theOtherAccountCannotClearOrReplaceTheOwnersOrder() =
        runTest {
            activeOrder.set(7)
            sessions.signInAs(Accounts.OTHER_ID)

            // Una consulta en vuelo del primer pedido, o un 404 para otra cuenta, no puede soltarlo.
            activeOrder.clear(7)
            activeOrder.set(9)
            assertThat(activeOrder.followed.first()?.id).isEqualTo(9)

            sessions.signInAs(Accounts.CUSTOMER_ID)
            assertThat(activeOrder.followed.first()?.id).isEqualTo(7)
        }

    @Test
    fun withoutASessionThereIsNothingToFollow() =
        runTest {
            activeOrder.set(7)
            sessions.signInAs(null)

            assertThat(activeOrder.followed.first()).isNull()
        }

    @Test
    fun aReassignedEmailDoesNotGiveTheNewUserTheOldOrder() =
        runTest {
            activeOrder.set(7)

            sessions.signInAs(Accounts.OTHER_ID, email = Accounts.EMAIL)

            assertThat(activeOrder.followed.first()).isNull()
            activeOrder.clear(7)
            sessions.signInAs(Accounts.CUSTOMER_ID)
            assertThat(activeOrder.followed.first()?.id).isEqualTo(7)
        }
}
