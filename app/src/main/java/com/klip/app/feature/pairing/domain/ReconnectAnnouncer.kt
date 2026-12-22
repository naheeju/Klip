package com.klip.app.feature.pairing.domain

/**
 * Decides when a connection is worth telling the user about: the first one
 * since start (e.g. after a reboot) and any that ends a real outage.
 */
class ReconnectAnnouncer(private val minOutageMs: Long = 10_000) {
    private var announcedBefore = false
    private var downSince: Long? = null

    /** Returns true if the user should be notified. [nowMs] must be monotonic. */
    fun onStatus(connected: Boolean, nowMs: Long): Boolean {
        if (!connected) {
            if (downSince == null) downSince = nowMs
            return false
        }
        val outage = downSince?.let { nowMs - it } ?: 0
        downSince = null
        val announce = !announcedBefore || outage >= minOutageMs
        announcedBefore = true
        return announce
    }
}
