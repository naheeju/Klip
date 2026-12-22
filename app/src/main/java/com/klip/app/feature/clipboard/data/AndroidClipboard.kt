package com.klip.app.feature.clipboard.data

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.util.Log
import androidx.core.content.FileProvider
import com.klip.app.feature.clipboard.domain.LocalClipboard
import com.klip.app.feature.clipboard.domain.model.ClipItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

class AndroidClipboard(private val context: Context) : LocalClipboard {

    private val manager = context.getSystemService(ClipboardManager::class.java)

    override suspend fun write(clip: ClipItem) {
        // A failed write must not stop the sync. The content is never logged.
        runCatching {
            val data = when (clip) {
                is ClipItem.Text -> ClipData.newPlainText("klip", clip.text)
                is ClipItem.Image -> imageData(clip.bytes)
            }
            withContext(Dispatchers.Main) { manager.setPrimaryClip(data) }
        }.onFailure { Log.w("klip", "could not write the clipboard: ${it.javaClass.simpleName}") }
    }

    /** Images are pasted by URI, so only the latest one is kept in the cache. */
    private suspend fun imageData(bytes: ByteArray): ClipData = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "clips").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        // A new name each time, so apps do not show a cached older image.
        val file = File(dir, "clip-${System.currentTimeMillis()}.png").apply { writeBytes(bytes) }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.clips", file)
        ClipData.newUri(context.contentResolver, "klip", uri)
    }
}
