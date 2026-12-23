package com.klip.app.feature.update.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.klip.app.feature.update.data.ApkInstaller
import com.klip.app.feature.update.domain.AppRelease
import com.klip.app.feature.update.domain.UpdateRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface UpdateStep {
    data object Available : UpdateStep
    data class Downloading(val percent: Int) : UpdateStep
    data object Downloaded : UpdateStep
    data object NeedsPermission : UpdateStep
    data object Failed : UpdateStep
}

data class UpdateUiState(
    /** Null hides the card. Nothing but installing the update makes it null again. */
    val release: AppRelease? = null,
    val step: UpdateStep = UpdateStep.Available,
)

class UpdateViewModel(
    private val updates: UpdateRepository,
    private val installer: ApkInstaller,
) : ViewModel() {

    private val mutable = MutableStateFlow(UpdateUiState(updates.cached()))
    val state = mutable.asStateFlow()

    fun onResume() {
        viewModelScope.launch { show(updates.check()) }
    }

    private fun show(release: AppRelease?) {
        mutable.update {
            when {
                it.step is UpdateStep.Downloading -> it
                it.release == release -> it
                else -> UpdateUiState(release)
            }
        }
    }

    fun onInstall() {
        val release = mutable.value.release ?: return
        if (mutable.value.step is UpdateStep.Downloading) return
        step(UpdateStep.Downloading(0))
        viewModelScope.launch {
            try {
                val apk = updates.download(release) { step(UpdateStep.Downloading(it)) }
                if (installer.allowed()) {
                    step(UpdateStep.Downloaded)
                    installer.install(apk)
                } else {
                    step(UpdateStep.NeedsPermission)
                    installer.openPermissionSettings()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                step(UpdateStep.Failed)
            }
        }
    }

    private fun step(step: UpdateStep) = mutable.update { it.copy(step = step) }
}
