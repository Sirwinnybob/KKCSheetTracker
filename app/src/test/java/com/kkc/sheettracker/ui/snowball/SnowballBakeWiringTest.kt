package com.kkc.sheettracker.ui.snowball

import com.kkc.sheettracker.testutil.SourceFiles
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Guards the lighter snowball drawing for low-end devices (SnowballBake.kt). */
class SnowballBakeWiringTest {
    private val overlay = SourceFiles.mainSource("com/kkc/sheettracker/ui/snowball/SnowballOverlay.kt").readText()
    private val bake = SourceFiles.mainSource("com/kkc/sheettracker/ui/snowball/SnowballBake.kt").readText()

    @Test
    fun picturesAreMadeOffTheMainThreadAndFallBackToLiveDrawing() {
        assertTrue(overlay.contains("withContext(Dispatchers.Default)"))
        assertTrue(overlay.contains("bakeSnow(hit.key, shapes, skins, w, h, density)"))
        assertTrue(overlay.contains("ballSpriteFor(skins[0], look, density)"))
        // Until the pictures are ready, the snow is drawn live as before.
        assertTrue(overlay.contains("drawBakedSnow(ready, shapes, skins, slidePx, sinceImpact, density)"))
        assertTrue(overlay.contains("drawSplat(skins.getOrElse(i) { skins[0] }, s, paths[i], grow, easeOut(spray), slidePx, sinceImpact, density)"))
        // The pictures are only used once the snow has grown and the spray has landed.
        assertTrue(overlay.contains("(reduceMotion || sinceImpact >= SPRAY_MS)"))
    }

    @Test
    fun theFlyingBallUsesItsPicture() {
        assertTrue(overlay.contains("hit.lookAt(0), ballSprite)"))
        val flights = SourceFiles.mainSource("com/kkc/sheettracker/ui/snowball/SnowballFlights.kt").readText()
        assertTrue(Regex("drawSkinBall\\(.*, sprite\\)").findAll(flights).count() == 3)
    }

    @Test
    fun whatMovesStaysLive() {
        // Turning bits and moving patterns are drawn each frame, not baked.
        assertTrue(bake.contains("drawSprayBits(skin, s, 1f, sinceMs, density)"))
        assertTrue(bake.contains("drawPattern(skin, c, s.radius * density, sinceMs, density)"))
        assertTrue(bake.contains("pattern = !moving, top = !moving"))
        // Snow above the screen is kept, since it comes into view as the snow slides off.
        assertTrue(bake.contains("-SLIDE_DISTANCE_DP * density"))
    }

    @Test
    fun noPicturesShipWithTheApp() {
        assertFalse(bake.contains("R.drawable"))
        assertFalse(bake.contains("assets"))
    }
}
