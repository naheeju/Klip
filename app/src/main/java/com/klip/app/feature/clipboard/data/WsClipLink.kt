package com.klip.app.feature.clipboard.data

import android.util.Log
import com.klip.app.core.transport.Frame
import com.klip.app.core.transport.KlipTransport
import com.klip.app.feature.clipboard.domain.ClipSender
import com.klip.app.feature.clipboard.domain.IncomingClips
import com.klip.app.feature.clipboard.domain.model.ClipItem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** Maps transport frames to the clipboard feature and back. */
class WsClipLink(private val transport: KlipTransport) : IncomingClips, ClipSender {

    override val clips: Flow<ClipItem> = transport.frames.map { frame ->
        when (frame) {
            is Frame.Text -> ClipItem.Text(frame.text)
            is Frame.Image -> ClipItem.Image(frame.bytes)
        }
    }

    override fun send(clip: ClipItem): Boolean = when (clip) {
        is ClipItem.Text -> transport.sendText(clip.text)
        is ClipItem.Image -> transport.sendImage(clip.bytes)
            .also { Log.d("klip", "image of ${clip.bytes.size} bytes queued=$it") }
    }
}
