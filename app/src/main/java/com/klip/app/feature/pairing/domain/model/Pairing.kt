package com.klip.app.feature.pairing.domain.model

/** What the QR code on the laptop carries. */
data class PairingPayload(
    val host: String,
    val port: Int,
    val fingerprint: String,
    val token: String,
    val laptopName: String,
)

/** A laptop this phone is paired with. */
data class PairedLaptop(
    val name: String,
    val host: String,
    val port: Int,
    val fingerprint: String,
    val deviceId: String,
    val secret: String,
)

sealed interface PairResult {
    /** [secret] proves this phone to the laptop from now on. */
    data class Success(val secret: String) : PairResult
    data object Rejected : PairResult
    data object FingerprintMismatch : PairResult
    data object Timeout : PairResult
    data object Unreachable : PairResult
}

sealed interface LinkStatus {
    data object Idle : LinkStatus
    data object Connecting : LinkStatus
    data object Connected : LinkStatus
    data class Failed(val reason: LinkFailure) : LinkStatus
}

enum class LinkFailure { Unauthorized, FingerprintMismatch, Unreachable, Replaced, Protocol }