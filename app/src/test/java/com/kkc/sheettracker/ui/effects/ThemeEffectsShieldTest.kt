package com.kkc.sheettracker.ui.effects

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Areas the snow falls behind (PDFs, cutlists, sheet viewers): reported, moved and cleared per owner. */
class ThemeEffectsShieldTest {

    @Test
    fun shieldsAreTrackedPerOwnerAndClearedOnDispose() {
        val anchors = ThemeEffectsAnchors()
        val pdf = Any()
        val cutlist = Any()
        anchors.reportShield(pdf, EffectsRect(0f, 100f, 800f, 1200f))
        anchors.reportShield(cutlist, EffectsRect(800f, 100f, 1600f, 1200f))
        assertEquals(2, anchors.shields.size)

        // Moving reports replace the owner's rect instead of piling up.
        anchors.reportShield(pdf, EffectsRect(0f, 150f, 800f, 1250f))
        assertEquals(2, anchors.shields.size)
        assertTrue(EffectsRect(0f, 150f, 800f, 1250f) in anchors.shields)

        anchors.clearShield(pdf)
        assertEquals(listOf(EffectsRect(800f, 100f, 1600f, 1200f)), anchors.shields.toList())
    }

    @Test
    fun emptyRectRemovesTheShield() {
        // A pane scrolled or clipped fully off screen reports a zero-size rect: no hole in the snow.
        val anchors = ThemeEffectsAnchors()
        val owner = Any()
        anchors.reportShield(owner, EffectsRect(0f, 0f, 500f, 500f))
        anchors.reportShield(owner, EffectsRect(0f, 300f, 500f, 300f))
        assertTrue(anchors.shields.isEmpty())
    }
}
