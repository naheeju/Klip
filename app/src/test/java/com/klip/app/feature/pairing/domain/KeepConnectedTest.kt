package com.klip.app.feature.pairing.domain

import com.klip.app.feature.pairing.domain.model.LinkFailure
import com.klip.app.feature.pairing.domain.model.LinkStatus
import com.klip.app.feature.pairing.domain.model.PairResult
import com.klip.app.feature.pairing.domain.model.PairedLaptop
import com.klip.app.feature.pairing.domain.model.PairingPayload
import com.klip.app.feature.pairing.domain.usecase.KeepConnected
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Test

/** Runs in real time: one search interval, about five seconds. */
class KeepConnectedTest {

    private val old = PairedLaptop("laptop", "10.0.0.2", 8787, "fp", "device", "secret")
    private val stored = MutableStateFlow<PairedLaptop?>(old)

    private val repository = object : PairingRepository {
        override fun observeLaptop() = stored
        override suspend fun currentLaptop() = stored.value
        override suspend fun deviceId() = "device"
        override suspend fun save(laptop: PairedLaptop) {
            stored.value = laptop
        }

        override suspend fun clear() {
            stored.value = null
        }
    }

    /** Only the laptop's new address answers. */
    private val link = object : LaptopLink {
        override val status =
            MutableStateFlow<LinkStatus>(LinkStatus.Failed(LinkFailure.Unreachable))

        override suspend fun pair(payload: PairingPayload, deviceId: String): PairResult =
            PairResult.Unreachable

        override fun connect(laptop: PairedLaptop) {
            status.value = if (laptop.host == "10.0.0.9") {
                LinkStatus.Connected
            } else {
                LinkStatus.Failed(LinkFailure.Unreachable)
            }
        }

        override fun disconnect() = Unit
    }

    @Test
    fun savesTheDiscoveredAddressOnceItConnects() = runBlocking {
        val useCase = KeepConnected(
            repository,
            link,
            object : NetworkMonitor {
                override val joined = emptyFlow<Unit>()
            },
            object : LaptopFinder {
                override suspend fun find(fingerprint: String) = LaptopAddress("10.0.0.9", 8787)
            },
        )
        val job = launch { useCase() }

        withTimeout(15_000) { stored.first { it?.host == "10.0.0.9" } }

        assertEquals(LinkStatus.Connected, link.status.value)
        job.cancel()
    }
}
