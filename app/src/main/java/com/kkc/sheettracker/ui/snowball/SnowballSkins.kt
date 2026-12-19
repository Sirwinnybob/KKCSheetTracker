package com.kkc.sheettracker.ui.snowball

/*
 * Themed incoming snowballs and splats, built from one small recipe per look.
 *
 * Every snowball carries its thrower's look (SnowballIconCode). SnowSkins.forLook turns that look
 * into a SnowSkin: the snow's colours, the glow of the trail, what flies off the ball and sprays
 * from the splat (SnowBit), and what shows inside the packed snow (SnowPattern). The flight paths,
 * the splat shape and the wipe-off stay the same for every look; only the skin changes.
 *
 * To add a theme: add its style to SnowballIconCode, then one entry in SnowSkins.forLook.
 * A new kind of bit or pattern is one more enum value and one more branch in drawBit or
 * drawPattern; nothing else needs to change.
 *
 * Kept in step with the other app's copy of this file.
 */

import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import com.kkc.sheettracker.data.snowball.SnowSplatShape
import com.kkc.sheettracker.data.snowball.SnowballIconCode
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.sin
import kotlin.random.Random

/** What flies off the ball in the air and sprays out of the splat. */
enum class SnowBit { CLUMP, SPARKLE, STAR, FLAKE, PIXEL, DROP, BUBBLE, DIGIT, PILL, BERRY, CANDY, CONFETTI, SHARD }

/** What shows inside the packed snow after it lands. */
enum class SnowPattern { NONE, GLOW, STRIPES, SCANLINES, PIXELS, KNIT, CODE, BANDS, WAVES, RAIN, STARS, STITCHES }

/** One look's recipe. Colours are plain ARGB so the recipes stay easy to read and test. */
@Immutable
data class SnowSkin(
    /** The packed snow: lit face, shade, deepest shade, drop shadow, texture specks. */
    val snow: Color,
    val shade: Color,
    val deep: Color,
    val shadow: Color,
    val speck: Color,
    /** Trail, halo and glitter colours while it flies. */
    val glow: Color,
    val glow2: Color,
    /** The faint wash over the screen after it lands. */
    val veil: Color,
    val bit: SnowBit,
    val bitColors: List<Color>,
    val pattern: SnowPattern = SnowPattern.NONE,
    val patternColors: List<Color> = emptyList(),
    /** Stripes only: angle in degrees. */
    val patternAngle: Float = 0f,
    /** The look's own icon as the flying ball; false keeps the lumpy classic snowball. */
    val iconBall: Boolean = true
) {
    /** True when the pattern keeps moving after impact (code rain, scanlines, drips, twinkles). */
    val moves: Boolean get() = pattern in MOVING_PATTERNS

    private companion object {
        val MOVING_PATTERNS = setOf(SnowPattern.SCANLINES, SnowPattern.CODE, SnowPattern.WAVES, SnowPattern.RAIN, SnowPattern.STARS)
    }
}

object SnowSkins {
    private fun c(v: Long) = Color(v)

    /** The classic splat, as it looked before themes. */
    val Classic = SnowSkin(
        snow = c(0xFFF4F8FC), shade = c(0xFFC9D8E5), deep = c(0xFFB7CADB), shadow = c(0xFF6F8BA3), speck = c(0xFFB9CBDB),
        glow = c(0xFFBFE6FF), glow2 = c(0xFF6FB8F0), veil = c(0xFFEAF2F8),
        bit = SnowBit.CLUMP, bitColors = listOf(c(0xFFF7FBFF), c(0xFFBFD0DE)),
        iconBall = false
    )

    /** The recipe for [look]. One entry per theme. */
    fun forLook(look: SnowballIconCode): SnowSkin = when (look.style) {
        SnowballIconCode.SUNRISE -> SnowSkin(
            snow = c(0xFFFFFAF0), shade = c(0xFFF7D9B8), deep = c(0xFFEDBE8E), shadow = c(0xFFB8682A), speck = c(0xFFF0C9A0),
            glow = c(0xFFFFD27A), glow2 = c(0xFFFF8C00), veil = c(0xFFFFEEDC),
            bit = SnowBit.SPARKLE, bitColors = listOf(c(0xFFFFE08A), c(0xFFFFB347)),
            pattern = SnowPattern.GLOW, patternColors = listOf(c(0xFFFFB347))
        )
        SnowballIconCode.SUNSET -> SnowSkin(
            snow = c(0xFFFFF3F0), shade = c(0xFFF4C9C9), deep = c(0xFFE6A2AE), shadow = c(0xFF7A3B5A), speck = c(0xFFEDB7BE),
            glow = c(0xFFFFB38A), glow2 = c(0xFFE91E63), veil = c(0xFFFBE0E6),
            bit = SnowBit.SPARKLE, bitColors = listOf(c(0xFFFFB38A), c(0xFFFF9E5E), c(0xFFE91E63)),
            pattern = SnowPattern.GLOW, patternColors = listOf(c(0xFFFF9E5E))
        )
        SnowballIconCode.TWILIGHT -> SnowSkin(
            snow = c(0xFFF6F1FD), shade = c(0xFFD9CAF0), deep = c(0xFFC0A9E4), shadow = c(0xFF3A2466), speck = c(0xFFCDB8EC),
            glow = c(0xFFE7D6FF), glow2 = c(0xFFA98BD1), veil = c(0xFFEDE4FA),
            bit = SnowBit.STAR, bitColors = listOf(c(0xFFFFE9A8), c(0xFFE7D6FF)),
            pattern = SnowPattern.STARS, patternColors = listOf(c(0xFFFFE9A8), c(0xFF7A5EA8))
        )
        SnowballIconCode.OCEAN -> SnowSkin(
            snow = c(0xFFF0FCFA), shade = c(0xFFBDE8E2), deep = c(0xFF8FD3CB), shadow = c(0xFF0A5A55), speck = c(0xFFA6DDD6),
            glow = c(0xFF8FF0E2), glow2 = c(0xFF1DD3B8), veil = c(0xFFE0FFFA),
            bit = SnowBit.BUBBLE, bitColors = listOf(c(0xFFE0FFFA), c(0xFF1DD3B8)),
            pattern = SnowPattern.WAVES, patternColors = listOf(c(0xFF1DD3B8))
        )
        SnowballIconCode.DAYBREAK -> SnowSkin(
            snow = c(0xFFFFFBF0), shade = c(0xFFF0E2BC), deep = c(0xFFE0CB8E), shadow = c(0xFF7A6020), speck = c(0xFFE8D49C),
            glow = c(0xFFFFE9A0), glow2 = c(0xFFD4AF37), veil = c(0xFFFBF3E0),
            bit = SnowBit.SPARKLE, bitColors = listOf(c(0xFFE8C55A), c(0xFFFFF3C4)),
            pattern = SnowPattern.GLOW, patternColors = listOf(c(0xFFE3B92F))
        )
        SnowballIconCode.RED -> SnowSkin(
            snow = c(0xFFFBF5F5), shade = c(0xFFE8CFCF), deep = c(0xFFD6AEAE), shadow = c(0xFF3A0A0A), speck = c(0xFFDDB9B9),
            glow = c(0xFFFF8A8A), glow2 = c(0xFFCC0000), veil = c(0xFFF8E6E6),
            bit = SnowBit.SPARKLE, bitColors = listOf(c(0xFFE11D1D), c(0xFFFFC2C2)),
            pattern = SnowPattern.STITCHES, patternColors = listOf(c(0xFFCC0000))
        )
        SnowballIconCode.HACKER -> SnowSkin(
            snow = c(0xFFE6FFEC), shade = c(0xFF9FE8B0), deep = c(0xFF4CC46E), shadow = c(0xFF00240C), speck = c(0xFF7FDC98),
            glow = c(0xFF7CFF9C), glow2 = c(0xFF00FF41), veil = c(0xFF0A2412),
            bit = SnowBit.DIGIT, bitColors = listOf(c(0xFF00FF41), c(0xFFB6FFC8)),
            pattern = SnowPattern.CODE, patternColors = listOf(c(0xFF00AA00), c(0xFF00FF41))
        )
        SnowballIconCode.LCARS -> SnowSkin(
            snow = c(0xFFFAF4EC), shade = c(0xFFEBDCCB), deep = c(0xFFD9C3AA), shadow = c(0xFF1A1020), speck = c(0xFFE2CDB6),
            glow = c(0xFFFFCC66), glow2 = c(0xFFFF9966), veil = c(0xFFF2E6D8),
            bit = SnowBit.PILL, bitColors = listOf(c(0xFFFF9966), c(0xFFCC99CC), c(0xFF9999FF), c(0xFFFFCC66)),
            pattern = SnowPattern.BANDS, patternColors = listOf(c(0xFFFF9966), c(0xFFCC99CC), c(0xFF9999FF), c(0xFFFFCC66))
        )
        // Galaxy: icy white-blue snow from the armored ball, with ice and metal shards (SnowballStation.kt).
        SnowballIconCode.HOLOGRAM -> SnowSkin(
            snow = c(0xFFF4F9FF), shade = c(0xFFCFE0F5), deep = c(0xFF9FBCE3), shadow = c(0xFF0B1A33), speck = c(0xFFB8CDEA),
            glow = c(0xFF9FDCFF), glow2 = c(0xFF46B6FF), veil = c(0xFFCFE4FF),
            bit = SnowBit.SHARD, bitColors = listOf(c(0xFFE8F4FF), c(0xFF8792A8), c(0xFF7FD0FF)),
            pattern = SnowPattern.GLOW, patternColors = listOf(c(0xFF46B6FF))
        )
        SnowballIconCode.RETRO -> SnowSkin(
            snow = c(0xFFFFFFFF), shade = c(0xFFC0C0C0), deep = c(0xFF9A9AB8), shadow = c(0xFF000080), speck = c(0xFF808080),
            glow = c(0xFFC0C0FF), glow2 = c(0xFF000080), veil = c(0xFFE0E0F0),
            bit = SnowBit.PIXEL, bitColors = listOf(c(0xFFFFFFFF), c(0xFFC0C0C0), c(0xFF000080)),
            pattern = SnowPattern.PIXELS, patternColors = listOf(c(0xFF000080), c(0xFFC0C0C0))
        )
        SnowballIconCode.SILENT_NIGHT -> SnowSkin(
            snow = c(0xFFF1F6FD), shade = c(0xFFC9D7EE), deep = c(0xFF9DB0D6), shadow = c(0xFF000818), speck = c(0xFFB8C8E6),
            glow = c(0xFFFFF6D6), glow2 = c(0xFFE8C873), veil = c(0xFFDDE6F5),
            bit = SnowBit.STAR, bitColors = listOf(c(0xFFE8C873), c(0xFFFFF6D6)),
            pattern = SnowPattern.STARS, patternColors = listOf(c(0xFFE8C873), c(0xFF6E84B8))
        )
        SnowballIconCode.SWEATER -> SnowSkin(
            snow = c(0xFFFBF5EC), shade = c(0xFFEADCC4), deep = c(0xFFD9C3A0), shadow = c(0xFF3A1A10), speck = c(0xFFE0CDAE),
            glow = c(0xFFFFE0D6), glow2 = c(0xFFC62828), veil = c(0xFFF5EBDA),
            bit = SnowBit.FLAKE, bitColors = listOf(c(0xFFF5EBDA), c(0xFFC62828), c(0xFF1E6B3A)),
            pattern = SnowPattern.KNIT, patternColors = listOf(c(0xFFC62828), c(0xFF1E6B3A))
        )
        SnowballIconCode.OREGON_RAIN -> SnowSkin(
            snow = c(0xFFF3F7F8), shade = c(0xFFC7D3D9), deep = c(0xFFA3B4BE), shadow = c(0xFF3A4E5C), speck = c(0xFFB3C3CC),
            glow = c(0xFFA9C9E0), glow2 = c(0xFF6E8290), veil = c(0xFFDCE6EB),
            bit = SnowBit.DROP, bitColors = listOf(c(0xFF8FB8D6), c(0xFFDCEBF5)),
            pattern = SnowPattern.RAIN, patternColors = listOf(c(0xFF6E8290), c(0xFFDCEBF5))
        )
        SnowballIconCode.HOLLY -> SnowSkin(
            snow = c(0xFFF7FBF8), shade = c(0xFFD3E4D8), deep = c(0xFFB5CFBD), shadow = c(0xFF145A2C), speck = c(0xFFC2D9C8),
            glow = c(0xFFFFB3BE), glow2 = c(0xFF2E8B4E), veil = c(0xFFEAF4EC),
            bit = SnowBit.BERRY, bitColors = listOf(c(0xFFB3122E), c(0xFF2E8B4E), c(0xFF145A2C)),
            pattern = SnowPattern.NONE
        )
        SnowballIconCode.PEPPERMINT -> SnowSkin(
            snow = c(0xFFFFFAFA), shade = c(0xFFF2DADD), deep = c(0xFFE4BCC2), shadow = c(0xFF5A0A14), speck = c(0xFFEAC8CD),
            glow = c(0xFFFFC2CC), glow2 = c(0xFFC8102E), veil = c(0xFFFDEEF0),
            bit = SnowBit.CANDY, bitColors = listOf(c(0xFFFFFFFF), c(0xFFC8102E), c(0xFF2E9E6B)),
            pattern = SnowPattern.STRIPES, patternColors = listOf(c(0xFFC8102E)), patternAngle = 35f
        )
        SnowballIconCode.WHITE_CHRISTMAS -> SnowSkin(
            snow = c(0xFFFFFFFF), shade = c(0xFFDCEAF6), deep = c(0xFFB9D3EA), shadow = c(0xFF1D4E89), speck = c(0xFFC6DDF0),
            glow = c(0xFFDFF1FD), glow2 = c(0xFF5AAEE0), veil = c(0xFFEEF6FD),
            bit = SnowBit.FLAKE, bitColors = listOf(c(0xFFFFFFFF), c(0xFF9FD3F5)),
            pattern = SnowPattern.NONE
        )
        SnowballIconCode.FOOTBALL -> {
            val team = Color(look.color)
            val team2 = Color(look.color2)
            SnowSkin(
                snow = c(0xFFF7F9FB), shade = c(0xFFD7DEE6), deep = c(0xFFBAC5D1), shadow = c(0xFF1E2A36), speck = c(0xFFC4CEDA),
                glow = team2.copy(alpha = 1f), glow2 = team, veil = c(0xFFEEF2F6),
                bit = SnowBit.CONFETTI, bitColors = listOf(team, team2, Color.White),
                pattern = SnowPattern.STRIPES, patternColors = listOf(team, team2), patternAngle = 0f
            )
        }
        // Classic and anything unknown: the shipped snow, with the accent in the spray.
        else -> Classic.copy(bitColors = listOf(c(0xFFF7FBFF), Color(look.color).copy(alpha = 1f)))
    }
}

// ------------------------------------------------------------------ the ball in flight

/**
 * The flying ball: the classic lumpy snowball, or the thrower's own icon, turning. With a ready
 * [sprite] (SnowballBake.kt) the ball is one picture, turned and scaled, instead of hundreds of
 * shapes every frame; its shadow is still drawn live, since it does not turn.
 */
internal fun DrawScope.drawSkinBall(skin: SnowSkin, look: SnowballIconCode, c: Offset, r: Float, rotDeg: Float, sprite: BallSprite? = null) {
    if (sprite != null) {
        softDot(if (skin.iconBall) skin.shadow else Night, 0.35f, r * 1.08f, c + Offset(r * 0.06f, r * 0.10f))
        drawBallSprite(sprite, c, r, rotDeg)
        return
    }
    if (!skin.iconBall) {
        drawBigSnowball(c, r, rotDeg)
        return
    }
    softDot(skin.shadow, 0.35f, r * 1.08f, c + Offset(r * 0.06f, r * 0.10f))
    rotate(rotDeg, c) { drawThemedSnowball(look, c, r) }
}

// ------------------------------------------------------------------ bits

/** A fixed 0..1 number for particle [i]; no allocation, so it is cheap every frame. */
internal fun bitHash(i: Int, salt: Int): Float {
    var x = i * 374761393 + salt * 668265263
    x = (x xor (x ushr 13)) * 1274126177
    x = x xor (x ushr 16)
    return (x ushr 8) / 16777216f
}

/** One bit of [skin] at [p], [s] across, turned [rotDeg]. [i] picks its colour and variant. */
internal fun DrawScope.drawBit(skin: SnowSkin, i: Int, p: Offset, s: Float, rotDeg: Float, alpha: Float) {
    val a = alpha.coerceIn(0f, 1f)
    if (a <= 0.01f || s <= 0.3f) return
    val cols = skin.bitColors.ifEmpty { listOf(skin.snow) }
    val col = cols[i % cols.size].copy(alpha = a)
    when (skin.bit) {
        SnowBit.CLUMP -> {
            drawCircle(skin.shadow.copy(alpha = 0.35f * a), s, p + Offset(s * 0.10f, s * 0.16f))
            drawCircle(skin.snow.copy(alpha = a), s, p)
            drawCircle(skin.shade.copy(alpha = 0.55f * a), s * 0.8f, p + Offset(s * 0.22f, s * 0.28f))
            drawCircle(Color.White.copy(alpha = a), s * 0.78f, p + Offset(-s * 0.10f, -s * 0.08f))
            drawCircle(skin.speck.copy(alpha = 0.8f * a), s * 0.10f, p + Offset(-s * 0.35f, s * 0.25f))
        }
        SnowBit.SPARKLE -> sparkleBit(p, s, col, a)
        SnowBit.STAR -> rotate(rotDeg, p) {
            drawCircle(Brush.radialGradient(listOf(col.copy(alpha = 0.35f * a), Color.Transparent), p, s * 1.6f), s * 1.6f, p)
            drawPath(starPath(p, s, s * 0.45f), col)
        }
        SnowBit.FLAKE -> rotate(rotDeg, p) {
            val w = max(1f, s * 0.16f)
            for (k in 0 until 6) {
                val ang = k * PI.toFloat() / 3f
                val d = Offset(cos(ang), sin(ang))
                val n = Offset(-d.y, d.x)
                drawLine(col, p, p + d * s, w, StrokeCap.Round)
                val b = p + d * (s * 0.55f)
                drawLine(col, b, b + (d + n) * (s * 0.25f), w * 0.8f, StrokeCap.Round)
                drawLine(col, b, b + (d - n) * (s * 0.25f), w * 0.8f, StrokeCap.Round)
            }
        }
        SnowBit.PIXEL -> {
            // Square pixels on an 8-step grid, so they read as low-res.
            val q = s * 1.4f
            val x = floor(p.x / (q * 0.5f)) * q * 0.5f
            val y = floor(p.y / (q * 0.5f)) * q * 0.5f
            drawRect(skin.shadow.copy(alpha = a), Offset(x + q * 0.2f, y + q * 0.2f), Size(q, q))
            drawRect(col, Offset(x, y), Size(q, q))
            drawRect(Color.White.copy(alpha = 0.6f * a), Offset(x, y), Size(q, q * 0.2f))
        }
        SnowBit.DROP -> rotate(rotDeg * 0.1f, p) {
            val path = Path().apply {
                moveTo(p.x, p.y - s * 1.4f)
                cubicTo(p.x + s * 0.2f, p.y - s * 0.6f, p.x + s, p.y - s * 0.2f, p.x + s, p.y + s * 0.3f)
                cubicTo(p.x + s, p.y + s * 0.9f, p.x + s * 0.5f, p.y + s * 1.2f, p.x, p.y + s * 1.2f)
                cubicTo(p.x - s * 0.5f, p.y + s * 1.2f, p.x - s, p.y + s * 0.9f, p.x - s, p.y + s * 0.3f)
                cubicTo(p.x - s, p.y - s * 0.2f, p.x - s * 0.2f, p.y - s * 0.6f, p.x, p.y - s * 1.4f)
                close()
            }
            drawPath(path, col)
            drawCircle(Color.White.copy(alpha = 0.7f * a), s * 0.25f, p + Offset(-s * 0.35f, s * 0.1f))
        }
        SnowBit.BUBBLE -> {
            drawCircle(col.copy(alpha = 0.18f * a), s, p)
            drawCircle(cols.last().copy(alpha = 0.8f * a), s, p, style = Stroke(max(1f, s * 0.14f)))
            drawCircle(Color.White.copy(alpha = 0.85f * a), s * 0.22f, p + Offset(-s * 0.4f, -s * 0.4f))
        }
        SnowBit.DIGIT -> {
            // A glowing 0 or 1 drawn from strokes (no font needed).
            drawCircle(Brush.radialGradient(listOf(col.copy(alpha = 0.35f * a), Color.Transparent), p, s * 1.8f), s * 1.8f, p)
            val w = max(1f, s * 0.24f)
            if (bitHash(i, 41) < 0.5f) {
                drawOval(col, Offset(p.x - s * 0.45f, p.y - s * 0.8f), Size(s * 0.9f, s * 1.6f), style = Stroke(w))
            } else {
                drawLine(col, p + Offset(0f, -s * 0.8f), p + Offset(0f, s * 0.8f), w, StrokeCap.Square)
                drawLine(col, p + Offset(0f, -s * 0.8f), p + Offset(-s * 0.35f, -s * 0.45f), w, StrokeCap.Square)
            }
        }
        SnowBit.PILL -> rotate(rotDeg * 0.2f, p) {
            val w = s * 2.4f
            val h = s * 0.9f
            drawRoundRect(col, Offset(p.x - w / 2, p.y - h / 2), Size(w, h), androidx.compose.ui.geometry.CornerRadius(h / 2, h / 2))
        }
        SnowBit.BERRY -> {
            if (i % 3 == 2) {
                // A holly leaf: two curves meeting in points.
                rotate(rotDeg, p) {
                    val leaf = Path().apply {
                        moveTo(p.x - s * 1.3f, p.y)
                        cubicTo(p.x - s * 0.6f, p.y - s * 0.9f, p.x + s * 0.6f, p.y - s * 0.9f, p.x + s * 1.3f, p.y)
                        cubicTo(p.x + s * 0.6f, p.y + s * 0.9f, p.x - s * 0.6f, p.y + s * 0.9f, p.x - s * 1.3f, p.y)
                        close()
                    }
                    drawPath(leaf, cols.getOrElse(1) { col }.copy(alpha = a))
                    drawLine(cols.getOrElse(2) { col }.copy(alpha = a), p - Offset(s * 1.1f, 0f), p + Offset(s * 1.1f, 0f), max(1f, s * 0.12f))
                }
            } else {
                drawCircle(cols[0].copy(alpha = a), s * 0.75f, p)
                drawCircle(Color.White.copy(alpha = 0.7f * a), s * 0.2f, p + Offset(-s * 0.25f, -s * 0.25f))
            }
        }
        SnowBit.CANDY -> rotate(rotDeg, p) {
            drawCircle(Color.White.copy(alpha = a), s, p)
            val red = cols.getOrElse(1) { col }.copy(alpha = a)
            for (k in 0 until 4) drawArc(red, k * 90f, 45f, true, Offset(p.x - s, p.y - s), Size(s * 2, s * 2))
            drawCircle(Color.White.copy(alpha = a), s * 0.28f, p)
            drawCircle(skin.shadow.copy(alpha = 0.3f * a), s, p, style = Stroke(max(1f, s * 0.08f)))
        }
        SnowBit.CONFETTI -> rotate(rotDeg * 1.5f + i * 37f, p) {
            drawRect(col, Offset(p.x - s * 0.9f, p.y - s * 0.4f), Size(s * 1.8f, s * 0.8f))
        }
        SnowBit.SHARD -> rotate(rotDeg * 0.7f + i * 53f, p) {
            // A sharp splinter of ice or hull plate: a thin four-sided shard with a bright edge.
            val shard = Path().apply {
                moveTo(p.x - s * 1.3f, p.y + s * 0.15f)
                lineTo(p.x - s * 0.2f, p.y - s * 0.55f)
                lineTo(p.x + s * 1.2f, p.y - s * 0.1f)
                lineTo(p.x + s * 0.1f, p.y + s * 0.5f)
                close()
            }
            if (i % 3 == 2) drawCircle(Brush.radialGradient(listOf(col.copy(alpha = 0.35f * a), Color.Transparent), p, s * 1.6f), s * 1.6f, p)
            drawPath(shard, col)
            drawLine(Color.White.copy(alpha = 0.75f * a), Offset(p.x - s * 1.3f, p.y + s * 0.15f), Offset(p.x - s * 0.2f, p.y - s * 0.55f), max(1f, s * 0.14f), StrokeCap.Round)
        }
    }
}

private fun DrawScope.sparkleBit(p: Offset, s: Float, col: Color, a: Float) {
    drawCircle(Brush.radialGradient(listOf(col.copy(alpha = 0.4f * a), Color.Transparent), p, s * 1.4f), s * 1.4f, p)
    drawLine(col, p - Offset(s, 0f), p + Offset(s, 0f), max(1f, s * 0.18f), StrokeCap.Round)
    drawLine(col, p - Offset(0f, s), p + Offset(0f, s), max(1f, s * 0.18f), StrokeCap.Round)
    drawCircle(Color.White.copy(alpha = a), s * 0.2f, p)
}

private fun starPath(c: Offset, outer: Float, inner: Float): Path = Path().apply {
    for (k in 0 until 10) {
        val r = if (k % 2 == 0) outer else inner
        val ang = -PI.toFloat() / 2 + k * PI.toFloat() / 5
        val x = c.x + cos(ang) * r
        val y = c.y + sin(ang) * r
        if (k == 0) moveTo(x, y) else lineTo(x, y)
    }
    close()
}

/** Glitter along a trail, in the skin's colours. */
internal fun DrawScope.skinTwinkle(skin: SnowSkin, p: Offset, size: Float, alpha: Float) {
    if (alpha <= 0f) return
    val a = alpha.coerceIn(0f, 1f)
    drawCircle(Brush.radialGradient(listOf(skin.shadow.copy(alpha = 0.25f * a), Color.Transparent), p, size * 1.2f), size * 1.2f, p)
    val col = skin.glow.copy(alpha = a)
    drawLine(col, p - Offset(size, 0f), p + Offset(size, 0f), strokeWidth = size * 0.18f, cap = StrokeCap.Round)
    drawLine(col, p - Offset(0f, size), p + Offset(0f, size), strokeWidth = size * 0.18f, cap = StrokeCap.Round)
    drawCircle(col, size * 0.22f, p)
    drawCircle(skin.glow2.copy(alpha = a), size * 0.12f, p)
}

// ------------------------------------------------------------------ the splat

internal class SnowPaths(val body: Path, val spray: Path)

internal fun buildSnowPaths(s: SnowSplatShape, density: Float): SnowPaths {
    val body = Path()
    s.blobs.forEach { b -> body.addOval(Rect(Offset(b.x * density, b.y * density), b.r * density)) }
    val spray = Path()
    s.spray.forEach { c ->
        val x = c.x * density; val y = c.y * density; val r = c.r * density
        spray.addOval(Rect(Offset(x, y), r))
        spray.addOval(Rect(Offset(x + r * 0.6f, y + r * 0.3f), r * 0.6f))
        spray.addOval(Rect(Offset(x - r * 0.5f, y + r * 0.45f), r * 0.5f))
    }
    return SnowPaths(body, spray)
}

/** Fixed texture dots (fraction of width, fraction of height, radius in dp). */
internal val Speckles: List<Triple<Float, Float, Float>> = Random(7).let { rnd ->
    List(140) { Triple(rnd.nextFloat(), rnd.nextFloat(), 1.2f + rnd.nextFloat() * 2f) }
}

internal fun DrawScope.drawFrostVeil(skin: SnowSkin, a: Float, slidePx: Float, density: Float) {
    if (a <= 0f) return
    drawRect(skin.veil.copy(alpha = 0.30f * a))
    for (i in 0 until 120) {
        val x = (i * 97.13f * density) % size.width
        val y = (i * 211.7f * density + slidePx * 0.3f) % size.height
        drawCircle(Color.White.copy(alpha = 0.55f * a), (1.6f + i % 3) * density, Offset(x, y))
    }
}

/**
 * One splat. [grow] and [sprayT] run 0..1 just after impact; [sinceMs] is time since impact, for
 * patterns that move (code rain, scanlines, drips).
 */
internal fun DrawScope.drawSplat(
    skin: SnowSkin,
    s: SnowSplatShape,
    paths: SnowPaths,
    grow: Float,
    sprayT: Float,
    slidePx: Float,
    sinceMs: Long,
    density: Float
) {
    val c = Offset(s.cx * density, s.cy * density)
    translate(top = slidePx) {
        // Spray flies out from the impact point: snow clumps, or the look's own bits.
        if (sprayT > 0.05f) {
            if (skin.bit == SnowBit.CLUMP) {
                scale(sprayT, c) { drawClumpSpray(skin, paths, density) }
            } else {
                drawSprayBits(skin, s, sprayT, sinceMs, density)
            }
        }
        scale(grow, c) { drawSplatBody(skin, s, paths, sinceMs, density) }
    }
}

/** The packed snow clumps thrown out around a classic-style splat. */
internal fun DrawScope.drawClumpSpray(skin: SnowSkin, paths: SnowPaths, density: Float) {
    translate(2f * density, 5f * density) { drawPath(paths.spray, skin.shadow.copy(alpha = 0.25f)) }
    drawPath(paths.spray, skin.snow)
    drawPath(paths.spray, skin.shade.copy(alpha = 0.35f))
}

/** The look's own bits thrown out around the splat; they keep turning with [sinceMs]. */
internal fun DrawScope.drawSprayBits(skin: SnowSkin, s: SnowSplatShape, sprayT: Float, sinceMs: Long, density: Float) {
    val c = Offset(s.cx * density, s.cy * density)
    s.spray.forEachIndexed { i, cl ->
        val p = c + (Offset(cl.x * density, cl.y * density) - c) * sprayT
        val spin = cl.angle * 57.3f + sinceMs * 0.02f * (if (i % 2 == 0) 1 else -1)
        drawBit(skin, i, p, cl.r * density * 0.75f, spin, 1f)
    }
}

/**
 * The packed snow of one splat, in three layers: [base] (shadow, snow, shading), [pattern] (the
 * look's pattern; some move with [sinceMs]) and [top] (dents, lumps and specks). Drawing all three
 * is the whole splat; the baked pictures (SnowballBake.kt) draw them apart.
 */
internal fun DrawScope.drawSplatBody(
    skin: SnowSkin,
    s: SnowSplatShape,
    paths: SnowPaths,
    sinceMs: Long,
    density: Float,
    base: Boolean = true,
    pattern: Boolean = true,
    top: Boolean = true
) {
    val c = Offset(s.cx * density, s.cy * density)
    if (base) {
        // Soft shadow under the packed snow (two offset copies; no blur needed).
        translate(3f * density, 8f * density) { drawPath(paths.body, skin.shadow.copy(alpha = 0.22f)) }
        translate(1.5f * density, 4f * density) { drawPath(paths.body, skin.shadow.copy(alpha = 0.18f)) }
        drawPath(paths.body, skin.snow)
    }
    clipPath(paths.body) {
        if (base) {
            drawRect(skin.shade.copy(alpha = 0.55f))
            // Highlight up and left, deeper shade away from the impact.
            translate(-5f * density, -7f * density) { drawPath(paths.body, Color.White.copy(alpha = 0.85f)) }
            drawRect(
                Brush.radialGradient(
                    listOf(Color.White.copy(alpha = 0f), skin.deep.copy(alpha = 0.55f)),
                    center = c - Offset(30f * density, 40f * density),
                    radius = s.radius * 1.6f * density
                )
            )
        }
        if (pattern) drawPattern(skin, c, s.radius * density, sinceMs, density)
        if (top) {
            // Dents and lumps.
            val rnd = Random(s.cx.toInt() * 31 + s.cy.toInt())
            repeat(22) {
                val a = rnd.nextFloat() * 2f * PI.toFloat()
                val d = rnd.nextFloat() * s.radius * 0.9f * density
                val p = c + Offset(cos(a) * d, sin(a) * d)
                softDot(skin.deep, 0.35f, (8f + rnd.nextFloat() * 14f) * density, p + Offset(3f * density, 4f * density))
                softDot(Color.White, 0.55f, (6f + rnd.nextFloat() * 12f) * density, p)
            }
            Speckles.forEach { (fx, fy, r) ->
                drawCircle(skin.speck.copy(alpha = 0.5f), r * density, Offset(fx * size.width, fy * size.height))
            }
        }
    }
}

/** The look's pattern inside the snow. Drawn clipped to the splat, under the lumps. */
internal fun DrawScope.drawPattern(skin: SnowSkin, c: Offset, r: Float, sinceMs: Long, density: Float) {
    val cols = skin.patternColors
    if (cols.isEmpty() && skin.pattern != SnowPattern.NONE) return
    val t = sinceMs / 1000f
    val reach = r * 2.6f
    when (skin.pattern) {
        SnowPattern.NONE -> {}
        SnowPattern.GLOW -> drawRect(
            Brush.radialGradient(listOf(cols[0].copy(alpha = 0.45f), cols[0].copy(alpha = 0f)), c - Offset(r * 0.6f, r * 0.7f), r * 1.6f)
        )
        SnowPattern.STRIPES -> rotate(skin.patternAngle, c) {
            if (cols.size == 1) {
                val w = 16f * density
                var x = c.x - reach
                while (x < c.x + reach) {
                    drawRect(cols[0].copy(alpha = 0.75f), Offset(x, c.y - reach), Size(w, reach * 2))
                    x += w * 2.6f
                }
            } else {
                // Two team stripes across the middle, like a jersey sleeve.
                val h1 = r * 0.22f
                val h2 = r * 0.09f
                drawRect(cols[0].copy(alpha = 0.85f), Offset(c.x - reach, c.y - h1 / 2), Size(reach * 2, h1))
                drawRect(cols[1].copy(alpha = 0.85f), Offset(c.x - reach, c.y - h1 / 2 - h2 * 1.8f), Size(reach * 2, h2))
                drawRect(cols[1].copy(alpha = 0.85f), Offset(c.x - reach, c.y + h1 / 2 + h2 * 0.8f), Size(reach * 2, h2))
            }
        }
        SnowPattern.SCANLINES -> {
            val step = 5f * density
            val roll = (t * 40f * density) % (step * 8)
            var y = c.y - reach + roll
            var k = 0
            while (y < c.y + reach) {
                drawRect(cols[0].copy(alpha = if (k % 8 == 0) 0.45f else 0.22f), Offset(c.x - reach, y), Size(reach * 2, step * 0.45f))
                y += step; k++
            }
            // A bright band sweeps down now and then.
            val band = c.y - reach + ((t * 0.5f) % 1f) * reach * 2
            drawRect(cols.getOrElse(1) { cols[0] }.copy(alpha = 0.35f), Offset(c.x - reach, band), Size(reach * 2, 10f * density))
        }
        SnowPattern.PIXELS -> {
            // A coarse dither, so the snow reads as low-res.
            val q = 7f * density
            var gy = floor((c.y - reach) / q) * q
            var j = 0
            while (gy < c.y + reach) {
                var gx = floor((c.x - reach) / q) * q
                var i = 0
                while (gx < c.x + reach) {
                    val d = (Offset(gx, gy) - c).getDistance() / r
                    if ((i + j) % 2 == 0 && bitHash(i * 131 + j, 51) < 0.25f + d * 0.35f) {
                        drawRect(cols[if (d > 0.8f) 0 else 1].copy(alpha = 0.55f), Offset(gx, gy), Size(q, q))
                    }
                    gx += q; i++
                }
                gy += q; j++
            }
        }
        SnowPattern.KNIT -> {
            // Rows of V stitches in two colours, with a plain snow row between.
            val row = 13f * density
            val st = 10f * density
            var y = c.y - reach
            var k = 0
            while (y < c.y + reach) {
                if (k % 3 != 2) {
                    val col = cols[k % 3 % cols.size].copy(alpha = 0.6f)
                    var x = c.x - reach + (if (k % 2 == 0) 0f else st / 2)
                    while (x < c.x + reach) {
                        drawLine(col, Offset(x, y), Offset(x + st / 2, y + row * 0.7f), 3.2f * density, StrokeCap.Round)
                        drawLine(col, Offset(x + st, y), Offset(x + st / 2, y + row * 0.7f), 3.2f * density, StrokeCap.Round)
                        x += st
                    }
                }
                y += row; k++
            }
        }
        SnowPattern.CODE -> {
            // Falling columns of green dashes.
            val colW = 11f * density
            var x = c.x - reach
            var i = 0
            while (x < c.x + reach) {
                val speed = (60f + bitHash(i, 61) * 120f) * density
                val off = bitHash(i, 62) * reach * 2
                val head = c.y - reach + ((off + t * speed) % (reach * 2))
                for (k in 0 until 9) {
                    val y = head - k * 10f * density
                    val a = (1f - k / 9f) * 0.7f
                    val col = (if (k == 0) cols.getOrElse(1) { cols[0] } else cols[0]).copy(alpha = a)
                    drawRect(col, Offset(x, y), Size(colW * 0.55f, 6f * density))
                }
                x += colW; i++
            }
        }
        SnowPattern.BANDS -> {
            // LCARS bands: rounded colour bars with dark gaps.
            val h = r * 0.16f
            var y = c.y - r * 1.2f
            var k = 0
            while (y < c.y + r * 1.4f) {
                val col = cols[k % cols.size].copy(alpha = 0.7f)
                val left = c.x - reach + bitHash(k, 71) * r * 0.6f
                drawRoundRect(col, Offset(left, y), Size(reach * 2, h), androidx.compose.ui.geometry.CornerRadius(h / 2, h / 2))
                y += h * 1.45f; k++
            }
        }
        SnowPattern.WAVES -> {
            val step = 16f * density
            var y = c.y - reach
            var k = 0
            while (y < c.y + reach) {
                val path = Path()
                var x = c.x - reach
                path.moveTo(x, y)
                while (x < c.x + reach) {
                    x += 6f * density
                    path.lineTo(x, y + sin(x / (14f * density) + k + t * 2f) * 4f * density)
                }
                drawPath(path, cols[0].copy(alpha = 0.45f), style = Stroke(2.5f * density, cap = StrokeCap.Round))
                y += step; k++
            }
        }
        SnowPattern.RAIN -> {
            // Wet runs that slide down the snow.
            for (i in 0 until 26) {
                val x = c.x + (bitHash(i, 81) - 0.5f) * r * 2.2f
                val y0 = c.y + (bitHash(i, 82) - 0.5f) * r * 2f
                val run = (t * (14f + bitHash(i, 83) * 30f) * density) % (r * 0.8f)
                val len = (14f + bitHash(i, 84) * 26f) * density
                drawLine(cols[0].copy(alpha = 0.35f), Offset(x, y0 + run), Offset(x, y0 + run + len), 3f * density, StrokeCap.Round)
                drawCircle(cols.getOrElse(1) { cols[0] }.copy(alpha = 0.8f), 2.4f * density, Offset(x - 0.6f * density, y0 + run + len))
            }
        }
        SnowPattern.STITCHES -> {
            // Two curved seams with V stitches, like the red look's ball.
            for (side in listOf(-1f, 1f)) {
                var prev: Offset? = null
                for (k in -10..10) {
                    val v = k / 10f
                    val p = Offset(c.x + side * r * (0.55f - 0.35f * v * v), c.y + v * r * 1.1f)
                    prev?.let { drawLine(cols[0].copy(alpha = 0.8f), it, p, 3f * density, StrokeCap.Round) }
                    if (k % 2 == 0) {
                        val n = 9f * density
                        drawLine(cols[0].copy(alpha = 0.85f), p, p + Offset(-side * n * 0.3f, -n * 0.6f) + Offset(side * n, 0f), 2.6f * density, StrokeCap.Round)
                        drawLine(cols[0].copy(alpha = 0.85f), p, p + Offset(-side * n * 0.3f, -n * 0.6f) - Offset(side * n, 0f), 2.6f * density, StrokeCap.Round)
                    }
                    prev = p
                }
            }
        }
        SnowPattern.STARS -> {
            for (i in 0 until 30) {
                val p = c + Offset((bitHash(i, 91) - 0.5f) * r * 2.4f, (bitHash(i, 92) - 0.5f) * r * 2.4f)
                val tw = 0.4f + 0.6f * (0.5f + 0.5f * sin(t * 4f + i * 1.7f))
                val sz = (2.5f + bitHash(i, 93) * 5f) * density
                if (i % 4 == 0) drawPath(starPath(p, sz * 1.6f, sz * 0.7f), cols[0].copy(alpha = 0.8f * tw))
                else drawCircle(cols.getOrElse(1) { cols[0] }.copy(alpha = 0.45f * tw), sz * 0.45f, p)
            }
        }
    }
}
