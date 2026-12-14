package com.kkc.sheettracker.ui.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/** Oregon Rain (rain effect + glass cards) loads like a tablet loads it, and the new keys are safe. */
class OregonRainThemeTest {

    @get:Rule
    val temp = TemporaryFolder()

    private fun generatedThemesDir(): File {
        var dir = File(System.getProperty("user.dir") ?: ".").absoluteFile
        repeat(6) {
            val candidate = File(dir, "themes/generated")
            if (File(candidate, "oregon-rain.json").exists()) return candidate
            dir = dir.parentFile ?: return@repeat
        }
        error("Unable to locate themes/generated from ${System.getProperty("user.dir")}")
    }

    private val prefs = object : KKCThemePreferenceStore {
        override var followSyncedDefault: Boolean = true
        override var overrideThemeId: String? = null
    }

    private fun themesFolder(baseDir: File) = File(baseDir, ".metadata/themes").apply { mkdirs() }

    private fun theme(extra: String) = """
        {
          "id": "glass-test",
          "light": { "primary": "#4C7A62", "background": "#EDF1F2", "surface": "#FFFFFF" },
          "dark": { "primary": "#8DB59C", "background": "#121719", "surface": "#20292D" }
          $extra
        }
    """

    @Test
    fun theShippedThemeLoadsWithGlassBackdropsHeaderArtAndRain() {
        val source = generatedThemesDir()
        val baseDir = temp.newFolder("Ready Jobs")
        val themeDir = themesFolder(baseDir)
        File(source, "oregon-rain.json").copyTo(File(themeDir, "oregon-rain.json"))
        File(source, "oregon-rain").copyRecursively(File(themeDir, "oregon-rain"))

        val catalog = KKCThemeRepository(baseDir, prefs).loadCatalog()
        assertTrue("no load problems: ${catalog.loadMessages} ${catalog.invalidThemes}", catalog.loadMessages.isEmpty() && catalog.invalidThemes.isEmpty())
        val tokens = catalog.themes.first { it.id == "oregon-rain" }.tokens
        assertEquals("OREGON RAIN", tokens.header.badgeText)
        assertTrue(File(tokens.header.backgroundPath!!).isFile)
        val glass = tokens.surface.glass
        assertNotNull("glass cards on", glass)
        assertTrue(File(glass!!.backdropPath(darkTheme = true)!!).name.endsWith("dark.svg"))
        assertTrue(File(glass.backdropPath(darkTheme = false)!!).name.endsWith("light.svg"))
        assertEquals(KKCRainEffect(amount = 0.72f, wind = 0.12f), tokens.effects.rain)
        assertNull("no snow in the rain", tokens.effects.snow)
        assertTrue(!tokens.effects.isEmpty)
    }

    @Test
    fun noGlassUnlessTheThemeAsks() {
        val baseDir = temp.newFolder("Ready Jobs")
        File(themesFolder(baseDir), "plain.json").writeText(theme(""))
        val tokens = KKCThemeRepository(baseDir, prefs).loadCatalog().themes.first { it.id == "glass-test" }.tokens
        assertNull(tokens.surface.glass)
        assertNull(BuiltInKKCThemeTokens.surface.glass)
        assertNull(tokens.effects.rain)
    }

    @Test
    fun anEmptyGlassObjectTurnsGlassOnWithDefaultsAndBlursThePlainBackground() {
        val baseDir = temp.newFolder("Ready Jobs")
        File(themesFolder(baseDir), "glass.json").writeText(theme(""","surface": { "glass": {} }, "effects": { "rain": {} }"""))
        val catalog = KKCThemeRepository(baseDir, prefs).loadCatalog()
        val tokens = catalog.themes.first { it.id == "glass-test" }.tokens
        assertEquals(KKCThemeGlassTokens(), tokens.surface.glass)
        assertNull(tokens.surface.glass!!.backdropPath(true))
        assertEquals(KKCRainEffect(), tokens.effects.rain)
        assertTrue(catalog.loadMessages.isEmpty())
    }

    @Test
    fun glassAndRainNumbersAreClamped() {
        val baseDir = temp.newFolder("Ready Jobs")
        File(themesFolder(baseDir), "wild.json").writeText(
            theme(""","surface": { "glass": { "tintAlpha": 3, "blurDp": 500, "backdropAlpha": -1, "sheen": false } },
                "effects": { "rain": { "amount": 9, "wind": -4 } }""")
        )
        val tokens = KKCThemeRepository(baseDir, prefs).loadCatalog().themes.first { it.id == "glass-test" }.tokens
        val glass = tokens.surface.glass!!
        assertEquals(1f, glass.tintAlpha)
        assertEquals(40f, glass.blurDp)
        assertEquals(0f, glass.backdropAlpha)
        assertEquals(false, glass.sheen)
        assertEquals(KKCRainEffect(amount = 1f, wind = -0.5f), tokens.effects.rain)
    }

    @Test
    fun aBadBackdropIsReportedAndLeftOutWithoutFailingTheTheme() {
        val baseDir = temp.newFolder("Ready Jobs")
        val themeDir = themesFolder(baseDir)
        File(temp.root, "outside.svg").writeText("<svg/>")
        File(themeDir, "pic.png").writeText("not really")
        File(themeDir, "bad.json").writeText(
            theme(""","surface": { "glass": { "backdropDark": "../../outside.svg", "backdropLight": "pic.png" } }""")
        )
        val catalog = KKCThemeRepository(baseDir, prefs).loadCatalog()
        val glass = catalog.themes.first { it.id == "glass-test" }.tokens.surface.glass!!
        assertNull(glass.backdropDarkPath)
        assertNull(glass.backdropLightPath)
        assertEquals(2, catalog.loadMessages.count { it.startsWith("Glass backdrop") })
    }

    @Test
    fun oneBackdropServesBothModes() {
        val glass = KKCThemeGlassTokens(backdropDarkPath = "/x/dark.svg")
        assertEquals("/x/dark.svg", glass.backdropPath(darkTheme = false))
        assertEquals("/x/dark.svg", glass.backdropPath(darkTheme = true))
    }
}
