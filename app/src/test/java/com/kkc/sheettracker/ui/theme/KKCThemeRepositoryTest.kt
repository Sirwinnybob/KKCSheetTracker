package com.kkc.sheettracker.ui.theme

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class KKCThemeRepositoryTest {

    @get:Rule
    val temp = TemporaryFolder()

    @Test
    fun loadCatalogIncludesValidSyncedThemeAndIgnoresUnknownKeys() {
        val baseDir = temp.newFolder("Ready Jobs")
        writeTheme(
            baseDir = baseDir,
            filename = "shop-blue.json",
            body = validThemeJson(
                id = "kkc-shop-blue",
                extra = ""","unknownFutureKey":{"kept":"ignored"}"""
            )
        )

        val catalog = KKCThemeRepository(baseDir, FakeThemePreferences()).loadCatalog()

        assertTrue(catalog.invalidThemes.isEmpty())
        assertNotNull(catalog.themes.firstOrNull { it.id == KKCThemeRepository.BUILT_IN_THEME_ID })
        val syncedTheme = catalog.themes.firstOrNull { it.id == "kkc-shop-blue" }
        assertNotNull(syncedTheme)
        assertEquals("KKC Shop Blue", syncedTheme?.name)
    }

    @Test
    fun parsedThemeColorsSupportComposeCopyAlpha() {
        val baseDir = temp.newFolder("Ready Jobs")
        writeTheme(baseDir, "shop-blue.json", validThemeJson(id = "kkc-shop-blue"))

        val catalog = KKCThemeRepository(baseDir, FakeThemePreferences()).loadCatalog()
        val surface = catalog.themes.first { it.id == "kkc-shop-blue" }.tokens.light.surface

        assertNotNull(surface.copy(alpha = 0.5f).colorSpace)
    }

    @Test
    fun themeHeaderSvgPathResolvesRelativeToThemeDirectory() {
        val baseDir = temp.newFolder("Ready Jobs")
        val svgFile = writeHeaderSvg(baseDir, "graphics/header-shop.svg")
        writeTheme(
            baseDir = baseDir,
            filename = "shop-blue.json",
            body = validThemeJson(
                id = "kkc-shop-blue",
                header = """
                  ,"header": {
                    "background": "graphics/header-shop.svg",
                    "alpha": 0.24,
                    "contentScale": "fillWidth"
                  }
                """
            )
        )

        val catalog = KKCThemeRepository(baseDir, FakeThemePreferences()).loadCatalog()
        val header = catalog.themes.first { it.id == "kkc-shop-blue" }.tokens.header

        assertEquals(svgFile.absolutePath, header.backgroundPath)
        assertEquals(0.24f, header.alpha)
        assertEquals(KKCThemeHeaderContentScale.FILL_WIDTH, header.contentScale)
    }

    @Test
    fun missingThemeHeaderSvgFallsBackToGradientAndReportsMessage() {
        val baseDir = temp.newFolder("Ready Jobs")
        writeTheme(
            baseDir = baseDir,
            filename = "shop-blue.json",
            body = validThemeJson(
                id = "kkc-shop-blue",
                header = """
                  ,"header": {
                    "background": "graphics/missing.svg",
                    "alpha": 0.24
                  }
                """
            )
        )

        val catalog = KKCThemeRepository(baseDir, FakeThemePreferences()).loadCatalog()
        val theme = catalog.themes.first { it.id == "kkc-shop-blue" }

        assertEquals(null, theme.tokens.header.backgroundPath)
        assertTrue(catalog.loadMessages.any { it.contains("graphics/missing.svg") })
    }

    @Test
    fun loadCatalogRejectsInvalidHexAndKeepsBuiltInFallback() {
        val baseDir = temp.newFolder("Ready Jobs")
        writeTheme(
            baseDir = baseDir,
            filename = "bad.json",
            body = validThemeJson(id = "bad-theme").replace("#1E5FAF", "blue")
        )

        val catalog = KKCThemeRepository(baseDir, FakeThemePreferences()).loadCatalog()

        assertEquals(listOf(KKCThemeRepository.BUILT_IN_THEME_ID), catalog.themes.map { it.id })
        assertEquals(1, catalog.invalidThemes.size)
        assertTrue(catalog.invalidThemes.single().message.contains("light.primary"))
        assertEquals(KKCThemeRepository.BUILT_IN_THEME_ID, catalog.activeTheme.id)
    }

    @Test
    fun syncedDefaultSelectsThemeWhenNoLocalOverrideIsEnabled() {
        val baseDir = temp.newFolder("Ready Jobs")
        writeTheme(baseDir, "shop-blue.json", validThemeJson(id = "kkc-shop-blue"))
        writeActiveTheme(baseDir, "kkc-shop-blue")

        val catalog = KKCThemeRepository(baseDir, FakeThemePreferences()).loadCatalog()

        assertEquals("kkc-shop-blue", catalog.syncedDefaultThemeId)
        assertEquals("kkc-shop-blue", catalog.activeTheme.id)
    }

    @Test
    fun localTabletSelectionBeatsSyncedDefault() {
        val baseDir = temp.newFolder("Ready Jobs")
        writeTheme(baseDir, "shop-blue.json", validThemeJson(id = "kkc-shop-blue"))
        writeTheme(baseDir, "shop-green.json", validThemeJson(id = "kkc-shop-green", name = "KKC Shop Green"))
        writeActiveTheme(baseDir, "kkc-shop-blue")
        val prefs = FakeThemePreferences(
            followSyncedDefaultValue = true,
            overrideThemeIdValue = "kkc-shop-green"
        )

        val catalog = KKCThemeRepository(baseDir, prefs).loadCatalog()

        assertEquals("kkc-shop-blue", catalog.syncedDefaultThemeId)
        assertEquals("kkc-shop-green", catalog.activeTheme.id)
    }

    @Test
    fun noLocalTabletSelectionUsesSyncedDefault() {
        val baseDir = temp.newFolder("Ready Jobs")
        writeTheme(baseDir, "shop-blue.json", validThemeJson(id = "kkc-shop-blue"))
        writeActiveTheme(baseDir, "kkc-shop-blue")
        val prefs = FakeThemePreferences(
            followSyncedDefaultValue = false,
            overrideThemeIdValue = null
        )

        val catalog = KKCThemeRepository(baseDir, prefs).loadCatalog()

        assertEquals("kkc-shop-blue", catalog.activeTheme.id)
    }

    @Test
    fun localTabletSelectionStillWinsForLegacyFollowSyncedPreference() {
        val baseDir = temp.newFolder("Ready Jobs")
        writeTheme(baseDir, "shop-blue.json", validThemeJson(id = "kkc-shop-blue"))
        writeTheme(baseDir, "shop-green.json", validThemeJson(id = "kkc-shop-green", name = "KKC Shop Green"))
        writeActiveTheme(baseDir, "kkc-shop-blue")
        val prefs = FakeThemePreferences(
            followSyncedDefaultValue = true,
            overrideThemeIdValue = "kkc-shop-green"
        )

        val catalog = KKCThemeRepository(baseDir, prefs).loadCatalog()

        assertEquals("kkc-shop-green", catalog.activeTheme.id)
    }

    @Test
    fun builtInThemeCanBePinnedAsLocalOverride() {
        val baseDir = temp.newFolder("Ready Jobs")
        writeTheme(baseDir, "shop-blue.json", validThemeJson(id = "kkc-shop-blue"))
        writeActiveTheme(baseDir, "kkc-shop-blue")
        val prefs = FakeThemePreferences(
            followSyncedDefaultValue = false,
            overrideThemeIdValue = KKCThemeRepository.BUILT_IN_THEME_ID
        )

        val catalog = KKCThemeRepository(baseDir, prefs).loadCatalog()

        assertEquals(KKCThemeRepository.BUILT_IN_THEME_ID, catalog.activeTheme.id)
    }

    @Test
    fun setOverrideThemeIdKeepsBuiltInThemeId() {
        val baseDir = temp.newFolder("Ready Jobs")
        val prefs = FakeThemePreferences()

        KKCThemeRepository(baseDir, prefs).setOverrideThemeId(KKCThemeRepository.BUILT_IN_THEME_ID)

        assertEquals(KKCThemeRepository.BUILT_IN_THEME_ID, prefs.overrideThemeId)
    }

    @Test
    fun missingSyncedDefaultFallsBackToBuiltInTheme() {
        val baseDir = temp.newFolder("Ready Jobs")
        writeTheme(baseDir, "shop-blue.json", validThemeJson(id = "kkc-shop-blue"))
        writeActiveTheme(baseDir, "does-not-exist")

        val catalog = KKCThemeRepository(baseDir, FakeThemePreferences()).loadCatalog()

        assertEquals("does-not-exist", catalog.syncedDefaultThemeId)
        assertEquals(KKCThemeRepository.BUILT_IN_THEME_ID, catalog.activeTheme.id)
        assertFalse(catalog.loadMessages.isEmpty())
    }

    @Test
    fun statusColorsSupportDedicatedBgAndBorderShades() {
        val baseDir = temp.newFolder("Ready Jobs")
        writeTheme(
            baseDir = baseDir,
            filename = "shades.json",
            body = validThemeJson(id = "kkc-shades").replace(
                """"inProgress": "#1565C0"""",
                """"inProgress": "#1565C0", "completeBg": "#102010", "completeBorder": "#204020", """ +
                    """"badBg": "#301010", "skipBg": "#302010", "skipBorder": "#403010", "inProgressBorder": "#0A2A50""""
            )
        )

        val status = KKCThemeRepository(baseDir, FakeThemePreferences()).loadCatalog()
            .themes.first { it.id == "kkc-shades" }.tokens.lightStatus

        assertEquals(Color(0xFF388E3C), status.complete)
        assertEquals(Color(0xFF102010), status.completeBg)
        assertEquals(Color(0xFF204020), status.completeBorder)
        assertEquals(Color(0xFF301010), status.badBg)
        assertEquals(Color(0xFF302010), status.skipBg)
        assertEquals(Color(0xFF403010), status.skipBorder)
        assertEquals(Color(0xFF0A2A50), status.inProgressBorder)
        // Distinct from the base so we know the dedicated keys were actually honored.
        assertNotEquals(status.complete, status.completeBg)
        assertNotEquals(status.completeBg, status.completeBorder)
    }

    @Test
    fun statusBgAndBorderFallBackToBaseKeyWhenNoDedicatedKeyGiven() {
        val baseDir = temp.newFolder("Ready Jobs")
        writeTheme(baseDir, "shop-blue.json", validThemeJson(id = "kkc-shop-blue"))

        val status = KKCThemeRepository(baseDir, FakeThemePreferences()).loadCatalog()
            .themes.first { it.id == "kkc-shop-blue" }.tokens.lightStatus

        // No completeBg key present -> falls back to the base "complete" color.
        assertEquals(status.complete, status.completeBg)
        assertEquals(status.complete, status.completeBorder)
        assertEquals(status.complete, status.completeBgRow)
        assertEquals(status.skip, status.skipBgRow)
    }

    @Test
    fun statusColorsSupportFullParityFields() {
        val baseDir = temp.newFolder("Ready Jobs")
        writeTheme(
            baseDir = baseDir,
            filename = "full-parity.json",
            body = validThemeJson(id = "kkc-full-parity").replace(
                """"status": { "complete": "#388E3C", "bad": "#C62828", "skip": "#E65100", "inProgress": "#1565C0" }""",
                """"status": {
                    "complete": "#388E3C", "bad": "#C62828", "skip": "#E65100", "inProgress": "#1565C0",
                    "notStarted": "#123456", "remakeBg": "#654321", "miscBg": "#ABCDEF",
                    "widthBand": ["#111111", "#222222", "#333333", "#444444", "#555555"],
                    "progressGradientStart": "#33334455", "progressGradientEnd": "#1A334455",
                    "completeBgRow": "#AABBCC", "skipBgRow": "#DDEEFF"
                  }"""
            )
        )

        val status = KKCThemeRepository(baseDir, FakeThemePreferences()).loadCatalog()
            .themes.first { it.id == "kkc-full-parity" }.tokens.lightStatus

        assertEquals(Color(0xFF123456), status.notStarted)
        assertEquals(Color(0xFF654321), status.remakeBg)
        assertEquals(Color(0xFFABCDEF), status.miscBg)
        assertEquals(
            listOf(
                Color(0xFF111111), Color(0xFF222222), Color(0xFF333333),
                Color(0xFF444444), Color(0xFF555555)
            ),
            status.widthBandPalette
        )
        assertEquals(Color(0x33334455), status.progressGradientStart)
        assertEquals(Color(0x1A334455), status.progressGradientEnd)
        assertEquals(Color(0xFFAABBCC), status.completeBgRow)
        assertEquals(Color(0xFFDDEEFF), status.skipBgRow)
    }

    @Test
    fun statusColorsFallBackToBuiltInWhenNewFieldsAreAbsent() {
        val baseDir = temp.newFolder("Ready Jobs")
        writeTheme(baseDir, "shop-blue.json", validThemeJson(id = "kkc-shop-blue"))

        val status = KKCThemeRepository(baseDir, FakeThemePreferences()).loadCatalog()
            .themes.first { it.id == "kkc-shop-blue" }.tokens.lightStatus

        assertEquals(LightStatusColors.notStarted, status.notStarted)
        assertEquals(LightStatusColors.remakeBg, status.remakeBg)
        assertEquals(LightStatusColors.miscBg, status.miscBg)
        assertEquals(LightStatusColors.widthBandPalette, status.widthBandPalette)
        assertEquals(LightStatusColors.progressGradientStart, status.progressGradientStart)
        assertEquals(LightStatusColors.progressGradientEnd, status.progressGradientEnd)
    }

    @Test
    fun themeCategoryDefaultsToCustomWhenAbsent() {
        val baseDir = temp.newFolder("Ready Jobs")
        writeTheme(baseDir, "shop-blue.json", validThemeJson(id = "kkc-shop-blue"))

        val theme = KKCThemeRepository(baseDir, FakeThemePreferences()).loadCatalog()
            .themes.first { it.id == "kkc-shop-blue" }

        assertEquals("custom", theme.category)
    }

    @Test
    fun themeCategoryParsesFromJsonWhenPresent() {
        val baseDir = temp.newFolder("Ready Jobs")
        writeTheme(
            baseDir = baseDir,
            filename = "nfl-chiefs.json",
            body = validThemeJson(id = "nfl-chiefs", name = "Kansas City Chiefs", extra = """, "category": "nfl"""")
        )

        val theme = KKCThemeRepository(baseDir, FakeThemePreferences()).loadCatalog()
            .themes.first { it.id == "nfl-chiefs" }

        assertEquals("nfl", theme.category)
    }

    @Test
    fun builtInThemeCategoryIsCustom() {
        assertEquals("custom", KKCThemeRepository.builtInThemeDefinition().category)
    }

    @Test
    fun headerBadgeFieldsAreNullByDefault() {
        val baseDir = temp.newFolder("Ready Jobs")
        writeTheme(baseDir, "shop-blue.json", validThemeJson(id = "kkc-shop-blue"))

        val header = KKCThemeRepository(baseDir, FakeThemePreferences()).loadCatalog()
            .themes.first { it.id == "kkc-shop-blue" }.tokens.header

        assertEquals(null, header.badgeText)
        assertEquals(null, header.badgeLogoPath)
    }

    @Test
    fun headerBadgeTextParsesFromJson() {
        val baseDir = temp.newFolder("Ready Jobs")
        writeTheme(
            baseDir = baseDir,
            filename = "nfl-chiefs.json",
            body = validThemeJson(
                id = "nfl-chiefs",
                header = """
                  ,"header": { "badgeText": "CHIEFS" }
                """
            )
        )

        val header = KKCThemeRepository(baseDir, FakeThemePreferences()).loadCatalog()
            .themes.first { it.id == "nfl-chiefs" }.tokens.header

        assertEquals("CHIEFS", header.badgeText)
        assertEquals(null, header.badgeLogoPath)
    }

    @Test
    fun headerBadgeLogoPathResolvesRelativeToThemeDirectory() {
        val baseDir = temp.newFolder("Ready Jobs")
        val logoFile = writeHeaderSvg(baseDir, "graphics/chiefs-logo.svg")
        writeTheme(
            baseDir = baseDir,
            filename = "nfl-chiefs.json",
            body = validThemeJson(
                id = "nfl-chiefs",
                header = """
                  ,"header": { "badgeLogoPath": "graphics/chiefs-logo.svg" }
                """
            )
        )

        val header = KKCThemeRepository(baseDir, FakeThemePreferences()).loadCatalog()
            .themes.first { it.id == "nfl-chiefs" }.tokens.header

        assertEquals(logoFile.absolutePath, header.badgeLogoPath)
    }

    @Test
    fun headerBadgeLogoPathRejectsDisallowedExtension() {
        val baseDir = temp.newFolder("Ready Jobs")
        val themeDir = File(baseDir, ".metadata/themes").apply { mkdirs() }
        File(themeDir, "logo.txt").writeText("not an image")
        writeTheme(
            baseDir = baseDir,
            filename = "nfl-chiefs.json",
            body = validThemeJson(
                id = "nfl-chiefs",
                header = """
                  ,"header": { "badgeLogoPath": "logo.txt" }
                """
            )
        )

        val catalog = KKCThemeRepository(baseDir, FakeThemePreferences()).loadCatalog()
        val header = catalog.themes.first { it.id == "nfl-chiefs" }.tokens.header

        assertEquals(null, header.badgeLogoPath)
        assertTrue(catalog.loadMessages.any { it.contains("must be .svg, .png, or .jpg") })
    }

    @Test
    fun headerBadgeLogoPathSiblingPrefixDirectoryIsRejected() {
        val baseDir = temp.newFolder("Ready Jobs")
        val evilDir = File(baseDir, ".metadata/themes-evil").apply { mkdirs() }
        File(evilDir, "logo.png").writeBytes(byteArrayOf(1, 2, 3))
        writeTheme(
            baseDir = baseDir,
            filename = "nfl-chiefs.json",
            body = validThemeJson(
                id = "nfl-chiefs",
                header = """
                  ,"header": { "badgeLogoPath": "../themes-evil/logo.png" }
                """
            )
        )

        val catalog = KKCThemeRepository(baseDir, FakeThemePreferences()).loadCatalog()
        val header = catalog.themes.first { it.id == "nfl-chiefs" }.tokens.header

        assertEquals(null, header.badgeLogoPath)
        assertTrue(catalog.loadMessages.any { it.contains("outside the theme folder") })
    }

    @Test
    fun themeHeaderSvgSiblingPrefixDirectoryIsRejected() {
        val baseDir = temp.newFolder("Ready Jobs")
        // Sibling directory sharing the theme dir's name prefix (".metadata/themes-evil").
        // A raw startsWith containment check would incorrectly accept this.
        val evilDir = File(baseDir, ".metadata/themes-evil").apply { mkdirs() }
        File(evilDir, "header.svg").writeText(
            """<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 1 1"></svg>"""
        )
        writeTheme(
            baseDir = baseDir,
            filename = "shop-blue.json",
            body = validThemeJson(
                id = "kkc-shop-blue",
                header = """
                  ,"header": {
                    "background": "../themes-evil/header.svg",
                    "alpha": 0.24
                  }
                """
            )
        )

        val catalog = KKCThemeRepository(baseDir, FakeThemePreferences()).loadCatalog()
        val theme = catalog.themes.first { it.id == "kkc-shop-blue" }

        assertEquals(null, theme.tokens.header.backgroundPath)
        assertTrue(catalog.loadMessages.any { it.contains("outside the theme folder") })
    }

    @Test
    fun paletteSecondaryIsNullByDefault() {
        val baseDir = temp.newFolder("Ready Jobs")
        writeTheme(baseDir, "shop-blue.json", validThemeJson(id = "kkc-shop-blue"))

        val light = KKCThemeRepository(baseDir, FakeThemePreferences()).loadCatalog()
            .themes.first { it.id == "kkc-shop-blue" }.tokens.light

        assertEquals(null, light.secondary)
    }

    @Test
    fun paletteSecondaryParsesFromJsonWhenPresent() {
        val baseDir = temp.newFolder("Ready Jobs")
        writeTheme(
            baseDir = baseDir,
            filename = "nfl-chiefs.json",
            body = validThemeJson(id = "nfl-chiefs").replace(
                """"light": { "primary": "#1E5FAF", "background": "#EFF4FA", "surface": "#FFFFFF" }""",
                """"light": { "primary": "#E31837", "secondary": "#FFB612", "background": "#EFF4FA", "surface": "#FFFFFF" }"""
            )
        )

        val light = KKCThemeRepository(baseDir, FakeThemePreferences()).loadCatalog()
            .themes.first { it.id == "nfl-chiefs" }.tokens.light

        assertEquals(Color(0xFFFFB612), light.secondary)
    }

    @Test
    fun boldModeDefaultsToFalseWhenAbsent() {
        val baseDir = temp.newFolder("Ready Jobs")
        writeTheme(baseDir, "shop-blue.json", validThemeJson(id = "kkc-shop-blue"))

        val tokens = KKCThemeRepository(baseDir, FakeThemePreferences()).loadCatalog()
            .themes.first { it.id == "kkc-shop-blue" }.tokens

        assertEquals(false, tokens.boldMode)
    }

    @Test
    fun boldModeParsesFromJsonWhenPresent() {
        val baseDir = temp.newFolder("Ready Jobs")
        writeTheme(
            baseDir = baseDir,
            filename = "nfl-chiefs.json",
            body = validThemeJson(id = "nfl-chiefs", extra = """, "boldMode": true""")
        )

        val tokens = KKCThemeRepository(baseDir, FakeThemePreferences()).loadCatalog()
            .themes.first { it.id == "nfl-chiefs" }.tokens

        assertEquals(true, tokens.boldMode)
    }

    @Test
    fun builtInThemeBoldModeIsFalse() {
        assertEquals(false, BuiltInKKCThemeTokens.boldMode)
    }

    @Test
    fun themeWithoutEffectsHasNone() {
        val baseDir = temp.newFolder("Ready Jobs")
        writeTheme(baseDir, "shop-blue.json", validThemeJson(id = "kkc-shop-blue"))

        val tokens = KKCThemeRepository(baseDir, FakeThemePreferences()).loadCatalog()
            .themes.first { it.id == "kkc-shop-blue" }.tokens

        assertTrue(tokens.effects.isEmpty)
        assertTrue(BuiltInKKCThemeTokens.effects.isEmpty)
    }

    @Test
    fun emptyEffectObjectsTurnEffectsOnWithDefaults() {
        val baseDir = temp.newFolder("Ready Jobs")
        writeTheme(
            baseDir, "xmas.json",
            validThemeJson(id = "xmas", extra = ""","effects":{"snow":{},"stringLights":{},"sparkles":{}}""")
        )

        val effects = KKCThemeRepository(baseDir, FakeThemePreferences()).loadCatalog()
            .themes.first { it.id == "xmas" }.tokens.effects

        assertEquals(KKCSnowEffect(), effects.snow)
        assertEquals(KKCStringLightsEffect(), effects.stringLights)
        assertEquals(KKCSparklesEffect(), effects.sparkles)
    }

    @Test
    fun effectSettingsAreReadAndColorsParsed() {
        val baseDir = temp.newFolder("Ready Jobs")
        writeTheme(
            baseDir, "xmas.json",
            validThemeJson(
                id = "xmas",
                extra = """,
                  "effects": {
                    "snow": { "amount": 0.8, "speed": 1.4, "wind": -0.3, "sizeDp": 4, "lightColor": "#8FB0D8",
                              "darkColor": "#F0F8FF", "pileOnNavBar": false, "maxPileDp": 12 },
                    "stringLights": { "colors": ["#C8102E", "#FFFFFF"], "spacingDp": 44, "twinkle": false },
                    "sparkles": { "count": 30, "lightColor": "#5AAEE0", "darkColor": "#8FD0FF" }
                  }"""
            )
        )

        val effects = KKCThemeRepository(baseDir, FakeThemePreferences()).loadCatalog()
            .themes.first { it.id == "xmas" }.tokens.effects

        val snow = effects.snow!!
        assertEquals(0.8f, snow.amount, 0.0001f)
        assertEquals(1.4f, snow.speed, 0.0001f)
        assertEquals(-0.3f, snow.wind, 0.0001f)
        assertEquals(4f, snow.sizeDp, 0.0001f)
        assertEquals(Color(0xFF8FB0D8), snow.lightColor)
        assertEquals(Color(0xFFF0F8FF), snow.darkColor)
        assertFalse(snow.pileOnNavBar)
        assertEquals(12f, snow.maxPileDp, 0.0001f)
        assertEquals(listOf(Color(0xFFC8102E), Color(0xFFFFFFFF)), effects.stringLights!!.colors)
        assertEquals(44f, effects.stringLights!!.spacingDp, 0.0001f)
        assertFalse(effects.stringLights!!.twinkle)
        assertEquals(30, effects.sparkles!!.count)
        assertEquals(Color(0xFF8FD0FF), effects.sparkles!!.darkColor)
    }

    @Test
    fun christmasExtrasAreReadAndClamped() {
        val baseDir = temp.newFolder("Ready Jobs")
        writeTheme(
            baseDir, "xmas.json",
            validThemeJson(
                id = "xmas",
                extra = """,
                  "effects": {
                    "stringLights": {},
                    "sleigh": { "everySec": 5 },
                    "countdown": { "fromDay": 40 },
                    "finishBurst": { "flakes": 5000 },
                    "tapLights": { "sound": false },
                    "shakeFlurry": { "seconds": 60 }
                  }"""
            )
        )
        writeTheme(
            baseDir, "xmas2.json",
            validThemeJson(id = "xmas2", extra = ""","effects":{"sleigh":{},"countdown":{},"finishBurst":{},"tapLights":{},"shakeFlurry":{}}""")
        )

        val catalog = KKCThemeRepository(baseDir, FakeThemePreferences()).loadCatalog()
        val clamped = catalog.themes.first { it.id == "xmas" }.tokens.effects
        assertEquals(KKCThemeEffectLimits.MIN_SLEIGH_EVERY_SEC, clamped.sleigh!!.everySec, 0.0001f)
        assertEquals(24, clamped.countdown!!.fromDay)
        assertEquals(KKCThemeEffectLimits.MAX_BURST_FLAKES, clamped.finishBurst!!.flakes)
        assertFalse(clamped.tapLights!!.sound)
        assertEquals(KKCThemeEffectLimits.MAX_FLURRY_SEC, clamped.shakeFlurry!!.seconds, 0.0001f)

        val defaults = catalog.themes.first { it.id == "xmas2" }.tokens.effects
        assertEquals(KKCSleighEffect(), defaults.sleigh)
        assertEquals(KKCCountdownEffect(), defaults.countdown)
        assertEquals(KKCFinishBurstEffect(), defaults.finishBurst)
        assertEquals(KKCShakeFlurryEffect(), defaults.shakeFlurry)
        assertEquals("tap-a-light needs lights to tap", null, defaults.tapLights)
    }

    @Test
    fun aCountdownAloneStartsNoAnimation() {
        val baseDir = temp.newFolder("Ready Jobs")
        writeTheme(baseDir, "xmas.json", validThemeJson(id = "xmas", extra = ""","effects":{"countdown":{}}"""))

        val effects = KKCThemeRepository(baseDir, FakeThemePreferences()).loadCatalog()
            .themes.first { it.id == "xmas" }.tokens.effects

        assertNotNull(effects.countdown)
        assertTrue("no frame loop or overlay for a static tag", effects.isEmpty)
    }

    @Test
    fun outOfRangeEffectNumbersAreClampedSoATypoCannotSlowEveryTablet() {
        val baseDir = temp.newFolder("Ready Jobs")
        writeTheme(
            baseDir, "xmas.json",
            validThemeJson(
                id = "xmas",
                extra = """,
                  "effects": {
                    "snow": { "amount": 50, "speed": 0, "wind": 9, "sizeDp": 400, "maxPileDp": 300 },
                    "stringLights": { "spacingDp": 1 },
                    "sparkles": { "count": 100000 }
                  }"""
            )
        )

        val effects = KKCThemeRepository(baseDir, FakeThemePreferences()).loadCatalog()
            .themes.first { it.id == "xmas" }.tokens.effects

        val snow = effects.snow!!
        assertEquals(KKCThemeEffectLimits.MAX_SNOW_AMOUNT, snow.amount, 0.0001f)
        assertEquals(KKCThemeEffectLimits.MIN_SNOW_SPEED, snow.speed, 0.0001f)
        assertEquals(1f, snow.wind, 0.0001f)
        assertEquals(KKCThemeEffectLimits.MAX_SNOW_SIZE_DP, snow.sizeDp, 0.0001f)
        assertEquals(KKCThemeEffectLimits.MAX_PILE_DP, snow.maxPileDp, 0.0001f)
        assertEquals(KKCThemeEffectLimits.MIN_LIGHT_SPACING_DP, effects.stringLights!!.spacingDp, 0.0001f)
        assertEquals(KKCThemeEffectLimits.MAX_SPARKLES, effects.sparkles!!.count)
    }

    @Test
    fun malformedEffectsNeverFailTheTheme() {
        val baseDir = temp.newFolder("Ready Jobs")
        writeTheme(
            baseDir, "xmas.json",
            validThemeJson(
                id = "xmas",
                extra = ""","effects":{"snow":true,"stringLights":{"colors":["red",7],"spacingDp":"wide"},"sparkles":[1,2]}"""
            )
        )
        writeTheme(baseDir, "xmas2.json", validThemeJson(id = "xmas2", extra = ""","effects":"lots of snow""""))

        val catalog = KKCThemeRepository(baseDir, FakeThemePreferences()).loadCatalog()
        val effects = catalog.themes.first { it.id == "xmas" }.tokens.effects

        assertEquals("a non-object effect is off", null, effects.snow)
        assertEquals(null, effects.sparkles)
        assertEquals(KKCStringLightsEffect(), effects.stringLights)
        assertTrue(catalog.themes.first { it.id == "xmas2" }.tokens.effects.isEmpty)
    }

    private fun writeTheme(baseDir: File, filename: String, body: String) {
        val themeDir = File(baseDir, ".metadata/themes").apply { mkdirs() }
        File(themeDir, filename).writeText(body)
    }

    private fun writeActiveTheme(baseDir: File, themeId: String) {
        val themeDir = File(baseDir, ".metadata/themes").apply { mkdirs() }
        File(themeDir, "active_theme.json").writeText("""{"themeId":"$themeId"}""")
    }

    private fun writeHeaderSvg(baseDir: File, relativePath: String): File {
        val themeDir = File(baseDir, ".metadata/themes").apply { mkdirs() }
        return File(themeDir, relativePath).apply {
            parentFile?.mkdirs()
            writeText("""<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 800 80"><rect width="800" height="80" fill="#1E5FAF"/></svg>""")
        }
    }

    private fun validThemeJson(
        id: String,
        name: String = "KKC Shop Blue",
        extra: String = "",
        header: String = ""
    ): String {
        return """
            {
              "id": "$id",
              "name": "$name",
              "version": 1,
              "light": { "primary": "#1E5FAF", "background": "#EFF4FA", "surface": "#FFFFFF" },
              "dark": { "primary": "#79B2FF", "background": "#040A14", "surface": "#162438" },
              "status": { "complete": "#388E3C", "bad": "#C62828", "skip": "#E65100", "inProgress": "#1565C0" },
              "surface": { "cardAlpha": 1.0, "headerTintAlpha": 0.10 },
              "frosted": { "backgroundAlpha": 0.72, "blurDp": 14 },
              "shape": { "smallDp": 10, "mediumDp": 18, "largeDp": 24 },
              "spacingScale": 1.0
              $header
              $extra
            }
        """.trimIndent()
    }
}

private class FakeThemePreferences(
    private var followSyncedDefaultValue: Boolean = true,
    private var overrideThemeIdValue: String? = null
) : KKCThemePreferenceStore {
    override var followSyncedDefault: Boolean
        get() = followSyncedDefaultValue
        set(value) { followSyncedDefaultValue = value }

    override var overrideThemeId: String?
        get() = overrideThemeIdValue
        set(value) { overrideThemeIdValue = value }
}
