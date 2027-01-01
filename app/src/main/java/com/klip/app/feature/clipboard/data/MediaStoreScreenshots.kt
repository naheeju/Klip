package com.klip.app.feature.clipboard.data

import android.content.ContentUris
import android.content.Context
import android.database.ContentObserver
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.provider.MediaStore
import com.klip.app.feature.clipboard.domain.ScreenshotSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn

class MediaStoreScreenshots(context: Context) : ScreenshotSource {

    private val resolver = context.contentResolver
    private val images = MediaStore.Images.Media.EXTERNAL_CONTENT_URI

    override val screenshots: Flow<ByteArray> = flow {
        val since = System.currentTimeMillis() / 1000
        var lastId = 0L
        // The observer fires several times per screenshot; the id filters repeats.
        changes().collect {
            Log.d("klip", "media store changed")
            // Reading fails without the media permission; try again on the next change.
            runCatching {
                newestSince(since, lastId)?.let { id ->
                    val uri = ContentUris.withAppendedId(images, id)
                    resolver.openInputStream(uri)?.use { it.readBytes() }?.let { id to it }
                }
            }.onSuccess { found ->
                // Names and sizes only, never the image itself.
                Log.d("klip", found?.let { "screenshot ${it.first}: ${it.second.size} bytes" }
                    ?: "no new screenshot matched")
            }.onFailure {
                Log.w("klip", "could not read the screenshot", it)
            }.getOrNull()?.let { (id, bytes) ->
                lastId = id
                emit(bytes)
            }
        }
    }.flowOn(Dispatchers.IO)

    private fun changes(): Flow<Unit> = callbackFlow {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean, uri: Uri?) {
                trySend(Unit)
            }
        }
        resolver.registerContentObserver(images, true, observer)
        Log.d("klip", "watching for screenshots")
        awaitClose { resolver.unregisterContentObserver(observer) }
    }.conflate()

    /** Pending (half written) images are left out by MediaStore itself. */
    private fun newestSince(since: Long, afterId: Long): Long? = resolver.query(
        images,
        arrayOf(MediaStore.Images.Media._ID),
        "${MediaStore.Images.Media.DATE_ADDED} >= ? AND ${MediaStore.Images.Media._ID} > ? " +
                "AND ${MediaStore.Images.Media.RELATIVE_PATH} LIKE ?",
        // Also matches the singular "Screenshot" folder some ROMs use (seen on Infinix).
        arrayOf(since.toString(), afterId.toString(), "%Screenshot%"),
        "${MediaStore.Images.Media._ID} DESC",
    )?.use { if (it.moveToFirst()) it.getLong(0) else null }
}
