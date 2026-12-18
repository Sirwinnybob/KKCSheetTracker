package com.kkc.sheettracker.ui.components

import com.kkc.sheettracker.testutil.SourceFiles
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Source-text checks that a glass theme reaches the cards and a rain theme reaches the overlay. */
class KKCGlassWiringTest {

    private fun source(path: String) = SourceFiles.mainSource("com/kkc/sheettracker/$path").readText()

    @Test
    fun everyCardDepthIsGlassAndARainLedge() {
        val depth = source("ui/components/CardDepth.kt")
        assertTrue(depth.contains(".themeEffectsLedge(shape).clip(shape).kkcGlass(shape)"))
    }

    @Test
    fun bothNavStacksDrawTheBackdropUnderTheScreensAndProvideTheGlass() {
        val nav = source("navigation/NavGraph.kt")
        assertEquals(2, Regex("if \\(kkcGlass != null\\) KKCGlassBackdrop\\(kkcGlass\\)").findAll(nav).count())
        assertEquals(2, Regex("LocalKKCGlass provides kkcGlass").findAll(nav).count())
    }

    @Test
    fun screensLetTheBackdropShowAndCardsLetTheGlassShow() {
        assertTrue(source("ui/components/AppContentScaffold.kt").contains("glassOn && containerColor == MaterialTheme.colorScheme.background"))
        assertTrue(source("ui/jobs/UnifiedJobCard.kt").contains("kkcCardFill()"))
        assertTrue(source("ui/settings/SettingsChrome.kt").contains(".background(kkcCardFill())"))
        assertTrue(source("ui/dashboard/DashboardSurfacePrimitives.kt").contains("activeKKCGlass() != null"))
    }

    @Test
    fun shopGlassThemesKeepBackdropBlurWithoutNoiseOrAnInnerShadow() {
        val glass = source("ui/components/KKCGlass.kt")
        assertTrue(glass.contains("LocalKKCThemeTokens.current.id in CLEAN_GLASS_THEME_IDS"))
        assertTrue(glass.contains("noiseFactor = if (cleanGlass) 0f else HazeBlurDefaults.noiseFactor"))
        assertTrue(glass.contains("blurRadius = tokens.blurDp.dp"))
        val blur = source("ui/components/FrostedBlur.kt")
        assertTrue(blur.contains("hazeBlur(HazeInput.Sources(state), style)"))
        assertTrue(blur.contains("noiseFactor(noiseFactor)"))
        assertTrue(blur.contains("HazeColorEffect.tint(tint)"))
        val statusCard = source("ui/components/StatusBorderedCard.kt")
        assertTrue(statusCard.contains("val overRainGlass = containerColor.alpha < 1f"))
        assertTrue(statusCard.contains("LocalKKCThemeTokens.current.id in CLEAN_GLASS_THEME_IDS && activeKKCGlass() != null"))
        assertTrue(statusCard.contains("elevation = if (shadowsDisabled || overRainGlass)"))
        assertTrue(Regex("key\\(overRainGlass\\) \\{\\s*Card\\(").containsMatchIn(statusCard))
    }

    @Test
    fun dialogsKeepSolidCards() {
        val glass = source("ui/components/KKCGlass.kt")
        assertTrue("glass only in the backdrop's own window", glass.contains("it.hostRoot === root"))
        assertTrue("low-end blur switch turns it off", glass.contains("!LocalLowEndMode.current.blurDisabled"))
    }

    @Test
    fun rainRunsInTheEffectsOverlayAndTheRailCatchesWater() {
        val overlay = source("ui/effects/ThemeEffectsOverlay.kt")
        assertTrue(overlay.contains("anchors.collectLedges = collectLedges"))
        assertTrue("rain moves only while running", overlay.contains("if (rain != null && mode == ThemeEffectsMode.RUNNING)"))
        assertTrue("rain pauses and hides while scrolling", overlay.contains("if (!rainScrolling)") && overlay.contains("if (rain != null && !rainScrolling) drawRain("))
        assertTrue(source("ui/components/LandscapeNavRail.kt").contains(".themeEffectsLedge(shape)"))
    }
}
