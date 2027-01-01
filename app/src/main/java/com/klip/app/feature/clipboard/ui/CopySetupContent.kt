package com.klip.app.feature.clipboard.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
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
    var showHelp by rememberSaveable { mutableStateOf(false) }
    val onRoot = state.ready && state.mode == CopyMode.Root
    val colors = MaterialTheme.colorScheme

    Surface(
        shape = RoundedCornerShape(24.dp),
        // Matches the laptop card above.
        color = colors.primaryContainer,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = CircleShape,
                    color = colors.surface,
                ) {
                    Icon(
                        painterResource(if (state.ready) R.drawable.ic_check else R.drawable.ic_copy),
                        contentDescription = null,
                        tint = colors.primary,
                        modifier = Modifier
                            .padding(12.dp)
                            .size(20.dp),
                    )
                }
                Column(
                    Modifier
                        .weight(1f)
                        .padding(horizontal = 12.dp),
                ) {
                    Text(
                        stringResource(R.string.copy_title),
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                    )
                    Text(
                        stringResource(state.summary()),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                IconButton(onClick = { showHelp = true }) {
                    Icon(
                        painterResource(R.drawable.ic_info),
                        contentDescription = stringResource(R.string.copy_help),
                        // Follows the system's dynamic color.
                        tint = colors.primary,
                    )
                }
            }
            // Also offered over a working ADB grant: only root survives a reboot unattended.
            if (!onRoot) {
                Button(
                    onClick = onRootSetup,
                    enabled = !state.working,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        stringResource(
                            if (state.ready) R.string.copy_root_switch
                            else R.string.copy_root_button,
                        ),
                    )
                }
            }
            state.error?.let {
                Text(
                    stringResource(
                        if (it == RootSetup.NoRoot) R.string.copy_no_root
                        else R.string.copy_root_failed,
                    ),
                    color = colors.error,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }

    if (showHelp) {
        CopyHelpSheet(
            pkg = pkg,
            working = state.working,
            rootActive = onRoot,
            onRootSetup = {
                showHelp = false
                onRootSetup()
            },
            onDismiss = { showHelp = false },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CopyHelpSheet(
    pkg: String,
    working: Boolean,
    rootActive: Boolean,
    onRootSetup: () -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(stringResource(R.string.copy_help), style = MaterialTheme.typography.titleLarge)
            if (rootActive) {
                RootActiveSection()
            } else {
                HelpSection(R.string.help_root_title, R.string.help_root_steps) {
                    Button(
                        onClick = onRootSetup,
                        enabled = !working,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(stringResource(R.string.copy_root_button))
                    }
                }
                HelpSection(R.string.help_adb_title, R.string.help_adb_intro) {
                    AdbSteps(pkg)
                }
            }
        }
    }
}

@Composable
private fun AdbSteps(pkg: String) {
    HelpText(R.string.help_adb_step_developer)
    HelpText(R.string.help_adb_step_debugging)
    HelpText(R.string.help_adb_step_install)
    HelpCommand("sudo apt install adb")
    HelpText(R.string.help_adb_step_connect)
    HelpCommand("adb devices")
    HelpText(R.string.help_adb_step_check)
    HelpText(R.string.help_adb_step_grant)
    HelpCommand("adb shell pm grant $pkg android.permission.READ_LOGS")
    HelpCommand("adb shell appops set $pkg SYSTEM_ALERT_WINDOW allow")
    HelpCommand("adb shell am force-stop $pkg")
    HelpText(R.string.help_adb_step_open)
    HelpText(R.string.help_adb_step_restart)
    HelpText(R.string.help_adb_step_battery)
}

@Composable
private fun HelpText(text: Int) {
    Text(stringResource(text), style = MaterialTheme.typography.bodyMedium)
}

/** Selectable, so the command can be copied and sent to the laptop. */
@Composable
private fun HelpCommand(command: String) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth(),
    ) {
        SelectionContainer {
            Text(
                command,
                modifier = Modifier.padding(12.dp),
                style = MaterialTheme.typography.bodySmall,
                fontFamily = FontFamily.Monospace,
            )
        }
    }
}

// Root is already set up: nothing left to tap, and the ADB steps would be
// misleading busywork at this point, so the sheet shows status instead of steps.
@Composable
private fun RootActiveSection() {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                painterResource(R.drawable.ic_check),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
            Text(stringResource(R.string.copy_root_active), style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun HelpSection(title: Int, steps: Int, extra: @Composable () -> Unit) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(title), style = MaterialTheme.typography.titleSmall)
            Text(stringResource(steps), style = MaterialTheme.typography.bodyMedium)
            extra()
        }
    }
}

private fun CopySetupUiState.summary(): Int = when {
    !ready -> R.string.copy_intro
    mode == CopyMode.Root -> R.string.copy_on_root
    else -> R.string.copy_on_adb
}
