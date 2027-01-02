package ar.com.cfbc.cantina.feature.auth.presentation.signin

import androidx.lifecycle.viewModelScope
import ar.com.cfbc.cantina.core.domain.AuthSession
import ar.com.cfbc.cantina.core.domain.DataError
import ar.com.cfbc.cantina.core.domain.EmptyResult
import ar.com.cfbc.cantina.core.domain.LocalAccountData
import ar.com.cfbc.cantina.core.domain.Result
import ar.com.cfbc.cantina.core.domain.Role
import ar.com.cfbc.cantina.core.domain.SessionStorage
import ar.com.cfbc.cantina.core.domain.SignInProvider
import ar.com.cfbc.cantina.feature.auth.domain.AuthRemoteDataSource
import ar.com.cfbc.cantina.feature.auth.domain.DevAccount
import ar.com.cfbc.cantina.feature.auth.presentation.SignInOptions
import ar.com.cfbc.cantina.feature.auth.presentation.google.GoogleSignInError
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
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
class SignInViewModelTest {
    private val nonces = mutableListOf<CompletableDeferred<Result<String, DataError.Network>>>()
    private val events = mutableListOf<SignInEvent>()

    private val signedIn =
        AuthSession(
            "ingreso-1",
            "access",
            "refresh",
            "vecino@example.com",
            Role.CUSTOMER,
            SignInProvider.DEVELOPMENT,
            1,
        )
    private val session = MutableStateFlow<AuthSession?>(null)

    // Al crearse ya usa `Dispatchers.Main`, que recién está en `setUp`.
    private val viewModel by lazy {
        SignInViewModel(
            object : AuthRemoteDataSource {
                override suspend fun createNonce(): Result<String, DataError.Network> =
                    CompletableDeferred<Result<String, DataError.Network>>().also { nonces += it }.await()

                override suspend fun signInWithGoogle(idToken: String): Result<AuthSession, DataError.Network> =
                    Result.Failure(DataError.Network.UNAUTHORIZED)

                override suspend fun signInForDevelopment(account: DevAccount): Result<AuthSession, DataError.Network> =
                    Result.Success(signedIn)

                override suspend fun signOut(sessionId: String): EmptyResult<DataError.Network> = error("no se usa")
            },
            object : SessionStorage {
                override val session = this@SignInViewModelTest.session

                override suspend fun set(session: AuthSession?) {
                    this.session.value = session
                }

                override suspend fun replace(
                    expected: AuthSession,
                    new: AuthSession?,
                ): Boolean = error("no se usa")
            },
            object : LocalAccountData {
                override fun signIn(userId: Long) = Unit

                override fun signOut(userId: Long) = error("no se usa")

                override fun clear(userId: Long) = error("no se usa")
            },
            SignInOptions(isDevLoginAvailable = false),
        )
    }

    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() {
        viewModel.viewModelScope.cancel()
        Dispatchers.resetMain()
    }

    private fun finishGoogle(result: Result<String, GoogleSignInError>) =
        viewModel.onAction(SignInAction.OnGoogleAccountResult(result))

    @Test
    fun `cancelling or failing shows the notice`() {
        finishGoogle(Result.Failure(GoogleSignInError.CANCELLED))
        assertThat(viewModel.state.value).isEqualTo(SignInState(isFailed = true))
    }

    @Test
    fun `a rejected token shows the notice and lets them try again`() {
        finishGoogle(Result.Success("token"))
        assertThat(viewModel.state.value).isEqualTo(SignInState(isFailed = true))
    }

    @Test
    fun `the buttons work again when the session ends although nobody read that they had signed in`() {
        repeat(2) {
            viewModel.onAction(SignInAction.OnDevAccountClick(DevAccount.CUSTOMER))
            assertThat(session.value).isEqualTo(signedIn)
            session.value = null
            assertThat(viewModel.state.value).isEqualTo(SignInState())
        }
    }

    @Test
    fun `tapping twice opens Google once and the button works again after cancelling`() =
        runTest {
            backgroundScope.launch(Dispatchers.Main) { viewModel.events.collect { events += it } }
            viewModel.onAction(SignInAction.OnGoogleClick)
            viewModel.onAction(SignInAction.OnGoogleClick)
            nonces.single().complete(Result.Success("nonce-1"))
            finishGoogle(Result.Failure(GoogleSignInError.CANCELLED))

            viewModel.onAction(SignInAction.OnGoogleClick)
            nonces.last().complete(Result.Success("nonce-2"))

            assertThat(events).containsExactly(
                SignInEvent.RequestGoogleIdToken("nonce-1"),
                SignInEvent.RequestGoogleIdToken("nonce-2"),
            )
        }
}
