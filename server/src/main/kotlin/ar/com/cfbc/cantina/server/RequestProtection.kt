package ar.com.cfbc.cantina.server

import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.URLDecodeException
import io.ktor.http.auth.HttpAuthHeader
import io.ktor.http.decodeURLPart
import io.ktor.server.application.Application
import io.ktor.server.application.ApplicationCall
import io.ktor.server.application.ApplicationCallPipeline
import io.ktor.server.application.call
import io.ktor.server.application.createRouteScopedPlugin
import io.ktor.server.application.install
import io.ktor.server.auth.parseAuthorizationHeader
import io.ktor.server.engine.defaultExceptionStatusCode
import io.ktor.server.plugins.BadRequestException
import io.ktor.server.plugins.PayloadTooLargeException
import io.ktor.server.request.PipelineRequest
import io.ktor.server.request.contentLength
import io.ktor.server.request.path
import io.ktor.server.response.header
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.util.AttributeKey
import io.ktor.utils.io.ByteReadChannel
import io.ktor.utils.io.InternalAPI
import io.ktor.utils.io.readBuffer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.io.readByteArray
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

private object HttpBounds {
    const val BODY_BYTES = 64L * 1024
    const val IN_FLIGHT = 24

    /** The game room has its own slots: no matter how much it is used, it does not take the ones for orders. */
    const val GAMES_IN_FLIGHT = 8
    val Deadline = 10.seconds
}

/** How long a request for news of a game table waits for a change before answering that there is none. */
internal val UpdatesWait = 25.seconds

/** The path of `GET /games/tables/{id}/updates`, the only request that may take longer than the rest. */
internal fun isUpdatesPath(path: String): Boolean = path.startsWith("/games/") && path.endsWith("/updates")

private val ApplicationCall.isGame get() = request.path().let { it == "/games" || it.startsWith("/games/") }

/** Read like the routing does, which also accepts `/auth//refresh` or `/auth/%72efresh`: all of them count together. */
private val ApplicationCall.isRefresh
    get() =
        try {
            val segments = request.path().decodeURLPart().split('/')
            segments.filter(String::isNotEmpty) == listOf("auth", "refresh")
        } catch (_: URLDecodeException) {
            false
        }

private val SlotKey = AttributeKey<RequestSlot>("RequestSlot")

/** Runs [block] without the slot of this call: while it only waits, the others can use it. */
internal suspend fun <T> ApplicationCall.withoutSlot(block: suspend () -> T): T = attributes[SlotKey].releasedFor(block)

/** The place of a call among those in flight. Releasing it twice does nothing. */
private class RequestSlot(
    private val slots: Semaphore,
) {
    private var isHeld = true

    fun release() {
        if (isHeld) slots.release()
        isHeld = false
    }

    suspend fun <T> releasedFor(block: suspend () -> T): T {
        release()
        val result = block()
        slots.acquire()
        isHeld = true
        return result
    }
}

private val StartedAt = TimeSource.Monotonic.markNow()

@Suppress("TooGenericExceptionCaught") // All route failures need a public status without exception details.
internal fun Application.installRequestProtection(limits: RequestLimits?) {
    val inFlight = Semaphore(HttpBounds.IN_FLIGHT)
    val gamesInFlight = Semaphore(HttpBounds.GAMES_IN_FLIGHT)
    intercept(ApplicationCallPipeline.Setup) {
        try {
            limits?.checkToken(call)
            limits?.checkAddress(call)
            checkBodySize(call.request.contentLength() ?: 0)
            val slots = if (call.isGame) gamesInFlight else inFlight
            val wait = if (isUpdatesPath(call.request.path())) UpdatesWait else Duration.ZERO
            val completed =
                withTimeoutOrNull(HttpBounds.Deadline + wait) {
                    // The body is read before taking a slot: slow clients must not use up the ones shared by everybody.
                    call.request.bufferBody()
                    // Everybody waits for a slot: a whole table, or 150 phones opening the menu, ask at the same time.
                    slots.acquire()
                    val slot = RequestSlot(slots)
                    call.attributes.put(SlotKey, slot)
                    try {
                        proceed()
                    } finally {
                        slot.release()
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

/** The game room counts apart: a night of truco on the club's network must not leave anybody without ordering. */
internal class RequestLimits(
    private val trustedProxy: String?,
    minute: () -> Long = { StartedAt.elapsedNow().inWholeMinutes },
) {
    private val addresses = WindowLimit(MAX_REQUESTS_PER_ADDRESS, minute)
    private val accounts = WindowLimit(MAX_REQUESTS_PER_ACCOUNT, minute)
    private val gameAddresses = WindowLimit(MAX_GAME_REQUESTS_PER_ADDRESS, minute)
    private val gameAccounts = WindowLimit(MAX_REQUESTS_PER_ACCOUNT, minute)
    private val tokens = WindowLimit(MAX_REQUESTS_PER_ACCOUNT, minute)
    private val gameTokens = WindowLimit(MAX_REQUESTS_PER_ACCOUNT, minute)
    private val refreshAddresses = WindowLimit(MAX_REFRESHES_PER_ADDRESS, minute)
    private val signInAddresses = WindowLimit(MAX_SIGN_INS_PER_ADDRESS, minute)
    private val signInAccounts = WindowLimit(MAX_SIGN_INS_PER_ACCOUNT, minute)

    /** Goes first: what one session has in excess must not use up the address or the slots shared by the whole club. */
    fun checkToken(call: ApplicationCall) {
        tokenOf(call)?.let { call.tokenLimit.check(it) }
    }

    fun checkAddress(call: ApplicationCall) = call.addressLimit.check(addressOf(call))

    fun checkAccount(
        call: ApplicationCall,
        id: Long,
    ) = try {
        (if (call.isGame) gameAccounts else accounts).check(id)
    } catch (error: RateLimitExceeded) {
        // The account may have other sessions: this one stops here and the address gets its request back.
        tokenOf(call)?.let { call.tokenLimit.useUp(it) }
        call.addressLimit.giveBack(addressOf(call))
        throw error
    }

    fun checkSignInAddress(call: ApplicationCall) {
        if (!call.isRefresh) signInAddresses.check(addressOf(call))
    }

    fun checkSignInAccount(email: String) = signInAccounts.check(email.lowercase())

    private val ApplicationCall.tokenLimit get() = if (isGame) gameTokens else tokens

    private val ApplicationCall.addressLimit
        get() =
            when {
                isGame -> gameAddresses
                isRefresh -> refreshAddresses
                else -> addresses
            }

    /** What tells a session apart, read like the authentication does: the same token can be sent in several ways. */
    private fun tokenOf(call: ApplicationCall): Int? =
        try {
            // The hash is enough, and neither tokens nor long headers stay in memory.
            (call.request.parseAuthorizationHeader() as? HttpAuthHeader.Single)?.blob?.hashCode()
        } catch (_: BadRequestException) {
            null
        }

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

        /** 150 people on the same Wi-Fi: following an order takes 12 each, and browsing the menu fits in up to 20. */
        const val MAX_REQUESTS_PER_ADDRESS = 3000
        const val MAX_REQUESTS_PER_ACCOUNT = 120

        /** The same 150 at a table: about 30 each, one per move and one per piece of news, plus a third of margin. */
        const val MAX_GAME_REQUESTS_PER_ADDRESS = 6000

        /** The same 150 opening the app at once: one renewal each, and one retry. */
        const val MAX_REFRESHES_PER_ADDRESS = 300
        const val MAX_SIGN_INS_PER_ADDRESS = 20
        const val MAX_SIGN_INS_PER_ACCOUNT = 10
    }
}

/** Up to [maximum] per key while [currentWindow] returns the same number. */
internal class WindowLimit(
    private val maximum: Int,
    private val currentWindow: () -> Long,
) {
    private var window = -1L
    private val counts = mutableMapOf<Any, Int>()

    @Synchronized
    fun check(key: Any) {
        val now = currentWindow()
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

    /** Leaves nothing for [key] in this window. */
    @Synchronized
    fun useUp(key: Any) {
        if (key in counts) counts[key] = maximum
    }

    /** Undoes one [check] of [key]. */
    @Synchronized
    fun giveBack(key: Any) {
        counts.computeIfPresent(key) { _, count -> (count - 1).takeIf { it > 0 } }
    }

    private companion object {
        const val MAX_KEYS = 4096
    }
}
