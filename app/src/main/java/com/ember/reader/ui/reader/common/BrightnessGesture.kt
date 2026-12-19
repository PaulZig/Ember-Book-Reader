package com.ember.reader.ui.reader.common

import com.ember.reader.core.model.BrightnessSwipeSide
import kotlin.math.abs
import kotlin.math.hypot

internal const val BRIGHTNESS_MIN = 0.01f
internal const val BRIGHTNESS_MAX = 1.0f

/** The share of the strip's height a drag must cover to go through the whole range. */
internal const val BRIGHTNESS_SENSITIVITY = 1.0f

/** A drag is a brightness drag when it moves this many times further up or down than sideways. */
internal const val BRIGHTNESS_VERTICAL_RATIO = 1.5f

internal fun computeBrightnessFromAnchor(
    startBrightness: Float,
    anchorY: Float,
    currentY: Float,
    heightPx: Float,
    sensitivityFactor: Float = BRIGHTNESS_SENSITIVITY,
): Float {
    val fullRangePx = heightPx * sensitivityFactor
    if (fullRangePx <= 0f) {
        return startBrightness.coerceIn(BRIGHTNESS_MIN, BRIGHTNESS_MAX)
    }
    val delta = (anchorY - currentY) / fullRangePx
    return (startBrightness + delta).coerceIn(BRIGHTNESS_MIN, BRIGHTNESS_MAX)
}

/**
 * Whether a touch at ([x], [y]) starts in the brightness strip: the band along one side of
 * the page, [widthFraction] of its width, running its full height between the system bars.
 */
internal fun isInBrightnessStrip(
    x: Float,
    y: Float,
    pageWidthPx: Float,
    pageHeightPx: Float,
    side: BrightnessSwipeSide,
    widthFraction: Float,
    topInsetPx: Float,
    bottomInsetPx: Float,
): Boolean {
    if (y < topInsetPx || y > pageHeightPx - bottomInsetPx) return false
    val stripWidth = pageWidthPx * widthFraction
    return when (side) {
        BrightnessSwipeSide.LEFT -> x <= stripWidth
        BrightnessSwipeSide.RIGHT -> x >= pageWidthPx - stripWidth
    }
}

internal enum class BrightnessDragDecision {
    /** Still within the touch slop: could become a tap, a page swipe or a brightness drag. */
    UNDECIDED,

    /** Moved mostly up or down: the drag changes the brightness until the finger lifts. */
    BRIGHTNESS,

    /** Moved mostly sideways: the page gets the touch, as a swipe. */
    PASS_THROUGH,
}

/**
 * Tells a brightness drag from a page swipe by the way a touch first moves past [touchSlop].
 * The first decision holds for the rest of the touch, so a brightness drag that drifts
 * sideways stays a brightness drag.
 */
internal class BrightnessDragTracker(private val touchSlop: Float) {
    var decision: BrightnessDragDecision = BrightnessDragDecision.UNDECIDED
        private set

    /** Takes the distance moved since the touch went down and returns the decision. */
    fun onMove(dx: Float, dy: Float): BrightnessDragDecision {
        if (decision != BrightnessDragDecision.UNDECIDED) return decision
        if (hypot(dx, dy) <= touchSlop) return decision
        decision = if (abs(dy) > BRIGHTNESS_VERTICAL_RATIO * abs(dx)) {
            BrightnessDragDecision.BRIGHTNESS
        } else {
            BrightnessDragDecision.PASS_THROUGH
        }
        return decision
    }
}
