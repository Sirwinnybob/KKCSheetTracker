package com.kkc.sheettracker.data.cvjob

import android.graphics.Bitmap
import android.util.LruCache
import com.awxkee.jxlcoder.JxlCoder
import com.awxkee.jxlcoder.PreferredColorConfig
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.math.roundToInt

private val decodeMutex = Mutex()
private val bitmapCache = object : LruCache<String, Bitmap>(24 * 1024 * 1024) {
    override fun sizeOf(key: String, value: Bitmap): Int = value.allocationByteCount
}

/** Decode only the requested image, serially. Call from an IO dispatcher. */
internal suspend fun loadCvTextureBitmap(texture: CvMaterialTexture): Bitmap? = decodeMutex.withLock {
    val key = texture.cacheKey
    bitmapCache.get(key)?.let { return@withLock it }
    try {
        val bytes = texture.readBytes() ?: return@withLock null
        val size = JxlCoder.getSize(bytes) ?: return@withLock null
        if (size.width <= 0 || size.height <= 0 || size.width.toLong() * size.height > 100_000_000L) return@withLock null
        val scale = minOf(1.0, 1024.0 / maxOf(size.width, size.height))
        val bitmap = JxlCoder.decodeSampled(bytes,
            (size.width * scale).roundToInt().coerceAtLeast(1),
            (size.height * scale).roundToInt().coerceAtLeast(1),
            preferredColorConfig = PreferredColorConfig.RGBA_8888)
        if (texture.cacheKey != key) return@withLock null
        bitmapCache.put(key, bitmap)
        bitmap
    } catch (_: Exception) { null }
    catch (_: UnsatisfiedLinkError) { null }
}
