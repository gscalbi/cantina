package ar.com.cfbc.cantina.server

import io.netty.channel.Channel
import io.netty.channel.ChannelDuplexHandler
import io.netty.channel.ChannelHandlerContext
import io.netty.channel.ChannelPipeline
import io.netty.channel.ChannelPromise
import io.netty.handler.codec.http.HttpRequest
import io.netty.handler.codec.http.LastHttpContent
import io.netty.util.concurrent.ScheduledFuture
import java.net.InetSocketAddress
import java.util.concurrent.TimeUnit

/** Bounds the sockets that Ktor never sees as a call: silent, with unfinished headers or idle. */
internal class ConnectionLimits(
    private val trustedProxy: String?,
) {
    private var open = 0
    private val openByAddress = mutableMapOf<String, Int>()

    fun install(pipeline: ChannelPipeline) {
        val channel = pipeline.channel()
        val address = (channel.remoteAddress() as InetSocketAddress).address.hostAddress
        // Every client arrives from the proxy address, so only the total applies to it.
        val key = if (ipAddress(address) == trustedProxy) null else networkOf(address)
        if (!acquire(key)) {
            channel.close()
            return
        }
        channel.closeFuture().addListener { release(key) }
        pipeline.addAfter("codec", "stepDeadline", StepDeadlineHandler())
    }

    @Synchronized
    private fun acquire(key: String?): Boolean {
        val fromAddress = key?.let { openByAddress[it] } ?: 0
        if (open >= MAX_CONNECTIONS || fromAddress >= MAX_CONNECTIONS_PER_ADDRESS) return false
        open++
        if (key != null) openByAddress[key] = fromAddress + 1
        return true
    }

    @Synchronized
    private fun release(key: String?) {
        open--
        if (key != null) openByAddress.computeIfPresent(key) { _, count -> (count - 1).takeIf { it > 0 } }
    }

    private companion object {
        /** 150 phones keep up to 300 open, two each; with all 1024 open the server stays under 256 MB. */
        const val MAX_CONNECTIONS = 1024
        const val MAX_CONNECTIONS_PER_ADDRESS = 64
    }
}

/**
 * Closes the connection unless it finishes its current step in time: sending headers, or getting the whole response.
 * Received bytes do not extend the deadline, unlike in Ktor's requestReadTimeoutSeconds, which also ignores
 * connections without an active call.
 */
private class StepDeadlineHandler : ChannelDuplexHandler() {
    private var deadline: ScheduledFuture<*>? = null

    override fun handlerAdded(context: ChannelHandlerContext) = restart(context.channel())

    override fun handlerRemoved(context: ChannelHandlerContext) {
        deadline?.cancel(false)
    }

    override fun channelRead(
        context: ChannelHandlerContext,
        message: Any,
    ) {
        if (message is HttpRequest) {
            val wait = if (isUpdatesPath(message.uri().substringBefore('?'))) UpdatesWait.inWholeSeconds else 0
            restart(context.channel(), STEP_SECONDS + wait)
        }
        context.fireChannelRead(message)
    }

    override fun write(
        context: ChannelHandlerContext,
        message: Any,
        promise: ChannelPromise,
    ) {
        if (message is LastHttpContent) restart(context.channel())
        context.write(message, promise)
    }

    private fun restart(
        channel: Channel,
        seconds: Long = STEP_SECONDS,
    ) {
        deadline?.cancel(false)
        deadline = channel.eventLoop().schedule({ channel.close() }, seconds, TimeUnit.SECONDS)
    }

    private companion object {
        // Longer than the request deadline, so that a slow request still gets its 408.
        const val STEP_SECONDS = 15L
    }
}
