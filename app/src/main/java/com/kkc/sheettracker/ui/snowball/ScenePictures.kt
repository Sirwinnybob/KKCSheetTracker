package com.kkc.sheettracker.ui.snowball

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageBitmapConfig
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.kkc.sheettracker.data.snowball.SnowSplatShape
import com.kkc.sheettracker.data.snowball.SnowballIconCode
import kotlin.math.ceil
import kotlin.math.min
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

/*
 * Pictures for the themed scenes, made on this tablet and never shipped or synced.
 *
 * The parts of a scene that are slow to draw and never change (the lumpy snowball, the sweater's
 * yarn, the far rows of firs) are drawn once off the main thread. Everything that moves is still
 * drawn live every frame, so the scene keeps its full frame rate and sharpness.
 */

/** A picture in a scene's own units: [scale] picture pixels per unit, top left corner at [x], [y]. */
internal class ScenePicture(private val image: ImageBitmap, private val x: Float, private val y: Float, private val scale: Float) {
    fun draw(art: SceneArt, tint: Color? = null) =
        art.at(x, y, sx = 1f / scale) {
            art.scope.drawImage(image, Offset.Zero, colorFilter = tint?.let { ColorFilter.tint(it) })
        }
}

/** What [scene] needs drawn only once on a screen where one scene unit is [scale] pixels. */
internal class ScenePictures(
    private val ball: List<ScenePicture>,
    private val ballRadii: List<Float>,
    val yarn: ScenePicture? = null,
    val body: ScenePicture? = null,
    val firs: List<ScenePicture> = emptyList(),
    val sprigs: List<ScenePicture> = emptyList(),
) {
    /** The classic snowball. Its light turns with it, as the plain flights already do. */
    fun drawBall(art: SceneArt, x: Float, y: Float, radius: Float, angle: Float) {
        val i = if (radius <= ballRadii[0] * 1.2f) 0 else 1
        art.at(x, y, angle, sx = radius / ballRadii[i]) { ball[i].draw(art) }
    }
}

/** The ball fills the screen only for its last instants, so its picture stops growing here. */
private const val BALL_MAX_PX = 512f
private const val BALL_EDGE = 1.05f

private fun picture(
    x: Float, y: Float, w: Float, h: Float, scale: Float,
    config: ImageBitmapConfig = ImageBitmapConfig.Argb8888,
    block: SceneArt.() -> Unit,
): ScenePicture {
    val image = ImageBitmap(ceil(w * scale).toInt().coerceAtLeast(1), ceil(h * scale).toInt().coerceAtLeast(1), config)
    CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(image), Size(w, h)) {
        val art = SceneArt(this, 0f)
        art.at(sx = scale) { art.at(-x, -y) { art.block() } }
    }
    image.prepareToDraw()
    return ScenePicture(image, x, y, scale)
}

internal fun sceneScale(size: Size) = min(size.width / 320f, size.height / 480f)

/** Safe off the main thread: it touches nothing another thread changes. */
internal fun makeScenePictures(scene: SnowScene, screen: Size): ScenePictures {
    val scale = sceneScale(screen)
    val width = screen.width / scale
    val height = screen.height / scale
    val big = min(150f, BALL_MAX_PX / scale)
    val radii = listOf(big / 4, big)
    val balls = radii.map { r ->
        val edge = r * BALL_EDGE
        picture(-edge, -edge, 2 * edge, 2 * edge, scale) { scope.drawBigSnowballBody(Offset.Zero, r, 0f) }
    }
    return when (scene) {
        SnowScene.Sweater -> ScenePictures(
            balls, radii,
            yarn = picture(-YARN_EDGE, 0f, YARN_TILE + 2 * YARN_EDGE, height, scale) { yarnTile(height) },
            body = picture(-70f, -130f, 140f, 252f, scale) { snowmanBody() },
        )
        SnowScene.Oregon -> ScenePictures(
            balls, radii,
            // One solid colour per row, so the shape alone (a quarter of the memory) is enough.
            firs = List(FIR_ROWS) { row ->
                val top = firRowTop(row)
                picture(-width / 2, top, width, height / 2 - top, scale, ImageBitmapConfig.Alpha8) { firRow(row, width, Color.Black) }
            },
            sprigs = List(SPRIGS) { i -> picture(-2f, -20f, sprigLength(i) + 22, 40f, scale) { sprig(i) } },
        )
        else -> ScenePictures(balls, radii)
    }
}

/**
 * Everything one hit needs drawn ahead: made as soon as a snowball is waiting ([make] with ahead
 * true), or during the flight when the touch comes first. Until a picture is ready, or if making
 * it fails, that part is drawn live. The fields are written on the main thread and read by drawing.
 */
internal class HitPictures(val hit: SnowballHitUi, val screen: Size, val density: Float, private val reduceMotion: Boolean) {
    var ball by mutableStateOf<BallSprite?>(null)
        private set
    var scene by mutableStateOf<ScenePictures?>(null)
        private set
    var landed by mutableStateOf<BakedSnow?>(null)
        private set
    private var rehearsed = false

    suspend fun make(shapes: List<SnowSplatShape>, ahead: Boolean) {
        val look = hit.lookAt(0)
        val skins = skinsFor(hit)
        val flying = if (reduceMotion) null else SnowScene.forLook(look)
        if (flying != null && scene == null) scene = offMainOrNull { makeScenePictures(flying, screen) }
        if (!reduceMotion && flying == null && look.style != SnowballIconCode.HOLOGRAM && ball == null) {
            ball = offMainOrNull { ballSpriteFor(skins[0], look, density) }
        }
        // The landed snow is the big one: a volley's waits for the flight instead of sitting in memory.
        if (landed == null && (!ahead || shapes.size <= AHEAD_SPLATS)) {
            landed = offMainOrNull { bakeSnow(hit.key, shapes, skins, screen.width.toInt(), screen.height.toInt(), density) }
        }
        if (ahead && flying != null && !rehearsed) {
            rehearse(flying, shapes.first())
            rehearsed = true
        }
    }

    /** Plays the flight once into a thumbnail, so its shapes and code are loaded before the real one. */
    private suspend fun rehearse(flying: SnowScene, shape: SnowSplatShape) {
        val small = Size(screen.width / 8, screen.height / 8)
        try {
            withContext(Dispatchers.Default) {
                val canvas = Canvas(ImageBitmap(small.width.toInt().coerceAtLeast(1), small.height.toInt().coerceAtLeast(1)))
                val scope = CanvasDrawScope()
                for (ms in 0L until STATION_APPROACH_MS step 100L) {
                    ensureActive()
                    scope.draw(Density(density / 8), LayoutDirection.Ltr, canvas, small) { drawSceneFlight(flying, shape, ms) }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            // Only a head start; the flight itself still draws.
        }
    }

    private companion object {
        const val AHEAD_SPLATS = 2
    }
}

/** One skin per splat, from that snowball's thrower look. */
internal fun skinsFor(hit: SnowballHitUi): List<SnowSkin> =
    List(hit.seeds.size.coerceAtLeast(1)) { i -> SnowSkins.forLook(hit.lookAt(i)) }

/** Runs [block] off the main thread; null if it fails (out of memory, say), so the caller draws live. */
private suspend fun <T> offMainOrNull(block: () -> T): T? =
    try {
        withContext(Dispatchers.Default) { block() }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Throwable) {
        null
    }
