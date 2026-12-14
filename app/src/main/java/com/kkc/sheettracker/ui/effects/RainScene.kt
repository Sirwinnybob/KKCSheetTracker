package com.kkc.sheettracker.ui.effects

import com.kkc.sheettracker.ui.theme.KKCRainEffect
import kotlin.math.min

/**
 * Gives a rain theme's [RainWater] the screen as it is this frame: the top header is the eave the
 * water drips from (the top edge of the screen when there is no portrait header, as in landscape),
 * and the navbar and every card ([themeEffectsLedge]) are ledges it lands on. The overlay works in
 * root pixels and the water in dp, so this converts. Pure Kotlin, so it is unit-tested.
 */
class RainScene(effect: KKCRainEffect, seed: Int = 7) {
    val water = RainWater(seed = seed, amount = effect.amount, wind = effect.wind)
    private val ledgeKeys = HashSet<Any>()
    private val seen = HashSet<Any>()

    /** Bottom of the eave in pixels, at the last [sync]: nothing of the rain is drawn above it. */
    var eaveBottomPx = 0f
        private set

    fun sync(
        widthPx: Float,
        heightPx: Float,
        density: Float,
        header: EffectsRect?,
        navBar: EffectsRect?,
        cards: Map<Any, EffectsLedge>
    ) {
        val d = density
        if (header != null) {
            water.setLedge(EAVE_KEY, header.left / d, header.top / d, header.right / d, header.bottom / d, 0f, eave = true)
            eaveBottomPx = header.bottom
        } else {
            water.setLedge(EAVE_KEY, 0f, -1f, widthPx / d, 0f, 0f, eave = true)
            eaveBottomPx = 0f
        }
        water.setSize(widthPx / d, heightPx / d, skyTop = eaveBottomPx / d)
        seen.clear()
        if (navBar != null) {
            val r = min(ThemeEffectsSimulation.NAVBAR_CORNER_DP, navBar.height / d / 2f)
            water.setLedge(NAV_KEY, navBar.left / d, navBar.top / d, navBar.right / d, navBar.bottom / d, r)
            seen.add(NAV_KEY)
        }
        for ((key, ledge) in cards) {
            val r = ledge.rect
            water.setLedge(key, r.left / d, r.top / d, r.right / d, r.bottom / d, ledge.cornerPx / d)
            seen.add(key)
        }
        val gone = ledgeKeys.filter { it !in seen }
        for (key in gone) {
            water.removeLedge(key)
            ledgeKeys.remove(key)
        }
        ledgeKeys.addAll(seen)
    }

    fun step(seconds: Float) = water.step(seconds)

    private companion object {
        val EAVE_KEY = Any()
        val NAV_KEY = Any()
    }
}
