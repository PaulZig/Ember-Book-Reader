package com.ember.reader.ui.reader.common

import com.ember.reader.core.model.BrightnessSwipeSide
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class BrightnessGestureTest {

    private val heightPx = 2000f

    @Test
    fun `no movement returns startBrightness`() {
        val result = computeBrightnessFromAnchor(
            startBrightness = 0.4f,
            anchorY = 1000f,
            currentY = 1000f,
            heightPx = heightPx,
        )
        assertEquals(0.4f, result, 0.0001f)
    }

    @Test
    fun `drag up from middle raises brightness proportionally`() {
        val result = computeBrightnessFromAnchor(
            startBrightness = 0.2f,
            anchorY = 1000f,
            currentY = 500f,
            heightPx = heightPx,
        )
        assertEquals(0.575f, result, 0.0001f)
    }

    @Test
    fun `dragging down past zero carries on into the dimmed range without a jump`() {
        val result = computeBrightnessFromAnchor(
            startBrightness = 0.1f,
            anchorY = 1000f,
            currentY = 1400f,
            heightPx = heightPx,
        )
        assertEquals(-0.2f, result, 0.0001f)
    }

    @Test
    fun `drag down from middle lowers brightness proportionally`() {
        val result = computeBrightnessFromAnchor(
            startBrightness = 0.8f,
            anchorY = 1000f,
            currentY = 1400f,
            heightPx = heightPx,
        )
        assertEquals(0.5f, result, 0.0001f)
    }

    @Test
    fun `clamps to maximum 1_0`() {
        val result = computeBrightnessFromAnchor(
            startBrightness = 0.9f,
            anchorY = 1500f,
            currentY = 0f,
            heightPx = heightPx,
        )
        assertEquals(1.0f, result, 0.0001f)
    }

    @Test
    fun `clamps to the bottom of the dimmed range`() {
        val result = computeBrightnessFromAnchor(
            startBrightness = 0.1f,
            anchorY = 500f,
            currentY = 2000f,
            heightPx = heightPx,
        )
        assertEquals(-0.5f, result, 0.0001f)
    }

    @Test
    fun `full height travel covers full range at default sensitivity`() {
        val result = computeBrightnessFromAnchor(
            startBrightness = -0.5f,
            anchorY = 2000f,
            currentY = 0f,
            heightPx = heightPx,
        )
        assertEquals(1.0f, result, 0.0001f)
    }

    @Test
    fun `zero height returns clamped startBrightness`() {
        val result = computeBrightnessFromAnchor(
            startBrightness = 0.5f,
            anchorY = 0f,
            currentY = 0f,
            heightPx = 0f,
        )
        assertEquals(0.5f, result, 0.0001f)
    }

    @Test
    fun `custom sensitivity factor scales travel`() {
        val result = computeBrightnessFromAnchor(
            startBrightness = 0.3f,
            anchorY = 1000f,
            currentY = 800f,
            heightPx = heightPx,
            sensitivityFactor = 0.5f,
        )
        assertEquals(0.6f, result, 0.0001f)
    }

    // --- Strip bounds ---

    private fun inStrip(
        x: Float,
        y: Float,
        side: BrightnessSwipeSide = BrightnessSwipeSide.LEFT,
    ) = isInBrightnessStrip(
        x = x,
        y = y,
        pageWidthPx = 1000f,
        pageHeightPx = 2000f,
        side = side,
        widthFraction = 0.2f,
        topInsetPx = 80f,
        bottomInsetPx = 120f,
    )

    @Test
    fun `left strip covers the full height between the system bars`() {
        assertTrue(inStrip(x = 10f, y = 81f))
        assertTrue(inStrip(x = 10f, y = 1000f))
        assertTrue(inStrip(x = 10f, y = 1879f))
    }

    @Test
    fun `touches on the system bars are not in the strip`() {
        assertFalse(inStrip(x = 10f, y = 40f))
        assertFalse(inStrip(x = 10f, y = 1950f))
    }

    @Test
    fun `left strip ends at its width`() {
        assertTrue(inStrip(x = 199f, y = 1000f))
        assertFalse(inStrip(x = 201f, y = 1000f))
    }

    @Test
    fun `right strip runs along the right edge`() {
        assertTrue(inStrip(x = 990f, y = 1000f, side = BrightnessSwipeSide.RIGHT))
        assertTrue(inStrip(x = 801f, y = 1000f, side = BrightnessSwipeSide.RIGHT))
        assertFalse(inStrip(x = 10f, y = 1000f, side = BrightnessSwipeSide.RIGHT))
    }

    // --- Direction lock ---

    @Test
    fun `movement within the touch slop stays undecided`() {
        val tracker = BrightnessDragTracker(touchSlop = 10f)
        assertEquals(BrightnessDragDecision.UNDECIDED, tracker.onMove(3f, 6f))
    }

    @Test
    fun `mostly vertical movement locks as brightness`() {
        val tracker = BrightnessDragTracker(touchSlop = 10f)
        assertEquals(BrightnessDragDecision.BRIGHTNESS, tracker.onMove(4f, -20f))
    }

    @Test
    fun `mostly horizontal movement passes through`() {
        val tracker = BrightnessDragTracker(touchSlop = 10f)
        assertEquals(BrightnessDragDecision.PASS_THROUGH, tracker.onMove(20f, 4f))
    }

    @Test
    fun `diagonal movement below the vertical ratio passes through`() {
        val tracker = BrightnessDragTracker(touchSlop = 10f)
        // |dy| = 1.4 x |dx|, short of the 1.5 needed.
        assertEquals(BrightnessDragDecision.PASS_THROUGH, tracker.onMove(10f, 14f))
    }

    @Test
    fun `brightness lock holds when the drag drifts sideways`() {
        val tracker = BrightnessDragTracker(touchSlop = 10f)
        tracker.onMove(0f, 30f)
        assertEquals(BrightnessDragDecision.BRIGHTNESS, tracker.onMove(300f, 40f))
    }

    @Test
    fun `pass through holds when the drag turns vertical`() {
        val tracker = BrightnessDragTracker(touchSlop = 10f)
        tracker.onMove(30f, 0f)
        assertEquals(BrightnessDragDecision.PASS_THROUGH, tracker.onMove(30f, 400f))
    }
}
