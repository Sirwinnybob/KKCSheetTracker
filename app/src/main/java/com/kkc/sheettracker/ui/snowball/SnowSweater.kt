package com.kkc.sheettracker.ui.snowball

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlin.math.*

private val cream = Color(0xFFffedcc)
private val wool = Color(0xFF14543e)
private val scarf = Color(0xFFce293c)

internal const val YARN_TILE = 120f
/** Room for the yarn's round ends past the tile's sides. */
internal const val YARN_EDGE = 2f

// The static yarn is a tile of vector strokes, drawn once on the tablet (ScenePictures.kt).
private val stitches by lazy {
    val paths = mutableMapOf<Color, Path>()
    for (j in 0 until 96) for (i in 0 until 24) {
        val row = min(j, 95 - j)
        val col = i % 12
        val color =
            when {
                row == 2 || row == 7 || row == 10 || row == 17 || row == 20 || row == 25 -> cream
                row in 3..6 && (col % 4 == 0 || row == 5 && col % 2 == 0) -> cream
                abs(row - 13) + abs(col - 6) == 3 || row == 13 && col == 6 -> cream
                row == 22 && col % 3 == 0 -> cream
                row < 9 || row in 19..25 -> wool
                row > 26 && (i + j / 6 * 4) % 8 == 0 && j % 6 == 0 -> Color(0xFFffbc8a)
                else -> Color(0xFFab2238)
            }
        paths
            .getOrPut(color) { Path() }
            .apply {
                moveTo(i * 5 + .6f, j * 5f)
                lineTo(i * 5 + 2.5f, j * 5 + 3.5f)
                lineTo(i * 5 + 4.4f, j * 5f)
            }
    }
    paths
}

// Time, hips, dip, lean, elbow XY, throwing hand XY, guiding hand XY, wrist angle.
private val poses =
    arrayOf(
        floatArrayOf(0f, 0f, 0f, 0f, 77f, 53f, 66f, 11f, -92f, 4f, -.25f),
        floatArrayOf(1.26f, 0f, 0f, 0f, 77f, 53f, 66f, 11f, -92f, 4f, -.25f),
        floatArrayOf(1.72f, -4f, 6f, -.05f, 67f, 58f, 31f, 21f, -29f, 21f, -.5f),
        floatArrayOf(2.05f, -2f, 1f, -.02f, 77f, 44f, 56f, -1f, -54f, 7f, -.2f),
        floatArrayOf(2.55f, 9f, 8f, .13f, 111f, 36f, 119f, -16f, -95f, -3f, .32f),
        floatArrayOf(2.88f, 12f, 12f, .19f, 126f, 18f, 116f, -44f, -99f, -23f, .52f),
        floatArrayOf(3.01f, 8f, 9f, .12f, 123f, 5f, 117f, -52f, -94f, -22f, .42f),
        floatArrayOf(3.15f, -4f, 0f, -.065f, 88f, -3f, 106f, -69f, -75f, 9f, .12f),
        floatArrayOf(3.26f, -11f, -3f, -.15f, 47f, 14f, 49f, -30f, -56f, 38f, -.48f),
        floatArrayOf(3.4f, -15f, 5f, -.22f, 16f, 48f, -39f, 28f, -80f, 60f, -1.18f),
        floatArrayOf(3.55f, -11f, 9f, -.17f, 12f, 63f, -49f, 58f, -91f, 54f, -1.4f),
        floatArrayOf(3.8f, -6f, 4f, -.07f, 32f, 57f, -14f, 65f, -90f, 31f, -1.05f),
    )

/**
 * Speed of channel [i] as it passes key [n]. The keys are not evenly spaced, so it is worked out per
 * second: the same speed leaves a key as arrived at it, and nothing swings past its own key.
 */
private fun speedAt(n: Int, i: Int): Float {
    if (n == 0 || n == poses.lastIndex) return 0f
    val before = poses[n][0] - poses[n - 1][0]
    val after = poses[n + 1][0] - poses[n][0]
    val arriving = (poses[n][i] - poses[n - 1][i]) / before
    val leaving = (poses[n + 1][i] - poses[n][i]) / after
    if (arriving * leaving <= 0f) return 0f
    val w1 = 2 * after + before
    val w2 = after + 2 * before
    return (w1 + w2) / (w1 / arriving + w2 / leaving)
}

internal fun pose(t: Float): FloatArray {
    val n = poses.indexOfFirst { it[0] >= t }.let { if (it < 0) poses.lastIndex else max(1, it) }
    val a = poses[n - 1]
    val b = poses[n]
    val span = b[0] - a[0]
    val f = unit((t - a[0]) / span)
    return FloatArray(a.size) { i ->
        val u = 1 - f
        a[i] * u * u * (1 + 2 * f) +
            b[i] * f * f * (3 - 2 * f) +
            span * f * u * (u * speedAt(n - 1, i) - f * speedAt(n, i))
    }
}

private fun hand(p: FloatArray) = Offset(p[6] + 12 * sin(p[10]), p[7] - 12 * cos(p[10]))

internal val mittenRelease = hand(pose(SnowScene.Sweater.releaseMs / 1000f))

internal fun SceneArt.flake(x: Float, y: Float, r: Float, color: Color) =
    at(x, y) {
        repeat(6) { i ->
            at(angle = i * TURN / 6) {
                line(0f, 0f, 0f, r, color)
                line(-r * .3f, r * .5f, 0f, r * .72f, color)
                line(r * .3f, r * .5f, 0f, r * .72f, color)
            }
        }
    }

private fun SceneArt.stitched(x: Float, y: Float, r: Float, color: Color) {
    dot(x, y, r + 2, Color(0xFF551627))
    dot(x, y, r, color)
    repeat(36) {
        val b = it * TURN / 36
        line(
            x + (r - 4) * cos(b),
            y + (r - 4) * sin(b),
            x + (r + 1) * cos(b + .04f),
            y + (r + 1) * sin(b + .04f),
            Color(0xFF633129).copy(alpha = .54f),
            1.5f,
        )
    }
}

private fun SceneArt.glove(x: Float, y: Float, size: Float, angle: Float, side: Float) =
    at(x, y, angle, side * size, size) {
        box(-16f, 10f, 32f, 17f, scarf, 4f)
        box(-16f, 18f, 32f, 4f, cream)
        stitched(0f, 0f, 19f, wool)
        dot(-16f, 4f, 9f, wool)
        flake(0f, -1f, 11f, amber)
    }

private fun SceneArt.arm(x: Float, y: Float, ex: Float, ey: Float, hx: Float, hy: Float) {
    line(x, y, ex, ey, ink, 11f)
    line(ex, ey, hx, hy, ink, 10f)
    line(ex, ey - 2, hx, hy - 2, Color(0xFF875044), 3f)
}

/** The snowman without its arms: it only leans, so ScenePictures draws it once. */
internal fun SceneArt.snowmanBody() {
    stitched(0f, 52f, 64f, cream)
    stitched(0f, -32f, 49f, cream)
    for (i in 0..2) at(y = 39f + 27 * i) {
        dot(0f, 0f, 8f, ink)
        line(-3f, -2f, 3f, 2f, cream)
        line(3f, -2f, -3f, 2f, cream)
    }
    box(-49f, 4f, 98f, 21f, wool, 9f)
    box(-38f, 18f, 20f, 48f, wool, 5f)
    repeat(6) { box(-41f + 15 * it, 5f, 6f, 19f, amber, 2f) }
    repeat(3) { box(-38f, 30f + 12 * it, 20f, 4f, amber) }
    for (j in -1..1 step 2) {
        dot(17f * j, -36f, 5f, ink)
        dot(17f * j - 1, -38f, 1.6f, frost)
    }
    for (i in -2..2) dot(i * 7f, -10 - i * i * 1.3f, 2.3f, ink)
    path("M-3 -32L27 -23L-3 -21Z", Color(0xFFed7725))
    path("M-43 -58Q-27 -128 44 -94L55 -70Q28 -81 34 -56Z", wool)
    stitched(52f, -75f, 12f, cream)
    box(-47f, -69f, 91f, 16f, scarf, 7f)
    for (i in -38..42 step 9) line(i.toFloat(), -67f, i + 2f, -55f, cream, 3f)
}

internal fun SceneArt.yarnTile(height: Float) {
    val stroke = Stroke(2.1f, cap = StrokeCap.Round)
    at(sx = 1f, sy = height / 480) {
        stitches.forEach { (color, path) -> scope.drawPath(path, color, style = stroke) }
    }
}

internal fun SceneArt.snowman(width: Float, height: Float, shot: Float): Offset {
    at(y = -height * (1 - smooth(t / 1.37f))) {
        box(-width / 2, -height / 2, width, height, Color(0xFF64152a))
        for (i in 0 until ceil(width / YARN_TILE).toInt()) at(-width / 2 + YARN_TILE * i, -height / 2) {
            val yarn = pictures?.yarn
            if (yarn != null) yarn.draw(this) else yarnTile(height)
        }
        for (j in -1..1 step 2) {
            flake(j * 117f, -74f, 17f, cream)
            flake(j * 123f, 88f, 12f, cream)
            flake(j * 84f, -93f, 8f, amber)
        }
        val p = pose(t)
        val dx = p[1]
        val dy = p[2]
        val lean = p[3]
        arm(dx - 35, dy + 34, p[8] - 2, p[9] + 34, p[8], p[9])
        at(dx, 88 + dy, lean) { at(y = -88f) { pictures?.body?.draw(this) ?: snowmanBody() } }
        glove(p[8], p[9], .97f, .4f, -1f)
        arm(dx + 39 + 48 * sin(lean), dy + 37, p[4], p[5], p[6], p[7])
        glove(p[6], p[7], 1 + .32f * exp(-((t - 3.29f) / .14f).pow(2)), p[10], 1f)
        if (shot == 0f) {
            val ball = hand(p)
            snow(ball.x, ball.y, 22 + 7 * unit((t - 2.85f) / .41f), p[10])
        }
    }
    return mittenRelease
}
