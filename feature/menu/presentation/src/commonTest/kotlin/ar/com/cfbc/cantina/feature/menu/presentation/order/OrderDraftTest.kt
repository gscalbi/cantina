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
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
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
        OrderDraft(OrderDrafts(store, sessions)).apply {
            add(line, Money(120_000))
            selectPickup(true)
        }

        val restored = OrderDraft(OrderDrafts(store, sessions)).value

        assertThat(restored.lines).isEqualTo(listOf(line))
        assertThat(restored.isPickup).isEqualTo(true)
        assertThat(restored.deliveryFee).isEqualTo(Money(120_000))
    }

    @Test
    fun editedLineReplacesTheOldOneInPlace() {
        val store = InMemoryOrderDraftStore()
        val draft = OrderDraft(OrderDrafts(store, sessions))
        draft.add(line, Money.Zero)
        draft.add(line.copy(quantity = 1), Money.Zero)

        val index = draft.replace(0, line.copy(selectedOptions = mapOf("garnish" to "fries"), quantity = 3), Money.Zero)

        assertThat(index).isEqualTo(0)
        assertThat(
            OrderDraft(OrderDrafts(store, sessions))
                .value.lines
                .map { it.quantity },
        ).isEqualTo(listOf(3, 1))
        assertThat(
            OrderDraft(OrderDrafts(store, sessions))
                .value.lines[0]
                .selectedOptions,
        ).isEqualTo(mapOf("garnish" to "fries"))
    }

    @Test
    fun emptyOrderClearsWhatWasSaved() {
        val store = InMemoryOrderDraftStore()
        val draft = OrderDraft(OrderDrafts(store, sessions))
        draft.add(line, Money.Zero)
        draft.remove(0)

        assertThat(store.value).isNull()
    }

    @Test
    fun unreadableSavedOrderStartsEmpty() {
        val draft = OrderDraft(OrderDrafts(InMemoryOrderDraftStore("{no es un pedido"), sessions))

        assertThat(draft.value.lines).isEmpty()
    }

    @Test
    fun changeNotSavedToDiskIsNotAppliedNorReported() {
        val store = InMemoryOrderDraftStore()
        val draft = OrderDraft(OrderDrafts(store, sessions))
        draft.add(line, Money.Zero)
        store.diskFull = true

        val index = draft.add(line, Money.Zero)

        assertThat(index).isNull()
        assertThat(draft.value.lines).isEqualTo(listOf(line))
        assertThat(OrderDraft(OrderDrafts(store, sessions)).value.lines).isEqualTo(listOf(line))
    }

    @Test
    fun quickButtonsNeverTouchTheNoteAndRemoveFromTheLastLine() {
        val drink = Product("agua", "Agua", "", Money(190_000), true, emptyList())
        val draft = OrderDraft(OrderDrafts(InMemoryOrderDraftStore(), sessions))
        draft.add(OrderLine(drink, emptyMap(), "Fría", 1), Money.Zero)

        draft.quickAdd(drink, Money.Zero)
        draft.quickAdd(drink, Money.Zero)
        assertThat(
            draft.value.lines
                .map { it.note to it.quantity },
        ).isEqualTo(listOf("Fría" to 1, "" to 2))

        repeat(3) { draft.quickRemove("agua") }
        assertThat(draft.value.lines).isEmpty()
    }

    /** La app abierta de nuevo sobre lo que quedó en el teléfono. */
    private inner class Phone(
        store: InMemoryOrderDraftStore,
    ) {
        private val drafts = OrderDrafts(store, sessions)
        val draft = OrderDraft(drafts)
        val data = LocalOrderData(drafts, InMemoryActiveOrderStore(), InMemoryPendingOrderStore())
        val lines get() = draft.value.lines

        fun signIn(userId: Long) {
            sessions.signInAs(userId)
            data.signIn(userId)
        }
    }

    private val guestLine = line.copy(note = "Del invitado")

    @Test
    fun whatWasArmedBeforeSigningInIsKeptAndSigningOutEmptiesIt() {
        val store = InMemoryOrderDraftStore()
        val phone = Phone(store)
        phone.draft.add(line, Money.Zero)

        phone.signIn(Accounts.CUSTOMER_ID)
        assertThat(phone.lines).isEqualTo(listOf(line))

        phone.data.signOut(Accounts.CUSTOMER_ID)
        assertThat(store.value).isNull()
        assertThat(phone.lines).isEmpty()
    }

    @Test
    fun anExpiredSessionHidesTheOrderUntilTheSameAccountReturnsAndTheGuestKeepsTheirs() =
        runTest {
            val afterReturning =
                listOf(Accounts.CUSTOMER_ID to listOf(line, guestLine), Accounts.OTHER_ID to listOf(guestLine))
            for ((next, expected) in afterReturning) {
                val store = InMemoryOrderDraftStore()
                sessions.signInAs(Accounts.CUSTOMER_ID)
                val phone = Phone(store)
                phone.draft.add(line, Money.Zero)

                sessions.signInAs(null)
                assertThat(phone.lines).isEmpty()
                assertThat(
                    phone.draft.state
                        .first()
                        .lines,
                ).isEmpty()
                assertThat(phone.draft.isHidingOrder).isEqualTo(true)

                Phone(store).draft.add(guestLine, Money.Zero)
                val reopened = Phone(store)
                assertThat(reopened.lines).isEqualTo(listOf(guestLine))
                reopened.signIn(next)

                assertThat(reopened.lines).isEqualTo(expected)
                assertThat(reopened.draft.isHidingOrder).isEqualTo(false)
                assertThat(Phone(store).lines).isEqualTo(expected)
                // Lo de la primera cuenta no queda guardado para nadie más.
                assertThat(store.value.orEmpty().contains("Sin sal")).isEqualTo(next == Accounts.CUSTOMER_ID)
            }
        }

    @Test
    fun aLateSignOutOrDeletionDoesNotTouchTheOrderOfWhoSignedInLater() {
        val phone = Phone(InMemoryOrderDraftStore())
        phone.signIn(Accounts.OTHER_ID)
        phone.draft.add(line, Money.Zero)

        phone.data.signOut(Accounts.CUSTOMER_ID)
        phone.data.clear(Accounts.CUSTOMER_ID)

        assertThat(phone.lines).isEqualTo(listOf(line))
    }

    /** La versión anterior de la app no guardaba de quién era el pedido. */
    @Test
    fun anOrderSavedWithoutOwnerIsLeftToTheOpenSessionEvenIfItExpiresAndTheAppIsClosed() {
        val store = InMemoryOrderDraftStore()
        Phone(store).draft.add(line, Money.Zero)
        sessions.signInAs(Accounts.CUSTOMER_ID)
        Phone(store)
        sessions.signInAs(null)

        val reopened = Phone(store)
        assertThat(reopened.lines).isEmpty()
        reopened.signIn(Accounts.OTHER_ID)

        assertThat(reopened.lines).isEmpty()
    }

    @Test
    fun ifTheDiskFailsTheOrderOfTheAccountThatLeftIsStillNeverShown() {
        val store = InMemoryOrderDraftStore()
        sessions.signInAs(Accounts.CUSTOMER_ID)
        val phone = Phone(store)
        phone.draft.add(line, Money.Zero)
        store.diskFull = true

        phone.data.signOut(Accounts.CUSTOMER_ID)
        assertThat(phone.lines).isEmpty()

        phone.signIn(Accounts.OTHER_ID)
        assertThat(phone.lines).isEmpty()
        assertThat(Phone(store).lines).isEmpty()
    }
}
