package com.klip.app.core.transport

import org.junit.Assert.assertEquals
import org.junit.Test

class BackoffTest {

    @Test
    fun `doubles up to the cap and starts over after reset`() {
        val backoff = Backoff()

        val delays = List(7) { backoff.next() }
        assertEquals(listOf(1_000L, 2_000L, 4_000L, 8_000L, 16_000L, 30_000L, 30_000L), delays)

        backoff.reset()
        assertEquals(1_000L, backoff.next())
    }
}
