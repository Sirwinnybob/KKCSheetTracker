package com.kkc.sheettracker.ui.doorpreview

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Shader
import androidx.compose.runtime.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import com.kkc.sheettracker.data.cvjob.*
import com.kkc.sheettracker.ui.components.rememberCvMaterialTextures
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext

private val LocalDoorMaterialTextures = staticCompositionLocalOf { CvMaterialTextureLibrary.Empty }

/** Poll only while the door UI is composed, so late Syncthing arrivals recover without reopening. */
@Composable
internal fun DoorMaterialTextureProvider(basePath: String, content: @Composable () -> Unit) {
    val library = rememberCvMaterialTextures(basePath)
    CompositionLocalProvider(LocalDoorMaterialTextures provides library, content = content)
}

internal data class DoorTextureImage(val bitmap: Bitmap, val texture: CvMaterialTexture)
internal typealias DoorTextureImages = Map<DoorMaterialRef, DoorTextureImage>

@Composable
internal fun rememberDoorTextureImages(drawings: Collection<DoorDrawing>): DoorTextureImages {
    val library = LocalDoorMaterialTextures.current
    val materials = remember(drawings) { drawings.flatMap { it.surfaceMaterials.values + it.faceMaterial }.distinct() }
    var images by remember(library, materials) { mutableStateOf<DoorTextureImages>(emptyMap()) }
    LaunchedEffect(library, materials) {
        if (library.isEmpty) return@LaunchedEffect
        while (isActive) {
            images = withContext(Dispatchers.IO) {
                materials.mapNotNull { ref ->
                    val texture = library.faceTexture(ref.id, ref.name) ?: return@mapNotNull null
                    loadCvTextureBitmap(texture)?.let { ref to DoorTextureImage(it, texture) }
                }.toMap()
            }
            delay(3_000)
        }
    }
    return images
}

/** No bitmap means pure white, without procedural grain, in both light and dark themes. */
internal fun DrawScope.drawDoorMaterial(path: Path, image: DoorTextureImage?, pixelsPerInch: Float, grain: Offset) {
    if (image == null) {
        drawPath(path, Color.White)
        return
    }
    val texture = image.texture
    val mode = if (texture.tile) Shader.TileMode.REPEAT else Shader.TileMode.CLAMP
    val shader = BitmapShader(image.bitmap, mode, mode)
    shader.setLocalMatrix(Matrix().apply {
        setValues(doorTextureMatrix(image.bitmap.width, image.bitmap.height, path.getBounds(), grain,
            pixelsPerInch, texture.worldWidthInches, texture.worldHeightInches, texture.tile))
    })
    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { this.shader = shader }
    drawIntoCanvas { it.nativeCanvas.drawPath(path.asAndroidPath(), paint) }
}
