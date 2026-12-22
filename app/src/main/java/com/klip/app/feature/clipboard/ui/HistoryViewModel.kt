package com.klip.app.feature.clipboard.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.klip.app.feature.clipboard.domain.model.ClipItem
import com.klip.app.feature.clipboard.domain.model.HistoryEntry
import com.klip.app.feature.clipboard.domain.usecase.CopyAgain
import com.klip.app.feature.clipboard.domain.usecase.ObserveHistory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class HistoryFilter { All, Text, Images }

data class HistoryUiState(
    val filter: HistoryFilter = HistoryFilter.All,
    val entries: List<HistoryEntry> = emptyList(),
)

class HistoryViewModel(
    observeHistory: ObserveHistory,
    private val copyAgain: CopyAgain,
) : ViewModel() {

    private val filter = MutableStateFlow(HistoryFilter.All)

    val state: StateFlow<HistoryUiState> = combine(observeHistory(), filter) { entries, filter ->
        HistoryUiState(
            filter,
            entries.filter {
                when (filter) {
                    HistoryFilter.All -> true
                    HistoryFilter.Text -> it.clip is ClipItem.Text
                    HistoryFilter.Images -> it.clip is ClipItem.Image
                }
            },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HistoryUiState())

    fun onFilter(next: HistoryFilter) {
        filter.value = next
    }

    fun onCopy(entry: HistoryEntry) {
        viewModelScope.launch { copyAgain(entry.clip) }
    }
}
