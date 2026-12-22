package com.klip.app.feature.clipboard.data

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.Settings
import android.util.Log
import com.klip.app.feature.clipboard.domain.CopyAccess
import com.klip.app.feature.clipboard.domain.CopyMode
import com.klip.app.feature.clipboard.domain.RootSetup
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

class AndroidCopyAccess(private val context: Context) : CopyAccess {

    private val prefs = context.getSharedPreferences("copy_access", Context.MODE_PRIVATE)
    private val _mode = MutableStateFlow(currentMode())
    override val mode: StateFlow<CopyMode> = _mode.asStateFlow()

    override fun canOpenReader(): Boolean = Settings.canDrawOverlays(context)

    override fun refresh() {
        _mode.value = currentMode()
    }

    override suspend fun setUpWithRoot(): RootSetup = withContext(Dispatchers.IO) {
        val pkg = context.packageName
        // No READ_LOGS grant here: LogcatCopyDetector reads logs as root (`su -c
        // logcat`), which never checks this app's own permission. READ_LOGS maps to
        // the "log" Linux GID, which only applies to a process at fork time, so
        // granting it makes the OS kill and respawn this app immediately — the
        // force-close we're trying to avoid. Leave that grant to the ADB path.
        // The last three only help HyperOS and Doze; other ROMs may reject them.
        val script = """
            appops set $pkg SYSTEM_ALERT_WINDOW allow || exit 1
            dumpsys deviceidle whitelist +$pkg
            appops set $pkg 10008 allow
            appops set $pkg 10021 allow
            exit 0
        """.trimIndent()
        val result = runAsRoot(script)
        if (result == RootSetup.Done) {
            prefs.edit().putBoolean(KEY_ROOT, true).apply()
            refresh()
        }
        result
    }

    private fun runAsRoot(script: String): RootSetup {
        // KernelSU hides su from apps that were not granted root, so this throws.
        val process = runCatching {
            ProcessBuilder("su", "-c", script).redirectErrorStream(true).start()
        }.getOrElse { return RootSetup.NoRoot }
        return try {
            if (!process.waitFor(ROOT_TIMEOUT_S, TimeUnit.SECONDS)) return RootSetup.NoRoot
            val output = process.inputStream.bufferedReader().readText()
            if (process.exitValue() == 0) {
                RootSetup.Done
            } else {
                Log.w("klip", "root setup failed: $output")
                RootSetup.Failed
            }
        } finally {
            process.destroy()
        }
    }

    private fun currentMode(): CopyMode = when {
        prefs.getBoolean(KEY_ROOT, false) -> CopyMode.Root
        context.checkSelfPermission(Manifest.permission.READ_LOGS) ==
            PackageManager.PERMISSION_GRANTED -> CopyMode.Adb

        else -> CopyMode.None
    }

    private companion object {
        const val KEY_ROOT = "root"

        /** Long enough to answer a root manager's prompt. */
        const val ROOT_TIMEOUT_S = 30L
    }
}
