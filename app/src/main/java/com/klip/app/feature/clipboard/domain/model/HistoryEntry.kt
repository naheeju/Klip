package com.klip.app.feature.clipboard.domain.model

enum class ClipSource { Phone, Laptop }

data class HistoryEntry(
    val id: Long,
    val clip: ClipItem,
    val source: ClipSource,
    val copiedAtMillis: Long,
)
