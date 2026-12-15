package com.kkc.sheettracker.ui.snowball

import com.kkc.sheettracker.data.snowball.SnowballIconCode
import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SnowSkinsTest {
    @Test fun everyThemedLookHasItsOwnRecipe() {
        SnowballIconCode.STYLES.filter { it != SnowballIconCode.CLASSIC }.forEach { style ->
            val skin = SnowSkins.forLook(SnowballIconCode(style))
            assertNotEquals("$style should not fall back to the classic splat", SnowSkins.Classic.snow to SnowSkins.Classic.bit, skin.snow to skin.bit)
            assertTrue("$style flies as its own icon", skin.iconBall)
            assertTrue("$style has bit colours", skin.bitColors.isNotEmpty())
            if (skin.pattern != SnowPattern.NONE) assertTrue("$style pattern needs colours", skin.patternColors.isNotEmpty())
        }
    }

    @Test fun classicAndUnknownLooksKeepTheShippedSplat() {
        val classic = SnowSkins.forLook(SnowballIconCode.Classic)
        assertEquals(Color(0xFFF4F8FC), classic.snow)
        assertEquals(Color(0xFF6F8BA3), classic.shadow)
        assertEquals(SnowBit.CLUMP, classic.bit)
        assertEquals(SnowPattern.NONE, classic.pattern)
        assertFalse(classic.iconBall)
        val unknown = SnowSkins.forLook(SnowballIconCode.decode("from-the-future|FF123456|FFFFFFFF|l"))
        assertEquals(classic.snow, unknown.snow)
        assertEquals(SnowBit.CLUMP, unknown.bit)
    }

    @Test fun footballUsesTheTeamsColours() {
        val skin = SnowSkins.forLook(SnowballIconCode(SnowballIconCode.FOOTBALL, 0xFF002244, 0xFF69BE28))
        assertEquals(listOf(Color(0xFF002244), Color(0xFF69BE28)), skin.patternColors)
        assertEquals(SnowPattern.STRIPES, skin.pattern)
    }

    @Test fun onlyMovingPatternsKeepTheClockRunning() {
        assertTrue(SnowSkins.forLook(SnowballIconCode(SnowballIconCode.HACKER)).moves)
        assertTrue(SnowSkins.forLook(SnowballIconCode(SnowballIconCode.OREGON_RAIN)).moves)
        assertFalse(SnowSkins.Classic.moves)
        assertFalse(SnowSkins.forLook(SnowballIconCode(SnowballIconCode.PEPPERMINT)).moves)
    }

    @Test fun bitHashStaysBetweenZeroAndOne() {
        for (i in 0 until 500) for (salt in listOf(5, 41, 91)) {
            val h = bitHash(i, salt)
            assertTrue(h >= 0f && h < 1f)
        }
    }
}
