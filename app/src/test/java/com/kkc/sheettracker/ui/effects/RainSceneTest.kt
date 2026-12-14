package com.kkc.sheettracker.ui.effects

import com.kkc.sheettracker.ui.theme.KKCRainEffect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The rain is fed the screen in dp: the header is the eave, the navbar and cards are ledges. */
class RainSceneTest {

    private val density = 2f
    private val width = 1600f
    private val height = 2560f

    @Test
    fun theHeaderIsTheEaveAndTheSkyStartsUnderIt() {
        val scene = RainScene(KKCRainEffect())
        scene.sync(width, height, density, header = EffectsRect(0f, 0f, width, 128f), navBar = null, cards = emptyMap())
        val eave = scene.water.ledges.single { it.eave }
        assertEquals(64f, eave.bottom, 0.001f)
        assertEquals(800f, eave.right, 0.001f)
        assertEquals(64f, scene.water.skyTop, 0.001f)
        assertEquals(128f, scene.eaveBottomPx, 0.001f)
        assertEquals(800f, scene.water.width, 0.001f)
        assertEquals(1280f, scene.water.height, 0.001f)
    }

    @Test
    fun withoutAPortraitHeaderTheWaterDripsFromTheTopEdge() {
        val scene = RainScene(KKCRainEffect())
        scene.sync(width, height, density, header = null, navBar = null, cards = emptyMap())
        val eave = scene.water.ledges.single { it.eave }
        assertEquals(0f, eave.bottom, 0.001f)
        assertEquals(0f, scene.water.skyTop, 0.001f)
        assertEquals(0f, scene.eaveBottomPx, 0.001f)
    }

    @Test
    fun cardsAndTheNavBarAreLedgesAndLeaveWhenTheyGo() {
        val scene = RainScene(KKCRainEffect())
        val card = Any()
        val cards = mapOf<Any, EffectsLedge>(card to EffectsLedge(EffectsRect(100f, 400f, 900f, 700f), cornerPx = 24f))
        val bar = EffectsRect(200f, 2400f, 1400f, 2440f)
        scene.sync(width, height, density, EffectsRect(0f, 0f, width, 128f), bar, cards)
        val cardLedge = scene.water.ledges.single { it.key === card }
        assertEquals(50f, cardLedge.left, 0.001f)
        assertEquals(200f, cardLedge.top, 0.001f)
        assertEquals(12f, cardLedge.radius, 0.001f)
        val navLedge = scene.water.ledges.single { !it.eave && it.key !== card }
        assertEquals("a 40 px (20 dp) bar rounds by half its height", 10f, navLedge.radius, 0.001f)

        scene.sync(width, height, density, EffectsRect(0f, 0f, width, 128f), navBar = null, cards = emptyMap())
        assertEquals(1, scene.water.ledges.size)
        assertTrue(scene.water.ledges.single().eave)
    }

    @Test
    fun waterGathersOnACardBelowTheHeaderOverTime() {
        val scene = RainScene(KKCRainEffect(amount = 0f))
        val cards = mapOf<Any, EffectsLedge>(Any() to EffectsLedge(EffectsRect(0f, 400f, width, 900f), cornerPx = 24f))
        repeat(60 * 40) {
            scene.sync(width, height, density, EffectsRect(0f, 0f, width, 128f), null, cards)
            scene.step(1f / 60f)
        }
        assertTrue("eave drips land on the card", scene.water.beads.any { !it.ledge.eave } || scene.water.rivulets.isNotEmpty())
    }
}
