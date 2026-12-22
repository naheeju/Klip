package com.klip.app.feature.pairing.domain

import com.klip.app.feature.pairing.domain.model.PairedLaptop
import kotlinx.coroutines.flow.Flow

interface PairingRepository {
    fun observeLaptop(): Flow<PairedLaptop?>
    suspend fun currentLaptop(): PairedLaptop?

    /** Identifies this phone to laptops. Created once, kept when forgetting a laptop. */
    suspend fun deviceId(): String

    suspend fun save(laptop: PairedLaptop)
    suspend fun clear()
}