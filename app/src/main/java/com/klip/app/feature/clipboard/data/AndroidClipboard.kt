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

class AndroidClipboard(
    private val context: Context,
    private val watch: ClipboardWatch,
) : LocalClipboard {

    private val manager = context.getSystemService(ClipboardManager::class.java)

    private val images = ClipImageReader(context.contentResolver)

    override suspend fun readCopied(): ClipItem? {
        val clip = manager.primaryClip ?: return null
        // Skipping our own label stops laptop clips from being echoed back.
        if (clip.description.label == LABEL || clip.itemCount == 0) return null
        val item = clip.getItemAt(0)
        // Copied images arrive as a content URI, not as text.
        item.uri?.let { uri ->
            if (images.isImage(uri)) return images.read(uri)?.let { ClipItem.Image(it) }
        }
        return item.text?.toString()?.takeIf { it.isNotEmpty() }?.let { ClipItem.Text(it) }
    }

    override suspend fun write(clip: ClipItem) {
        // A failed write must not stop the sync. The content is never logged.
        runCatching {
            val data = when (clip) {
                is ClipItem.Text -> ClipData.newPlainText(LABEL, clip.text)
                is ClipItem.Image -> imageData(clip.bytes)
            }
            withContext(Dispatchers.Main) { watch.quietly { manager.setPrimaryClip(data) } }
        }.onFailure { Log.w("klip", "could not write the clipboard: ${it.javaClass.simpleName}") }
    }

    private companion object {
        const val LABEL = "klip"
    }

    /** The file name decides the MIME type that other apps see. */
    private fun extension(bytes: ByteArray) =
        if (bytes.size > 1 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xD8.toByte()) "jpg" else "png"

    /** Images are pasted by URI, so only the latest one is kept in the cache. */
    private suspend fun imageData(bytes: ByteArray): ClipData = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "clips").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        // A new name each time, so apps do not show a cached older image.
        val file = File(dir, "clip-${System.currentTimeMillis()}.${extension(bytes)}").apply {
            writeBytes(bytes)
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.clips", file)
        ClipData.newUri(context.contentResolver, LABEL, uri)
    }
}
