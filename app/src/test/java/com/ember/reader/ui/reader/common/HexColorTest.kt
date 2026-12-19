package com.ember.reader.ui.reader.common

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class HexColorTest {

    @Test
    fun `parses RRGGBB with or without the hash, any case`() {
        assertEquals(0xFFFFB000, parseHexColor("#FFB000"))
        assertEquals(0xFFFFB000, parseHexColor("ffb000"))
        assertEquals(0xFF000000, parseHexColor(" #000000 "))
    }

    @Test
    fun `rejects anything that is not six hex digits`() {
        assertNull(parseHexColor("#FFB00"))
        assertNull(parseHexColor("#FFB0000"))
        assertNull(parseHexColor("#GGB000"))
        assertNull(parseHexColor(""))
    }

    @Test
    fun `formats without alpha and round-trips`() {
        assertEquals("#FFB000", formatHexColor(0xFFFFB000))
        assertEquals("#000000", formatHexColor(0xFF000000))
        assertEquals(0xFF1A2B3C, parseHexColor(formatHexColor(0xFF1A2B3C)))
    }
}
