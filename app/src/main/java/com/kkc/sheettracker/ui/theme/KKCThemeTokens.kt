package com.kkc.sheettracker.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class KKCThemeTokens(
    val id: String,
    val name: String,
    val light: KKCThemePalette,
    val dark: KKCThemePalette,
    val lightStatus: KKCStatusColors,
    val darkStatus: KKCStatusColors,
    val surface: KKCThemeSurfaceTokens,
    val header: KKCThemeHeaderTokens,
    val frosted: KKCThemeFrostedTokens,
    val shape: KKCThemeShapeTokens,
    val spacingScale: Float,
    val boldMode: Boolean = false,
    /** Decorative animations (snow, string lights, sparkles); none unless the theme JSON asks. */
    val effects: KKCThemeEffects = KKCThemeEffects.None
) {
    fun palette(darkTheme: Boolean): KKCThemePalette = if (darkTheme) dark else light
    fun status(darkTheme: Boolean): KKCStatusColors = if (darkTheme) darkStatus else lightStatus
}

@Immutable
data class KKCThemePalette(
    val primary: Color,
    val background: Color,
    val surface: Color,
    val secondary: Color? = null
)

@Immutable
data class KKCThemeSurfaceTokens(
    val cardAlpha: Float,
    val headerTintAlpha: Float,
    /** Frosted glass cards over a backdrop picture; null keeps the usual solid cards. */
    val glass: KKCThemeGlassTokens? = null
)

/**
 * The theme JSON's `surface.glass`: cards turn into frosted glass that blurs a full-screen
 * backdrop picture behind every screen, like Hours Tracker's Oregon Rain cards. Drawn by
 * `ui/components/KKCGlass.kt`. Low-end mode's blur switch turns it back into solid cards.
 *
 * @param tintAlpha how much of the theme's surface color tints the glass (0 clear, 1 solid).
 * @param blurDp blur radius of the backdrop seen through a card.
 * @param backdropLightPath / [backdropDarkPath] resolved SVG paths of the backdrop picture; when only
 *   one is given it is used in both modes. With neither, the glass blurs the plain background.
 * @param backdropAlpha how strongly the picture is drawn over the theme's background color.
 * @param sheen draws a thin light edge and a soft highlight along each card's top.
 */
@Immutable
data class KKCThemeGlassTokens(
    val tintAlpha: Float = 0.62f,
    val blurDp: Float = 20f,
    val backdropLightPath: String? = null,
    val backdropDarkPath: String? = null,
    val backdropAlpha: Float = 1f,
    val sheen: Boolean = true
) {
    fun backdropPath(darkTheme: Boolean): String? =
        if (darkTheme) backdropDarkPath ?: backdropLightPath else backdropLightPath ?: backdropDarkPath
}

@Immutable
data class KKCThemeHeaderTokens(
    val backgroundPath: String?,
    val alpha: Float,
    val contentScale: KKCThemeHeaderContentScale,
    val badgeText: String? = null,
    val badgeLogoPath: String? = null,
    /** Header art for dark mode (`header.backgroundDark`); [backgroundPath] serves both when unset. */
    val backgroundDarkPath: String? = null
) {
    /** The header art for the current mode. */
    fun backgroundFor(dark: Boolean): String? = if (dark) backgroundDarkPath ?: backgroundPath else backgroundPath
}

enum class KKCThemeHeaderContentScale {
    CROP,
    FIT,
    FILL_WIDTH
}

@Immutable
data class KKCThemeFrostedTokens(
    val backgroundAlpha: Float,
    val blurDp: Float
)

@Immutable
data class KKCThemeShapeTokens(
    val smallDp: Float,
    val mediumDp: Float,
    val largeDp: Float
)

val LocalKKCThemeTokens = staticCompositionLocalOf { BuiltInKKCThemeTokens }
val LocalKKCIsDarkTheme = staticCompositionLocalOf { false }

val BuiltInKKCThemeTokens = KKCThemeTokens(
    id = KKCThemeRepository.BUILT_IN_THEME_ID,
    name = "KKC Default",
    // Secondary is the pale blue of the app's container chips (the scheme's secondaryContainer,
    // e.g. the sheet-id chips in the CNC viewer). That makes the default a two-color theme like
    // the team themes: blue track with a pale-blue pill in the sliders, blue/pale-blue zebra.
    light = KKCThemePalette(
        primary = Color(0xFF1E5FAF),
        background = Color.White,
        surface = Color.White,
        secondary = Color(0xFFD8E6F7)
    ),
    dark = KKCThemePalette(
        primary = Color(0xFF79B2FF),
        background = Color.Black,
        surface = Color(0xFF162438),
        secondary = Color(0xFF204668)
    ),
    lightStatus = LightStatusColors,
    darkStatus = DarkStatusColors,
    surface = KKCThemeSurfaceTokens(
        cardAlpha = 1.0f,
        headerTintAlpha = 0.10f
    ),
    header = KKCThemeHeaderTokens(
        backgroundPath = null,
        alpha = 0.18f,
        contentScale = KKCThemeHeaderContentScale.CROP
    ),
    frosted = KKCThemeFrostedTokens(
        backgroundAlpha = 0.72f,
        blurDp = 14f
    ),
    shape = KKCThemeShapeTokens(
        smallDp = 6f,
        mediumDp = 9f,
        largeDp = 12f
    ),
    spacingScale = 1.0f
)
