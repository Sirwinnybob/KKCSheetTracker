package com.kkc.sheettracker.ui.snowball

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import kotlin.math.*

internal fun SceneArt.crescent(): Offset {
    val b = 2.1f + min(t, 3.22f) * 2.4f + gather * 3.1f
    val radius = 112 - 72 * gather
    val p = polar(b, radius)
    repeat(88) { i ->
        val star =
            polar(i * 2.4f + t * .32f, (65 + noise(i) * 180) * (1 - gather * .91f)) + p * gather
        star(star.x, star.y, 1 + 4 * noise(i + 7), if (i % 3 == 0) amber else frost)
    }
    at(angle = -.35f + .18f * sin(t * 2)) {
        glow(-36f, 0f, 147f, Color(0xFF7294ff).copy(alpha = .47f))
        path(
            "M41 -99A107 107 0 1 0 83 67C-34 95 -77 -43 41 -99",
            gradient(-103f, 106f, Color(0xFFfffbd2), Color(0xFFffe395), Color(0xFFd38750)),
        )
        val crater = Color(0xFFad692e).copy(alpha = .27f)
        dot(-60f, 26f, 12f, crater)
        dot(-64f, -15f, 6f, crater)
        dot(-31f, 69f, 8f, crater)
    }
    repeat(54) {
        val tail = polar(b - it * .023f, radius)
        dot(tail.x, tail.y, 5 - it * .09f, frost.copy(alpha = .54f))
    }
    glow(p.x, p.y, 45f, Color(0xFFbfe7ff))
    if (t <= 3.22f) snow(p.x, p.y, 6 + 14 * gather)
    return p
}

internal fun SceneArt.volcano() {
    glow(0f, -30f, 190f, Color(0xFFff6d33).copy(alpha = .4f))
    scope.drawCircle(
        gradient(-120f, 38f, Color(0xFFffe483), Color(0xFFff6141)),
        84f,
        Offset(44f, -35f),
    )
    repeat(5) { box(-50f, -45f + it * 15, 190f, 2f + it, Color(0xFF932e40)) }
    path("M-160 77L-111 29L-45 78L58 46L101 9L160 67V136H-160Z", Color(0xFF692744))
    repeat(45) { i ->
        val v = (t * .54f + noise(i)) % 1
        dot(
            (noise(i + 5) - .5f) * v * 178,
            -10 - v * 147,
            6 + v * 26,
            Color(0xFF54233d).copy(alpha = .47f),
        )
    }
    path("M-178 136L-65 37L-31 -8H31L71 48L175 136Z", Color(0xFF2c1e39))
    path(
        "M-31 -8H31L60 34L25 10L66 96L3 28L-19 62L-11 16L-72 73Z",
        gradient(-8f, 87f, Color(0xFFffda55), Color(0xFFff4923), Color(0xFF942332)),
    )
    oval(0f, -7f, 33f, 9f, amber)
    glow(0f, -8f, 30 + gather * 66, Color(0xFFff6d17))
    repeat(88) { i ->
        val v = (noise(i) + t * .8f) % 1
        dot(
            (noise(i + 50) - .5f) * v * 212,
            -8 - (40 + gather * 107) * sin(v * TURN / 2) + v * 50,
            1 + 3 * noise(i + 3),
            if (i % 2 == 0) Color(0xFFff854d) else amber,
        )
    }
}

internal fun SceneArt.sunrise(): Offset {
    val inhale = smooth((t - 1.7f) / 1.32f)
    val sneeze = smooth((t - 3f) / .22f)
    val puff = inhale - sneeze
    val y = 98 * (1 - smooth(t / .88f)) - 22 * puff + 17 * sneeze
    at(y = y, sx = 1 + puff * .12f, sy = 1 - puff * .08f) {
        glow(0f, 0f, 150f, Color(0xFFff9129).copy(alpha = .4f))
        repeat(16) { i ->
            at(angle = i * TURN / 16) {
                line(0f, 70f, 0f, 102 + 16 * sin(t * 4 + i) + puff * 18, amber, 9f)
            }
        }
        scope.drawCircle(
            gradient(-77f, 77f, Color(0xFFfff08c), Color(0xFFffb737), Color(0xFFff8133)),
            77f,
            Offset.Zero,
        )
        for (j in -1..1 step 2) {
            oval(j * 48f, 12f, 15f, 9f, Color(0xFFfa695b))
            if (inhale > .48f) {
                line(j * 40f, -25f, j * 20f, -16f, ink, 5f)
                line(j * 20f, -16f, j * 40f, -9f, ink, 5f)
            } else {
                oval(j * 31f, -16f, 6f, 11f, ink)
                dot(j * 31f - 2, -19f, 2f, frost)
            }
            repeat(4) {
                dot(j * (88f + it * 22), 76 + 9 * sin(it * 4f), 24f + it * 3, Color(0xFFffedcd))
            }
        }
        oval(0f, 24f, 9 + 14 * puff + 12 * sneeze, 7 + 20 * inhale, ink)
        oval(0f, 29 + 13 * inhale, 6 + 9 * inhale, 5f, Color(0xFFef6578))
    }
    return Offset(0f, y + 24)
}

internal fun SceneArt.butterfly() {
    val violet = Color(0xFFe5a2ff)
    repeat(80) { i ->
        val p = polar(i * 2.4f + t * .62f, 50 + 154 * noise(i))
        star(p.x, p.y, 1 + 5 * noise(i + 4), if (i % 3 == 0) frost else violet)
    }
    repeat(6) {
        glow(90 * sin(it * 18 + t), 70 * cos(it + t), 107f, Color(0xFFb65aff).copy(alpha = .27f))
    }
    val flap = .18f + .82f * abs(cos((3.22f - t) * (5 + 6 * gather)))
    at(y = 14 * sin(t * 4) * (1 - gather)) {
        for (j in -1..1 step 2) {
            at(sx = j * flap, sy = 1f) {
                path(
                    "M0 1C20 -81 151 -136 128 -56Q119 -4 65 12C124 59 62 135 24 84Q4 60 0 1",
                    gradient(
                        -94f,
                        96f,
                        Color(0xFFffc1f9),
                        Color(0xFF9f63f8),
                        Color(0xFF472692),
                        Color(0xFFe97ccc),
                    ),
                )
                repeat(6) {
                    line(4f, 4f, 111f - it * 12, -64f + it * 7, ink.copy(alpha = .42f))
                    line(5f, 8f, 32f + it * 7, 76f - it * 8, ink.copy(alpha = .42f))
                }
                repeat(2) {
                    val x = if (it == 0) 87f else 50f
                    val y = if (it == 0) -47f else 48f
                    val r = if (it == 0) 21f else 16f
                    dot(x, y, r, ink)
                    dot(x, y, r * .74f, Color(0xFF54c8f4))
                    dot(x, y, r * .46f, Color(0xFF45248f))
                    star(x, y, r * .43f, frost)
                }
                repeat(7) { dot(121f - it * 9, -65f + it * 12, 3f, frost) }
            }
            line(0f, -20f, j * 19f, -50f, ink, 3f)
            dot(j * 19f, -50f, 4f, amber)
        }
        oval(0f, 4f, 9f, 41f, ink)
        glow(0f, 0f, 48f, violet)
        repeat(40) {
            val p = polar(it * 2.4f + t * 3, (1 - gather) * 80 + 14)
            star(p.x, p.y, 4f, frost)
        }
    }
}
