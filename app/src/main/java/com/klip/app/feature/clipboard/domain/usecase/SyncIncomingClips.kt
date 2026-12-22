package com.klip.app.feature.clipboard.domain.usecase

import com.klip.app.feature.clipboard.domain.IncomingClips
import com.klip.app.feature.clipboard.domain.LocalClipboard

/** Puts everything copied on the laptop on this phone's clipboard. */
class SyncIncomingClips(
    private val incoming: IncomingClips,
    private val clipboard: LocalClipboard,
) {
    suspend operator fun invoke() {
        incoming.texts.collect { clipboard.write(it) }
    }
}
