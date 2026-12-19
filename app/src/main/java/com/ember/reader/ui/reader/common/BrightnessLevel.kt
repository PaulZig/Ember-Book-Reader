package com.ember.reader.ui.reader.common

/**
 * The reading brightness is one scale, from [BRIGHTNESS_LEVEL_MIN] to [BRIGHTNESS_LEVEL_MAX]
 * (shown as -50% to 100%). From 0 up it sets the backlight; below 0 the backlight stays at its
 * lowest and a dark layer over the page takes the screen further down than the backlight can.
 */
internal const val BRIGHTNESS_LEVEL_MIN = -0.5f
internal const val BRIGHTNESS_LEVEL_MAX = 1.0f

/** The lowest backlight asked for. Exactly 0 turns the screen off on some devices. */
internal const val BACKLIGHT_MIN = 0.01f

/** How opaque the dimming layer is at [BRIGHTNESS_LEVEL_MIN]: very dark, still readable. */
internal const val DIM_ALPHA_MAX = 0.8f

/** The window brightness (0.01 to 1) for a [level]: the backlight's floor at 0 and below. */
internal fun backlightFor(level: Float): Float =
    BACKLIGHT_MIN + (1f - BACKLIGHT_MIN) * level.coerceIn(0f, BRIGHTNESS_LEVEL_MAX)

/** The alpha of the dimming layer for a [level]: 0 from 0 up, [DIM_ALPHA_MAX] at the bottom. */
internal fun dimAlphaFor(level: Float): Float {
    if (level >= 0f) return 0f
    return (level / BRIGHTNESS_LEVEL_MIN).coerceIn(0f, 1f) * DIM_ALPHA_MAX
}

/** Where [level] sits on the scale, from 0 at the bottom to 1 at the top. */
internal fun brightnessScaleFraction(level: Float): Float =
    ((level - BRIGHTNESS_LEVEL_MIN) / (BRIGHTNESS_LEVEL_MAX - BRIGHTNESS_LEVEL_MIN)).coerceIn(0f, 1f)
