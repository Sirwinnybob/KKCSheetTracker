package com.kkc.sheettracker.ui.snowball

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import com.kkc.sheettracker.data.snowball.SnowSplatShape
import kotlin.math.*

internal fun DrawScope.drawSceneFlight(
    scene: SnowScene,
    shape: SnowSplatShape,
    ms: Long,
    pictures: ScenePictures? = null,
) {
    val t = ms / 1000f
    val shot = scene.flight(ms)
    val scale = sceneScale(size)
    val target = (Offset(shape.cx, shape.cy) * density - center) / scale
    drawRect(Color.Black.copy(alpha = .36f * unit(t / .76f)))
    val art = SceneArt(this, t, pictures)
    art.at(center.x, center.y, sx = scale) {
        val origin = art.launcher(scene, shot, size.width / scale, size.height / scale, target)
        if (shot > 0f) art.projectile(scene, origin, target, shot)
    }
    if (scene == SnowScene.Retro) drawRetroBounce(ms, scale)
}

private fun SceneArt.launcher(
    scene: SnowScene,
    shot: Float,
    width: Float,
    height: Float,
    target: Offset,
): Offset {
    if (scene == SnowScene.Retro) {
        progressWindow(height)
        return Offset(width / 2 - 45, 45 - height / 2)
    }
    if (scene == SnowScene.Sweater) return snowman(width, height, shot)
    val arrival = t / if (scene.releaseMs == 3420) 1.37f else .88f
    // The cruiser glides in on its own bank; the rest spring up.
    val entrance = if (scene == SnowScene.Cruiser) smooth(arrival) else settle(arrival)
    val drift = 1 - entrance
    val zoom =
        if (scene == SnowScene.Oregon) 1f
        else if (scene == SnowScene.Moon) 1f - drift * .94f
        else 1f - drift * .94f - .16f * kick(since(scene))
    var source = Offset.Zero
    if (scene == SnowScene.Moon) nightSky(width, height)
    val start =
        when (scene) {
            SnowScene.Ocean -> Offset(65f, 154f)
            SnowScene.Hacker -> Offset(-40f, -110f)
            SnowScene.Peppermint -> Offset(-82f, 68f)
            SnowScene.Oregon -> Offset.Zero
            else -> Offset(0f, 80f)
        }
    at(start.x * drift, start.y * drift, sx = zoom) {
        when (scene) {
            SnowScene.Ocean -> shell()
            SnowScene.Hacker -> terminal()
            SnowScene.Peppermint -> candyCannon()
            SnowScene.Oregon -> fir(width, height, shot)
            SnowScene.Cruiser -> cruiser(shot)
            SnowScene.Village -> village(shot)
            SnowScene.Moon -> moonAssist(MoonSling(target))
            SnowScene.Volcano -> {
                volcano()
                source = Offset(0f, -10f)
            }
            SnowScene.Sun -> source = sunrise()
            SnowScene.Butterfly -> butterfly()
            SnowScene.Palm -> source = palm()
            SnowScene.Clock -> alarm()
            SnowScene.Plunger -> {
                plunger()
                source = Offset(68f, -15f)
            }
            SnowScene.Retro,
            SnowScene.Sweater -> error("Full-screen scene")
        }
    }
    val charged =
        scene == SnowScene.Cruiser ||
            scene == SnowScene.Peppermint ||
            scene == SnowScene.Hacker ||
            scene == SnowScene.Ocean
    if (charged) chargeParticles(scene, shot)
    if (
        shot == 0f &&
            scene != SnowScene.Palm &&
            scene != SnowScene.Moon &&
            scene != SnowScene.Oregon
    ) {
        val windup = if (charged) smooth((charge - .7f) / .3f) else settle((t - 3.02f) / .2f)
        if (windup > 0f) {
            glow(source.x, source.y, 53 * windup, frost)
            snow(source.x, source.y, 21 * windup)
        }
    }
    return source
}

internal fun shotPosition(start: Offset, target: Offset, shot: Float, arc: Float): Offset {
    val remaining = (1 - shot) * (1 - shot)
    return target + (start - target) * remaining - Offset(0f, arc * sin(shot * TURN / 2))
}

private fun SceneArt.projectile(scene: SnowScene, start: Offset, target: Offset, shot: Float) {
    // The moon draws its own snowball all the way in, so nothing changes hands at the shot.
    if (scene == SnowScene.Moon) return
    val p = shotPosition(start, target, shot, scene.arc)
    val radius =
        when (scene) {
            SnowScene.Sweater -> 29f + 30 * shot + 248 * shot.pow(4)
            SnowScene.Oregon -> 34f + 37 * shot + 244 * shot.pow(3)
            else -> 20f + 36 * shot + 244 * shot.pow(3)
        }
    if (scene == SnowScene.Retro) glow(start.x, start.y, 95 * (1 - shot), Color(0xFF67FAFF))
    if (scene.releaseMs != 3420 || scene == SnowScene.Retro || scene == SnowScene.Oregon) {
        val flown = burst(shot)
        val fade = 1 - shot * shot * shot
        // Snow and glass drop as they slow down; sparks and stars are too light to.
        val fall =
            when (scene) {
                SnowScene.Sweater,
                SnowScene.Oregon,
                SnowScene.Village -> 120 * shot * shot
                SnowScene.Volcano,
                SnowScene.Plunger -> 50 * shot * shot
                else -> 0f
            }
        repeat(54) { i ->
            val b = i * 2.4f
            val v = start + polar(b, flown * (75 + 225 * noise(i))) + Offset(0f, fall)
            val color = (if (i % 3 == 0) frost else scene.tint).copy(alpha = fade)
            when (scene) {
                SnowScene.Volcano,
                SnowScene.Plunger -> line(v.x, v.y, v.x + 20 * cos(b), v.y + 20 * sin(b), color, 4f)
                SnowScene.Village ->
                    at(v.x, v.y, b + t * 5) {
                        path("M-6 -9L7 0L0 14Z", frost.copy(alpha = .72f * fade))
                    }
                SnowScene.Retro -> box(v.x, v.y, 6f, 6f, color)
                SnowScene.Cruiser -> box(v.x, v.y, 12f, 5f, panels[i % 4], 3f)
                SnowScene.Sweater,
                SnowScene.Oregon ->
                    dot(v.x, v.y, 1 + 4 * noise(i + 2), frost.copy(alpha = fade))
                else -> star(v.x, v.y, 3 + 9 * noise(i + 2), color)
            }
        }
    }
    glow(p.x, p.y, radius * 1.6f, scene.tint)
    snow(p.x, p.y, radius, 1.9f * shot)
}

private fun SceneArt.chargeParticles(scene: SnowScene, shot: Float) {
    if (charge == 0f) return
    if (shot > 0f) ring(32 + burst(shot) * 240, 0f, TURN, scene.tint, 4 * (1 - shot))
    // Drawn in, faster and faster, while it charges; blown out again by the shot.
    val pull = min(t, 3.42f) * .5f + charged(min(t, 3.42f)) * .8f
    repeat(48) { i ->
        val h = (noise(i) + pull) % 1
        val radius = if (shot > 0f) 30 + burst(shot) * 310 * noise(i) else 18 + (1 - h * h) * 160
        val p = polar(i * 2.4f + t * .63f + h * .9f, radius)
        val alpha = unit(charge * h * (1 - h) * 4 * (1 - shot))
        val r = 2 + 4 * noise(i + 4)
        val color = scene.tint.copy(alpha = alpha)
        if (i % 3 == 0) dot(p.x, p.y, r, frost.copy(alpha = alpha))
        else
            when (scene) {
                SnowScene.Ocean -> {
                    dot(p.x, p.y, r, color.copy(alpha = alpha * .6f))
                    dot(p.x - r * .3f, p.y - r * .3f, r * .32f, frost.copy(alpha = alpha))
                }
                SnowScene.Cruiser ->
                    box(p.x, p.y, 2 * r, r, panels[i % 4].copy(alpha = alpha), r / 2)
                SnowScene.Hacker -> text(if (i % 2 == 0) "0" else "1", p.x, p.y, 2 * r, color)
                SnowScene.Peppermint ->
                    at(p.x, p.y, i + t * 5) {
                        box(-r, -r * .45f, r * 2, r, frost.copy(alpha = alpha), 2f)
                        box(-r * .4f, -r * .45f, r * .8f, r, color)
                    }
                else -> Unit
            }
    }
}
