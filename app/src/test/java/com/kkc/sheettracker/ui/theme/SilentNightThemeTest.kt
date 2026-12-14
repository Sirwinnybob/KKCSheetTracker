package com.kkc.sheettracker.ui.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/** Silent Night (night-sky glass, snow caps, icicles, stars, guiding star) loads like a tablet loads it. */
class SilentNightThemeTest {

    @get:Rule
    val temp = TemporaryFolder()

    private fun generatedThemesDir(): File {
        var dir = File(System.getProperty("user.dir") ?: ".").absoluteFile
        repeat(6) {
            val candidate = File(dir, "themes/generated")
            if (File(candidate, "silent-night.json").exists()) return candidate
            dir = dir.parentFile ?: return@repeat
        }
        error("Unable to locate themes/generated from ${System.getProperty("user.dir")}")
    }

    private val prefs = object : KKCThemePreferenceStore {
        override var followSyncedDefault: Boolean = true
        override var overrideThemeId: String? = null
    }

    private fun themesFolder(baseDir: File) = File(baseDir, ".metadata/themes").apply { mkdirs() }

    private fun theme(effects: String, header: String = "") = """
        {
          "id": "night-test",
          "light": { "primary": "#24376E", "background": "#F2F5FB", "surface": "#FFFFFF" },
          "dark": { "primary": "#E8C873", "background": "#0A1230", "surface": "#16234D" },
          "effects": $effects
          $header
        }
    """

    private fun load(json: String): Pair<KKCThemeCatalog, KKCThemeTokens> {
        val baseDir = temp.newFolder()
        File(themesFolder(baseDir), "t.json").writeText(json)
        val catalog = KKCThemeRepository(baseDir, prefs).loadCatalog()
        return catalog to catalog.themes.first { it.id == "night-test" }.tokens
    }

    @Test
    fun theShippedThemeLoadsWithItsArtAndEveryEffect() {
        val source = generatedThemesDir()
        val baseDir = temp.newFolder("Ready Jobs")
        val themeDir = themesFolder(baseDir)
        File(source, "silent-night.json").copyTo(File(themeDir, "silent-night.json"))
        File(source, "silent-night").copyRecursively(File(themeDir, "silent-night"))

        val catalog = KKCThemeRepository(baseDir, prefs).loadCatalog()
        assertTrue("no load problems: ${catalog.loadMessages} ${catalog.invalidThemes}", catalog.loadMessages.isEmpty() && catalog.invalidThemes.isEmpty())
        val theme = catalog.themes.first { it.id == SILENT_NIGHT_THEME_ID }
        assertEquals("Silent Night", theme.name)
        assertEquals("custom", theme.category)
        val tokens = theme.tokens
        assertFalse(tokens.boldMode)
        assertEquals("SILENT NIGHT", tokens.header.badgeText)
        assertTrue(File(tokens.header.backgroundFor(dark = true)!!).name.endsWith("header-dark.svg"))
        assertTrue(File(tokens.header.backgroundFor(dark = false)!!).name.endsWith("header-light.svg"))
        val glass = tokens.surface.glass!!
        assertTrue(File(glass.backdropPath(darkTheme = true)!!).isFile)
        assertTrue(File(glass.backdropPath(darkTheme = false)!!).name.endsWith("backdrop-light.svg"))

        val e = tokens.effects
        assertNotNull(e.snow)
        assertEquals(KKCSnowCapsEffect(maxDp = 7f, fillSec = 60f), e.snowCaps)
        assertEquals(KKCIciclesEffect(lengthDp = 14f), e.icicles)
        assertEquals(70, e.stars!!.count)
        assertFalse("stars only on the dark sky", e.stars!!.showInLight)
        assertEquals(KKCGuidingStarEffect(), e.guidingStar)
        assertEquals(KKCCountdownStyle.NIGHTS, e.countdown!!.style)
        assertNotNull(e.sleigh)
        assertNotNull(e.finishBurst)
        assertNotNull(e.shakeFlurry)
        assertNull("no string lights", e.stringLights)
        assertNull("no tap-a-light without lights", e.tapLights)
        assertNull(e.rain)
        assertTrue("cards report where they are for the caps and stars", e.needsLedges)
    }

    @Test
    fun emptyObjectsTurnTheNewEffectsOnWithDefaults() {
        val (catalog, tokens) = load(theme("""{ "snowCaps": {}, "icicles": {}, "stars": {}, "guidingStar": {}, "countdown": {} }"""))
        assertTrue(catalog.loadMessages.isEmpty())
        val e = tokens.effects
        assertEquals(KKCSnowCapsEffect(), e.snowCaps)
        assertEquals(KKCIciclesEffect(), e.icicles)
        assertEquals(KKCSkyStarsEffect(), e.stars)
        assertEquals(KKCGuidingStarEffect(), e.guidingStar)
        assertEquals(KKCCountdownStyle.SLEEPS, e.countdown!!.style)
        assertFalse(e.isEmpty)
    }

    @Test
    fun eachNewEffectAloneCountsAsAnimated() {
        assertFalse(KKCThemeEffects(icicles = KKCIciclesEffect()).isEmpty)
        assertFalse(KKCThemeEffects(guidingStar = KKCGuidingStarEffect()).isEmpty)
        assertFalse(KKCThemeEffects(stars = KKCSkyStarsEffect()).isEmpty)
        assertFalse(KKCThemeEffects(snowCaps = KKCSnowCapsEffect()).isEmpty)
        assertTrue(KKCThemeEffects(countdown = KKCCountdownEffect()).isEmpty)
        assertFalse(KKCThemeEffects(icicles = KKCIciclesEffect(), guidingStar = KKCGuidingStarEffect()).needsLedges)
        assertTrue(KKCThemeEffects(rain = KKCRainEffect()).needsLedges)
        assertTrue(KKCThemeEffects(snowCaps = KKCSnowCapsEffect()).needsLedges)
        assertTrue(KKCThemeEffects(stars = KKCSkyStarsEffect()).needsLedges)
        assertFalse(KKCThemeEffects(snow = KKCSnowEffect()).needsLedges)
    }

    @Test
    fun numbersAreClampedAndBadValuesFallBack() {
        val (_, tokens) = load(
            theme(
                """{ "snowCaps": { "maxDp": 99, "fillSec": 0 }, "icicles": { "lengthDp": 1 },
                    "stars": { "count": 5000, "color": "gold", "showInLight": "yes" },
                    "guidingStar": { "scale": 9, "color": "#FFFFFF" },
                    "countdown": { "style": "NIGHTS", "fromDay": 40 } }"""
            )
        )
        val e = tokens.effects
        assertEquals(KKCSnowCapsEffect(maxDp = 14f, fillSec = 5f), e.snowCaps)
        assertEquals(KKCIciclesEffect(lengthDp = 4f), e.icicles)
        assertEquals(KKCSkyStarsEffect(count = 150), e.stars)
        assertEquals(2f, e.guidingStar!!.scale)
        assertEquals(androidx.compose.ui.graphics.Color.White, e.guidingStar!!.color)
        assertEquals(KKCCountdownEffect(fromDay = 24, style = KKCCountdownStyle.NIGHTS), e.countdown)
        val (_, odd) = load(theme("""{ "countdown": { "style": "weeks" }, "icicles": { "lengthDp": 50 } }"""))
        assertEquals(KKCCountdownStyle.SLEEPS, odd.effects.countdown!!.style)
        assertEquals(30f, odd.effects.icicles!!.lengthDp)
    }

    @Test
    fun darkHeaderArtIsOptionalAndCheckedLikeTheLightOne() {
        val baseDir = temp.newFolder()
        val dir = themesFolder(baseDir)
        File(dir, "sky.svg").writeText("<svg/>")
        File(temp.root, "outside.svg").writeText("<svg/>")
        File(dir, "a.json").writeText(theme("{}", """, "header": { "background": "sky.svg" }"""))
        val tokens = KKCThemeRepository(baseDir, prefs).loadCatalog().themes.first { it.id == "night-test" }.tokens
        assertNull(tokens.header.backgroundDarkPath)
        assertEquals(tokens.header.backgroundPath, tokens.header.backgroundFor(dark = true))

        File(dir, "a.json").writeText(theme("{}", """, "header": { "background": "sky.svg", "backgroundDark": "../../outside.svg" }"""))
        val catalog = KKCThemeRepository(baseDir, prefs).loadCatalog()
        val bad = catalog.themes.first { it.id == "night-test" }.tokens
        assertNull(bad.header.backgroundDarkPath)
        assertEquals(bad.header.backgroundPath, bad.header.backgroundFor(dark = true))
        assertEquals(1, catalog.loadMessages.count { it.startsWith("Header background") })
    }
}
