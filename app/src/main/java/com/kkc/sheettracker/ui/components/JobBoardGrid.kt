package com.kkc.sheettracker.ui.components

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.Icon
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.size
import com.kkc.sheettracker.ui.components.icons.DragGripIcon
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.ReorderableLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kkc.sheettracker.data.JobRepository
import com.kkc.sheettracker.data.models.JobLabel
import com.kkc.sheettracker.ui.theme.LocalKKCIsDarkTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs
import android.util.LruCache
import java.io.File

// ---------------------------------------------------------------------------
// Board card state cache
// ---------------------------------------------------------------------------

// Sized by bitmap bytes, not entry count. Survives the grid leaving composition so returning to
// the list is instant; entries are revalidated against the PDF signature when scanGeneration moves
// on, and a miss falls back to the disk cache before re-rendering the PDF.
private val cardStateCache = object : LruCache<String, CardState>(boardCardCacheBytes()) {
    override fun sizeOf(key: String, value: CardState): Int =
        ((value.thumbnail?.byteCount ?: 0) / 1024).coerceAtLeast(1)
}

private const val BOARD_THUMBNAIL_WIDTH = 600

// LruCache units are KiB (see sizeOf): one eighth of the heap, between 32 and 96 MB.
private fun boardCardCacheBytes(): Int =
    (Runtime.getRuntime().maxMemory() / 8 / 1024).coerceIn(32L * 1024, 96L * 1024).toInt()

private fun boardCardCacheKey(folderName: String, preferDarkMode: Boolean): String =
    "$folderName|dark=$preferDarkMode"

fun clearBoardCardCache() {
    cardStateCache.evictAll()
}

// ---------------------------------------------------------------------------
// Public API
// ---------------------------------------------------------------------------

data class JobBoardItem(
    val folderName: String,
    val jobNumber: String,
    val jobName: String,
    val labels: List<JobLabel> = emptyList()
)

@Composable
private fun SectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
            .padding(horizontal = 12.dp, vertical = 8.dp)
    )
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun JobBoardGrid(
    items: List<JobBoardItem>,
    jobRepository: JobRepository,
    onItemClick: (JobBoardItem) -> Unit,
    modifier: Modifier = Modifier,
    pendingItems: List<JobBoardItem> = emptyList(),
    columns: Int = 3,
    scanGeneration: Long = 0L,
    header: (LazyGridScope.() -> Unit)? = null,
    gridState: LazyGridState = rememberLazyGridState(),
    reorderState: ReorderableLazyGridState? = null,
    showDragHandle: Boolean = false,
    onDragStopped: () -> Unit = {}
) {
    val appContext = LocalContext.current.applicationContext
    val diskCache = remember(appContext) {
        BoardThumbnailDiskCache(File(appContext.cacheDir, "board_thumbnails"))
    }
    LaunchedEffect(diskCache) {
        withContext(Dispatchers.IO) { diskCache.prune() }
    }

    val animationsDisabled = LocalLowEndMode.current.animationsDisabled
    var expandedItem by remember { mutableStateOf<JobBoardItem?>(null) }
    val preferDarkMode = LocalKKCIsDarkTheme.current
    val navBarDeco = LocalNavBarDecoration.current
    val listBottomPadding = appNavBottomPadding(if (navBarDeco.searchDecoration != null) 172.dp else 112.dp)

    SharedTransitionLayout(modifier = modifier) {
        Box(modifier = Modifier.fillMaxSize()) {
            LazyVerticalGrid(
                columns = GridCells.Fixed(columns),
                state = gridState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 12.dp, top = 12.dp, end = 12.dp, bottom = listBottomPadding),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                header?.invoke(this)
                // Active Production section header (only when pending section exists)
                if (pendingItems.isNotEmpty()) {
                    item(span = { GridItemSpan(maxCurrentLineSpan) }) {
                        SectionHeader("Active Production")
                    }
                }
                items(items, key = { it.folderName }) { item ->
                    if (reorderState != null) {
                        ReorderableItem(
                            reorderState,
                            key = item.folderName,
                            animateItemModifier = if (animationsDisabled) Modifier else Modifier.animateItem()
                        ) {
                            JobBoardCard(
                                item = item,
                                jobRepository = jobRepository,
                                diskCache = diskCache,
                                scanGeneration = scanGeneration,
                                onClick = { onItemClick(item) },
                                onLongClick = { expandedItem = item },
                                sharedTransitionScope = this@SharedTransitionLayout,
                                expandedFolderName = expandedItem?.folderName,
                                preferDarkMode = preferDarkMode,
                                dragHandle = if (showDragHandle) {
                                    {
                                        // Sized to the banner text line (no 48dp minimum) so the banner
                                        // height is identical with and without the grip.
                                        Box(
                                            modifier = Modifier
                                                .size(width = 40.dp, height = 15.dp)
                                                .draggableHandle(onDragStopped = onDragStopped)
                                                .clickable(
                                                    interactionSource = remember { MutableInteractionSource() },
                                                    indication = null,
                                                    onClick = {}
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                DragGripIcon,
                                                contentDescription = "Reorder",
                                                modifier = Modifier.size(15.dp)
                                            )
                                        }
                                    }
                                } else null
                            )
                        }
                    } else {
                        JobBoardCard(
                            item = item,
                            jobRepository = jobRepository,
                            diskCache = diskCache,
                            scanGeneration = scanGeneration,
                            onClick = { onItemClick(item) },
                            onLongClick = { expandedItem = item },
                            sharedTransitionScope = this@SharedTransitionLayout,
                            expandedFolderName = expandedItem?.folderName,
                            preferDarkMode = preferDarkMode
                        )
                    }
                }
                // Pending Delivery section
                if (pendingItems.isNotEmpty()) {
                    item(span = { GridItemSpan(maxCurrentLineSpan) }) {
                        SectionHeader("Pending Delivery")
                    }
                    items(pendingItems, key = { "pending_${it.folderName}" }) { item ->
                        JobBoardCard(
                            item = item,
                            jobRepository = jobRepository,
                            diskCache = diskCache,
                            scanGeneration = scanGeneration,
                            onClick = { onItemClick(item) },
                            onLongClick = { expandedItem = item },
                            sharedTransitionScope = this@SharedTransitionLayout,
                            expandedFolderName = expandedItem?.folderName,
                            preferDarkMode = preferDarkMode
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = expandedItem != null,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.fillMaxSize()
            ) {
                expandedItem?.let { item ->
                    val cachedThumbnail = remember(item.folderName, preferDarkMode) {
                        cardStateCache.get(boardCardCacheKey(item.folderName, preferDarkMode))?.thumbnail
                    }
                    CoverPageOverlay(
                        item = item,
                        thumbnail = cachedThumbnail,
                        jobRepository = jobRepository,
                        sharedTransitionScope = this@SharedTransitionLayout,
                        animatedVisibilityScope = this@AnimatedVisibility,
                        preferDarkMode = preferDarkMode,
                        onDismiss = { expandedItem = null }
                    )
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Internal helpers
// ---------------------------------------------------------------------------

private enum class ConstructionType { FACE_FRAME, FRAMELESS, BOTH, UNKNOWN }

private data class CardState(
    val thumbnail: Bitmap?,
    val constructionType: ConstructionType,
    /** [BoardThumbnailDiskCache.signature] of the PDF [thumbnail] came from; null when none. */
    val signature: String? = null,
    /** scanGeneration this state was last verified against. */
    val generation: Long = 0L
)

// Web-app-matching banner colours
private val bannerColorFaceFrame = Color(0xFF96B352)
private val bannerColorFrameless = Color(0xFFED9223)
private val bannerColorBoth      = Color(0xFF00858A)

internal val boardPlaceholderColors = listOf(
    Color(0xFF4285F4), // blue
    Color(0xFF34A853), // green
    Color(0xFFFBBC04), // yellow
    Color(0xFFEA4335), // red
    Color(0xFF9C27B0), // purple
    Color(0xFF00BCD4), // teal
    Color(0xFFFF5722), // deep orange
    Color(0xFF607D8B)  // blue-grey
)


// ---------------------------------------------------------------------------
// Card composable
// ---------------------------------------------------------------------------

@OptIn(ExperimentalSharedTransitionApi::class, ExperimentalFoundationApi::class)
@Composable
private fun JobBoardCard(
    item: JobBoardItem,
    jobRepository: JobRepository,
    diskCache: BoardThumbnailDiskCache,
    scanGeneration: Long,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    sharedTransitionScope: SharedTransitionScope,
    expandedFolderName: String?,
    preferDarkMode: Boolean,
    modifier: Modifier = Modifier,
    dragHandle: (@Composable () -> Unit)? = null
) {
    val cacheKey = boardCardCacheKey(item.folderName, preferDarkMode)
    val cachedState = remember(item.folderName, preferDarkMode) { cardStateCache.get(cacheKey) }
    var isLoading by remember(item.folderName, preferDarkMode) { mutableStateOf(cachedState == null) }

    // Load thumbnail + construction type together in one background pass. A cached state is shown
    // immediately; when scanGeneration moved on it is revalidated in the background and only
    // re-rendered if the delivery-sheet PDF actually changed.
    val cardState by produceState<CardState?>(
        initialValue = cachedState,
        key1 = item.folderName,
        key2 = preferDarkMode,
        key3 = scanGeneration
    ) {
        val cached = cardStateCache.get(cacheKey)
        if (cached != null && cached.generation == scanGeneration) {
            value = cached
            isLoading = false
            return@produceState
        }
        value = withContext(Dispatchers.IO) {
            val type = resolveConstructionType(jobRepository, item.folderName)
            val filename = jobRepository.getJobPdfCatalog(item.folderName)
                .deliverySheet?.pdfFilename
            val file = if (filename.isNullOrBlank()) null else jobRepository.getJobRootPdfFile(
                item.folderName, filename, preferDarkMode = preferDarkMode
            )
            val state = if (file == null) {
                CardState(null, type, generation = scanGeneration)
            } else {
                val signature = BoardThumbnailDiskCache.signature(file)
                val thumbnail = cached?.takeIf { it.signature == signature }?.thumbnail
                    ?: loadOrRenderThumbnail(file, signature, preferDarkMode, diskCache)
                CardState(thumbnail, type, signature, scanGeneration)
            }
            cardStateCache.put(cacheKey, state)
            state
        }
        isLoading = false
    }

    val constructionType = cardState?.constructionType ?: ConstructionType.UNKNOWN
    val thumbnail = cardState?.thumbnail

    val (bannerBg, bannerLabel) = when (constructionType) {
        ConstructionType.FACE_FRAME -> bannerColorFaceFrame to "FACE FRAME"
        ConstructionType.FRAMELESS  -> bannerColorFrameless  to "FRAMELESS"
        ConstructionType.BOTH       -> bannerColorBoth        to "BOTH"
        ConstructionType.UNKNOWN    -> Color.Transparent     to ""
    }
    val showBanner = constructionType != ConstructionType.UNKNOWN || !isLoading

    val placeholderColor = remember(item.jobNumber) {
        boardPlaceholderColors[abs(item.jobNumber.hashCode()) % boardPlaceholderColors.size]
    }

    val cardShape = RoundedCornerShape(6.dp)
    Card(
        shape = cardShape,
        modifier = modifier
            .kkcCardDepth(cardShape, lifted = true)
            .fillMaxWidth()
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
    ) {
        Column {
            // ── Coloured banner ──────────────────────────────────────────────
            if (showBanner || dragHandle != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(if (bannerBg == Color.Transparent) MaterialTheme.colorScheme.surfaceVariant else bannerBg)
                        .padding(horizontal = 8.dp, vertical = 5.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = item.jobNumber,
                        color = if (bannerBg == Color.Transparent) MaterialTheme.colorScheme.onSurfaceVariant else Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (bannerLabel.isNotEmpty()) {
                        Text(
                            text = bannerLabel,
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 11.sp,
                            maxLines = 1
                        )
                    }
                    if (dragHandle != null) {
                        // Same colour as the job-number text so the grip matches the banner.
                        CompositionLocalProvider(
                            LocalContentColor provides if (bannerBg == Color.Transparent) {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            } else {
                                Color.White
                            }
                        ) { dragHandle() }
                    }
                }
            }

            // ── Thumbnail / placeholder ──────────────────────────────────────
            Box {
                with(sharedTransitionScope) {
                    when {
                        thumbnail != null -> {
                            Image(
                                bitmap = thumbnail.asImageBitmap(),
                                contentDescription = "Cover sheet for ${item.jobNumber}",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(11f / 8.5f)
                                    .sharedElementWithCallerManagedVisibility(
                                        sharedContentState = rememberSharedContentState(key = "cover:${item.folderName}"),
                                        visible = expandedFolderName != item.folderName
                                    )
                            )
                        }
                        isLoading -> {
                            // Reserve space while loading
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(11f / 8.5f)
                                    .background(MaterialTheme.colorScheme.surfaceVariant),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(
                                    color = MaterialTheme.colorScheme.primary,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier
                                        .height(28.dp)
                                        .aspectRatio(1f)
                                )
                            }
                        }
                        else -> {
                            // No delivery sheet — coloured placeholder with job number
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(11f / 8.5f)
                                    .background(placeholderColor)
                                    .sharedElementWithCallerManagedVisibility(
                                        sharedContentState = rememberSharedContentState(key = "cover:${item.folderName}"),
                                        visible = expandedFolderName != item.folderName
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = item.jobNumber,
                                    color = Color.White,
                                    fontSize = 28.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
                // Labels overlay — top-left corner over thumbnail
                if (item.labels.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        item.labels.forEach { label ->
                            Surface(
                                color = parseJobLabelColor(label.colorHex),
                                shape = RoundedCornerShape(3.dp)
                            ) {
                                Text(
                                    text = label.name,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 9.sp,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                }
            }

            // ── Job name footer ──────────────────────────────────────────────
            Text(
                text = item.jobName,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(horizontal = 8.dp, vertical = 5.dp)
            )
        }
    }
}

// ---------------------------------------------------------------------------
// Construction type resolution
// ---------------------------------------------------------------------------

/** Disk cache first; otherwise renders page 1 and stores it. Null if the PDF can't be rendered. */
private suspend fun loadOrRenderThumbnail(
    file: File,
    signature: String,
    preferDarkMode: Boolean,
    diskCache: BoardThumbnailDiskCache
): Bitmap? {
    val diskKey = BoardThumbnailDiskCache.key(signature, BOARD_THUMBNAIL_WIDTH, preferDarkMode)
    diskCache.load(diskKey)?.let { return it }
    val engine = PdfRenderEngine(file)
    val rendered = try {
        engine.renderThumbnail(
            pageIndex = 0,
            maxWidth = BOARD_THUMBNAIL_WIDTH,
            matteColorArgb = referencePdfThumbnailMatteColorArgb(preferDarkMode)
        )
    } finally {
        engine.close()
    }
    rendered?.let { diskCache.store(diskKey, it) }
    return rendered
}

private fun resolveConstructionType(
    jobRepository: JobRepository,
    folderName: String
): ConstructionType {
    val index = jobRepository.getCabinetSheetIndex(folderName) ?: return ConstructionType.UNKNOWN
    // The `mode` field on the assembly document is the authoritative construction type.
    // Values in the JSON are "FACE-FRAME", "FRAMELESS", "BOTH" (hyphen, not underscore).
    return when (index.documents.assembly.mode?.trim()?.uppercase()) {
        "FACE-FRAME" -> ConstructionType.FACE_FRAME
        "FRAMELESS"  -> ConstructionType.FRAMELESS
        "BOTH"       -> ConstructionType.BOTH
        else         -> ConstructionType.UNKNOWN
    }
}
