package com.klip.app.feature.clipboard.data

import com.klip.app.feature.clipboard.domain.ClipHistory
import com.klip.app.feature.clipboard.domain.model.ClipItem
import com.klip.app.feature.clipboard.domain.model.ClipSource
import com.klip.app.feature.clipboard.domain.model.HistoryEntry
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.concurrent.atomic.AtomicLong

/** Never written to disk, because clips can hold passwords. */
class InMemoryClipHistory : ClipHistory {

    private val ids = AtomicLong()
    private val state = MutableStateFlow<List<HistoryEntry>>(emptyList())
    override val entries: StateFlow<List<HistoryEntry>> = state.asStateFlow()

    override fun add(clip: ClipItem, source: ClipSource) {
        val entry = HistoryEntry(ids.incrementAndGet(), clip, source, System.currentTimeMillis())
        state.update { old ->
            // The same content again moves to the top instead of being listed twice.
            trim(listOf(entry) + old.filterNot { it.clip.sameAs(clip) })
        }
    }

    private fun trim(all: List<HistoryEntry>): List<HistoryEntry> {
        var imageBytes = 0L
        return all.take(MAX_ENTRIES).filterIndexed { index, entry ->
            val clip = entry.clip
            if (clip is ClipItem.Image) imageBytes += clip.bytes.size
            // The newest entry stays even if it is over the budget on its own.
            index == 0 || clip !is ClipItem.Image || imageBytes <= MAX_IMAGE_BYTES
        }
    }

    private fun ClipItem.sameAs(other: ClipItem): Boolean = when (this) {
        is ClipItem.Text -> other is ClipItem.Text && text == other.text
        is ClipItem.Image -> other is ClipItem.Image && bytes.contentEquals(other.bytes)
    }

    private companion object {
        const val MAX_ENTRIES = 50
        const val MAX_IMAGE_BYTES = 48L * 1024 * 1024
    }
}
