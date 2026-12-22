package com.klip.app.feature.pairing.domain

import com.klip.app.feature.pairing.domain.model.LinkStatus
import com.klip.app.feature.pairing.domain.model.PairResult
import com.klip.app.feature.pairing.domain.model.PairedLaptop
import com.klip.app.feature.pairing.domain.model.PairingPayload
import kotlinx.coroutines.flow.Flow

/** The connection to the laptop, as the pairing feature sees it. */
interface LaptopLink {
    val status: Flow<LinkStatus>

    /** Pairs with the laptop in [payload]. May wait for the user to confirm on the laptop. */
    suspend fun pair(payload: PairingPayload, deviceId: String): PairResult

    fun connect(laptop: PairedLaptop)
    fun disconnect()
}