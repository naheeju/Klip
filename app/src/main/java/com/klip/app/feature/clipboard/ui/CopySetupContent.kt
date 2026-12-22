package com.klip.app.feature.clipboard.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.klip.app.R
import com.klip.app.feature.clipboard.domain.CopyMode
import com.klip.app.feature.clipboard.domain.RootSetup
import org.koin.androidx.compose.koinViewModel

/** The automatic copy sync card, as a list item of the home screen. */
@Composable
fun copySetupContent(viewModel: CopySetupViewModel = koinViewModel()): LazyListScope.() -> Unit {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.onResume() }
    val pkg = LocalContext.current.packageName

    return {
        item(key = "copy_setup") { CopySetupCard(state, pkg, viewModel::onRootSetup) }
    }
}

@Composable
private fun CopySetupCard(state: CopySetupUiState, pkg: String, onRootSetup: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp),
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.copy_title), style = MaterialTheme.typography.titleMedium)
            if (state.ready) {
                Text(
                    stringResource(
                        if (state.mode == CopyMode.Root) R.string.copy_on_root
                        else R.string.copy_on_adb,
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                )
                // Root can be revoked later, so setup stays repeatable.
                if (state.mode == CopyMode.Root) {
                    TextButton(onClick = onRootSetup, enabled = !state.working) {
                        Text(stringResource(R.string.copy_root_again))
                    }
                }
            } else {
                Text(
                    stringResource(R.string.copy_intro),
                    style = MaterialTheme.typography.bodyMedium,
                )
                Button(onClick = onRootSetup, enabled = !state.working) {
                    Text(stringResource(R.string.copy_root_button))
                }
                Text(
                    stringResource(R.string.copy_adb_hint),
                    style = MaterialTheme.typography.bodySmall,
                )
                SelectionContainer {
                    Text(
                        "adb shell pm grant $pkg android.permission.READ_LOGS\n" +
                            "adb shell appops set $pkg SYSTEM_ALERT_WINDOW allow\n" +
                            "adb shell am force-stop $pkg",
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                    )
                }
            }
            state.error?.let {
                Text(
                    stringResource(
                        if (it == RootSetup.NoRoot) R.string.copy_no_root
                        else R.string.copy_root_failed,
                    ),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}
