package com.klip.app.feature.pairing.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.klip.app.feature.pairing.ui.scanner.ScannerScreen
import org.koin.androidx.compose.koinViewModel

/** Entry point of the pairing feature: the home screen, with the scanner drawn on top of it. */
@Composable
fun PairingRoute(
    pairedContent: LazyListScope.() -> Unit,
    modifier: Modifier = Modifier,
    pairedModifier: Modifier = Modifier,
    banner: @Composable () -> Unit = {},
    viewModel: PairingViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    Box(modifier) {
        PairingScreen(
            state = state,
            onScan = viewModel::onScanClick,
            onPaste = viewModel::onPasteClick,
            onLinkSubmitted = viewModel::onLinkReceived,
            onDismiss = viewModel::onDismiss,
            onCancelPairing = viewModel::onCancelPairing,
            onReconnect = viewModel::onReconnect,
            onForget = viewModel::onForget,
            pairedContent = pairedContent,
            pairedModifier = pairedModifier,
            banner = banner,
        )

        if (state.step is PairingStep.Scanning) {
            BackHandler(onBack = viewModel::onDismiss)
            ScannerScreen(
                onResult = viewModel::onLinkReceived,
                onClose = viewModel::onDismiss,
                onPasteInstead = viewModel::onPasteClick,
            )
        }
    }
}