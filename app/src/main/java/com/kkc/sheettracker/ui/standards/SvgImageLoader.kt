package com.kkc.sheettracker.ui.standards

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import coil3.ImageLoader
import coil3.request.addLastModifiedToFileCacheKey
import coil3.svg.SvgDecoder

/** Share the decoded artwork across screens without retaining an Activity. */
@Composable
internal fun rememberSvgImageLoader(): ImageLoader {
    val app = LocalContext.current.applicationContext
    return remember(app) { SharedSvgLoader.get(app) }
}

private object SharedSvgLoader {
    private var instance: ImageLoader? = null

    @Synchronized
    fun get(app: android.content.Context): ImageLoader = instance ?: ImageLoader.Builder(app)
        .components { add(SvgDecoder.Factory()) }
        .addLastModifiedToFileCacheKey(true)
        .build().also { instance = it }
}
