package com.klip.app.feature.pairing.domain.usecase

import com.klip.app.feature.pairing.domain.LaptopLink
import com.klip.app.feature.pairing.domain.PairingRepository
import com.klip.app.feature.pairing.domain.model.LinkStatus
import com.klip.app.feature.pairing.domain.model.PairedLaptop
import kotlinx.coroutines.flow.Flow

/** Connects to the saved laptop, if there is one. Called when the app starts. */
class ConnectToLaptop(
    private val repository: PairingRepository,
    private val link: LaptopLink,
) {
    suspend operator fun invoke() {
        repository.currentLaptop()?.let(link::connect)
    }
}

class ObserveConnection(private val link: LaptopLink) {
    operator fun invoke(): Flow<LinkStatus> = link.status
}

class ObservePairedLaptop(private val repository: PairingRepository) {
    operator fun invoke(): Flow<PairedLaptop?> = repository.observeLaptop()
}

/** Forgets the laptop on this phone. The laptop keeps its record until it is removed there. */
class ForgetLaptop(
    private val repository: PairingRepository,
    private val link: LaptopLink,
) {
    suspend operator fun invoke() {
        link.disconnect()
        repository.clear()
    }
}