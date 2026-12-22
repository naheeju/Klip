package com.klip.app.core.transport

/** Content exchanged with the laptop. */
sealed interface Frame {
    data class Text(val text: String) : Frame
    class Image(val bytes: ByteArray) : Frame
}
