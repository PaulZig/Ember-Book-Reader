package com.ember.reader.core.repository

import com.ember.reader.core.model.ReaderPreferences
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject

/**
 * Reads per-book [ReaderPreferences] saved as JSON, including rows written before
 * `useSystemBrightness` existed, when a negative `brightness` meant the device's own:
 * those keep the level they had, or the device's brightness where they were negative.
 */
internal fun Json.decodeReaderPreferences(preferencesJson: String): ReaderPreferences {
    val prefs = decodeFromString<ReaderPreferences>(preferencesJson)
    if ("useSystemBrightness" in parseToJsonElement(preferencesJson).jsonObject) return prefs
    return if (prefs.brightness < 0f) {
        prefs.copy(useSystemBrightness = true, brightness = ReaderPreferences().brightness)
    } else {
        prefs.copy(useSystemBrightness = false)
    }
}
