package com.klip.app.feature.pairing.domain

import kotlinx.coroutines.flow.Flow

data class LaptopAddress(val host: String, val port: Int)

/** Looks for the paired laptop on the local network. */
interface LaptopFinder {
    /** Null if no laptop presenting [fingerprint] answered in time. */
    suspend fun find(fingerprint: String): LaptopAddress?
}

interface NetworkMonitor {
    /** Emits whenever the phone joins a local network. */
    val joined: Flow<Unit>
}
