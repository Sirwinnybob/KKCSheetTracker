package com.kkc.sheettracker.ui.theme

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class OregonRainAccessTest {
    @get:Rule val temp = TemporaryFolder()

    @Test
    fun `ownership follows the selected employee PIN and the synced purchase`() {
        val base = temp.root
        val timeCards = File(base, ".time_cards").apply { mkdir() }
        File(timeCards, "employees.json").writeText(
            """[{"id":"111","name":"Example, Avery"},{"id":"222","name":"Bailey Example"},
                {"id":"333","name":"Inactive Example","timeclockInactive":true}]"""
        )
        fun profile(pin: String, json: String) {
            val folder = File(timeCards, pin).apply { mkdirs() }
            File(folder, "profile.json").writeText(json)
        }
        profile("111", """{"accentColor":"oregonrain","inventory":["unrelated"]}""")
        profile("222", """{"inventory":["accent_oregonrain"]}""")
        profile("333", """{"inventory":["accent_oregonrain"]}""")

        assertFalse(ownsOregonRain(base, "Avery Example"))
        assertTrue(ownsOregonRain(base, "bailey example"))
        assertTrue(ownsOregonRain(base, "222"))
        assertFalse(ownsOregonRain(base, "Inactive Example"))
        assertFalse(ownsOregonRain(base, ""))
        assertFalse(ownsOregonRain(base, "Unknown"))

        profile("111", """{"inventory":["accent_oregonrain"]}""")
        assertTrue(ownsOregonRain(base, "Avery Example"))
        profile("111", "{")
        assertFalse(ownsOregonRain(base, "Avery Example"))
    }

    @Test
    fun `a locked tablet override falls back to the fleet theme and stays selectable after purchase`() {
        val builtIn = KKCThemeRepository.builtInCatalog()
        val fleet = builtIn.activeTheme.copy(id = "fleet")
        val rain = builtIn.activeTheme.copy(id = OREGON_RAIN_THEME_ID, name = "Oregon Rain")
        val raw = builtIn.copy(
            themes = builtIn.themes + listOf(fleet, rain),
            activeTheme = rain,
            syncedDefaultThemeId = fleet.id,
            overrideThemeId = rain.id
        )

        val locked = raw.withOregonRainAccess(purchased = false)
        assertEquals(fleet, locked.activeTheme)
        assertEquals(rain.id, locked.overrideThemeId)
        assertTrue(rain in locked.themes)
        assertTrue(rain.id in locked.lockedThemeIds)
        assertEquals(raw, raw.withOregonRainAccess(purchased = true))

        val restrictedFleet = raw.copy(syncedDefaultThemeId = rain.id, overrideThemeId = null)
        assertEquals(builtIn.activeTheme, restrictedFleet.withOregonRainAccess(false).activeTheme)
        assertEquals(rain, restrictedFleet.withOregonRainAccess(true).activeTheme)
        assertEquals(fleet, raw.copy(activeTheme = fleet, overrideThemeId = fleet.id).withOregonRainAccess(false).activeTheme)
    }
}
