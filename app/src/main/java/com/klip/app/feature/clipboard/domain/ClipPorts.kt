package com.klip.app.feature.clipboard.domain

import com.klip.app.feature.clipboard.domain.model.ClipItem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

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
    fun copies(asRoot: Boolean): Flow<Unit>
}

/** How this app may find out about copies: not at all, over an ADB grant, or through root. */
enum class CopyMode { None, Adb, Root }

enum class RootSetup { Done, NoRoot, Failed }

/** The permissions that automatic copy sync needs. */
interface CopyAccess {
    val mode: StateFlow<CopyMode>

    /** Whether the clipboard reader may be opened while another app is in front. */
    fun canOpenReader(): Boolean

    /** Permissions change outside the app; call this when coming back to it. */
    fun refresh()

    suspend fun setUpWithRoot(): RootSetup
}

/** Screenshots taken on this phone, as encoded image bytes. */
interface ScreenshotSource {
    val screenshots: Flow<ByteArray>
}

interface ClipSender {
    fun send(clip: ClipItem): Boolean
}
