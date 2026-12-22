package com.klip.app.feature.clipboard.data

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.util.Log
import com.klip.app.feature.clipboard.domain.LocalClipboard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class AndroidClipboard(context: Context) : LocalClipboard {

    private val manager = context.getSystemService(ClipboardManager::class.java)

    override suspend fun write(text: String) = withContext(Dispatchers.Main) {
        // A clip too large for a binder transaction throws; it must not stop the sync.
        // The content is never logged.
        runCatching { manager.setPrimaryClip(ClipData.newPlainText("klip", text)) }
            .onFailure { Log.w("klip", "could not write the clipboard: ${it.javaClass.simpleName}") }
        Unit
    }
}
