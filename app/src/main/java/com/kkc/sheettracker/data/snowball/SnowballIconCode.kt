package com.kkc.sheettracker.data.snowball

/*
 * Which themed snowball icon to draw, in a form that fits in a snowball file. Kept in step with
 * the other app's copy of this file (Hours Tracker <-> KKCSheetTracker), because a snowball thrown
 * in one app can land in the other.
 *
 * The thrower's app stamps its look into Snowball.icon when it throws, so the person who gets hit
 * sees the thrower's snowball (a Sunrise snowball from a Sunrise user, Seahawks colours from a
 * Seahawks tablet). Encoded as "style|AARRGGBB|AARRGGBB|d" (or "|l" for light), e.g.
 * "football|FF002244|FF69BE28|l". Old snowballs have no icon and draw the classic ball; a style
 * this app doesn't know yet (a newer app version) does the same.
 */
data class SnowballIconCode(
    val style: String = CLASSIC,
    /** The theme's accent (classic) or team primary (football), as 0xAARRGGBB. */
    val color: Long = DEFAULT_ACCENT,
    /** Team secondary (football); unused by the other styles. */
    val color2: Long = 0xFFFFFFFFL,
    val dark: Boolean = false,
    /** Optional fifth field. Older readers still get the original Twilight or Ocean icon. */
    val variant: String? = null
) {
    fun encode(): String = "$style|${hex(color)}|${hex(color2)}|${if (dark) "d" else "l"}" +
        (variant?.let { "|$it" } ?: "")

    companion object {
        const val CLASSIC = "classic"
        const val SUNRISE = "sunrise"
        const val SUNSET = "sunset"
        const val TWILIGHT = "twilight"
        const val OCEAN = "ocean"
        const val DAYBREAK = "daybreak"
        const val RED = "red"
        const val HACKER = "hacker"
        const val LCARS = "lcars"
        const val HOLOGRAM = "hologram"
        const val RETRO = "retro"
        const val SILENT_NIGHT = "silent_night"
        const val SWEATER = "sweater"
        const val OREGON_RAIN = "oregon_rain"
        const val HOLLY = "holly"
        const val PEPPERMINT = "peppermint"
        const val WHITE_CHRISTMAS = "white_christmas"
        const val FOOTBALL = "football"

        val STYLES = setOf(
            CLASSIC, SUNRISE, SUNSET, TWILIGHT, OCEAN, DAYBREAK, RED, HACKER, LCARS, HOLOGRAM, RETRO,
            SILENT_NIGHT, SWEATER, OREGON_RAIN, HOLLY, PEPPERMINT, WHITE_CHRISTMAS, FOOTBALL
        )

        /** Soft steel blue: the classic ball's speed lines when no theme colour is known. */
        const val DEFAULT_ACCENT = 0xFF7FA6C9L

        val Classic = SnowballIconCode()

        /** The look in a snowball file; anything missing, broken or unknown is the classic ball. */
        fun decode(code: String?): SnowballIconCode {
            if (code.isNullOrBlank()) return Classic
            val parts = code.trim().split('|')
            val style = parts[0].trim().lowercase()
            if (style !in STYLES) return Classic
            return SnowballIconCode(
                style = style,
                color = parts.getOrNull(1)?.let(::parseHex) ?: DEFAULT_ACCENT,
                color2 = parts.getOrNull(2)?.let(::parseHex) ?: 0xFFFFFFFFL,
                dark = parts.getOrNull(3)?.trim() == "d",
                variant = parts.getOrNull(4)?.takeIf {
                    (style == TWILIGHT && it == "midnight") || (style == OCEAN && it == "isle")
                }
            )
        }

        /**
         * Hours Tracker: the look for an equipped theme ([accentKey] as TimecardTheme gets it).
         * No theme (or one this list doesn't know) is the classic ball in [accent], the app's
         * accent (which follows KKC's colours when KKC launched it).
         */
        fun forHoursTracker(accentKey: String?, isDark: Boolean, accent: Long): SnowballIconCode = when (accentKey) {
            "orange" -> SnowballIconCode(SUNRISE, accent)
            "sunset" -> SnowballIconCode(SUNSET, accent, dark = true)
            "midnight" -> SnowballIconCode(TWILIGHT, accent, dark = isDark, variant = "midnight")
            "purple" -> SnowballIconCode(TWILIGHT, accent, dark = isDark)
            "teal" -> SnowballIconCode(OCEAN, accent, dark = isDark, variant = "isle")
            "ocean" -> SnowballIconCode(OCEAN, accent, dark = isDark)
            "gold" -> SnowballIconCode(DAYBREAK, accent)
            "red" -> SnowballIconCode(RED, accent, dark = isDark)
            "hacker" -> SnowballIconCode(HACKER, accent, dark = true)
            "lcars" -> SnowballIconCode(LCARS, accent, dark = true)
            "starwars" -> SnowballIconCode(HOLOGRAM, accent, dark = true)
            "retro" -> SnowballIconCode(RETRO, accent)
            "silentnight" -> SnowballIconCode(SILENT_NIGHT, accent, dark = true)
            "sweater" -> SnowballIconCode(SWEATER, accent)
            "oregonrain" -> SnowballIconCode(OREGON_RAIN, accent, dark = true)
            else -> SnowballIconCode(CLASSIC, accent, dark = isDark)
        }

        /**
         * KKCSheetTracker: the look for the active theme. NFL themes (category "nfl") wear the
         * team's [primary] and [secondary]; the Christmas and rain themes have their own; any other
         * theme (custom ones included) is the classic ball in the theme's [primary].
         */
        fun forKkc(themeId: String, category: String, primary: Long, secondary: Long?, isDark: Boolean): SnowballIconCode =
            when {
                category.equals("nfl", ignoreCase = true) -> SnowballIconCode(FOOTBALL, primary, secondary ?: 0xFFFFFFFFL, isDark)
                themeId == "christmas-classic" -> SnowballIconCode(HOLLY, primary, dark = isDark)
                themeId == "candy-cane" -> SnowballIconCode(PEPPERMINT, primary, dark = isDark)
                themeId == "white-christmas" -> SnowballIconCode(WHITE_CHRISTMAS, primary, dark = isDark)
                themeId == "silent-night" -> SnowballIconCode(SILENT_NIGHT, primary, dark = true)
                themeId == "oregon-rain" -> SnowballIconCode(OREGON_RAIN, primary, dark = true)
                else -> SnowballIconCode(CLASSIC, primary, dark = isDark)
            }

        /** The looks to show for a volley that landed together: each thrower's look once, at most 3. */
        fun forVolley(icons: List<String>): List<SnowballIconCode> =
            icons.map(::decode).distinct().take(3).ifEmpty { listOf(Classic) }

        private fun hex(v: Long) = String.format("%08X", v and 0xFFFFFFFFL)

        private fun parseHex(s: String): Long? {
            val t = s.trim().removePrefix("#")
            if (t.length != 8 && t.length != 6) return null
            val v = t.toLongOrNull(16) ?: return null
            return if (t.length == 6) v or 0xFF000000L else v
        }
    }
}
