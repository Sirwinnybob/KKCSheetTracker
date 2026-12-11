package com.kkc.sheettracker.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/**
 * Optional decorative animations a theme can turn on (the theme JSON's `effects` object).
 * Purely cosmetic: they never cover status colors' meaning and never take touches. Every field
 * has a default, so `"effects": { "snow": {} }` is a complete, valid request for snow.
 *
 * Drawn by `ui/effects/ThemeEffectsOverlay.kt`; when they run (and how fast) is decided by
 * `ui/effects/ThemeEffectsPolicy.kt` (tablet switch, low-end mode, idle dimming, WebView).
 */
@Immutable
data class KKCThemeEffects(
    val snow: KKCSnowEffect? = null,
    val stringLights: KKCStringLightsEffect? = null,
    val sparkles: KKCSparklesEffect? = null
) {
    val isEmpty: Boolean get() = snow == null && stringLights == null && sparkles == null

    companion object {
        val None = KKCThemeEffects()
    }
}

/**
 * Falling snow over the whole screen.
 *
 * @param amount 0..1, how much snow; 0.5 is about 60 flakes on a 10" portrait tablet.
 * @param speed fall-speed multiplier (1 = a gentle fall of 35 to 80 dp a second, nearer flakes faster).
 * @param wind -1..1, sideways drift (positive blows to the right).
 * @param sizeDp radius of the nearest, largest flakes.
 * @param lightColor flake color on light backgrounds (white would vanish on white).
 * @param darkColor flake color on dark backgrounds.
 * @param pileOnNavBar flakes that land on the bottom navbar slowly build up along its top edge,
 *   slide off its rounded ends, and the pile tumbles off when the screen changes.
 * @param maxPileDp tallest the navbar pile grows.
 */
@Immutable
data class KKCSnowEffect(
    val amount: Float = 0.5f,
    val speed: Float = 1f,
    val wind: Float = 0.2f,
    val sizeDp: Float = 3f,
    val lightColor: Color = DEFAULT_SNOW_LIGHT,
    val darkColor: Color = Color.White,
    val pileOnNavBar: Boolean = true,
    val maxPileDp: Float = 10f
) {
    companion object {
        val DEFAULT_SNOW_LIGHT = Color(0xFFA0BADA)
    }
}

/**
 * A string of twinkling bulbs hanging in swags from the bottom edge of the top header.
 *
 * @param colors bulb colors, used in order along the string.
 * @param spacingDp distance between bulbs.
 * @param twinkle bulbs glow brighter and dimmer on their own rhythm; false keeps them steady.
 */
@Immutable
data class KKCStringLightsEffect(
    val colors: List<Color> = DEFAULT_COLORS,
    val spacingDp: Float = 38f,
    val twinkle: Boolean = true
) {
    companion object {
        val DEFAULT_COLORS = listOf(
            Color(0xFFE53935),
            Color(0xFF43A047),
            Color(0xFFFFC107),
            Color(0xFF1E88E5),
            Color(0xFFFFFFFF)
        )
    }
}

/** Small four-point stars that softly glint in and out across the screen. */
@Immutable
data class KKCSparklesEffect(
    val count: Int = 20,
    val lightColor: Color = Color(0xFF78AADC),
    val darkColor: Color = Color.White
)

/** Limits the parser clamps to, so a typo in a synced theme can't make a tablet crawl. */
object KKCThemeEffectLimits {
    const val MAX_SNOW_AMOUNT = 1f
    const val MIN_SNOW_SPEED = 0.2f
    const val MAX_SNOW_SPEED = 3f
    const val MIN_SNOW_SIZE_DP = 1f
    const val MAX_SNOW_SIZE_DP = 8f
    const val MAX_PILE_DP = 18f
    const val MIN_LIGHT_SPACING_DP = 20f
    const val MAX_LIGHT_SPACING_DP = 120f
    const val MAX_LIGHT_COLORS = 12
    const val MAX_SPARKLES = 60
}
