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
    val sparkles: KKCSparklesEffect? = null,
    val sleigh: KKCSleighEffect? = null,
    val countdown: KKCCountdownEffect? = null,
    val finishBurst: KKCFinishBurstEffect? = null,
    val tapLights: KKCTapLightsEffect? = null,
    val shakeFlurry: KKCShakeFlurryEffect? = null,
    val rain: KKCRainEffect? = null,
    val snowCaps: KKCSnowCapsEffect? = null,
    val icicles: KKCIciclesEffect? = null,
    val stars: KKCSkyStarsEffect? = null,
    val guidingStar: KKCGuidingStarEffect? = null
) {
    /** True when nothing animates. The countdown tag is static text, so it doesn't count. */
    val isEmpty: Boolean
        get() = snow == null && stringLights == null && sparkles == null && sleigh == null &&
            finishBurst == null && tapLights == null && shakeFlurry == null && rain == null &&
            snowCaps == null && icicles == null && stars == null && guidingStar == null

    /** Cards report where they are (themeEffectsLedge) for rain to land on, snow caps and the sky stars. */
    val needsLedges: Boolean
        get() = rain != null || snowCaps != null || stars != null

    /** True when [rain] is the only animated effect, so scrolling can pause and hide the whole overlay. */
    val isRainOnly: Boolean
        get() = rain != null && snow == null && stringLights == null && sparkles == null &&
            sleigh == null && finishBurst == null && tapLights == null && shakeFlurry == null &&
            snowCaps == null && icicles == null && stars == null && guidingStar == null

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

/**
 * Santa's sleigh and reindeer fly across the top header now and then, leaving a short trail of
 * sparkles. Only while the snow is running (never while idle-stopped).
 *
 * @param everySec about how often a flight starts, in seconds (each gap varies by up to a third).
 */
@Immutable
data class KKCSleighEffect(val everySec: Float = 90f)

/**
 * A small tag beside the header badge counting down to Christmas: "12 sleeps till Christmas"
 * from [fromDay] December through the 24th, "Merry Christmas!" on the 25th, hidden otherwise.
 * Static text, so it shows even when the animations are switched off.
 *
 * @param style how the days are counted: [KKCCountdownStyle.SLEEPS] ("12 sleeps till Christmas")
 *   or [KKCCountdownStyle.NIGHTS] ("12 nights until Christmas", Silent Night's wording).
 */
@Immutable
data class KKCCountdownEffect(
    val fromDay: Int = 1,
    val style: KKCCountdownStyle = KKCCountdownStyle.SLEEPS
)

/** The countdown tag's wording; the theme JSON's `countdown.style` ("sleeps" or "nights"). */
enum class KKCCountdownStyle { SLEEPS, NIGHTS }

/** A puff of snow bursts up from where the sheet was marked complete. */
@Immutable
data class KKCFinishBurstEffect(val flakes: Int = 36)

/**
 * Tapping a bulb on the string lights makes it flash and twinkle down the string, with a sleigh
 * bell jingle when [sound] is on. Needs `stringLights`. The tap still reaches whatever is under it.
 */
@Immutable
data class KKCTapLightsEffect(val sound: Boolean = true)

/** Shaking the tablet sets off a short, heavy flurry. The motion sensor is only read while snow runs. */
@Immutable
data class KKCShakeFlurryEffect(val seconds: Float = 4f)

/**
 * A calm grey rain. Water beads up along the bottom edge of the top header, drips onto the cards
 * and the navbar below, gathers on their top edges, runs down their sides and drips again, so it
 * slowly makes its way down the screen. Streaks pass behind the cards; drops and beads sit on them.
 * Simulation: `ui/effects/RainWater.kt` (the same water as Hours Tracker's Oregon Rain theme).
 *
 * @param amount 0..1, how hard it rains; 0.6 is a steady drizzle.
 * @param wind -1..1, how far the streaks lean (positive leans to the right).
 */
@Immutable
data class KKCRainEffect(
    val amount: Float = 0.6f,
    val wind: Float = 0.12f
)

/**
 * Snow settles on the top edge of every card in soft drifts that build up over [fillSec] seconds of
 * snowfall to at most [maxDp], like Hours Tracker's Silent Night. Drawn over the card's top edge,
 * never over its content. Needs `snow` to build (the caps grow only while snow falls).
 *
 * @param maxDp height of the tallest drift once the caps are full.
 * @param fillSec seconds of snowfall until the caps are full.
 */
@Immutable
data class KKCSnowCapsEffect(
    val maxDp: Float = 7f,
    val fillSec: Float = 60f
)

/**
 * A row of icicles hanging from the bottom edge of the top header (in landscape, along the top of
 * the screen beside the side header). Still: they don't drip or move.
 *
 * @param lengthDp the longest icicle.
 */
@Immutable
data class KKCIciclesEffect(val lengthDp: Float = 14f)

/**
 * Small stars that twinkle in the open night sky between the cards (never over a card, the header,
 * the navbar or shielded content). Dark mode only unless [showInLight]: on a pale sky they'd vanish.
 *
 * @param count stars on a 10" portrait tablet; scaled to the screen's area.
 */
@Immutable
data class KKCSkyStarsEffect(
    val count: Int = 70,
    val color: Color = Color(0xFFFFF6DA),
    val showInLight: Boolean = false
)

/**
 * A guiding star at the end of the header badge (above the logo in landscape) that glows and
 * twinkles. A small still star stays there when the animations are off.
 *
 * @param scale 1 is about 46dp from ray tip to ray tip, with a long ray pointing down.
 */
@Immutable
data class KKCGuidingStarEffect(
    val scale: Float = 1f,
    val color: Color = Color(0xFFFFF6DA)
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
    const val MIN_SLEIGH_EVERY_SEC = 20f
    const val MAX_SLEIGH_EVERY_SEC = 1800f
    const val MAX_BURST_FLAKES = 80
    const val MIN_FLURRY_SEC = 1f
    const val MAX_FLURRY_SEC = 10f
    const val MAX_RAIN_AMOUNT = 1f
    const val MAX_RAIN_WIND = 0.5f
    const val MAX_CAP_DP = 14f
    const val MIN_CAP_FILL_SEC = 5f
    const val MAX_CAP_FILL_SEC = 600f
    const val MIN_ICICLE_DP = 4f
    const val MAX_ICICLE_DP = 30f
    const val MAX_STARS = 150
    const val MIN_GUIDING_STAR_SCALE = 0.5f
    const val MAX_GUIDING_STAR_SCALE = 2f
}
