package com.kkc.sheettracker.ui.components

import android.graphics.Bitmap
import android.graphics.Matrix
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.util.LruCache
import com.kkc.sheettracker.logging.AppLog
import androidx.compose.foundation.Image
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import com.kkc.sheettracker.ui.components.icons.MarkupPenIcon
import com.kkc.sheettracker.ui.components.icons.ViewerSheetListIcon
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.kkc.sheettracker.ui.effects.themeEffectsShield
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kkc.sheettracker.data.models.PdfInkStroke
import com.kkc.sheettracker.data.pdfPagePreviewCount
import com.kkc.sheettracker.ui.markup.PdfMarkupOverlay
import com.kkc.sheettracker.ui.markup.PdfMarkupToolState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.coroutines.yield
import java.io.File
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Lets a host that draws its own page controls (e.g. a top app bar) step the pane's pages with the
 * pane's slide animation. The pane publishes its step function here while composed.
 */
class ReferencePageStepper {
    var step: ((Int) -> Unit)? = null
}

data class PdfViewportState(
    val zoom: Float = 1f,
    val panX: Float = 0f,
    val panY: Float = 0f,
    val viewSize: IntSize = IntSize.Zero
)

internal fun referencePdfCanvasColor(
    preferDarkMode: Boolean,
    lightCanvasColor: Color
): Color = if (preferDarkMode) Color.Black else lightCanvasColor

internal fun referencePdfMatteColorArgb(
    preferDarkMode: Boolean,
    lightMatteColorArgb: Int
): Int = if (preferDarkMode) android.graphics.Color.BLACK else lightMatteColorArgb

internal fun referencePdfThumbnailMatteColorArgb(preferDarkMode: Boolean): Int =
    referencePdfMatteColorArgb(preferDarkMode, android.graphics.Color.WHITE)

internal enum class SideGutterTapRegion {
    LEFT,
    RIGHT,
    NONE
}



sealed interface PdfRenderUiState {
    data object Loading : PdfRenderUiState
    data class Ready(val bitmap: Bitmap) : PdfRenderUiState
    data class Error(val message: String) : PdfRenderUiState
}

// Process-wide cap on concurrent native JXL decodes. Each holds a full-size raster plus codec
// scratch (tens of MB), so unbounded parallel decodes during a fling cause GC/low-memory stalls.
private val pdfPreviewDecodePermits = Semaphore(2)

// Separate lane for scrollbar-drag preview thumbnails: they are speculative and churn on every
// finger move, so they must never take a permit the visible page's decode is waiting for.
private val pdfPreviewBackgroundPermits = Semaphore(1)

// Whole-document placeholder prefetch lane. The pane only feeds it while scrolling is settled.
private val pdfPreviewPrefetchPermits = Semaphore(1)

class PdfRenderEngine(private val pdfFile: File) {
    private val mutex = Mutex()
    private var fd: ParcelFileDescriptor? = null
    private var renderer: PdfRenderer? = null

    private fun ensureRendererLocked(): PdfRenderer {
        renderer?.let { return it }
        val openedFd = ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY)
        val openedRenderer = try {
            PdfRenderer(openedFd)
        } catch (e: Exception) {
            runCatching { openedFd.close() }
            throw e
        }
        fd = openedFd
        renderer = openedRenderer
        return openedRenderer
    }

    /** Render paths: a missing, half-synced or corrupt PDF yields no bitmap instead of an
     * uncaught IOException in the caller's coroutine. Nothing is cached, so a later call retries
     * once the file is complete. */
    private fun ensureRendererOrNullLocked(): PdfRenderer? = try {
        ensureRendererLocked()
    } catch (e: Exception) {
        AppLog.w("PdfRenderEngine", "cannot open ${pdfFile.name}: ${e.message}")
        null
    }

    // Worker JXL previews never touch PdfRenderer, so they run outside [mutex]: a native decode
    // cannot be cancelled, and holding the lock for it made every other page (aspect ratio,
    // base, thumbnail, PDF fallback) queue behind decodes for pages already scrolled past.
    // The permit wait is cancellable, so a page that left the window never starts its decode.
    private suspend fun <T : Any> previewOrNull(
        permits: Semaphore = pdfPreviewDecodePermits,
        block: () -> T?
    ): T? =
        permits.withPermit {
            kotlinx.coroutines.currentCoroutineContext().ensureActive()
            block()
        }

    suspend fun pageCount(): Int {
        pdfPagePreviewCount(pdfFile)?.let { return it }
        return pageCountFromPdf()
    }

    private suspend fun pageCountFromPdf(): Int = mutex.withLock {
        if (!kotlinx.coroutines.currentCoroutineContext().isActive) return@withLock 0
        return if (!pdfFile.exists()) 0 else {
            try {
                ensureRendererLocked().pageCount
            } catch (e: Exception) {
                0
            }
        }
    }

    suspend fun renderViewportTile(
        pageIndex: Int,
        viewport: PdfViewportState,
        matteColorArgb: Int = android.graphics.Color.WHITE
    ): Bitmap? = mutex.withLock {
        if (!kotlinx.coroutines.currentCoroutineContext().isActive) return@withLock null
        if (!pdfFile.exists() || viewport.viewSize == IntSize.Zero) return null
        val localRenderer = ensureRendererOrNullLocked() ?: return@withLock null
        if (pageIndex !in 0 until localRenderer.pageCount) return null
        var page: PdfRenderer.Page? = null
        try {
            if (!kotlinx.coroutines.currentCoroutineContext().isActive) return@withLock null
            page = localRenderer.openPage(pageIndex)
            val activePage = page
            val viewWidth = viewport.viewSize.width.coerceAtLeast(1)
            val viewHeight = viewport.viewSize.height.coerceAtLeast(1)
            val outputScale = when {
                viewport.zoom >= 5f -> 2.0f
                viewport.zoom >= 2.5f -> 1.5f
                else -> 1.2f
            }
            var outWidth = (viewWidth * outputScale).toInt().coerceAtLeast(1)
            var outHeight = (viewHeight * outputScale).toInt().coerceAtLeast(1)
            val maxArea = 16_000_000
            val area = outWidth.toLong() * outHeight.toLong()
            if (area > maxArea) {
                val down = sqrt(area.toDouble() / maxArea.toDouble()).toFloat()
                outWidth = (outWidth / down).toInt().coerceAtLeast(1)
                outHeight = (outHeight / down).toInt().coerceAtLeast(1)
            }

            val pageWidth = activePage.width.toFloat().coerceAtLeast(1f)
            val pageHeight = activePage.height.toFloat().coerceAtLeast(1f)
            val baseScale = minOf(viewWidth / pageWidth, viewHeight / pageHeight)
            val pageDisplayWidth = pageWidth * baseScale
            val pageDisplayHeight = pageHeight * baseScale
            val offsetX = (viewWidth - pageDisplayWidth) / 2f
            val offsetY = (viewHeight - pageDisplayHeight) / 2f
            val cx = viewWidth / 2f
            val cy = viewHeight / 2f
            val zoom = viewport.zoom.coerceIn(1f, 20f)

            fun viewToPage(xView: Float, yView: Float): Pair<Float, Float> {
                val xBase = ((xView - cx - viewport.panX) / zoom) + cx
                val yBase = ((yView - cy - viewport.panY) / zoom) + cy
                val pageX = ((xBase - offsetX) / baseScale).coerceIn(0f, pageWidth)
                val pageY = ((yBase - offsetY) / baseScale).coerceIn(0f, pageHeight)
                return pageX to pageY
            }

            val topLeft = viewToPage(0f, 0f)
            val bottomRight = viewToPage(viewWidth.toFloat(), viewHeight.toFloat())
            val srcLeft = minOf(topLeft.first, bottomRight.first)
            val srcTop = minOf(topLeft.second, bottomRight.second)
            val srcRight = maxOf(topLeft.first, bottomRight.first)
            val srcBottom = maxOf(topLeft.second, bottomRight.second)
            val srcWidth = (srcRight - srcLeft).coerceAtLeast(1f)
            val srcHeight = (srcBottom - srcTop).coerceAtLeast(1f)

            val bmp = Bitmap.createBitmap(outWidth, outHeight, Bitmap.Config.ARGB_8888)
            bmp.eraseColor(matteColorArgb)
            val uniformScale = minOf(outWidth / srcWidth, outHeight / srcHeight)
            val bitmapOffsetX = (outWidth - srcWidth * uniformScale) / 2f
            val bitmapOffsetY = (outHeight - srcHeight * uniformScale) / 2f
            val matrix = Matrix().apply {
                postTranslate(-srcLeft, -srcTop)
                postScale(uniformScale, uniformScale)
                postTranslate(bitmapOffsetX, bitmapOffsetY)
            }
            if (!kotlinx.coroutines.currentCoroutineContext().isActive) {
                bmp.recycle()
                return@withLock null
            }
            activePage.render(bmp, null, matrix, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
            return bmp
        } finally {
            runCatching { page?.close() }
        }
    }

    suspend fun pageAspectRatio(pageIndex: Int): Float? {
        pdfPagePreviewAspectRatio(pdfFile, pageIndex)?.let { return it }
        return pageAspectRatioFromPdf(pageIndex)
    }

    private suspend fun pageAspectRatioFromPdf(pageIndex: Int): Float? = mutex.withLock {
        if (!kotlinx.coroutines.currentCoroutineContext().isActive) return@withLock null
        if (!pdfFile.exists()) return null
        val localRenderer = ensureRendererOrNullLocked() ?: return@withLock null
        if (pageIndex !in 0 until localRenderer.pageCount) return null
        var page: PdfRenderer.Page? = null
        return try {
            if (!kotlinx.coroutines.currentCoroutineContext().isActive) return@withLock null
            page = localRenderer.openPage(pageIndex)
            val activePage = page
            val width = activePage.width.toFloat().coerceAtLeast(1f)
            val height = activePage.height.toFloat().coerceAtLeast(1f)
            width / height
        } finally {
            runCatching { page?.close() }
        }
    }

    suspend fun renderBasePage(
        pageIndex: Int,
        viewSize: IntSize,
        qualityScale: Float = 1.1f,
        matteColorArgb: Int = android.graphics.Color.WHITE
    ): Bitmap? {
        if (!pdfFile.exists() || viewSize == IntSize.Zero) return null
        previewOrNull { loadPdfPagePreviewBitmap(pdfFile, pageIndex, viewSize, qualityScale) }?.let { return it }
        return renderBasePageFromPdf(pageIndex, viewSize, qualityScale, matteColorArgb)
    }

    private suspend fun renderBasePageFromPdf(
        pageIndex: Int,
        viewSize: IntSize,
        qualityScale: Float,
        matteColorArgb: Int
    ): Bitmap? = mutex.withLock {
        if (!kotlinx.coroutines.currentCoroutineContext().isActive) return@withLock null
        val localRenderer = ensureRendererOrNullLocked() ?: return@withLock null
        if (pageIndex !in 0 until localRenderer.pageCount) return null
        var page: PdfRenderer.Page? = null
        try {
            if (!kotlinx.coroutines.currentCoroutineContext().isActive) return@withLock null
            page = localRenderer.openPage(pageIndex)
            val activePage = page
            val pageWidth = activePage.width.toFloat().coerceAtLeast(1f)
            val pageHeight = activePage.height.toFloat().coerceAtLeast(1f)
            val viewWidth = viewSize.width.coerceAtLeast(1)
            val viewHeight = viewSize.height.coerceAtLeast(1)
            val fitScale = minOf(viewWidth / pageWidth, viewHeight / pageHeight).coerceAtLeast(0.01f)
            var outWidth = (pageWidth * fitScale * qualityScale).toInt().coerceAtLeast(1)
            var outHeight = (pageHeight * fitScale * qualityScale).toInt().coerceAtLeast(1)
            val maxArea = 8_000_000
            val area = outWidth.toLong() * outHeight.toLong()
            if (area > maxArea) {
                val down = sqrt(area.toDouble() / maxArea.toDouble()).toFloat()
                outWidth = (outWidth / down).toInt().coerceAtLeast(1)
                outHeight = (outHeight / down).toInt().coerceAtLeast(1)
            }
            val bmp = Bitmap.createBitmap(outWidth, outHeight, Bitmap.Config.ARGB_8888)
            bmp.eraseColor(matteColorArgb)
            if (!kotlinx.coroutines.currentCoroutineContext().isActive) {
                bmp.recycle()
                return@withLock null
            }
            activePage.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
            bmp
        } finally {
            runCatching { page?.close() }
        }
    }

    /**
     * Renders only a sub-rectangle of the page (fractions of full page width/height, 0..1),
     * scaled to fill [outputSize]. Used by continuous-scroll's shared whole-stack zoom so each
     * page only re-renders the slice that's actually on screen instead of the whole page.
     */
    suspend fun renderCropFraction(
        pageIndex: Int,
        cropLeft: Float,
        cropTop: Float,
        cropRight: Float,
        cropBottom: Float,
        outputSize: IntSize,
        matteColorArgb: Int = android.graphics.Color.WHITE
    ): Bitmap? = mutex.withLock {
        if (!kotlinx.coroutines.currentCoroutineContext().isActive) return@withLock null
        if (!pdfFile.exists() || outputSize == IntSize.Zero) return null
        val localRenderer = ensureRendererOrNullLocked() ?: return@withLock null
        if (pageIndex !in 0 until localRenderer.pageCount) return null
        var page: PdfRenderer.Page? = null
        try {
            if (!kotlinx.coroutines.currentCoroutineContext().isActive) return@withLock null
            page = localRenderer.openPage(pageIndex)
            val activePage = page
            val pageWidth = activePage.width.toFloat().coerceAtLeast(1f)
            val pageHeight = activePage.height.toFloat().coerceAtLeast(1f)
            val srcLeft = cropLeft.coerceIn(0f, 1f) * pageWidth
            val srcTop = cropTop.coerceIn(0f, 1f) * pageHeight
            val srcRight = (cropRight.coerceIn(0f, 1f) * pageWidth).coerceAtLeast(srcLeft + 1f)
            val srcBottom = (cropBottom.coerceIn(0f, 1f) * pageHeight).coerceAtLeast(srcTop + 1f)
            var outWidth = outputSize.width.coerceAtLeast(1)
            var outHeight = outputSize.height.coerceAtLeast(1)
            val maxArea = 12_000_000
            val area = outWidth.toLong() * outHeight.toLong()
            if (area > maxArea) {
                val down = sqrt(area.toDouble() / maxArea.toDouble()).toFloat()
                outWidth = (outWidth / down).toInt().coerceAtLeast(1)
                outHeight = (outHeight / down).toInt().coerceAtLeast(1)
            }
            val bmp = Bitmap.createBitmap(outWidth, outHeight, Bitmap.Config.ARGB_8888)
            bmp.eraseColor(matteColorArgb)
            val scaleX = outWidth / (srcRight - srcLeft)
            val scaleY = outHeight / (srcBottom - srcTop)
            val matrix = Matrix().apply {
                postTranslate(-srcLeft, -srcTop)
                postScale(scaleX, scaleY)
            }
            if (!kotlinx.coroutines.currentCoroutineContext().isActive) {
                bmp.recycle()
                return@withLock null
            }
            activePage.render(bmp, null, matrix, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
            bmp
        } finally {
            runCatching { page?.close() }
        }
    }

    suspend fun renderThumbnail(
        pageIndex: Int,
        maxWidth: Int = 340,
        matteColorArgb: Int = android.graphics.Color.WHITE,
        background: Boolean = false
    ): Bitmap? {
        if (!pdfFile.exists()) return null
        val permits = if (background) pdfPreviewBackgroundPermits else pdfPreviewDecodePermits
        previewOrNull(permits) { loadPdfPagePreviewBitmap(pdfFile, pageIndex, IntSize(maxWidth, Int.MAX_VALUE)) }
            ?.let { return it }
        return renderThumbnailFromPdf(pageIndex, maxWidth, matteColorArgb)
    }

    /**
     * Tiny RGB_565 copy of a worker JXL for the whole-document placeholder cache. JXL only: a
     * missing/stale preview returns null instead of falling back to PdfRenderer, because this runs
     * for every page of the document and must never queue PDF renders behind the visible pages.
     */
    suspend fun renderPrefetchPreview(pageIndex: Int, maxWidth: Int): Bitmap? {
        if (!pdfFile.exists()) return null
        return previewOrNull(pdfPreviewPrefetchPermits) {
            loadPdfPagePreviewBitmap(
                pdfFile, pageIndex, IntSize(maxWidth, Int.MAX_VALUE),
                colorConfig = com.awxkee.jxlcoder.PreferredColorConfig.RGB_565
            )
        }
    }

    private suspend fun renderThumbnailFromPdf(
        pageIndex: Int,
        maxWidth: Int,
        matteColorArgb: Int
    ): Bitmap? = mutex.withLock {
        if (!kotlinx.coroutines.currentCoroutineContext().isActive) return@withLock null
        val localRenderer = ensureRendererOrNullLocked() ?: return@withLock null
        if (pageIndex !in 0 until localRenderer.pageCount) return null
        var page: PdfRenderer.Page? = null
        try {
            if (!kotlinx.coroutines.currentCoroutineContext().isActive) return@withLock null
            page = localRenderer.openPage(pageIndex)
            val activePage = page
            val scale = maxWidth.toFloat() / activePage.width.toFloat().coerceAtLeast(1f)
            val width = (activePage.width * scale).toInt().coerceAtLeast(1)
            val height = (activePage.height * scale).toInt().coerceAtLeast(1)
            val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            bmp.eraseColor(matteColorArgb)
            if (!kotlinx.coroutines.currentCoroutineContext().isActive) {
                bmp.recycle()
                return@withLock null
            }
            activePage.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
            return bmp
        } finally {
            runCatching { page?.close() }
        }
    }

    suspend fun close() = mutex.withLock {
        runCatching { renderer?.close() }
        runCatching { fd?.close() }
        renderer = null
        fd = null
    }
}

// Dedicated, non-composition-scoped coroutine scope for closing [PdfRenderEngine] instances.
// DisposableEffect's onDispose runs synchronously and cannot suspend, and rememberCoroutineScope's
// scope is cancelled during the same disposal pass (its underlying Job may already be gone by the
// time onDispose(engine) runs, depending on composition order). This scope lives for the process
// lifetime so a queued close() always gets to run mutex-guarded to completion, serializing against
// any in-flight render on the same engine instead of racing it.
private val pdfRenderEngineDisposalScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

@OptIn(ExperimentalMaterial3Api::class, FlowPreview::class)
@Composable
fun ReferencePdfPane(
    modifier: Modifier = Modifier,
    pdfFile: File?,
    currentPage: Int,
    onCurrentPageChange: (Int) -> Unit,
    showDocControls: (@Composable RowScope.() -> Unit)? = null,
    missingText: String = "Reference PDF not found",
    unreadableText: String = "Unable to read PDF",
    onTotalPagesChanged: (Int) -> Unit = {},
    onViewportStateChange: (PdfViewportState) -> Unit = {},
    showHeaderRow: Boolean = true,
    showNavigationButtons: Boolean = true,
    /** Single-page mode: put the prev / sheet-list / next pill in the header row (replacing "Page N/N") instead of floating over the PDF. */
    navigatorInHeader: Boolean = false,
    /** Host (e.g. app bar) drives page stepping through this instead of the floating pill. */
    pageStepper: ReferencePageStepper? = null,
    /** False when the host shows its own pencil toggle. */
    showMarkupToggleButton: Boolean = true,
    innerPadding: Dp = 8.dp,
    tocRequestToken: Int = 0,
    displayPageOverride: Int? = null,
    displayTotalPagesOverride: Int? = null,
    onStepPage: ((Int) -> Unit)? = null,
    onOpenSheetNavigator: (() -> Unit)? = null,
    onSingleTap: (() -> Unit)? = null,
    compactArrows: Boolean = false,
    preferDarkMode: Boolean = false,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    markupEnabled: Boolean = false,
    onToggleMarkupEnabled: (() -> Unit)? = null,
    markupToolState: PdfMarkupToolState? = null,
    markupStrokes: List<PdfInkStroke> = emptyList(),
    onMarkupStrokeAdded: ((PdfInkStroke) -> Unit)? = null,
    onMarkupStrokeErased: ((String) -> Unit)? = null
) {
    val pdfIdentityKey = when {
        pdfFile == null -> "missing"
        !pdfFile.exists() -> "missing:${pdfFile.absolutePath}"
        else -> "${pdfFile.absolutePath}|${pdfFile.length()}|${pdfFile.lastModified()}"
    }
    val engine = remember(pdfIdentityKey) { pdfFile?.takeIf { it.exists() }?.let { PdfRenderEngine(it) } }
    val matteColorArgb = referencePdfMatteColorArgb(
        preferDarkMode = preferDarkMode,
        lightMatteColorArgb = android.graphics.Color.WHITE
    )
    // Plain size-bounded cache. Do NOT recycle on eviction: asImageBitmap() shares the buffer with a
    // live Compose Image, so recycling an evicted-but-still-drawn page crashes with
    // "Canvas: trying to use a recycled bitmap". GC reclaims evicted pages safely.
    val basePageCache = remember(pdfIdentityKey) { LruCache<Int, Bitmap>(6) }
    // Cheap low-res placeholder cache, keyed the same way as basePageCache. Shown immediately
    // on page entry while the full-res base render is debounced (see below) — avoids firing a
    // full-size decode for every page landed on during a fast tap-through. The shared engine
    // samples worker JXLs first and renders the PDF only when no usable preview is available.
    val thumbnailCache = remember(pdfIdentityKey, matteColorArgb) { LruCache<Int, Bitmap>(20) }
    DisposableEffect(engine) {
        onDispose {
            basePageCache.evictAll()
            thumbnailCache.evictAll()
            val closingEngine = engine
            if (closingEngine != null) {
                pdfRenderEngineDisposalScope.launch {
                    withContext(NonCancellable) {
                        closingEngine.close()
                    }
                }
            }
        }
    }

    var totalPages by remember(engine) { mutableIntStateOf(0) }
    var viewportState by remember(engine) { mutableStateOf(PdfViewportState()) }
    var isInteracting by remember(engine) { mutableStateOf(false) }
    var pageAspectRatio by remember(engine, currentPage) { mutableStateOf<Float?>(null) }
    var renderState by remember(engine, currentPage) { mutableStateOf<PdfRenderUiState>(PdfRenderUiState.Loading) }
    val emptyCanvasColor = referencePdfCanvasColor(
        preferDarkMode = preferDarkMode,
        lightCanvasColor = MaterialTheme.colorScheme.surface
    )
    var baseBitmap by remember(engine, currentPage) { mutableStateOf<Bitmap?>(null) }
    var thumbnailBitmap by remember(engine, currentPage, matteColorArgb) { mutableStateOf<Bitmap?>(null) }
    var detailBitmap by remember(engine, currentPage) { mutableStateOf<Bitmap?>(null) }
    var detailForViewport by remember(engine, currentPage) { mutableStateOf<QuantizedViewportState?>(null) }
    // Fallback bitmap: the last successfully rendered page bitmap. Shown while the new page
    // is still rendering to prevent a blank-screen flash on page transitions.
    var fallbackBitmap by remember(engine) { mutableStateOf<Bitmap?>(null) }
    // Slide animation state: direction (-1 back / 1 fwd), captured outgoing bitmap, and progress.
    var pageSlideDir by remember { mutableIntStateOf(0) }
    var slideOutBitmap by remember { mutableStateOf<Bitmap?>(null) }
    val slideProgress = remember { Animatable(1f) }
    val paneScope = rememberCoroutineScope()
    var showToc by remember { mutableStateOf(false) }
    val tocThumbCache = remember(engine, matteColorArgb) { mutableStateMapOf<Int, Bitmap?>() }
    val tocLruOrder = remember(engine, matteColorArgb) { mutableListOf<Int>() }
    val tocLoadedCount by remember { derivedStateOf { tocThumbCache.count { it.value != null } } }

    LaunchedEffect(engine) {
        totalPages = withContext(Dispatchers.IO) { engine?.pageCount() ?: 0 }
        val clamped = currentPage.coerceIn(1, totalPages.coerceAtLeast(1))
        if (clamped != currentPage) onCurrentPageChange(clamped)
        onTotalPagesChanged(totalPages)
    }

    LaunchedEffect(tocRequestToken, totalPages) {
        if (tocRequestToken > 0) {
            if (onOpenSheetNavigator != null) {
                onOpenSheetNavigator()
            } else if (totalPages > 0) {
                showToc = true
            }
        }
    }

    LaunchedEffect(currentPage) {
        viewportState = viewportState.copy(zoom = 1f, panX = 0f, panY = 0f)
        detailBitmap = null
        detailForViewport = null
    }
    // Keep fallbackBitmap up-to-date so new pages fade in over the previous page.
    SideEffect {
        if (baseBitmap != null) fallbackBitmap = baseBitmap
    }

    SideEffect {
        onViewportStateChange(viewportState)
    }

    LaunchedEffect(engine, currentPage, totalPages) {
        if (engine == null || totalPages <= 0) {
            pageAspectRatio = null
            return@LaunchedEffect
        }
        pageAspectRatio = withContext(Dispatchers.IO) {
            engine.pageAspectRatio((currentPage - 1).coerceAtLeast(0))
        }
    }

    LaunchedEffect(engine, currentPage, totalPages, viewportState.viewSize, matteColorArgb) {
        if (engine == null || totalPages <= 0) {
            renderState = PdfRenderUiState.Error(unreadableText)
            return@LaunchedEffect
        }
        val viewSize = viewportState.viewSize
        if (viewSize == IntSize.Zero) return@LaunchedEffect
        val cached = basePageCache.get(currentPage)
        if (cached != null && !cached.isRecycled) {
            baseBitmap = cached
            return@LaunchedEffect
        }
        // Debounce: a rapid run of page changes cancels-and-restarts this effect (currentPage
        // is a key), so only the page the user actually settles on survives long enough to
        // reach the real decode below. The thumbnail effect above has no such delay, so the
        // page is never blank during the wait.
        delay(120)
        val renderedBase = withContext(Dispatchers.IO) {
            engine.renderBasePage(
                pageIndex = (currentPage - 1).coerceAtLeast(0),
                viewSize = viewSize,
                matteColorArgb = matteColorArgb
            )
        }
        if (renderedBase != null) {
            basePageCache.put(currentPage, renderedBase)
            baseBitmap = renderedBase
        }
    }

    // Instant low-res placeholder: no debounce, no viewSize dependency (renderThumbnail uses a
    // fixed default width), so it can start decoding before layout even completes.
    LaunchedEffect(engine, currentPage, totalPages, matteColorArgb) {
        if (engine == null || totalPages <= 0) return@LaunchedEffect
        val cachedThumb = thumbnailCache.get(currentPage)
        if (cachedThumb != null && !cachedThumb.isRecycled) {
            thumbnailBitmap = cachedThumb
            return@LaunchedEffect
        }
        val thumb = withContext(Dispatchers.IO) {
            engine.renderThumbnail(
                pageIndex = (currentPage - 1).coerceAtLeast(0),
                matteColorArgb = matteColorArgb
            )
        }
        if (thumb != null) {
            thumbnailCache.put(currentPage, thumb)
            thumbnailBitmap = thumb
        }
    }

    LaunchedEffect(engine, currentPage, totalPages, matteColorArgb) {
        if (engine == null || totalPages <= 0) {
            renderState = PdfRenderUiState.Error(unreadableText)
            return@LaunchedEffect
        }
        snapshotFlow { viewportState to isInteracting }
            .distinctUntilChanged { old, new ->
                old.second == new.second && old.first.quantized() == new.first.quantized()
            }
            .debounce(120)
            .collectLatest { (viewport, interacting) ->
                if (viewport.viewSize == IntSize.Zero || interacting) return@collectLatest
                val quantized = viewport.quantized()
                renderState = PdfRenderUiState.Loading
                try {
                    val bitmap = withContext(Dispatchers.IO) {
                        engine.renderViewportTile(
                            pageIndex = (currentPage - 1).coerceAtLeast(0),
                            viewport = viewport,
                            matteColorArgb = matteColorArgb
                        )
                    }
                    if (bitmap != null) {
                        detailBitmap = bitmap
                        detailForViewport = quantized
                        renderState = PdfRenderUiState.Ready(bitmap)
                    } else {
                        renderState = PdfRenderUiState.Error(unreadableText)
                    }
                } catch (e: Exception) {
                    renderState = PdfRenderUiState.Error("Render error: ${e.localizedMessage}")
                }
            }
    }

    if (showToc && onOpenSheetNavigator == null) {
        val navigatorListState = androidx.compose.foundation.lazy.rememberLazyListState()
        ReferenceTocSheet(
            listState = navigatorListState,
            pageCount = totalPages,
            currentPage = currentPage,
            loadedCount = tocLoadedCount,
            tocThumbCache = tocThumbCache,
            onSelectPage = {
                onCurrentPageChange(it)
                showToc = false
            },
            onDismiss = { showToc = false }
        )

        LaunchedEffect(navigatorListState, totalPages, engine, matteColorArgb) {
            if (!showToc || totalPages <= 0 || engine == null) return@LaunchedEffect
            snapshotFlow { navigatorListState.layoutInfo.visibleItemsInfo.map { it.index } }
                .distinctUntilChanged()
                .collectLatest { visibleIndices ->
                    for (page in navigatorPreviewPages((1..totalPages).toList(), visibleIndices)) {
                        if (!tocThumbCache.containsKey(page)) {
                            val thumb = withContext(Dispatchers.IO) {
                                engine.renderThumbnail(page - 1, matteColorArgb = matteColorArgb)
                            }
                            tocThumbCache[page] = thumb
                        }
                        tocLruOrder.remove(page)
                        tocLruOrder.add(page)
                        trimTocCache(tocThumbCache, tocLruOrder, maxEntries = 80)
                        yield()
                    }
                }
        }
    }

    val displayPage = displayPageOverride ?: currentPage
    val displayTotalPages = (displayTotalPagesOverride ?: totalPages).coerceAtLeast(0)
    val stepPage: (Int) -> Unit = { delta ->
        if (delta < 0 && displayPage > 1) {
            pageSlideDir = -1
            slideOutBitmap = baseBitmap ?: thumbnailBitmap ?: fallbackBitmap
            paneScope.launch {
                slideProgress.snapTo(0f)
                slideProgress.animateTo(1f, animationSpec = tween(280, easing = FastOutSlowInEasing))
                slideOutBitmap = null
            }
            if (onStepPage != null) onStepPage(-1)
            else onCurrentPageChange((currentPage - 1).coerceAtLeast(1))
        } else if (delta > 0 && displayPage < displayTotalPages) {
            pageSlideDir = 1
            slideOutBitmap = baseBitmap ?: thumbnailBitmap ?: fallbackBitmap
            paneScope.launch {
                slideProgress.snapTo(0f)
                slideProgress.animateTo(1f, animationSpec = tween(280, easing = FastOutSlowInEasing))
                slideOutBitmap = null
            }
            if (onStepPage != null) onStepPage(1)
            else onCurrentPageChange((currentPage + 1).coerceAtMost(totalPages.coerceAtLeast(1)))
        }
    }

    if (pageStepper != null) {
        SideEffect { pageStepper.step = stepPage }
        DisposableEffect(pageStepper) { onDispose { pageStepper.step = null } }
    }

    Column(modifier = modifier.padding(innerPadding), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (showHeaderRow) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                showDocControls?.invoke(this)
                Spacer(Modifier.weight(1f))
                if (navigatorInHeader) {
                    if (showNavigationButtons) {
                        SheetNavigatorPill(
                            displayPage = displayPage,
                            displayTotalPages = displayTotalPages,
                            onPrevious = { stepPage(-1) },
                            onOpenList = {
                                if (onOpenSheetNavigator != null) {
                                    onOpenSheetNavigator()
                                } else {
                                    showToc = true
                                }
                            },
                            onNext = { stepPage(1) },
                            modifier = Modifier.padding(end = 6.dp)
                        )
                    }
                } else {
                    Text("Page $displayPage/$displayTotalPages", style = MaterialTheme.typography.bodySmall)
                }
            }
        }

        Surface(
            // Theme snow falls behind the PDF page, never over it.
            modifier = Modifier.fillMaxSize().themeEffectsShield(),
            color = emptyCanvasColor,
            shape = MaterialTheme.shapes.medium,
            tonalElevation = 0.dp  // 0 so the container colour matches the PDF matte exactly
        ) {
            when {
                pdfFile == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(missingText, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                totalPages <= 0 -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(unreadableText, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                else -> {
                    Box(Modifier.fillMaxSize().padding(contentPadding)) {
                        val vw = viewportState.viewSize.width.toFloat().coerceAtLeast(1f)
                        val isSliding = slideProgress.value < 1f
                        // Kept visible through interaction now (continuous-scroll's crop tiles
                        // proved this reads much smoother than dropping to the blurry upscaled
                        // base every time you touch the screen) — ZoomablePdfImage applies a
                        // corrective delta-transform so the bitmap tracks the live pan/zoom
                        // instead of needing an exact match. Still requires a same-size capture:
                        // a resize (rotation, split-pane change) invalidates the geometry the
                        // correction math assumes, so fall back to base-only until a fresh
                        // detail render lands for the new size.
                        val shouldShowDetail = detailBitmap != null &&
                            detailForViewport?.width == viewportState.viewSize.width &&
                            detailForViewport?.height == viewportState.viewSize.height

                        // Old page slides out while the new page slides in.
                        val snapSlideOut = slideOutBitmap
                        if (snapSlideOut != null && !snapSlideOut.isRecycled) {
                            Image(
                                bitmap = snapSlideOut.asImageBitmap(),
                                contentDescription = "PDF Image",
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer {
                                        translationX = -slideProgress.value * vw * pageSlideDir
                                    },
                                contentScale = ContentScale.Fit
                            )
                        }

                        ZoomablePdfImage(
                            // Suppress fallback during slide — the slideOutBitmap layer covers it.
                            baseBitmap = baseBitmap ?: (if (!isSliding) (thumbnailBitmap ?: fallbackBitmap) else null),
                            detailBitmap = if (shouldShowDetail) detailBitmap else null,
                            detailCaptured = if (shouldShowDetail) detailForViewport else null,
                            pageKey = currentPage,
                            onViewportStateChanged = { viewportState = it },
                            onInteractionChanged = { isInteracting = it },
                            pageAspectRatio = pageAspectRatio,
                            emptyCanvasColor = emptyCanvasColor,
                            onGutterTapStep = null, // replaced by overlay arrow buttons
                            // No tap-to-hide-chrome while inking; it holds the ink toolbar.
                            onSingleTap = if (markupEnabled) null else onSingleTap,
                            allowStylusGestures = !markupEnabled,
                            allowFingerGestures = !markupEnabled || !(markupToolState?.allowFingerDrawing ?: false),
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    // Deferred read: drives only a draw-phase update, no recomposition.
                                    translationX = (1f - slideProgress.value) * vw * pageSlideDir
                                }
                        )

                        if (markupToolState != null &&
                            onMarkupStrokeAdded != null &&
                            onMarkupStrokeErased != null &&
                            (markupEnabled || markupStrokes.isNotEmpty())
                        ) {
                            PdfMarkupOverlay(
                                modifier = Modifier.fillMaxSize(),
                                viewportState = viewportState,
                                pageAspectRatio = pageAspectRatio,
                                activeStrokes = markupStrokes,
                                inputEnabled = markupEnabled,
                                activeTool = markupToolState.activeTool,
                                activeColor = markupToolState.activeColor,
                                activeThickness = markupToolState.activeThickness,
                                allowFingerDrawing = markupToolState.allowFingerDrawing,
                                onStylusButtonEraserChanged = {
                                    markupToolState.isStylusButtonEraserActive = it
                                },
                                onStrokeAdded = onMarkupStrokeAdded,
                                onStrokeErased = onMarkupStrokeErased
                            )
                        }

                        if (onToggleMarkupEnabled != null && showMarkupToggleButton) {
                            IconButton(
                                onClick = onToggleMarkupEnabled,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(8.dp)
                                    .background(
                                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.82f),
                                        shape = CircleShape
                                    )
                            ) {
                                Icon(
                                    MarkupPenIcon,
                                    contentDescription = if (markupEnabled) "Disable drawing" else "Enable drawing",
                                    tint = if (markupEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }

                        // ── Page-navigation arrow buttons ────────────────────────
                        // Always visible, centred on the left and right edges.
                        if (displayTotalPages > 1) {
                            val arrowAlpha = if ((baseBitmap ?: thumbnailBitmap ?: fallbackBitmap) != null) 0.55f else 0f
                            // 50% smaller when in split-pane view so they don't crowd the shared space.
                            val arrowBtnSize = if (compactArrows) 36.dp else 72.dp
                            val arrowIconSize = if (compactArrows) 18.dp else 36.dp
                            // Previous-page arrow (left)
                            IconButton(
                                onClick = { stepPage(-1) },
                                enabled = displayPage > 1,
                                modifier = Modifier
                                    .align(Alignment.CenterStart)
                                    .padding(start = 4.dp)
                                    .size(arrowBtnSize)
                                    .background(
                                        MaterialTheme.colorScheme.surface.copy(alpha = arrowAlpha),
                                        shape = CircleShape
                                    )
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Previous page",
                                    modifier = Modifier.size(arrowIconSize),
                                    tint = MaterialTheme.colorScheme.onSurface.copy(alpha = if (displayPage > 1) 0.9f else 0.35f)
                                )
                            }
                            // Next-page arrow (right)
                            IconButton(
                                onClick = { stepPage(1) },
                                enabled = displayPage < displayTotalPages,
                                modifier = Modifier
                                    .align(Alignment.CenterEnd)
                                    .padding(end = 4.dp)
                                    .size(arrowBtnSize)
                                    .background(
                                        MaterialTheme.colorScheme.surface.copy(alpha = arrowAlpha),
                                        shape = CircleShape
                                    )
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Filled.ArrowForward,
                                    contentDescription = "Next page",
                                    modifier = Modifier.size(arrowIconSize),
                                    tint = MaterialTheme.colorScheme.onSurface.copy(alpha = if (displayPage < displayTotalPages) 0.9f else 0.35f)
                                )
                            }
                        }
                        when (renderState) {
                            is PdfRenderUiState.Error -> {
                                val message = (renderState as PdfRenderUiState.Error).message
                                Box(
                                         modifier = Modifier
                                             .align(Alignment.BottomCenter)
                                             .padding(10.dp)
                                             .background(
                                                 color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.9f),
                                                 shape = RoundedCornerShape(6.dp)
                                             )
                                             .padding(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Text(message, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onErrorContainer)
                                }
                            }
                            is PdfRenderUiState.Ready, is PdfRenderUiState.Loading -> Unit
                        }

                        if (showNavigationButtons && !navigatorInHeader) {
                            SheetNavigatorPill(
                                displayPage = displayPage,
                                displayTotalPages = displayTotalPages,
                                onPrevious = { stepPage(-1) },
                                onOpenList = {
                                    if (onOpenSheetNavigator != null) {
                                        onOpenSheetNavigator()
                                    } else {
                                        showToc = true
                                    }
                                },
                                onNext = { stepPage(1) },
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(top = if (onToggleMarkupEnabled != null) 52.dp else 8.dp, end = 6.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Prev / sheet-list / "n/N" / next pill. Floats over the PDF, or sits in the header row (see `navigatorInHeader`). */
@Composable
internal fun SheetNavigatorPill(
    displayPage: Int,
    displayTotalPages: Int,
    onPrevious: () -> Unit,
    onOpenList: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.92f),
        tonalElevation = 3.dp,
        shape = MaterialTheme.shapes.medium,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            androidx.compose.material3.IconButton(
                onClick = onPrevious,
                enabled = displayTotalPages > 0 && displayPage > 1,
                modifier = Modifier.size(38.dp)
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Previous",
                    modifier = Modifier.size(20.dp)
                )
            }
            androidx.compose.material3.IconButton(
                onClick = onOpenList,
                enabled = displayTotalPages > 0,
                modifier = Modifier.size(38.dp)
            ) {
                Icon(
                    ViewerSheetListIcon,
                    contentDescription = "Sheet list",
                    modifier = Modifier.size(20.dp)
                )
            }
            Text(
                "$displayPage/$displayTotalPages",
                style = MaterialTheme.typography.labelSmall
            )
            androidx.compose.material3.IconButton(
                onClick = onNext,
                enabled = displayTotalPages > 0 && displayPage < displayTotalPages,
                modifier = Modifier.size(38.dp)
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = "Next",
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun ZoomablePdfImage(
    baseBitmap: Bitmap?,
    detailBitmap: Bitmap?,
    detailCaptured: QuantizedViewportState?,
    pageKey: Int,
    onViewportStateChanged: (PdfViewportState) -> Unit,
    onInteractionChanged: (Boolean) -> Unit,
    pageAspectRatio: Float?,
    emptyCanvasColor: Color,
    onGutterTapStep: ((Int) -> Unit)?,
    modifier: Modifier = Modifier,
    onSingleTap: (() -> Unit)? = null,
    allowStylusGestures: Boolean = true,
    allowFingerGestures: Boolean = true
) {
    var viewSize by remember { mutableStateOf(IntSize.Zero) }
    var zoom by remember(pageKey) { mutableFloatStateOf(1f) }
    var panX by remember(pageKey) { mutableFloatStateOf(0f) }
    var panY by remember(pageKey) { mutableFloatStateOf(0f) }
    val minZoom = 1f
    val maxZoom = 20f
    val tapSlopPx = LocalViewConfiguration.current.touchSlop
    val gutterPanTolerancePx = 24f

    fun clampPan(targetZoom: Float, x: Float, y: Float): Pair<Float, Float> {
        if (viewSize == IntSize.Zero || targetZoom <= minZoom) return 0f to 0f
        val vw = viewSize.width.toFloat().coerceAtLeast(1f)
        val vh = viewSize.height.toFloat().coerceAtLeast(1f)
        val aspect = pageAspectRatio ?: (baseBitmap?.let {
            it.width.toFloat().coerceAtLeast(1f) / it.height.toFloat().coerceAtLeast(1f)
        } ?: 1f)
        val fitWidth = minOf(vw, vh * aspect)
        val fitHeight = minOf(vh, vw / aspect)
        val scaledWidth = fitWidth * targetZoom
        val scaledHeight = fitHeight * targetZoom
        val maxPanX = ((scaledWidth - vw) / 2f).coerceAtLeast(0f)
        val maxPanY = ((scaledHeight - vh) / 2f).coerceAtLeast(0f)
        return x.coerceIn(-maxPanX, maxPanX) to y.coerceIn(-maxPanY, maxPanY)
    }

    fun emitViewport() {
        onViewportStateChanged(PdfViewportState(zoom = zoom, panX = panX, panY = panY, viewSize = viewSize))
    }

    LaunchedEffect(pageKey, viewSize) {
        val (clampedX, clampedY) = clampPan(zoom, panX, panY)
        panX = clampedX
        panY = clampedY
        emitViewport()
    }

    Box(
        modifier = modifier
            .onSizeChanged {
                if (viewSize != it) {
                    AppLog.d("ReferencePdfPane", "ZoomablePdfImage size changed to: ${it.width}x${it.height}")
                    viewSize = it
                    emitViewport()
                }
            }
            .then(
                if (allowStylusGestures || allowFingerGestures) {
                    Modifier.pointerInput(pageKey, allowStylusGestures, allowFingerGestures) {
                        awaitEachGesture {
                            val firstDown = awaitFirstDown(requireUnconsumed = false)
                            val isStylusGesture =
                                firstDown.type == androidx.compose.ui.input.pointer.PointerType.Stylus ||
                                    firstDown.type == androidx.compose.ui.input.pointer.PointerType.Eraser
                            val shouldHandleGesture = if (isStylusGesture) allowStylusGestures else allowFingerGestures
                            if (!shouldHandleGesture) {
                                do {
                                    val blockedEvent = awaitPointerEvent()
                                } while (blockedEvent.changes.any { it.pressed })
                                return@awaitEachGesture
                            }
                            onInteractionChanged(true)
                            var pointerCountMax = 1
                            var maxMoveDistance = 0f
                            var hadTransformInput = false
                            var stylusTookOver = false
                            do {
                                val event = awaitPointerEvent()
                                // Pen landing on a resting palm while inking: the stroke belongs to
                                // the markup overlay above us. Stop here so the palm + pen centroid
                                // doesn't pan the page under the stroke; awaitEachGesture then
                                // waits for every pointer to lift.
                                if (!allowStylusGestures && event.changes.any { it.pressed && isStylusPointerType(it.type) }) {
                                    stylusTookOver = true
                                    break
                                }
                                pointerCountMax = max(pointerCountMax, event.changes.count { it.pressed })
                                val tracked = event.changes.firstOrNull { it.id == firstDown.id }
                                    ?: event.changes.firstOrNull { it.pressed }
                                    ?: event.changes.firstOrNull()
                                if (tracked != null) {
                                    val dx = tracked.position.x - firstDown.position.x
                                    val dy = tracked.position.y - firstDown.position.y
                                    maxMoveDistance = max(maxMoveDistance, sqrt(dx * dx + dy * dy))
                                }
                                val zoomChange = event.calculateZoom()
                                val panChange = event.calculatePan()
                                if (abs(zoomChange - 1f) > 0.001f || abs(panChange.x) > 0.5f || abs(panChange.y) > 0.5f) {
                                    hadTransformInput = true
                                }
                                val centroid = event.calculateCentroid(useCurrent = true)
                                val next = computeZoomPan(
                                    zoom = zoom,
                                    panX = panX,
                                    panY = panY,
                                    zoomChange = zoomChange,
                                    panChange = panChange,
                                    centroid = centroid,
                                    viewWidth = viewSize.width,
                                    viewHeight = viewSize.height,
                                    minZoom = minZoom,
                                    maxZoom = maxZoom
                                )
                                val (clampedX, clampedY) = clampPan(next.zoom, next.panX, next.panY)
                                zoom = next.zoom
                                panX = clampedX
                                panY = clampedY
                                emitViewport()
                            } while (event.changes.any { it.pressed })
                            onInteractionChanged(false)
                            emitViewport()
                            if (stylusTookOver) return@awaitEachGesture

                            val isSingleTap = pointerCountMax == 1 &&
                                !hadTransformInput &&
                                maxMoveDistance <= tapSlopPx
                            var gutterHandled = false
                            if (isSingleTap && onGutterTapStep != null && isFitStateForSideGutterNavigation(
                                    zoom = zoom,
                                    panX = panX,
                                    panY = panY,
                                    panTolerancePx = gutterPanTolerancePx
                                )
                            ) {
                                when (
                                    classifySideGutterTap(
                                        tapX = firstDown.position.x,
                                        viewSize = viewSize,
                                        pageAspectRatio = pageAspectRatio
                                    )
                                ) {
                                    SideGutterTapRegion.LEFT -> { onGutterTapStep(-1); gutterHandled = true }
                                    SideGutterTapRegion.RIGHT -> { onGutterTapStep(1); gutterHandled = true }
                                    SideGutterTapRegion.NONE -> Unit
                                }
                            }
                            if (isSingleTap && !gutterHandled) {
                                onSingleTap?.invoke()
                            }
                        }
                    }
                } else {
                    Modifier
                }
            )
    ) {
        if (baseBitmap != null) {
            Image(
                bitmap = baseBitmap.asImageBitmap(),
                contentDescription = "Reference page",
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = zoom
                        scaleY = zoom
                        translationX = panX
                        translationY = panY
                    },
                contentScale = ContentScale.Fit
            )
            if (detailBitmap != null) {
                // detailBitmap was rendered to exactly fill the box at detailCaptured's
                // zoom/pan. If the live zoom/pan has moved on since, a relative delta-transform
                // (center-pivot, matching graphicsLayer's own pivot) keeps it correctly
                // positioned over the page instead of needing a fresh render on every frame —
                // same trick continuous-scroll's crop tiles get for free from inheriting their
                // page's ancestor transform. Identity (no-op) when nothing has changed since
                // capture.
                val relative = computeDetailRelativeTransform(
                    liveZoom = zoom,
                    livePanX = panX,
                    livePanY = panY,
                    capturedZoom = detailCaptured?.zoomX100?.let { it / 100f } ?: zoom,
                    capturedPanX = detailCaptured?.panX?.toFloat() ?: panX,
                    capturedPanY = detailCaptured?.panY?.toFloat() ?: panY
                )
                Image(
                    bitmap = detailBitmap.asImageBitmap(),
                    contentDescription = "Reference page detail",
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = relative.zoom
                            scaleY = relative.zoom
                            translationX = relative.panX
                            translationY = relative.panY
                        },
                    contentScale = ContentScale.Fit
                )
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        emptyCanvasColor
                    )
            )
        }
    }
}

internal fun classifySideGutterTap(
    tapX: Float,
    viewSize: IntSize,
    pageAspectRatio: Float?
): SideGutterTapRegion {
    if (viewSize.width <= 0 || viewSize.height <= 0) return SideGutterTapRegion.NONE
    val aspect = pageAspectRatio?.takeIf { it > 0f } ?: return SideGutterTapRegion.NONE
    val fitted = fittedPageBounds(viewSize, aspect) ?: return SideGutterTapRegion.NONE
    if (fitted.hasNoSideGutters) return SideGutterTapRegion.NONE
    return when {
        tapX < fitted.left -> SideGutterTapRegion.LEFT
        tapX > fitted.right -> SideGutterTapRegion.RIGHT
        else -> SideGutterTapRegion.NONE
    }
}

internal fun isFitStateForSideGutterNavigation(
    zoom: Float,
    panX: Float,
    panY: Float,
    panTolerancePx: Float
): Boolean {
    return zoom <= 1.02f &&
        abs(panX) <= panTolerancePx &&
        abs(panY) <= panTolerancePx
}

private data class FittedPageBounds(
    val left: Float,
    val right: Float,
    val hasNoSideGutters: Boolean
)

private fun fittedPageBounds(viewSize: IntSize, aspect: Float): FittedPageBounds? {
    if (viewSize.width <= 0 || viewSize.height <= 0 || aspect <= 0f) return null
    val vw = viewSize.width.toFloat().coerceAtLeast(1f)
    val vh = viewSize.height.toFloat().coerceAtLeast(1f)
    val fitWidth = minOf(vw, vh * aspect)
    val sideGutter = ((vw - fitWidth) / 2f).coerceAtLeast(0f)
    return FittedPageBounds(
        left = sideGutter,
        right = sideGutter + fitWidth,
        hasNoSideGutters = sideGutter <= 0.5f
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
private fun ReferenceTocSheet(
    listState: androidx.compose.foundation.lazy.LazyListState,
    pageCount: Int,
    currentPage: Int,
    loadedCount: Int,
    tocThumbCache: Map<Int, Bitmap?>,
    onSelectPage: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val pages = remember(pageCount) { if (pageCount <= 0) emptyList() else (1..pageCount).toList() }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        ImmersiveDialogDecor()
        Column(modifier = Modifier.fillMaxWidth().height(620.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Sheet Navigator", style = MaterialTheme.typography.titleLarge)
            }
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(pages, key = { it }) { page ->
                    val selected = page == currentPage
                    val thumb = tocThumbCache[page]
                    Surface(
                        tonalElevation = if (selected) 3.dp else 1.dp,
                        shape = MaterialTheme.shapes.medium,
                        color = if (selected) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                        } else {
                            MaterialTheme.colorScheme.surface
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .combinedClickable(onClick = { onSelectPage(page) }, onLongClick = { onSelectPage(page) })
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(width = 120.dp, height = 90.dp)
                                    .background(MaterialTheme.colorScheme.surfaceVariant, shape = MaterialTheme.shapes.small),
                                contentAlignment = Alignment.Center
                            ) {
                                if (thumb != null) {
                                    Image(
                                        bitmap = thumb.asImageBitmap(),
                                        contentDescription = "Page $page",
                                        modifier = Modifier.fillMaxSize(),
                                        contentScale = ContentScale.Fit
                                    )
                                } else {
                                    Text(
                                        if (tocThumbCache.containsKey(page)) "No preview" else "Loading preview…",
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            }
                            Spacer(Modifier.width(10.dp))
                            Text(
                                "Sheet $page",
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }
    }
}

internal data class ZoomPanResult(
    val zoom: Float,
    val panX: Float,
    val panY: Float
)

/**
 * Computes the next zoom + pan from a transform gesture frame, compensating for
 * graphicsLayer's center-anchored scaling so the pinch centroid stays under the
 * fingers instead of the zoom appearing to originate from the view's center.
 *
 * Guards against an unspecified centroid: [calculateCentroid] returns
 * [Offset.Unspecified] (NaN, NaN) on the terminal frame of a gesture once all
 * pointers have lifted. Without the guard, `anchor * (1f - appliedZoomChange)`
 * evaluates to `NaN * 0f == NaN`, poisoning the pan offsets and crashing later
 * in `roundToInt()` ("Cannot round NaN value"). When there is no valid centroid
 * there is no anchor to compensate around, so the anchor contribution is zero.
 */
internal fun computeZoomPan(
    zoom: Float,
    panX: Float,
    panY: Float,
    zoomChange: Float,
    panChange: Offset,
    centroid: Offset,
    viewWidth: Int,
    viewHeight: Int,
    minZoom: Float,
    maxZoom: Float
): ZoomPanResult {
    val nextZoom = (zoom * zoomChange).coerceIn(minZoom, maxZoom)
    val appliedZoomChange = if (zoom == 0f) 1f else nextZoom / zoom
    val anchorX = if (centroid.isSpecified) centroid.x - viewWidth / 2f else 0f
    val anchorY = if (centroid.isSpecified) centroid.y - viewHeight / 2f else 0f
    val nextPanX = panX * appliedZoomChange + panChange.x + anchorX * (1f - appliedZoomChange)
    val nextPanY = panY * appliedZoomChange + panChange.y + anchorY * (1f - appliedZoomChange)
    return ZoomPanResult(zoom = nextZoom, panX = nextPanX, panY = nextPanY)
}

/**
 * Relative delta-transform between a captured (already-rendered) viewport and the live one, so a
 * bitmap rendered for the captured viewport can keep tracking the live pan/zoom without a fresh
 * render every frame. Both scale and translate use graphicsLayer's own center pivot convention.
 * Derivation: a box-local point p appears on screen at `center + (p-center)*zoom + pan` for
 * either viewport. Solving for the same page point p under both and re-arranging to express the
 * captured bitmap's own coordinate space in terms of the live one's yields `relativeScale =
 * liveZoom/capturedZoom` and `relativePan = livePan - relativeScale * capturedPan` — the
 * `center` terms cancel because graphicsLayer already pivots around center by default.
 * Identity (no-op) when live == captured.
 */
internal fun computeDetailRelativeTransform(
    liveZoom: Float,
    livePanX: Float,
    livePanY: Float,
    capturedZoom: Float,
    capturedPanX: Float,
    capturedPanY: Float
): ZoomPanResult {
    val relativeScale = if (capturedZoom != 0f) liveZoom / capturedZoom else 1f
    return ZoomPanResult(
        zoom = relativeScale,
        panX = livePanX - relativeScale * capturedPanX,
        panY = livePanY - relativeScale * capturedPanY
    )
}

private data class QuantizedViewportState(
    val zoomX100: Int,
    val panX: Int,
    val panY: Int,
    val width: Int,
    val height: Int
)

private fun PdfViewportState.quantized(): QuantizedViewportState {
    return QuantizedViewportState(
        zoomX100 = (zoom * 100f).roundToInt(),
        panX = panX.roundToInt(),
        panY = panY.roundToInt(),
        width = viewSize.width,
        height = viewSize.height
    )
}

private fun trimTocCache(
    cache: MutableMap<Int, Bitmap?>,
    lruOrder: MutableList<Int>,
    maxEntries: Int
) {
    while (cache.size > maxEntries && lruOrder.isNotEmpty()) {
        val oldest = lruOrder.removeAt(0)
        cache.remove(oldest)
    }
}
