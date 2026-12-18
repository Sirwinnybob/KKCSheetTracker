package com.kkc.sheettracker.ui.snowball

import com.kkc.sheettracker.data.snowball.SnowballIconCode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SnowballStationTest {
    @Test fun galaxyUsesTheArmoredBallSkin() {
        val skin = SnowSkins.forLook(SnowballIconCode(SnowballIconCode.HOLOGRAM))
        assertEquals(SnowBit.SHARD, skin.bit)
        assertTrue(skin.iconBall)
        // Older "starwars" theme keys still map to the Galaxy ball.
        assertEquals(SnowballIconCode.HOLOGRAM, SnowballIconCode.forHoursTracker("starwars", true, 0xFFFFE81F).style)
    }

    @Test fun rumbleOnlyWhileCharging() {
        assertEquals(0f, stationRumble(0L, 2f), 0f)
        assertEquals(0f, stationRumble(1000L, 2f), 0f)
        assertEquals(0f, stationRumble(STATION_APPROACH_MS - 100L, 2f), 0f)
        var any = false
        for (ms in 2400L until 3400L step 10L) {
            val r = stationRumble(ms, 2f)
            assertTrue(kotlin.math.abs(r) <= 2.5f * 2f + 0.001f)
            if (r != 0f) any = true
        }
        assertTrue(any)
    }
}
