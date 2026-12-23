package com.klip.app.feature.update.domain

data class AppRelease(
    val version: String,
    val notes: String,
    val apkUrl: String,
    val size: Long,
    /** Hex SHA-256 as published by GitHub, or null when it gives none. */
    val sha256: String?,
)

/** True when [candidate] is a later `major.minor.patch` than [installed]. */
fun isNewer(candidate: String, installed: String): Boolean {
    val a = parts(candidate) ?: return false
    val b = parts(installed) ?: return false
    for (i in 0 until 3) {
        if (a[i] != b[i]) return a[i] > b[i]
    }
    return false
}

/** Accepts "v1.2.3", "1.2" and "1.2.3-debug"; missing parts count as zero. */
private fun parts(version: String): List<Int>? {
    val numbers = version.removePrefix("v").substringBefore('-').split('.').map { it.toIntOrNull() }
    if (numbers.size > 3 || numbers.any { it == null }) return null
    return List(3) { numbers.getOrNull(it) ?: 0 }
}
