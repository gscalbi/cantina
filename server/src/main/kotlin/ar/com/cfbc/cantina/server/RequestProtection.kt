package ar.com.cfbc.cantina.server

import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.Application
import io.ktor.server.application.ApplicationCall
import io.ktor.server.application.ApplicationCallPipeline
import io.ktor.server.application.call
import io.ktor.server.application.createRouteScopedPlugin
import io.ktor.server.application.install
import io.ktor.server.engine.defaultExceptionStatusCode
import io.ktor.server.plugins.PayloadTooLargeException
import io.ktor.server.request.PipelineRequest
import io.ktor.server.request.contentLength
import io.ktor.server.response.header
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.utils.io.ByteReadChannel
import io.ktor.utils.io.InternalAPI
import io.ktor.utils.io.readBuffer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.io.readByteArray
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

private object HttpBounds {
    const val BODY_BYTES = 64L * 1024
    const val IN_FLIGHT = 24
    val Deadline = 10.seconds
}

private val StartedAt = TimeSource.Monotonic.markNow()

@Suppress("TooGenericExceptionCaught") // All route failures need a public status without exception details.
internal fun Application.installRequestProtection(limits: RequestLimits?) {
    val inFlight = Semaphore(HttpBounds.IN_FLIGHT)
    intercept(ApplicationCallPipeline.Setup) {
        try {
            limits?.checkAddress(call)
            checkBodySize(call.request.contentLength() ?: 0)
            val completed =
                withTimeoutOrNull(HttpBounds.Deadline) {
                    // The body is read before taking a slot: slow clients must not use up the ones shared by everybody.
                    call.request.bufferBody()
                    if (inFlight.tryAcquire()) {
                        try {
                            proceed()
                        } finally {
                            inFlight.release()
                        }
                    } else {
                        call.rejectRequest(HttpStatusCode.ServiceUnavailable)
                    }
                }
            if (completed == null && !call.response.isCommitted) call.rejectRequest(HttpStatusCode.RequestTimeout)
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            if (!call.response.isCommitted) call.rejectRequest(error.toStatus())
        } finally {
            // Without this, a rejected request still reaches routing and uses up the sign-in limit.
            finish()
        }
    }
}

@OptIn(InternalAPI::class)
private suspend fun PipelineRequest.bufferBody() {
    if (contentLength() == null && headers[HttpHeaders.TransferEncoding] == null) return
    val bytes = receiveChannel().readBuffer(HttpBounds.BODY_BYTES + 1).readByteArray()
    checkBodySize(bytes.size.toLong())
    setReceiveChannel(ByteReadChannel(bytes))
}

@OptIn(InternalAPI::class)
private suspend fun ApplicationCall.rejectRequest(status: HttpStatusCode) {
    response.header(HttpHeaders.Connection, "close")
    respond(status)
    val pipelineRequest = request as PipelineRequest
    val body = pipelineRequest.receiveChannel()
    pipelineRequest.setReceiveChannel(ByteReadChannel.Empty)
    body.cancel(null)
}

private fun checkBodySize(size: Long) {
    if (size > HttpBounds.BODY_BYTES) throw PayloadTooLargeException(HttpBounds.BODY_BYTES)
}

private class RateLimitExceeded : RuntimeException()

private fun Exception.toStatus(): HttpStatusCode =
    when (this) {
        is RateLimitExceeded -> HttpStatusCode.TooManyRequests
        else -> defaultExceptionStatusCode(this) ?: HttpStatusCode.InternalServerError
    }

internal fun Route.limitSignInRequests(limits: RequestLimits) {
    install(
        createRouteScopedPlugin("SignInRateLimit") {
            onCall { limits.checkSignInAddress(it) }
        },
    )
}

internal class RequestLimits(
    private val trustedProxy: String?,
    minute: () -> Long = { StartedAt.elapsedNow().inWholeMinutes },
) {
    private val addresses = MinuteLimit(MAX_REQUESTS_PER_ADDRESS, minute)
    private val accounts = MinuteLimit(MAX_REQUESTS_PER_ACCOUNT, minute)
    private val signInAddresses = MinuteLimit(MAX_SIGN_INS_PER_ADDRESS, minute)
    private val signInAccounts = MinuteLimit(MAX_SIGN_INS_PER_ACCOUNT, minute)

    fun checkAddress(call: ApplicationCall) = addresses.check(addressOf(call))

    fun checkAccount(id: Long) = accounts.check(id)

    fun checkSignInAddress(call: ApplicationCall) = signInAddresses.check(addressOf(call))

    fun checkSignInAccount(email: String) = signInAccounts.check(email.lowercase())

    private fun addressOf(call: ApplicationCall): String {
        val peer = call.request.local.remoteAddress
        val normalizedPeer = ipAddress(peer) ?: peer
        val forwarded =
            if (trustedProxy == normalizedPeer) {
                call.request.headers
                    .getAll(REAL_IP_HEADER)
                    ?.singleOrNull()
                    ?.let(::ipAddress)
            } else {
                null
            }
        return networkOf(forwarded ?: normalizedPeer)
    }

    private companion object {
        const val REAL_IP_HEADER = "X-Real-IP"
        const val MAX_REQUESTS_PER_ADDRESS = 240
        const val MAX_REQUESTS_PER_ACCOUNT = 120
        const val MAX_SIGN_INS_PER_ADDRESS = 20
        const val MAX_SIGN_INS_PER_ACCOUNT = 10
    }
}

private class MinuteLimit(
    private val maximum: Int,
    private val minute: () -> Long,
) {
    private var window = -1L
    private val counts = mutableMapOf<Any, Int>()

    @Synchronized
    fun check(key: Any) {
        val now = minute()
        if (now != window) {
            counts.clear()
            window = now
        }
        val count = counts[key] ?: 0
        if (count >= maximum) throw RateLimitExceeded()
        // Forgetting the oldest key bounds the memory without rejecting new clients.
        if (count == 0 && counts.size >= MAX_KEYS) counts.remove(counts.keys.first())
        counts[key] = count + 1
    }

    private companion object {
        const val MAX_KEYS = 4096
    }
}
