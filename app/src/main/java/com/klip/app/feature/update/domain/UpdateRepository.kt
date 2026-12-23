package com.klip.app.feature.update.domain

import java.io.File

interface UpdateRepository {
    /** The newer release already known, without using the network. */
    fun cached(): AppRelease?

    /** Asks GitHub when the last answer is old, then returns like [cached]. */
    suspend fun check(): AppRelease?

    /** Returns the verified APK, downloading it only when needed. */
    suspend fun download(release: AppRelease, onProgress: (Int) -> Unit): File
}
