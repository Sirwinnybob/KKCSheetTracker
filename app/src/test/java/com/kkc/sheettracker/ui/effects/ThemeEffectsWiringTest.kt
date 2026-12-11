package com.kkc.sheettracker.ui.effects

import com.kkc.sheettracker.testutil.SourceFiles
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Source-text checks that the theme effects reach the screen and stay inside their battery rules. */
class ThemeEffectsWiringTest {

    private fun source(path: String) = SourceFiles.mainSource("com/kkc/sheettracker/$path").readText()

    @Test
    fun theOverlayWrapsTheAppAndHonorsTheSettingsSwitch() {
        val main = source("MainActivity.kt")
        assertTrue(main.contains("ThemeEffectsHost("))
        assertTrue(main.contains("effects = themeCatalog.activeTheme.tokens.effects"))
        assertTrue(main.contains("userEnabled = flagsSnapshot.themeEffectsEnabled"))
        assertTrue("idle stop uses the same clock as dimming", main.contains("msSinceInteraction = idleActivityTracker::msSinceInteraction"))
    }

    @Test
    fun theHeaderAndNavBarReportWhereLightsHangAndSnowPiles() {
        assertTrue(source("ui/components/HeaderGradient.kt").contains("Box(modifier = modifier.themeEffectsHeaderAnchor())"))
        assertTrue(source("ui/components/AppScaffold.kt").contains(".themeEffectsNavBarAnchor(currentDestination)"))
        val nav = source("navigation/NavGraph.kt")
        assertEquals(
            "both nav stacks drop the pile while the viewer hides the bar",
            2,
            Regex("LocalThemeEffectsAnchors provides effectsAnchors").findAll(nav).count()
        )
    }

    @Test
    fun theCpuSpikeMonitorKnowsWhenSnowIsDrawing() {
        assertTrue(source("perf/CpuSpikeMonitor.kt").contains("themeEffectsAnimating = ThemeEffectsSignal.animatedWithin("))
        assertTrue(source("ui/effects/ThemeEffectsOverlay.kt").contains("ThemeEffectsSignal.noteFrame()"))
    }

    @Test
    fun framesAreGatedByThePolicy() {
        val overlay = source("ui/effects/ThemeEffectsOverlay.kt")
        assertTrue(overlay.contains("while (ThemeEffectsPolicy.needsFrames(mode, sim.hasMotion))"))
        assertTrue(overlay.contains("ThemeEffectsPolicy.tooSoon(lastFrameNanos, now)"))
        assertTrue("low-end animation switch turns effects off", overlay.contains("!lowEnd.animationsDisabled"))
    }
}
