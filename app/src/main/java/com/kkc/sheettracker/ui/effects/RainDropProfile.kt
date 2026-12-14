package com.kkc.sheettracker.ui.effects

import kotlin.math.max

/** A drop's local dimensions, measured along its motion and across it. */
internal class RainDropProfile(
    val front: Float,
    crossRadius: Float,
    pull: Float,
    skew: Float = 0f
) {
    val back = front * (1f + 0.36f * pull - 0.11f * skew)
    val bulb = front * (0.28f * pull + 0.14f * skew)
    val width = crossRadius / (1f + 0.22f * pull)
    val tailWidth = width * (OVAL_CONTROL - 0.34f * pull)
    val noseWidth = width * OVAL_CONTROL
    val rearControl = bulb - (back + bulb) * OVAL_CONTROL
    val frontControl = bulb + (front - bulb) * OVAL_CONTROL

    private companion object {
        const val OVAL_CONTROL = 0.55228475f
    }
}

/** Spreads a bead into a shallow cap on the top and curls it into a bulb underneath. */
internal class RainSurfaceProfile(volume: Float, normalY: Float, motion: Float, skew: Float) {
    val flatness = normalY.coerceIn(-1f, 0f).let { it * it }
    val hanging = normalY.coerceIn(0f, 1f).let { it * it }
    private val baseRadius = drawnRainRadius(volume) * 0.95f
    private val bulbRadius = hangingRadius(volume)
    private val pull = motion * (1f - hanging)
    private val stretch = 1f + 0.35f * pull
    private val roundedLength = baseRadius * 1.18f * stretch
    private val roundedWidth = baseRadius * 0.92f / stretch
    private val footprint = baseRadius * (1.65f + 0.23f * (volume / 10f).coerceIn(0f, 1f))
    private val length = roundedLength * (1f - flatness - hanging) + footprint * flatness + bulbRadius * hanging
    private val width = roundedWidth * (1f - flatness - hanging) + baseRadius * 0.69f * flatness + bulbRadius * hanging
    val contour = RainDropProfile(length, width, pull, skew * flatness)
    private val lift = contour.width * 0.72f * (1f - flatness - hanging) + hangingBulbOffset(volume) * hanging

    /** On a flat surface the entire underside lies at contact height. */
    fun heightAt(outward: Float): Float {
        val height = lift + outward
        return height * (1f - flatness) + max(0f, height) * flatness
    }
}
