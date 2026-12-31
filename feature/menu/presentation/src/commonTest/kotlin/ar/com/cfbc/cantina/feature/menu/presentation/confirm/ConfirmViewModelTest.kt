package ar.com.cfbc.cantina.feature.menu.presentation.confirm

import androidx.lifecycle.SavedStateHandle
import ar.com.cfbc.cantina.core.domain.AccountError
import ar.com.cfbc.cantina.core.domain.AccountProblem
import ar.com.cfbc.cantina.core.domain.ContactKind
import ar.com.cfbc.cantina.core.domain.CurrentAccount
import ar.com.cfbc.cantina.core.domain.DataError
import ar.com.cfbc.cantina.core.domain.Money
import ar.com.cfbc.cantina.core.domain.Result
import ar.com.cfbc.cantina.core.domain.SavedContact
import ar.com.cfbc.cantina.feature.menu.domain.Menu
import ar.com.cfbc.cantina.feature.menu.domain.MenuRemoteDataSource
import ar.com.cfbc.cantina.feature.menu.domain.OrderProblem
import ar.com.cfbc.cantina.feature.menu.domain.OrderQuote
import ar.com.cfbc.cantina.feature.menu.domain.QuotedLine
import ar.com.cfbc.cantina.feature.menu.domain.SubmitOrderError
import ar.com.cfbc.cantina.feature.menu.presentation.Accounts
import ar.com.cfbc.cantina.feature.menu.presentation.AguaLine
import ar.com.cfbc.cantina.feature.menu.presentation.FakeAccountRemoteDataSource
import ar.com.cfbc.cantina.feature.menu.presentation.FakeOrderRemoteDataSource
import ar.com.cfbc.cantina.feature.menu.presentation.FakeSessionStorage
import ar.com.cfbc.cantina.feature.menu.presentation.InMemoryActiveOrderStore
import ar.com.cfbc.cantina.feature.menu.presentation.InMemoryOrderDraftStore
import ar.com.cfbc.cantina.feature.menu.presentation.InMemoryPendingOrderStore
import ar.com.cfbc.cantina.feature.menu.presentation.MilanesaLine
import ar.com.cfbc.cantina.feature.menu.presentation.order.ActiveOrder
import ar.com.cfbc.cantina.feature.menu.presentation.order.Celebration
import ar.com.cfbc.cantina.feature.menu.presentation.order.ContactSaveFailure
import ar.com.cfbc.cantina.feature.menu.presentation.order.ContactSaver
import ar.com.cfbc.cantina.feature.menu.presentation.order.OrderDraft
import ar.com.cfbc.cantina.feature.menu.presentation.order.OrderDrafts
import ar.com.cfbc.cantina.feature.menu.presentation.order.PendingOrder
import ar.com.cfbc.cantina.feature.menu.presentation.placedOrder
import assertk.assertThat
import assertk.assertions.doesNotContain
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
    private var menuResult: Result<Menu, DataError.Network> = Result.Success(Menu(true, Money.Zero, emptyList()))
    private val menu =
        object : MenuRemoteDataSource {
            override val latest: Menu? = null

            override suspend fun getMenu() = menuResult
        }
    private val sessions = FakeSessionStorage()
    private val draft = OrderDraft(OrderDrafts(InMemoryOrderDraftStore(), sessions))
    private val activeOrderStore = InMemoryActiveOrderStore()
    private val activeOrder = ActiveOrder(activeOrderStore, sessions)
    private val pendingStore = InMemoryPendingOrderStore()
    private val pendingOrder = PendingOrder(pendingStore, sessions)

    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private val accounts = FakeAccountRemoteDataSource()
    private val currentAccount = CurrentAccount(accounts, sessions)
    private val contactSaver = ContactSaver(currentAccount, sessions)

    private fun viewModel(): ConfirmViewModel {
        draft.add(MilanesaLine, Money(120_000))
        return newScreen()
    }

    private fun newScreen() =
        ConfirmViewModel(
            draft,
            server,
            activeOrder,
            pendingOrder,
            SavedStateHandle(),
            menu,
            Celebration(),
            currentAccount,
            contactSaver,
        )

    private val home = SavedContact(1, "Casa", "San Martín 124", "Portón verde", isDefault = true)
    private val work = SavedContact(2, "Trabajo", "Belgrano 300", null, isDefault = false)
    private val cell = SavedContact(1, "Mi celular", "000 000-0000", null, isDefault = true)

    private fun saveInAccount() {
        accounts.account = accounts.account.copy(addresses = listOf(home, work), phones = listOf(cell))
    }

    private fun ConfirmViewModel.confirm() {
        server.createResults += Result.Success(placedOrder())
        onAction(ConfirmAction.OnConfirmClick)
    }

    private fun ConfirmViewModel.fill(
        address: String = "San Martín 124",
        phone: String = "000 000-0000",
    ) {
        onAction(ConfirmAction.OnAddressChange(address))
        onAction(ConfirmAction.OnPhoneChange(phone))
    }

    @Test
    fun cutBeforeTheServerSavedItKeepsDataAndRetryChecksTheKeyThenSendsAgain() =
        runTest {
            val viewModel = viewModel()
            viewModel.fill()
            viewModel.onAction(ConfirmAction.OnTenderChange("30000"))
            server.createResults += Result.Failure(SubmitOrderError.Network(DataError.Network.NO_INTERNET))
            server.createResults += Result.Success(placedOrder())
            server.findResults += Result.Success(null)

            viewModel.onAction(ConfirmAction.OnConfirmClick)

            val failed = viewModel.state.value
            assertThat(failed.sendError).isNotNull()
            assertThat(failed.isSubmitting).isEqualTo(false)
            assertThat(failed.address).isEqualTo("San Martín 124")
            assertThat(failed.phone).isEqualTo("000 000-0000")
            assertThat(failed.tender).isEqualTo("30000")
            assertThat(pendingStore.values).hasSize(1)

            val events = mutableListOf<ConfirmEvent>()
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.events.toList(events) }
            viewModel.onAction(ConfirmAction.OnConfirmClick)

            assertThat(events).isEqualTo(listOf(ConfirmEvent.OrderPlaced(7)))
            assertThat(server.lookups).isEqualTo(listOf(server.submissions[0].idempotencyKey))
            assertThat(server.submissions).hasSize(2)
            assertThat(server.submissions[0].tender).isEqualTo(Money(3_000_000))
            assertThat(draft.value.lines).isEmpty()
            assertThat(activeOrderStore.orders[Accounts.CUSTOMER_OWNER]).isEqualTo(7L)
            assertThat(pendingStore.values).isEmpty()
        }

    @Test
    fun cutBeforeTheServerSavedItThenEditingSendsTheEditedDataAndNotTheOldOnes() =
        runTest {
            val viewModel = viewModel()
            viewModel.fill()
            server.createResults += Result.Failure(SubmitOrderError.Network(DataError.Network.REQUEST_TIMEOUT))
            server.createResults += Result.Success(placedOrder())
            server.findResults += Result.Success(null)
            viewModel.onAction(ConfirmAction.OnConfirmClick)

            viewModel.onAction(ConfirmAction.OnPhoneChange("111 111-1111"))
            viewModel.onAction(ConfirmAction.OnDeliveryModeSelect(isPickup = true))
            viewModel.onAction(ConfirmAction.OnConfirmClick)

            assertThat(server.submissions).hasSize(2)
            assertThat(server.submissions[1].phone).isEqualTo("111 111-1111")
            assertThat(server.submissions[1].isPickup).isEqualTo(true)
            assertThat(server.submissions[1].idempotencyKey == server.submissions[0].idempotencyKey).isEqualTo(false)
            assertThat(draft.value.lines).isEmpty()
        }

    @Test
    fun lostResponseAfterTheServerSavedItRecoversThatOrderKeepsTheEditsAndNeverCreatesAnother() =
        runTest {
            val first = viewModel()
            first.fill()
            server.createResults += Result.Failure(SubmitOrderError.Network(DataError.Network.REQUEST_TIMEOUT))
            first.onAction(ConfirmAction.OnConfirmClick)

            // Sale de Confirmar, vuelve, y cambia el pedido: pantalla nueva con otro teléfono y otro plato.
            val second = newScreen()
            assertThat(second.state.value.sendError).isNotNull()
            second.fill(phone = "111 111-1111")
            draft.add(AguaLine, Money(120_000))
            server.findResults += Result.Success(placedOrder())
            val events = mutableListOf<ConfirmEvent>()
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { second.events.toList(events) }

            second.onAction(ConfirmAction.OnConfirmClick)

            assertThat(events).isEqualTo(listOf(ConfirmEvent.OrderPlaced(7)))
            assertThat(server.submissions).hasSize(1)
            assertThat(server.lookups).isEqualTo(listOf(server.submissions[0].idempotencyKey))
            assertThat(pendingStore.values).isEmpty()
            assertThat(activeOrderStore.orders[Accounts.CUSTOMER_OWNER]).isEqualTo(7L)
            // Lo que se editó después no se borra.
            assertThat(draft.value.lines).hasSize(2)
        }

    @Test
    fun whenItCannotBeCheckedNothingNewIsCreated() =
        runTest {
            val viewModel = viewModel()
            viewModel.fill()
            server.createResults += Result.Failure(SubmitOrderError.Network(DataError.Network.REQUEST_TIMEOUT))
            server.findResults += Result.Failure(DataError.Network.NO_INTERNET)
            viewModel.onAction(ConfirmAction.OnConfirmClick)

            viewModel.onAction(ConfirmAction.OnConfirmClick)

            assertThat(server.submissions).hasSize(1)
            assertThat(viewModel.state.value.sendError).isNotNull()
            assertThat(pendingStore.values).hasSize(1)
        }

    @Test
    fun ifTheAttemptCannotBeSavedNothingIsSentAndTheFormIsKept() =
        runTest {
            pendingStore.failWrites = true
            val viewModel = viewModel()
            viewModel.fill()

            viewModel.onAction(ConfirmAction.OnConfirmClick)

            assertThat(server.submissions).isEmpty()
            assertThat(viewModel.state.value.sendError).isNotNull()
            assertThat(viewModel.state.value.isSubmitting).isEqualTo(false)
            assertThat(viewModel.state.value.phone).isEqualTo("000 000-0000")
            assertThat(draft.value.lines).hasSize(1)
        }

    @Test
    fun anotherAccountDoesNotInheritThePendingOrderEvenWithTheSameEmail() =
        runTest {
            val viewModel = viewModel()
            viewModel.fill()
            server.createResults += Result.Failure(SubmitOrderError.Network(DataError.Network.REQUEST_TIMEOUT))
            viewModel.onAction(ConfirmAction.OnConfirmClick)

            // Queda en el teléfono al cerrar sesión: sin datos personales.
            assertThat(pendingStore.values.values.single()).doesNotContain("San Martín 124")
            assertThat(pendingStore.values.values.single()).doesNotContain("000 000-0000")
            sessions.signInAs(Accounts.OTHER_ID)

            assertThat(pendingOrder.current()).isNull()
            sessions.signInAs(Accounts.CUSTOMER_ID)
            assertThat(pendingOrder.current()).isNotNull()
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
            assertThat(changes!!.changed.map { it.formattedNewUnitPrice }).isEqualTo(listOf("$\u00A011.500", null))
            assertThat(changes.remaining).hasSize(1)
            assertThat(changes.formattedNewTotal).isEqualTo("$\u00A024.500")

            viewModel.onAction(ConfirmAction.OnAcceptChangesClick)

            assertThat(viewModel.state.value.changes).isNull()
            assertThat(
                draft.value.lines
                    .map { it.product.id },
            ).isEqualTo(listOf("mila"))
            assertThat(draft.value.fee).isEqualTo(Money(150_000))
            assertThat(draft.value.subtotal).isEqualTo(Money(2_300_000))
        }

    @Test
    fun aNewDeliveryFeeAloneIsShownBeforeOrdering() =
        runTest {
            val viewModel = viewModel()
            viewModel.fill()
            val quote = OrderQuote(listOf(QuotedLine(Money(1_050_000), true)), deliveryFee = Money(150_000))
            server.createResults += Result.Failure(SubmitOrderError.Refused(OrderProblem.PRICE_CHANGED, quote))

            viewModel.onAction(ConfirmAction.OnConfirmClick)

            val changes = viewModel.state.value.changes!!
            assertThat(changes.changed).isEmpty()
            assertThat(changes.formattedPreviousTotal).isEqualTo("$\u00A022.200")
            assertThat(changes.formattedNewTotal).isEqualTo("$\u00A022.500")
            viewModel.onAction(ConfirmAction.OnAcceptChangesClick)
            assertThat(draft.value.fee).isEqualTo(Money(150_000))
        }

    @Test
    fun acceptingWhenEverythingSoldOutLeavesTheOrderEmptySoSoldOutDishesDoNotComeBack() =
        runTest {
            val viewModel = viewModel()
            viewModel.fill()
            val quote = OrderQuote(listOf(QuotedLine(Money(1_050_000), false)), Money(120_000))
            server.createResults += Result.Failure(SubmitOrderError.Refused(OrderProblem.OUT_OF_STOCK, quote))
            viewModel.onAction(ConfirmAction.OnConfirmClick)
            assertThat(
                viewModel.state.value.changes!!
                    .remaining,
            ).isEmpty()

            // «Volver a la carta» aplica la revisión vacía antes de navegar.
            viewModel.onAction(ConfirmAction.OnAcceptChangesClick)

            assertThat(draft.value.lines).isEmpty()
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

    @Test
    fun confirmingBeforeKnowingThePaymentMethodsNeverSendsACashOrderNobodyChose() =
        runTest {
            menuResult = Result.Failure(DataError.Network.NO_INTERNET)
            val viewModel = viewModel()
            viewModel.fill()

            viewModel.onAction(ConfirmAction.OnConfirmClick)

            assertThat(viewModel.state.value.sendError).isNotNull()
            assertThat(server.submissions).isEmpty()

            menuResult = Result.Success(Menu(true, Money.Zero, emptyList(), acceptsMercadoPago = true))
            viewModel.onAction(ConfirmAction.OnConfirmClick)

            assertThat(viewModel.state.value.payOnline).isEqualTo(true)
            assertThat(viewModel.state.value.isSubmitting).isEqualTo(false)
            assertThat(server.submissions).isEmpty()

            server.createResults += Result.Success(placedOrder())
            viewModel.onAction(ConfirmAction.OnConfirmClick)

            assertThat(server.submissions.single().payOnline).isEqualTo(true)
        }

    @Test
    fun theFirstOrderSavesItsDataAndTheSecondIsSentWithoutTyping() =
        runTest {
            val first = viewModel()
            first.fill()
            first.onAction(ConfirmAction.OnInstructionsChange(" Portón verde "))
            first.confirm()

            val second = viewModel()
            assertThat(second.state.value.savedAddress).isNotNull()
            assertThat(second.state.value.isTypingAddress).isEqualTo(false)
            assertThat(second.state.value.newContactsText()).isNull()
            second.confirm()

            assertThat(server.submissions).hasSize(2)
            assertThat(server.submissions[1].copy(idempotencyKey = ""))
                .isEqualTo(server.submissions[0].copy(idempotencyKey = ""))
            assertThat(server.submissions[1].deliveryInstructions).isEqualTo("Portón verde")
            assertThat(accounts.account.addresses.map { it.label }).isEqualTo(listOf("Casa"))
            assertThat(accounts.account.phones.map { it.label }).isEqualTo(listOf("Mi celular"))
        }

    @Test
    fun onlyDataThatIsNotSavedIsOfferedAndSavingAddsWithoutTouchingTheDefault() =
        runTest {
            saveInAccount()
            val viewModel = viewModel()
            viewModel.onAction(ConfirmAction.OnOtherContactClick(ContactKind.ADDRESS))
            viewModel.fill(address = " san  MARTÍN 124", phone = "0000000000")
            viewModel.onAction(ConfirmAction.OnInstructionsChange("PORTÓN verde "))
            assertThat(viewModel.state.value.newContacts()).isEmpty()

            viewModel.onAction(ConfirmAction.OnInstructionsChange("Tocar timbre"))
            assertThat(
                viewModel.state.value
                    .newContacts()
                    .keys,
            ).isEqualTo(setOf(ContactKind.ADDRESS))
            // Retirando no se usa la dirección: no se ofrece guardarla.
            viewModel.onAction(ConfirmAction.OnDeliveryModeSelect(isPickup = true))
            assertThat(viewModel.state.value.newContacts()).isEmpty()
            viewModel.onAction(ConfirmAction.OnDeliveryModeSelect(isPickup = false))
            viewModel.confirm()

            assertThat(accounts.account.addresses.take(2)).isEqualTo(listOf(home, work))
            assertThat(accounts.account.addresses[2].instructions).isEqualTo("Tocar timbre")
            assertThat(accounts.account.addresses[2].isDefault).isEqualTo(false)
            assertThat(accounts.account.phones).isEqualTo(listOf(cell))
        }

    @Test
    fun withSavingOffTheDataIsOnlyForThatOrder() =
        runTest {
            saveInAccount()
            val before = accounts.account
            val viewModel = viewModel()
            viewModel.fill(address = "Mitre 50", phone = "111 111-1111")
            viewModel.onAction(ConfirmAction.OnSaveForNextChange(false))
            viewModel.confirm()

            assertThat(server.submissions.single().address).isEqualTo("Mitre 50")
            assertThat(accounts.account).isEqualTo(before)
            assertThat(newScreen().state.value.address).isEqualTo(home.value)
        }

    @Test
    fun ifSavingFailsTheOrderGoesOutAndTheReasonIsKeptForThatOrder() =
        runTest {
            accounts.saveError = AccountError.Refused(AccountProblem.LIMIT_REACHED)
            val viewModel = viewModel()
            viewModel.fill()
            viewModel.confirm()

            assertThat(activeOrderStore.orders[Accounts.CUSTOMER_OWNER]).isEqualTo(7L)
            assertThat(draft.value.lines).isEmpty()
            assertThat(contactSaver.failure.value).isEqualTo(ContactSaveFailure(7, isListFull = true))
        }

    @Test
    fun aLateAccountNeverReplacesWhatWasTyped() =
        runTest {
            saveInAccount()
            accounts.getError = AccountError.Network(DataError.Network.NO_INTERNET)
            val viewModel = viewModel()
            assertThat(viewModel.state.value.isLoadingContacts).isEqualTo(false)
            viewModel.onAction(ConfirmAction.OnAddressChange("Mitre 50"))

            accounts.getError = null
            currentAccount.refresh()

            assertThat(viewModel.state.value.address).isEqualTo("Mitre 50")
            assertThat(viewModel.state.value.phone).isEqualTo(cell.value)
        }
}
