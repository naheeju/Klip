package com.klip.app.feature.pairing.domain

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReconnectAnnouncerTest {

    private val announcer = ReconnectAnnouncer(minOutageMs = 10_000)

    @Test
    fun announcesTheFirstConnection() {
        assertFalse(announcer.onStatus(connected = false, nowMs = 0))
        assertTrue(announcer.onStatus(connected = true, nowMs = 100))
    }

    @Test
    fun staysQuietAfterAShortDrop() {
        announcer.onStatus(connected = true, nowMs = 0)
        announcer.onStatus(connected = false, nowMs = 1_000)
        assertFalse(announcer.onStatus(connected = true, nowMs = 3_000))
    }

    @Test
    fun measuresAnOutageFromItsStart() {
        announcer.onStatus(connected = true, nowMs = 0)
        announcer.onStatus(connected = false, nowMs = 1_000)
        announcer.onStatus(connected = false, nowMs = 9_000)
        assertTrue(announcer.onStatus(connected = true, nowMs = 12_000))
    }
}
