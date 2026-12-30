package ar.com.cfbc.cantina.feature.auth.presentation.google

import androidx.compose.runtime.Composable
import ar.com.cfbc.cantina.core.domain.Result
import ar.com.cfbc.cantina.feature.auth.presentation.BuildKonfig
import kotlinx.coroutines.suspendCancellableCoroutine
import org.koin.compose.koinInject
import kotlin.coroutines.resume

/** La registra `MainViewController` con lo que le pasa Swift. */
@Composable
internal actual fun rememberGoogleIdTokenRequester(): GoogleIdTokenRequester = koinInject()

/**
 * El SDK de Google es de Swift: [requestIdToken] abre la cuenta con el nonce y el ID de cliente del servidor, y avisa
 * una sola vez con el ID token o con si se canceló.
 */
class SwiftGoogleIdTokenRequester(
    private val requestIdToken: (
        nonce: String,
        serverClientId: String,
        onResult: (idToken: String?, isCancelled: Boolean) -> Unit,
    ) -> Unit,
) : GoogleIdTokenRequester {
    override suspend fun request(nonce: String): Result<String, GoogleSignInError> =
        suspendCancellableCoroutine { continuation ->
            requestIdToken(nonce, BuildKonfig.GOOGLE_WEB_CLIENT_ID) { idToken, isCancelled ->
                continuation.resume(
                    when {
                        idToken != null -> Result.Success(idToken)
                        isCancelled -> Result.Failure(GoogleSignInError.CANCELLED)
                        else -> Result.Failure(GoogleSignInError.FAILED)
                    },
                )
            }
        }
}
