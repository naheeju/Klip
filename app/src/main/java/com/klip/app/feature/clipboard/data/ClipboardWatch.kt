package com.klip.app.feature.clipboard.data

import android.content.ClipboardManager
import android.content.Context
import android.os.Handler
import android.os.Looper

/**
 * Longer than the gap between the two notifications one write causes (the second
 * follows text classification, some 70 ms later).
 */
private const val RESUME_AFTER_MS = 500L

/**
 * Owns the app's one clipboard listener. Android logs a denial for it on every
 * change, which [LogcatCopyDetector] reads as "the user copied something". It is
 * taken off while the app writes the clipboard itself, so that a clip from the
 * laptop does not open the reader activity and make the screen blink.
 */
class ClipboardWatch(context: Context) {

    private val manager = context.getSystemService(ClipboardManager::class.java)
    private val handler = Handler(Looper.getMainLooper())

    // Without a registered listener there is nothing to deny, so no log line.
    private val listener = ClipboardManager.OnPrimaryClipChangedListener {}
    private var watching = false

    private val resume = Runnable {
        synchronized(this) { if (watching) manager.addPrimaryClipChangedListener(listener) }
    }

    @Synchronized
    fun start() {
        watching = true
        manager.addPrimaryClipChangedListener(listener)
    }

    @Synchronized
    fun stop() {
        watching = false
        handler.removeCallbacks(resume)
        manager.removePrimaryClipChangedListener(listener)
    }

    /** Runs [write] without the listener. A copy made right after it is missed. */
    @Synchronized
    fun quietly(write: () -> Unit) {
        if (!watching) return write()
        handler.removeCallbacks(resume)
        manager.removePrimaryClipChangedListener(listener)
        try {
            write()
        } finally {
            handler.postDelayed(resume, RESUME_AFTER_MS)
        }
    }
}
