package com.klip.app.feature.clipboard.domain.usecase

import com.klip.app.feature.clipboard.domain.ClipSender
import com.klip.app.feature.clipboard.domain.ScreenshotSource
import com.klip.app.feature.clipboard.domain.model.ClipItem

/** Puts every new screenshot on the laptop's clipboard. */
class SendScreenshots(
    private val source: ScreenshotSource,
    private val sender: ClipSender,
) {
    suspend operator fun invoke() {
        // A screenshot taken while disconnected is dropped, not queued.
        source.screenshots.collect { sender.send(ClipItem.Image(it)) }
    }
}
