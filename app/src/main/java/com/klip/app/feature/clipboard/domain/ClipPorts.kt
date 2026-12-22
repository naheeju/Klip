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

    /**
     * The text or image the user copied here. Null for other content, for what
     * klip wrote, and for content that cannot be read.
     */
    suspend fun readCopied(): ClipItem?
}

/** Signals that something was copied on this phone. */
interface CopyDetector {
    val copies: Flow<Unit>
}

/** Screenshots taken on this phone, as encoded image bytes. */
interface ScreenshotSource {
    val screenshots: Flow<ByteArray>
}

interface ClipSender {
    fun send(clip: ClipItem): Boolean
}
