package com.kkc.sheettracker.ui.snowball

import kotlin.math.exp
import kotlin.math.max
import kotlin.math.sin

/*
 * How things move in the themed scenes: plain functions of time, so any frame can be drawn alone.
 *
 * To speed something up over time, never write `t * speed(t)`: the whole angle is rescaled every
 * frame, so it races, stalls or runs backwards. Add up the speed instead ([gathered], [charged]).
 * Kept in step with the other app's copy of this file.
 */

/** Seconds since [scene] fired; 0 before that. */
internal fun SceneArt.since(scene: SnowScene) = max(0f, t - scene.releaseMs / 1000f)

/** Distance covered by something whose speed follows [smooth] up to 1 and then stays there. */
internal fun smoothTravel(x: Float): Float {
    val u = unit(x)
    return u * u * u * (1 - u / 2) + max(0f, x - 1)
}

/** Seconds of full speed covered by [t] for a speed that follows [SceneArt.gather]. */
internal fun gathered(t: Float) = 2.15f * smoothTravel((t - 1f) / 2.15f)

/** The same for a speed that follows [SceneArt.charge]. */
internal fun charged(t: Float): Float {
    val c = unit((t - 1.32f) / 2.1f)
    return 1.05f * c * c + max(0f, t - 3.42f)
}

/** 0 to 1, going a little past 1 before it comes to rest. */
internal fun settle(x: Float, over: Float = 1.2f): Float {
    val u = unit(x) - 1
    return 1 + u * u * ((over + 1) * u + over)
}

/** 0 to 1, fast at first: something thrown out that the air slows down. */
internal fun burst(x: Float) = 1 - (1 - unit(x)) * (1 - unit(x))

/** Recoil, [s] seconds after the shot: all the way back in 0.06 s, then an easy return. */
internal fun kick(s: Float): Float {
    val x = s / .06f
    return if (x <= 0f) 0f else x * exp(1 - x)
}

/** Swing of something springy that passes its rest position at [speed] per second. */
internal fun whip(s: Float, speed: Float, freq: Float, damp: Float) =
    if (s <= 0f) 0f else speed / freq * sin(freq * s) * exp(-damp * s)

/** Extra turn, [s] seconds after the drive stops, of a wheel that was turning at [speed]. */
internal fun coast(s: Float, speed: Float, drag: Float) =
    if (s <= 0f) 0f else speed / drag * (1 - exp(-drag * s))
