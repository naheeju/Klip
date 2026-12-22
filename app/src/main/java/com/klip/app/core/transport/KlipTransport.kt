package com.klip.app.core.transport

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString
import okio.ByteString.Companion.toByteString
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
 * long-lived socket whose progress is published in [state]. While the laptop is
 * unreachable it is retried with exponential backoff, until [disconnect].
 */
class KlipTransport(
    private val client: OkHttpClient,
    private val scope: CoroutineScope,
) {

    private val _state = MutableStateFlow<TransportState>(TransportState.Idle)
    val state: StateFlow<TransportState> = _state.asStateFlow()

    private val _frames = MutableSharedFlow<Frame>(
        extraBufferCapacity = 1,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )

    /** Content pushed by the laptop. Only the latest one matters. */
    val frames: SharedFlow<Frame> = _frames.asSharedFlow()

    /** Sends text if connected. The laptop accepts at most 1 MiB. */
    fun sendText(text: String): Boolean = synchronized(lock) {
        val ws = current
        if (ws == null || _state.value != TransportState.Connected ||
            text.encodeToByteArray().size > MAX_TEXT_BYTES
        ) {
            false
        } else {
            ws.send(Protocol.encodeText(text))
        }
    }

    /** Sends an image if connected. Returns false if it could not be queued. */
    fun sendImage(bytes: ByteArray): Boolean = synchronized(lock) {
        val ws = current
        // OkHttp closes the socket when its send queue would exceed 16 MiB.
        if (ws == null || _state.value != TransportState.Connected ||
            ws.queueSize() + bytes.size > MAX_QUEUE_BYTES
        ) {
            false
        } else {
            ws.send(Protocol.encodeImageHeader(bytes.size)) && ws.send(bytes.toByteString())
        }
    }

    private val lock = Any()
    private val sessions = AtomicInteger()
    private var activeSession = 0
    private var current: WebSocket? = null
    private var retry: Job? = null
    private val backoff = Backoff()

    /**
     * Pairs this device with the laptop that shows [hello]'s token.
     *
     * The laptop answers only after the user confirms in the terminal, so this
     * waits a good while. No client pings are sent on this socket: the daemon
     * is not reading while it waits for that confirmation.
     */
    suspend fun pair(endpoint: Endpoint, hello: Hello): PairOutcome =
        withTimeoutOrNull(PAIR_TIMEOUT_MS.milliseconds) { awaitPairing(endpoint, hello) }
            ?: PairOutcome.Timeout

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
        val id = synchronized(lock) {
            retry?.cancel()
            retry = null
            backoff.reset()
            startSession()
        }
        open(id, endpoint, hello)
    }

    fun disconnect() {
        synchronized(lock) {
            retry?.cancel()
            retry = null
            backoff.reset()
            activeSession = sessions.incrementAndGet()
            current?.cancel()
            current = null
            _state.value = TransportState.Idle
        }
    }

    /** Makes a new session the active one and drops the old socket. Call with [lock] held. */
    private fun startSession(): Int {
        activeSession = sessions.incrementAndGet()
        current?.cancel()
        current = null
        _state.value = TransportState.Connecting
        return activeSession
    }

    private fun open(id: Int, endpoint: Endpoint, hello: Hello) {
        val ws = client.pinnedTo(endpoint.fingerprint)
            .newBuilder()
            .pingInterval(PING_INTERVAL_S, TimeUnit.SECONDS)
            .build()
            .newWebSocket(request(endpoint), Session(id, endpoint, hello))

        synchronized(lock) {
            if (activeSession == id) {
                current = ws
            } else {
                ws.cancel()
            }
            Unit
        }
    }

    /**
     * Publishes why session [id] ended and, if the laptop was merely unreachable,
     * schedules another attempt. Other reasons need the user, so they are final.
     */
    private fun fail(id: Int, reason: FailureReason, endpoint: Endpoint, hello: Hello) {
        synchronized(lock) {
            if (activeSession != id) return
            _state.value = TransportState.Failed(reason)
            // One socket can report its end twice; keep a single pending retry.
            if (reason != FailureReason.Unreachable || retry != null) return

            val wait = backoff.next()
            retry = scope.launch {
                delay(wait)
                val next = synchronized(lock) {
                    // connect() or disconnect() may have taken over while we slept.
                    if (activeSession != id) return@launch
                    retry = null
                    startSession()
                }
                open(next, endpoint, hello)
            }
        }
    }

    private inner class Session(
        private val id: Int,
        private val endpoint: Endpoint,
        private val hello: Hello,
    ) : WebSocketListener() {

        override fun onOpen(webSocket: WebSocket, response: Response) {
            webSocket.send(Protocol.encodeHello(hello))
        }

        override fun onMessage(webSocket: WebSocket, text: String) {
            val message = Protocol.decode(text)
            synchronized(lock) {
                if (activeSession != id) return
                when (message) {
                    is ServerMessage.Hello -> {
                        backoff.reset()
                        _state.value = TransportState.Connected
                    }

                    is ServerMessage.Text -> _frames.tryEmit(Frame.Text(message.text))
                    else -> Unit
                }
                Unit
            }
        }

        /** The laptop only sends binary frames right after an image header. */
        override fun onMessage(webSocket: WebSocket, bytes: ByteString) {
            synchronized(lock) {
                if (activeSession == id) _frames.tryEmit(Frame.Image(bytes.toByteArray()))
                Unit
            }
        }

        override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
            webSocket.close(NORMAL_CLOSE, null)
            fail(id, closeReason(code), endpoint, hello)
        }

        override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
            val reason =
                if (t.isPinMismatch()) FailureReason.PinMismatch else FailureReason.Unreachable
            fail(id, reason, endpoint, hello)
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
        const val MAX_TEXT_BYTES = 1 shl 20
        const val MAX_QUEUE_BYTES = 16L * 1024 * 1024 - 1024
        const val PING_INTERVAL_S = 30L

        /** Token validity is 3 minutes; the terminal confirmation takes up to 1 more. */
        const val PAIR_TIMEOUT_MS = 90_000L
    }
}