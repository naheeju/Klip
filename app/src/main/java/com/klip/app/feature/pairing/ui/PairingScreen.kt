package com.klip.app.feature.pairing.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.klip.app.R
import com.klip.app.feature.pairing.domain.model.LinkFailure
import com.klip.app.feature.pairing.domain.model.LinkStatus

@Composable
fun PairingScreen(
    state: PairingUiState,
    onScan: () -> Unit,
    onPaste: () -> Unit,
    onLinkSubmitted: (String) -> Unit,
    onDismiss: () -> Unit,
    onCancelPairing: () -> Unit,
    onReconnect: () -> Unit,
    onForget: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineLarge)

        val laptop = state.laptop
        if (laptop == null) {
            Text(
                stringResource(R.string.pairing_intro),
                style = MaterialTheme.typography.bodyLarge,
            )
            Button(onClick = onScan, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.pairing_scan))
            }
            OutlinedButton(onClick = onPaste, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.pairing_paste))
            }
        } else {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(laptop.name, style = MaterialTheme.typography.titleLarge)
                    Text(laptop.address, style = MaterialTheme.typography.bodyMedium)
                    Text(
                        stringResource(state.link.label()),
                        style = MaterialTheme.typography.bodyLarge,
                        color = if (state.link is LinkStatus.Failed) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.primary
                        },
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (state.link !is LinkStatus.Connected) {
                    Button(onClick = onReconnect) { Text(stringResource(R.string.pairing_reconnect)) }
                }
                OutlinedButton(onClick = onForget) { Text(stringResource(R.string.pairing_forget)) }
            }
        }

        state.error?.let {
            Text(
                stringResource(it.message()),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }

    when (val step = state.step) {
        PairingStep.PastingLink -> PasteLinkDialog(
            onSubmit = onLinkSubmitted,
            onDismiss = onDismiss
        )

        is PairingStep.AwaitingConfirmation -> AwaitingDialog(step.laptopName, onCancelPairing)
        PairingStep.Home, PairingStep.Scanning -> Unit // the scanner is drawn by PairingRoute
    }
}

@Composable
private fun PasteLinkDialog(onSubmit: (String) -> Unit, onDismiss: () -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.pairing_paste_title)) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                placeholder = { Text("klip://pair?…") },
                minLines = 3,
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            TextButton(onClick = { onSubmit(text) }, enabled = text.isNotBlank()) {
                Text(stringResource(R.string.pairing_paste_confirm))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun AwaitingDialog(laptopName: String, onCancel: () -> Unit) {
    AlertDialog(
        onDismissRequest = {},
        title = { Text(stringResource(R.string.pairing_waiting_title)) },
        text = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                CircularProgressIndicator(Modifier.size(32.dp))
                Text(stringResource(R.string.pairing_waiting_body, laptopName))
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onCancel) { Text(stringResource(R.string.cancel)) } },
    )
}

private fun LinkStatus.label(): Int = when (this) {
    LinkStatus.Idle -> R.string.link_idle
    LinkStatus.Connecting -> R.string.link_connecting
    LinkStatus.Connected -> R.string.link_connected
    is LinkStatus.Failed -> when (reason) {
        LinkFailure.Unauthorized -> R.string.link_unauthorized
        LinkFailure.FingerprintMismatch -> R.string.link_fingerprint
        LinkFailure.Unreachable -> R.string.link_unreachable
        LinkFailure.Replaced -> R.string.link_replaced
        LinkFailure.Protocol -> R.string.link_protocol
    }
}

private fun PairingError.message(): Int = when (this) {
    PairingError.InvalidQr -> R.string.error_invalid_qr
    PairingError.UnsupportedVersion -> R.string.error_unsupported_version
    PairingError.Rejected -> R.string.error_rejected
    PairingError.FingerprintMismatch -> R.string.error_fingerprint
    PairingError.Timeout -> R.string.error_timeout
    PairingError.Unreachable -> R.string.error_unreachable
}