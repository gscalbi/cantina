package ar.com.cfbc.cantina.feature.auth.presentation.account

import androidx.lifecycle.viewModelScope
import ar.com.cfbc.cantina.core.domain.AuthSession
import ar.com.cfbc.cantina.core.domain.Role
import ar.com.cfbc.cantina.core.domain.SessionStorage
import ar.com.cfbc.cantina.core.domain.SignInProvider
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isNull
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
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
class AccountViewModelTest {
    private val signedIn =
        AuthSession("ingreso-1", "access", "refresh", "vecino@example.com", Role.CUSTOMER, SignInProvider.GOOGLE, 1)

    /** Como `PersistentSessionStorage` mientras guarda una renovación: el borrado espera a que suelte el mutex. */
    private class BusyStorage(
        initial: AuthSession?,
    ) : SessionStorage {
        val released = CompletableDeferred<Unit>()
        override val session = MutableStateFlow(initial)

        override suspend fun set(session: AuthSession?) {
            released.await()
            this.session.value = session
        }

        override suspend fun replace(
            expected: AuthSession,
            new: AuthSession?,
        ): Boolean = error("no se usa")
    }

    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun leavingTheScreenWhileStorageIsBusyStillSignsOut() =
        runTest {
            val storage = BusyStorage(signedIn)
            val viewModel = AccountViewModel(storage)

            viewModel.onAction(AccountAction.OnSignOutClick)
            viewModel.viewModelScope.cancel()
            storage.released.complete(Unit)

            assertThat(storage.session.value).isNull()
        }

    @Test
    fun signedOutIsAnnouncedOnlyAfterTheSessionIsGone() =
        runTest(UnconfinedTestDispatcher()) {
            val storage = BusyStorage(signedIn)
            val viewModel = AccountViewModel(storage)
            val events = mutableListOf<AccountEvent>()
            val collecting = launch { viewModel.events.collect { events += it } }

            viewModel.onAction(AccountAction.OnSignOutClick)
            assertThat(events).isEmpty()

            storage.released.complete(Unit)
            assertThat(events).containsExactly(AccountEvent.SignedOut)
            assertThat(storage.session.value).isNull()
            collecting.cancel()
        }
}
