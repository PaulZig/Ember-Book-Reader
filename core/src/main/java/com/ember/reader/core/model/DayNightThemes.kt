package com.ember.reader.core.model

/** A page's colors as ARGB, the form [ReaderTheme] keeps them in. */
data class ThemeColors(
    val background: Long,
    val text: Long,
)

/**
 * The themes the day/night toggle switches between, and the colors of the two themes the
 * user sets, [ReaderTheme.CUSTOM_DAY] and [ReaderTheme.CUSTOM_NIGHT]. Kept once for the app,
 * not per book, so editing a custom theme in one book changes it in every book.
 */
data class DayNightThemes(
    val dayTheme: ReaderTheme = ReaderTheme.CUSTOM_DAY,
    val nightTheme: ReaderTheme = ReaderTheme.CUSTOM_NIGHT,
    val customDay: ThemeColors = DEFAULT_CUSTOM_DAY,
    val customNight: ThemeColors = DEFAULT_CUSTOM_NIGHT,
) {
    /** The colors [theme] draws the page in: the user's for the custom themes. */
    fun colorsOf(theme: ReaderTheme): ThemeColors = when (theme) {
        ReaderTheme.CUSTOM_DAY -> customDay
        ReaderTheme.CUSTOM_NIGHT -> customNight
        else -> ThemeColors(background = theme.backgroundColor, text = theme.foregroundColor)
    }

    /** The theme the toggle moves to from [current]: day from night, night from anything else. */
    fun toggle(current: ReaderTheme): ReaderTheme = if (current == nightTheme) dayTheme else nightTheme

    fun withCustomColors(theme: ReaderTheme, colors: ThemeColors): DayNightThemes = when (theme) {
        ReaderTheme.CUSTOM_DAY -> copy(customDay = colors)
        ReaderTheme.CUSTOM_NIGHT -> copy(customNight = colors)
        else -> this
    }

    companion object {
        /** Light gray page, dark gray text. */
        val DEFAULT_CUSTOM_DAY = ThemeColors(background = 0xFFE4E4E4, text = 0xFF303030)

        /** Black page, amber text. */
        val DEFAULT_CUSTOM_NIGHT = ThemeColors(background = 0xFF000000, text = 0xFFFFB000)

        /** Builds the settings from what was stored; anything missing or unknown is the default. */
        fun fromStored(
            dayTheme: String?,
            nightTheme: String?,
            customDayBackground: Long?,
            customDayText: Long?,
            customNightBackground: Long?,
            customNightText: Long?,
        ): DayNightThemes {
            val defaults = DayNightThemes()
            fun themeOf(name: String?, default: ReaderTheme) =
                name?.let { runCatching { ReaderTheme.valueOf(it) }.getOrNull() } ?: default
            return DayNightThemes(
                dayTheme = themeOf(dayTheme, defaults.dayTheme),
                nightTheme = themeOf(nightTheme, defaults.nightTheme),
                customDay = ThemeColors(
                    background = customDayBackground ?: DEFAULT_CUSTOM_DAY.background,
                    text = customDayText ?: DEFAULT_CUSTOM_DAY.text,
                ),
                customNight = ThemeColors(
                    background = customNightBackground ?: DEFAULT_CUSTOM_NIGHT.background,
                    text = customNightText ?: DEFAULT_CUSTOM_NIGHT.text,
                ),
            )
        }
    }
}
