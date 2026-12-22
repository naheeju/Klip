package com.klip.app.feature.clipboard.domain.usecase

import com.klip.app.feature.clipboard.domain.ClipHistory
import com.klip.app.feature.clipboard.domain.model.ClipSource
import com.klip.app.feature.clipboard.domain.ClipSender
import com.klip.app.feature.clipboard.domain.LocalClipboard

/** Must be called while the app has focus, or the clipboard reads as empty. */
class SendCopiedClip(
    private val clipboard: LocalClipboard,
    private val sender: ClipSender,
    private val history: ClipHistory,
) {
    suspend operator fun invoke() {
        clipboard.readCopied()?.let {
            history.add(it, ClipSource.Phone)
            sender.send(it)
        }
    }
}
