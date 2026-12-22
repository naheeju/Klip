package com.klip.app.feature.clipboard.domain.usecase

import com.klip.app.feature.clipboard.domain.ClipHistory

class ObserveHistory(private val history: ClipHistory) {
    operator fun invoke() = history.entries
}
