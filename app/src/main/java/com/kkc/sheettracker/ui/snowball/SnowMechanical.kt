package com.kkc.sheettracker.ui.snowball

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import kotlin.math.*

internal fun SceneArt.candyCannon() {
    val brass =
        gradient(
            -90f,
            90f,
            Color(0xFFfff3ad),
            Color(0xFFcf8733),
            Color(0xFFffdc83),
            Color(0xFF9a5129),
        )
    // Everything that spins up for the shot runs down after it.
    val fired = since(SnowScene.Peppermint)
    val wheels = t + charge * charge * 8 + coast(fired, 7.6f, 5f)
    val drum = t * .65f + charge.pow(3) * 10 + coast(fired, 14.3f, 5f)
    for (side in -1..1 step 2) at(side * 93f, 25f, side * wheels) {
        repeat(12) { i -> at(angle = i * TURN / 12) { box(-6f, -40f, 12f, 16f, amber, 2f) } }
        scope.drawCircle(brass, 33f, Offset.Zero)
        dot(0f, 0f, 26f, Color(0xFF871931))
        scope.drawCircle(brass, 18f, Offset.Zero)
        dot(0f, 0f, 7f, Color(0xFF56243c))
    }
    scope.drawCircle(brass, 92f, Offset.Zero)
    dot(0f, 0f, 85f, Color(0xFFfff7df))
    repeat(12) { i ->
        at(angle = drum + i * TURN / 12) {
            path("M0 0Q43 -19 85 0A85 85 0 0 1 82 22Q54 0 0 0", Color(0xFFd61e42))
            dot(0f, -88f, 2f, frost)
        }
    }
    ring(81f, 3.6f, 1.6f, frost.copy(alpha = .54f), 5f)
    scope.drawCircle(brass, 54f, Offset.Zero)
    dot(0f, 0f, 45f, Color(0xFF57142e))
    dot(0f, 0f, 37f, Color(0xFF270b25))
    repeat(6) { i ->
        at(angle = i * TURN / 6) {
            at(y = -smooth(charge) * 28) {
                path(
                    "M-17 -30L18 -30L0 1Z",
                    if (i % 2 == 0) Color(0xFFffdeca) else Color(0xFFef3850),
                )
            }
        }
    }
    glow(0f, 0f, 45 * charge, Color(0xFFffb492))
}

internal fun SceneArt.alarm() {
    val brass =
        gradient(
            -108f,
            91f,
            Color(0xFFfff2af),
            Color(0xFFffbd37),
            Color(0xFF995218),
            Color(0xFFffdc73),
        )
    val open = smooth((t - 2.85f) / .37f)
    // It hops as it rings, and holds still while the face opens.
    at(y = -7 * gather * (1 - open) * abs(sin(t * 24)), angle = .077f * gather * sin(t * 48)) {
        for (side in -1..1 step 2) {
            line(side * 41f, 66f, side * 65f, 107f, amber, 14f)
            line(side * 42f, -53f, side * 70f, -89f, amber, 7f)
            at(side * 68f, -79f, side * .63f + gather * .24f * sin(t * 48)) {
                dot(0f, -35f, 7f, amber)
                path("M-41 1A41 36 0 0 1 41 1Z", brass)
                box(-44f, -4f, 88f, 9f, ink, 4f)
            }
            if (gather > .4f)
                at(side * 72f, -79f, sx = side.toFloat(), sy = 1f) {
                    ring(52f, -.6f, 1.2f, amber, 3f)
                    ring(63f, -.45f, .9f, frost, 2f)
                }
        }
        val hammer = 17 * sin(t * 48) * gather
        line(0f, -75f, hammer, -115f, amber, 6f)
        dot(hammer, -115f, 10f, ink)
        scope.drawCircle(brass, 94f, Offset.Zero)
        dot(0f, 0f, 81f, ink)
        dot(0f, 0f, 76f, Color(0xFFfff3cd))
        repeat(60) { i ->
            val b = i * TURN / 60
            val end = if (i % 5 == 0) 59f else 66f
            line(
                70 * cos(b),
                70 * sin(b),
                end * cos(b),
                end * sin(b),
                ink,
                if (i % 5 == 0) 4f else 1f,
            )
        }
        line(0f, 0f, 54 * sin(gather * TURN), -54 * cos(gather * TURN), ink, 5f)
        line(0f, 0f, -24f, 32f, ink, 8f)
        dot(0f, 0f, 8f, Color(0xFFaf2926))
        val aperture = 54 * open
        if (aperture > 2) {
            dot(0f, 0f, aperture, ink)
            ring(aperture, 0f, TURN, amber, 4f)
        }
    }
}

internal fun SceneArt.plunger() {
    // A short lift first, then it is slammed down and rattles.
    val press = unit((t - 1.73f) / .34f)
    val rattle = (t - 2.07f).let { if (it > 0f) 8 * abs(sin(it * 22)) * exp(-it * 9) else 0f }
    at(y = -11 * smooth((t - 1.38f) / .3f) + 75 * press * press - rattle) {
        box(-110f, -93f, 13f, 80f, Color(0xFFbbc2d4))
        box(-146f, -105f, 86f, 21f, Color(0xFFb23022), 7f)
        line(-139f, -102f, -69f, -102f, Color(0xFFffb056), 4f)
    }
    box(-144f, -22f, 86f, 91f, Color(0xFF8d2b28), 6f)
    path("M-140 -17H-62V62H-140Z", gradient(-17f, 62f, Color(0xFFf76448), Color(0xFFae1b2a)))
    repeat(4) { dot(-133f + 64 * (it % 2), -9f + 62 * (it / 2), 3f, ink) }
    path("M-99 -6L-120 25H-104L-110 52L-83 16H-100L-90 -6", amber)
    val burn = unit((t - 2.07f) / 1.15f)
    for (i in 0..95) {
        val v = i / 95f
        val x = -61 + 132 * v
        val y = 49 + 69 * sin(v * TURN / 2) - 47 * v
        dot(x, y, 4f, if (v < burn) Color(0xFF351526) else Color(0xFFdcad74))
        if (t >= 2.07f && i == (burn * 95).toInt()) {
            glow(x, y, 28f, Color(0xFFffbf37))
            repeat(12) { j ->
                val b = j * 2.4f + t * 14
                line(x, y, x + 22 * cos(b), y + 22 * sin(b), frost)
            }
        }
    }
    val fear = if (t < 3.22f) burn * burn * burn * 2.2f else 0f
    at(68f + fear * sin(t * 71), -15f + fear * sin(t * 83), .17f) {
        for (i in -2..2) at(i * 24f, abs(i) * 9f) {
            path(
                "M-13 -65H13V58H-13Z",
                gradient(-71f, 58f, Color(0xFFff6544), Color(0xFFbd1727), Color(0xFF71132d)),
            )
            oval(0f, -65f, 12f, 7f, Color(0xFFffab7a))
            box(-9f, -55f, 3f, 96f, Color(0xFFff8266))
        }
        box(-62f, -32f, 124f, 16f, ink, 3f)
        box(-62f, 25f, 124f, 16f, ink, 3f)
        box(-33f, -15f, 66f, 36f, amber, 5f)
        text("BOOM", -28f, 9f, 18f, ink)
    }
}
