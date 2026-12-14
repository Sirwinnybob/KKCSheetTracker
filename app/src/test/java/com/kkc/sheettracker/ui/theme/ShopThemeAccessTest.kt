package com.kkc.sheettracker.ui.theme

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ShopThemeAccessTest {
    @get:Rule val temp = TemporaryFolder()

    private val both = setOf(OREGON_RAIN_THEME_ID, SILENT_NIGHT_THEME_ID)

    @Test
    fun `ownership follows the selected employee PIN and the synced purchases`() {
        val base = temp.root
        val timeCards = File(base, ".time_cards").apply { mkdir() }
        File(timeCards, "employees.json").writeText(
            """[{"id":"111","name":"Example, Avery"},{"id":"222","name":"Bailey Example"},
                {"id":"333","name":"Inactive Example","timeclockInactive":true},
                {"id":"444","name":"Casey Example"}]"""
        )
        fun profile(pin: String, json: String) {
            val folder = File(timeCards, pin).apply { mkdirs() }
            File(folder, "profile.json").writeText(json)
        }
        profile("111", """{"accentColor":"oregonrain","inventory":["unrelated"]}""")
        profile("222", """{"inventory":["accent_oregonrain"]}""")
        profile("333", """{"inventory":["accent_oregonrain","accent_silentnight"]}""")
        profile("444", """{"inventory":["accent_silentnight", 7, {"x":1}]}""")

        assertEquals(emptySet<String>(), ownedShopThemes(base, "Avery Example"))
        assertEquals(setOf(OREGON_RAIN_THEME_ID), ownedShopThemes(base, "bailey example"))
        assertEquals(setOf(OREGON_RAIN_THEME_ID), ownedShopThemes(base, "222"))
        assertEquals(setOf(SILENT_NIGHT_THEME_ID), ownedShopThemes(base, "Casey Example"))
        assertEquals(emptySet<String>(), ownedShopThemes(base, "Inactive Example"))
        assertEquals(emptySet<String>(), ownedShopThemes(base, ""))
        assertEquals(emptySet<String>(), ownedShopThemes(base, "Unknown"))

        profile("111", """{"inventory":["accent_silentnight","accent_oregonrain"]}""")
        assertEquals(both, ownedShopThemes(base, "Avery Example"))
        profile("111", "{")
        assertEquals(emptySet<String>(), ownedShopThemes(base, "Avery Example"))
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

        val locked = raw.withShopThemeAccess(owned = emptySet())
        assertEquals(fleet, locked.activeTheme)
        assertEquals(rain.id, locked.overrideThemeId)
        assertTrue(rain in locked.themes)
        assertEquals(both, locked.lockedThemeIds)
        assertEquals(raw, raw.withShopThemeAccess(both))
        assertEquals(rain, raw.withShopThemeAccess(setOf(OREGON_RAIN_THEME_ID)).activeTheme)
        assertEquals(setOf(SILENT_NIGHT_THEME_ID), raw.withShopThemeAccess(setOf(OREGON_RAIN_THEME_ID)).lockedThemeIds)

        val restrictedFleet = raw.copy(syncedDefaultThemeId = rain.id, overrideThemeId = null)
        assertEquals(builtIn.activeTheme, restrictedFleet.withShopThemeAccess(emptySet()).activeTheme)
        assertEquals(rain, restrictedFleet.withShopThemeAccess(setOf(OREGON_RAIN_THEME_ID)).activeTheme)
        assertEquals(fleet, raw.copy(activeTheme = fleet, overrideThemeId = fleet.id).withShopThemeAccess(emptySet()).activeTheme)
    }

    @Test
    fun `silent night locks on its own purchase, not Oregon Rain's`() {
        val builtIn = KKCThemeRepository.builtInCatalog()
        val fleet = builtIn.activeTheme.copy(id = "fleet")
        val night = builtIn.activeTheme.copy(id = SILENT_NIGHT_THEME_ID, name = "Silent Night")
        val raw = builtIn.copy(
            themes = builtIn.themes + listOf(fleet, night),
            activeTheme = night,
            syncedDefaultThemeId = fleet.id,
            overrideThemeId = night.id
        )
        assertEquals(fleet, raw.withShopThemeAccess(setOf(OREGON_RAIN_THEME_ID)).activeTheme)
        assertEquals(night, raw.withShopThemeAccess(setOf(SILENT_NIGHT_THEME_ID)).activeTheme)
        assertEquals("accent_silentnight", SHOP_THEME_ITEMS[SILENT_NIGHT_THEME_ID])
        assertEquals("accent_oregonrain", SHOP_THEME_ITEMS[OREGON_RAIN_THEME_ID])
        assertEquals(both, CLEAN_GLASS_THEME_IDS)
    }

    @Test
    fun `the unlock hint names each locked theme`() {
        assertNull(shopUnlockHint(emptyList()))
        assertEquals("Buy Oregon Rain in the Hours Tracker Shop to unlock it here.", shopUnlockHint(listOf("Oregon Rain")))
        assertEquals(
            "Buy Oregon Rain and Silent Night in the Hours Tracker Shop to unlock them here.",
            shopUnlockHint(listOf("Oregon Rain", "Silent Night"))
        )
    }
}
