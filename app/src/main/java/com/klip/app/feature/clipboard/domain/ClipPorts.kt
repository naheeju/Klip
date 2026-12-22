package com.klip.app.feature.clipboard.domain

import kotlinx.coroutines.flow.Flow

/** Text copied on the laptop. */
interface IncomingClips {
    val texts: Flow<String>
}

/** The clipboard of this phone. */
interface LocalClipboard {
    suspend fun write(text: String)
}
