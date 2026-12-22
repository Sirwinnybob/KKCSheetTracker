package com.kkc.sheettracker.ui.effects

import com.kkc.sheettracker.testutil.SourceFiles
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Source-text checks that the theme effects reach the screen and stay inside their battery rules. */
class ThemeEffectsWiringTest {
    @Test
    fun calculatorBlursTheCompletedThemeInBothNavigationStacks() {
        val main = source("MainActivity.kt")
        assertTrue(main.indexOf("CalculatorRoot {") in 0 until main.indexOf("ThemeEffectsHost("))
        val root = source("navigation/CalculatorRoot.kt")
        assertTrue(root.contains("if (open.value) Modifier.hazeSource(haze)"))
        assertTrue(root.indexOf("Box(source,") in 0 until root.indexOf("CalculatorOverlayHost("))
        assertTrue(root.contains("hazeState = haze"))
        val nav = source("navigation/NavGraph.kt")
        assertEquals(2, nav.lines().count { "val calculatorState = LocalCalculatorState.current" in it })
        assertTrue("CalculatorOverlayHost(" !in nav)
    }

    @Test
    fun snowballsAndTheCalculatorDrawOverTheSnowWhichHoldsStillForAFlight() {
        val main = source("MainActivity.kt")
        val calculator = main.indexOf("CalculatorRoot {")
        val snowballs = main.indexOf("SnowballHost(\n".let { if (it in main) it else "SnowballHost(\r\n" })
        val snow = main.indexOf("ThemeEffectsHost(", startIndex = main.indexOf("setContent"))
        assertTrue(calculator in 0 until snowballs)
        assertTrue("the theme's snow must be inside SnowballHost, so snowballs draw over it", snowballs < snow)
        assertTrue(source("ui/snowball/SnowballHost.kt").contains("LocalThemeEffectsHeld provides flying"))
        assertTrue(source("ui/effects/ThemeEffectsOverlay.kt").contains("if (held || (rainScrolling && effects.isRainOnly))"))
    }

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
    fun silentNightPiecesReportWhereTheyHang() {
        val header = source("ui/components/HeaderGradient.kt")
        assertTrue("icicles beside the landscape strip", header.contains("modifier = modifier.themeEffectsSideHeaderAnchor()"))
        val title = source("ui/components/KKCBrandedTitle.kt")
        assertTrue("guiding star beside the badge", title.contains(".themeEffectsGuidingStarAnchor()"))
        assertTrue("a still star stays when animations are off", title.contains("drawStillGuidingStar("))
        val overlay = source("ui/effects/ThemeEffectsOverlay.kt")
        assertTrue("cards report for caps and stars too", overlay.contains("val collectLedges = allowed && effects.needsLedges"))
        assertTrue(overlay.contains("night.reset()"))
        assertTrue(overlay.contains("drawSnowCaps("))
        assertTrue(overlay.contains("drawSkyStars("))
        assertTrue(overlay.contains("drawIcicles("))
        assertTrue(overlay.contains("drawGuidingStar("))
        assertTrue("both header arts follow dark mode", source("ui/components/SideHeader.kt").contains("tokens.header.backgroundFor(LocalKKCIsDarkTheme.current)"))
        assertTrue(header.contains("tokens.header.backgroundFor(LocalKKCIsDarkTheme.current)"))
    }

    @Test
    fun theShopLocksBothShopThemes() {
        val main = source("MainActivity.kt")
        assertEquals(2, Regex("rawThemeCatalog.withShopThemeAccess\\(purchased\\)").findAll(main).count())
        assertEquals(2, Regex("rememberShopThemePurchases\\(lifecycle, basePath").findAll(main).count())
        assertTrue(source("ui/settings/panes/LookAndFeelPane.kt").contains("shopUnlockHint("))
    }

    @Test
    fun theCpuSpikeMonitorKnowsWhenSnowIsDrawing() {
        assertTrue(source("perf/CpuSpikeMonitor.kt").contains("themeEffectsAnimating = ThemeEffectsSignal.animatedWithin("))
        assertTrue(source("ui/effects/ThemeEffectsOverlay.kt").contains("ThemeEffectsSignal.noteFrame()"))
    }

    @Test
    fun aFinishedSheetTellsTheEffectsOnlyWhenMarkedComplete() {
        val viewer = source("ui/viewer/SheetViewerScreen.kt")
        assertEquals("one hook, on the mark-complete path", 1, Regex("ThemeEffectsEvents\\.sheetCompleted\\(\\)").findAll(viewer).count())
        val hook = viewer.indexOf("ThemeEffectsEvents.sheetCompleted()")
        val mark = viewer.lastIndexOf("progressStore.markSheetComplete(", hook)
        val unmark = viewer.lastIndexOf("progressStore.unmarkSheetComplete(", hook)
        assertTrue("after marking complete, not after un-marking", mark in (unmark + 1) until hook)
        assertTrue(source("ui/effects/ThemeEffectsOverlay.kt").contains("ThemeEffectsEvents.events.collect"))
    }

    @Test
    fun theShakeSensorIsOnlyReadWhileSnowRuns() {
        val overlay = source("ui/effects/ThemeEffectsOverlay.kt")
        assertTrue(overlay.contains("if (shake != null && mode == ThemeEffectsMode.RUNNING) {"))
        assertTrue(overlay.contains("onDispose { sensors?.unregisterListener(listener) }"))
        assertEquals("one place registers the sensor", 1, Regex("(?<!un)registerListener\\(").findAll(overlay).count())
    }

    @Test
    fun tapsAreWatchedNeverTaken() {
        val overlay = source("ui/effects/ThemeEffectsOverlay.kt")
        assertTrue(overlay.contains("awaitPointerEvent(PointerEventPass.Initial)"))
        assertTrue("never consumes a touch", !overlay.contains(".consume()"))
    }

    @Test
    fun theCountdownTagSitsInTheHeaderTitle() {
        assertTrue(source("ui/components/KKCBrandedTitle.kt").contains("ChristmasCountdownTag(Modifier.padding(start = 10.dp))"))
    }

    @Test
    fun framesAreGatedByThePolicy() {
        val overlay = source("ui/effects/ThemeEffectsOverlay.kt")
        assertTrue(overlay.contains("while (ThemeEffectsPolicy.needsFrames(mode, sim.hasMotion))"))
        assertTrue(overlay.contains("ThemeEffectsPolicy.tooSoon(lastFrameNanos, now)"))
        assertTrue("low-end animation switch turns effects off", overlay.contains("!lowEnd.animationsDisabled"))
    }
}
