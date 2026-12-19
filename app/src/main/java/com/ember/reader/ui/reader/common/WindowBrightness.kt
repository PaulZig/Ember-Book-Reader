package com.ember.reader.ui.reader.common

import android.app.Activity
import android.view.WindowManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalContext

/**
 * Holds the window's backlight at the one for [level] while the reader is on screen, or leaves
 * it to the device when [useSystemBrightness]; the device's own comes back when the reader goes.
 * The dimming below 0 is drawn by [ReaderScaffold].
 */
@Composable
fun WindowBrightness(useSystemBrightness: Boolean, level: Float) {
    val activity = LocalContext.current as? Activity ?: return
    // Set on every change without an undo in between, so a drag doesn't flicker.
    SideEffect {
        val target = if (useSystemBrightness) {
            WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
        } else {
            backlightFor(level)
        }
        val params = activity.window.attributes
        if (params.screenBrightness != target) {
            params.screenBrightness = target
            activity.window.attributes = params
        }
    }
    DisposableEffect(activity) {
        onDispose {
            val params = activity.window.attributes
            params.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
            activity.window.attributes = params
        }
    }
}
