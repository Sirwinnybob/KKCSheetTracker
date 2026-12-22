package com.kkc.sheettracker.ui.snowball

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import kotlin.math.*

private val globe = Path().apply { addOval(Rect(Offset(0f, -13f), 116f)) }

internal fun SceneArt.village(shot: Float) {
    at(angle = .095f * sin(19 * t) * gather * (1 - shot)) {
        scope.drawCircle(
            gradient(-130f, 100f, Color(0xFF245a95), Color(0xFF122c5b), Color(0xFF92dcf7)),
            119f,
            Offset(0f, -13f),
        )
        at {
            canvas.clipPath(globe)
            dot(46f, -77f, 19f, Color(0xFFffefa9))
            glow(46f, -77f, 42f, Color(0xFFffefa9).copy(alpha = .4f))
            path("M-130 0L-72 -65L-44 -33L-20 -58L60 5L92 -32L128 8V90H-130Z", Color(0xFF4775a4))
            oval(0f, 87f, 156f, 65f, Color(0xFFcedfff))
            for (j in -1..1 step 2) repeat(3) { i ->
                at(j * (67f + i * 16), 33f + i * 6, sx = .8f, sy = if (i == 1) .7f else 1f) {
                    path(
                        "M0 -90L-17 -52H-9L-23 -25H-13L-28 0H28L13 -25H23L9 -52H17Z",
                        Color(0xFF0d4752),
                    )
                    path("M0 -90L-17 -52L0 -64L17 -52Z", frost)
                }
            }
            for (j in -1..1) at(
                j * 49f,
                42f + abs(j) * 10,
                sx = if (j == 0) 1f else .76f,
                sy = if (j == 0) 1.2f else .76f,
            ) {
                box(-23f, -41f, 46f, 43f, if (j == 0) Color(0xFF694171) else Color(0xFFaf4851))
                path("M-31 -39L0 -71L31 -39Z", frost)
                path("M-23 -40L0 -61L23 -40Z", Color(0xFF9a5366))
                for (x in -15..15 step 30) {
                    box(x - 4f, -30f, 8f, 12f, amber)
                    glow(x.toFloat(), -24f, 15f, amber.copy(alpha = .33f))
                }
                box(-6f, -21f, 12f, 23f, Color(0xFF472945), 3f)
                dot(0f, -48f, 4f, amber)
            }
            oval(4f, 86f, 122f, 33f, frost)
            repeat(100) { i ->
                val p = polar(i * 2.4f + gathered(t) * 5, 110 * noise(i))
                dot(p.x, p.y - 13, 1 + 2 * noise(i + 9), frost)
            }
        }
        at(y = -13f) {
            ring(117f, 0f, TURN, Color(0xFFd6fcff), 3f)
            ring(107f, 3.48f, .78f, frost.copy(alpha = .67f), 7f)
            ring(109f, .08f, .57f, frost.copy(alpha = .6f), 3f)
        }
        path(
            "M-89 77H89V116H-89Z",
            gradient(77f, 116f, Color(0xFFefbb73), Color(0xFF7a3042), Color(0xFF32162b)),
        )
        box(-97f, 110f, 194f, 9f, amber, 4f)
        for (i in -3..3) star(i * 22f, 95f, 7f, amber)
        if (t > 2.77f)
            repeat(7) { i ->
                at(angle = i * TURN / 7) {
                    val h = burst((t - 2.77f) * 3) * 107
                    line(0f, 0f, h * .52f, 10f, frost)
                    line(h * .52f, 10f, h, -6f, frost, 1.4f)
                }
            }
    }
}
