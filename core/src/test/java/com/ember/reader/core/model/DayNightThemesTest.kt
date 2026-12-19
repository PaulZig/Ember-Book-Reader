package com.ember.reader.core.model

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class DayNightThemesTest {

    private val themes = DayNightThemes(
        dayTheme = ReaderTheme.SEPIA,
        nightTheme = ReaderTheme.CUSTOM_NIGHT,
        customDay = ThemeColors(background = 0xFFEEEEEE, text = 0xFF222222),
        customNight = ThemeColors(background = 0xFF000000, text = 0xFFFFB000),
    )

    @Test
    fun `toggle goes from the night theme to the day theme`() {
        assertEquals(ReaderTheme.SEPIA, themes.toggle(ReaderTheme.CUSTOM_NIGHT))
    }

    @Test
    fun `toggle goes from the day theme to the night theme`() {
        assertEquals(ReaderTheme.CUSTOM_NIGHT, themes.toggle(ReaderTheme.SEPIA))
    }

    @Test
    fun `toggle from any other theme goes to the night theme`() {
        assertEquals(ReaderTheme.CUSTOM_NIGHT, themes.toggle(ReaderTheme.OCEAN))
    }

    @Test
    fun `custom themes take the user's colors, others their own`() {
        assertEquals(themes.customDay, themes.colorsOf(ReaderTheme.CUSTOM_DAY))
        assertEquals(themes.customNight, themes.colorsOf(ReaderTheme.CUSTOM_NIGHT))
        assertEquals(
            ThemeColors(ReaderTheme.OCEAN.backgroundColor, ReaderTheme.OCEAN.foregroundColor),
            themes.colorsOf(ReaderTheme.OCEAN),
        )
    }

    @Test
    fun `withCustomColors changes only the custom theme named`() {
        val colors = ThemeColors(background = 0xFF101010, text = 0xFFE0A060)

        assertEquals(colors, themes.withCustomColors(ReaderTheme.CUSTOM_NIGHT, colors).customNight)
        assertEquals(themes.customDay, themes.withCustomColors(ReaderTheme.CUSTOM_NIGHT, colors).customDay)
        assertEquals(themes, themes.withCustomColors(ReaderTheme.DARK, colors))
    }

    @Test
    fun `nothing stored gives the defaults`() {
        assertEquals(DayNightThemes(), DayNightThemes.fromStored(null, null, null, null, null, null))
    }

    @Test
    fun `stored values come back`() {
        val loaded = DayNightThemes.fromStored(
            dayTheme = "SEPIA",
            nightTheme = "CUSTOM_NIGHT",
            customDayBackground = 0xFFEEEEEE,
            customDayText = 0xFF222222,
            customNightBackground = 0xFF000000,
            customNightText = 0xFFFFB000,
        )

        assertEquals(themes, loaded)
    }

    @Test
    fun `an unknown stored theme falls back to the default`() {
        val loaded = DayNightThemes.fromStored("GONE", null, null, null, null, null)

        assertEquals(ReaderTheme.CUSTOM_DAY, loaded.dayTheme)
    }
}
