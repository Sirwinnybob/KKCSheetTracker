package com.kkc.sheettracker.ui.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/** The shipped Christmas themes in themes/generated load the way a tablet loads them from sync. */
class ChristmasThemesTest {

    @get:Rule
    val temp = TemporaryFolder()

    private val themeIds = mapOf(
        "christmas-classic" to "MERRY CHRISTMAS",
        "white-christmas" to "WHITE CHRISTMAS",
        "candy-cane" to "HO HO HO",
    )

    private fun generatedThemesDir(): File {
        var dir = File(System.getProperty("user.dir") ?: ".").absoluteFile
        repeat(6) {
            val candidate = File(dir, "themes/generated")
            if (File(candidate, "christmas-classic.json").exists()) return candidate
            dir = dir.parentFile ?: return@repeat
        }
        error("Unable to locate themes/generated from ${System.getProperty("user.dir")}")
    }

    /** Copies the themes and their header art into a fake Ready Jobs folder, as deployment does. */
    private fun loadCatalog(): KKCThemeCatalog {
        val source = generatedThemesDir()
        val baseDir = temp.newFolder("Ready Jobs")
        val themeDir = File(baseDir, ".metadata/themes").apply { mkdirs() }
        themeIds.keys.forEach { id -> File(source, "$id.json").copyTo(File(themeDir, "$id.json")) }
        File(source, "christmas").copyRecursively(File(themeDir, "christmas"))
        return KKCThemeRepository(baseDir, object : KKCThemePreferenceStore {
            override var followSyncedDefault: Boolean = true
            override var overrideThemeId: String? = null
        }).loadCatalog()
    }

    @Test
    fun allThreeLoadAsBoldPickerThemesWithTheirArtAndEffects() {
        val catalog = loadCatalog()
        assertTrue("no load problems: ${catalog.loadMessages} ${catalog.invalidThemes}", catalog.loadMessages.isEmpty() && catalog.invalidThemes.isEmpty())
        themeIds.forEach { (id, badge) ->
            val theme = catalog.themes.firstOrNull { it.id == id }
            assertNotNull("$id loaded", theme)
            theme!!
            assertEquals("$id shows as a swatch in the picker", "custom", theme.category)
            assertTrue(theme.tokens.boldMode)
            assertEquals(badge, theme.tokens.header.badgeText)
            assertNotNull("$id header art resolved", theme.tokens.header.backgroundPath)
            assertTrue(File(theme.tokens.header.backgroundPath!!).isFile)
            assertNotNull("$id snows", theme.tokens.effects.snow)
            assertTrue(theme.tokens.effects.snow!!.pileOnNavBar)
        }
    }

    @Test
    fun itSaysChristmas() {
        val catalog = loadCatalog()
        themeIds.keys.forEach { id ->
            val tokens = catalog.themes.first { it.id == id }.tokens
            val words = "${tokens.name} ${tokens.header.badgeText}".lowercase()
            assertFalse("$id: Christmas, not holidays", words.contains("holiday"))
        }
    }

    @Test
    fun everyChristmasThemeHasTheExtras() {
        val effects = loadCatalog().themes.filter { it.id in themeIds }.associate { it.id to it.tokens.effects }
        assertEquals(themeIds.keys, effects.keys)
        effects.forEach { (id, e) ->
            assertNotNull("$id: Santa flies by", e.sleigh)
            assertNotNull("$id: counts the sleeps", e.countdown)
            assertNotNull("$id: a finished sheet gets a burst of snow", e.finishBurst)
            assertNotNull("$id: shake for a flurry", e.shakeFlurry)
            assertEquals("$id: lights can be tapped exactly where there are lights", e.stringLights != null, e.tapLights != null)
        }
    }

    @Test
    fun eachThemeHasItsOwnTouch() {
        val effects = loadCatalog().themes.associate { it.id to it.tokens.effects }
        assertNotNull(effects.getValue("christmas-classic").stringLights)
        assertNotNull(effects.getValue("candy-cane").stringLights)
        assertNotNull(effects.getValue("white-christmas").sparkles)
        assertTrue(
            "White Christmas has the heaviest snow",
            effects.getValue("white-christmas").snow!!.amount > effects.getValue("christmas-classic").snow!!.amount
        )
    }
}
