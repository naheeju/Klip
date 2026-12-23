package com.klip.app.feature.clipboard.data

import android.Manifest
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
 * denied our clipboard listener, and that line can be read with READ_LOGS or as
 * root. Without root, collect this while the app is in front, or Android 13+
 * refuses log access.
 */
class LogcatCopyDetector(
    private val context: Context,
    private val watch: ClipboardWatch,
) : CopyDetector {

    override fun copies(asRoot: Boolean): Flow<Unit> = callbackFlow {
        if (!asRoot && context.checkSelfPermission(Manifest.permission.READ_LOGS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            Log.d("klip", "READ_LOGS not granted, copied text is not sent")
            awaitClose()
            return@callbackFlow
        }
        watch.start()

        // Root bypasses the log access dialog, which cannot appear after a reboot.
        val command = if (asRoot) {
            listOf("su", "-c", "logcat -T 1 ClipboardService:E '*:S'")
        } else {
            listOf("logcat", "-T", "1", "ClipboardService:E", "*:S")
        }
        val process = runCatching { ProcessBuilder(command).start() }.getOrElse {
            Log.w("klip", "could not start logcat", it)
            watch.stop()
            close()
            return@callbackFlow
        }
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
            watch.stop()
        }
    }.flowOn(Dispatchers.IO).conflate()
}
