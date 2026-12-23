package com.klip.app.feature.update.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.klip.app.R
import org.koin.androidx.compose.koinViewModel

/** The "new version" card at the top of the home screen. Draws nothing when up to date. */
@Composable
fun updateBanner(viewModel: UpdateViewModel = koinViewModel()): @Composable () -> Unit {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.onResume() }

    return { UpdateCard(state, viewModel::onInstall) }
}

// No close button on purpose: the card stays until the new version is installed.
@Composable
private fun UpdateCard(state: UpdateUiState, onInstall: () -> Unit) {
    val release = state.release ?: return
    val step = state.step

    Surface(
        shape = RoundedCornerShape(24.dp),
        // Stands apart from the primaryContainer cards below.
        color = MaterialTheme.colorScheme.tertiaryContainer,
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 12.dp),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                stringResource(R.string.update_title, release.version),
                style = MaterialTheme.typography.titleMedium,
            )
            if (release.notes.isNotEmpty()) {
                Text(
                    release.notes,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 6,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (step is UpdateStep.Downloading) {
                LinearProgressIndicator(
                    progress = { step.percent / 100f },
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    stringResource(R.string.update_downloading, step.percent),
                    style = MaterialTheme.typography.labelMedium,
                )
            } else {
                if (step == UpdateStep.NeedsPermission || step == UpdateStep.Failed) {
                    Text(
                        stringResource(
                            if (step == UpdateStep.Failed) R.string.update_failed
                            else R.string.update_permission,
                        ),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                Button(onClick = onInstall, modifier = Modifier.fillMaxWidth()) {
                    Text(
                        stringResource(
                            when (step) {
                                UpdateStep.Failed -> R.string.update_retry
                                UpdateStep.Downloaded, UpdateStep.NeedsPermission -> R.string.update_ready
                                else -> R.string.update_install
                            },
                        ),
                    )
                }
            }
        }
    }
}
