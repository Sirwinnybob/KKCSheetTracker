package com.kkc.sheettracker.ui.cnc

import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SpoilboardAlarmTest {
    @Test
    fun alarmLoopHasThreeLoudAlternatingPulsesWithShortGaps() {
        val sampleRate = 48_000
        val samples = buildSpoilboardAlarmPcm(sampleRate)
        fun range(startMs: Int, endMs: Int) =
            samples.copyOfRange(startMs * sampleRate / 1000, endMs * sampleRate / 1000)
        fun positiveCrossings(pulse: ShortArray) =
            (1 until pulse.size).count { pulse[it - 1] <= 0 && pulse[it] > 0 }

        assertEquals(69_120, samples.size)
        val low = range(20, 320)
        val high = range(420, 720)
        val final = range(820, 1120)
        for (pulse in listOf(low, high, final)) {
            assertTrue(pulse.maxOf { abs(it.toInt()) } >= 31_000)
        }
        assertTrue(positiveCrossings(low) in 380..400)
        assertTrue(positiveCrossings(high) in 540..560)
        assertTrue(positiveCrossings(final) in 380..400)
        assertTrue(range(360, 400).all { it.toInt() == 0 })
        assertTrue(range(760, 800).all { it.toInt() == 0 })
        assertTrue(range(1160, 1440).all { it.toInt() == 0 })
        assertEquals(0, samples.first().toInt())
    }
}
