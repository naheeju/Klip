package com.klip.app.feature.clipboard.domain.usecase

import com.klip.app.feature.clipboard.domain.CopyDetector
import kotlinx.coroutines.flow.Flow

class ObserveCopies(private val detector: CopyDetector) {
    operator fun invoke(): Flow<Unit> = detector.copies
}
