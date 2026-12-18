package com.kkc.sheettracker.ui.snowball

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import com.kkc.sheettracker.data.snowball.SnowSplatShape
import com.kkc.sheettracker.data.snowball.SnowballIconCode
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

/*
 * Lighter snowballs for low-end phones and tablets (Dec 18, 2026, approved by Winston after a
 * side-by-side video). Nothing here ships as a file: the pictures are made on the device, off the
 * main thread, while the ball is still flying in (2.2 s), and thrown away with the hit.
 *
 * - The flying ball is drawn once into a picture and then only turned and scaled. The classic
 *   ball's shine now turns with the spin (the one visible change Winston saw and approved).
 * - The landed snow (every splat at full size) is drawn once into pictures cut to each splat. Each
 *   frame after that draws a few pictures instead of thousands of shapes. What still moves stays
 *   live and is drawn in the same order as before: the look's spinning bits, moving patterns (code
 *   rain, scanlines, waves, stars, rain) with the lumps and specks over them, the frost veil, wipes
 *   and the slide off. So the snow looks exactly as it did.
 */

private fun paintInto(img: ImageBitmap, density: Float, size: Size, block: DrawScope.() -> Unit) {
    CanvasDrawScope().draw(Density(density), LayoutDirection.Ltr, Canvas(img), size, block)
}

// ------------------------------------------------------------------ the ball in flight

/** The flying ball as a picture: [ballR] px is the ball's radius inside [image]. */
internal class BallSprite(val image: ImageBitmap, val ballR: Float, val small: BallSprite? = null)

/** The ball pictures for one look: a big one for the end of the flight, a small one for the start. */
internal fun makeBallSprite(skin: SnowSkin, look: SnowballIconCode, density: Float): BallSprite {
    fun one(ballR: Float, small: BallSprite?): BallSprite {
        // Room for the bits some looks draw a little past the ball's edge.
        val box = (ballR * 2f * 1.45f).roundToInt().coerceAtLeast(2)
        val img = ImageBitmap(box, box)
        paintInto(img, density, Size(box.toFloat(), box.toFloat())) {
            val c = Offset(box / 2f, box / 2f)
            if (!skin.iconBall) drawBigSnowballBody(c, ballR, 0f) else drawThemedSnowball(look, c, ballR)
        }
        return BallSprite(img, ballR, small)
    }
    val small = one(SPRITE_SMALL_DP * density, null)
    return one(SPRITE_BIG_DP * density, small)
}

private const val SPRITE_BIG_DP = 180f
private const val SPRITE_SMALL_DP = 45f

/** The ball picture at [c], [r] px across the middle, turned [rotDeg]. */
internal fun DrawScope.drawBallSprite(sprite: BallSprite, c: Offset, r: Float, rotDeg: Float) {
    val small = sprite.small
    val s = if (small != null && r <= small.ballR * 1.2f) small else sprite
    val k = r / s.ballR
    val w = s.image.width * k
    if (w < 1f) return
    rotate(rotDeg, c) {
        drawImage(
            s.image,
            srcOffset = IntOffset.Zero,
            srcSize = IntSize(s.image.width, s.image.height),
            dstOffset = IntOffset((c.x - w / 2f).roundToInt(), (c.y - w / 2f).roundToInt()),
            dstSize = IntSize(w.roundToInt(), w.roundToInt()),
            filterQuality = FilterQuality.Low
        )
    }
}

/** The last look's ball pictures, so a second hit with the same look starts with them ready. */
private object BallSprites {
    private var key: Triple<SnowballIconCode, Boolean, Float>? = null
    private var sprite: BallSprite? = null

    @Synchronized
    fun get(skin: SnowSkin, look: SnowballIconCode, density: Float): BallSprite {
        val k = Triple(look, skin.iconBall, density)
        sprite?.let { if (key == k) return it }
        return makeBallSprite(skin, look, density).also { key = k; sprite = it }
    }
}

internal fun ballSpriteFor(skin: SnowSkin, look: SnowballIconCode, density: Float): BallSprite =
    BallSprites.get(skin, look, density)

// ------------------------------------------------------------------ the landed snow

/** A picture of part of the screen, drawn back at [topLeft]. */
internal class BakedPiece(val image: ImageBitmap, val topLeft: IntOffset)

/**
 * One splat. [base] is everything for a still look; for a look whose pattern moves, [base] stops
 * under the pattern and [top] holds the lumps and specks that go over it.
 */
internal class BakedSplat(val base: BakedPiece?, val top: BakedPiece?, val moving: Boolean)

/** The landed snow of one hit on a [width] x [height] px screen. [paths] are its own copies. */
internal class BakedSnow(
    val key: String,
    val width: Int,
    val height: Int,
    val splats: List<BakedSplat>,
    val paths: List<SnowPaths>
)

/**
 * Draws every splat at full size into pictures. Safe to run off the main thread: it builds its own
 * paths and touches nothing shared.
 */
internal fun bakeSnow(
    key: String,
    shapes: List<SnowSplatShape>,
    skins: List<SnowSkin>,
    width: Int,
    height: Int,
    density: Float
): BakedSnow {
    val screen = Size(width.toFloat(), height.toFloat())
    val paths = shapes.map { buildSnowPaths(it, density) }
    val splats = shapes.mapIndexed { i, s ->
        val skin = skins.getOrElse(i) { skins[0] }
        val p = paths[i]
        val moving = skin.moves
        // Everything this splat draws sits inside its body, the body's shadow and (classic) its clumps.
        val body = p.body.getBounds()
        var area = body
            .union(body.translate(Offset(3f * density, 8f * density)))
            .union(body.translate(Offset(1.5f * density, 4f * density)))
        if (skin.bit == SnowBit.CLUMP) {
            val spray = p.spray.getBounds()
            if (!spray.isEmpty) area = area.union(spray).union(spray.translate(Offset(2f * density, 5f * density)))
        }
        val pad = 2f * density
        val l = floor(area.left - pad).coerceIn(0f, screen.width).toInt()
        // Snow above the screen still counts: it comes into view when the snow slides down to leave.
        val t = floor(area.top - pad).coerceIn(-SLIDE_DISTANCE_DP * density, screen.height).toInt()
        val r = ceil(area.right + pad).coerceIn(0f, screen.width).toInt()
        val b = ceil(area.bottom + pad).coerceIn(0f, screen.height).toInt()
        if (r <= l || b <= t) return@mapIndexed BakedSplat(null, null, moving)
        fun piece(block: DrawScope.() -> Unit): BakedPiece {
            val img = ImageBitmap(r - l, b - t)
            // The scope keeps the whole screen's size (the specks are placed by it); only the picture is cut.
            paintInto(img, density, screen) { translate(-l.toFloat(), -t.toFloat()) { block() } }
            return BakedPiece(img, IntOffset(l, t))
        }
        val base = piece {
            if (skin.bit == SnowBit.CLUMP) drawClumpSpray(skin, p, density)
            drawSplatBody(skin, s, p, LIVE_PATTERN_MS, density, base = true, pattern = !moving, top = !moving)
        }
        val top = if (moving) piece { drawSplatBody(skin, s, p, 0L, density, base = false, pattern = false, top = true) } else null
        BakedSplat(base, top, moving)
    }
    return BakedSnow(key, width, height, splats, paths)
}

private fun Rect.union(o: Rect): Rect =
    Rect(minOf(left, o.left), minOf(top, o.top), maxOf(right, o.right), maxOf(bottom, o.bottom))

/**
 * The landed snow from [baked], the same as drawSplat at full size (grow and spray done) for each
 * splat in turn. [sinceMs] keeps the bits turning and the moving patterns moving.
 */
internal fun DrawScope.drawBakedSnow(
    baked: BakedSnow,
    shapes: List<SnowSplatShape>,
    skins: List<SnowSkin>,
    slidePx: Float,
    sinceMs: Long,
    density: Float
) {
    translate(top = slidePx) {
        baked.splats.forEachIndexed { i, b ->
            val s = shapes.getOrNull(i) ?: return@forEachIndexed
            val skin = skins.getOrElse(i) { skins[0] }
            if (skin.bit != SnowBit.CLUMP) drawSprayBits(skin, s, 1f, sinceMs, density)
            b.base?.let { drawImage(it.image, Offset(it.topLeft.x.toFloat(), it.topLeft.y.toFloat())) }
            if (b.moving) {
                val c = Offset(s.cx * density, s.cy * density)
                clipPath(baked.paths[i].body) { drawPattern(skin, c, s.radius * density, sinceMs, density) }
                b.top?.let { drawImage(it.image, Offset(it.topLeft.x.toFloat(), it.topLeft.y.toFloat())) }
            }
        }
    }
}
