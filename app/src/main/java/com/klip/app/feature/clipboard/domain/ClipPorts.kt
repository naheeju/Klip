package com.klip.app.feature.clipboard.domain

import com.klip.app.feature.clipboard.domain.model.ClipItem
import kotlinx.coroutines.flow.Flow

/** What was copied on the laptop. */
interface IncomingClips {
    val clips: Flow<ClipItem>
}

/** The clipboard of this phone. */
interface LocalClipboard {
    suspend fun write(clip: ClipItem)
}

/** Screenshots taken on this phone, as encoded image bytes. */
interface ScreenshotSource {
    val screenshots: Flow<ByteArray>
}

interface ClipSender {
    fun send(image: ClipItem.Image): Boolean
}
