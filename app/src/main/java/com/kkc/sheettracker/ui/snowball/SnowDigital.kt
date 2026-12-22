package com.kkc.sheettracker.ui.snowball

import androidx.compose.ui.graphics.Color
import kotlin.math.*

private val skull =
    listOf(
        "00111111100",
        "01111111110",
        "11111111111",
        "10001110001",
        "10001110001",
        "11110101111",
        "01111111110",
        "00100000100",
        "00101010100",
    )

internal fun SceneArt.terminal() {
    val green = Color(0xFF63ffac)
    repeat(19) { i ->
        val head = (t * (70 + 70 * noise(i)) + noise(i) * 500) % 550 - 240
        repeat(11) { j ->
            val digit = if ((i + j + (t * 7).toInt()) % 2 == 0) "0" else "1"
            text(
                digit,
                i * 18f - 160,
                head - j * 14,
                12f,
                if (j == 0) frost else green.copy(alpha = 1 - j / 11f),
            )
        }
    }
    box(-116f, -116f, 232f, 200f, green, 9f)
    box(-114f, -114f, 228f, 196f, Color(0xFF021a16), 8f)
    text("> frost.sh", -101f, -94f, 13f, green)
    text((100 * charge).toInt().toString() + "%", 65f, -94f, 13f, green)
    line(-115f, -84f, 115f, -84f, Color(0xFF23604e), 1f)
    at(y = -19 - 16 * charge) {
        skull.forEachIndexed { j, row ->
            row.forEachIndexed { i, v ->
                if (v == '1' && t > .6f + noise(j * 11 + i) * 1.2f) {
                    val x = (i - 5.5f) * 10 + if (j == 3) 4 * sin(32 * t) else 0f
                    val y = (j - 4) * 10f + if (j > 6) charge * 28 else 0f
                    box(x, y, 9.6f, 9.6f, if (j < 3) frost else green)
                }
            }
        }
    }
    repeat(11) { if (it / 11f < charge) box(-97f + it * 18, 61f, 14f, 6f, green) }
    repeat(3) { box(-114f, (t * 110 + it * 60) % 190 - 110, 228f, 2f, green.copy(alpha = .2f)) }
    glow(0f, 0f, 35 * charge, green)
}

internal fun SceneArt.cruiser(shot: Float) {
    repeat(102) { i ->
        val b = i * 2.4f
        val r = 15 + (noise(i) * 285 + t * 32 + charged(t) * 110) % 285
        val end = r + 2 + charge * charge * 12 + shot * 32
        line(
            r * cos(b),
            r * sin(b),
            end * cos(b),
            end * sin(b),
            if (i % 3 == 0) frost else Color(0xFFa5caff).copy(alpha = .53f),
            1f,
        )
    }
    val bank = (1 - unit(t / 2.3f)).pow(2)
    at(-90 * bank, -88 * bank, -.68f * bank + .025f * sin(t * 2), 1f, .95f + .05f * charge) {
        val hull =
            gradient(
                -40f,
                39f,
                Color(0xFFfaf6df),
                Color(0xFFadb5d0),
                Color(0xFF455070),
                Color(0xFF171b39),
            )
        val steel =
            gradient(
                -84f,
                -12f,
                Color(0xFFfff9ee),
                Color(0xFF929cbc),
                Color(0xFF283350),
                Color(0xFF111731),
            )
        for (side in -1..1 step 2) at(sx = side.toFloat(), sy = 1f) {
            glow(104f, -67f, 52f, Color(0xFF9174ff))
            path("M20 7L88 -38L96 -65L110 -57L99 -15L48 27Z", steel)
            path("M49 0L94 -36L88 -22L53 8Z", Color(0xFF9999ff))
            path("M82 -46L93 -85Q104 -100 117 -84L127 -44Q125 -26 103 -24Q81 -27 82 -46", steel)
            oval(104f, -47f, 22f, 18f, Color(0xFF17152b))
            oval(104f, -47f, 18f, 14f, Color(0xFFff9866))
            oval(104f, -47f, 14f, 11f, Color(0xFFad352e))
            glow(104f, -47f, 17f, Color(0xFFffb256))
            oval(104f, -49f, 10f, 4f, Color(0xFFfff6b1))
            repeat(4) { box(92f + it * 2, -68f - it * 4, 24f - it * 4, 2f, Color(0xFFb8beff)) }
            path("M0 -24Q81 -37 137 4L116 19L29 33L0 21Z", hull)
            path("M23 -17Q82 -23 133 4L113 10L53 2Z", Color(0xFF647393))
            path("M47 -11L104 -3L118 3L74 -2Z", Color(0xFFcfd8ea))
            path("M40 13L133 4L114 19L40 30Z", Color(0xFF21263e))
            repeat(14) {
                box(49f + 5 * it, 17 - it * .62f, 3f, 2f, if (it % 4 == 0) amber else frost)
            }
            val lamp = if (side < 0) Color(0xFFff635e) else Color(0xFF51ffc0)
            dot(134f, 4f, 2f, lamp)
            glow(134f, 4f, 7f, lamp)
        }
        oval(0f, -26f, 30f, 12f, hull)
        oval(0f, -31f, 17f, 6f, Color(0xFF9fafff))
        oval(0f, -32f, 13f, 3f, frost)
        path("M-62 0Q-49 -34 0 -29Q49 -34 62 0L31 39Q0 66 -31 39Z", hull)
        oval(0f, 7f, 52f, 28f, Color(0xFF242b46))
        oval(0f, 3f, 50f, 26f, hull)
        for (i in -7..7) box(
            i * 6f - 2,
            -16 + i * i * .17f,
            4f,
            2f,
            if (i % 3 == 0) amber else frost,
        )
        repeat(4) { ring(31f, it * TURN / 4 + .1f, 1.33f, panels[it], 3f) }
        dot(0f, 0f, 25f, Color(0xFF15172c))
        dot(0f, 0f, 19f, Color(0xFF494568))
        dot(0f, 0f, 16f, Color(0xFF0a1128))
        repeat(8) {
            ring(12 + 8 * (1 - charge), it * TURN / 8 + charged(t) * 2.6f, .48f, panels[it % 4], 3f)
        }
        glow(0f, 0f, 12 + 46 * charge, Color(0xFF90cbff))
        dot(0f, 0f, 3 + 11 * charge, frost)
    }
}

private fun SceneArt.window(w: Float, title: String) {
    box(4f, 5f, w, 78f, Color.Black.copy(alpha = .4f))
    box(0f, 0f, w, 78f, frost)
    box(2f, 2f, w - 2, 76f, Color.Gray)
    box(2f, 2f, w - 5, 73f, Color(0xFFc0c0c0))
    box(4f, 4f, w - 9, 20f, Color(0xFF000080))
    text(title, 9f, 19f, 12f, frost)
    box(w - 23, 7f, 14f, 14f, Color(0xFFcccccc))
    text("×", w - 20, 18f, 12f, Color.Black)
}

internal fun SceneArt.progressWindow(height: Float) =
    at(-92f, height / 2 - 107) {
        window(184f, "Incoming snowball")
        box(12f, 32f, 156f, 18f, Color(0xFF888888))
        repeat(16) {
            if (it < 16 * unit(t / 3.42f)) box(14 + it * 9.5f, 34f, 7f, 14f, Color(0xFF000080))
        }
    }

internal fun SceneArt.errorWindows() {
    for (i in 0..min(6, (t * 12).toInt())) at(-139f + i * 13, -105f + i * 21) {
        window(202f, "Snowball.exe")
        dot(23f, 48f, 12f, Color(0xFFc92c32))
        text("×", 17f, 54f, 19f, frost)
        text("Direct hit!", 45f, 54f, 16f, Color(0xFF000080))
    }
}
