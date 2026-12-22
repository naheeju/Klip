package com.klip.app.core.ui

import android.os.Build
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType

/** A light tick for taps and swipes, much gentler than a context click. */
fun HapticFeedback.softTick() {
    performHapticFeedback(
        // Segment ticks only exist from Android 14.
        if (Build.VERSION.SDK_INT >= 34) HapticFeedbackType.SegmentTick
        else HapticFeedbackType.TextHandleMove,
    )
}
