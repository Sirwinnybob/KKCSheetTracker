package com.kkc.sheettracker.ui.components

import org.junit.Assert.assertEquals
import org.junit.Test

class CncFileSwitchTest {

    @Test
    fun `rebuilt switch starts the highlight where the tap left it`() {
        CncFileSwitchMemory.remember(fromIndex = 0, now = 1_000L)
        assertEquals(0, CncFileSwitchMemory.take(now = 1_300L))
    }

    @Test
    fun `handoff is used once`() {
        CncFileSwitchMemory.remember(fromIndex = 1, now = 1_000L)
        CncFileSwitchMemory.take(now = 1_100L)
        assertEquals(-1, CncFileSwitchMemory.take(now = 1_200L))
    }

    @Test
    fun `stale handoff is ignored so an unrelated viewer opens without a slide`() {
        CncFileSwitchMemory.remember(fromIndex = 1, now = 1_000L)
        assertEquals(-1, CncFileSwitchMemory.take(now = 5_000L))
    }

    @Test
    fun `no highlight before the tap means no handoff`() {
        CncFileSwitchMemory.remember(fromIndex = -1, now = 1_000L)
        assertEquals(-1, CncFileSwitchMemory.take(now = 1_100L))
    }

    @Test
    fun `bar labels drop the SCM suffix`() {
        assertEquals("Red", cncSwitchShortName("Red SCM"))
        assertEquals("Blue", cncSwitchShortName("Blue SCM"))
        assertEquals("Mill", cncSwitchShortName("Mill"))
    }
}
