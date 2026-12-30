package ar.com.cfbc.cantina.feature.auth.presentation.account

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import ar.com.cfbc.cantina.core.domain.Account
import ar.com.cfbc.cantina.core.domain.AuthSession
import ar.com.cfbc.cantina.core.domain.ContactKind
import ar.com.cfbc.cantina.core.domain.CurrentAccount
import ar.com.cfbc.cantina.core.domain.GameSeat
import ar.com.cfbc.cantina.core.domain.LocalAccountData
import ar.com.cfbc.cantina.core.domain.NotificationStatus
import ar.com.cfbc.cantina.core.domain.PushNotifications
import ar.com.cfbc.cantina.core.domain.Role
import ar.com.cfbc.cantina.core.domain.SessionStorage
import ar.com.cfbc.cantina.core.domain.close
import ar.com.cfbc.cantina.core.domain.onFailure
import ar.com.cfbc.cantina.core.presentation.UiText
import ar.com.cfbc.cantina.feature.auth.domain.AuthRemoteDataSource
import ar.com.cfbc.cantina.feature.auth.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.auth.presentation.generated.resources.account_no_addresses
import ar.com.cfbc.cantina.feature.auth.presentation.generated.resources.account_no_phones
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private object AccountViewModelSpec {
    const val STOP_TIMEOUT_MILLIS = 5_000L
}

/**
 * Salir se levanta de la mesa de juegos, cierra la sesión en el servidor y la borra del teléfono, con el pedido armado,
 * aunque el servidor no conteste. El borrado puede esperar a una renovación que se está guardando: no se cancela aunque
 * se deje la pantalla, y se avisa [AccountEvent.SignedOut] cuando terminó. Si mientras tanto ingresó otra persona, lo
 * suyo no se toca. En pleno partido con otras personas, antes se pregunta: salir lo hace perder.
 */
class AccountViewModel(
    private val sessionStorage: SessionStorage,
    private val authRemoteDataSource: AuthRemoteDataSource,
    private val currentAccount: CurrentAccount,
    private val localAccountData: LocalAccountData,
    private val gameSeat: GameSeat,
    push: PushNotifications,
) : ViewModel() {
    private val signOutStep = MutableStateFlow(SignOutStep.IDLE)
    private val isLoadFailed = MutableStateFlow(false)

    val state: StateFlow<AccountState> =
        combine(
            sessionStorage.session,
            currentAccount.account,
            push.status,
            signOutStep,
            isLoadFailed,
        ) { session, account, notifications, signOut, loadFailed ->
            accountState(session, account, notifications)
                .copy(signOut = signOut, isLoadFailed = loadFailed && account == null)
        }.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(AccountViewModelSpec.STOP_TIMEOUT_MILLIS),
            accountState(sessionStorage.session.value, currentAccount.value, push.status.value),
        )

    private val eventChannel = Channel<AccountEvent>()
    val events = eventChannel.receiveAsFlow()

    init {
        load()
        viewModelScope.launch {
            sessionStorage.session.first { it == null }
            eventChannel.send(AccountEvent.SignedOut)
        }
    }

    fun onAction(action: AccountAction) {
        when (action) {
            AccountAction.OnRetryClick -> load()
            AccountAction.OnSignOutClick -> signOut(from = SignOutStep.IDLE)
            AccountAction.OnSignOutConfirm -> signOut(from = SignOutStep.CONFIRMING)
            AccountAction.OnSignOutDismiss -> signOutStep.compareAndSet(SignOutStep.CONFIRMING, SignOutStep.IDLE)
        }
    }

    private fun load() {
        isLoadFailed.value = false
        viewModelScope.launch { currentAccount.refresh().onFailure { isLoadFailed.value = true } }
    }

    private fun signOut(from: SignOutStep) {
        val session = sessionStorage.session.value ?: return
        if (!signOutStep.compareAndSet(from, SignOutStep.IN_PROGRESS)) return
        viewModelScope.launch {
            withContext(NonCancellable) {
                if (from == SignOutStep.IDLE && gameSeat.isInMatch()) {
                    signOutStep.value = SignOutStep.CONFIRMING
                    return@withContext
                }
                gameSeat.leaveBeforeSignOut()
                authRemoteDataSource.signOut(session.id)
                localAccountData.signOut(session.userId)
                sessionStorage.close(session.id)
            }
        }
    }
}

private fun accountState(
    session: AuthSession?,
    account: Account?,
    notifications: NotificationStatus,
) = AccountState(
    name = listOfNotNull(account?.firstName, account?.lastName).joinToString(" "),
    email = session?.email.orEmpty(),
    isStaff = session?.role == Role.STAFF,
    isLoaded = account != null,
    addresses = account?.summary(ContactKind.ADDRESS),
    phones = account?.summary(ContactKind.PHONE),
    hasNotifications =
        when (notifications) {
            NotificationStatus.UNAVAILABLE -> null
            NotificationStatus.ENABLED -> true
            NotificationStatus.NOT_ASKED, NotificationStatus.MUTED -> false
        },
)

private fun Account.summary(kind: ContactKind): UiText =
    contacts(kind).firstOrNull()?.let { UiText.DynamicString("${it.label} · ${it.value}") }
        ?: UiText.Resource(
            when (kind) {
                ContactKind.ADDRESS -> Res.string.account_no_addresses
                ContactKind.PHONE -> Res.string.account_no_phones
            },
        )
