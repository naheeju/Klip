package com.klip.app.feature.pairing.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.klip.app.feature.pairing.domain.model.PairResult
import com.klip.app.feature.pairing.domain.model.PairedLaptop
import com.klip.app.feature.pairing.domain.model.PairingPayload
import com.klip.app.feature.pairing.domain.usecase.ConnectToLaptop
import com.klip.app.feature.pairing.domain.usecase.ForgetLaptop
import com.klip.app.feature.pairing.domain.usecase.ObserveConnection
import com.klip.app.feature.pairing.domain.usecase.ObservePairedLaptop
import com.klip.app.feature.pairing.domain.usecase.PairWithLaptop
import com.klip.app.feature.pairing.domain.usecase.ParsePairingQr
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class PairingViewModel(
    private val parsePairingQr: ParsePairingQr,
    private val pairWithLaptop: PairWithLaptop,
    private val connectToLaptop: ConnectToLaptop,
    private val forgetLaptop: ForgetLaptop,
    observePairedLaptop: ObservePairedLaptop,
    observeConnection: ObserveConnection,
) : ViewModel() {

    private val step = MutableStateFlow<PairingStep>(PairingStep.Home)
    private val error = MutableStateFlow<PairingError?>(null)
    private var pairingJob: Job? = null

    val state: StateFlow<PairingUiState> = combine(
        observePairedLaptop(),
        observeConnection(),
        step,
        error,
    ) { laptop, link, step, error ->
        PairingUiState(laptop?.toSummary(), link, step, error)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PairingUiState())

    fun onScanClick() = open(PairingStep.Scanning)

    fun onPasteClick() = open(PairingStep.PastingLink)

    /** Closes the scanner or the paste dialog. Ignored while a pairing is in flight. */
    fun onDismiss() {
        if (step.value !is PairingStep.AwaitingConfirmation) step.value = PairingStep.Home
    }

    /** Called with the raw text of a scanned QR code or a pasted link. */
    fun onLinkReceived(raw: String) {
        if (step.value is PairingStep.AwaitingConfirmation) return
        when (val parsed = parsePairingQr(raw)) {
            is ParsePairingQr.Result.Failure -> {
                error.value = if (parsed.reason == ParsePairingQr.Reason.UnsupportedVersion) {
                    PairingError.UnsupportedVersion
                } else {
                    PairingError.InvalidQr
                }
                step.value = PairingStep.Home
            }

            is ParsePairingQr.Result.Success -> pair(parsed.payload)
        }
    }

    fun onCancelPairing() {
        pairingJob?.cancel()
        step.value = PairingStep.Home
    }

    fun onReconnect() {
        viewModelScope.launch { connectToLaptop() }
    }

    fun onForget() {
        viewModelScope.launch { forgetLaptop() }
    }

    private fun pair(payload: PairingPayload) {
        step.value = PairingStep.AwaitingConfirmation(payload.laptopName)
        pairingJob = viewModelScope.launch {
            val result = pairWithLaptop(payload)
            error.value = result.toError()
            step.value = PairingStep.Home
        }
    }

    private fun open(next: PairingStep) {
        error.value = null
        step.value = next
    }

    private fun PairedLaptop.toSummary() = LaptopSummary(name, "$host:$port")

    private fun PairResult.toError(): PairingError? = when (this) {
        is PairResult.Success -> null
        PairResult.Rejected -> PairingError.Rejected
        PairResult.FingerprintMismatch -> PairingError.FingerprintMismatch
        PairResult.Timeout -> PairingError.Timeout
        PairResult.Unreachable -> PairingError.Unreachable
    }
}