package com.klip.app.feature.clipboard.domain.model

sealed interface ClipItem {
    data class Text(val text: String) : ClipItem
    class Image(val bytes: ByteArray) : ClipItem
}
