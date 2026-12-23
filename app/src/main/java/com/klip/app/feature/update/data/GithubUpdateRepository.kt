package com.klip.app.feature.update.data

import android.content.Context
import com.klip.app.feature.update.domain.AppRelease
import com.klip.app.feature.update.domain.UpdateRepository
import com.klip.app.feature.update.domain.isNewer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.security.MessageDigest

private const val LATEST = "https://api.github.com/repos/naheeju/klip/releases/latest"

/** GitHub allows 60 anonymous requests an hour per IP; this stays far below. */
private const val CHECK_EVERY_MS = 3 * 60 * 60 * 1000L

class GithubUpdateRepository(
    private val context: Context,
    private val client: OkHttpClient,
) : UpdateRepository {

    private val prefs = context.getSharedPreferences("update", Context.MODE_PRIVATE)

    private val installed: String
        get() = context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty()

    // The answer is kept as-is, so the card survives restarts and being offline.
    override fun cached(): AppRelease? =
        prefs.getString("release", null)
            ?.let { runCatching { parseRelease(it) }.getOrNull() }
            ?.takeIf { isNewer(it.version, installed) }

    override suspend fun check(): AppRelease? = withContext(Dispatchers.IO) {
        val age = System.currentTimeMillis() - prefs.getLong("checked_at", 0)
        if (age !in 0 until CHECK_EVERY_MS) {
            // A failed check keeps the previous answer and is retried next time.
            runCatching {
                val request = Request.Builder()
                    .url(LATEST)
                    .header("Accept", "application/vnd.github+json")
                    .build()
                client.newCall(request).execute().use { response ->
                    // 404 means there is no release (any more).
                    if (!response.isSuccessful && response.code != 404) throw IOException()
                    prefs.edit()
                        .putString("release", if (response.code == 404) null else response.body.string())
                        .putLong("checked_at", System.currentTimeMillis())
                        .apply()
                }
            }
        }
        cached()
    }

    override suspend fun download(release: AppRelease, onProgress: (Int) -> Unit): File =
        withContext(Dispatchers.IO) {
            val dir = File(context.cacheDir, "updates").apply { mkdirs() }
            val apk = File(dir, "klip-${release.version}.apk")
            if (apk.matches(release)) return@withContext apk

            // Drops older versions and half-finished downloads.
            dir.listFiles()?.forEach { it.delete() }
            val part = File(dir, "${apk.name}.part")

            client.newCall(Request.Builder().url(release.apkUrl).build()).execute().use { response ->
                if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
                response.body.byteStream().use { input ->
                    part.outputStream().use { output ->
                        val buffer = ByteArray(64 * 1024)
                        var done = 0L
                        var shown = -1
                        while (true) {
                            ensureActive()
                            val read = input.read(buffer)
                            if (read < 0) break
                            output.write(buffer, 0, read)
                            done += read
                            val percent = (done * 100 / release.size.coerceAtLeast(1)).toInt()
                            if (percent != shown) {
                                shown = percent
                                onProgress(percent.coerceAtMost(100))
                            }
                        }
                    }
                }
            }
            if (!part.matches(release) || !part.renameTo(apk)) {
                part.delete()
                throw IOException("downloaded file does not match the release")
            }
            apk
        }

    private fun File.matches(release: AppRelease): Boolean {
        if (!isFile || length() != release.size) return false
        val expected = release.sha256 ?: return true
        val digest = MessageDigest.getInstance("SHA-256")
        inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }.equals(expected, ignoreCase = true)
    }
}
