package com.ember.reader.core.repository

import com.ember.reader.core.model.ReaderPreferences
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Per-book overrides saved before the dimmed range, when a negative brightness meant the system's. */
class ReaderPreferencesJsonBrightnessTest {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    @Test
    fun `an old override on system brightness stays on it`() {
        val prefs = json.decodeReaderPreferences("""{"brightness":-1.0,"fontSize":20.0}""")

        assertTrue(prefs.useSystemBrightness)
        assertEquals(0.5f, prefs.brightness)
        assertEquals(20f, prefs.fontSize)
    }

    @Test
    fun `an old override with a level keeps it`() {
        val prefs = json.decodeReaderPreferences("""{"brightness":0.4}""")

        assertFalse(prefs.useSystemBrightness)
        assertEquals(0.4f, prefs.brightness)
    }

    @Test
    fun `a new override keeps a dimmed level`() {
        val saved = ReaderPreferences(useSystemBrightness = false, brightness = -0.3f, warmDimming = true)

        val loaded = json.decodeReaderPreferences(json.encodeToString(saved))

        assertEquals(saved, loaded)
    }

    @Test
    fun `a new override on system brightness keeps its level for later`() {
        val saved = ReaderPreferences(useSystemBrightness = true, brightness = 0.7f)

        assertEquals(saved, json.decodeReaderPreferences(json.encodeToString(saved)))
    }
}
