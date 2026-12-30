@file:Suppress("TooManyFunctions") // Una pieza por parte de la pantalla y un preview por estado (UI-10).

package ar.com.cfbc.cantina.feature.auth.presentation.signin

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ar.com.cfbc.cantina.core.designsystem.BannerSize
import ar.com.cfbc.cantina.core.designsystem.CantinaTheme
import ar.com.cfbc.cantina.core.designsystem.CardBanner
import ar.com.cfbc.cantina.core.designsystem.CardFace
import ar.com.cfbc.cantina.core.designsystem.CardSuit
import ar.com.cfbc.cantina.core.designsystem.DishTable
import ar.com.cfbc.cantina.core.designsystem.OutlineButton
import ar.com.cfbc.cantina.core.designsystem.SoftButton
import ar.com.cfbc.cantina.core.presentation.ObserveAsEvents
import ar.com.cfbc.cantina.feature.auth.domain.DevAccount
import ar.com.cfbc.cantina.feature.auth.presentation.AuthHeader
import ar.com.cfbc.cantina.feature.auth.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.auth.presentation.generated.resources.ic_google
import ar.com.cfbc.cantina.feature.auth.presentation.generated.resources.signin_dev_customer
import ar.com.cfbc.cantina.feature.auth.presentation.generated.resources.signin_dev_staff
import ar.com.cfbc.cantina.feature.auth.presentation.generated.resources.signin_dev_title
import ar.com.cfbc.cantina.feature.auth.presentation.generated.resources.signin_error
import ar.com.cfbc.cantina.feature.auth.presentation.generated.resources.signin_google
import ar.com.cfbc.cantina.feature.auth.presentation.generated.resources.signin_google_unavailable
import ar.com.cfbc.cantina.feature.auth.presentation.generated.resources.signin_order
import ar.com.cfbc.cantina.feature.auth.presentation.generated.resources.signin_title
import ar.com.cfbc.cantina.feature.auth.presentation.google.rememberGoogleIdTokenRequester
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

private val ScreenPadding = 20.dp

/** El rey de oro, el caballo de copa y la sota de espada. */
private val GamesCards =
    listOf(
        CardFace.Numbered(12, CardSuit.Coins),
        CardFace.Numbered(11, CardSuit.Cups),
        CardFace.Numbered(10, CardSuit.Swords),
    )

/**
 * Con [itemCount] productos por [formattedTotal] resume el pedido que espera.
 *
 * El selector de Google se abre en un scope de la pantalla y no en el de [ObserveAsEvents]: ese se cancela cuando la
 * app deja de verse, y el selector la tapa.
 */
@Composable
internal fun SignInRoot(
    purpose: SignInPurpose,
    onBackClick: () -> Unit,
    onSignedIn: () -> Unit,
    modifier: Modifier = Modifier,
    itemCount: Int = 0,
    formattedTotal: String = "",
    viewModel: SignInViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val requester = rememberGoogleIdTokenRequester()
    val scope = rememberCoroutineScope()
    ObserveAsEvents(viewModel.events) { event ->
        when (event) {
            is SignInEvent.RequestGoogleIdToken -> {
                scope.launch {
                    viewModel.onAction(SignInAction.OnGoogleAccountResult(requester.request(event.nonce)))
                }
            }

            SignInEvent.SignedIn -> {
                onSignedIn()
            }
        }
    }
    SignInScreen(
        state = state,
        onAction = viewModel::onAction,
        purpose = purpose,
        onBackClick = onBackClick,
        modifier = modifier,
        itemCount = itemCount,
        formattedTotal = formattedTotal,
    )
}

@Composable
internal fun SignInScreen(
    state: SignInState,
    onAction: (SignInAction) -> Unit,
    purpose: SignInPurpose,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
    itemCount: Int = 0,
    formattedTotal: String = "",
) {
    Column(modifier = modifier.fillMaxSize()) {
        AuthHeader(
            title = stringResource(Res.string.signin_title),
            backDescription = stringResource(purpose.back),
            onBackClick = onBackClick,
        )
        Column(
            modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (purpose == SignInPurpose.TABLES) {
                CardBanner(GamesCards, BannerSize.Tall)
            } else {
                DishTable(dish = null, modifier = Modifier.padding(top = 38.dp).height(210.dp), showCrest = true)
            }
            Column(
                modifier = Modifier.padding(horizontal = ScreenPadding).padding(top = 30.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = stringResource(purpose.heading),
                    style = MaterialTheme.typography.headlineSmall,
                    textAlign = TextAlign.Center,
                )
                CenteredText(
                    text = stringResource(purpose.text),
                    modifier = Modifier.padding(top = 12.dp, bottom = 28.dp),
                )
                if (state.isFailed) FailedNotice()
                GoogleButton(state, onGoogleClick = { onAction(SignInAction.OnGoogleClick) })
                // Sin productos se vuelve a ingresar después de que venció la sesión.
                if (itemCount > 0) {
                    CenteredText(
                        text = pluralStringResource(Res.plurals.signin_order, itemCount, itemCount, formattedTotal),
                        modifier = Modifier.padding(top = 28.dp),
                    )
                }
                if (state.isDevLoginAvailable) {
                    DevLogin(
                        enabled = !state.isSigningIn,
                        onAccountClick = { onAction(SignInAction.OnDevAccountClick(it)) },
                    )
                }
            }
        }
    }
}

@Composable
private fun GoogleButton(
    state: SignInState,
    onGoogleClick: () -> Unit,
) {
    OutlineButton(
        text = stringResource(Res.string.signin_google),
        onClick = onGoogleClick,
        modifier = Modifier.fillMaxWidth(),
        enabled = state.isGoogleAvailable && !state.isSigningIn,
        leadingIcon = painterResource(Res.drawable.ic_google),
    )
    if (!state.isGoogleAvailable) {
        CenteredText(
            text = stringResource(Res.string.signin_google_unavailable),
            modifier = Modifier.padding(top = 12.dp),
        )
    }
}

@Composable
private fun CenteredText(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text,
        modifier = modifier.widthIn(max = 312.dp),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodyLarge,
        textAlign = TextAlign.Center,
    )
}

@Composable
private fun FailedNotice() {
    Text(
        text = stringResource(Res.string.signin_error),
        modifier =
            Modifier
                .padding(bottom = 12.dp)
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(12.dp))
                .padding(14.dp)
                .semantics { liveRegion = LiveRegionMode.Assertive },
        color = MaterialTheme.colorScheme.error,
        style = MaterialTheme.typography.bodyLarge,
    )
}

/** Solo en debug: las dos cuentas de desarrollo del servidor local. */
@Composable
private fun DevLogin(
    enabled: Boolean,
    onAccountClick: (DevAccount) -> Unit,
) {
    Column(
        modifier = Modifier.padding(top = 28.dp).fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(text = stringResource(Res.string.signin_dev_title), style = MaterialTheme.typography.titleMedium)
        SoftButton(
            text = stringResource(Res.string.signin_dev_customer),
            onClick = { onAccountClick(DevAccount.CUSTOMER) },
            modifier = Modifier.fillMaxWidth(),
            enabled = enabled,
        )
        SoftButton(
            text = stringResource(Res.string.signin_dev_staff),
            onClick = { onAccountClick(DevAccount.STAFF) },
            modifier = Modifier.fillMaxWidth(),
            enabled = enabled,
        )
    }
}

@Composable
private fun SignInPreview(state: SignInState) {
    CantinaTheme {
        SignInScreen(state, {}, SignInPurpose.ORDER, onBackClick = {}, itemCount = 3, formattedTotal = "$ 23.700")
    }
}

@Preview
@Composable
private fun SignInDefaultPreview() = SignInPreview(SignInState())

@Preview
@Composable
private fun SignInFailedPreview() = SignInPreview(SignInState(isFailed = true))

@Preview
@Composable
private fun SignInWithoutGooglePreview() = SignInPreview(SignInState(isGoogleAvailable = false))

@Preview
@Composable
private fun SignInDevelopmentPreview() = SignInPreview(SignInState(isDevLoginAvailable = true))

@Preview
@Composable
private fun SignInForScoresPreview() {
    CantinaTheme { SignInScreen(SignInState(), {}, SignInPurpose.SCORES, onBackClick = {}) }
}

@Preview
@Composable
private fun SignInToPlayPreview() {
    CantinaTheme { SignInScreen(SignInState(), {}, SignInPurpose.TABLES, onBackClick = {}) }
}
