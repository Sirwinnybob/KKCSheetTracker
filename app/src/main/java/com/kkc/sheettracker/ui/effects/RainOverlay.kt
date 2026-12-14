package com.kkc.sheettracker.ui.effects

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import kotlin.math.min

/**
 * Rain, all below the header's bottom edge: streaks pass behind the cards, the navbar and shielded
 * content; the near streaks, beads, runs and drops are drawn over the cards (never over shielded
 * content such as PDFs). The water lives in dp, so it is drawn scaled by the density.
 */
internal fun DrawScope.drawRain(
    rain: RainScene,
    anchors: ThemeEffectsAnchors,
    darkTheme: Boolean,
    behind: Path,
    shielded: Path,
    drops: Path
) {
    val style = if (darkTheme) RainStyleDark else RainStyleLight
    val d = density
    val water = rain.water
    behind.reset()
    shielded.reset()
    for (ledge in anchors.ledges.values) {
        val r = ledge.rect
        behind.addRoundRect(RoundRect(r.left, r.top, r.right, r.bottom, CornerRadius(ledge.cornerPx, ledge.cornerPx)))
    }
    anchors.navBar?.let { bar ->
        val r = min(ThemeEffectsSimulation.NAVBAR_CORNER_DP * d, bar.height / 2f)
        behind.addRoundRect(RoundRect(bar.left, bar.top, bar.right, bar.bottom, CornerRadius(r, r)))
    }
    for (s in anchors.shields) {
        behind.addRect(Rect(s.left, s.top, s.right, s.bottom))
        shielded.addRect(Rect(s.left, s.top, s.right, s.bottom))
    }
    clipRect(top = rain.eaveBottomPx) {
        clipPath(behind, clipOp = ClipOp.Difference) {
            scale(d, d, pivot = Offset.Zero) { drawRainStreaks(water, style, front = false) }
        }
        clipPath(shielded, clipOp = ClipOp.Difference) {
            scale(d, d, pivot = Offset.Zero) {
                drawRainStreaks(water, style, front = true)
                drawRainWater(water, style, drops)
            }
        }
    }
}
