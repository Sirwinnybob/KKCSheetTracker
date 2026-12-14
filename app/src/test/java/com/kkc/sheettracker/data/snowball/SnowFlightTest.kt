package com.kkc.sheettracker.data.snowball

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SnowFlightTest {
    @Test
    fun theSameSnowballAlwaysFliesTheSameWay() {
        // Both apps pick from the seed alone, so a snowball looks the same wherever it lands.
        for (seed in listOf(0L, 1L, -1L, 20261214L, Long.MAX_VALUE, Long.MIN_VALUE)) {
            assertEquals(SnowFlight.forSeed(seed), SnowFlight.forSeed(seed))
        }
    }

    @Test
    fun allThreeFlightsTurnUpAboutEquallyEvenForCloseSeeds() {
        // Seeds made one after another sit close together; each flight should still come up often.
        val counts = (0 until 3000L).map { SnowFlight.forSeed(20261214L + it) }.groupingBy { it }.eachCount()
        assertEquals(SnowFlight.values().toSet(), counts.keys)
        counts.values.forEach { assertTrue("uneven split: $counts", it in 800..1200) }
    }
}
