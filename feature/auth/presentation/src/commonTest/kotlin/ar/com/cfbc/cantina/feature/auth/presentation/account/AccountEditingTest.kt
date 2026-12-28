package ar.com.cfbc.cantina.feature.auth.presentation.account

import androidx.lifecycle.SavedStateHandle
import ar.com.cfbc.cantina.core.domain.AccountError
import ar.com.cfbc.cantina.core.domain.AccountProblem
import ar.com.cfbc.cantina.core.domain.AuthSession
import ar.com.cfbc.cantina.core.domain.ContactKind
import ar.com.cfbc.cantina.core.domain.CurrentAccount
import ar.com.cfbc.cantina.core.domain.DataError
import ar.com.cfbc.cantina.core.domain.LocalAccountData
import ar.com.cfbc.cantina.core.domain.Result
import ar.com.cfbc.cantina.core.domain.Role
import ar.com.cfbc.cantina.core.domain.SessionStorage
import ar.com.cfbc.cantina.core.domain.SignInProvider
import ar.com.cfbc.cantina.core.presentation.UiText
import ar.com.cfbc.cantina.core.presentation.toUiText
import ar.com.cfbc.cantina.feature.auth.presentation.account.contact.ContactAction
import ar.com.cfbc.cantina.feature.auth.presentation.account.contact.ContactEvent
import ar.com.cfbc.cantina.feature.auth.presentation.account.contact.ContactViewModel
import ar.com.cfbc.cantina.feature.auth.presentation.account.delete.DeleteAccountAction
import ar.com.cfbc.cantina.feature.auth.presentation.account.delete.DeleteAccountEvent
import ar.com.cfbc.cantina.feature.auth.presentation.account.delete.DeleteAccountViewModel
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isNotNull
import assertk.assertions.isNull
import assertk.assertions.isTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AccountEditingTest {
    private val server = FakeAccountRemoteDataSource()
    private val storage = Storage()
    private val currentAccount = CurrentAccount(server, storage)
    private val clearedUsers = mutableListOf<Long>()
    private val lostResponse = Result.Failure(AccountError.Network(DataError.Network.REQUEST_TIMEOUT))

    private class Storage : SessionStorage {
        override val session = MutableStateFlow<AuthSession?>(sessionOf(1))

        override suspend fun set(session: AuthSession?) {
            this.session.value = session
        }

        override suspend fun replace(
            expected: AuthSession,
            new: AuthSession?,
        ): Boolean = session.compareAndSet(expected, new)
    }

    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private fun deleteViewModel() =
        DeleteAccountViewModel(
            server,
            storage,
            object : LocalAccountData {
                override fun signIn(userId: Long) = error("no se usa")

                override fun signOut(userId: Long) = error("no se usa")

                override fun clear(userId: Long) {
                    clearedUsers += userId
                }
            },
        )

    @Test
    fun anotherSessionNeverSeesTheLoadedAccount() =
        runTest {
            currentAccount.refresh()
            assertThat(currentAccount.value).isNotNull()

            storage.set(sessionOf(2))

            assertThat(currentAccount.value).isNull()
        }

    @Test
    fun whatWasTypedStaysWhenSavingFailsAndTheFirstAddressIsAlwaysTheDefault() =
        runTest {
            currentAccount.refresh()
            val viewModel = ContactViewModel(ContactKind.ADDRESS, id = null, currentAccount, SavedStateHandle())
            val events = mutableListOf<ContactEvent>()
            backgroundScope.launch(
                UnconfinedTestDispatcher(testScheduler),
            ) { viewModel.events.collect { events += it } }
            viewModel.onAction(ContactAction.OnValueChange(" San Martín 124 "))

            server.saveResult = lostResponse
            viewModel.onAction(ContactAction.OnSaveClick)

            assertThat(events).containsExactly(ContactEvent.SaveFailed)
            assertThat(viewModel.state.value.value).isEqualTo(" San Martín 124 ")
            assertThat(server.saved.single().value).isEqualTo("San Martín 124")
            assertThat(server.saved.single().label).isEqualTo("Casa")
            assertThat(server.saved.single().isDefault).isTrue()

            server.saveResult = Result.Failure(AccountError.Refused(AccountProblem.DUPLICATE))
            server.account = server.account.copy(addresses = server.saved.toList())
            viewModel.onAction(ContactAction.OnSaveClick)
            assertThat(viewModel.state.value.valueError).isNotNull()
            // Ya estaba guardada: la lista tiene que mostrarla al volver.
            assertThat(currentAccount.value).isEqualTo(server.account)

            server.saveResult = Result.Success(server.account)
            viewModel.onAction(ContactAction.OnSaveClick)
            assertThat(events).containsExactly(ContactEvent.SaveFailed, ContactEvent.Saved)
        }

    @Test
    fun aRefusedDeletionKeepsTheSessionAndTheOrder() =
        runTest {
            server.deleteResults += Result.Failure(AccountError.Refused(AccountProblem.ORDER_IN_PROGRESS))
            val viewModel = deleteViewModel()

            viewModel.onAction(DeleteAccountAction.OnDeleteClick)

            assertThat(viewModel.state.value.isBlocked).isTrue()
            assertThat(storage.session.value).isNotNull()
            assertThat(clearedUsers).isEmpty()
        }

    @Test
    fun anExpiredSessionIsNotADeletedAccount() =
        runTest {
            server.deleteResults += Result.Failure(AccountError.Network(DataError.Network.UNAUTHORIZED))
            val viewModel = deleteViewModel()

            viewModel.onAction(DeleteAccountAction.OnDeleteClick)

            assertThat(viewModel.state.value.error).isNotNull()
            assertThat(clearedUsers).isEmpty()
        }

    /** También contesta 401 si lo que se perdió fue la renovación de la sesión: la cuenta puede seguir existiendo. */
    @Test
    fun a401AfterALostResponseDoesNotProveTheAccountIsGone() =
        runTest {
            server.deleteResults += lostResponse
            server.deleteResults += Result.Failure(AccountError.Network(DataError.Network.UNAUTHORIZED))
            val viewModel = deleteViewModel()
            val events = mutableListOf<DeleteAccountEvent>()
            backgroundScope.launch(
                UnconfinedTestDispatcher(testScheduler),
            ) { viewModel.events.collect { events += it } }

            viewModel.onAction(DeleteAccountAction.OnDeleteClick)
            assertThat(storage.session.value).isNotNull()
            // El 401 ya borró la sesión guardada.
            storage.set(null)
            viewModel.onAction(DeleteAccountAction.OnDeleteClick)

            assertThat(clearedUsers).isEmpty()
            assertThat(events).isEmpty()
            val shown = viewModel.state.value.error as UiText.Resource
            val expired = DataError.Network.UNAUTHORIZED.toUiText() as UiText.Resource
            assertThat(shown.id).isEqualTo(expired.id)
        }

    @Test
    fun aConfirmedDeletionClosesTheSessionThatAskedAndNotTheOneOpenedMeanwhile() =
        runTest {
            val renewed = sessionOf(1).copy(accessToken = "renovado")
            for ((meanwhile, left) in listOf(renewed to null, sessionOf(2) to sessionOf(2))) {
                storage.set(sessionOf(1))
                clearedUsers.clear()
                server.deleteResults += Result.Success(Unit)
                server.onDelete = { storage.set(meanwhile) }

                deleteViewModel().onAction(DeleteAccountAction.OnDeleteClick)

                assertThat(clearedUsers).containsExactly(1L)
                assertThat(storage.session.value).isEqualTo(left)
            }
        }
}

private fun sessionOf(userId: Long) =
    AuthSession("ingreso-$userId", "a", "r", "vecino@example.com", Role.CUSTOMER, SignInProvider.GOOGLE, userId)
