package com.kkc.sheettracker.ui.components

import android.view.View
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import coil.ImageLoader
import coil.compose.AsyncImage
import coil.decode.SvgDecoder
import coil.request.ImageRequest
import com.kkc.sheettracker.ui.theme.KKCThemeGlassTokens
import com.kkc.sheettracker.ui.theme.LocalKKCIsDarkTheme
import com.kkc.sheettracker.ui.theme.LocalKKCThemeTokens
import com.kkc.sheettracker.ui.theme.CLEAN_GLASS_THEME_IDS
import dev.chrisbanes.haze.HazeDefaults
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.hazeSource
import java.io.File

/**
 * Glass cards: a theme with `surface.glass` (see [KKCThemeGlassTokens]) gets a backdrop picture
 * behind every screen ([KKCGlassBackdrop]) and cards that blur it like frosted glass
 * ([kkcGlass], applied by [kkcCardDepth]). The same look as Hours Tracker's Oregon Rain cards.
 *
 * The backdrop is its own Haze source, drawn before (under) the screens and never inside a card,
 * so a card's blur never samples itself. Cards keep the CLAUDE.md frosted rule: external shadow,
 * clip, then a full-opacity hazeEffect fill, so the shadow can't bleed through.
 */
@Stable
class KKCGlassState(val haze: HazeState, val tokens: KKCThemeGlassTokens) {
    /** The window the backdrop is drawn in; set by [KKCGlassBackdrop]. */
    internal var hostRoot by mutableStateOf<View?>(null)
}

/** Null unless the active theme has glass cards and Low-end mode's blur switch allows them. */
val LocalKKCGlass = compositionLocalOf<KKCGlassState?> { null }

/**
 * The glass for the current theme, or null for solid cards. Provide it as [LocalKKCGlass] around
 * the screens and draw [KKCGlassBackdrop] behind them.
 */
@Composable
fun rememberKKCGlass(): KKCGlassState? {
    val haze = remember { HazeState() }
    val tokens = LocalKKCThemeTokens.current.surface.glass
    val on = tokens != null && !LocalLowEndMode.current.blurDisabled
    return remember(tokens, on) { if (on && tokens != null) KKCGlassState(haze, tokens) else null }
}

/**
 * The glass, if this composable draws in the same window as the backdrop. Dialogs and popups are
 * separate windows with nothing behind them to blur, so their cards stay solid.
 */
@Composable
fun activeKKCGlass(): KKCGlassState? {
    val glass = LocalKKCGlass.current ?: return null
    val root = LocalView.current.rootView
    return glass.takeIf { it.hostRoot != null && it.hostRoot === root }
}

/**
 * Card fill under the glass: see-through while glass is on (the glass itself is the card's color),
 * otherwise [solid]. Use it for the fill a card draws after [kkcCardDepth].
 */
@Composable
fun kkcCardFill(solid: Color = MaterialTheme.colorScheme.surface): Color =
    if (activeKKCGlass() != null) Color.Transparent else solid

/**
 * Full-screen backdrop the glass blurs: the theme's background color with its backdrop picture
 * drawn over it, cropped to fill and anchored to the bottom so a skyline or ridge line stays in view.
 */
@Composable
fun KKCGlassBackdrop(glass: KKCGlassState, modifier: Modifier = Modifier) {
    val dark = LocalKKCIsDarkTheme.current
    val path = glass.tokens.backdropPath(dark)
    val root = LocalView.current.rootView
    DisposableEffect(glass, root) {
        glass.hostRoot = root
        onDispose { if (glass.hostRoot === root) glass.hostRoot = null }
    }
    Box(
        modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .hazeSource(glass.haze)
    ) {
        if (path != null) {
            val context = LocalContext.current
            val loader = remember(context) {
                ImageLoader.Builder(context).components { add(SvgDecoder.Factory()) }.build()
            }
            AsyncImage(
                model = remember(path) { ImageRequest.Builder(context).data(File(path)).crossfade(false).build() },
                contentDescription = null,
                imageLoader = loader,
                contentScale = ContentScale.Crop,
                alignment = Alignment.BottomCenter,
                alpha = glass.tokens.backdropAlpha,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

/**
 * Frosted glass fill for a card that [kkcCardDepth] has already shadowed and clipped. A no-op
 * without glass. The theme's surface color tints the blurred backdrop at the theme's tint alpha.
 */
@Composable
fun Modifier.kkcGlass(shape: Shape): Modifier {
    val glass = activeKKCGlass() ?: return this
    val surface = MaterialTheme.colorScheme.surface
    val dark = LocalKKCIsDarkTheme.current
    val tokens = glass.tokens
    val cleanGlass = LocalKKCThemeTokens.current.id in CLEAN_GLASS_THEME_IDS
    val style = remember(surface, tokens, cleanGlass) {
        HazeDefaults.style(
            backgroundColor = surface,
            tint = HazeTint(surface.copy(alpha = tokens.tintAlpha)),
            blurRadius = tokens.blurDp.dp,
            // Haze's noise RenderEffect produces an inset inside Oregon Rain and Silent Night tiles on the SM-X800.
            noiseFactor = if (cleanGlass) 0f else HazeDefaults.noiseFactor
        )
    }
    val frosted = hazeEffect(state = glass.haze, style = style)
    return if (tokens.sheen) frosted.kkcGlassSheen(shape, dark) else frosted
}

/** A thin light edge and a soft mist along the top, so the glass reads as a raised pane. */
private fun Modifier.kkcGlassSheen(shape: Shape, dark: Boolean): Modifier = drawWithCache {
    val outline = shape.createOutline(size, layoutDirection, this)
    val edge = Color.White.copy(alpha = if (dark) 0.16f else 0.55f)
    val mistHeight = minOf(size.height, 36.dp.toPx())
    val mist = Brush.verticalGradient(
        0f to Color.White.copy(alpha = if (dark) 0.06f else 0.18f),
        1f to Color.Transparent,
        startY = 0f,
        endY = mistHeight
    )
    val stroke = Stroke(width = 1.dp.toPx())
    onDrawWithContent {
        drawRect(mist, topLeft = Offset.Zero, size = size.copy(height = mistHeight))
        drawContent()
        if (outline !is Outline.Generic) drawOutline(outline, edge, style = stroke)
    }
}
