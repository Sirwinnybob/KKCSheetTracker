package com.kkc.sheettracker.ui.effects

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import com.kkc.sheettracker.ui.theme.KKCGuidingStarEffect
import com.kkc.sheettracker.ui.theme.KKCIciclesEffect
import com.kkc.sheettracker.ui.theme.KKCSkyStarsEffect
import com.kkc.sheettracker.ui.theme.KKCSnowCapsEffect
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

// Draws Silent Night's caps, sky stars, icicles and guiding star (see NightSky.kt) in window
// coordinates. Colors are the KKC Silent Night mockups' (make_kkc_silent.py).

private val CAP_TOP = Color.White
private val CAP_BOTTOM_DARK = Color(0xFFDCE8F7)
private val CAP_BOTTOM_LIGHT = Color(0xFFEEF3FB)
private val CAP_SHADE_DARK = Color(0xFF9DB6DD).copy(alpha = 0.5f)
private val CAP_SHADE_LIGHT = Color(0xFF8FA5CC).copy(alpha = 0.8f)
private val CAP_EDGE_LIGHT = Color(0xFF8FA5CC).copy(alpha = 0.55f)
private val ICE_BAND = Color(0xFFF2F7FF)
private val ICE_MID = Color(0xFFBFE3FF)
private val ICE_TIP_DARK = Color(0xFF7FB3E6)
private val ICE_TIP_LIGHT = Color(0xFF6F95C8)
private val GLOW_INNER = Color(0xFFFFF4D0)
private val GLOW_OUTER = Color(0xFFFFE7A0)

/** Steps the caps grow in, so each card's outline is rebuilt a handful of times, not every frame. */
private const val CAP_STEPS = 12

/** Cached outlines, so steady frames allocate nothing. Kept by the overlay for the theme's lifetime. */
class NightSkyPaths {
    internal class Cap(val widthPx: Float, val step: Int, val path: Path)

    internal val pileBody = Path()
    internal val pileOutline = Path()
    internal val behind = Path()
    internal val skyCover = Path()
    internal val capShield = Path()
    internal val wire = Path()
    internal var wireHeader: EffectsRect? = null
    internal var wireSpacing = 0f
    internal var capBrush: Brush? = null
    internal val caps = HashMap<Any, Cap>()
    internal var iciclesKey: List<Float>? = null
    internal val iciclesPath = Path()
    internal var iciclesBandTop = 0f
    internal var iciclesTop = 0f
    internal var iciclesBottom = 0f
}

/**
 * Snow on each card's top edge, [NightSky.capFill] of the way to full. Only drawn between [top]
 * (the header's bottom edge) and [bottom] (the navbar's top), so a card scrolled under either
 * keeps its snow out of sight, and never over shielded content.
 */
internal fun DrawScope.drawSnowCaps(
    night: NightSky,
    caps: KKCSnowCapsEffect,
    anchors: ThemeEffectsAnchors,
    paths: NightSkyPaths,
    darkTheme: Boolean,
    top: Float,
    bottom: Float
) {
    val step = (night.capFill * CAP_STEPS).roundToInt()
    if (step <= 0 || caps.maxDp <= 0f || bottom <= top) return
    val ledges = anchors.ledges
    if (ledges.isEmpty()) return
    if (paths.caps.size > ledges.size * 2 + 8) paths.caps.keys.retainAll(ledges.keys)
    val heightDp = caps.maxDp * step / CAP_STEPS
    val shields = anchors.shields
    val shade = if (darkTheme) CAP_SHADE_DARK else CAP_SHADE_LIGHT
    val bottomColor = if (darkTheme) CAP_BOTTOM_DARK else CAP_BOTTOM_LIGHT
    val edge = Stroke(width = 1f * density)
    val dropPx = 1.5f * density
    // Paths are owned by one theme, density and color mode.
    val capFill = paths.capBrush ?: Brush.verticalGradient(
        0f to CAP_TOP, 1f to bottomColor, startY = -10f * density, endY = 12f * density
    ).also { paths.capBrush = it }
    clipRect(0f, top, size.width, bottom) {
        val shieldPath = if (shields.isEmpty()) null else paths.capShield.apply {
            reset()
            for (s in shields) addRect(Rect(s.left, s.top, s.right, s.bottom))
        }
        val draw: DrawScope.() -> Unit = {
            for ((owner, ledge) in ledges) {
                val r = ledge.rect
                if (r.top > bottom || r.top < top - caps.maxDp * density * 2f) continue
                val cached = paths.caps[owner]
                val cap = if (cached != null && cached.widthPx == r.width && cached.step == step) {
                    cached
                } else {
                    NightSkyPaths.Cap(r.width, step, capPath(owner, r.width, heightDp, density)).also { paths.caps[owner] = it }
                }
                translate(r.left, r.top) {
                    translate(0f, dropPx) { drawPath(cap.path, shade) }
                    drawPath(cap.path, capFill)
                    if (!darkTheme) drawPath(cap.path, CAP_EDGE_LIGHT, style = edge)
                }
            }
        }
        if (shieldPath != null) clipPath(shieldPath, clipOp = ClipOp.Difference) { draw() } else draw()
    }
}

private fun capPath(owner: Any, widthPx: Float, heightDp: Float, density: Float): Path {
    val shape = NightSky.capShape(System.identityHashCode(owner), widthPx / density, heightDp)
    val q = shape.quads
    return Path().apply {
        moveTo(shape.start[0] * density, shape.start[1] * density)
        var i = 0
        while (i < q.size) {
            quadraticTo(q[i] * density, q[i + 1] * density, q[i + 2] * density, q[i + 3] * density)
            i += 4
        }
        close()
    }
}

/**
 * Stars twinkling in the open sky: never over a card, the header, the side header, the navbar or
 * shielded content. Placed once per screen size by [NightSky.configureStars].
 */
internal fun DrawScope.drawSkyStars(
    night: NightSky,
    stars: KKCSkyStarsEffect,
    paths: NightSkyPaths,
    anchors: ThemeEffectsAnchors,
    bar: EffectsRect?,
    navCornerPx: Float,
    timeSec: Float
) {
    if (night.starX.isEmpty()) return
    val cover = paths.skyCover.apply {
        reset()
        for (ledge in anchors.ledges.values) {
            val r = ledge.rect
            addRoundRect(RoundRect(r.left, r.top, r.right, r.bottom, CornerRadius(ledge.cornerPx, ledge.cornerPx)))
        }
        anchors.header?.let { addRect(Rect(it.left, it.top, it.right, it.bottom)) }
        anchors.sideHeader?.let { addRect(Rect(it.left, it.top, it.right, it.bottom)) }
        if (bar != null) {
            val c = min(navCornerPx, bar.height / 2f)
            addRoundRect(RoundRect(bar.left, bar.top, bar.right, bar.bottom, CornerRadius(c, c)))
        }
        for (s in anchors.shields) addRect(Rect(s.left, s.top, s.right, s.bottom))
    }
    clipPath(cover, clipOp = ClipOp.Difference) {
        for (i in night.starX.indices) {
            val k = NightSky.starBrightness(timeSec, night.starPhase[i], night.starRate[i])
            val c = Offset(night.starX[i], night.starY[i])
            val r = night.starSize[i]
            if (k > NightSky.GLINT_ABOVE) {
                drawFourPointStar(c, r * 3.2f * k, r * 0.5f, stars.color.copy(alpha = stars.color.alpha * 0.8f * k))
            }
            drawCircle(Color.White.copy(alpha = 0.3f + 0.6f * k), radius = r * 0.8f, center = c)
        }
    }
}

/**
 * Icicles hanging from [left]..[right] at [y]: a thin band of ice along the edge with icicles of
 * different lengths under it. Built once per edge and cached; drawn the same every frame.
 */
internal fun DrawScope.drawIcicles(
    icicles: KKCIciclesEffect,
    paths: NightSkyPaths,
    left: Float,
    right: Float,
    y: Float,
    darkTheme: Boolean
) {
    if (right <= left) return
    val key = listOf(left, right, y, density, icicles.lengthDp)
    if (paths.iciclesKey != key) {
        paths.iciclesKey = key
        val shapes = NightSky.icicles((right - left) / density, icicles.lengthDp)
        paths.iciclesPath.reset()
        var longest = 0f
        var i = 0
        while (i < shapes.size) {
            val x = left + shapes[i] * density
            val w = shapes[i + 1] * density
            val length = shapes[i + 2] * density
            longest = max(longest, length)
            paths.iciclesPath.moveTo(x, y)
            paths.iciclesPath.lineTo(x + w, y)
            paths.iciclesPath.lineTo(x + w / 2f, y + length)
            paths.iciclesPath.close()
            i += 3
        }
        paths.iciclesBandTop = y - 1f * density
        paths.iciclesTop = y
        paths.iciclesBottom = y + max(longest, 1f)
    }
    drawRect(
        ICE_BAND.copy(alpha = if (darkTheme) 0.95f else 1f),
        topLeft = Offset(left, paths.iciclesBandTop),
        size = Size(right - left, 3f * density)
    )
    drawPath(
        paths.iciclesPath,
        Brush.verticalGradient(
            0f to Color.White.copy(alpha = 0.95f),
            0.5f to ICE_MID.copy(alpha = 0.8f),
            1f to (if (darkTheme) ICE_TIP_DARK else ICE_TIP_LIGHT).copy(alpha = 0.4f),
            startY = paths.iciclesTop,
            endY = paths.iciclesBottom
        )
    )
}

/**
 * The guiding star at [center]: a soft glow that breathes, long thin rays (the longest pointing
 * down) that sway a little, and a bright core. Hours Tracker's Silent Night star, at KKC's size.
 */
internal fun DrawScope.drawGuidingStar(star: KKCGuidingStarEffect, center: Offset, timeSec: Float) {
    val k = NightSky.guidingBrightness(timeSec)
    val s = GUIDING_STAR_BASE * star.scale * density
    val glow = 60f * s * k
    drawCircle(
        Brush.radialGradient(
            0f to GLOW_INNER.copy(alpha = 0.55f),
            0.45f to GLOW_OUTER.copy(alpha = 0.12f),
            1f to GLOW_OUTER.copy(alpha = 0f),
            center = center,
            radius = glow
        ),
        radius = glow,
        center = center
    )
    val ray = star.color.copy(alpha = star.color.alpha * 0.9f)
    val reach = 0.85f + 0.15f * k
    rotate(NightSky.guidingSwayDegrees(timeSec), pivot = center) {
        for (index in GUIDING_RAYS.indices step 3) {
            val angle = GUIDING_RAYS[index]
            val length = GUIDING_RAYS[index + 1] * s * reach
            val width = GUIDING_RAYS[index + 2] * s
            rotate(angle, pivot = center) {
                val path = Path().apply {
                    moveTo(center.x - width, center.y)
                    lineTo(center.x, center.y - length)
                    lineTo(center.x + width, center.y)
                    close()
                }
                drawPath(path, ray)
            }
        }
    }
    drawCircle(star.color.copy(alpha = 0.35f), radius = 9f * s, center = center)
    drawCircle(Color.White, radius = 5f * s, center = center)
}

/**
 * The small still star drawn beside the badge when the animations are off (and under the glowing
 * one when they're on), [radius] from tip to centre.
 */
internal fun DrawScope.drawStillGuidingStar(center: Offset, radius: Float, color: Color) {
    drawFourPointStar(center, radius, radius * 0.22f, color)
    drawCircle(Color.White, radius = radius * 0.18f, center = center)
}

/** Mockup scale for KKC's header: 1 dp per mockup unit times this. */
private const val GUIDING_STAR_BASE = 0.34f

/**
 * The rays as (degrees clockwise from straight up, length, half-width) in mockup units: up,
 * right, the long ray down, left, and four short diagonals.
 */
private val GUIDING_RAYS = floatArrayOf(
    0f, 46f, 2.2f,
    90f, 40f, 2.2f,
    180f, 90f, 2.4f,
    270f, 40f, 2.2f,
    45f, 16f, 1.4f,
    135f, 16f, 1.4f,
    225f, 16f, 1.4f,
    315f, 16f, 1.4f
)

private fun DrawScope.drawFourPointStar(center: Offset, outer: Float, inner: Float, color: Color) {
    val path = Path().apply {
        moveTo(center.x, center.y - outer)
        lineTo(center.x + inner, center.y - inner)
        lineTo(center.x + outer, center.y)
        lineTo(center.x + inner, center.y + inner)
        lineTo(center.x, center.y + outer)
        lineTo(center.x - inner, center.y + inner)
        lineTo(center.x - outer, center.y)
        lineTo(center.x - inner, center.y - inner)
        close()
    }
    drawPath(path, color)
}
