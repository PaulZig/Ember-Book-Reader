package com.ember.reader.ui.reader.common

import androidx.activity.ComponentActivity
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import com.ember.reader.core.model.ThemeColors
import com.ember.reader.ui.theme.applyAppSystemBars
import com.ember.reader.ui.theme.applyPageSystemBars

/**
 * Draws [content], the reader's bars and overlays, in the page's colors, and styles the system
 * bars to match, so a dark page has no light bars around it. Null [pageColors] keeps the app's
 * theme. The app's system bars come back when the reader goes.
 */
@Composable
fun ReaderChromeTheme(pageColors: ThemeColors?, content: @Composable () -> Unit) {
    val appScheme = MaterialTheme.colorScheme
    ReaderSystemBars(pageColors = pageColors, appDark = appScheme.surface.luminance() < 0.5f)
    if (pageColors == null) {
        content()
        return
    }
    val background = Color(pageColors.background)
    val text = Color(pageColors.text)
    val scheme = appScheme.copy(
        background = background,
        onBackground = text,
        surface = background,
        onSurface = text,
        surfaceVariant = background,
        onSurfaceVariant = text.copy(alpha = 0.7f),
        surfaceContainerLowest = background,
        surfaceContainerLow = background,
        surfaceContainer = background,
        surfaceContainerHigh = background,
        surfaceContainerHighest = background,
        outline = text.copy(alpha = 0.5f),
        outlineVariant = text.copy(alpha = 0.2f),
    )
    MaterialTheme(colorScheme = scheme, typography = MaterialTheme.typography, shapes = MaterialTheme.shapes) {
        CompositionLocalProvider(LocalContentColor provides text, content = content)
    }
}

@Composable
private fun ReaderSystemBars(pageColors: ThemeColors?, appDark: Boolean) {
    val activity = LocalContext.current as? ComponentActivity ?: return
    DisposableEffect(activity, pageColors, appDark) {
        if (pageColors == null) {
            activity.applyAppSystemBars(appDark)
        } else {
            val background = Color(pageColors.background)
            activity.applyPageSystemBars(background.toArgb(), darkPage = background.luminance() < 0.5f)
        }
        onDispose { activity.applyAppSystemBars(appDark) }
    }
}
