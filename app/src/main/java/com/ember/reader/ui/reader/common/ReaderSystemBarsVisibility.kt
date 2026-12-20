package com.ember.reader.ui.reader.common

import android.app.Activity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat

/**
 * Hides the status and navigation bars while the reader's own bars are hidden, so only the page
 * shows. Their icons can only be light or dark, never the page's text color. A swipe from the
 * edge shows them for a moment; they come back for good when the reader goes.
 */
@Composable
fun ReaderSystemBarsVisibility(chromeVisible: Boolean) {
    val window = (LocalContext.current as? Activity)?.window ?: return
    val view = LocalView.current
    DisposableEffect(window, view, chromeVisible) {
        val controller = WindowCompat.getInsetsController(window, view)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        if (chromeVisible) {
            controller.show(WindowInsetsCompat.Type.systemBars())
        } else {
            controller.hide(WindowInsetsCompat.Type.systemBars())
        }
        onDispose {
            controller.show(WindowInsetsCompat.Type.systemBars())
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_DEFAULT
        }
    }
}
