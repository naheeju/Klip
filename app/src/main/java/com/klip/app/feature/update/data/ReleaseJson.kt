package com.klip.app.feature.update.data

import com.klip.app.feature.update.domain.AppRelease
import org.json.JSONObject

/** Reads GitHub's "latest release" answer. Null when it carries no APK. */
internal fun parseRelease(body: String): AppRelease? {
    val json = JSONObject(body)
    val assets = json.getJSONArray("assets")
    val apk = (0 until assets.length())
        .map(assets::getJSONObject)
        .firstOrNull { it.getString("name").endsWith(".apk") }
        ?: return null
    return AppRelease(
        version = json.getString("tag_name").removePrefix("v"),
        notes = if (json.isNull("body")) "" else json.optString("body").trim(),
        apkUrl = apk.getString("browser_download_url"),
        size = apk.getLong("size"),
        sha256 = apk.optString("digest").takeIf { it.startsWith("sha256:") }?.removePrefix("sha256:"),
    )
}
