package com.klip.app.core.transport

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlin.coroutines.resume
import kotlin.time.Duration.Companion.milliseconds

/**
 * WebSocket client for the laptop daemon. It knows frames and TLS pinning, and
 * nothing about features.
 *
 * [pair] is a one-shot exchange on its own socket. [connect] keeps one
 * long-lived socket whose progress is published in [state].
 */
class KlipTransport(private val client: OkHttpClient) {

    private val _state = MutableStateFlow<TransportState>(TransportState.Idle)
    val state: StateFlow<TransportState> = _state.asStateFlow()

    private val lock = Any()
    private val sessions = AtomicInteger()
    private var activeSession = 0
    private var current: WebSocket? = null

    /**
     * Pairs this device with the laptop that shows [hello]'s token.
     *
     * The laptop answers only after the user confirms in the terminal, so this
     * waits a good while. No client pings are sent on this socket: the daemon
     * is not reading while it waits for that confirmation.
     */
    suspend fun pair(endpoint: Endpoint, hello: Hello): PairOutcome =
        withTimeoutOrNull(PAIR_TIMEOUT_MS.milliseconds) { awaitPairing(endpoint, hello) } ?: PairOutcome.Timeout

    private suspend fun awaitPairing(endpoint: Endpoint, hello: Hello): PairOutcome =
        suspendCancellableCoroutine { cont ->
            val finished = AtomicBoolean(false)
            fun finish(ws: WebSocket, outcome: PairOutcome, close: Boolean) {
                if (!finished.compareAndSet(false, true)) return
                if (close) ws.close(NORMAL_CLOSE, null)
                cont.resume(outcome)
            }

            val ws = client.pinnedTo(endpoint.fingerprint).newWebSocket(
                request(endpoint),
                object : WebSocketListener() {
                    override fun onOpen(webSocket: WebSocket, response: Response) {
                        webSocket.send(Protocol.encodeHello(hello))
                    }

                    override fun onMessage(webSocket: WebSocket, text: String) {
                        when (val m = Protocol.decode(text)) {
                            is ServerMessage.Hello -> finish(
                                webSocket,
                                m.secret?.let { PairOutcome.Paired(it) }
                                    ?: PairOutcome.Failed("the laptop sent no secret"),
                                close = true,
                            )

                            is ServerMessage.Error ->
                                finish(webSocket, PairOutcome.Failed(m.message), close = true)

                            else -> Unit
                        }
                    }

                    override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                        finish(webSocket, closeOutcome(code), close = true)
                    }

                    override fun onFailure(
                        webSocket: WebSocket,
                        t: Throwable,
                        response: Response?
                    ) {
                        finish(webSocket, failureOutcome(t), close = false)
                    }
                },
            )
            cont.invokeOnCancellation { ws.cancel() }
        }

    /** Connects with a paired device's secret, replacing any earlier connection. */
    fun connect(endpoint: Endpoint, hello: Hello) {
        val id = sessions.incrementAndGet()
        val old = synchronized(lock) {
            activeSession = id
            current.also { current = null }
        }
        old?.cancel()
        _state.value = TransportState.Connecting

        val ws = client.pinnedTo(endpoint.fingerprint)
            .newBuilder()
            .pingInterval(PING_INTERVAL_S, TimeUnit.SECONDS)
            .build()
            .newWebSocket(request(endpoint), Session(id, hello))

        val stale = synchronized(lock) {
            if (activeSession == id) {
                current = ws
                false
            } else {
                true
            }
        }
        if (stale) ws.cancel()
    }

    fun disconnect() {
        val old = synchronized(lock) {
            activeSession = sessions.incrementAndGet()
            current.also { current = null }
        }
        old?.cancel()
        _state.value = TransportState.Idle
    }

    private inner class Session(private val id: Int, private val hello: Hello) :
        WebSocketListener() {
        private fun isActive() = synchronized(lock) { activeSession == id }

        override fun onOpen(webSocket: WebSocket, response: Response) {
            webSocket.send(Protocol.encodeHello(hello))
        }

        override fun onMessage(webSocket: WebSocket, text: String) {
            if (!isActive()) return
            if (Protocol.decode(text) is ServerMessage.Hello) _state.value =
                TransportState.Connected
        }

        override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
            webSocket.close(NORMAL_CLOSE, null)
            if (isActive()) _state.value = TransportState.Failed(closeReason(code))
        }

        override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
            if (!isActive()) return
            _state.value = TransportState.Failed(
                if (t.isPinMismatch()) FailureReason.PinMismatch else FailureReason.Unreachable,
            )
        }
    }

    private fun request(e: Endpoint): Request = Request.Builder()
        .url(
            HttpUrl.Builder().scheme("https").host(e.host).port(e.port).addPathSegment("ws").build()
        )
        .build()

    private fun closeOutcome(code: Int): PairOutcome = when (code) {
        Protocol.CLOSE_UNAUTHORIZED -> PairOutcome.Rejected
        Protocol.CLOSE_UNSUPPORTED_VERSION -> PairOutcome.Failed("the laptop speaks another protocol version")
        else -> PairOutcome.Failed("the laptop closed the connection ($code)")
    }

    private fun closeReason(code: Int): FailureReason = when (code) {
        Protocol.CLOSE_UNAUTHORIZED -> FailureReason.Unauthorized
        Protocol.CLOSE_REPLACED -> FailureReason.Replaced
        Protocol.CLOSE_UNSUPPORTED_VERSION -> FailureReason.Protocol
        else -> FailureReason.Unreachable
    }

    private fun failureOutcome(t: Throwable): PairOutcome =
        if (t.isPinMismatch()) PairOutcome.PinMismatch else PairOutcome.Failed(
            t.message ?: "connection failed"
        )

    private companion object {
        const val NORMAL_CLOSE = 1000
        const val PING_INTERVAL_S = 30L

        /** Token validity is 3 minutes; the terminal confirmation takes up to 1 more. */
        const val PAIR_TIMEOUT_MS = 90_000L
    }
}