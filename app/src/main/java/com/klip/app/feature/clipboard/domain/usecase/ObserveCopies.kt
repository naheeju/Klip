package com.klip.app.feature.clipboard.domain.usecase

import com.klip.app.feature.clipboard.domain.CopyAccess
import com.klip.app.feature.clipboard.domain.CopyDetector
import com.klip.app.feature.clipboard.domain.CopyMode
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flatMapLatest

class ObserveCopies(
    private val detector: CopyDetector,
    private val access: CopyAccess,
) {
    /**
     * [appSeen] turns true once the app has been in front. Root can watch without
     * that; an ADB grant cannot, and starting early would get it silently denied.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    operator fun invoke(appSeen: Flow<Boolean>): Flow<Unit> =
        combine(access.mode, appSeen) { mode, seen ->
            when {
                mode == CopyMode.Root -> true
                mode == CopyMode.Adb && seen -> false
                else -> null
            }
        }
            .distinctUntilChanged()
            .flatMapLatest { asRoot -> asRoot?.let(detector::copies) ?: emptyFlow() }
}
