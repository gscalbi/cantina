package ar.com.cfbc.cantina.feature.auth.presentation.google

import ar.com.cfbc.cantina.core.domain.Result
import ar.com.cfbc.cantina.feature.auth.presentation.BuildKonfig
import assertk.assertThat
import assertk.assertions.isEqualTo
import kotlinx.coroutines.test.runTest
import kotlin.test.Test

class SwiftGoogleIdTokenRequesterTest {
    @Test
    fun `sends the nonce untouched with the server client id and returns the token`() =
        runTest {
            var received: Pair<String, String>? = null
            val requester =
                SwiftGoogleIdTokenRequester { nonce, serverClientId, onResult ->
                    received = nonce to serverClientId
                    onResult("token", false)
                }

            assertThat(requester.request("Nonce_-1")).isEqualTo(Result.Success("token"))
            assertThat(received).isEqualTo("Nonce_-1" to BuildKonfig.GOOGLE_WEB_CLIENT_ID)
        }

    @Test
    fun `tells a cancellation from a failure`() =
        runTest {
            val cancelled = SwiftGoogleIdTokenRequester { _, _, onResult -> onResult(null, true) }
            val failed = SwiftGoogleIdTokenRequester { _, _, onResult -> onResult(null, false) }

            assertThat(cancelled.request("nonce")).isEqualTo(Result.Failure(GoogleSignInError.CANCELLED))
            assertThat(failed.request("nonce")).isEqualTo(Result.Failure(GoogleSignInError.FAILED))
        }
}
