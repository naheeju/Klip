package com.klip.app.feature.clipboard.domain.usecase

import com.klip.app.feature.clipboard.domain.ClipSender
import com.klip.app.feature.clipboard.domain.LocalClipboard
import com.klip.app.feature.clipboard.domain.model.ClipItem

/** Puts an old clip back on the phone and, when connected, on the laptop. */
class CopyAgain(
    private val clipboard: LocalClipboard,
    private val sender: ClipSender,
) {
    suspend operator fun invoke(clip: ClipItem) {
        clipboard.write(clip)
        sender.send(clip)
    }
}
