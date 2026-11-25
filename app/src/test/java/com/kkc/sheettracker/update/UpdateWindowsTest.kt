package com.kkc.sheettracker.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime

class UpdateWindowsTest {

    private val zone = ZoneId.of("America/Los_Angeles")

    // 2026-11-23 is a Monday, 2026-11-27 a Friday.
    private fun at(y: Int, mo: Int, d: Int, h: Int, mi: Int): ZonedDateTime =
        ZonedDateTime.of(y, mo, d, h, mi, 0, 0, zone)

    private fun mon(h: Int, mi: Int) = at(2026, 11, 23, h, mi)

    @Test
    fun mondayBoundaries() {
        assertFalse(isInUpdateWindow(mon(9, 34)))
        assertTrue(isInUpdateWindow(mon(9, 35)))
        assertTrue(isInUpdateWindow(mon(9, 44)))
        assertFalse(isInUpdateWindow(mon(9, 45)))
        assertTrue(isInUpdateWindow(mon(12, 29)))
        assertFalse(isInUpdateWindow(mon(12, 30)))
        assertTrue(isInUpdateWindow(mon(14, 35)))
        assertTrue(isInUpdateWindow(mon(16, 35)))
        assertFalse(isInUpdateWindow(mon(16, 45)))
    }

    @Test
    fun fridayHasOnlyTwoWindows() {
        assertTrue(isInUpdateWindow(at(2026, 11, 27, 9, 5)))
        assertTrue(isInUpdateWindow(at(2026, 11, 27, 11, 14)))
        assertFalse(isInUpdateWindow(at(2026, 11, 27, 11, 15)))
        assertFalse(isInUpdateWindow(at(2026, 11, 27, 12, 5)))
        assertFalse(isInUpdateWindow(at(2026, 11, 27, 14, 35)))
    }

    @Test
    fun weekendNeverInWindow() {
        for (day in listOf(28, 29)) {
            assertFalse(isInUpdateWindow(at(2026, 11, day, 9, 35)))
            assertFalse(isInUpdateWindow(at(2026, 11, day, 12, 5)))
        }
    }

    @Test
    fun currentEndInsideAndNullOutside() {
        assertEquals(mon(12, 30), currentUpdateWindowEnd(mon(12, 10)))
        assertNull(currentUpdateWindowEnd(mon(12, 30)))
    }

    @Test
    fun upcomingIncludesCurrentOnlyWhenAsked() {
        assertEquals(WindowSpan(mon(9, 40), mon(9, 45)), upcomingUpdateWindow(mon(9, 40), includeCurrent = true))
        assertEquals(WindowSpan(mon(12, 5), mon(12, 30)), upcomingUpdateWindow(mon(9, 40), includeCurrent = false))
    }

    @Test
    fun upcomingAfterLastFridaySlotIsMonday() {
        assertEquals(
            WindowSpan(at(2026, 11, 30, 9, 35), at(2026, 11, 30, 9, 45)),
            upcomingUpdateWindow(at(2026, 11, 27, 11, 20), includeCurrent = false),
        )
    }

    @Test
    fun upcomingAtExactStartWithoutCurrentSkipsIt() {
        assertEquals(WindowSpan(mon(12, 5), mon(12, 30)), upcomingUpdateWindow(mon(9, 35), includeCurrent = false))
    }

    @Test
    fun currentStartInsideAndNullOutside() {
        assertEquals(mon(12, 5), currentUpdateWindowStart(mon(12, 10)))
        assertNull(currentUpdateWindowStart(mon(12, 30)))
    }

    @Test
    fun processStartIncludesCurrentWindowOnlyIfNotHandled() {
        val windowStartMs = mon(12, 5).toInstant().toEpochMilli()
        assertTrue("nothing handled yet", includeCurrentWindowOnStart(mon(12, 10), handledWindowStartMs = null))
        assertFalse("this window already ran", includeCurrentWindowOnStart(mon(12, 10), handledWindowStartMs = windowStartMs))
        val earlierStartMs = mon(9, 35).toInstant().toEpochMilli()
        assertTrue("an earlier window was handled", includeCurrentWindowOnStart(mon(12, 10), handledWindowStartMs = earlierStartMs))
        assertFalse("outside a window there is no current one", includeCurrentWindowOnStart(mon(13, 0), handledWindowStartMs = null))
    }

    @Test
    fun dstFallBackDay() {
        // 2026-11-01 is the Sunday DST ends: no windows that day.
        assertFalse(isInUpdateWindow(at(2026, 11, 1, 9, 35)))
        val mondayAfter = at(2026, 11, 2, 9, 35)
        assertEquals(ZoneOffset.ofHours(-8), mondayAfter.offset)
        assertTrue(isInUpdateWindow(mondayAfter))
        assertEquals(
            WindowSpan(mondayAfter, at(2026, 11, 2, 9, 45)),
            upcomingUpdateWindow(at(2026, 11, 1, 10, 0), includeCurrent = false),
        )
    }
}
