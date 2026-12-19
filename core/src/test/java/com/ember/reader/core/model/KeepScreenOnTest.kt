package com.ember.reader.core.model

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class KeepScreenOnTest {

    @Test
    fun `nothing stored is the system's timeout`() {
        assertEquals(KeepScreenOn.SYSTEM, KeepScreenOn.fromStored(null, null))
    }

    @Test
    fun `the old switch on becomes always`() {
        assertEquals(KeepScreenOn.ALWAYS, KeepScreenOn.fromStored(null, true))
    }

    @Test
    fun `the old switch off becomes the system's timeout`() {
        assertEquals(KeepScreenOn.SYSTEM, KeepScreenOn.fromStored(null, false))
    }

    @Test
    fun `a stored choice wins over the old switch`() {
        assertEquals(KeepScreenOn.MINUTES_5, KeepScreenOn.fromStored("MINUTES_5", true))
    }

    @Test
    fun `an unknown choice falls back to the old switch`() {
        assertEquals(KeepScreenOn.ALWAYS, KeepScreenOn.fromStored("HOURS_9", true))
    }

    @Test
    fun `only the timed choices have idle minutes`() {
        assertEquals(listOf(2, 5, 10, 20, 30), KeepScreenOn.entries.mapNotNull { it.idleMinutes })
    }
}
