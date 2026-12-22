package com.klip.app.feature.clipboard.ui

import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import com.klip.app.feature.clipboard.domain.usecase.SendCopiedClip
import kotlinx.coroutines.launch
import org.koin.android.ext.android.inject

/** Invisible and short-lived: it only exists to have focus for one read. */
class ClipboardReaderActivity : ComponentActivity() {

    private val sendCopiedClip: SendCopiedClip by inject()
    private var started = false

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        // Focus can come back while an image is still being read.
        if (!hasFocus || started) return
        started = true
        lifecycleScope.launch {
            sendCopiedClip()
            finish()
        }
    }
}
