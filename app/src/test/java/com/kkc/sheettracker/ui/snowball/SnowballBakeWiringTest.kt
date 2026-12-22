package com.kkc.sheettracker.ui.snowball

import com.kkc.sheettracker.testutil.SourceFiles
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Guards the lighter snowball drawing for low-end devices (SnowballBake.kt). */
class SnowballBakeWiringTest {
    private val overlay = SourceFiles.mainSource("com/kkc/sheettracker/ui/snowball/SnowballOverlay.kt").readText()
    private val bake = SourceFiles.mainSource("com/kkc/sheettracker/ui/snowball/SnowballBake.kt").readText()
    private val pictures = SourceFiles.mainSource("com/kkc/sheettracker/ui/snowball/ScenePictures.kt").readText()

    @Test
    fun picturesAreMadeOffTheMainThreadAndFallBackToLiveDrawing() {
        assertTrue(pictures.contains("withContext(Dispatchers.Default) { block() }"))
        assertTrue(pictures.contains("bakeSnow(hit.key, shapes, skins, screen.width.toInt(), screen.height.toInt(), density)"))
        assertTrue(pictures.contains("ballSpriteFor(skins[0], look, density)"))
        // Until the pictures are ready, the snow is drawn live as before.
        assertTrue(overlay.contains("drawBakedSnow(ready, shapes, skins, slidePx, sinceImpact, density)"))
        assertTrue(overlay.contains("drawSplat(skins.getOrElse(i) { skins[0] }, s, paths[i], grow, easeOut(spray), slidePx, sinceImpact, density)"))
        // The pictures are only used once the snow has grown and the spray has landed.
        assertTrue(overlay.contains("(reduceMotion || sinceImpact >= SPRAY_MS)"))
    }

    @Test
    fun theFlyingBallUsesItsPicture() {
        assertTrue(overlay.contains("hit.lookAt(0), pictures?.ball)"))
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
        for (source in listOf(bake, pictures)) {
            assertFalse(source.contains("R.drawable"))
            assertFalse(source.contains("assets"))
        }
    }

    @Test
    fun aWaitingSnowballIsMadeReadyBeforeTheTouchAndKeepsItsPictures() {
        val host = SourceFiles.mainSource("com/kkc/sheettracker/ui/snowball/SnowballHost.kt").readText()
        assertTrue(host.contains("upcoming = (decision as? SnowballDecision.Land)?.let { hitFor(it.volley, who) }"))
        // The same builder for both, so the thrown hit equals the waiting one and reuses its pictures.
        assertTrue(host.contains("showing = hitFor(volley, who)"))
        assertTrue(overlay.contains("val next = hit ?: upcoming"))
        assertTrue(overlay.contains("remember(next, screen, density, reduceMotion)"))
        // Waking a dimmed tablet must not restart the look and drop what is ready.
        assertTrue(host.contains("LaunchedEffect(pin, inbox, nothingShowing, lifecycleOwner)"))
        assertTrue("only while the app is open", host.contains("repeatOnLifecycle(Lifecycle.State.STARTED)"))
    }

    @Test
    fun theThemedScenesUseTheirPictures() {
        assertTrue(overlay.contains("drawSceneFlight(scene, shape, t, pictures?.scene)"))
        fun scene(file: String) = SourceFiles.mainSource("com/kkc/sheettracker/ui/snowball/$file.kt").readText()
        assertTrue(scene("SceneArt").contains("pictures.drawBall(this, x, y, radius, angle)"))
        assertTrue(scene("SnowSweater").contains("pictures?.yarn"))
        assertTrue(scene("SnowSweater").contains("pictures?.body"))
        assertTrue(scene("SnowWater").contains("pictures?.firs"))
        assertTrue(scene("SnowWater").contains("pictures?.sprigs"))
    }
}
