package com.klip.app.feature.clipboard.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.klip.app.feature.clipboard.domain.CopyAccess
import com.klip.app.feature.clipboard.domain.CopyMode
import com.klip.app.feature.clipboard.domain.RootSetup
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class CopySetupUiState(
    val mode: CopyMode = CopyMode.None,
    val ready: Boolean = false,
    val working: Boolean = false,
    val error: RootSetup? = null,
    /** Bumped to re-read permissions that no flow reports. */
    val checks: Int = 0,
)

class CopySetupViewModel(private val access: CopyAccess) : ViewModel() {

    private val progress = MutableStateFlow(CopySetupUiState())

    val state: StateFlow<CopySetupUiState> = combine(access.mode, progress) { mode, progress ->
        progress.copy(mode = mode, ready = mode != CopyMode.None && access.canOpenReader())
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CopySetupUiState())

    fun onResume() {
        access.refresh()
        // The overlay permission is not part of the mode, so force a re-check.
        progress.value = progress.value.copy(checks = progress.value.checks + 1)
    }

    fun onRootSetup() {
        if (progress.value.working) return
        progress.value = progress.value.copy(working = true, error = null)
        viewModelScope.launch {
            val result = access.setUpWithRoot()
            progress.value = progress.value.copy(
                working = false,
                error = result.takeIf { it != RootSetup.Done },
                checks = progress.value.checks + 1,
            )
        }
    }
}
