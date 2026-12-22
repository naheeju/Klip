package com.klip.app.core.transport

/** Reconnect delays in milliseconds: 1s, 2s, 4s, ... capped at 30s. Not thread-safe. */
internal class Backoff(
    private val initialMs: Long = 1_000,
    private val maxMs: Long = 30_000,
) {
    private var nextMs = initialMs

    fun next(): Long = nextMs.also { nextMs = (it * 2).coerceAtMost(maxMs) }

    fun reset() {
        nextMs = initialMs
    }
}
