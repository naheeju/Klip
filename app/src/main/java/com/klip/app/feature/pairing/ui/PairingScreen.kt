package com.klip.app.feature.pairing.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.klip.app.R
import com.klip.app.core.ui.CollapsingTopBar
import com.klip.app.feature.pairing.domain.model.LinkFailure
import com.klip.app.feature.pairing.domain.model.LinkStatus

@OptIn(ExperimentalMaterial3Api::class)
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
    pairedContent: LazyListScope.() -> Unit,
    modifier: Modifier = Modifier,
    pairedModifier: Modifier = Modifier,
    banner: @Composable () -> Unit = {},
) {
    val laptop = state.laptop
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    Scaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = { CollapsingTopBar(stringResource(R.string.app_name), scrollBehavior) },
    ) { inner ->
        if (laptop == null) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(inner)
                    .verticalScroll(rememberScrollState())
                    .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                banner()
                Icon(
                    painterResource(R.drawable.ic_klip),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(96.dp),
                )
                Text(
                    stringResource(R.string.pairing_intro),
                    style = MaterialTheme.typography.bodyLarge,
                    textAlign = TextAlign.Center,
                )
                Button(
                    onClick = onScan,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp),
                ) {
                    ButtonLabel(R.drawable.ic_qr, R.string.pairing_scan)
                }
                FilledTonalButton(
                    onClick = onPaste,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp),
                ) {
                    ButtonLabel(R.drawable.ic_link, R.string.pairing_paste)
                }
                ErrorText(state.error)
            }
        } else {
            LazyColumn(
                Modifier
                    .fillMaxSize()
                    .padding(inner)
                    .then(pairedModifier),
                contentPadding = PaddingValues(16.dp),
            ) {
                item(key = "banner") { banner() }
                item(key = "laptop") {
                    LaptopCard(laptop, state.link, onReconnect, onForget)
                    ErrorText(state.error)
                }
                pairedContent()
            }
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
private fun ButtonLabel(icon: Int, text: Int) {
    Icon(painterResource(icon), contentDescription = null, modifier = Modifier.size(20.dp))
    Spacer(Modifier.width(8.dp))
    Text(stringResource(text))
}

@Composable
private fun ErrorText(error: PairingError?) {
    if (error == null) return
    Text(
        stringResource(error.message()),
        color = MaterialTheme.colorScheme.error,
        style = MaterialTheme.typography.bodyMedium,
    )
}

@Composable
private fun LaptopCard(
    laptop: LaptopSummary,
    link: LinkStatus,
    onReconnect: () -> Unit,
    onForget: () -> Unit,
) {
    var confirmForget by rememberSaveable { mutableStateOf(false) }
    val status = if (link is LinkStatus.Failed) {
        MaterialTheme.colorScheme.error
    } else {
        MaterialTheme.colorScheme.primary
    }

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surface) {
                    Icon(
                        painterResource(R.drawable.ic_laptop),
                        contentDescription = null,
                        tint = status,
                        modifier = Modifier
                            .padding(12.dp)
                            .size(24.dp),
                    )
                }
                Column(
                    Modifier
                        .weight(1f)
                        .padding(horizontal = 12.dp),
                ) {
                    Text(
                        laptop.name,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        laptop.address,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                    )
                }
                IconButton(onClick = { confirmForget = true }) {
                    Icon(
                        painterResource(R.drawable.ic_link_off),
                        contentDescription = stringResource(R.string.pairing_forget),
                    )
                }
            }
            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surface) {
                Row(
                    Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        Modifier
                            .size(8.dp)
                            .background(status, CircleShape),
                    )
                    Text(stringResource(link.label()), style = MaterialTheme.typography.labelMedium)
                }
            }
            if (link !is LinkStatus.Connected) {
                Button(onClick = onReconnect) { Text(stringResource(R.string.pairing_reconnect)) }
            }
        }
    }

    if (confirmForget) {
        AlertDialog(
            onDismissRequest = { confirmForget = false },
            title = { Text(stringResource(R.string.forget_title)) },
            text = { Text(stringResource(R.string.forget_body)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmForget = false
                    onForget()
                }) { Text(stringResource(R.string.pairing_forget)) }
            },
            dismissButton = {
                TextButton(onClick = {
                    confirmForget = false
                }) { Text(stringResource(R.string.cancel)) }
            },
        )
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