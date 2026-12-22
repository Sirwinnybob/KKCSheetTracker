package com.kkc.sheettracker.ui.snowball

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import kotlin.math.*

/** How far the palm is pulled down: hauled back slowly, let go, then it whips past upright. */
private fun palmBend(t: Float): Float {
    val snap = unit((t - 2.93f) / .29f)
    return smooth((t - .91f) / 2.02f) - snap * snap - whip(t - 3.22f, 6.9f, 15f, 5f)
}

internal fun SceneArt.palm(): Offset {
    dot(-69f, -66f, 49f, Color(0xFFffce75))
    glow(-69f, -66f, 87f, Color(0xFFffdc7d).copy(alpha = .4f))
    path(
        "M-160 36H160V164H-160Z",
        gradient(36f, 164f, Color(0xFF1daeb5), Color(0xFF0a5068), Color(0xFF0c304b)),
    )
    repeat(32) { i ->
        box(
            noise(i) * 300 - 160 + sin(t * 3 + i) * 8,
            42 + 100 * noise(i + 3),
            15 + 24 * noise(i + 5),
            2f,
            Color(0xFFb9f6ec),
        )
    }
    oval(0f, 136f, 146f, 29f, Color(0xFFffe199))
    oval(10f, 145f, 139f, 20f, Color(0xFFdfac63))
    val bend = palmBend(t)
    val crown = Offset(24 - 114 * bend, -58 + 73 * bend)
    // The leaves trail behind the trunk.
    val trail = .7f * (bend - palmBend(t - .07f))
    for (i in 0..28) {
        val v = i / 28f
        val x = 35 + (crown.x - 35) * v * v + 28 * sin(v * TURN / 2)
        val y = 121 + (crown.y - 121) * v
        dot(x, y, 13 - 6 * v, Color(0xFF7b432c))
        oval(x, y - 2, 12 - 6 * v, 5f, Color(0xFFce8d47))
    }
    at(crown.x, crown.y, -.7f * bend) {
        repeat(7) { i ->
            at(angle = -2.89f + i * .74f + trail + .035f * sin(t * 2.3f + i)) {
                path(
                    "M0 0Q47 -53 110 3Q62 -7 0 0",
                    if (i % 2 == 0) Color(0xFF0e906d) else Color(0xFF23c896),
                )
                line(0f, 0f, 61f, -13f, Color(0xFF8bec8a))
            }
        }
        dot(20f, 10f, 13f, Color(0xFF69432b))
        dot(-16f, 11f, 12f, Color(0xFFa56737))
        if (t <= 3.22f) {
            dot(0f, 25f, 23f, Color(0xFF78432d))
            dot(-8f, 31f, 3f, ink)
            dot(4f, 35f, 3f, ink)
            for (i in -3..3) snow(i * 6f, 14 + i * i * .8f, 9f)
        }
    }
    // The snowball leaves from where the trunk was at the shot, not from where it whips to.
    return if (t <= 3.22f) crown + Offset(0f, 25f) else Offset(24f, -33f)
}

internal fun SceneArt.shell() {
    repeat(44) { i ->
        val x = noise(i) * 320 - 160 + 8 * sin(t * 3 + i)
        val y = 230 - (noise(i + 50) * 480 + t * 64) % 480
        val r = 2 + 5 * noise(i + 9)
        dot(x, y, r, Color(0xFF50eaff).copy(alpha = .26f))
        dot(x - r * .34f, y - r * .3f, r * .26f, frost)
    }
    at(y = 44f, sx = 1f, sy = .14f + .86f * settle((t - .65f) / 1.25f, .9f)) {
        for (i in -5..5) at(angle = i * .255f) {
            val h = 144 - i * i * 1.6f
            oval(
                0f,
                -h / 2,
                22f,
                h / 2,
                gradient(
                    -h,
                    0f,
                    Color(0xFFdbffff),
                    Color(0xFF33d5e2),
                    Color(0xFF176398),
                    Color(0xFF142950),
                ),
            )
            oval(
                -3f,
                -h / 2,
                14f,
                h / 2 - 4,
                gradient(
                    -h,
                    0f,
                    Color(0xFFf3d1ff),
                    Color(0xFF897cda),
                    Color(0xFF344487),
                    Color(0xFF092d56),
                ),
            )
            oval(-9f, -h * .66f, 2f, h * .23f, frost.copy(alpha = .45f))
        }
    }
    oval(0f, 49f, 114f, 34f, Color(0xFF59e3ee))
    oval(0f, 46f, 110f, 29f, Color(0xFF123455))
    val lip = gradient(-15f, 15f, Color(0xFFdbffff), Color(0xFF4cb4cc), Color(0xFF13345d))
    for (i in -5..5) at(i * 18f, 67 - i * i * .91f, -i * .15f) { oval(0f, 0f, 22f, 15f, lip) }
    at(y = 16f, sx = 1f, sy = .36f) {
        repeat(3) { ring(76f + 10 * it, t * 3 + it * 2, 1.9f, Color(0xFF54ecff), 4f) }
    }
    glow(0f, 0f, 68f, Color(0xFF54ecff))
    // The pearl is what gets fired, so it is gone from the shell right after.
    val r = (5 + smooth(charge) * 29) * (1 - smooth(since(SnowScene.Ocean) / .07f))
    if (r > .5f) {
        scope.drawCircle(
            gradient(-r, r, Color.White, Color(0xFFbfffff), Color(0xFF64bbf5), Color(0xFFdbaef2)),
            r,
            Offset.Zero,
        )
        dot(-r * .32f, -r * .42f, r * .21f, frost)
    }
}

internal const val FIR_ROWS = 3
private val firColors = listOf(Color(0xFF52777d), Color(0xFF2e5961), Color(0xFF103c43))

/** Just above the tallest tree row [j] can have. */
internal fun firRowTop(j: Int) = 215f + j * 16 - (255 - j * 24) - 2

/** One row of far trees. They stand still, so ScenePictures draws each row once. */
internal fun SceneArt.firRow(j: Int, width: Float, color: Color) {
    for (i in 0..(width / 24).toInt() + 2) {
        val h = 110 + 145 * noise(i + 20 * j) - j * 24
        at(i * 24 - width / 2 - 20 + noise(i + 42 * j) * 18, 215f + j * 16, sx = h / 185) {
            path(
                "M0 -184L-8 -146L-3 -148L-15 -119L-7 -121L-19 -91L-9 -96L-24 -62L-13 -68L-28 -31L-16 -36L-32 0H32L16 -36L28 -31L13 -68L24 -62L9 -96L19 -91L7 -121L15 -119L3 -148L8 -146Z",
                color,
            )
        }
    }
}

internal const val SPRIGS = 30
private val needles = listOf(Color(0xFF082f29), Color(0xFF145747), Color(0xFF37816b), Color(0xFF75b295))

internal fun sprigLength(i: Int) = 28 + 36 * noise(i + 2)

/** One sprig of the near branch. It swings as a whole, so ScenePictures draws each one once. */
internal fun SceneArt.sprig(i: Int) {
    val length = sprigLength(i)
    line(0f, 0f, length, 0f, Color(0xFF594632))
    repeat(24) { j ->
        val x = j * length / 24
        val l = (6 + 12 * noise(j + i)) * (1 - j / 38f)
        line(x, 0f, x + l, if (j % 2 == 0) -l else l, needles[j % 4], 1.8f)
    }
    if (i % 3 == 0) oval(length, 4f, 2.7f, 4.5f, Color(0xFFa9dce8))
}

internal fun SceneArt.fir(width: Float, height: Float, shot: Float) {
    val load = unit((t - .85f) / 2.28f)
    val snap = unit((t - 3.13f) / .29f)
    val bend = load * load * 65 - 65 * snap * snap - 30 * sin(shot * TURN * .75f) * (1 - shot)
    val half = width / 2
    scope.drawRect(
        gradient(
            -240f,
            240f,
            Color(0xFF173849).copy(alpha = .46f),
            Color(0xFF9ec4cd).copy(alpha = .64f),
            Color(0xFF102d39),
        ),
        Offset(-half, -height / 2),
        androidx.compose.ui.geometry.Size(width, height),
    )
    repeat(FIR_ROWS) { j ->
        val row = pictures?.firs?.getOrNull(j)
        if (row != null) row.draw(this, firColors[j]) else firRow(j, width, firColors[j])
        repeat(5) { i ->
            at(
                half * .78f * sin(i * 8 + t * .23f),
                64 + j * 60 + 17 * sin(i.toFloat()),
                sx = width / 320,
                sy = .23f,
            ) {
                glow(0f, 0f, 145f, Color(0xFFd3efef).copy(alpha = .4f))
            }
        }
    }
    repeat(100) { i ->
        val y = (noise(i) * height + t * 350) % height - height / 2
        val x = (noise(i + 99) - .5f) * (width + 100) - y * .15f
        line(x, y, x - 3, y + 17, Color(0xFFdcebff).copy(alpha = .38f), 1.5f)
    }
    fun branch(f: Float) = Offset(-177 + 298 * f, 84 - 116 * f + 34 * f * f + bend * f / .594f)
    val base = branch(0f)
    line(-half - 20, 85f, base.x, base.y, Color(0xFF281e1d), 15f)
    repeat(60) { i ->
        val p = branch(i / 60f)
        val q = branch((i + 1) / 60f)
        line(p.x, p.y, q.x, q.y, Color(0xFF281e1d), 15 - i * .21f)
        line(p.x, p.y - 3, q.x, q.y - 3, Color(0xFF906751), 5 - i * .08f)
    }
    repeat(SPRIGS) { i ->
        val p = branch(i / 31f)
        val angle = (if (i % 2 == 0) -1 else 1) * (.46f + noise(i) * .75f) + bend * .004f - .25f
        at(p.x, p.y, angle) {
            val picture = pictures?.sprigs?.getOrNull(i)
            if (picture != null) picture.draw(this) else sprig(i)
        }
    }
    repeat(38) { i ->
        val p = branch(noise(i + 22))
        dot(p.x, p.y - 7, 1 + load * (3 + 7 * noise(i + 5)), frost)
        if (snap > 0f) {
            val z = snap + shot
            dot(
                p.x + z * (noise(i) * 115 - 55),
                p.y - z * 100 * noise(i + 1) + shot * shot * 128,
                1 + 3 * noise(i + 40),
                frost,
            )
        } else if (i % 3 == 0)
            oval(p.x, p.y + ((t * .68f + noise(i)) % 1).pow(2) * 135, 1.7f, 3.8f, Color(0xFFc7efff))
    }
    val r = 5 + load * 29
    if (shot == 0f) snow(0f, branch(.594f).y - r, r, -.3f * load)
}
