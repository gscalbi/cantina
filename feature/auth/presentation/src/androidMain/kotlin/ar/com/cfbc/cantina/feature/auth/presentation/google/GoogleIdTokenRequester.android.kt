package ar.com.cfbc.cantina.feature.auth.presentation.google

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import ar.com.cfbc.cantina.core.domain.Result
import ar.com.cfbc.cantina.feature.auth.presentation.BuildKonfig
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException

/** El selector necesita la Activity: por eso se crea en la pantalla y no en Koin. */
@Composable
internal actual fun rememberGoogleIdTokenRequester(): GoogleIdTokenRequester {
    val context = LocalContext.current
    return remember(context) { CredentialManagerGoogleIdTokenRequester(context) }
}

private class CredentialManagerGoogleIdTokenRequester(
    private val context: Context,
) : GoogleIdTokenRequester {
    private val credentialManager = CredentialManager.create(context)

    // ERR-3: las excepciones de Credential Manager se atrapan acá. Ninguna es CancellationException (ERR-4).
    override suspend fun request(nonce: String): Result<String, GoogleSignInError> {
        val option = GetSignInWithGoogleOption.Builder(BuildKonfig.GOOGLE_WEB_CLIENT_ID).setNonce(nonce).build()
        val request = GetCredentialRequest.Builder().addCredentialOption(option).build()
        return try {
            val credential = credentialManager.getCredential(context, request).credential
            if (credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                Result.Success(GoogleIdTokenCredential.createFrom(credential.data).idToken)
            } else {
                Result.Failure(GoogleSignInError.FAILED)
            }
        } catch (_: GetCredentialCancellationException) {
            Result.Failure(GoogleSignInError.CANCELLED)
        } catch (_: GetCredentialException) {
            Result.Failure(GoogleSignInError.FAILED)
        } catch (_: GoogleIdTokenParsingException) {
            Result.Failure(GoogleSignInError.FAILED)
        }
    }
}
