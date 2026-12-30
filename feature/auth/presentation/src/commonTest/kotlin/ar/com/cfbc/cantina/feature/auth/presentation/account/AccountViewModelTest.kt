package ar.com.cfbc.cantina.feature.auth.presentation.account

import androidx.lifecycle.viewModelScope
import ar.com.cfbc.cantina.core.domain.AuthSession
import ar.com.cfbc.cantina.core.domain.CurrentAccount
import ar.com.cfbc.cantina.core.domain.DataError
import ar.com.cfbc.cantina.core.domain.EmptyResult
import ar.com.cfbc.cantina.core.domain.GameSeat
import ar.com.cfbc.cantina.core.domain.LocalAccountData
import ar.com.cfbc.cantina.core.domain.NotificationStatus
import ar.com.cfbc.cantina.core.domain.PushNotifications
import ar.com.cfbc.cantina.core.domain.Result
import ar.com.cfbc.cantina.core.domain.Role
import ar.com.cfbc.cantina.core.domain.SessionStorage
import ar.com.cfbc.cantina.core.domain.SignInProvider
import ar.com.cfbc.cantina.feature.auth.domain.AuthRemoteDataSource
import ar.com.cfbc.cantina.feature.auth.domain.DevAccount
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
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
            this.session.value = session
        }

        override suspend fun replace(
            expected: AuthSession,
            new: AuthSession?,
        ): Boolean {
            released.await()
            return session.compareAndSet(expected, new)
        }
    }

    /** Sin conexión, anotando con qué sesión guardada se avisó la salida. */
    private class OfflineAuth(
        private val storage: SessionStorage,
    ) : AuthRemoteDataSource {
        val signedOutSessions = mutableListOf<AuthSession?>()
        var onSignOut: suspend () -> Unit = {}

        override suspend fun createNonce(): Result<String, DataError.Network> = error("no se usa")

        override suspend fun signInWithGoogle(idToken: String): Result<AuthSession, DataError.Network> =
            error("no se usa")

        override suspend fun signInForDevelopment(account: DevAccount): Result<AuthSession, DataError.Network> =
            error("no se usa")

        override suspend fun signOut(sessionId: String): EmptyResult<DataError.Network> {
            signedOutSessions += storage.session.value
            onSignOut()
            return Result.Failure(DataError.Network.NO_INTERNET)
        }
    }

    private val signedOutUsers = mutableListOf<Long>()
    private var isInMatch = false
    private var onLeaveSeat: () -> Unit = {}

    private fun viewModel(
        storage: SessionStorage,
        auth: AuthRemoteDataSource,
    ) = AccountViewModel(
        storage,
        auth,
        CurrentAccount(FakeAccountRemoteDataSource(), storage),
        object : LocalAccountData {
            override fun signIn(userId: Long) = error("no se usa")

            override fun signOut(userId: Long) {
                signedOutUsers += userId
            }

            override fun clear(userId: Long) = error("no se usa")
        },
        object : GameSeat {
            override suspend fun isInMatch() = this@AccountViewModelTest.isInMatch

            override suspend fun leaveBeforeSignOut() = onLeaveSeat()
        },
        FakePushNotifications(),
    )

    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun leavingTheScreenWhileStorageIsBusyStillSignsOut() =
        runTest {
            val storage = BusyStorage(signedIn)
            val viewModel = viewModel(storage, OfflineAuth(storage))

            viewModel.onAction(AccountAction.OnSignOutClick)
            viewModel.viewModelScope.cancel()
            storage.released.complete(Unit)

            assertThat(storage.session.value).isNull()
        }

    @Test
    fun signedOutIsAnnouncedOnlyAfterTheSessionIsGone() =
        runTest(UnconfinedTestDispatcher()) {
            val storage = BusyStorage(signedIn)
            val auth = OfflineAuth(storage)
            val viewModel = viewModel(storage, auth)
            var signedOutBeforeLeaving: Int? = null
            onLeaveSeat = { signedOutBeforeLeaving = auth.signedOutSessions.size }
            val events = mutableListOf<AccountEvent>()
            val collecting = launch { viewModel.events.collect { events += it } }

            viewModel.onAction(AccountAction.OnSignOutClick)
            assertThat(events).isEmpty()

            storage.released.complete(Unit)
            assertThat(events).containsExactly(AccountEvent.SignedOut)
            assertThat(storage.session.value).isNull()
            // El servidor se entera mientras la sesión todavía sirve, y sin conexión se sale igual.
            assertThat(auth.signedOutSessions).isEqualTo(listOf<AuthSession?>(signedIn))
            // Con la sesión cerrada, el servidor no dejaría retirarse de la mesa.
            assertThat(signedOutBeforeLeaving).isEqualTo(0)
            collecting.cancel()
        }

    @Test
    fun aMatchIsLostOnlyAfterConfirming() =
        runTest(UnconfinedTestDispatcher()) {
            val storage = BusyStorage(signedIn).apply { released.complete(Unit) }
            val viewModel = viewModel(storage, OfflineAuth(storage))
            isInMatch = true
            var leaves = 0
            onLeaveSeat = { leaves++ }
            val collecting = launch { viewModel.state.collect {} }

            viewModel.onAction(AccountAction.OnSignOutClick)
            assertThat(viewModel.state.value.signOut).isEqualTo(SignOutStep.CONFIRMING)
            viewModel.onAction(AccountAction.OnSignOutDismiss)
            assertThat(viewModel.state.value.signOut).isEqualTo(SignOutStep.IDLE)
            assertThat(storage.session.value).isEqualTo(signedIn)
            assertThat(leaves).isEqualTo(0)

            viewModel.onAction(AccountAction.OnSignOutClick)
            viewModel.onAction(AccountAction.OnSignOutConfirm)
            assertThat(leaves).isEqualTo(1)
            assertThat(storage.session.value).isNull()
            collecting.cancel()
        }

    @Test
    fun aLateSignOutClosesOnlyTheSessionThatAskedForIt() =
        runTest {
            val renewed = signedIn.copy(accessToken = "renovado")
            val other = signedIn.copy(id = "ingreso-2", userId = 2)
            for ((meanwhile, left) in listOf(renewed to null, other to other)) {
                val storage = BusyStorage(signedIn).apply { released.complete(Unit) }
                val auth = OfflineAuth(storage).apply { onSignOut = { storage.set(meanwhile) } }

                viewModel(storage, auth).onAction(AccountAction.OnSignOutClick)

                assertThat(storage.session.value).isEqualTo(left)
            }
            assertThat(signedOutUsers).isEqualTo(listOf(1L, 1L))
        }
}

private class FakePushNotifications(
    initial: NotificationStatus = NotificationStatus.ENABLED,
) : PushNotifications {
    override val status = MutableStateFlow(initial)
    override val newToken = MutableStateFlow<String?>(null)
    override var isRegistered = false

    override fun refresh() = Unit

    override fun markAsked() = Unit

    override suspend fun token(): String? = null

    override suspend fun deleteToken() = true

    override fun dismissAll() = Unit
}
