package ar.com.cfbc.cantina.feature.menu.presentation.order

import ar.com.cfbc.cantina.core.domain.Money
import ar.com.cfbc.cantina.feature.menu.domain.OptionGroup
import ar.com.cfbc.cantina.feature.menu.domain.OrderLine
import ar.com.cfbc.cantina.feature.menu.domain.Product
import ar.com.cfbc.cantina.feature.menu.domain.ProductOption
import ar.com.cfbc.cantina.feature.menu.presentation.Accounts
import ar.com.cfbc.cantina.feature.menu.presentation.FakeSessionStorage
import ar.com.cfbc.cantina.feature.menu.presentation.InMemoryActiveOrderStore
import ar.com.cfbc.cantina.feature.menu.presentation.InMemoryPendingOrderStore
import assertk.assertThat
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isNull
import kotlin.test.Test

private class InMemoryOrderDraftStore(
    var value: String? = null,
    var diskFull: Boolean = false,
) : OrderDraftStore {
    override fun read() = value

    override fun write(value: String?): Boolean {
        if (diskFull) return false
        this.value = value
        return true
    }
}

class OrderDraftTest {
    private val sessions = FakeSessionStorage(userId = null)
    private val milanesa =
        Product(
            id = "milanesa",
            name = "Milanesa",
            description = "Con guarnición",
            price = Money(1_000_000),
            inStock = true,
            optionGroups =
                listOf(
                    OptionGroup(
                        id = "garnish",
                        name = "Guarnición",
                        options =
                            listOf(
                                ProductOption("fries", "Papas fritas", Money.Zero),
                                ProductOption("mash", "Puré", Money(50_000)),
                            ),
                    ),
                ),
        )
    private val line = OrderLine(milanesa, mapOf("garnish" to "mash"), "Sin sal", 2)

    @Test
    fun orderSurvivesTheAppBeingKilled() {
        val store = InMemoryOrderDraftStore()
        OrderDraft(store, sessions).apply {
            add(line, Money(120_000))
            selectPickup(true)
        }

        val restored = OrderDraft(store, sessions).state.value

        assertThat(restored.lines).isEqualTo(listOf(line))
        assertThat(restored.isPickup).isEqualTo(true)
        assertThat(restored.deliveryFee).isEqualTo(Money(120_000))
    }

    @Test
    fun editedLineReplacesTheOldOneInPlace() {
        val store = InMemoryOrderDraftStore()
        val draft = OrderDraft(store, sessions)
        draft.add(line, Money.Zero)
        draft.add(line.copy(quantity = 1), Money.Zero)

        val index = draft.replace(0, line.copy(selectedOptions = mapOf("garnish" to "fries"), quantity = 3), Money.Zero)

        assertThat(index).isEqualTo(0)
        assertThat(
            OrderDraft(store, sessions)
                .state.value.lines
                .map { it.quantity },
        ).isEqualTo(listOf(3, 1))
        assertThat(
            OrderDraft(store, sessions)
                .state.value.lines[0]
                .selectedOptions,
        ).isEqualTo(mapOf("garnish" to "fries"))
    }

    @Test
    fun emptyOrderClearsWhatWasSaved() {
        val store = InMemoryOrderDraftStore()
        val draft = OrderDraft(store, sessions)
        draft.add(line, Money.Zero)
        draft.remove(0)

        assertThat(store.value).isNull()
    }

    @Test
    fun unreadableSavedOrderStartsEmpty() {
        val draft = OrderDraft(InMemoryOrderDraftStore("{no es un pedido"), sessions)

        assertThat(draft.state.value.lines).isEmpty()
    }

    @Test
    fun changeNotSavedToDiskIsNotAppliedNorReported() {
        val store = InMemoryOrderDraftStore()
        val draft = OrderDraft(store, sessions)
        draft.add(line, Money.Zero)
        store.diskFull = true

        val index = draft.add(line, Money.Zero)

        assertThat(index).isNull()
        assertThat(draft.state.value.lines).isEqualTo(listOf(line))
        assertThat(OrderDraft(store, sessions).state.value.lines).isEqualTo(listOf(line))
    }

    @Test
    fun quickButtonsNeverTouchTheNoteAndRemoveFromTheLastLine() {
        val drink = Product("agua", "Agua", "", Money(190_000), true, emptyList())
        val draft = OrderDraft(InMemoryOrderDraftStore(), sessions)
        draft.add(OrderLine(drink, emptyMap(), "Fría", 1), Money.Zero)

        draft.quickAdd(drink, Money.Zero)
        draft.quickAdd(drink, Money.Zero)
        assertThat(
            draft.state.value.lines
                .map { it.note to it.quantity },
        ).isEqualTo(listOf("Fría" to 1, "" to 2))

        repeat(3) { draft.quickRemove("agua") }
        assertThat(draft.state.value.lines).isEmpty()
    }

    private fun dataOf(draft: OrderDraft) =
        LocalOrderData(draft, InMemoryActiveOrderStore(), InMemoryPendingOrderStore())

    private fun OrderDraft.signIn(userId: Long) {
        dataOf(this).signIn(userId)
        sessions.signInAs(userId)
    }

    @Test
    fun whatWasArmedBeforeSigningInIsKeptAndSigningOutEmptiesIt() {
        val store = InMemoryOrderDraftStore()
        val draft = OrderDraft(store, sessions)
        draft.add(line, Money.Zero)

        draft.signIn(Accounts.CUSTOMER_ID)
        assertThat(draft.state.value.lines).isEqualTo(listOf(line))

        dataOf(draft).signOut(Accounts.CUSTOMER_ID)
        assertThat(store.value).isNull()
        assertThat(draft.state.value.lines).isEmpty()
    }

    @Test
    fun afterTheSessionExpiresOnlyTheSameAccountGetsTheOrderBackEvenIfTheAppWasClosed() {
        for ((next, expected) in listOf(Accounts.CUSTOMER_ID to listOf(line, line), Accounts.OTHER_ID to emptyList())) {
            val store = InMemoryOrderDraftStore()
            sessions.signInAs(Accounts.CUSTOMER_ID)
            OrderDraft(store, sessions).add(line, Money.Zero)
            sessions.signInAs(null)

            // Lo que se suma sin sesión no le cambia el dueño.
            OrderDraft(store, sessions).add(line, Money.Zero)
            val reopened = OrderDraft(store, sessions)
            reopened.signIn(next)

            assertThat(reopened.state.value.lines).isEqualTo(expected)
        }
    }

    @Test
    fun aLateSignOutOrDeletionDoesNotTouchTheOrderOfWhoSignedInLater() {
        val draft = OrderDraft(InMemoryOrderDraftStore(), sessions)
        draft.signIn(Accounts.OTHER_ID)
        draft.add(line, Money.Zero)

        dataOf(draft).run {
            signOut(Accounts.CUSTOMER_ID)
            clear(Accounts.CUSTOMER_ID)
        }

        assertThat(draft.state.value.lines).isEqualTo(listOf(line))
    }

    /** La versión anterior de la app no guardaba de quién era el pedido. */
    @Test
    fun anOrderSavedWithoutOwnerBelongsToTheOpenSession() {
        val store = InMemoryOrderDraftStore()
        OrderDraft(store, sessions).add(line, Money.Zero)
        sessions.signInAs(Accounts.CUSTOMER_ID)

        val updated = OrderDraft(store, sessions)
        sessions.signInAs(null)
        updated.signIn(Accounts.OTHER_ID)

        assertThat(updated.state.value.lines).isEmpty()
    }
}
