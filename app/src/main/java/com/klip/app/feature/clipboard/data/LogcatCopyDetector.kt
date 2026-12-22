package com.klip.app.feature.clipboard.data

import android.Manifest
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import android.util.Log
import com.klip.app.feature.clipboard.domain.CopyDetector
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch

/**
 * Android does not tell a background app about copies. It does log that it
 * denied our clipboard listener, and with READ_LOGS we can see that line.
 * Collect this while the app is in front, or Android 13+ refuses log access.
 */
class LogcatCopyDetector(private val context: Context) : CopyDetector {

    override val copies: Flow<Unit> = callbackFlow<Unit> {
        if (context.checkSelfPermission(Manifest.permission.READ_LOGS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            Log.d("klip", "READ_LOGS not granted, copied text is not sent")
            awaitClose()
            return@callbackFlow
        }
        val manager = context.getSystemService(ClipboardManager::class.java)
        // Without a registered listener there is nothing to deny, so no log line.
        val listener = ClipboardManager.OnPrimaryClipChangedListener {}
        manager.addPrimaryClipChangedListener(listener)

        val process = ProcessBuilder("logcat", "-T", "1", "ClipboardService:E", "*:S").start()
        launch(Dispatchers.IO) {
            // Reading ends with an exception when the process is destroyed.
            runCatching {
                process.inputStream.bufferedReader().forEachLine { line ->
                    if (context.packageName in line) trySend(Unit)
                }
            }
        }
        awaitClose {
            process.destroy()
            manager.removePrimaryClipChangedListener(listener)
        }
    }.flowOn(Dispatchers.Main).conflate()
}
