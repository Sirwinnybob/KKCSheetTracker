package com.kkc.sheettracker.ui.snowball

import com.kkc.sheettracker.data.snowball.SnowballIconCode
import org.junit.Assert.assertEquals
import org.junit.Test

class SnowballHitLooksTest {
    private val red = SnowballIconCode(SnowballIconCode.RED)
    private val holly = SnowballIconCode(SnowballIconCode.HOLLY)

    @Test fun eachSplatUsesItsOwnThrowersLook() {
        val hit = SnowballHitUi("k", listOf(1L, 2L), "x", icons = listOf(red, holly), looks = listOf(holly, red))
        assertEquals(holly, hit.lookAt(0))
        assertEquals(red, hit.lookAt(1))
        assertEquals(holly, hit.lookAt(5))
    }

    @Test fun olderHitsFallBackToTheLabelLookThenClassic() {
        assertEquals(red, SnowballHitUi("k", listOf(1L), "x", icons = listOf(red)).lookAt(0))
        assertEquals(SnowballIconCode.Classic, SnowballHitUi("k", listOf(1L), "x", icons = emptyList()).lookAt(0))
    }
}
