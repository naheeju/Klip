package com.klip.app.feature.clipboard.domain.usecase

import com.klip.app.feature.clipboard.domain.ClipHistory
import com.klip.app.feature.clipboard.domain.model.ClipSource
import com.klip.app.feature.clipboard.domain.IncomingClips
import com.klip.app.feature.clipboard.domain.LocalClipboard

/** Puts everything copied on the laptop on this phone's clipboard. */
class SyncIncomingClips(
    private val incoming: IncomingClips,
    private val clipboard: LocalClipboard,
    private val history: ClipHistory,
) {
    suspend operator fun invoke() {
        incoming.clips.collect {
            clipboard.write(it)
            history.add(it, ClipSource.Laptop)
        }
    }
}
