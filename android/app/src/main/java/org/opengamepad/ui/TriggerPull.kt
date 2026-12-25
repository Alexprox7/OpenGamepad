package org.opengamepad.ui

import androidx.annotation.StringRes
import org.opengamepad.R
import kotlin.math.min

/** How far the finger slides from a full trigger to a released one, in dp. */
enum class TriggerTravel(val dp: Int, @StringRes val title: Int) {
    SHORT(45, R.string.travel_short), MEDIUM(75, R.string.travel_medium), LONG(110, R.string.travel_long)
}

/**
 * Travel of a gradual trigger: full at the touch, eased by sliding down over [length], given back
 * by sliding up. [slack] keeps it full while the finger only trembles.
 */
class TriggerPull(private val length: Float, private val slack: Float) {
    private var start = 0f
    private var lastEnd = 1f
    private var left = false
    var value = 1f
        private set

    fun down(y: Float) {
        start = y
        lastEnd = 1f
        left = false
        value = 1f
    }

    /** Moves the finger to [y]; true when that brings the trigger to an end of its travel. */
    fun move(y: Float): Boolean {
        // The start follows the finger past both ends, so turning back answers at once.
        start = min(start, y).coerceAtLeast(y - slack - length)
        value = 1f - ((y - start - slack) / length).coerceIn(0f, 1f)
        if (value in .1f..0.9f) left = true
        if (value != 0f && value != 1f || value == lastEnd && !left) return false
        lastEnd = value
        left = false
        return true
    }
}
