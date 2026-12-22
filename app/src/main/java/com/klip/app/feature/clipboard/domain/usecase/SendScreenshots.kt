package com.klip.app.feature.clipboard.domain.usecase

import com.klip.app.feature.clipboard.domain.ClipHistory
import com.klip.app.feature.clipboard.domain.model.ClipSource
import com.klip.app.feature.clipboard.domain.ClipSender
import com.klip.app.feature.clipboard.domain.ScreenshotSource
import com.klip.app.feature.clipboard.domain.model.ClipItem

/** Puts every new screenshot on the laptop's clipboard. */
class SendScreenshots(
    private val source: ScreenshotSource,
    private val sender: ClipSender,
    private val history: ClipHistory,
) {
    suspend operator fun invoke() {
        // A screenshot taken while disconnected is dropped, not queued.
        source.screenshots.collect {
            val clip = ClipItem.Image(it)
            history.add(clip, ClipSource.Phone)
            sender.send(clip)
        }
    }
}
