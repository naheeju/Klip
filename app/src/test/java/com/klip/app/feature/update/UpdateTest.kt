package com.klip.app.feature.update

import com.klip.app.feature.update.data.parseRelease
import com.klip.app.feature.update.domain.isNewer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateTest {
    @Test
    fun comparesVersionsByNumber() {
        assertTrue(isNewer("1.0.1", "1.0.0"))
        assertTrue(isNewer("1.10.0", "1.9.9"))
        assertTrue(isNewer("v2.0.0", "1.9.9"))
        assertFalse(isNewer("1.0.0", "1.0"))
        assertFalse(isNewer("1.0.0", "1.0.1"))
        assertFalse(isNewer("nightly", "1.0.0"))
    }

    @Test
    fun readsTheApkOfARelease() {
        val release = parseRelease(
            """{"tag_name":"v1.0.1","body":null,"assets":[{"name":"klip-1.0.1.apk",
            "size":42,"digest":"sha256:abc","browser_download_url":"https://example.com/k.apk"}]}""",
        )!!
        assertEquals("1.0.1", release.version)
        assertEquals("", release.notes)
        assertEquals("abc", release.sha256)
        assertEquals(42L, release.size)
    }

    @Test
    fun ignoresAReleaseWithoutApk() {
        assertNull(parseRelease("""{"tag_name":"v1.0.1","assets":[]}"""))
    }
}
