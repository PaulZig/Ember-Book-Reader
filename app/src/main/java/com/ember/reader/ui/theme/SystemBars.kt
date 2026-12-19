package com.ember.reader.ui.theme

import android.graphics.Color
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge

// The scrims enableEdgeToEdge() uses by default behind three-button navigation.
private val LIGHT_NAVIGATION_SCRIM = Color.argb(0xe6, 0xFF, 0xFF, 0xFF)
private val DARK_NAVIGATION_SCRIM = Color.argb(0x80, 0x1b, 0x1b, 0x1b)

/**
 * Styles the system bars for the app's theme. The icons must follow the app's theme, not the
 * device's: with the device dark and the app light they would be white on a light background.
 */
fun ComponentActivity.applyAppSystemBars(darkTheme: Boolean) {
    enableEdgeToEdge(
        statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { darkTheme },
        navigationBarStyle = SystemBarStyle.auto(LIGHT_NAVIGATION_SCRIM, DARK_NAVIGATION_SCRIM) { darkTheme },
    )
}

/**
 * Styles the system bars for a page of [pageColor]: icons that show on it, and the page's own
 * color behind three-button navigation, so no band of another color frames the page.
 */
fun ComponentActivity.applyPageSystemBars(pageColor: Int, darkPage: Boolean) {
    enableEdgeToEdge(
        statusBarStyle = if (darkPage) {
            SystemBarStyle.dark(Color.TRANSPARENT)
        } else {
            SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        },
        navigationBarStyle = if (darkPage) {
            SystemBarStyle.dark(pageColor)
        } else {
            SystemBarStyle.light(pageColor, pageColor)
        },
    )
}
