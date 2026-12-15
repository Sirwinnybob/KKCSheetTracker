package com.kkc.sheettracker.data.snowball

import com.google.gson.Gson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SnowballIconCodeTest {
    @Test
    fun encodeDecodeRoundTrips() {
        val seahawks = SnowballIconCode(SnowballIconCode.FOOTBALL, 0xFF002244L, 0xFF69BE28L, dark = false)
        assertEquals("football|FF002244|FF69BE28|l", seahawks.encode())
        assertEquals(seahawks, SnowballIconCode.decode(seahawks.encode()))
        val twilight = SnowballIconCode(SnowballIconCode.TWILIGHT, 0xFF3F51B5L, dark = true)
        assertEquals(twilight, SnowballIconCode.decode(twilight.encode()))
        for (style in SnowballIconCode.STYLES) {
            val c = SnowballIconCode(style, 0xFF123456L, 0xFF654321L, dark = true)
            assertEquals(c, SnowballIconCode.decode(c.encode()))
        }
    }

    @Test
    fun missingBrokenOrNewerLooksAreTheClassicBall() {
        assertEquals(SnowballIconCode.Classic, SnowballIconCode.decode(null))
        assertEquals(SnowballIconCode.Classic, SnowballIconCode.decode(""))
        assertEquals(SnowballIconCode.Classic, SnowballIconCode.decode("   "))
        assertEquals(SnowballIconCode.Classic, SnowballIconCode.decode("disco_ball|FF000000|FF000000|d"))
        // Bad colours fall back, the style still counts.
        val partial = SnowballIconCode.decode("sunrise|nothex")
        assertEquals(SnowballIconCode.SUNRISE, partial.style)
        assertEquals(SnowballIconCode.DEFAULT_ACCENT, partial.color)
        assertFalse(partial.dark)
        // Six-digit colours get full alpha.
        assertEquals(0xFF00897BL, SnowballIconCode.decode("ocean|#00897B").color)
    }

    @Test
    fun everyHoursTrackerThemeHasItsLook() {
        val a = 0xFF336699L
        val expected = mapOf(
            null to SnowballIconCode.CLASSIC,
            "" to SnowballIconCode.CLASSIC,
            "orange" to SnowballIconCode.SUNRISE,
            "sunset" to SnowballIconCode.SUNSET,
            "purple" to SnowballIconCode.TWILIGHT,
            "midnight" to SnowballIconCode.TWILIGHT,
            "teal" to SnowballIconCode.OCEAN,
            "ocean" to SnowballIconCode.OCEAN,
            "gold" to SnowballIconCode.DAYBREAK,
            "red" to SnowballIconCode.RED,
            "hacker" to SnowballIconCode.HACKER,
            "lcars" to SnowballIconCode.LCARS,
            "starwars" to SnowballIconCode.HOLOGRAM,
            "retro" to SnowballIconCode.RETRO,
            "silentnight" to SnowballIconCode.SILENT_NIGHT,
            "sweater" to SnowballIconCode.SWEATER,
            "oregonrain" to SnowballIconCode.OREGON_RAIN,
            "some-future-theme" to SnowballIconCode.CLASSIC
        )
        expected.forEach { (key, style) -> assertEquals("theme $key", style, SnowballIconCode.forHoursTracker(key, false, a).style) }
        // The plain look carries the app accent (KKC's colours when KKC launched Hours Tracker).
        assertEquals(a, SnowballIconCode.forHoursTracker(null, true, a).color)
        assertTrue(SnowballIconCode.forHoursTracker("midnight", true, a).dark)
        assertFalse(SnowballIconCode.forHoursTracker("purple", false, a).dark)
        assertTrue(SnowballIconCode.forHoursTracker("hacker", false, a).dark)
    }

    @Test
    fun kkcThemesPickTheirLook() {
        val p = 0xFF1E5FAFL
        assertEquals(SnowballIconCode.CLASSIC, SnowballIconCode.forKkc("kkc-default", "builtin", p, null, false).style)
        assertEquals(SnowballIconCode.HOLLY, SnowballIconCode.forKkc("christmas-classic", "seasonal", p, null, false).style)
        assertEquals(SnowballIconCode.PEPPERMINT, SnowballIconCode.forKkc("candy-cane", "seasonal", p, null, false).style)
        assertEquals(SnowballIconCode.WHITE_CHRISTMAS, SnowballIconCode.forKkc("white-christmas", "seasonal", p, null, false).style)
        assertEquals(SnowballIconCode.SILENT_NIGHT, SnowballIconCode.forKkc("silent-night", "seasonal", p, null, false).style)
        assertEquals(SnowballIconCode.OREGON_RAIN, SnowballIconCode.forKkc("oregon-rain", "custom", p, null, false).style)
        val custom = SnowballIconCode.forKkc("shop-green", "custom", 0xFF2E7D32L, null, true)
        assertEquals(SnowballIconCode.CLASSIC, custom.style)
        assertEquals(0xFF2E7D32L, custom.color)
        // NFL themes wear the team's colours; a team with no secondary gets white stripes.
        val hawks = SnowballIconCode.forKkc("nfl-seahawks", "nfl", 0xFF002244L, 0xFF69BE28L, false)
        assertEquals(SnowballIconCode.FOOTBALL, hawks.style)
        assertEquals(0xFF002244L, hawks.color)
        assertEquals(0xFF69BE28L, hawks.color2)
        assertEquals(0xFFFFFFFFL, SnowballIconCode.forKkc("nfl-x", "NFL", 0xFF000000L, null, false).color2)
    }

    @Test
    fun aVolleyShowsEachThrowersLookOnceAtMostThree() {
        val sunrise = SnowballIconCode(SnowballIconCode.SUNRISE).encode()
        val retro = SnowballIconCode(SnowballIconCode.RETRO).encode()
        val hawks = SnowballIconCode(SnowballIconCode.FOOTBALL, 0xFF002244L, 0xFF69BE28L).encode()
        val red = SnowballIconCode(SnowballIconCode.RED).encode()
        assertEquals(listOf(SnowballIconCode.Classic), SnowballIconCode.forVolley(emptyList()))
        assertEquals(listOf(SnowballIconCode.Classic), SnowballIconCode.forVolley(listOf("", "")))
        assertEquals(
            listOf(SnowballIconCode.SUNRISE, SnowballIconCode.RETRO, SnowballIconCode.FOOTBALL),
            SnowballIconCode.forVolley(listOf(sunrise, sunrise, retro, hawks, red)).map { it.style }
        )
    }

    @Test
    fun snowballFilesCarryTheLookAndOldFilesStillRead() {
        val gson = Gson()
        val old = gson.fromJson("""{"id":"a","fromPin":"1","fromName":"Tye","thrownAt":"2026-12-14T17:00:00Z","seed":3}""", Snowball::class.java)
        assertEquals("", old.icon)
        assertEquals(SnowballIconCode.Classic, SnowballIconCode.decode(old.icon))
        val look = SnowballIconCode(SnowballIconCode.SWEATER, 0xFFC62828L)
        val thrown = Snowball("b", "1", "Tye", "2026-12-14T17:00:00Z", 4, look.encode())
        val back = gson.fromJson(gson.toJson(thrown), Snowball::class.java)
        assertEquals(look, SnowballIconCode.decode(back.icon))
    }
}
