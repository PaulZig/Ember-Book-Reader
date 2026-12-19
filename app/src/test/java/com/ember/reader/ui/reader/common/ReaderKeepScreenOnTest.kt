package com.ember.reader.ui.reader.common

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** The idle screen timeout on a fake clock: the test scheduler's virtual time. */
@OptIn(ExperimentalCoroutinesApi::class)
class ReaderKeepScreenOnTest {

    private val minute = 60_000L
    private val timeout = 2 * minute

    private class Harness(scope: TestScope, timeoutMillis: Long) {
        val activity = MutableStateFlow(scope.testScheduler.currentTime)
        var keepOn: Boolean? = null
        var changes = 0

        init {
            scope.backgroundScope.launch {
                holdScreenWhileActive(
                    lastActivity = activity,
                    timeoutMillis = timeoutMillis,
                    now = { scope.testScheduler.currentTime },
                    setKeepOn = {
                        if (keepOn != it) changes++
                        keepOn = it
                    },
                )
            }
        }

        fun touch(scope: TestScope) {
            activity.value = scope.testScheduler.currentTime
        }
    }

    @Test
    fun `holds the screen on until the timeout after opening`() = runTest {
        val h = Harness(this, timeout)
        runCurrent()
        assertEquals(true, h.keepOn)

        advanceTimeBy(timeout - 1)
        assertEquals(true, h.keepOn)

        advanceTimeBy(2)
        assertEquals(false, h.keepOn)
    }

    @Test
    fun `a page turn every minute keeps it on`() = runTest {
        val h = Harness(this, timeout)
        runCurrent()
        repeat(10) {
            advanceTimeBy(minute)
            assertEquals(true, h.keepOn, "after ${it + 1} minutes")
            h.touch(this)
            runCurrent()
        }
        assertTrue(h.keepOn!!)
    }

    @Test
    fun `lets go the timeout after the last touch`() = runTest {
        val h = Harness(this, timeout)
        runCurrent()
        advanceTimeBy(minute)
        h.touch(this)
        runCurrent()

        advanceTimeBy(timeout - 1)
        assertEquals(true, h.keepOn)
        advanceTimeBy(2)
        assertEquals(false, h.keepOn)
    }

    @Test
    fun `activity after it let go takes the screen again`() = runTest {
        val h = Harness(this, timeout)
        advanceTimeBy(timeout + minute)
        assertFalse(h.keepOn!!)

        h.touch(this)
        runCurrent()
        assertEquals(true, h.keepOn)
        advanceTimeBy(timeout + 1)
        assertEquals(false, h.keepOn)
    }

    @Test
    fun `a burst of activity does not flip the screen on and off`() = runTest {
        val h = Harness(this, timeout)
        runCurrent()
        repeat(500) {
            advanceTimeBy(10)
            h.touch(this)
            runCurrent()
        }
        // Turned on once at the start, never off during the burst.
        assertEquals(1, h.changes)
        assertEquals(true, h.keepOn)
    }

    @Test
    fun `activity older than the timeout leaves the screen to the system`() = runTest {
        advanceTimeBy(10 * minute)
        val h = Harness(this, timeout)
        h.activity.value = testScheduler.currentTime - 5 * minute
        runCurrent()
        assertEquals(false, h.keepOn)
    }
}
