package com.kkc.sheettracker.ui.snowball

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import com.kkc.sheettracker.data.snowball.SnowSplatShape
import kotlin.math.*

/** Painted inside the wipe layer, after the normal seeded splat and before eraser strokes. */
internal fun DrawScope.drawSceneMotif(
    scene: SnowScene,
    shape: SnowSplatShape,
    grow: Float,
    slide: Float,
    elapsed: Long,
) {
    val art = SceneArt(this, elapsed / 1000f)
    art.at(
        shape.cx * density,
        shape.cy * density + slide,
        sx = shape.radius * density * grow / 112f,
    ) {
        art.motif(scene)
    }
}

private fun SceneArt.motif(scene: SnowScene) {
    when (scene) {
        SnowScene.Retro -> errorWindows()
        SnowScene.Sweater -> {
            flake(0f, 0f, 40f, Color(0xFFce293c))
            for (j in -1..1 step 2) for (i in -7..7) {
                val x = i * 10f
                val y = j * 55f
                line(x - 5, y - 5, x, y + 3, Color(0xFF14543e), 4f)
                line(x, y + 3, x + 5, y - 5, Color(0xFF14543e), 4f)
            }
        }
        SnowScene.Plunger -> text("POW!", -52f, 14f, 40f, Color(0xFFcf192b))
        SnowScene.Hacker -> text("> HIT_", -36f, 7f, 21f, Color(0xFF007453))
        SnowScene.Cruiser -> repeat(16) { ring(133f, it * TURN / 16, .31f, panels[it % 4], 9f) }
        SnowScene.Clock -> {
            ring(60f, 0f, TURN, Color(0xFFbb7922), 4f)
            line(0f, 0f, 0f, -44f, ink, 5f)
            line(0f, 0f, -25f, 19f, ink, 5f)
        }
        SnowScene.Sun -> {
            for (j in -1..1 step 2) dot(j * 27f, -15f, 6f, Color(0xFFed9036))
            ring(36f, .3f, 2.54f, Color(0xFFed9036), 5f)
        }
        SnowScene.Oregon ->
            repeat(16) {
                val h = 65 + noise(it) * min(t, 1.5f) * 90
                box(it * 13f - 98, 0f, 9f, h, Color(0xFFc7dfea), 5f)
                dot(it * 13f - 94, h, 5f, frost)
            }
        SnowScene.Ocean ->
            repeat(32) {
                val x = noise(it) * 130 - 65
                val y = noise(it + 30) * 130 - 65
                dot(x, y, 6f, scene.tint.copy(alpha = .6f))
                dot(x - 2, y - 2, 2f, frost)
            }
        SnowScene.Peppermint ->
            repeat(9) {
                at(angle = it * TURN / 9) {
                    line(15f, 0f, 50f, 12f, Color(0xFFcf2846), 3f)
                    line(50f, 12f, 89f, -6f, Color(0xFFcf2846), 5f)
                }
            }
        else ->
            repeat(15) {
                val b = it * 2.4f
                star(69 * cos(b), 60 * sin(b), 5f + it % 3 * 3, scene.tint.copy(alpha = .85f))
            }
    }
}
