package com.klip.app.feature.pairing.domain.usecase

import com.klip.app.feature.pairing.domain.LaptopFinder
import com.klip.app.feature.pairing.domain.LaptopLink
import com.klip.app.feature.pairing.domain.NetworkMonitor
import com.klip.app.feature.pairing.domain.PairingRepository
import com.klip.app.feature.pairing.domain.model.LinkFailure
import com.klip.app.feature.pairing.domain.model.LinkStatus
import com.klip.app.feature.pairing.domain.model.PairedLaptop
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.seconds

/**
 * Keeps the saved laptop connected: reconnects as soon as the phone joins a
 * network, and looks for the laptop again if its address changed. Never returns.
 */
class KeepConnected(
    private val repository: PairingRepository,
    private val link: LaptopLink,
    private val network: NetworkMonitor,
    private val finder: LaptopFinder,
) {
    suspend operator fun invoke(): Unit = coroutineScope {
        // A discovered address that is being tried but has not proven itself yet.
        var candidate: PairedLaptop? = null

        launch {
            network.joined.collect {
                candidate = null
                // Skips the rest of the transport's backoff.
                repository.currentLaptop()?.let(link::connect)
            }
        }

        link.status.mapNotNull(::phaseOf).distinctUntilChanged().collectLatest { phase ->
            when (phase) {
                Phase.Up -> {
                    // Saved only now: mDNS is unauthenticated, the TLS pin is not.
                    candidate?.let { repository.save(it) }
                    candidate = null
                }

                Phase.Off -> candidate = null
                Phase.Lost -> while (true) {
                    delay(SEARCH_INTERVAL)
                    val saved = repository.currentLaptop() ?: break
                    val found = finder.find(saved.fingerprint) ?: continue
                    if (found.host == saved.host && found.port == saved.port) continue

                    val moved = saved.copy(host = found.host, port = found.port)
                    candidate = moved
                    link.connect(moved)
                    val outcome = link.status.first {
                        it is LinkStatus.Connected || it is LinkStatus.Failed
                    }
                    if (outcome !is LinkStatus.Connected) {
                        candidate = null
                        link.connect(saved)
                    }
                }
            }
        }
    }

    private enum class Phase { Up, Lost, Off }

    /** Null for states that do not change what should be done. */
    private fun phaseOf(status: LinkStatus): Phase? = when (status) {
        LinkStatus.Connected -> Phase.Up
        LinkStatus.Idle -> Phase.Off
        LinkStatus.Connecting -> null
        is LinkStatus.Failed -> Phase.Lost.takeIf { status.reason == LinkFailure.Unreachable }
    }

    private companion object {
        val SEARCH_INTERVAL = 5.seconds
    }
}
