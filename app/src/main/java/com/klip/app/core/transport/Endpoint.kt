package com.klip.app.core.transport

/** Where the laptop is, and the certificate it must present. */
data class Endpoint(
    val host: String,
    val port: Int,
    /** Lowercase hex SHA-256 of the laptop's certificate (DER). */
    val fingerprint: String,
)

/** The first message of every connection. */
data class Hello(
    val deviceId: String,
    val deviceName: String,
    val proof: Proof,
)

/** How a device proves who it is. */
sealed interface Proof {
    /** One-time token from the QR code: pairs a new device. */
    data class Token(val value: String) : Proof

    /** Device secret received when pairing: recognises a paired device. */
    data class Secret(val value: String) : Proof
}

sealed interface PairOutcome {
    data class Paired(val secret: String) : PairOutcome
    data object Rejected : PairOutcome
    data object PinMismatch : PairOutcome
    data object Timeout : PairOutcome
    data class Failed(val message: String) : PairOutcome
}

sealed interface TransportState {
    data object Idle : TransportState
    data object Connecting : TransportState
    data object Connected : TransportState
    data class Failed(val reason: FailureReason) : TransportState
}

enum class FailureReason { Unauthorized, PinMismatch, Unreachable, Replaced, Protocol }