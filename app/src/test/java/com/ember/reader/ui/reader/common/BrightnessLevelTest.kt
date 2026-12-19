package com.ember.reader.ui.reader.common

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class BrightnessLevelTest {

    @Test
    fun `full level is full backlight and no dimming`() {
        assertEquals(1.0f, backlightFor(1.0f), 0.0001f)
        assertEquals(0f, dimAlphaFor(1.0f), 0.0001f)
    }

    @Test
    fun `positive levels scale the backlight above its floor`() {
        assertEquals(0.505f, backlightFor(0.5f), 0.0001f)
        assertEquals(0f, dimAlphaFor(0.5f), 0.0001f)
    }

    @Test
    fun `zero is the backlight floor, never exactly off`() {
        assertEquals(BACKLIGHT_MIN, backlightFor(0f), 0.0001f)
        assertEquals(0f, dimAlphaFor(0f), 0.0001f)
    }

    @Test
    fun `negative levels hold the backlight floor and dim`() {
        assertEquals(BACKLIGHT_MIN, backlightFor(-0.25f), 0.0001f)
        assertEquals(DIM_ALPHA_MAX / 2, dimAlphaFor(-0.25f), 0.0001f)
    }

    @Test
    fun `bottom of the scale is the darkest dimming`() {
        assertEquals(BACKLIGHT_MIN, backlightFor(-0.5f), 0.0001f)
        assertEquals(DIM_ALPHA_MAX, dimAlphaFor(-0.5f), 0.0001f)
    }

    @Test
    fun `both sides meet at zero without a jump`() {
        val epsilon = 0.0001f
        assertEquals(backlightFor(0f), backlightFor(epsilon), 0.001f)
        assertEquals(backlightFor(0f), backlightFor(-epsilon), 0.001f)
        assertEquals(dimAlphaFor(epsilon), dimAlphaFor(-epsilon), 0.001f)
    }

    @Test
    fun `values outside the scale are clamped`() {
        assertEquals(1.0f, backlightFor(2f), 0.0001f)
        assertEquals(DIM_ALPHA_MAX, dimAlphaFor(-3f), 0.0001f)
    }

    @Test
    fun `scale fraction runs from the bottom to the top`() {
        assertEquals(0f, brightnessScaleFraction(-0.5f), 0.0001f)
        assertEquals(1f / 3f, brightnessScaleFraction(0f), 0.0001f)
        assertEquals(1f, brightnessScaleFraction(1f), 0.0001f)
    }
}
