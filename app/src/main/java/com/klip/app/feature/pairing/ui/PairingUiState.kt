package com.klip.app.feature.pairing.ui

import com.klip.app.feature.pairing.domain.model.LinkStatus

sealed interface PairingStep {
    data object Home : PairingStep
    data object Scanning : PairingStep
    data object PastingLink : PairingStep
    data class AwaitingConfirmation(val laptopName: String) : PairingStep
}

enum class PairingError {
    InvalidQr,
    UnsupportedVersion,
    Rejected,
    FingerprintMismatch,
    Timeout,
    Unreachable,
}

/** What the home screen shows about the paired laptop. Never carries the secret. */
data class LaptopSummary(val name: String, val address: String)

data class PairingUiState(
    val laptop: LaptopSummary? = null,
    val link: LinkStatus = LinkStatus.Idle,
    val step: PairingStep = PairingStep.Home,
    val error: PairingError? = null,
)