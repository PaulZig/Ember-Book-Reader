package com.ember.reader.ui.reader.common

import com.ember.reader.core.fonts.CustomFont
import com.ember.reader.core.model.DayNightThemes
import com.ember.reader.core.model.ReaderPreferences
import com.ember.reader.core.model.ReaderTheme
import com.ember.reader.core.model.TextAlign
import com.ember.reader.core.model.ThemeColors
import org.readium.r2.navigator.epub.EpubPreferences
import org.readium.r2.navigator.preferences.Color as ReadiumColor
import org.readium.r2.navigator.preferences.FontFamily as ReadiumFontFamily
import org.readium.r2.navigator.preferences.TextAlign as ReadiumTextAlign
import org.readium.r2.navigator.preferences.Theme

/**
 * Ember's reader preferences as the preferences Readium's EPUB navigator takes.
 *
 * Readium applies line height, alignment, hyphenation and the four spacing settings only
 * while [ReaderPreferences.publisherStyles] is off; with it on, the book's own styles win.
 *
 * @param customFonts the fonts declared to the reader; a selected one that is gone is ignored.
 */
fun ReaderPreferences.toEpubPreferences(
    customFonts: List<CustomFont> = emptyList(),
    dayNightThemes: DayNightThemes = DayNightThemes(),
): EpubPreferences {
    // Built-in themes use Readium's Theme enum; custom themes pass colors directly
    val readiumTheme = when (theme) {
        ReaderTheme.LIGHT -> Theme.LIGHT
        ReaderTheme.DARK -> Theme.DARK
        ReaderTheme.SEPIA -> Theme.SEPIA
        ReaderTheme.SYSTEM -> null
        else -> null // Custom themes don't use the Theme enum
    }
    // The custom day and night themes take the colors the user set.
    val customColors = if (!theme.isBuiltIn) dayNightThemes.colorsOf(theme) else null
    val bgColor = customColors?.let { ReadiumColor(it.background.toInt()) }
    val fgColor = customColors?.let { ReadiumColor(it.text.toInt()) }

    return EpubPreferences(
        fontFamily = (customFont?.takeIf { name -> customFonts.any { it.name == name } } ?: fontFamily.cssValue)
            ?.let { ReadiumFontFamily(it) },
        fontSize = fontSize.toDouble() / 16.0,
        lineHeight = lineHeight.toDouble(),
        scroll = !isPaginated,
        theme = readiumTheme,
        backgroundColor = bgColor,
        textColor = fgColor,
        hyphens = hyphenate,
        textAlign = when (textAlign) {
            TextAlign.START -> ReadiumTextAlign.START
            TextAlign.JUSTIFY -> ReadiumTextAlign.JUSTIFY
            TextAlign.CENTER -> ReadiumTextAlign.CENTER
        },
        publisherStyles = publisherStyles,
        pageMargins = pageMargins.toDouble(),
        wordSpacing = wordSpacing.toDouble(),
        letterSpacing = letterSpacing.toDouble(),
        // Null leaves the book's own paragraph spacing and indent in place.
        paragraphSpacing = paragraphSpacing?.toDouble(),
        paragraphIndent = paragraphIndent?.toDouble()
    )
}

/**
 * The colors the page is drawn in for [theme], for the reader's bars and the space around the
 * page to match; null for [ReaderTheme.SYSTEM], which leaves them to the app's theme.
 */
fun readerPageColors(theme: ReaderTheme, dayNightThemes: DayNightThemes): ThemeColors? {
    val readiumTheme = when (theme) {
        ReaderTheme.SYSTEM -> return null
        ReaderTheme.LIGHT -> Theme.LIGHT
        ReaderTheme.DARK -> Theme.DARK
        ReaderTheme.SEPIA -> Theme.SEPIA
        else -> return dayNightThemes.colorsOf(theme)
    }
    // Readium's own colors, which can differ from the swatches' previews.
    return ThemeColors(
        background = readiumTheme.backgroundColor.toLong() and 0xFFFFFFFFL,
        text = readiumTheme.contentColor.toLong() and 0xFFFFFFFFL,
    )
}
