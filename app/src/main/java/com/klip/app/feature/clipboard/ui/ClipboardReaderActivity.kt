package com.klip.app.feature.clipboard.ui

import androidx.activity.ComponentActivity
import com.klip.app.feature.clipboard.domain.usecase.SendCopiedText
import org.koin.android.ext.android.inject

/** Invisible, and gone at once: it only exists to have focus for one read. */
class ClipboardReaderActivity : ComponentActivity() {

    private val sendCopiedText: SendCopiedText by inject()

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (!hasFocus) return
        sendCopiedText()
        finish()
    }
}
