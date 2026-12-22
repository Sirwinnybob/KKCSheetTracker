package com.kkc.sheettracker.ui.snowball

import android.graphics.BitmapFactory
import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.kkc.sheettracker.data.snowball.SnowSplatShape
import java.io.DataInputStream
import java.io.IOException
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.takeWhile
import kotlinx.coroutines.withContext

internal class ScenePictures {
    var motif by mutableStateOf<ImageBitmap?>(null)
    var flight by mutableStateOf<ImageBitmap?>(null)
    var failed by mutableStateOf(false)
}

private fun SnowSceneReader.decode(index: Int): ImageBitmap {
    val bytes = read(index)
    return BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
        ?: throw IOException("Cannot decode snow frame $index")
}

@Composable
internal fun rememberScenePictures(key: String, name: String?, elapsed: () -> Long): ScenePictures {
    val pictures = remember(key, name) { ScenePictures() }
    val assets = LocalContext.current.assets
    LaunchedEffect(key, name) {
        if (name == null) return@LaunchedEffect
        withContext(Dispatchers.IO) {
            try {
                DataInputStream(assets.open("snow/$name.frames").buffered()).use { stream ->
                    val reader = SnowSceneReader(stream)
                    pictures.motif = reader.decode(-1)
                    snapshotFlow { SnowScene.frameAt(elapsed()) }
                        .takeWhile { it < SnowScene.COUNT }
                        .collect { pictures.flight = reader.decode(it) }
                }
            } catch (error: IOException) {
                Log.w("SnowScene", "Using standard flight for $name", error)
                pictures.failed = true
            } finally {
                pictures.flight = null
            }
        }
    }
    return pictures
}

private fun DrawScope.picture(frame: ImageBitmap, x: Float, y: Float, scale: Float) {
    val width = (frame.width * scale).roundToInt().coerceAtLeast(1)
    val height = (frame.height * scale).roundToInt().coerceAtLeast(1)
    drawImage(
        frame,
        dstOffset = IntOffset((x - width / 2f).roundToInt(), (y - height / 2f).roundToInt()),
        dstSize = IntSize(width, height)
    )
}

internal fun DrawScope.drawSceneFlight(frame: ImageBitmap?, shape: SnowSplatShape, ms: Long, retro: Boolean) {
    val progress = ms.toFloat() / SnowScene.DURATION
    drawRect(Color.Black.copy(alpha = 0.36f * (progress * 5f).coerceAtMost(1f)))
    if (frame == null) return
    // Keep the launcher centered, then send its projectile toward this hit's seeded position.
    val scale = minOf(size.width / frame.width, size.height / frame.height)
    val aim = ((progress - .9f) / .1f).coerceIn(0f, 1f)
    val fromCorner = if (retro && ms >= 3450) (1 - aim) * (1 - aim) else 0f
    val dx = (size.width - frame.width * scale) / 2f
    val dy = (size.height - frame.height * scale) / 2f
    picture(
        frame,
        center.x + dx * fromCorner + (shape.cx * density - center.x) * aim,
        center.y - dy * fromCorner + (shape.cy * density - center.y) * aim,
        scale
    )
    if (retro) drawRetroBounce(ms, scale)
}

internal fun DrawScope.drawSceneMotif(
    frame: ImageBitmap,
    shape: SnowSplatShape,
    grow: Float,
    slide: Float
) {
    picture(frame, shape.cx * density, shape.cy * density + slide, shape.radius * density * grow / 112f)
}
