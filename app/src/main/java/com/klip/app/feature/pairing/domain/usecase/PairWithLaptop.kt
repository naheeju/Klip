package com.klip.app.feature.pairing.domain.usecase

import com.klip.app.feature.pairing.domain.LaptopLink
import com.klip.app.feature.pairing.domain.PairingRepository
import com.klip.app.feature.pairing.domain.model.PairResult
import com.klip.app.feature.pairing.domain.model.PairedLaptop
import com.klip.app.feature.pairing.domain.model.PairingPayload

/** Pairs with the laptop, remembers it, and connects. */
class PairWithLaptop(
    private val repository: PairingRepository,
    private val link: LaptopLink,
) {
    suspend operator fun invoke(payload: PairingPayload): PairResult {
        val deviceId = repository.deviceId()
        val result = link.pair(payload, deviceId)
        if (result is PairResult.Success) {
            val laptop = PairedLaptop(
                name = payload.laptopName,
                host = payload.host,
                port = payload.port,
                fingerprint = payload.fingerprint,
                deviceId = deviceId,
                secret = result.secret,
            )
            repository.save(laptop)
            link.connect(laptop)
        }
        return result
    }
}