package com.klip.app.feature.clipboard.domain.usecase

import com.klip.app.feature.clipboard.domain.ClipSender
import com.klip.app.feature.clipboard.domain.LocalClipboard
import com.klip.app.feature.clipboard.domain.model.ClipItem

/** Must be called while the app has focus, or the clipboard reads as empty. */
class SendCopiedText(
    private val clipboard: LocalClipboard,
    private val sender: ClipSender,
) {
    operator fun invoke() {
        clipboard.readCopiedText()?.let { sender.send(ClipItem.Text(it)) }
    }
}
