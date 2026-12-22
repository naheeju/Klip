package com.klip.app.feature.pairing.data

import com.klip.app.core.transport.Endpoint
import com.klip.app.core.transport.FailureReason
import com.klip.app.core.transport.Hello
import com.klip.app.core.transport.KlipTransport
import com.klip.app.core.transport.PairOutcome
import com.klip.app.core.transport.Proof
import com.klip.app.core.transport.TransportState
import com.klip.app.feature.pairing.domain.LaptopLink
import com.klip.app.feature.pairing.domain.model.LinkFailure
import com.klip.app.feature.pairing.domain.model.LinkStatus
import com.klip.app.feature.pairing.domain.model.PairResult
import com.klip.app.feature.pairing.domain.model.PairedLaptop
import com.klip.app.feature.pairing.domain.model.PairingPayload
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** Adapts [KlipTransport] to the pairing feature's [LaptopLink]. */
class WsLaptopLink(
    private val transport: KlipTransport,
    private val deviceName: String,
) : LaptopLink {

    override val status: Flow<LinkStatus> = transport.state.map { it.toStatus() }

    override suspend fun pair(payload: PairingPayload, deviceId: String): PairResult =
        transport.pair(
            Endpoint(payload.host, payload.port, payload.fingerprint),
            Hello(deviceId, deviceName, Proof.Token(payload.token)),
        ).toResult()

    override fun connect(laptop: PairedLaptop) = transport.connect(
        Endpoint(laptop.host, laptop.port, laptop.fingerprint),
        Hello(laptop.deviceId, deviceName, Proof.Secret(laptop.secret)),
    )

    override fun disconnect() = transport.disconnect()

    private fun PairOutcome.toResult(): PairResult = when (this) {
        is PairOutcome.Paired -> PairResult.Success(secret)
        PairOutcome.Rejected -> PairResult.Rejected
        PairOutcome.PinMismatch -> PairResult.FingerprintMismatch
        PairOutcome.Timeout -> PairResult.Timeout
        is PairOutcome.Failed -> PairResult.Unreachable
    }

    private fun TransportState.toStatus(): LinkStatus = when (this) {
        TransportState.Idle -> LinkStatus.Idle
        TransportState.Connecting -> LinkStatus.Connecting
        TransportState.Connected -> LinkStatus.Connected
        is TransportState.Failed -> LinkStatus.Failed(
            when (reason) {
                FailureReason.Unauthorized -> LinkFailure.Unauthorized
                FailureReason.PinMismatch -> LinkFailure.FingerprintMismatch
                FailureReason.Unreachable -> LinkFailure.Unreachable
                FailureReason.Replaced -> LinkFailure.Replaced
                FailureReason.Protocol -> LinkFailure.Protocol
            },
        )
    }
}