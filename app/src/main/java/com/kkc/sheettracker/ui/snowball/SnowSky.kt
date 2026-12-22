package com.kkc.sheettracker.ui.snowball

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import kotlin.math.*

/**
 * The moon's snowball as a gravity assist, the way a rocket uses a planet: it drifts in from the
 * side, falls round the moon once, faster and faster, and comes out from behind it heading straight
 * at the viewer. The path is in depth as well as across the screen. Just past the edge of the moon the
 * orbit already points out of the screen, so it only has to stop turning there: same way, same speed.
 */
internal class MoonSling(private val target: Offset) {
    /** Where it is on the screen, how far in front of the moon ([z] below 0 is behind), how much closer. */
    class Spot(val at: Offset, val z: Float, val scale: Float)

    private val fires = SnowScene.Moon.releaseMs / 1000f
    private val flight = STATION_APPROACH_MS / 1000f - fires
    // Comes out on the target's side, and crosses the moon rising or falling towards it.
    val side = if (target.x < 0f) -1f else 1f
    val rise = if (target.y > 0f) 1f else -1f
    // Where it stops circling, and how far it would go from there in the time the flight takes.
    private val leave = circling(fires)
    private val earlier = circling(fires - .002f)
    private val across = (leave.at - earlier.at) * (flight / .002f)
    private val closing = (leave.z - earlier.z) * (flight / .002f) / (DEPTH - leave.z)

    private fun fallen(t: Float) = unit((t - ARRIVES) / (fires - ARRIVES))

    /** Angle round the moon: 0 at the edge it leaves by, 90 degrees in front, -90 behind. */
    fun angle(t: Float): Float {
        val left = fires - t
        return PAST - SLOW * left - (TOP - SLOW) * (fires - ARRIVES) / 4 * (1 - fallen(t).pow(4))
    }

    private fun circling(t: Float): Spot {
        val a = angle(t)
        val r = ORBIT + 110 * (1 - fallen(t)).pow(2)
        val z = r * sin(a) * sqrt(1 - TILT * TILT)
        val scale = EYE / (EYE - z)
        val x = side * r * cos(a) * cos(ROLL)
        val y = rise * r * (sin(a) * TILT - cos(a) * sin(ROLL))
        return Spot(Offset(x, y) * scale, z, scale)
    }

    fun spot(t: Float): Spot {
        if (t <= fires) return circling(t)
        val u = unit((t - fires) / flight)
        val v = 1 - u
        val z = leave.z + (DEPTH - leave.z) * (closing * u + (1 - closing) * u * u)
        val at =
            leave.at * (v * v * (1 + 2 * u)) +
                across * (u * v * v) +
                target * (u * u * (3 - 2 * u)) -
                (target - leave.at) * (1.2f * u * u * v)
        return Spot(at, z, EYE / (EYE - z))
    }

    /** It fades up out of the distance at first; after that only getting closer makes it bigger. */
    fun radius(t: Float, scale: Float) = 13.5f * smooth((t - ARRIVES) / .4f) * scale

    companion object {
        const val ARRIVES = .55f
        /** Just clear of the moon, which is 107 across the middle. */
        private const val ORBIT = 125f
        private const val TILT = .35f
        private const val ROLL = .36f
        /** Lets go this far past the edge, where curving in cancels the push outwards of getting closer. */
        private const val PAST = .24f
        /** Radians a second as it arrives and as it leaves. */
        private const val SLOW = .55f
        const val TOP = 7.5f
        /** How far the viewer's eye is from the moon, and how far the snowball gets: 22 times as big. */
        private const val EYE = 520f
        private const val DEPTH = EYE * (1 - 1 / 22f)
    }
}

/** The parts of the snowball's streak, sparks and body that are behind the moon, or in front of it. */
private fun SceneArt.slungBall(sling: MoonSling, behind: Boolean) {
    val now = sling.spot(t)
    val r = sling.radius(t, now.scale)
    for (i in 63 downTo 0) {
        val then = t - i * .0042f
        val tail = sling.spot(then)
        if (tail.z < 0f != behind) continue
        val near = 1 - i / 64f
        val size = sling.radius(then, tail.scale) * .8f * near
        dot(tail.at.x, tail.at.y, size, frost.copy(alpha = .3f * near))
    }
    repeat(34) { i ->
        val age = (noise(i) + t * 1.7f) % 1
        val then = t - age * .42f
        val spark = sling.spot(then)
        if (spark.z < 0f != behind) return@repeat
        val size = sling.radius(then, spark.scale)
        val drift = polar(i * 2.4f, size * (.4f + 1.5f * age * noise(i + 9)))
        star(
            spark.at.x + drift.x,
            spark.at.y + drift.y,
            size * (.12f + .3f * noise(i + 7)) * (1 - age),
            if (i % 3 == 0) amber else frost,
        )
    }
    if (now.z < 0f != behind) return
    glow(now.at.x, now.at.y, r * 2.2f, Color(0xFFbfe7ff))
    snow(now.at.x, now.at.y, r, sling.angle(t) * .5f)
}

/** Deep space over the whole screen, whatever its shape. */
internal fun SceneArt.nightSky(width: Float, height: Float) {
    val dusk = smooth(t / .6f)
    scope.drawRect(
        gradient(
            -height / 2,
            height / 2,
            Color(0xFF080c26),
            Color(0xFF151c4c),
            Color(0xFF2a3575),
        ),
        Offset(-width / 2, -height / 2),
        androidx.compose.ui.geometry.Size(width, height),
        alpha = dusk,
    )
    repeat(150) { i ->
        val x = (noise(i) - .5f) * width
        val y = (noise(i + 131) - .5f) * height
        val twinkle = dusk * (.65f + .35f * sin(t * (1.5f + 3 * noise(i + 60)) + i))
        val color = if (i % 5 == 0) amber else frost
        if (i % 6 == 0) star(x, y, (3 + 4 * noise(i + 7)) * twinkle, color)
        else dot(x, y, .5f + 1.1f * noise(i + 7), color.copy(alpha = twinkle))
    }
}

internal fun SceneArt.moonAssist(sling: MoonSling) {
    glow(-36f * sling.side, 0f, 170f, Color(0xFF7294ff).copy(alpha = .4f))
    slungBall(sling, behind = true)
    // The open side faces where the snowball comes round, so only the bright part ever covers it.
    val open = if (sling.rise < 0f) .68f else -.2f
    at(angle = sling.side * (open + .08f * sin(t * 1.3f)), sx = sling.side, sy = 1f) {
        path(
            "M41 -99A107 107 0 1 0 83 67C-34 95 -77 -43 41 -99",
            gradient(-103f, 106f, Color(0xFFfffbd2), Color(0xFFffe395), Color(0xFFd38750)),
        )
        val crater = Color(0xFFad692e).copy(alpha = .27f)
        dot(-60f, 26f, 12f, crater)
        dot(-64f, -15f, 6f, crater)
        dot(-31f, 69f, 8f, crater)
    }
    slungBall(sling, behind = false)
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
            Color(0xFF54233d).copy(alpha = .47f * min(1f, v * 7) * (1 - v * v)),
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
            (1 + 3 * noise(i + 3)) * (1 - v * v * v),
            if (i % 2 == 0) Color(0xFFff854d) else amber,
        )
    }
}

internal fun SceneArt.sunrise(): Offset {
    val inhale = smooth((t - 1.7f) / 1.32f)
    val sneeze = smooth((t - 3f) / .22f)
    val puff = inhale - sneeze
    val y = 98 * (1 - smooth(t / .88f)) - 22 * puff + 17 * sneeze
    // The head bobs on after the sneeze; the snowball has already left from [y].
    val nod = whip(since(SnowScene.Sun), 190f, 19f, 7f)
    at(y = y + nod, sx = 1 + puff * .12f, sy = 1 - puff * .08f) {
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
    // Beats faster and faster and is wide open at the shot. The body lifts on each downstroke.
    val beat = 5 * (t - 3.22f) + 6 * (gathered(t) - gathered(3.22f))
    val flap = .18f + .82f * cos(beat).pow(2)
    at(y = 14 * sin(t * 4) * (1 - gather) + 5 * sin(2 * beat)) {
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
