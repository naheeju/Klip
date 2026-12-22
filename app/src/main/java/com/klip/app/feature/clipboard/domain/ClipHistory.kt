package com.klip.app.feature.clipboard.domain

import com.klip.app.feature.clipboard.domain.model.ClipItem
import com.klip.app.feature.clipboard.domain.model.ClipSource
import com.klip.app.feature.clipboard.domain.model.HistoryEntry
import kotlinx.coroutines.flow.StateFlow

/** Recent clips, newest first. */
interface ClipHistory {
    val entries: StateFlow<List<HistoryEntry>>

    fun add(clip: ClipItem, source: ClipSource)
}
