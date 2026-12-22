package com.klip.app.feature.clipboard.domain.usecase

import com.klip.app.feature.clipboard.domain.ClipSender
import com.klip.app.feature.clipboard.domain.LocalClipboard

/** Must be called while the app has focus, or the clipboard reads as empty. */
class SendCopiedClip(
    private val clipboard: LocalClipboard,
    private val sender: ClipSender,
) {
    suspend operator fun invoke() {
        clipboard.readCopied()?.let { sender.send(it) }
    }
}
