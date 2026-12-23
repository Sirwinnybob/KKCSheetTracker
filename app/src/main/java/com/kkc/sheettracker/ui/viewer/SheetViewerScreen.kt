package com.kkc.sheettracker.ui.viewer

import com.kkc.sheettracker.data.mixservice.RenestSheet
import com.kkc.sheettracker.data.mixservice.XilogSheetEditClient

import com.kkc.sheettracker.ui.effects.ThemeEffectsEvents
import com.kkc.sheettracker.ui.components.AppContentScaffold
import com.kkc.sheettracker.ui.components.appNavBottomPadding
import com.kkc.sheettracker.data.cnc.inferSheetFiles
import com.kkc.sheettracker.data.cnc.resolveHeadPage
import com.kkc.sheettracker.data.cnc.CncSheetRef
import com.kkc.sheettracker.data.cnc.CncLoadedMark
import com.kkc.sheettracker.ui.cnc.*
import androidx.compose.ui.platform.testTag

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.util.Log
import com.kkc.sheettracker.logging.AppLog
import androidx.compose.foundation.Image
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.semantics.Role
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import com.kkc.sheettracker.ui.components.LocalLowEndMode
import com.kkc.sheettracker.ui.components.kkcPinnedScreenHeader
import com.kkc.sheettracker.ui.components.icons.MarkupPenIcon
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.MoreVert
import com.kkc.sheettracker.ui.components.icons.ActionMixesIcon
import com.kkc.sheettracker.ui.components.icons.ReferenceAssemblyIcon
import com.kkc.sheettracker.ui.components.icons.ReferencePlansIcon
import com.kkc.sheettracker.ui.components.icons.ViewerSheetNestedIcon
import com.kkc.sheettracker.ui.components.icons.ViewerCodePreviewIcon
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.UnfoldMore
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import com.kkc.sheettracker.data.ClockInState
import com.kkc.sheettracker.data.IdlePhase
import com.kkc.sheettracker.ui.components.ClockInButton
import com.kkc.sheettracker.ui.components.icons.StationEdgeBanderIcon
import androidx.compose.runtime.*
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.input.pointer.*
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.Alignment as UiAlignment
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kkc.sheettracker.data.mixfiles.*
import com.kkc.sheettracker.data.cnc.CncCapability
import com.kkc.sheettracker.data.cnc.CncMachine
import com.kkc.sheettracker.data.cnc.CncMachines
import com.kkc.sheettracker.ui.components.mixCatalogSnapshot
import com.kkc.sheettracker.ui.components.rememberForegroundMixFiles
import com.kkc.sheettracker.BuildConfig
import com.tom_roush.pdfbox.cos.COSName
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDResources
import com.tom_roush.pdfbox.pdmodel.graphics.PDXObject
import com.tom_roush.pdfbox.pdmodel.graphics.form.PDFormXObject
import com.tom_roush.pdfbox.pdmodel.graphics.image.PDImageXObject
import com.kkc.sheettracker.data.AppStateFeatureFlags
import com.kkc.sheettracker.data.AppStateStore
import com.kkc.sheettracker.data.JobRepository
import com.kkc.sheettracker.data.PdfMarkupStore
import com.kkc.sheettracker.data.PreparedDiagram
import com.kkc.sheettracker.data.PreparedPageKey
import com.kkc.sheettracker.data.PreparedStateInvalidationReason
import com.kkc.sheettracker.data.ProgressStore
import com.kkc.sheettracker.data.ScanCoordinator
import com.kkc.sheettracker.data.UiPreferencesStore
import com.kkc.sheettracker.data.unified.UnifiedMetadataEngineRegistry
import com.kkc.sheettracker.data.models.CabinetSheetIndex
import com.kkc.sheettracker.data.models.Material
import com.kkc.sheettracker.data.models.OcrBoxMetadata
import com.kkc.sheettracker.data.models.PageMetadata
import com.kkc.sheettracker.data.models.Part
import com.kkc.sheettracker.data.models.PdfInkStroke
import com.kkc.sheettracker.data.models.ReferenceDocType
import com.kkc.sheettracker.data.models.SheetStatus
import com.kkc.sheettracker.data.models.SheetStatusKey
import com.kkc.sheettracker.ui.components.ImmersiveDialogDecor
import com.kkc.sheettracker.ui.components.ImmersiveSystemBars
import com.kkc.sheettracker.ui.components.LocalIdlePhase
import com.kkc.sheettracker.ui.components.LocalNavBarDecoration
import com.kkc.sheettracker.ui.components.NavBarCncDecoration
import com.kkc.sheettracker.ui.components.NavBarCncSwitch
import com.kkc.sheettracker.ui.components.PdfViewportState
import com.kkc.sheettracker.ui.components.isStylusPointerType
import com.kkc.sheettracker.ui.components.ResizeHandle
import com.kkc.sheettracker.ui.components.SheetStatusBadge
import com.kkc.sheettracker.ui.components.SortColumn
import com.kkc.sheettracker.ui.components.SortDirection
import com.kkc.sheettracker.ui.components.animateEntrance
import com.kkc.sheettracker.ui.components.ScrollShadowBleed
import com.kkc.sheettracker.ui.components.scrollShadowBleed
import com.kkc.sheettracker.ui.components.VerticalSplitLayout
import com.kkc.sheettracker.ui.components.headerBackground
import com.kkc.sheettracker.ui.markup.DrawingTool
import com.kkc.sheettracker.ui.markup.PdfMarkupOverlay
import com.kkc.sheettracker.ui.markup.PdfMarkupToolbar
import com.kkc.sheettracker.ui.markup.PdfMarkupToolState
import com.kkc.sheettracker.ui.markup.rememberPdfMarkupToolState
import com.kkc.sheettracker.ui.theme.DimensionTextStyle
import com.kkc.sheettracker.ui.theme.KKCTheme
import com.kkc.sheettracker.ui.theme.KKCThemeColors
import com.kkc.sheettracker.ui.theme.LocalKKCThemeTokens
import com.kkc.sheettracker.ui.components.KKCPillContainer
import com.kkc.sheettracker.ui.components.KKCPillOption
import com.kkc.sheettracker.ui.components.KKCSlidingPillRow
import com.kkc.sheettracker.ui.components.KKCSlidingTabRow
import com.kkc.sheettracker.ui.components.KKCTabItem
import com.kkc.sheettracker.ui.components.contrastOn
import com.kkc.sheettracker.ui.components.rememberKKCPillStyle
import com.kkc.sheettracker.ui.theme.kkcZebraTint
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.yield
import java.io.File
import kotlin.math.min
import java.util.ArrayDeque

private val ROOM_PAREN_REGEX = Regex("""\(([^)]+)\)""")
private val ROOM_ILLEGAL_CHARS_REGEX = Regex("""[/\\:*?"<>|]""")
private val ROOM_WHITESPACE_REGEX = Regex("""\s+""")
private const val SHEET_RENDER_TAG = "KKC_SHEET_RENDER"
private const val VIEWER_REF_TAG = "KKC_VIEWER_REF"
private const val VIEWER_PARITY_TAG = "KKC_APP_STATE_PARITY_VIEWER"
private const val VIEWER_PREPARED_TAG = "KKC_PREPARED_STATE"
private const val RENDER_CACHE_MAX_PAGES = 6
private const val RENDER_PREWARM_RADIUS = 2
private val SHEET_BITMAP_INVERSION_COLOR_MATRIX = ColorMatrix(
    floatArrayOf(
        -1f, 0f, 0f, 0f, 255f,
        0f, -1f, 0f, 0f, 255f,
        0f, 0f, -1f, 0f, 255f,
        0f, 0f, 0f, 1f, 0f
    )
)

private data class RenderedSheetPage(
    val pageBitmap: Bitmap?,
    val diagramBitmap: Bitmap?,
    /** [diagramBitmap] pixels per source-image pixel (the space sidecar OCR boxes use). */
    val diagramScale: Float = 1f,
    val renderScale: Float,
    var wasDisplayed: Boolean = false
)

internal data class TocSheetInfo(
    val status: SheetStatus,
    val committedBadCount: Int,
    val draftBadCount: Int
)

internal fun resolvePageMetadata(material: Material?, page: Int): PageMetadata? {
    val pages = material?.metadata?.pages.orEmpty()
    if (pages.isEmpty()) return null
    val byExactPageNumber = pages.firstOrNull { it.pageNumber == page }
    if (byExactPageNumber != null) return byExactPageNumber

    val byPageIndex = pages.getOrNull((page - 1).coerceAtLeast(0))
    if (byPageIndex != null) return byPageIndex

    val nearestWithParts = pages
        .filter { it.parts.isNotEmpty() }
        .minByOrNull { kotlin.math.abs(it.pageNumber - page) }
    return nearestWithParts ?: pages.firstOrNull()
}



internal fun resolveSheetViewerRequestedPage(
    material: Material,
    visiblePages: List<Int>,
    localTouchPage: Int?,
    startPage: Int,
    isMixScoped: Boolean,
    preferStartPage: Boolean = false,
): Int {
    val resumePage = material.resolveHeadPage(if (preferStartPage) startPage else localTouchPage ?: startPage)
    // The material's last touch may belong to a different mix. Keep this selection scoped.
    return if (!isMixScoped || resumePage in visiblePages) resumePage else material.resolveHeadPage(startPage)
}

private data class TableLayoutPrefs(
    val numberDp: Float = 30f,
    val widthDp: Float = 55f,
    val lengthDp: Float = 60f,
    val nameWeight: Float = 0.45f,
    val cabDp: Float = 35f,
    val roomDp: Float = 145f,
    val sortColumn: SortColumn = SortColumn.NUMBER,
    val sortDirection: SortDirection = SortDirection.ASC
)

internal data class SheetViewerMarkupStoreConfig(
    val basePath: String,
    val tabletId: String
)

internal fun shouldShowPenMarkupOverlay(
    showFullPdfPage: Boolean,
    penModeEnabled: Boolean
): Boolean = penModeEnabled

internal fun shouldInvertCncSheetBitmap(
    idlePhase: IdlePhase,
    isDarkTheme: Boolean,
    useStandardSheets: Boolean
): Boolean = idlePhase != IdlePhase.ACTIVE || shouldUseDarkCncSheetColors(isDarkTheme, useStandardSheets)

internal fun shouldUseDarkCncSheetColors(isDarkTheme: Boolean, useStandardSheets: Boolean): Boolean =
    isDarkTheme && !useStandardSheets

/** Compose may retain a displayed bitmap in a recorded display list after state changes. */
internal fun shouldRecycleRenderedPageBitmap(bitmap: Bitmap?, wasDisplayed: Boolean): Boolean {
    return bitmap != null && !wasDisplayed && !bitmap.isRecycled
}

internal fun resolveSheetDisplayBitmap(
    showFullPdfPage: Boolean,
    pageBitmap: Bitmap?,
    diagramBitmap: Bitmap?
): Bitmap? = if (showFullPdfPage) pageBitmap else diagramBitmap

/** Mix notices and the both-machines choice (FilterChip is 32 dp). */
private val SHEET_VIEWER_NOTICE_ROW_HEIGHT = 36.dp
/** Sheet file chips + second pass + Sheet/Plans/Assembly pill (tallest: the 44 dp pill track). */
private val SHEET_VIEWER_CHIPS_ROW_HEIGHT = 44.dp

/** Width / height of a standard CNC sheet diagram (5100 x 2562 sidecar JPEG). */
internal const val STANDARD_SHEET_ASPECT_RATIO = 5100f / 2562f
private const val STANDARD_SHEET_ASPECT_TOLERANCE = 0.05f

/** Pause so the new image is on screen (Crossfade 150 ms) before the line items move. */
internal const val SHEET_SPLIT_RESIZE_DELAY_MS = 180L
internal const val SHEET_SPLIT_RESIZE_ANIMATION_MS = 280
/** Landscape: share of the width the parts list starts with (left of the sheet preview). */
internal const val SHEET_VIEWER_LANDSCAPE_PARTS_WEIGHT = 0.40f

/**
 * Aspect ratio the sheet viewer's split should fit for an image of [width] x [height].
 * Anything within a few percent of a standard sheet snaps to [STANDARD_SHEET_ASPECT_RATIO], so
 * paging between ordinary sheets never nudges the line items; only a genuinely different image
 * (full PDF page, unusual sheet size) moves the split. Null when the size is unusable.
 */
internal fun sheetSplitAspectRatio(width: Int, height: Int): Float? {
    if (width <= 0 || height <= 0) return null
    val ratio = width.toFloat() / height.toFloat()
    val relativeDiff = kotlin.math.abs(ratio - STANDARD_SHEET_ASPECT_RATIO) / STANDARD_SHEET_ASPECT_RATIO
    return if (relativeDiff <= STANDARD_SHEET_ASPECT_TOLERANCE) STANDARD_SHEET_ASPECT_RATIO else ratio
}

internal fun sheetViewerHeaderProgressStatus(status: SheetStatus): SheetStatus? =
    status.takeUnless { it == SheetStatus.NOT_STARTED }

internal fun resolveSheetViewerMarkupStoreConfig(
    basePath: String?,
    tabletId: String?
): SheetViewerMarkupStoreConfig? {
    val safeBasePath = basePath?.trim().orEmpty()
    val safeTabletId = tabletId?.trim().orEmpty()
    if (safeBasePath.isBlank() || safeTabletId.isBlank()) return null
    return SheetViewerMarkupStoreConfig(
        basePath = safeBasePath,
        tabletId = safeTabletId
    )
}

internal fun cncSheetViewerUiVisible(): Boolean = true

internal fun shouldShowCncCodePreview(
    defaultToCode: Boolean,
    codeAvailable: Boolean,
    manualSelection: Boolean?,
): Boolean = manualSelection ?: (defaultToCode && codeAvailable)

internal fun cncSheetViewerTitle(jobNumber: String?, materialName: String): String {
    val number = jobNumber?.trim().orEmpty()
    return if (number.isBlank()) materialName else "$number - $materialName"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SheetViewerScreen(
    scanCoordinator: ScanCoordinator,
    appStateStore: AppStateStore,
    jobRepository: JobRepository,
    progressStore: ProgressStore,
    appStateFlags: AppStateFeatureFlags,
    jobFolderName: String,
    pdfFilename: String,
    startPage: Int,
    selectedMixName: String? = null,
    selectedMixFile: String? = null,
    loadMixCatalog: Boolean = true,
    /**
     * The CNC whose catalog supplies mix order (from navigation). Null resolves the owner from both machines'
     * catalogs: Blue when only Blue holds the folder, Red otherwise, and an explicit choice when both hold it.
     */
    cncMachineId: String? = null,
    isDarkTheme: Boolean,
    useStandardSheets: Boolean,
    isClockedInHere: Boolean = false,
    onClockIn: (jobNumber: String, jobName: String) -> Unit = { _, _ -> },
    onOpenReferenceDocument: (ReferenceDocType, Int) -> Unit,
    onOpenThreeDTarget: (cabinet: String?, assemblyPage: Int?, plansPage: Int?, room: String?) -> Unit,
    onOpenMixes: (materialName: String, machineId: String?) -> Unit = { _, _ -> },
    /** Opens another job/material's sheet in place of this viewer (switch-to-other-CNC). */
    onOpenCncSheet: (jobFolderName: String, pdfFilename: String, page: Int, machineId: String?) -> Unit = { _, _, _, _ -> },
    onBack: () -> Unit,
    onMaterialUnavailable: () -> Unit = onBack,
    onUiVisibilityChanged: (Boolean) -> Unit = {},
    clockInState: ClockInState? = null,
    overridePdfMarkupStore: PdfMarkupStore? = null,
    pdfMarkupReadOnly: Boolean = false,
    preferStartPage: Boolean = false,
    /** The page on screen, each time it changes (the post-update resume reopens it). */
    onCurrentPageChanged: (Int) -> Unit = {},
) {
    val idlePhase by LocalIdlePhase.current.collectAsState()
    val invertSheetBitmap = shouldInvertCncSheetBitmap(
        idlePhase = idlePhase,
        isDarkTheme = isDarkTheme,
        useStandardSheets = useStandardSheets
    )
    val scanState by scanCoordinator.state.collectAsState()
    val unifiedEngine = remember(scanState.snapshot.basePath) { UnifiedMetadataEngineRegistry.getOrCreate(File(scanState.snapshot.basePath), BuildConfig.DEBUG) }
    val progressVersion by progressStore.progressVersion.collectAsState()
    val appSheetStatusSnapshots by appStateStore.sheetStatusSnapshots.collectAsState()
    val appUiState by appStateStore.uiState.collectAsState()
    val cncMarks = rememberCncMachineMarks(appStateStore)
    val appProgressVersion by appStateStore.lastProgressVersion.collectAsState()
    val appFlags = remember(appStateFlags) { appStateFlags.snapshot() }
    val useAppStateStatus = appFlags.viewerStatusEnabled
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val haptics = LocalHapticFeedback.current
    val sharedPrefs = remember { context.getSharedPreferences("kkc_ui_prefs", android.content.Context.MODE_PRIVATE) }
    val scope = rememberCoroutineScope()
    val pdfMarkupStore = overridePdfMarkupStore ?: remember(pdfMarkupReadOnly) {
        val trackerPrefs = context.getSharedPreferences("kkc_tracker", android.content.Context.MODE_PRIVATE)
        val markupStoreConfig = resolveSheetViewerMarkupStoreConfig(
            basePath = trackerPrefs.getString("base_path", null),
            tabletId = trackerPrefs.getString("tablet_id", null)
        )
        markupStoreConfig?.let {
            PdfMarkupStore(File(it.basePath), it.tabletId, readOnly = pdfMarkupReadOnly)
        }
    }

    fun loadTablePrefs(): TableLayoutPrefs {
        val prefix = "table_prefs_v1_"
        val col = sharedPrefs.getString("${prefix}sort_col", SortColumn.NUMBER.name) ?: SortColumn.NUMBER.name
        val dir = sharedPrefs.getString("${prefix}sort_dir", SortDirection.ASC.name) ?: SortDirection.ASC.name
        return TableLayoutPrefs(
            numberDp = sharedPrefs.getFloat("${prefix}num", 30f),
            widthDp = sharedPrefs.getFloat("${prefix}width", 55f),
            lengthDp = sharedPrefs.getFloat("${prefix}length", 60f),
            nameWeight = sharedPrefs.getFloat("${prefix}name_weight", 0.45f),
            cabDp = sharedPrefs.getFloat("${prefix}cab", 35f),
            roomDp = sharedPrefs.getFloat("${prefix}room", 145f),
            sortColumn = runCatching { SortColumn.valueOf(col) }.getOrDefault(SortColumn.NUMBER),
            sortDirection = runCatching { SortDirection.valueOf(dir) }.getOrDefault(SortDirection.ASC)
        )
    }

    val initialPrefs = remember { loadTablePrefs() }
    var currentPage by remember { mutableIntStateOf(startPage) }
    val latestOnCurrentPageChanged by rememberUpdatedState(onCurrentPageChanged)
    LaunchedEffect(currentPage) { latestOnCurrentPageChanged(currentPage) }
    var lastPersistedViewPage by remember(jobFolderName, pdfFilename) { mutableIntStateOf(-1) }
    var lastPersistedViewAtMs by remember(jobFolderName, pdfFilename) { mutableStateOf(0L) }
    var totalPages by remember { mutableIntStateOf(0) }
    var visiblePages by remember { mutableStateOf<List<Int>>(emptyList()) }
    var pageBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var diagramBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var diagramScale by remember { mutableFloatStateOf(1f) }
    var jobMaterials by remember { mutableStateOf<List<Material>>(emptyList()) }
    var currentMaterial by remember { mutableStateOf<Material?>(null) }
    val currentPageMetadata = remember(currentMaterial, currentPage) {
        resolvePageMetadata(currentMaterial, currentPage)
    }
    val cncHeaderPill = cncPillForSheet(cncMarks, CncSheetRef(jobFolderName, pdfFilename,
        currentMaterial?.resolveHeadPage(currentPage) ?: currentPage))
    val parts = remember(currentPageMetadata) {
        currentPageMetadata?.parts ?: emptyList()
    }
    val sheetSizeLabel = remember(currentPageMetadata) {
        formatSheetDimensions(currentPageMetadata?.sheetDimensions)
    }
    var sheetStatus by remember { mutableStateOf(SheetStatus.NOT_STARTED) }
    val isRenested = sheetStatus == SheetStatus.RE_NESTED
    var badParts by remember { mutableStateOf<Set<Int>>(emptySet()) }
    var draftBadParts by remember { mutableStateOf<Set<Int>>(emptySet()) }
    var selectedPartNumber by remember { mutableStateOf<Int?>(null) }
    var selectedCabinetNumber by remember { mutableStateOf<Int?>(null) }
    var showReferenceDocDialog by remember { mutableStateOf(false) }
    val mainViewRef = rememberMainViewReferenceState()
    val openCodeByDefault = remember(context, jobFolderName, pdfFilename) {
        UiPreferencesStore(context).getOpenCncCodeByDefault()
    }
    var codePreviewOverride by rememberSaveable(jobFolderName, pdfFilename) { mutableStateOf<Boolean?>(null) }
    fun selectPreviewPart(partNumber: Int, source: String) {
        if (isRenested) return
        val deselect = selectedPartNumber == partNumber
        val cabinet = parts.firstOrNull { it.number == partNumber }?.cabNumber
        selectedPartNumber = if (deselect) null else partNumber
        selectedCabinetNumber = if (deselect) null else cabinet?.takeIf { it > 0 }
        AppLog.d(VIEWER_REF_TAG, "tap_part source=$source part=$partNumber tappedCabinet=$cabinet " +
            "selectedPartNow=$selectedPartNumber selectedCabinetNow=$selectedCabinetNumber")
    }
    fun clearPartDetails() {
        selectedPartNumber = null
        selectedCabinetNumber = null
    }
    var showFullPdfPage by remember { mutableStateOf(false) }
    var markupEnabled by remember(jobFolderName, pdfFilename) { mutableStateOf(false) }
    var markupStrokesVisible by remember(jobFolderName, pdfFilename) { mutableStateOf(true) }
    val markupToolState = rememberPdfMarkupToolState()
    val localMarkupStrokes = remember(jobFolderName, pdfFilename) { mutableStateListOf<PdfInkStroke>() }
    val localMarkupDeletedIds = remember(jobFolderName, pdfFilename) { mutableStateListOf<String>() }
    val markupChangeGeneration = rememberPdfMarkupChangeGeneration(pdfMarkupStore, jobFolderName)
    var resetZoomTrigger by remember { mutableIntStateOf(0) }
    var showSheetToc by remember { mutableStateOf(false) }
    var showCncSearch by remember { mutableStateOf(false) }
    var showViewerMenu by remember { mutableStateOf(false) }
    var selectedPartType by rememberSaveable { mutableStateOf<String?>(null) }
    var sortColumn by rememberSaveable { mutableStateOf(initialPrefs.sortColumn) }
    var sortDirection by rememberSaveable { mutableStateOf(initialPrefs.sortDirection) }
    var numberColDp by rememberSaveable { mutableFloatStateOf(initialPrefs.numberDp) }
    var widthColDp by rememberSaveable { mutableFloatStateOf(initialPrefs.widthDp) }
    var lengthColDp by rememberSaveable { mutableFloatStateOf(initialPrefs.lengthDp) }
    var nameWeight by rememberSaveable { mutableFloatStateOf(initialPrefs.nameWeight) }
    var cabColDp by rememberSaveable { mutableFloatStateOf(initialPrefs.cabDp) }
    var roomColDp by rememberSaveable { mutableFloatStateOf(initialPrefs.roomDp) }
    var diagramBboxes by remember { mutableStateOf<Map<Int, List<OcrBoxMetadata>>>(emptyMap()) }
    var diagramOutlines by remember { mutableStateOf<Map<Int, List<DiagramPartOutline>>>(emptyMap()) }
    var renderEffectCount by remember { mutableIntStateOf(0) }
    var statusEffectCount by remember { mutableIntStateOf(0) }
    val snackbarHostState = remember { SnackbarHostState() }
    val cabinetSheetIndex by produceState<CabinetSheetIndex?>(null, jobFolderName) {
        value = withContext(Dispatchers.IO) { jobRepository.getCabinetSheetIndex(jobFolderName) }
    }
    // Boolean? (not Boolean): null means "not yet resolved for this job", which lets the
    // mode-coercion effect below tell a fresh produceState reset (job just changed) apart from a
    // resolved "this job genuinely has no reference document" result.
    val hasAssemblyReferenceState by produceState<Boolean?>(null, jobFolderName) {
        value = withContext(Dispatchers.IO) { jobRepository.hasReferenceDocument(jobFolderName, ReferenceDocType.ASSEMBLY) }
    }
    val hasPlansReferenceState by produceState<Boolean?>(null, jobFolderName) {
        value = withContext(Dispatchers.IO) { jobRepository.hasReferenceDocument(jobFolderName, ReferenceDocType.PLANS_ELEVATIONS) }
    }
    val hasAssemblyReference = hasAssemblyReferenceState == true
    val hasPlansReference = hasPlansReferenceState == true
    val hasThreeDAssets by produceState(false, jobFolderName) {
        value = withContext(Dispatchers.IO) { jobRepository.hasThreeDAssets(jobFolderName) }
    }
    // mainViewRef's mode is a single global preference (MainViewReferenceState.kt), not scoped to
    // the current job. Without this, leaving the toggle on "Plans & Elev."/"Assembly" while
    // viewing a job, then opening a different job that lacks that reference document, would land
    // on UnifiedReferenceViewer's "Reference PDF not found" state instead of the Sheet.
    // Gate on the nullable *State values (not hasPlansReference/hasAssemblyReference themselves)
    // so this only evaluates once BOTH lookups have resolved for the current job — otherwise the
    // single frame where produceState has reset to its initial `null` right after a job switch
    // would read as "unavailable" and cause a false-positive reset even when the new job DOES
    // have the reference document.
    LaunchedEffect(jobFolderName, hasPlansReferenceState, hasAssemblyReferenceState) {
        if (hasPlansReferenceState == null || hasAssemblyReferenceState == null) return@LaunchedEffect
        val mode = mainViewRef.snapshot.mode
        val unavailable = (mode == ReferenceDocType.PLANS_ELEVATIONS && !hasPlansReference) ||
            (mode == ReferenceDocType.ASSEMBLY && !hasAssemblyReference)
        if (unavailable) mainViewRef.setMode(null)
    }

    LaunchedEffect(pdfMarkupStore, jobFolderName, pdfFilename, currentPage, markupChangeGeneration) {
        if (pdfMarkupStore == null || currentPage <= 0) {
            localMarkupStrokes.clear()
            localMarkupDeletedIds.clear()
            return@LaunchedEffect
        }
        val (mergedStrokes, deletedIds) = withContext(Dispatchers.IO) {
            val strokes = pdfMarkupStore.getMergedActiveStrokes(jobFolderName, pdfFilename, currentPage)
            val deleted = pdfMarkupStore.loadTabletPageMarkup(jobFolderName, pdfFilename, currentPage)
                ?.deletedStrokeIds
                .orEmpty()
            strokes to deleted
        }
        localMarkupStrokes.clear()
        localMarkupStrokes.addAll(mergedStrokes)
        localMarkupDeletedIds.clear()
        localMarkupDeletedIds.addAll(deletedIds)
        AppLog.d(
            "PdfMarkupDebug",
            "SheetViewer reload job=$jobFolderName pdf=$pdfFilename page=$currentPage strokes=${localMarkupStrokes.size} deleted=${localMarkupDeletedIds.size}"
        )
    }
    val hasMarkupHistory = remember(localMarkupStrokes.size, localMarkupDeletedIds.size) {
        localMarkupStrokes.any { it.id !in localMarkupDeletedIds }
    }

    fun persistCurrentPageMarkup() {
        val store = pdfMarkupStore ?: return
        val page = currentPage
        if (page <= 0) return
        val strokesToSave = localMarkupStrokes.filter { it.id !in localMarkupDeletedIds }
        val deletedToSave = localMarkupDeletedIds.toList()
        AppLog.d(
            "PdfMarkupDebug",
            "SheetViewer persist job=$jobFolderName pdf=$pdfFilename page=$page strokes=${strokesToSave.size} deleted=${deletedToSave.size}"
        )
        // Same single-writer dispatcher as UnifiedReferenceViewer: ordered saves the updater can await.
        // UNDISPATCHED enqueues onto the writer right now, in call order; NonCancellable keeps a save
        // queued just before leaving the screen from being dropped with the composition scope.
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            withContext(markupSaveDispatcher + NonCancellable) {
                runCatching {
                    store.savePageMarkup(
                        jobFolderName = jobFolderName,
                        pdfFilename = pdfFilename,
                        page = page,
                        strokes = strokesToSave,
                        deletedStrokeIds = deletedToSave
                    )
                }.onFailure { error ->
                    AppLog.e("PdfMarkupDebug", "SheetViewer savePageMarkup failed pdf=$pdfFilename page=$page", error)
                }
            }
        }
    }

    fun normalizeRoomFolder(roomText: String?): String? {
        val raw = roomText?.let {
            ROOM_PAREN_REGEX.find(it)?.groupValues?.get(1)?.uppercase()
                ?: it.uppercase().takeIf { s -> s.isNotBlank() }
        } ?: return null
        return raw.replace(ROOM_ILLEGAL_CHARS_REGEX, " ")
            .replace(ROOM_WHITESPACE_REGEX, " ")
            .trim()
            .takeIf { it.isNotBlank() }
    }

    fun firstAlphabeticalRoomFromIndex(): Pair<String, Int>? {
        return cabinetSheetIndex?.documents?.assembly?.pageDetails
            ?.mapNotNull { (pageKey, detail) ->
                val page = pageKey.toIntOrNull() ?: return@mapNotNull null
                val room = normalizeRoomFolder(detail.room) ?: return@mapNotNull null
                room to page
            }
            ?.sortedWith(compareBy<Pair<String, Int>> { it.first }.thenBy { it.second })
            ?.firstOrNull()
    }

    fun roomInCurrentSheetView(): String? {
        val roomCounts = parts.asSequence()
            .mapNotNull { part -> normalizeRoomFolder(part.room)?.takeIf { room -> room.isNotBlank() } }
            .groupingBy { it }
            .eachCount()
        return roomCounts.entries
            .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
            .firstOrNull()
            ?.key
    }

    val pdfFile = remember(jobRepository, jobFolderName, pdfFilename) { jobRepository.getPdfFile(jobFolderName, pdfFilename) }
    val hasPdf = currentMaterial?.hasPdf == true
    val fileFingerprint = currentMaterial?.fileFingerprint.orEmpty()
    val pendingBadPartCount by produceState(0, progressVersion, pdfFilename, fileFingerprint) {
        value = withContext(Dispatchers.IO) {
            progressStore.getPendingBadPartsForMaterial(jobFolderName, pdfFilename, fileFingerprint)
        }
    }
    val sheetFilesCache = remember(jobFolderName, pdfFilename, fileFingerprint) { mutableStateMapOf<Int, List<String>>() }
    val tocThumbCache = remember(jobFolderName, pdfFilename, fileFingerprint) { mutableStateMapOf<Int, Bitmap?>() }
    var tocSheetInfoByPage by remember(jobFolderName, pdfFilename, fileFingerprint) {
        mutableStateOf<Map<Int, TocSheetInfo>>(emptyMap())
    }
    val renderCache = remember(jobFolderName, pdfFilename, fileFingerprint) { mutableMapOf<Int, RenderedSheetPage>() }
    val renderCacheOrder = remember(jobFolderName, pdfFilename, fileFingerprint) { ArrayDeque<Int>() }
    var previousMaterialIdentity by remember { mutableStateOf<String?>(null) }
    var hasBoundInitialMaterial by remember(jobFolderName, pdfFilename) { mutableStateOf(false) }
    var didRedirectForUnavailableMaterial by remember(jobFolderName, pdfFilename) { mutableStateOf(false) }

    fun touchRenderCache(page: Int) {
        renderCacheOrder.remove(page)
        renderCacheOrder.addLast(page)
    }

    fun cacheRenderedPage(page: Int, rendered: RenderedSheetPage) {
        val existing = renderCache[page]
        if (existing != null && existing.renderScale >= rendered.renderScale) {
            if (shouldRecycleRenderedPageBitmap(rendered.pageBitmap, rendered.wasDisplayed)) {
                rendered.pageBitmap?.recycle()
            }
            touchRenderCache(page)
            return
        }
        renderCache[page] = rendered
        if (shouldRecycleRenderedPageBitmap(existing?.pageBitmap, existing?.wasDisplayed == true)) {
            existing?.pageBitmap?.recycle()
        }
        touchRenderCache(page)
        while (renderCacheOrder.size > RENDER_CACHE_MAX_PAGES) {
            val stalePage = renderCacheOrder.removeFirst()
            if (stalePage != page) {
                val evicted = renderCache.remove(stalePage)
                // Never recycle diagramBitmap: it is owned/evicted by ProgressStore's own
                // prepared-page cache. Only the page render's own pageBitmap belongs to us.
                if (shouldRecycleRenderedPageBitmap(evicted?.pageBitmap, evicted?.wasDisplayed == true)) {
                    evicted?.pageBitmap?.recycle()
                }
            }
        }
    }

    fun clearRenderCache(reason: PreparedStateInvalidationReason) {
        renderCache.values.forEach { rendered ->
            if (shouldRecycleRenderedPageBitmap(rendered.pageBitmap, rendered.wasDisplayed)) {
                rendered.pageBitmap?.recycle()
            }
        }
        renderCache.clear()
        renderCacheOrder.clear()
        AppLog.d(VIEWER_PREPARED_TAG, "render_recompute_reason=$reason")
    }

    fun preparedPageKey(material: Material, pageNumber: Int): PreparedPageKey {
        return PreparedPageKey(
            jobFolderName = jobFolderName,
            pdfFilename = material.pdfFilename,
            page = pageNumber,
            fileFingerprint = material.fileFingerprint
        )
    }

    suspend fun loadSheetPage(
        targetMaterial: Material,
        targetPdfFile: java.io.File,
        pageNumber: Int,
        source: String,
        quality: SheetRenderQuality,
        includeFullPdfPage: Boolean = false
    ): RenderedSheetPage? {
        if (!kotlinx.coroutines.currentCoroutineContext().isActive) return null
        var renderedBitmap: Bitmap? = null
        return try {
            var outDiagram: Bitmap? = null
            var outDiagramScale = 1f
            val pageIndex = pageNumber - 1
            val pageMeta = resolvePageMetadata(targetMaterial, pageNumber)
            fun thumbnailScale(bitmap: Bitmap): Float = if (targetMaterial.hasPdf) 1f else
                sidecarDiagramSourceScale(bitmap.width, pageMeta?.ocrImageWidth)

            fun useThumbnailDiagram() {
                val thumbnail = loadCncSidecarBitmap(targetPdfFile, pageMeta?.thumbnailPath, pageMeta?.thumbnailJxlPath, 420, 280)
                if (thumbnail != null) {
                    val resized = resizeThumbnail(thumbnail)
                    outDiagram = resized
                    outDiagramScale = thumbnailScale(resized)
                    if (resized !== thumbnail) thumbnail.recycle()
                }
            }
            when (effectiveDiagramSource(quality, pageMeta?.diagramPath, pageMeta?.diagramJxlPath)) {
                SheetDiagramSource.SIDECAR_THUMBNAIL -> useThumbnailDiagram()
                SheetDiagramSource.SIDECAR_DIAGRAM, SheetDiagramSource.FULL_EMBEDDED_IMAGE -> {
                    val key = preparedPageKey(targetMaterial, pageNumber)
                    val prepared = progressStore.getOrPrepareDiagram(
                        key = key,
                        source = source
                    ) {
                        loadCncDrawingForDisplay(
                            sidecar = {
                                loadCncSidecarDiagram(targetPdfFile, pageMeta?.diagramPath, pageMeta?.ocrImageWidth, pageMeta?.diagramJxlPath)
                            },
                            embeddedPdfImage = {
                                if (quality == SheetRenderQuality.CURRENT) extractLargestEmbeddedDiagram(targetPdfFile, pageIndex) else null
                            },
                            thumbnail = {
                                loadCncSidecarBitmap(targetPdfFile, pageMeta?.thumbnailPath, pageMeta?.thumbnailJxlPath, 420, 280)
                                    ?.let { PreparedDiagram(it, thumbnailScale(it)) }
                            },
                            hasPdf = targetMaterial.hasPdf
                        )
                    }
                    outDiagram = prepared?.bitmap
                    outDiagramScale = prepared?.sourceScale ?: 1f
                }
            }
            if (!targetMaterial.hasPdf && outDiagram == null) return null
            // Diagram mode needs only metadata assets. Open/render the actual
            // PDF page on demand when the operator selects Show Full PDF.
            if (includeFullPdfPage && targetMaterial.hasPdf) {
                ParcelFileDescriptor.open(targetPdfFile, ParcelFileDescriptor.MODE_READ_ONLY).use { fd ->
                    PdfRenderer(fd).use { renderer ->
                        if (pageIndex !in 0 until renderer.pageCount) return null
                        renderer.openPage(pageIndex).use { page ->
                            val bmp = Bitmap.createBitmap(
                                (page.width * quality.scale).toInt().coerceAtLeast(1),
                                (page.height * quality.scale).toInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888
                            )
                            bmp.eraseColor(android.graphics.Color.WHITE)
                            try {
                                kotlinx.coroutines.currentCoroutineContext().ensureActive()
                                page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                kotlinx.coroutines.currentCoroutineContext().ensureActive()
                                renderedBitmap = bmp
                            } catch (error: Throwable) {
                                bmp.recycle()
                                throw error
                            }
                        }
                    }
                }
            }
            RenderedSheetPage(
                pageBitmap = renderedBitmap,
                diagramBitmap = outDiagram,
                diagramScale = outDiagramScale,
                renderScale = quality.scale
            )
        } catch (e: Exception) {
            renderedBitmap?.takeUnless { it.isRecycled }?.recycle()
            if (e is CancellationException) throw e
            Log.e(SHEET_RENDER_TAG, "Page $pageNumber render error source=$source", e)
            null
        }
    }

    fun sheetSnapshotForPage(page: Int) = appSheetStatusSnapshots[
        SheetStatusKey(jobFolderName, pdfFilename, page, fileFingerprint)
    ]

    LaunchedEffect(jobFolderName, pdfFilename, startPage) {
        AppLog.d(
            VIEWER_PREPARED_TAG,
            "viewer_instance_created job=$jobFolderName pdf=$pdfFilename startPage=$startPage"
        )
    }

    suspend fun persistViewTouch(force: Boolean = false) {
        val material = currentMaterial ?: return
        if (material.fileFingerprint.isBlank()) return
        val now = System.currentTimeMillis()
        if (!force && currentPage == lastPersistedViewPage && now - lastPersistedViewAtMs < 1200L) return
        val page = currentPage
        withContext(Dispatchers.IO) {
            progressStore.markSheetViewed(jobFolderName, pdfFilename, page, material.fileFingerprint)
        }
        lastPersistedViewPage = page
        lastPersistedViewAtMs = now
    }

    LaunchedEffect(
        numberColDp, widthColDp, lengthColDp, nameWeight, cabColDp, roomColDp,
        sortColumn, sortDirection
    ) {
        val prefix = "table_prefs_v1_"
        sharedPrefs.edit()
            .putFloat("${prefix}num", numberColDp)
            .putFloat("${prefix}width", widthColDp)
            .putFloat("${prefix}length", lengthColDp)
            .putFloat("${prefix}name_weight", nameWeight)
            .putFloat("${prefix}cab", cabColDp)
            .putFloat("${prefix}room", roomColDp)
            .putString("${prefix}sort_col", sortColumn.name)
            .putString("${prefix}sort_dir", sortDirection.name)
            .apply()
    }

    var currentCncJob by remember { mutableStateOf<com.kkc.sheettracker.data.models.Job?>(null) }

    val clockInFallback = remember(jobFolderName) {
        unifiedEngine.getCachedJobInfos().find { it.folderName == jobFolderName }
    }

    LaunchedEffect(jobFolderName, pdfFilename, scanState.snapshot.generation, selectedMixFile, startPage, preferStartPage) {
        val job = withContext(Dispatchers.IO) {
            unifiedEngine.getCncSnapshot(jobFolderName)?.job
        }
        currentCncJob = job
        jobMaterials = job?.materials ?: emptyList()
        if (job != null) {
            withContext(Dispatchers.IO) {
                progressStore.pruneLocalStateForJob(job.folderName, job.materials)
            }
        }
        val nextMaterial = jobMaterials.firstOrNull { it.pdfFilename == pdfFilename }
        val nextIdentity = nextMaterial?.let { "${it.pdfFilename}|${it.fileFingerprint}" }
        val oldIdentity = previousMaterialIdentity
        val isReplaced = hasBoundInitialMaterial && oldIdentity != null && nextIdentity != null && oldIdentity != nextIdentity
        val isMissing = hasBoundInitialMaterial && job != null && nextMaterial == null
        if ((isReplaced || isMissing) && !didRedirectForUnavailableMaterial) {
            didRedirectForUnavailableMaterial = true
            onMaterialUnavailable()
            return@LaunchedEffect
        }

        val drawingMetadataChanged = cncDrawingMetadataIdentity(currentMaterial?.metadata) !=
            cncDrawingMetadataIdentity(nextMaterial?.metadata)
        currentMaterial = nextMaterial
        if (nextMaterial?.hasPdf == false) showFullPdfPage = false
        val naturalOrder = nextMaterial?.visibleSheetPages().orEmpty()
        // Only a document change can choose a resume page. Live catalog updates retain it.
        val initialPages = naturalOrder
        if (nextMaterial != null) {
            val preferInitialPage = preferStartPage && !hasBoundInitialMaterial
            hasBoundInitialMaterial = true
            didRedirectForUnavailableMaterial = false
            val localTouchPage = progressStore
                .getLocalMaterialLastTouches(jobFolderName)[pdfFilename]
                ?.takeIf { it.appliesTo(nextMaterial) }
                ?.page
            if (initialPages.isEmpty()) {
                val resolved = (if (preferInitialPage) startPage else localTouchPage ?: startPage)
                    .coerceIn(1, nextMaterial.pageCount.coerceAtLeast(1))
                currentPage = resolved
            } else {
                val requested = resolveSheetViewerRequestedPage(
                    material = nextMaterial,
                    visiblePages = initialPages,
                    localTouchPage = localTouchPage,
                    startPage = startPage,
                    isMixScoped = selectedMixFile != null,
                    preferStartPage = preferInitialPage,
                )
                val identityChanged = oldIdentity != nextIdentity
                currentPage = when {
                    !identityChanged -> currentPage
                    requested in initialPages -> requested
                    else -> initialPages.first()
                }
            }
        }

        if (oldIdentity != nextIdentity || drawingMetadataChanged) {
            val reason = if (oldIdentity != nextIdentity && oldIdentity != null && nextIdentity != null) {
                PreparedStateInvalidationReason.FingerprintChanged
            } else {
                PreparedStateInvalidationReason.IdentityChanged
            }
            clearRenderCache(reason)
            progressStore.invalidatePreparedPagesForDocument(
                jobFolderName = jobFolderName,
                pdfFilename = pdfFilename,
                reason = reason
            )
        }
        previousMaterialIdentity = nextIdentity
    }

    // An explicit machine reads only its own catalog; otherwise both are read to find the owner. Never merged.
    val explicitMachine = CncMachines.mixMachines.firstOrNull { it.id == cncMachineId }
    val observedMachines = explicitMachine?.let { listOf(it) } ?: CncMachines.mixMachines
    val mixStoresByMachine = remember(currentMaterial?.materialName, jobFolderName, loadMixCatalog, explicitMachine) {
        val material = currentMaterial
        CncMachines.mixMachines.associate { machine ->
            machine.id to if (loadMixCatalog && material != null && machine in observedMachines) mapOf(material.materialName to
                (context.applicationContext as com.kkc.sheettracker.KKCApplication).mixFilesStores.store(
                    machine, jobFolderName, material.materialName)) else emptyMap()
        }
    }
    val mixStatesByMachine = CncMachines.mixMachines.associate { machine ->
        machine.id to key(machine.id) { rememberForegroundMixFiles(jobFolderName, mixStoresByMachine.getValue(machine.id)) }[currentMaterial?.materialName]
    }
    // When both machines hold this material the operator picks one; the choice stays with this job/material.
    var chosenMixMachineId by rememberSaveable(jobFolderName, currentMaterial?.materialName) { mutableStateOf<String?>(null) }
    val mixHolders = if (explicitMachine == null) CncMachines.mixMachines.filter { catalogHoldsMaterial(mixStatesByMachine[it.id]) } else emptyList()
    val mixOwnership = resolveMaterialOwnership(mixStatesByMachine.filterKeys { id -> observedMachines.any { it.id == id } },
        explicitMachine?.id ?: chosenMixMachineId?.takeIf { id -> mixHolders.any { it.id == id } })
    val mixMachine = (mixOwnership as? MaterialOwnership.Single)?.machine
    val mixState = mixMachine?.let { mixStatesByMachine[it.id] }
    val previewPrograms = remember(currentPageMetadata) {
        sheetPages(listOfNotNull(currentPageMetadata)).firstOrNull()?.pgmFiles.orEmpty()
    }
    var chosenPreviewProgram by remember(jobFolderName, pdfFilename, currentPage) { mutableStateOf<String?>(null) }
    val previewProgram = chosenPreviewProgram?.takeIf { it in previewPrograms }
        ?: previewPrograms.lastOrNull { it.substringBeforeLast('.').endsWith("Z", true) }
        ?: previewPrograms.firstOrNull()
    val previewMachine = explicitMachine ?: mixMachine?.takeIf {
        it in mixHolders && materialOwnershipSettled(mixStatesByMachine)
    }
    val codePreviewTarget = if (previewMachine != null && previewPrograms.isNotEmpty()) {
        currentMaterial?.let {
            XilogPreviewTarget(
                previewMachine,
                jobFolderName,
                it.materialName,
                previewPrograms,
                cvMaterialName = it.metadata?.materialDetails?.cvName?.takeIf(String::isNotBlank),
            )
        }
    } else {
        null
    }
    val canShowCodePreview = !isRenested && codePreviewTarget != null
    var queuedBadParts by remember(pdfFilename, currentPage, jobFolderName) { mutableStateOf<List<Int>?>(null) }
    val markedForRemake = if (pdfMarkupReadOnly) emptyList() else badParts.sorted()
    val showCodePreview = shouldShowCncCodePreview(openCodeByDefault, canShowCodePreview, codePreviewOverride)
    val remakeSheets by produceState<List<RenestSheet>?>(null, jobFolderName, pdfFilename, currentPage,
        currentMaterial, markedForRemake, previewProgram, showCodePreview, progressVersion, appProgressVersion) {
        value = null
        val material = currentMaterial
        val current = previewProgram
        if (!showCodePreview || markedForRemake.isEmpty() || fileFingerprint.isBlank() || material == null ||
            current == null || currentPageMetadata?.pageNumber != currentPage) {
            value = emptyList()
            return@produceState
        }
        val anchor = RenestSheet(currentPage, current, markedForRemake)
        value = withContext(Dispatchers.IO) {
            matchingRemakeSheets(anchor, material.metadata?.pages.orEmpty(), material.metadata?.source == "s2m") { page ->
                val marks = progressStore.getBadParts(jobFolderName, pdfFilename, page, fileFingerprint, includeDraft = true)
                if (marks.isEmpty() || progressStore.getSheetStatus(jobFolderName, pdfFilename, page, fileFingerprint) == SheetStatus.RE_NESTED)
                    emptySet() else marks
            }
        }
    }
    val renestPanel = remember(codePreviewTarget, previewProgram, pdfFilename, currentPage, showCodePreview) {
        XilogRenestPanelState()
    }
    // Kept per sheet, so an unsaved program edit is still there after looking at another sheet or view.
    val editScope = rememberCoroutineScope()
    val editPanels = remember(jobFolderName, pdfFilename) { mutableMapOf<XilogPreviewTarget, XilogSheetEditPanelState>() }
    val editPanel = if (pdfMarkupReadOnly) null else codePreviewTarget?.let { target ->
        editPanels.getOrPut(target) {
            editPanels.values.removeAll { it.review.draft == null && !it.review.busy }
            XilogSheetEditPanelState(XilogSheetEditReview(XilogSheetEditClient(target.machine, target.job, target.material,
                xilogFinishingProgram(target.programs)), editScope))
        }
    }
    // Hides the header and navbar around the code preview, and shows the program's code beside it.
    var codeFullscreen by rememberSaveable { mutableStateOf(false) }
    val fullscreen = codeFullscreen && showCodePreview && !isRenested && codePreviewTarget != null
    LaunchedEffect(showCodePreview) { if (!showCodePreview) codeFullscreen = false }
    fun showFullscreen(on: Boolean) {
        codeFullscreen = on
        // A re-nest conversation keeps its place next to the preview.
        if (on && !renestPanel.visible) editPanel?.showCodeForFullscreen() else if (!on) editPanel?.leaveFullscreen()
    }
    // Shared by the code preview and the part list. Both programs of a two-sided sheet keep the same picks.
    val partPicks = remember(codePreviewTarget, pdfFilename, currentPage, showCodePreview) { XilogPartPicks() }
    // A fresh Code-default session uses Sheet while its program and machine are unavailable.
    val mainViewReferenceMode = mainViewRef.snapshot.mode.takeUnless {
        showCodePreview || (openCodeByDefault && codePreviewOverride == null)
    }
    // Resolve reference PDFs only while their pane is shown.
    val mainViewReferenceData = mainViewReferenceMode?.let { mode ->
        rememberReferenceViewerData(
            jobRepository = jobRepository,
            jobFolderName = jobFolderName,
            docType = mode,
            refreshGeneration = scanState.snapshot.generation,
            isDarkTheme = isDarkTheme
        )
    }
    val penMarkupOverlayActive = !isRenested && !showCodePreview && markupEnabled && mainViewReferenceMode == null

    // Opened for a specific CNC without a chosen mix (its loaded-sheet card or the switch-CNC button): follow the
    // mix that machine is running, found by its loaded PGM.
    val runningMix = if (selectedMixFile == null && loadMixCatalog && explicitMachine != null && mixMachine != null) {
        runningMixSelection(mixState.mixCatalogSnapshot(),
            cncMarks.firstOrNull { it.first == mixMachine.displayName }?.second, mixMachine.showsFrz)
    } else null
    val activeMixFile = selectedMixFile ?: runningMix?.mixFile
    val activeMixName = selectedMixName ?: runningMix?.name
    val viewerOrder = currentMaterial?.let { material ->
        if (mixOwnership is MaterialOwnership.Ambiguous && activeMixFile != null)
            ViewerOrder.Natural("${machineChoiceLabel(mixOwnership.machines)} · choose a machine for mix order.")
        else viewerOrderForState(material, mixState, activeMixFile, frzSupported = mixMachine?.showsFrz ?: false,
            machineName = mixMachine?.displayName)
    } ?: ViewerOrder.Natural(null)
    val isMixOrder = viewerOrder is ViewerOrder.Mix
    val unmatchedPgms = (viewerOrder as? ViewerOrder.Mix)?.unmatched.orEmpty()
    val emptyMix = viewerOrder is ViewerOrder.Mix && viewerOrder.pages.isEmpty()
    val mixNoticeDetail = when {
        viewerOrder is ViewerOrder.Natural -> viewerOrder.reason
        mixState is CatalogState.Offline -> "Offline · showing saved mix order."
        else -> null
    }
    val mixOrderNotice = viewerMixNotice(mixNoticeDetail,
        mixMachine.takeIf { loadMixCatalog && (activeMixFile != null || mixMachine?.id != CncMachines.scm.id) })
    ObserveViewerOrder(currentMaterial, viewerOrder, currentPage, visiblePages) { pages, page ->
        visiblePages = pages
        currentPage = page
    }

    LaunchedEffect(currentPage, fileFingerprint) {
        if (fileFingerprint.isBlank()) return@LaunchedEffect
        delay(250)
        persistViewTouch(force = false)
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                scope.launch { persistViewTouch(force = true) }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(currentPage, fileFingerprint, showFullPdfPage, currentMaterial?.metadata) {
        val material = currentMaterial ?: run {
            Log.w(SHEET_RENDER_TAG, "render_guard: currentMaterial=null page=$currentPage fp=$fileFingerprint")
            return@LaunchedEffect
        }
        if (fileFingerprint.isBlank()) {
            Log.w(SHEET_RENDER_TAG, "render_guard: fileFingerprint blank page=$currentPage material=${material.pdfFilename}")
            return@LaunchedEffect
        }
        val pages = if (!isMixOrder) visiblePages.ifEmpty { material.visibleSheetPages() } else visiblePages
        if (pages.isEmpty()) {
            Log.w(SHEET_RENDER_TAG, "render_guard: pages empty page=$currentPage material=${material.pdfFilename}")
            return@LaunchedEffect
        }
        if (currentPage !in pages) {
            Log.w(SHEET_RENDER_TAG, "render_guard: currentPage=$currentPage not in pages=$pages material=${material.pdfFilename}")
            return@LaunchedEffect
        }
        totalPages = pages.size
        renderEffectCount++
        AppLog.d(
            VIEWER_PARITY_TAG,
            "render_effect_trigger count=$renderEffectCount page=$currentPage generation=${scanState.snapshot.generation}"
        )
        diagramBboxes = emptyMap()
        diagramOutlines = emptyMap()
        val cached = renderCache[currentPage]
        if (cached != null) {
            cached.wasDisplayed = true
            touchRenderCache(currentPage)
            pageBitmap = cached.pageBitmap
            diagramBitmap = cached.diagramBitmap
            diagramScale = cached.diagramScale
            AppLog.i(
                SHEET_RENDER_TAG,
                "Page $currentPage render cache hit: pageBitmap=${pageBitmap?.width}x${pageBitmap?.height}, diagram=${diagramBitmap?.width}x${diagramBitmap?.height}"
            )
        }
        if (cached == null || !isRenderQualitySufficient(cached.renderScale, SheetRenderQuality.CURRENT) ||
            (showFullPdfPage && cached.pageBitmap == null)) {
            AppLog.d(
                VIEWER_PREPARED_TAG,
                "render_recompute_reason=${if (cached == null) "cache_miss" else "quality_promotion"} page=$currentPage job=$jobFolderName pdf=$pdfFilename"
            )
            // Debounce fast page turns only; a freshly opened viewer (e.g. sliding in after a
            // switch-CNC jump) renders its first sheet immediately.
            if (cached == null && renderEffectCount > 1) delay(150L)
            val rendered = withContext(Dispatchers.IO) {
                loadSheetPage(
                    targetMaterial = material,
                    targetPdfFile = pdfFile,
                    pageNumber = currentPage,
                    source = "render_current",
                    quality = SheetRenderQuality.CURRENT,
                    includeFullPdfPage = showFullPdfPage
                )
            }
            if (rendered != null) {
                rendered.wasDisplayed = true
                pageBitmap = rendered.pageBitmap
                diagramBitmap = rendered.diagramBitmap
                diagramScale = rendered.diagramScale
                cacheRenderedPage(currentPage, rendered)
                AppLog.i(
                    SHEET_RENDER_TAG,
                    "Page $currentPage render fresh: pageBitmap=${pageBitmap?.width}x${pageBitmap?.height}, diagram=${diagramBitmap?.width}x${diagramBitmap?.height}"
                )
            } else {
                pageBitmap = null
                diagramBitmap = null
                diagramScale = 1f
            }
        }

        val meta = resolvePageMetadata(material, currentPage)
        if (meta != null && meta.parts.isEmpty()) {
            Log.w(SHEET_RENDER_TAG, "Page $currentPage metadata resolved but parts list is empty (sheetId=${meta.sheetId})")
        }
        val resolvedFiles = inferSheetFiles(meta)
        sheetFilesCache[currentPage] = resolvedFiles
        selectedPartType = null

        diagramBboxes = meta.toSidecarDiagramBounds()
        diagramOutlines = meta.toSidecarPartOutlines()
    }

    LaunchedEffect(currentPage, totalPages, fileFingerprint, currentMaterial?.metadata) {
        val material = currentMaterial ?: return@LaunchedEffect
        if (fileFingerprint.isBlank()) return@LaunchedEffect
        val pages = if (!isMixOrder) visiblePages.ifEmpty { material.visibleSheetPages() } else visiblePages
        if (pages.isEmpty()) return@LaunchedEffect
        val currentIndex = pages.indexOf(currentPage)
        if (currentIndex < 0) return@LaunchedEffect
        delay(250L)
        withContext(Dispatchers.IO) {
            val start = (currentIndex - RENDER_PREWARM_RADIUS).coerceAtLeast(0)
            val end = (currentIndex + RENDER_PREWARM_RADIUS).coerceAtMost(pages.lastIndex)
            for (idx in start..end) {
                if (!kotlinx.coroutines.currentCoroutineContext().isActive) break
                val p = pages[idx]
                if (p == currentPage) continue
                val shouldRender = withContext(Dispatchers.Main) {
                    val cachedAdjacent = renderCache[p]
                    cachedAdjacent == null ||
                        !isRenderQualitySufficient(cachedAdjacent.renderScale, SheetRenderQuality.ADJACENT)
                }
                if (!shouldRender) continue
                val rendered = loadSheetPage(
                    targetMaterial = material,
                    targetPdfFile = pdfFile,
                    pageNumber = p,
                    source = "render_prewarm",
                    quality = SheetRenderQuality.ADJACENT
                ) ?: continue
                if (!kotlinx.coroutines.currentCoroutineContext().isActive) {
                    rendered.pageBitmap?.recycle()
                    break
                }
                var cacheOwnsBitmap = false
                try {
                    withContext(Dispatchers.Main) {
                        cacheRenderedPage(p, rendered)
                        cacheOwnsBitmap = true
                    }
                } finally {
                    if (!cacheOwnsBitmap) {
                        rendered.pageBitmap?.takeUnless { it.isRecycled }?.recycle()
                    }
                }
            }
        }
    }

    LaunchedEffect(currentPage, fileFingerprint, progressVersion, appProgressVersion, useAppStateStatus) {
        if (currentMaterial == null || fileFingerprint.isBlank()) return@LaunchedEffect
        statusEffectCount++
        AppLog.d(
            VIEWER_PARITY_TAG,
            "status_effect_trigger count=$statusEffectCount page=$currentPage appProgress=$appProgressVersion legacyProgress=$progressVersion"
        )

        val appSnapshot = sheetSnapshotForPage(currentPage)
        val legacyStatus = progressStore.getSheetStatus(jobFolderName, pdfFilename, currentPage, fileFingerprint)
        // AppState can lag a progress update in either direction when toggling Re-Nested.
        val resolvedStatus = if (useAppStateStatus &&
            legacyStatus != SheetStatus.RE_NESTED && appSnapshot?.status != SheetStatus.RE_NESTED
        ) {
            appSnapshot?.status ?: legacyStatus
        } else {
            legacyStatus
        }

        if (appFlags.shadowEnabled && appSnapshot != null && appSnapshot.status != legacyStatus) {
            Log.w(
                VIEWER_PARITY_TAG,
                "status_mismatch page=$currentPage app=${appSnapshot.status} legacy=$legacyStatus appGen=${appUiState.scanGeneration} legacyGen=${scanState.snapshot.generation} appProgress=$appProgressVersion legacyProgress=$progressVersion"
            )
        }

        sheetStatus = resolvedStatus
        badParts = progressStore.getBadParts(jobFolderName, pdfFilename, currentPage, fileFingerprint, includeDraft = true)
        draftBadParts = progressStore.getDraftBadParts(jobFolderName, pdfFilename, currentPage, fileFingerprint)
    }

    LaunchedEffect(isRenested) {
        if (isRenested) {
            markupEnabled = false
            showViewerMenu = false
            showCncSearch = false
            showReferenceDocDialog = false
            mainViewRef.setMode(null)
        }
    }

    val materialName = remember(pdfFilename) {
        pdfFilename.removeSuffix(".pdf").let { name ->
            val dashIdx = name.indexOf(" - ")
            if (dashIdx >= 0) name.substring(dashIdx + 3) else name
        }
    }
    val currentJobNumber = currentCncJob?.jobNumber ?: ""
    // Material name once; the mix is a chip beside it (was "<mix> - <material>").
    val viewerTitle = cncSheetViewerTitle(currentJobNumber, materialName)
    val viewerMixChip = activeMixName?.takeIf { it.isNotBlank() }
        ?.let { com.kkc.sheettracker.ui.detail.jobDetailMixChipLabel(it, materialName) }
    val topBarColor = when (sheetStatus) {
        SheetStatus.COMPLETE -> KKCThemeColors.statusColors.complete
        SheetStatus.SKIPPED -> KKCThemeColors.statusColors.skip
        SheetStatus.HAS_BAD_PARTS -> KKCThemeColors.statusColors.bad
        SheetStatus.RE_NESTED -> MaterialTheme.colorScheme.surfaceVariant
        else -> MaterialTheme.colorScheme.surface
    }
    val topBarTextColor = when (sheetStatus) {
        SheetStatus.SKIPPED, SheetStatus.NOT_STARTED, SheetStatus.IN_PROGRESS, SheetStatus.RE_NESTED -> MaterialTheme.colorScheme.onSurface
        SheetStatus.COMPLETE, SheetStatus.HAS_BAD_PARTS -> Color.White
    }
    val currentPageRemake = remember(currentMaterial, currentPage) {
        resolvePageMetadata(currentMaterial, currentPage)?.remake
    }
    val currentPageRemakeParts = remember(currentPageRemake) {
        currentPageRemake?.remadeParts
            ?.mapNotNull { remade -> remade.partNumber.takeIf { it > 0 } }
            ?.toSet()
            .orEmpty()
    }
    val effectiveVisiblePages = if (!isMixOrder && visiblePages.isEmpty()) {
        currentMaterial?.visibleSheetPages().orEmpty()
    } else {
        visiblePages
    }
    val currentVisibleIndex = effectiveVisiblePages.indexOf(currentPage).let { if (it >= 0) it else 0 }
    val visibleTotalPages = if (isMixOrder) effectiveVisiblePages.size else effectiveVisiblePages.size.takeIf { it > 0 } ?: totalPages
    val displayPageNumber = if (isMixOrder && effectiveVisiblePages.isEmpty()) 0 else if (effectiveVisiblePages.isNotEmpty()) currentVisibleIndex + 1 else currentPage
    val tocMetadataPages = currentMaterial?.metadata?.pages.orEmpty()

    LaunchedEffect(
        showSheetToc,
        effectiveVisiblePages,
        jobFolderName,
        pdfFilename,
        fileFingerprint,
        progressVersion,
        appProgressVersion,
        useAppStateStatus
    ) {
        if (!showSheetToc || fileFingerprint.isBlank() || effectiveVisiblePages.isEmpty()) {
            tocSheetInfoByPage = emptyMap()
            return@LaunchedEffect
        }

        val pages = effectiveVisiblePages.toList()
        val sheetInfo = withContext(Dispatchers.IO) {
            pages.associateWith { page ->
                val appSnapshot = sheetSnapshotForPage(page)
                val legacyStatus = progressStore.getSheetStatus(jobFolderName, pdfFilename, page, fileFingerprint)
                val status = if (useAppStateStatus) appSnapshot?.status ?: legacyStatus else legacyStatus
                val committedBadCount = if (useAppStateStatus) {
                    appSnapshot?.committedBadCount ?: progressStore.getBadParts(
                        jobFolderName,
                        pdfFilename,
                        page,
                        fileFingerprint,
                        includeDraft = false
                    ).size
                } else {
                    progressStore.getBadParts(
                        jobFolderName,
                        pdfFilename,
                        page,
                        fileFingerprint,
                        includeDraft = false
                    ).size
                }
                val draftBadCount = if (useAppStateStatus) {
                    if (appSnapshot?.hasDraftBadParts == true) {
                        progressStore.getDraftBadParts(
                            jobFolderName,
                            pdfFilename,
                            page,
                            fileFingerprint
                        ).size
                    } else {
                        0
                    }
                } else {
                    progressStore.getDraftBadParts(
                        jobFolderName,
                        pdfFilename,
                        page,
                        fileFingerprint
                    ).size
                }
                TocSheetInfo(
                    status = status,
                    committedBadCount = committedBadCount,
                    draftBadCount = draftBadCount
                )
            }
        }
        tocSheetInfoByPage = sheetInfo
    }

    // True fullscreen: hide system bars for the lifetime of this screen.
    ImmersiveSystemBars()
    // CNC viewer controls stay visible so cache refresh/loading states cannot strand operators.
    val showUi = cncSheetViewerUiVisible() && !fullscreen
    LaunchedEffect(showUi) { onUiVisibilityChanged(showUi) }
    DisposableEffect(Unit) { onDispose { onUiVisibilityChanged(true) } }
    val topBarAlpha by animateFloatAsState(if (showUi) 1f else 0f, tween(220), label = "topBarAlpha")
    val navBarDeco = LocalNavBarDecoration.current
    DisposableEffect(navBarDeco) {
        onDispose {
            navBarDeco.cncDecoration = null
            navBarDeco.extendedControls = null
        }
    }
    // Build the decoration inside remember(), keyed on the fields that actually vary
    // (currentPage/totalPages/sheetStatus). Without this, a fresh NavBarCncDecoration
    // instance was constructed every recomposition — since it's a data class holding
    // fresh lambdas each time, structural equals() always saw it as "changed", which
    // made every reader recompose, which re-ran this SideEffect, which published another
    // fresh instance: a self-feeding infinite recomposition loop at display refresh rate.
    // (Same bug, independently discovered, as UnifiedJobsScreen/JobsSearchNavBar.kt and
    // AssemblyViewerScreen.kt.) The callback lambdas below read live vars (currentPage,
    // fileFingerprint, etc.) at invocation time rather than snapshotting them, so they
    // stay correct even though remember only re-fires when the three keyed fields change.
    // The other CNC's loaded sheet: tapping toggles between machines' current files.
    val otherCncTarget = if (!loadMixCatalog) null else otherCncJumpTarget(cncMarks,
        CncSheetRef(jobFolderName, pdfFilename, currentMaterial?.resolveHeadPage(currentPage) ?: currentPage),
        mixMachine?.displayName)
    val switchToOtherCnc: (() -> Unit)? = otherCncTarget?.let { target ->
        {
            // Always a fresh viewer for the other machine (even for the same material), so
            // every switch gets the same sideways machine slide and that machine's mix context.
            val sheet = target.sheet
            onOpenCncSheet(sheet.jobFolderName, sheet.pdfFilename, sheet.page,
                CncMachines.all.firstOrNull { it.displayName == target.machineName }?.id)
        }
    }
    // Is this material the one loaded on the machine whose file we're viewing? If not, the switch
    // still highlights that machine but greys it out.
    val currentMaterialLoadedOnMachine = mixMachine?.displayName?.let { name ->
        (cncMarks.firstOrNull { it.first == name }?.second?.loaded as? CncLoadedMark.Matched)?.sheet
            ?.let { it.jobFolderName == jobFolderName && it.pdfFilename == pdfFilename }
    } ?: false
    val cncDecoration = remember(displayPageNumber, visibleTotalPages, sheetStatus, effectiveVisiblePages, currentVisibleIndex,
        otherCncTarget, mixMachine?.displayName, loadMixCatalog, currentMaterialLoadedOnMachine,
        pendingBadPartCount, fileFingerprint, pdfFilename) {
        NavBarCncDecoration(
            currentPage = displayPageNumber,
            totalPages = visibleTotalPages,
            sheetStatus = sheetStatus,
            onPrevPage = {
                if (effectiveVisiblePages.isNotEmpty() && currentVisibleIndex > 0) {
                    currentPage = effectiveVisiblePages[currentVisibleIndex - 1]
                    selectedPartNumber = null
                    selectedCabinetNumber = null
                }
            },
            onNextPage = {
                if (effectiveVisiblePages.isNotEmpty() && currentVisibleIndex < effectiveVisiblePages.lastIndex) {
                    currentPage = effectiveVisiblePages[currentVisibleIndex + 1]
                    selectedPartNumber = null
                    selectedCabinetNumber = null
                }
            },
            onOpenToc = { showSheetToc = true },
            onToggleSkip = {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                val page = currentPage
                val fp = fileFingerprint
                val identityBefore = currentMaterial?.let { "${it.pdfFilename}|${it.fileFingerprint}" }
                scope.launch {
                    withContext(Dispatchers.IO) {
                        val skipped = progressStore.isSheetSkipped(jobFolderName, pdfFilename, page, fp)
                        if (skipped) progressStore.unmarkSheetSkipped(jobFolderName, pdfFilename, page, fp)
                        else progressStore.markSheetSkipped(jobFolderName, pdfFilename, page, fp)
                    }
                    if (BuildConfig.DEBUG) {
                        val identityAfter = currentMaterial?.let { "${it.pdfFilename}|${it.fileFingerprint}" }
                        check(identityBefore == identityAfter) { "CACHE_IDENTITY_CHANGED during skip toggle" }
                    }
                }
            },
            onToggleComplete = {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                val page = currentPage
                val fp = fileFingerprint
                // Derive the display number and remake parts from the live `page`, not
                // the composition snapshots (displayPageNumber / currentPageRemakeParts).
                // The decoration reaches the nav bar via SideEffect, so if `currentPage`
                // changed between the last push and this tap, those snapshots would lag —
                // marking one sheet complete while resolving remake parts / reporting the
                // page number of another. Recomputing from `page` keeps all three in sync.
                val displayNo = if (effectiveVisiblePages.isNotEmpty())
                    effectiveVisiblePages.indexOf(page).let { if (it >= 0) it + 1 else page }
                else page
                val remakeParts = resolvePageMetadata(currentMaterial, page)?.remake?.remadeParts
                    ?.mapNotNull { remade -> remade.partNumber.takeIf { it > 0 } }
                    ?.toSet()
                    .orEmpty()
                val identityBefore = currentMaterial?.let { "${it.pdfFilename}|${it.fileFingerprint}" }
                scope.launch {
                    val wasComplete = withContext(Dispatchers.IO) {
                        progressStore.isSheetComplete(jobFolderName, pdfFilename, page, fp)
                    }
                    if (wasComplete) {
                        withContext(Dispatchers.IO) {
                            progressStore.unmarkSheetComplete(jobFolderName, pdfFilename, page, fp)
                        }
                        snackbarHostState.showSnackbar("Sheet $displayNo marked incomplete")
                    } else {
                        val (wasSkipped, resolvedRemakeCount) = withContext(Dispatchers.IO) {
                            val skipped = progressStore.isSheetSkipped(jobFolderName, pdfFilename, page, fp)
                            progressStore.markSheetComplete(jobFolderName, pdfFilename, page, fp)
                            val resolved = progressStore.resolveSpecificBadParts(
                                jobFolderName = jobFolderName,
                                pdfFilename = pdfFilename,
                                page = page,
                                fileFingerprint = fp,
                                partNumbers = remakeParts
                            )
                            skipped to resolved
                        }
                        // A Christmas theme celebrates with a puff of snow; a no-op otherwise.
                        ThemeEffectsEvents.sheetCompleted()
                        val baseMessage =
                            if (wasSkipped) "Sheet $displayNo marked complete (skip removed)"
                            else "Sheet $displayNo marked complete"
                        snackbarHostState.showSnackbar(
                            if (resolvedRemakeCount > 0) {
                                "$baseMessage • auto-resolved $resolvedRemakeCount remake bad part(s)"
                            } else {
                                baseMessage
                            }
                        )
                        if (effectiveVisiblePages.isNotEmpty() && currentVisibleIndex < effectiveVisiblePages.lastIndex) {
                            currentPage = effectiveVisiblePages[currentVisibleIndex + 1]
                            selectedPartNumber = null
                            selectedCabinetNumber = null
                        }
                    }
                    if (BuildConfig.DEBUG) {
                        val identityAfter = currentMaterial?.let { "${it.pdfFilename}|${it.fileFingerprint}" }
                        check(identityBefore == identityAfter) { "CACHE_IDENTITY_CHANGED during complete toggle" }
                    }
                }
            },
            onOpenSearch = { showCncSearch = true },
            onToggleRenested = {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                val page = currentPage
                val fp = fileFingerprint
                scope.launch {
                    withContext(Dispatchers.IO) {
                        val renested = progressStore.isSheetRenested(jobFolderName, pdfFilename, page, fp)
                        if (renested) progressStore.unmarkSheetRenested(jobFolderName, pdfFilename, page, fp)
                        else progressStore.markSheetRenested(jobFolderName, pdfFilename, page, fp)
                    }
                }
            },
            // Lives in the navbar so it stays composed across machine switches: only the
            // highlight moves. Keyed below on what changes its shape (target, machine).
            cncSwitch = if (!loadMixCatalog) null else NavBarCncSwitch(
                machineNames = CncMachines.mixMachines.map { it.displayName },
                currentMachineName = mixMachine?.displayName,
                targetMachineName = otherCncTarget?.machineName,
                targetRunning = otherCncTarget?.running ?: false,
                onSwitch = switchToOtherCnc,
                currentLoaded = currentMaterialLoadedOnMachine
            ),
            // Landscape rail shows "Report N bad" above the CNC switch (portrait keeps it in the header).
            pendingBadPartCount = pendingBadPartCount,
            onReportBadParts = {
                val fp = fileFingerprint
                scope.launch(Dispatchers.IO) {
                    progressStore.submitPendingBadParts(jobFolderName, pdfFilename, fp)
                }
            }
        )
    }
    // Same bug as cncDecoration above, just without the data-class wrapper: a raw lambda has
    // no structural equals() either -- two lambda literals compare by reference, so a fresh
    // `{ PdfMarkupToolbar(...) }` built inside the SideEffect every recomposition would still
    // look "changed" to every reader of navBarDeco.extendedControls every single time, feeding
    // the identical infinite recompose loop. Remembering it against what actually determines
    // its *shape* (not the live state it reads on each invocation, like hasMarkupHistory/
    // markupStrokesVisible -- Compose already re-tracks those correctly each time this
    // remembered lambda is invoked) keeps its identity stable.
    val markupToolbarContent: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit = remember(penMarkupOverlayActive, markupToolState) {
        {
            PdfMarkupToolbar(
                state = markupToolState,
                hasUndo = hasMarkupHistory,
                onUndo = {
                    val store = pdfMarkupStore
                    val page = currentPage
                    val deletedSnapshot = localMarkupDeletedIds.toSet()
                    scope.launch {
                        val latestVisible = withContext(Dispatchers.IO) {
                            store
                                ?.loadTabletPageMarkup(jobFolderName, pdfFilename, page)
                                ?.strokes
                                ?.lastOrNull { it.id !in deletedSnapshot }
                        }
                        if (latestVisible != null) {
                            localMarkupDeletedIds.add(latestVisible.id)
                            persistCurrentPageMarkup()
                        }
                    }
                },
                strokesVisible = markupStrokesVisible,
                onToggleVisibility = { markupStrokesVisible = !markupStrokesVisible },
                onHide = { markupEnabled = false }
            )
        }
    }
    SideEffect {
        navBarDeco.cncDecoration = if (showUi && !emptyMix) cncDecoration else null
        navBarDeco.extendedControls = if (showUi && penMarkupOverlayActive) markupToolbarContent else null
    }

    val headerStatus: @Composable () -> Unit = {
        cncHeaderPill?.let { CncStatusPill(it) }
        sheetViewerHeaderProgressStatus(sheetStatus)?.let {
            SheetStatusBadge(it, modifier = Modifier.padding(vertical = 2.dp))
        }
    }
    AppContentScaffold(
        shieldThemeEffects = true,
        navBarVisible = showUi,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = topBar@{
            if (fullscreen) return@topBar
            // Same title/actions in both orientations; landscape stacks them in the left column.
            val sideHeader = com.kkc.sheettracker.ui.components.LocalKKCSideHeader.current
            val viewerTitleContent: @Composable () -> Unit = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            viewerTitle,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        viewerMixChip?.let {
                            com.kkc.sheettracker.ui.components.StatusChip(
                                text = it,
                                backgroundColor = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                        headerStatus()
                    }
            }
            val viewerActions: @Composable RowScope.() -> Unit = {
                    // Landscape: Report sits on the rail above the CNC switch instead.
                    if (pendingBadPartCount > 0 && !sideHeader) {
                        TextButton(
                            enabled = !isRenested,
                            onClick = {
                                val fp = fileFingerprint
                                scope.launch(Dispatchers.IO) {
                                    progressStore.submitPendingBadParts(jobFolderName, pdfFilename, fp)
                                }
                            },
                            colors = ButtonDefaults.textButtonColors(
                                contentColor = KKCThemeColors.statusColors.bad
                            )
                        ) {
                            Text(
                                text = "Report $pendingBadPartCount Bad Part${if (pendingBadPartCount == 1) "" else "s"}",
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                        }
                    }
                    val clockInJob = currentCncJob ?: clockInFallback?.let { 
                        com.kkc.sheettracker.data.models.Job(folderName = it.folderName, jobNumber = it.jobNumber, jobName = it.jobName) 
                    }
                    if (clockInJob != null) {
                        if (clockInState != null) {
                            ClockInButton(
                                clockInState = clockInState,
                                isClockedInHere = isClockedInHere,
                                onClockInClick = { onClockIn(clockInJob.jobNumber, clockInJob.jobName) },
                                headerVisible = showUi,
                                enabled = !isRenested
                            )
                        } else {
                            com.kkc.sheettracker.ui.components.LegacyClockInButton(
                                isClockedInHere = isClockedInHere,
                                enabled = !isRenested,
                                onClick = { onClockIn(clockInJob.jobNumber, clockInJob.jobName) }
                            )
                        }
                    }
                    if (!showCodePreview && mainViewReferenceMode == null) {
                        IconButton(
                            enabled = !isRenested,
                            onClick = { markupEnabled = !markupEnabled }
                        ) {
                            Icon(
                                MarkupPenIcon,
                                contentDescription = if (markupEnabled) "Disable pen mode" else "Enable pen mode",
                                tint = if (markupEnabled && !isRenested) MaterialTheme.colorScheme.primary
                                       else androidx.compose.material3.LocalContentColor.current
                            )
                        }
                    }
                    if (sideHeader) {
                        // Same yellow "Code" tile as the job detail strip.
                        com.kkc.sheettracker.ui.components.KKCPillActionColumn(
                            actions = listOf(
                                com.kkc.sheettracker.ui.components.KKCPillAction(
                                    label = "Manage code",
                                    onClick = { currentMaterial?.let { onOpenMixes(it.materialName, mixMachine?.id) } },
                                    icon = ActionMixesIcon,
                                    shortLabel = "Code",
                                    enabled = !isRenested
                                )
                            )
                        )
                    } else {
                        Button(
                            onClick = { currentMaterial?.let { onOpenMixes(it.materialName, mixMachine?.id) } },
                            enabled = currentMaterial != null && !isRenested
                        ) {
                            Icon(ActionMixesIcon, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Manage code")
                        }
                    }
                    if (!showCodePreview) Box {
                        IconButton(onClick = { showViewerMenu = true }, enabled = !isRenested) {
                            Icon(Icons.Default.MoreVert, contentDescription = "Viewer actions")
                        }
                        DropdownMenu(
                            expanded = showViewerMenu && !isRenested,
                            onDismissRequest = { showViewerMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Reset Zoom") },
                                onClick = {
                                    resetZoomTrigger++
                                    showViewerMenu = false
                                }
                            )
                            if (hasPdf) DropdownMenuItem(
                                text = { Text(if (showFullPdfPage) "Show Diagram" else "Show Full PDF") },
                                onClick = {
                                    showFullPdfPage = !showFullPdfPage
                                    showViewerMenu = false
                                }
                            )
                        }
                    }
            }
            val viewerNav: @Composable () -> Unit = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back")
                    }
            }
            // graphicsLayer alpha — no layout shift, no bitmap re-render during animation.
            // Pinned across switch-CNC jumps so only the sheet content slides.
            val headerModifier = Modifier
                .kkcPinnedScreenHeader("sheet-viewer")
                .graphicsLayer { alpha = topBarAlpha }
            if (sideHeader) {
                com.kkc.sheettracker.ui.components.KKCSideHeader(
                    modifier = headerModifier,
                    // Title lives in the body's chip row in landscape (free space above the sheet).
                    title = {},
                    navigationIcon = viewerNav,
                    actions = viewerActions,
                    containerColor = topBarColor,
                    contentColor = topBarTextColor,
                    // Sheet paging sits at the bottom of the strip in landscape, not on the rail.
                    bottomContent = if (emptyMix) null else {
                        { com.kkc.sheettracker.ui.components.SideStripSheetPager(cncDecoration) }
                    }
                )
            } else {
                TopAppBar(
                    modifier = headerModifier,
                    title = viewerTitleContent,
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = topBarColor,
                        titleContentColor = topBarTextColor,
                        actionIconContentColor = topBarTextColor,
                        navigationIconContentColor = topBarTextColor
                    ),
                    windowInsets = androidx.compose.foundation.layout.WindowInsets.statusBars,
                    actions = viewerActions,
                    navigationIcon = viewerNav
                )
            }
        },
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize()) {
        if (emptyMix) {
            Column(Modifier.fillMaxSize().padding(padding).padding(24.dp),
                verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                Text("No matching sheets · ${unmatchedPgms.size} unmatched", style = MaterialTheme.typography.titleMedium)
                TextButton(onClick = { showSheetToc = true }) { Text("Open sheet navigator") }
            }
        } else Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            val showMachineChoice = loadMixCatalog && mixHolders.size > 1
            val noticeContent: @Composable RowScope.() -> Unit = {
                if (showMachineChoice) {
                    // Folder on both machines: an explicit choice, never a merged order.
                    Text("${machineChoiceLabel(mixHolders)}:", style = MaterialTheme.typography.bodySmall)
                    CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides 0.dp) {
                        mixHolders.forEach { holder ->
                            FilterChip(
                                selected = mixMachine?.id == holder.id,
                                enabled = !isRenested,
                                onClick = { chosenMixMachineId = holder.id },
                                label = { Text(holder.displayName) }
                            )
                        }
                    }
                }
                mixNoticeDetail?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                }
            }
            if (!com.kkc.sheettracker.ui.components.LocalLandscapeChrome.current &&
                (showMachineChoice || mixNoticeDetail != null)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(SHEET_VIEWER_NOTICE_ROW_HEIGHT)
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    content = noticeContent
                )
            }
            run {
                val chips = remember(currentPageMetadata) {
                    inferSheetFiles(currentPageMetadata)
                }
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(SHEET_VIEWER_CHIPS_ROW_HEIGHT),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val leftChips = remember(chips, sheetSizeLabel) {
                            chips + listOfNotNull(sheetSizeLabel)
                        }
                        // Landscape: the strip carries no title, so the job/material title and
                        // status sit here in the free space between the chips and the view switch.
                        val titleInRow = com.kkc.sheettracker.ui.components.LocalLandscapeChrome.current
                        if (leftChips.isNotEmpty()) {
                            Row(
                                modifier = Modifier
                                    .then(if (titleInRow) Modifier.weight(1f, fill = false) else Modifier.weight(1f))
                                    .scrollShadowBleed()
                                    .horizontalScroll(rememberScrollState())
                                    .padding(horizontal = ScrollShadowBleed),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(9.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                                    shadowElevation = 2.dp,
                                    modifier = Modifier.height(36.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxHeight(),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        leftChips.forEachIndexed { i, label ->
                                            if (i > 0) {
                                                Box(
                                                    modifier = Modifier
                                                        .width(1.dp)
                                                        .fillMaxHeight()
                                                        .background(MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.24f))
                                                )
                                            }
                                            val program = previewPrograms.firstOrNull {
                                                it.substringBeforeLast('.').equals(label, ignoreCase = true)
                                            }
                                            val isProgramButton = canShowCodePreview && program != null
                                            val active = isProgramButton && showCodePreview && program == previewProgram
                                            val colors = MaterialTheme.colorScheme
                                            Box(
                                                contentAlignment = Alignment.Center,
                                                modifier = Modifier
                                                    .fillMaxHeight()
                                                    .background(if (active) colors.secondary else colors.secondaryContainer)
                                                    .then(if (isProgramButton) Modifier.selectable(active, role = Role.Button) {
                                                        chosenPreviewProgram = program
                                                        codePreviewOverride = true
                                                        mainViewRef.setMode(null)
                                                    } else Modifier)
                                                    .padding(horizontal = 16.dp)
                                            ) {
                                                Text(
                                                    text = label,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = if (active) colors.onSecondary else colors.onSecondaryContainer,
                                                    maxLines = 1
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        } else if (!titleInRow) {
                            Spacer(Modifier.weight(1f))
                        }
                        if (titleInRow) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
                            ) {
                                Text(
                                    viewerTitle,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                viewerMixChip?.let {
                                    com.kkc.sheettracker.ui.components.StatusChip(
                                        text = it,
                                        backgroundColor = MaterialTheme.colorScheme.secondaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                }
                                headerStatus()
                                noticeContent()
                            }
                        }
                        // Only for a material folder that's actually on the resolved CNC; both-machines waits for the operator's pick.
                        val secondPassMachine = mixMachine?.takeIf {
                            loadMixCatalog && CncCapability.SECOND_PASS in it.capabilities && catalogHoldsMaterial(mixState)
                        }
                        val secondPassMaterial = currentMaterial?.materialName
                        val secondPassPgms = remember(currentPageMetadata) { orderedPgmFiles(inferSheetFiles(currentPageMetadata)) }
                        if (secondPassMachine != null && secondPassMaterial != null && sheetSecondPassPgms(secondPassPgms).isNotEmpty()) {
                            SheetSecondPassButton(
                                machine = secondPassMachine,
                                jobFolderName = jobFolderName,
                                materialName = secondPassMaterial,
                                sheetPgms = secondPassPgms,
                                locked = isLockedStatus(sheetStatus),
                                readOnly = pdfMarkupReadOnly,
                                catalogLive = mixState is CatalogState.Live,
                                enabled = !isRenested,
                                onMessage = { message ->
                                    scope.launch {
                                        snackbarHostState.currentSnackbarData?.dismiss()
                                        snackbarHostState.showSnackbar(message)
                                    }
                                }
                            )
                        }
                        val viewModeOptions = listOf(
                            KKCPillOption(
                                label = "Sheet",
                                isSelected = !isRenested && !showCodePreview && mainViewReferenceMode == null,
                                enabled = !isRenested,
                                onClick = { codePreviewOverride = false; mainViewRef.setMode(null) },
                                icon = ViewerSheetNestedIcon
                            ),
                            KKCPillOption(
                                label = "Code",
                                isSelected = showCodePreview && !isRenested,
                                enabled = canShowCodePreview,
                                onClick = { codePreviewOverride = true; mainViewRef.setMode(null) },
                                icon = ViewerCodePreviewIcon
                            ),
                            KKCPillOption(
                                label = "Plans & Elev.",
                                isSelected = mainViewReferenceMode == ReferenceDocType.PLANS_ELEVATIONS,
                                enabled = !isRenested && hasPlansReference,
                                onClick = { codePreviewOverride = false; mainViewRef.setMode(ReferenceDocType.PLANS_ELEVATIONS) },
                                icon = ReferencePlansIcon
                            ),
                            KKCPillOption(
                                label = "Assembly",
                                isSelected = mainViewReferenceMode == ReferenceDocType.ASSEMBLY,
                                enabled = !isRenested && hasAssemblyReference,
                                onClick = { codePreviewOverride = false; mainViewRef.setMode(ReferenceDocType.ASSEMBLY) },
                                icon = ReferenceAssemblyIcon
                            ),
                        )
                        KKCSlidingPillRow(options = viewModeOptions)
                    }
                }
            }

            val activeCabinet = selectedCabinetNumber
                ?: selectedPartNumber?.let { selected ->
                    parts.firstOrNull { it.number == selected }?.cabNumber?.takeIf { it > 0 }
                }
            val activePart = selectedPartNumber?.let { selected ->
                parts.firstOrNull { it.number == selected }
            }
            val activeAssemblyPage = activeCabinet?.let { cab ->
                cabinetSheetIndex?.documents?.assembly?.cabinetToPages?.get(cab.toString())?.firstOrNull()
            }
            val activePlansPage = activeCabinet?.let { cab ->
                cabinetSheetIndex?.documents?.plansElevations?.cabinetToPages?.get(cab.toString())?.firstOrNull()
            }
            val activeRoom = normalizeRoomFolder(activePart?.room)
                ?: roomInCurrentSheetView()
                ?: activeAssemblyPage?.let { page ->
                    normalizeRoomFolder(cabinetSheetIndex?.documents?.assembly?.pageDetails?.get(page.toString())?.room)
                }
                ?: firstAlphabeticalRoomFromIndex()?.first
            LaunchedEffect(
                selectedPartNumber,
                selectedCabinetNumber,
                activeCabinet,
                activeAssemblyPage,
                activePlansPage,
                hasAssemblyReference,
                hasPlansReference,
                currentPage,
                fileFingerprint
            ) {
                val selectedPartCab = selectedPartNumber?.let { selected ->
                    parts.firstOrNull { it.number == selected }?.cabNumber
                }
                AppLog.d(
                    VIEWER_REF_TAG,
                    "ref_state page=$currentPage selectedPart=$selectedPartNumber selectedCabinet=$selectedCabinetNumber " +
                        "selectedPartCab=$selectedPartCab activeCabinet=$activeCabinet hasAssembly=$hasAssemblyReference " +
                        "assemblyPage=$activeAssemblyPage hasPlans=$hasPlansReference plansPage=$activePlansPage " +
                        "plansChipVisible=${hasPlansReference && activePlansPage != null} fp=$fileFingerprint"
                )
            }



            val bitmap = resolveSheetDisplayBitmap(showFullPdfPage, pageBitmap, diagramBitmap)
            val visiblePdfMarkupStrokes = if (markupStrokesVisible) {
                localMarkupStrokes.filter { it.id !in localMarkupDeletedIds }
            } else {
                emptyList()
            }

            // Lay out at the standard sheet size from the first frame (no 45% default that then
            // animates), and keep it while paging between ordinary sheets. A genuinely different
            // image is shown first, then the line items move to its height in one quick step.
            val landscapeViewer = com.kkc.sheettracker.ui.components.LocalLandscapeChrome.current
            var splitAspectRatio by remember { mutableFloatStateOf(STANDARD_SHEET_ASPECT_RATIO) }
            LaunchedEffect(bitmap, showCodePreview) {
                if (showCodePreview) return@LaunchedEffect
                val bmp = bitmap ?: return@LaunchedEffect
                val target = sheetSplitAspectRatio(bmp.width, bmp.height) ?: return@LaunchedEffect
                if (target != splitAspectRatio) {
                    delay(SHEET_SPLIT_RESIZE_DELAY_MS)
                    splitAspectRatio = target
                }
            }

            val sheetPane: @Composable (Modifier) -> Unit = { topModifier ->
                    val mainViewRefData = mainViewReferenceData.takeUnless { isRenested }
                    if (showCodePreview && !isRenested) {
                        KKCTheme(
                            darkTheme = shouldUseDarkCncSheetColors(isDarkTheme, useStandardSheets),
                            themeTokens = LocalKKCThemeTokens.current
                        ) {
                            val colors = MaterialTheme.colorScheme
                            CompositionLocalProvider(LocalContentColor provides colors.onSurfaceVariant) {
                                if (codePreviewTarget != null) {
                                    XilogPreviewPane(
                                        codePreviewTarget,
                                        topModifier.fillMaxWidth().padding(4.dp),
                                        readyJobsBasePath = scanState.snapshot.basePath,
                                        sheet = XilogSheetSelection(
                                            currentPageMetadata?.sheetDimensions, parts, selectedPartNumber,
                                            partBoxes = currentPageMetadata?.partBoxes,
                                            partOutlines = currentPageMetadata?.partOutlines,
                                            trackingFile = pdfFilename,
                                            page = currentPage,
                                            hasCncPlacement = currentMaterial?.metadata?.source == "s2m" ||
                                                currentPageMetadata?.ocrSource == "cv_placement",
                                            badParts = markedForRemake,
                                            picks = partPicks.takeUnless { pdfMarkupReadOnly },
                                        ) {
                                            selectPreviewPart(it, "code_preview")
                                        },
                                        selectedProgram = previewProgram,
                                        remakeSheets = remakeSheets,
                                        remakePages = currentMaterial?.metadata?.pages.orEmpty(),
                                        queuedBadParts = queuedBadParts,
                                        onRenestStarted = { queuedBadParts = null },
                                        onDismissPartDetails = { if (selectedPartNumber != null) clearPartDetails() },
                                        onOpenPartReference = { number ->
                                            selectedPartNumber = number
                                            selectedCabinetNumber = parts.firstOrNull { it.number == number }?.cabNumber?.takeIf { it > 0 }
                                            showReferenceDocDialog = true
                                        },
                                        renestPanel = renestPanel,
                                        editPanel = editPanel,
                                        fullscreen = fullscreen,
                                        onFullscreen = ::showFullscreen,
                                    )
                                } else {
                                    Box(
                                        topModifier.fillMaxWidth().background(colors.surfaceVariant),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text("Program preview unavailable for this sheet.")
                                    }
                                }
                            }
                        }
                    } else if (mainViewRefData != null) {
                        UnifiedReferenceViewer(
                            modifier = topModifier.fillMaxWidth(),
                            displayPage = mainViewRef.snapshot.pageForMode(),
                            onDisplayPageChange = { mainViewRef.setPage(it) },
                            defaultPdfFilename = mainViewRefData.defaultPdfFilename,
                            pdfFileForFilename = { filename ->
                                jobRepository.getJobRootPdfFile(
                                    jobFolderName = jobFolderName,
                                    pdfFilename = filename,
                                    preferDarkMode = isDarkTheme
                                )
                            },
                            fileIdentitySeed = scanState.snapshot.generation,
                            preferDarkMode = isDarkTheme,
                            virtualMapping = mainViewRefData.virtualMapping,
                            navigatorCabinetToPages = mainViewRefData.navigatorCabinetToPages,
                            navigatorPlanViewLabels = mainViewRefData.navigatorPlanViewLabels,
                            navigatorWarningMessage = mainViewRefData.warningMessage,
                            missingText = "Reference PDF not found.",
                            unreadableText = "Unable to read PDF pages.",
                            showHeaderRow = false,
                            showNavigationButtons = true,
                            compactArrows = true
                        )
                    } else {
                        Crossfade(targetState = bitmap, animationSpec = tween(150), label = "viewerBitmap") { activeBitmap ->
                        if (activeBitmap != null) {
                            if (showFullPdfPage || markupEnabled) {
                                MarkupPdfPageView(
                                    bitmap = activeBitmap,
                                    invertSheetBitmap = invertSheetBitmap,
                                    resetZoomTrigger = resetZoomTrigger,
                                    inputEnabled = penMarkupOverlayActive,
                                    modifier = topModifier
                                        .fillMaxWidth()
                                        .padding(4.dp),
                                    markupStrokes = visiblePdfMarkupStrokes,
                                    markupToolState = markupToolState,
                                    onMarkupStrokeAdded = { stroke ->
                                        localMarkupStrokes.add(stroke)
                                        persistCurrentPageMarkup()
                                    },
                                    onMarkupStrokeErased = { strokeId ->
                                        if (strokeId !in localMarkupDeletedIds) {
                                            localMarkupDeletedIds.add(strokeId)
                                        }
                                        persistCurrentPageMarkup()
                                    },
                                    onTapEmpty = null
                                )
                            } else {
                                DiagramView(
                                    bitmap = activeBitmap,
                                    invertSheetBitmap = invertSheetBitmap,
                                    parts = parts,
                                    selectedPartNumber = selectedPartNumber,
                                    badPartNumbers = badParts,
                                    onRenestBadParts = if (markedForRemake.isNotEmpty() && !isRenested) {
                                        {
                                            if (canShowCodePreview) {
                                                queuedBadParts = markedForRemake
                                                codePreviewOverride = true
                                                mainViewRef.setMode(null)
                                            } else {
                                                scope.launch { snackbarHostState.showSnackbar("Open this sheet from its CNC to re-nest marked parts.") }
                                            }
                                        }
                                    } else null,
                                    diagramBboxes = diagramBboxes,
                                    partOutlines = diagramOutlines,
                                    bboxScale = diagramScale,
                                    resetZoomTrigger = resetZoomTrigger,
                                    markupStrokes = visiblePdfMarkupStrokes,
                                    modifier = topModifier
                                        .fillMaxWidth()
                                        .padding(4.dp),
                                    onTapPart = { partNumber -> selectPreviewPart(partNumber, "diagram") },
                                    onLongPressPart = { partNumber ->
                                        if (isRenested) return@DiagramView
                                        val cabNumber = parts.firstOrNull { it.number == partNumber }?.cabNumber
                                        selectedPartNumber = partNumber
                                        selectedCabinetNumber = cabNumber?.takeIf { it > 0 }
                                        AppLog.d(
                                            VIEWER_REF_TAG,
                                            "tap_part source=diagram_long_press part=$partNumber tappedCabinet=$cabNumber " +
                                                "selectedPartNow=$selectedPartNumber selectedCabinetNow=$selectedCabinetNumber"
                                        )
                                        showReferenceDocDialog = true
                                    },
                                    onTapEmpty = null
                                )
                            }
                        } else {
                            SheetLoadingPlaceholder(modifier = topModifier.fillMaxWidth())
                        }
                    }
                    }
            }
            val partList: @Composable (Modifier) -> Unit = { bottomModifier ->
                    if (parts.isEmpty()) {
                        Box(
                            modifier = bottomModifier.fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                "No metadata available.\nRun the PDF splitter to generate part data.",
                                textAlign = TextAlign.Center,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                val summary = remember(parts) {
                    parts.groupBy { it.name }.mapValues { it.value.size }.toList().sortedByDescending { it.second }
                }
                val sortedFilteredParts = remember(parts, selectedPartType, sortColumn, sortDirection) {
                    var list = parts
                    if (!selectedPartType.isNullOrBlank()) {
                        list = list.filter { it.name == selectedPartType }
                    }
                    val comparator = when (sortColumn) {
                        SortColumn.NUMBER -> compareBy<Part> { it.number }
                        SortColumn.WIDTH -> compareBy { it.width }
                        SortColumn.LENGTH -> compareBy { it.length }
                        SortColumn.NAME -> compareBy { it.name.lowercase() }
                        SortColumn.CAB -> compareBy { it.cabNumber }
                        SortColumn.ROOM -> compareBy { it.room.lowercase() }
                    }
                    when (sortDirection) {
                        SortDirection.ASC -> list.sortedWith(comparator)
                        SortDirection.DESC -> list.sortedWith(comparator.reversed())
                        SortDirection.NONE -> list
                    }
                }

                PartsTable(
                    parts = sortedFilteredParts,
                    badParts = badParts,
                    draftBadParts = draftBadParts,
                    summary = summary,
                    isDarkTheme = isDarkTheme,
                    selectedPartType = selectedPartType,
                    onSelectPartType = { selectedPartType = if (selectedPartType == it) null else it },
                    selectedPartNumber = selectedPartNumber,
                    picks = partPicks,
                    sortColumn = sortColumn,
                    sortDirection = sortDirection,
                    onSortChange = { col ->
                        if (sortColumn != col) {
                            sortColumn = col
                            sortDirection = SortDirection.ASC
                        } else {
                            sortDirection = when (sortDirection) {
                                SortDirection.NONE -> SortDirection.ASC
                                SortDirection.ASC -> SortDirection.DESC
                                SortDirection.DESC -> SortDirection.NONE
                            }
                        }
                    },
                    numberColDp = numberColDp,
                    widthColDp = widthColDp,
                    lengthColDp = lengthColDp,
                    nameWeight = nameWeight,
                    cabColDp = cabColDp,
                    roomColDp = roomColDp,
                    onResizeNumber = { delta -> numberColDp = (numberColDp + delta / 5f).coerceIn(24f, 70f) },
                    onResizeWidth = { delta -> widthColDp = (widthColDp + delta / 5f).coerceIn(40f, 110f) },
                    onResizeLength = { delta -> lengthColDp = (lengthColDp + delta / 5f).coerceIn(44f, 120f) },
                    onResizeNameWeight = { delta -> nameWeight = (nameWeight + delta / 900f).coerceIn(0.20f, 0.75f) },
                    onResizeCab = { delta -> cabColDp = (cabColDp + delta / 5f).coerceIn(30f, 90f) },
                    onResizeRoom = { delta -> roomColDp = (roomColDp + delta / 5f).coerceIn(100f, 300f) },
                    compact = landscapeViewer,
                    actionsEnabled = !isRenested,
                    modifier = bottomModifier.fillMaxWidth(),
                    onPartClick = onPartClick@{ part ->
                        if (partPicks.tapPicks(part.number)) {
                            partPicks.toggle(part.number)
                            return@onPartClick
                        }
                        val isDeselecting = selectedPartNumber == part.number
                        selectedPartNumber = if (isDeselecting) null else part.number
                        selectedCabinetNumber = if (isDeselecting) null else part.cabNumber.takeIf { it > 0 }
                        AppLog.d(
                            VIEWER_REF_TAG,
                            "tap_part source=table_click part=${part.number} partCabinet=${part.cabNumber} " +
                                "selectedPartNow=$selectedPartNumber selectedCabinetNow=$selectedCabinetNumber"
                        )
                    },
                    onPartLongPress = onPartLongPress@{ part ->
                        if (part.number in partPicks.pickable) {
                            clearPartDetails()
                            partPicks.toggle(part.number)
                            return@onPartLongPress
                        }
                        selectedPartNumber = part.number
                        selectedCabinetNumber = part.cabNumber.takeIf { it > 0 }
                        AppLog.d(
                            VIEWER_REF_TAG,
                            "tap_part source=table_long_press part=${part.number} partCabinet=${part.cabNumber} " +
                                "selectedPartNow=$selectedPartNumber selectedCabinetNow=$selectedCabinetNumber"
                        )
                        showReferenceDocDialog = true
                    },
                    onToggleBadPart = { part ->
                        val page = currentPage
                        val fp = fileFingerprint
                        val identityBefore = currentMaterial?.let { "${it.pdfFilename}|${it.fileFingerprint}" }
                        scope.launch {
                            withContext(Dispatchers.IO) {
                                progressStore.toggleBadPart(jobFolderName, pdfFilename, page, fp, part.number)
                            }
                            if (BuildConfig.DEBUG) {
                                val identityAfter = currentMaterial?.let { "${it.pdfFilename}|${it.fileFingerprint}" }
                                check(identityBefore == identityAfter) { "CACHE_IDENTITY_CHANGED during bad-part toggle" }
                            }
                        }
                    }
                )
                    }
            }
            val partsPane: @Composable (Modifier) -> Unit = { bottomModifier ->
                CompositionLocalProvider(com.kkc.sheettracker.ui.components.LocalAppNavHidden provides fullscreen) {
                    if (editPanel?.expanded == true && showCodePreview && !isRenested) XilogSheetEditPane(editPanel, bottomModifier)
                    else XilogRenestPartsPane(renestPanel, bottomModifier, partList)
                }
            }

            // Landscape: parts on the left, sheet preview on the right (same arrangement as the
            // Hardwoods cut list). Portrait keeps the sheet above the parts.
            if (landscapeViewer) {
                com.kkc.sheettracker.ui.components.HorizontalSplitLayout(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    initialLeftWeight = SHEET_VIEWER_LANDSCAPE_PARTS_WEIGHT,
                    leftContent = { m -> partsPane(m) },
                    rightContent = { m -> sheetPane(m.fillMaxHeight()) }
                )
            } else {
                VerticalSplitLayout(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    aspectRatio = if (showCodePreview) STANDARD_SHEET_ASPECT_RATIO else splitAspectRatio,
                    aspectRatioAnimationMillis = SHEET_SPLIT_RESIZE_ANIMATION_MS,
                    topContent = sheetPane,
                    bottomContent = partsPane
                )
            }
            if (fullscreen) androidx.activity.compose.BackHandler { showFullscreen(false) }
        }
        // Part-tap jump: mirrors ReferenceModalHost's handledCabinet pattern (ReferenceModalOverlay.kt).
        // `handledMainCabinet` is seeded with the cabinet selected at composition start and only
        // updates on a genuinely FRESH cabinet selection — keyed on selectedCabinetNumber alone
        // (not mode), so toggling Sheet/Plans/Assembly never re-fires the jump and each mode keeps
        // its own last-viewed page across toggles.
        var handledMainCabinet by remember { mutableStateOf(selectedCabinetNumber) }
        LaunchedEffect(selectedCabinetNumber) {
            if (selectedCabinetNumber == handledMainCabinet) return@LaunchedEffect
            handledMainCabinet = selectedCabinetNumber
            val cabinet = selectedCabinetNumber ?: return@LaunchedEffect
            val mode = mainViewReferenceMode ?: return@LaunchedEffect
            val refData = mainViewReferenceData ?: return@LaunchedEffect
            val target = com.kkc.sheettracker.ui.components.resolveJumpPage(
                refData.navigatorCabinetToPages,
                refData.navigatorPageDetails,
                cabinet
            )
            if (target != null) {
                mainViewRef.setPage(target)
            } else {
                scope.launch {
                    snackbarHostState.showSnackbar(
                        "No reference sheet for this cabinet in ${if (mode == ReferenceDocType.ASSEMBLY) "Assembly" else "Plans"}."
                    )
                }
            }
        }
        }
    }

    if (showReferenceDocDialog && !isRenested) {
        val selectedPart = selectedPartNumber?.let { selected ->
            parts.firstOrNull { it.number == selected }
        }
        val cabinetNumber = selectedCabinetNumber
        val assemblyPage = cabinetNumber?.let { cab ->
            cabinetSheetIndex?.documents?.assembly?.cabinetToPages?.get(cab.toString())?.firstOrNull()
        }
        val plansPage = cabinetNumber?.let { cab ->
            cabinetSheetIndex?.documents?.plansElevations?.cabinetToPages?.get(cab.toString())?.firstOrNull()
        }
        val roomFolder = if (hasThreeDAssets) {
            normalizeRoomFolder(selectedPart?.room)
            ?: roomInCurrentSheetView()
            ?: assemblyPage?.let { page ->
                normalizeRoomFolder(cabinetSheetIndex?.documents?.assembly?.pageDetails?.get(page.toString())?.room)
            }
            ?: firstAlphabeticalRoomFromIndex()?.first
        } else {
            null
        }
        val partGraphicsArchive = currentMaterial?.metadata?.partGraphicsArchive
        val selectedGraphicPath = selectedPart?.graphicPath
        val partGraphicBitmap by produceState<Bitmap?>(
            initialValue = null,
            key1 = selectedGraphicPath,
            key2 = partGraphicsArchive,
            key3 = pdfFile
        ) {
            value = withContext(Dispatchers.IO) {
                loadPartGraphicBitmap(pdfFile, partGraphicsArchive, selectedGraphicPath)
            }
        }
        val bandingCode = selectedPart?.banding?.trim()?.takeIf { it.isNotEmpty() }
        val hasPartDetail = partGraphicBitmap != null || bandingCode != null
        AlertDialog(
            onDismissRequest = { showReferenceDocDialog = false },
            title = { Text("Open Reference Sheet") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Cabinet #${cabinetNumber ?: "?"}")
                    if (!selectedPart?.room.isNullOrBlank()) {
                        Text(
                            "Room: ${selectedPart.room}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (cabinetNumber == null) {
                        Text(
                            "No cabinet number was found for this part. 3D can still open when room mapping exists.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (hasPartDetail) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            val loadedPartGraphic = partGraphicBitmap
                            if (loadedPartGraphic != null) {
                                Image(
                                    bitmap = loadedPartGraphic.asImageBitmap(),
                                    contentDescription = "Part graphic",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(max = 260.dp)
                                )
                            }
                            if (bandingCode != null) {
                                Text(
                                    "Banding: $bandingCode",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            HorizontalDivider()
                        }
                    }
                    if (hasAssemblyReference && assemblyPage != null) {
                        Button(
                            onClick = {
                                showReferenceDocDialog = false
                                onOpenReferenceDocument(ReferenceDocType.ASSEMBLY, assemblyPage)
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Assembly Sheets (Page $assemblyPage)")
                        }
                    }
                    if (hasPlansReference && plansPage != null) {
                        Button(
                            onClick = {
                                showReferenceDocDialog = false
                                onOpenReferenceDocument(ReferenceDocType.PLANS_ELEVATIONS, plansPage)
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Plans & Elevations (Page $plansPage)")
                        }
                    }
                    if (hasThreeDAssets && roomFolder != null) {
                        Button(
                            onClick = {
                                showReferenceDocDialog = false
                                onOpenThreeDTarget(
                                    cabinetNumber?.toString(),
                                    assemblyPage,
                                    plansPage,
                                    roomFolder
                                )
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("View 3D Room")
                        }
                    }
                    if (isDarkTheme) {
                        Text(
                            "Dark mode is enabled; DARK MODE PDF is used when present.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            },
            confirmButton = {
                Button(onClick = { showReferenceDocDialog = false }) {
                    Text("Close")
                }
            }
        )
    }

    if (showSheetToc) {
        SheetNavigatorSheet(
            visiblePages = effectiveVisiblePages,
            currentPage = currentPage,
            metadataPages = tocMetadataPages,
            sheetInfoByPage = tocSheetInfoByPage,
            sheetFilesCache = sheetFilesCache,
            tocThumbCache = tocThumbCache,
            pdfFile = pdfFile,
            fileFingerprint = fileFingerprint,
            hasPdf = hasPdf,
            onSelectPage = { page ->
                currentPage = page
                selectedPartNumber = null
                selectedCabinetNumber = null
                showSheetToc = false
            },
            onDismiss = { showSheetToc = false },
            cncPillsByPage = cncPillsForMaterial(cncMarks, jobFolderName, currentMaterial, effectiveVisiblePages),
            unmatchedPgms = unmatchedPgms,
            orderNotice = mixOrderNotice,
        )
    }

    if (showCncSearch && !isRenested) {
        CncSearchModal(
            metadataPages = tocMetadataPages,
            visiblePages = effectiveVisiblePages,
            onSelectPage = { page ->
                currentPage = page
                selectedPartNumber = null
                selectedCabinetNumber = null
                showCncSearch = false
            },
            onDismiss = { showCncSearch = false }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SheetNavigatorSheet(
    visiblePages: List<Int>,
    currentPage: Int,
    metadataPages: List<PageMetadata>,
    sheetInfoByPage: Map<Int, TocSheetInfo>,
    sheetFilesCache: MutableMap<Int, List<String>>,
    tocThumbCache: MutableMap<Int, Bitmap?>,
    pdfFile: java.io.File,
    fileFingerprint: String,
    onSelectPage: (Int) -> Unit,
    onDismiss: () -> Unit,
    cncPillsByPage: Map<Int, CncPill> = emptyMap(),
    unmatchedPgms: List<String> = emptyList(),
    orderNotice: String? = null,
    hasPdf: Boolean = true,
) {
    val pageMetaByNumber = remember(metadataPages) { metadataPages.associateBy { it.pageNumber } }

    LaunchedEffect(visiblePages, currentPage, fileFingerprint, metadataPages, hasPdf) {
        if (fileFingerprint.isBlank() || visiblePages.isEmpty()) return@LaunchedEffect
        val loadOrder = buildTocLoadOrder(visiblePages, currentPage)
        for (page in loadOrder) {
            if (!isActive) break
            val pageMeta = resolveTocPageMetadata(pageMetaByNumber, metadataPages, page)

            if (!sheetFilesCache.containsKey(page)) {
                sheetFilesCache[page] = inferSheetFiles(pageMeta)
            }

            if (!tocThumbCache.containsKey(page)) {
                val thumb = withContext(Dispatchers.IO) {
                    loadSheetThumbnailForToc(pdfFile, page - 1, pageMeta?.thumbnailPath, pageMeta?.thumbnailJxlPath, hasPdf)
                }
                tocThumbCache[page] = thumb
            }

            yield()
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        ImmersiveDialogDecor()
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.88f)
        ) {
            Text(
                "Sheet Navigator",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )
            Text(
                "Tap a sheet to jump. Thumbnails are loaded from sidecar when available.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
            orderNotice?.let { Text(it, style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) }
            Spacer(Modifier.height(8.dp))

            LazyColumn(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(
                    start = 12.dp,
                    top = 8.dp,
                    end = 12.dp,
                    bottom = appNavBottomPadding(112.dp)
                ),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemsIndexed(visiblePages, key = { _, page -> page }) { idx, page ->
                    val displayPage = idx + 1
                    val pageMeta = resolveTocPageMetadata(pageMetaByNumber, metadataPages, page)
                    val sheetInfo = sheetInfoByPage[page]
                        ?: TocSheetInfo(
                            status = SheetStatus.NOT_STARTED,
                            committedBadCount = 0,
                            draftBadCount = 0
                        )
                    val fileLabel = sheetFilesCache[page]?.takeIf { it.isNotEmpty() }?.joinToString(" | ")
                        ?: inferSheetFiles(pageMeta).joinToString(" | ").ifBlank { "No sheet file id" }
                    val thumb = tocThumbCache[page]
                    val selected = page == currentPage
                    val cncPill = cncPillsByPage[page]
                    val loadedOnCnc = cncPill != null && cncPill.kind != CncPillKind.FINISHED

                    Surface(
                        tonalElevation = if (selected) 3.dp else 1.dp,
                        shape = MaterialTheme.shapes.medium,
                        color = if (selected) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                        } else {
                            kkcZebraTint(idx).compositeOver(MaterialTheme.colorScheme.surface)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectPage(page) }
                            .then(if (loadedOnCnc) Modifier
                                .border(2.dp, KKCThemeColors.statusColors.inProgress, MaterialTheme.shapes.medium)
                                .testTag("cnc-navigator-loaded-$page") else Modifier)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(width = 148.dp, height = 100.dp)
                                    .background(MaterialTheme.colorScheme.surfaceVariant, shape = MaterialTheme.shapes.small),
                                contentAlignment = Alignment.Center
                            ) {
                                if (thumb != null) {
                                    Image(
                                        bitmap = thumb.asImageBitmap(),
                                        contentDescription = "Sheet $page thumbnail",
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(2.dp),
                                        contentScale = ContentScale.Fit,
                                        filterQuality = FilterQuality.None
                                    )
                                } else {
                                    Icon(
                                        Icons.Default.Image,
                                        contentDescription = "Image icon",

                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            Spacer(Modifier.width(10.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                cncPill?.let { CncStatusPill(it, CncPillPlacement.NAVIGATOR) }
                                Text(
                                    "Sheet $displayPage",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold
                                )
                                Text(
                                    fileLabel,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    "${pageMeta?.parts?.size ?: 0} parts",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(
                                    modifier = Modifier.padding(top = 4.dp),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    SheetStatusBadge(sheetInfo.status)

                                    if (sheetInfo.committedBadCount > 0) {
                                        Surface(
                                            color = KKCThemeColors.statusColors.bad.copy(alpha = 0.12f),
                                            shape = MaterialTheme.shapes.small
                                        ) {
                                            Text(
                                                "Bad ${sheetInfo.committedBadCount}",
                                                color = KKCThemeColors.statusColors.bad,
                                                style = MaterialTheme.typography.bodySmall,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                    } else if (sheetInfo.draftBadCount > 0) {
                                        Surface(
                                            color = KKCThemeColors.statusColors.skip.copy(alpha = 0.14f),
                                            shape = MaterialTheme.shapes.small
                                        ) {
                                            Text(
                                                "Draft Bad ${sheetInfo.draftBadCount}",
                                                color = KKCThemeColors.statusColors.skip,
                                                style = MaterialTheme.typography.bodySmall,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                items(unmatchedPgms.size) { index ->
                    Text("Unmatched · ${unmatchedPgms[index]}", color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.fillMaxWidth().padding(16.dp).testTag("mix-unmatched-$index"))
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CncSearchModal(
    metadataPages: List<PageMetadata>,
    visiblePages: List<Int>,
    onSelectPage: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }

    val results: List<Pair<Int, List<Part>>> = remember(query, metadataPages, visiblePages) {
        if (query.isBlank()) emptyList()
        else {
            val q = query.trim().lowercase()
            visiblePages.mapNotNull { page ->
                val pageMeta = metadataPages.find { it.pageNumber == page }
                val matchingParts = pageMeta?.parts?.filter { part ->
                    part.cabNumber.toString().contains(q) ||
                    part.name.lowercase().contains(q) ||
                    part.room.lowercase().contains(q)
                }.orEmpty()
                if (matchingParts.isNotEmpty()) Pair(page, matchingParts) else null
            }
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        ImmersiveDialogDecor()
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.88f)
        ) {
            Text(
                "Search Parts",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )

            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Cabinet #, name, or room") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                leadingIcon = {
                    Icon(Icons.Default.Search, contentDescription = null)
                },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) {
                            Icon(Icons.Default.Clear, contentDescription = "Clear search")
                        }
                    }
                }
            )

            Spacer(Modifier.height(8.dp))

            when {
                query.isBlank() -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "Type a cabinet number, name, or room to find sheets",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
                results.isEmpty() -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "No matching parts found",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                else -> {
                    LazyColumn(
                        contentPadding = PaddingValues(
                            start = 12.dp,
                            end = 12.dp,
                            top = 8.dp,
                            bottom = appNavBottomPadding(112.dp)
                        ),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(results) { (page, matchingParts) ->
                            val displayIndex = visiblePages.indexOf(page) + 1
                            Surface(
                                shape = MaterialTheme.shapes.medium,
                                tonalElevation = 1.dp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelectPage(page) }
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                ) {
                                    Text(
                                        "Sheet $displayIndex",
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    matchingParts.take(3).forEach { part ->
                                        val roomSuffix = if (part.room.isNotBlank()) " · ${part.room}" else ""
                                        Text(
                                            "Cab ${part.cabNumber} · ${part.name}$roomSuffix",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (matchingParts.size > 3) {
                                        Text(
                                            "+${matchingParts.size - 3} more",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun resolveTocPageMetadata(
    pageMetaByNumber: Map<Int, PageMetadata>,
    metadataPages: List<PageMetadata>,
    page: Int
): PageMetadata? {
    return pageMetaByNumber[page]
        ?: pageMetaByNumber[page - 1]
        ?: metadataPages.getOrNull((page - 1).coerceAtLeast(0))
}

private fun buildTocLoadOrder(
    pages: List<Int>,
    currentPage: Int
): List<Int> {
    if (pages.isEmpty()) return emptyList()
    val center = pages.indexOf(currentPage).let { if (it >= 0) it else 0 }
    val ordered = ArrayList<Int>(pages.size)
    ordered += pages[center]
    var offset = 1
    while (ordered.size < pages.size) {
        val left = center - offset
        if (left >= 0) ordered += pages[left]
        val right = center + offset
        if (right < pages.size) ordered += pages[right]
        offset++
    }
    return ordered
}

internal fun loadSheetThumbnailForToc(
    pdfFile: File,
    pageIndex: Int,
    thumbnailPath: String?,
    thumbnailJxlPath: String? = null,
    hasPdf: Boolean = true
): Bitmap? {
    // 1) Prefer sidecar thumbnail if splitter generated one.
    val sidecarBitmap = loadCncSidecarBitmap(pdfFile, thumbnailPath, thumbnailJxlPath, 420, 280)
    if (sidecarBitmap != null) {
        return resizeThumbnail(sidecarBitmap)
    }

    // 2) Fallback: generate thumbnail on tablet from embedded sheet image.
    if (!hasPdf) return null
    val generated = extractLargestEmbeddedImage(pdfFile, pageIndex) ?: return null
    return resizeThumbnail(generated)
}

/**
 * Load a part graphic. New splitter output bundles a material's part images
 * into one ZIP (`archiveRelPath`); the part's [graphicPath] basename is the
 * entry name inside it. When no archive is present (legacy jobs), fall back to
 * decoding the loose file the old way. Returns null (graceful, no crash) on any
 * missing file/entry or decode error.
 */
private fun loadPartGraphicBitmap(
    pdfFile: File,
    archiveRelPath: String?,
    graphicPath: String?
): Bitmap? {
    if (graphicPath.isNullOrBlank()) return null
    if (!archiveRelPath.isNullOrBlank()) {
        val archiveFile = resolveCncSidecarFile(pdfFile, archiveRelPath)
        if (archiveFile != null && archiveFile.exists() && archiveFile.isFile) {
            val entryName = File(graphicPath).name
            try {
                java.util.zip.ZipFile(archiveFile).use { zip ->
                    val entry = zip.getEntry(entryName) ?: return null
                    zip.getInputStream(entry).use { input ->
                        return BitmapFactory.decodeStream(input)
                    }
                }
            } catch (_: Exception) {
                return null
            }
        }
        // Archive declared but missing on disk: fall through to loose-file
        // lookup so a partially-synced job still shows anything it has.
    }
    return loadCncSidecarBitmap(pdfFile, graphicPath)
}

private fun resizeThumbnail(src: Bitmap, maxW: Int = 420, maxH: Int = 280): Bitmap {
    if (src.width <= 1 || src.height <= 1) return src
    if (src.width <= maxW && src.height <= maxH) return src
    val scale = min(maxW.toFloat() / src.width.toFloat(), maxH.toFloat() / src.height.toFloat())
    val tw = (src.width * scale).toInt().coerceAtLeast(1)
    val th = (src.height * scale).toInt().coerceAtLeast(1)
    // Keep line art crisp for cabinet-part drawings (bilinear smoothing blurs thin strokes).
    return Bitmap.createScaledBitmap(src, tw, th, false)
}

/**
 * Decodes [xo] no larger than [DIAGRAM_MAX_EDGE_PX] on its long edge. Plain RGB/gray JPEGs (what
 * older splitter output embeds) go straight to BitmapFactory: native decode, inSampleSize never
 * allocates the full-size bitmap, and RGB_565 halves memory for this black/white line art.
 * PdfBox's own subsampled decode is not used: pdfbox-android 2.0.27 throws
 * "y + height must be <= bitmap.height()" for these 5100 x 2562 JPEGs.
 */
private fun decodeEmbeddedImageForDisplay(xo: PDImageXObject): Bitmap? {
    val subsampling = diagramDecodeSubsampling(xo.width, xo.height)
    val plainJpeg = xo.suffix == "jpg" &&
        xo.decode == null &&
        xo.softMask == null &&
        xo.mask == null &&
        xo.colorSpace.numberOfComponents.let { it == 1 || it == 3 }
    if (plainJpeg) {
        val options = BitmapFactory.Options().apply {
            inSampleSize = subsampling
            inPreferredConfig = Bitmap.Config.RGB_565
        }
        val sampled = try {
            xo.stream.createInputStream(listOf(COSName.DCT_DECODE.name)).use { input ->
                BitmapFactory.decodeStream(input, null, options)
            }
        } catch (e: Exception) {
            Log.w(SHEET_RENDER_TAG, "Sampled JPEG decode failed size=${xo.width}x${xo.height}; decoding full size", e)
            null
        }
        if (sampled != null) return sampled
    }
    val full = xo.image ?: return null
    if (subsampling == 1) return full
    val width = (full.width + subsampling - 1) / subsampling
    val height = (full.height + subsampling - 1) / subsampling
    val scaled = Bitmap.createScaledBitmap(full, width, height, true)
    if (scaled !== full) full.recycle()
    return scaled
}

internal fun extractLargestEmbeddedImage(pdfFile: java.io.File, pageIndex: Int): Bitmap? =
    extractLargestEmbeddedDiagram(pdfFile, pageIndex)?.bitmap

/**
 * Decodes the page's sheet diagram at most [DIAGRAM_MAX_EDGE_PX] on its long edge. The
 * returned [PreparedDiagram.sourceScale] maps source-image pixel coordinates (sidecar OCR
 * boxes) onto the decoded bitmap.
 */
internal fun extractLargestEmbeddedDiagram(pdfFile: java.io.File, pageIndex: Int): PreparedDiagram? {
    var doc: PDDocument? = null
    return try {
        doc = PDDocument.load(pdfFile)
        if (pageIndex !in 0 until doc.numberOfPages) return null
        val page = doc.getPage(pageIndex)
        var bestBitmap: Bitmap? = null
        var bestScale = 1f
        var bestScore = Double.NEGATIVE_INFINITY
        var bestArea = 0L
        var bestNonWhite = 0.0
        var bestVariance = 0.0

        var fallbackBitmap: Bitmap? = null
        var fallbackScale = 1f
        var fallbackArea = 0L

        fun walk(resources: PDResources?) {
            if (resources == null) return
            for (name: COSName in resources.xObjectNames) {
                val xo: PDXObject = resources.getXObject(name) ?: continue
                when (xo) {
                    is PDImageXObject -> {
                        val area = xo.width.toLong() * xo.height.toLong()
                        if (xo.width <= 1 || xo.height <= 1 || area <= 1L) continue
                        val bmp = try {
                            decodeEmbeddedImageForDisplay(xo)
                        } catch (e: Exception) {
                            Log.w(
                                SHEET_RENDER_TAG,
                                "Skipping undecodable embedded image pageIndex=$pageIndex size=${xo.width}x${xo.height}",
                                e
                            )
                            null
                        } ?: continue
                        val scale = bmp.width.toFloat() / xo.width.toFloat()
                        if (area > fallbackArea) {
                            fallbackArea = area
                            fallbackBitmap = bmp
                            fallbackScale = scale
                        }

                        val (nonWhiteRatio, variance) = measureImageSignal(bmp)
                        val qualityOk = nonWhiteRatio >= 0.002 && variance >= 30.0
                        val score = nonWhiteRatio * 1000.0 + variance / 1000.0 + area / 1_000_000.0

                        if (qualityOk && score > bestScore) {
                            bestScore = score
                            bestArea = area
                            bestNonWhite = nonWhiteRatio
                            bestVariance = variance
                            bestBitmap = bmp
                            bestScale = scale
                        }
                    }
                    is PDFormXObject -> walk(xo.resources)
                }
            }
        }

        walk(page.resources)
        val raw = bestBitmap ?: fallbackBitmap ?: return null
        val rawScale = if (bestBitmap != null) bestScale else fallbackScale
        AppLog.i(
            SHEET_RENDER_TAG,
            "Embedded image selected: raw=${raw.width}x${raw.height}, scale=$rawScale, area=${if (bestArea > 0) bestArea else fallbackArea}, nonWhite=${"%.5f".format(bestNonWhite)}, variance=${"%.2f".format(bestVariance)}"
        )
        PreparedDiagram(raw, rawScale)
    } catch (e: Exception) {
        Log.e(SHEET_RENDER_TAG, "Embedded image extraction failed for pageIndex=$pageIndex", e)
        null
    } finally {
        try { doc?.close() } catch (_: Exception) {}
    }
}

private fun measureImageSignal(bitmap: Bitmap): Pair<Double, Double> {
    val w = bitmap.width
    val h = bitmap.height
    if (w <= 1 || h <= 1) return 0.0 to 0.0

    val stepX = (w / 320).coerceAtLeast(1)
    val stepY = (h / 320).coerceAtLeast(1)
    val row = IntArray(w)
    var count = 0L
    var nonWhite = 0L
    var sum = 0.0
    var sumSq = 0.0

    var y = 0
    while (y < h) {
        bitmap.getPixels(row, 0, w, 0, y, w, 1)
        var x = 0
        while (x < w) {
            val c = row[x]
            val r = (c shr 16) and 0xFF
            val g = (c shr 8) and 0xFF
            val b = c and 0xFF
            val lum = (r * 30 + g * 59 + b * 11) / 100.0
            if (lum < 250.0) nonWhite++
            sum += lum
            sumSq += lum * lum
            count++
            x += stepX
        }
        y += stepY
    }
    if (count <= 0L) return 0.0 to 0.0

    val mean = sum / count
    val variance = (sumSq / count) - (mean * mean)
    val nonWhiteRatio = nonWhite.toDouble() / count.toDouble()
    return nonWhiteRatio to variance
}

internal data class AnchoredZoomPan(val zoom: Float, val panX: Float, val panY: Float)

/**
 * Computes the next zoom/pan so the content point under [centroid] stays under the
 * fingers as the user pinches, instead of zooming from the view center.
 */
internal fun computeAnchoredZoomPan(
    zoom: Float,
    panX: Float,
    panY: Float,
    zoomChange: Float,
    panChange: Offset,
    centroid: Offset,
    viewSize: IntSize,
    minZoom: Float,
    maxZoom: Float
): AnchoredZoomPan {
    val nextZoom = (zoom * zoomChange).coerceIn(minZoom, maxZoom)
    // Use the post-clamp ratio so the anchor stays correct even when the gesture
    // is clamped at min/max zoom (raw zoomChange would overshoot the correction).
    val appliedZoomChange = nextZoom / zoom
    val anchorX = centroid.x - viewSize.width / 2f
    val anchorY = centroid.y - viewSize.height / 2f
    val nextPanX = panX * appliedZoomChange + panChange.x + anchorX * (1f - appliedZoomChange)
    val nextPanY = panY * appliedZoomChange + panChange.y + anchorY * (1f - appliedZoomChange)
    return AnchoredZoomPan(nextZoom, nextPanX, nextPanY)
}

@Composable
private fun MarkupPdfPageView(
    bitmap: Bitmap,
    invertSheetBitmap: Boolean,
    resetZoomTrigger: Int,
    markupStrokes: List<PdfInkStroke>,
    inputEnabled: Boolean,
    markupToolState: PdfMarkupToolState,
    modifier: Modifier = Modifier,
    onMarkupStrokeAdded: (PdfInkStroke) -> Unit,
    onMarkupStrokeErased: (String) -> Unit,
    onTapEmpty: (() -> Unit)? = null
) {
    var viewSize by remember { mutableStateOf(IntSize.Zero) }
    var zoom by remember { mutableFloatStateOf(1f) }
    var panX by remember { mutableFloatStateOf(0f) }
    var panY by remember { mutableFloatStateOf(0f) }

    fun clampPan(targetZoom: Float, x: Float, y: Float): Pair<Float, Float> {
        if (viewSize == IntSize.Zero || targetZoom <= 1f) return 0f to 0f
        val maxPanX = (viewSize.width * (targetZoom - 1f)) / 2f
        val maxPanY = (viewSize.height * (targetZoom - 1f)) / 2f
        return x.coerceIn(-maxPanX, maxPanX) to y.coerceIn(-maxPanY, maxPanY)
    }

    LaunchedEffect(resetZoomTrigger) {
        zoom = 1f
        panX = 0f
        panY = 0f
    }

    LaunchedEffect(viewSize, zoom) {
        val (clampedX, clampedY) = clampPan(zoom, panX, panY)
        panX = clampedX
        panY = clampedY
    }

    val viewportState = remember(zoom, panX, panY, viewSize) {
        PdfViewportState(
            zoom = zoom,
            panX = panX,
            panY = panY,
            viewSize = viewSize
        )
    }

    Box(
        modifier = modifier
            .clipToBounds()
            .onSizeChanged { viewSize = it }
            .pointerInput(Unit) {
                detectTapGestures(onTap = { onTapEmpty?.invoke() })
            }
            .pointerInput(inputEnabled, markupToolState.allowFingerDrawing, viewSize) {
                awaitEachGesture {
                    val firstDown = awaitFirstDown(requireUnconsumed = false)
                    val isStylusGesture =
                        firstDown.type == PointerType.Stylus || firstDown.type == PointerType.Eraser
                    val shouldHandleGesture = if (!inputEnabled) {
                        true
                    } else {
                        !isStylusGesture && !markupToolState.allowFingerDrawing
                    }
                    if (!shouldHandleGesture) {
                        do {
                            val blockedEvent = awaitPointerEvent()
                        } while (blockedEvent.changes.any { it.pressed })
                        return@awaitEachGesture
                    }
                    do {
                        val event = awaitPointerEvent()
                        // Pen landing on a resting palm while inking: the stroke belongs to the
                        // markup overlay. Stop panning so the page doesn't move under it;
                        // awaitEachGesture then waits for every pointer to lift.
                        if (inputEnabled && event.changes.any { it.pressed && isStylusPointerType(it.type) }) break
                        val zoomChange = event.calculateZoom()
                        val panChange = event.calculatePan()
                        val centroid = event.calculateCentroid(useCurrent = true)
                        val anchored = computeAnchoredZoomPan(
                            zoom, panX, panY, zoomChange, panChange, centroid, viewSize, 1f, 5f
                        )
                        val (clampedX, clampedY) = clampPan(anchored.zoom, anchored.panX, anchored.panY)
                        zoom = anchored.zoom
                        panX = clampedX
                        panY = clampedY
                        event.changes.forEach { change ->
                            if (change.pressed) change.consume()
                        }
                    } while (event.changes.any { it.pressed })
                }
            }
    ) {
        Image(
            bitmap = bitmap.asImageBitmap(),
            contentDescription = "Sheet PDF page",
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = zoom
                    scaleY = zoom
                    translationX = panX
                    translationY = panY
                },
            contentScale = ContentScale.Fit,
            alignment = Alignment.Center,
            colorFilter = if (invertSheetBitmap) ColorFilter.colorMatrix(SHEET_BITMAP_INVERSION_COLOR_MATRIX) else null,
            filterQuality = FilterQuality.None
        )

        PdfMarkupOverlay(
            modifier = Modifier.fillMaxSize(),
            viewportState = viewportState,
            pageAspectRatio = bitmap.width.toFloat() / bitmap.height.toFloat(),
            activeStrokes = markupStrokes,
            inputEnabled = inputEnabled,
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
}

@Composable
internal fun DiagramView(
    bitmap: Bitmap,
    invertSheetBitmap: Boolean = false,
    parts: List<Part>,
    selectedPartNumber: Int?,
    /** Bad part numbers; drawn with a faint red fill whether or not they are selected. */
    badPartNumbers: Set<Int> = emptySet(),
    onRenestBadParts: (() -> Unit)? = null,
    diagramBboxes: Map<Int, List<OcrBoxMetadata>>,
    /** Sheet-view contours or placement rectangles. Parts without either use [diagramBboxes]. */
    partOutlines: Map<Int, List<DiagramPartOutline>> = emptyMap(),
    /** [bitmap] pixels per [diagramBboxes] unit (boxes are in source-image pixels). */
    bboxScale: Float = 1f,
    resetZoomTrigger: Int,
    onTapPart: (Int) -> Unit,
    onLongPressPart: (Int) -> Unit,
    modifier: Modifier = Modifier,
    markupStrokes: List<PdfInkStroke> = emptyList(),
    onTapEmpty: (() -> Unit)? = null
) {
    val partInfoHazeState = remember { HazeState() }
    var viewSize by remember { mutableStateOf(IntSize.Zero) }
    var zoom by remember { mutableFloatStateOf(1f) }
    var panX by remember { mutableFloatStateOf(0f) }
    var panY by remember { mutableFloatStateOf(0f) }
    val viewportState = remember(zoom, panX, panY, viewSize) {
        PdfViewportState(zoom = zoom, panX = panX, panY = panY, viewSize = viewSize)
    }

    fun clampPan(targetZoom: Float, x: Float, y: Float): Pair<Float, Float> {
        if (viewSize == IntSize.Zero || targetZoom <= 1f) return 0f to 0f
        val maxPanX = (viewSize.width * (targetZoom - 1f)) / 2f
        val maxPanY = (viewSize.height * (targetZoom - 1f)) / 2f
        return x.coerceIn(-maxPanX, maxPanX) to y.coerceIn(-maxPanY, maxPanY)
    }

    val transformState = rememberTransformableState { centroid, zoomChange, panChange, _ ->
        val anchored = computeAnchoredZoomPan(
            zoom, panX, panY, zoomChange, panChange, centroid, viewSize, 1f, 5f
        )
        val (clampedX, clampedY) = clampPan(anchored.zoom, anchored.panX, anchored.panY)
        zoom = anchored.zoom
        panX = clampedX
        panY = clampedY
    }

    LaunchedEffect(resetZoomTrigger) {
        zoom = 1f
        panX = 0f
        panY = 0f
    }

    LaunchedEffect(viewSize, zoom) {
        val (clampedX, clampedY) = clampPan(zoom, panX, panY)
        panX = clampedX
        panY = clampedY
    }

    // Fit + Center helpers: scale = min(viewW/bitmapW, viewH/bitmapH), centered both axes.
    // Must match Image(contentScale = Fit, alignment = Center) below. They work in bbox space
    // (source-image pixels): the bitmap may be decoded smaller than the source.
    val boxSpaceW = bitmap.width / bboxScale
    val boxSpaceH = bitmap.height / bboxScale

    fun bitmapToView(bx: Float, by: Float): Pair<Float, Float> {
        val vw = viewSize.width.toFloat()
        val vh = viewSize.height.toFloat()
        val scale = minOf(vw / boxSpaceW, vh / boxSpaceH)
        val offsetX = (vw - boxSpaceW * scale) / 2f
        val offsetY = (vh - boxSpaceH * scale) / 2f
        return (bx * scale + offsetX) to (by * scale + offsetY)
    }

    fun polygonPath(outline: DiagramPartOutline): Path = Path().apply {
        for ((index, vertex) in outline.polygon.withIndex()) {
            val (x, y) = bitmapToView(vertex.x, vertex.y)
            if (index == 0) moveTo(x, y) else lineTo(x, y)
        }
        close()
    }

    fun viewToBitmap(vx: Float, vy: Float): Pair<Float, Float> {
        val vw = viewSize.width.toFloat()
        val vh = viewSize.height.toFloat()
        val scale = minOf(vw / boxSpaceW, vh / boxSpaceH)
        val offsetX = (vw - boxSpaceW * scale) / 2f
        val offsetY = (vh - boxSpaceH * scale) / 2f
        return ((vx - offsetX) / scale) to ((vy - offsetY) / scale)
    }

    Box(
        modifier = modifier
            .clipToBounds()
            .onSizeChanged { viewSize = it }
            .pointerInput(diagramBboxes, partOutlines, bboxScale, viewSize, zoom, panX, panY) {
                fun hitPart(tapX: Float, tapY: Float): Int? {
                    if (viewSize == IntSize.Zero) return null
                    // graphicsLayer scales around the viewport center, then translates.
                    // Undo that same pivot before mapping the fitted image to sidecar pixels.
                    val cx = viewSize.width / 2f
                    val cy = viewSize.height / 2f
                    val ux = (tapX - cx - panX) / zoom + cx
                    val uy = (tapY - cy - panY) / zoom + cy
                    val (bx, by) = viewToBitmap(ux, uy)
                    return hitSidecarPart(bx, by, partOutlines, diagramBboxes, zoom)
                }
                detectTapGestures(
                    onTap = { tap ->
                        val hit = hitPart(tap.x, tap.y)
                        if (hit != null) {
                            onTapPart(hit)
                        } else {
                            onTapEmpty?.invoke()
                        }
                    },
                    onLongPress = { tap ->
                        val hit = hitPart(tap.x, tap.y)
                        if (hit != null) onLongPressPart(hit)
                    }
                )
            }
            .transformable(state = transformState)
    ) {
        Box(Modifier.fillMaxSize().hazeSource(partInfoHazeState)) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = zoom
                        scaleY = zoom
                        translationX = panX
                        translationY = panY
                    }
            ) {
                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = "Sheet diagram",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Fit,
                    alignment = UiAlignment.Center,
                    colorFilter = if (invertSheetBitmap) ColorFilter.colorMatrix(SHEET_BITMAP_INVERSION_COLOR_MATRIX) else null,
                    filterQuality = FilterQuality.None
                )

                // Faint red wash over every bad part, so they stay visible without a tap.
                if (badPartNumbers.isNotEmpty() && viewSize != IntSize.Zero) {
                    val badFill = KKCThemeColors.statusColors.bad.copy(alpha = 0.22f)
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        for (badNumber in badPartNumbers) {
                            if (badNumber == selectedPartNumber) continue
                            val outlines = partOutlines[badNumber]?.takeIf { it.isNotEmpty() }
                                ?: diagramBboxes[badNumber]?.map { DiagramPartOutline(it) }
                                ?: continue
                            val pad = if (partOutlines[badNumber].isNullOrEmpty()) 12f else 2f
                            for (outline in outlines) {
                                if (outline.polygon.isNotEmpty()) {
                                    drawPath(polygonPath(outline), color = badFill)
                                    continue
                                }
                                val box = outline.bounds
                                val (vLeft, vTop) = bitmapToView(box.left.toFloat(), box.top.toFloat())
                                val (vRight, vBottom) = bitmapToView(box.right.toFloat(), box.bottom.toFloat())
                                drawRect(
                                    color = badFill,
                                    topLeft = Offset(vLeft - pad, vTop - pad),
                                    size = Size(vRight - vLeft + pad * 2, vBottom - vTop + pad * 2)
                                )
                            }
                        }
                    }
                }

                // Highlight overlay for selected part; transformed together with image.
                val statusColors = KKCThemeColors.statusColors
                val selOutlines = selectedPartNumber?.let { partOutlines[it] }
                val selection = selOutlines?.takeIf { it.isNotEmpty() }
                    ?: selectedPartNumber?.let { diagramBboxes[it]?.map { box -> DiagramPartOutline(box) } }
                if (!selection.isNullOrEmpty() && viewSize != IntSize.Zero) {
                    // Outlines already span the whole part; only label boxes need breathing room.
                    val pad = if (!selOutlines.isNullOrEmpty()) 2f else 12f
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        // The graphics layer scales the canvas; keep the visible line 6px wide.
                        val outlineWidth = 6f / zoom
                        for (outline in selection) {
                            if (outline.polygon.isNotEmpty()) {
                                val path = polygonPath(outline)
                                drawPath(path, color = statusColors.skip.copy(alpha = 0.40f))
                                drawPath(path, color = statusColors.bad, style = Stroke(width = outlineWidth, join = StrokeJoin.Round))
                                continue
                            }
                            val selBbox = outline.bounds
                            val (vLeft, vTop) = bitmapToView(selBbox.left.toFloat(), selBbox.top.toFloat())
                            val (vRight, vBottom) = bitmapToView(selBbox.right.toFloat(), selBbox.bottom.toFloat())
                            val highlightBounds = Rect(vLeft - pad - 3f, vTop - pad - 3f,
                                vRight + pad + 3f, vBottom + pad + 3f)
                            // Stroke is centered on its path: move it out by half its width
                            // so its inner edge follows the outermost highlight fill.
                            val outlineBounds = highlightBounds.inflate(outlineWidth / 2f)
                            drawRect(
                                color = statusColors.skip.copy(alpha = 0.40f),
                                topLeft = highlightBounds.topLeft,
                                size = highlightBounds.size
                            )
                            drawRect(
                                color = statusColors.skipBorder.copy(alpha = 0.33f),
                                topLeft = Offset(vLeft - pad, vTop - pad),
                                size = Size(vRight - vLeft + pad * 2, vBottom - vTop + pad * 2)
                            )
                            drawRect(
                                color = statusColors.bad,
                                topLeft = outlineBounds.topLeft,
                                size = outlineBounds.size,
                                style = Stroke(width = outlineWidth)
                            )
                        }
                    }
                }
            }
            if (markupStrokes.isNotEmpty()) {
                PdfMarkupOverlay(
                    modifier = Modifier.fillMaxSize(),
                    viewportState = viewportState,
                    pageAspectRatio = bitmap.width.toFloat() / bitmap.height.toFloat(),
                    activeStrokes = markupStrokes,
                    inputEnabled = false,
                    activeTool = DrawingTool.PEN,
                    activeColor = Color.Red,
                    activeThickness = 4f,
                    allowFingerDrawing = false,
                    onStylusButtonEraserChanged = {},
                    onStrokeAdded = {},
                    onStrokeErased = {}
                )
            }
        }
        val selectedPart = parts.firstOrNull { it.number == selectedPartNumber }
        if (selectedPart != null && viewSize != IntSize.Zero) {
            fun OcrBoxMetadata.previewBounds(): Rect {
                val (left, top) = bitmapToView(left.toFloat(), top.toFloat())
                val (right, bottom) = bitmapToView(right.toFloat(), bottom.toFloat())
                val cx = viewSize.width / 2f
                val cy = viewSize.height / 2f
                return Rect((left - cx) * zoom + cx + panX, (top - cy) * zoom + cy + panY,
                    (right - cx) * zoom + cx + panX, (bottom - cy) * zoom + cy + panY)
            }
            val bounds = (diagramBboxes.keys + partOutlines.keys).associateWith { number ->
                partOutlines[number]?.takeIf { it.isNotEmpty() }.orEmpty()
                    .map { it.bounds }
                    .ifEmpty { diagramBboxes[number].orEmpty() }.map { it.previewBounds() }
            }
            val viewport = Rect(0f, 0f, viewSize.width.toFloat(), viewSize.height.toFloat())
            val selectedBounds = bounds[selectedPart.number].orEmpty()
            // A double-sided sheet can show two copies of a part. Keep the same copy
            // as the anchor while zooming rather than switching by visible area each frame.
            val anchorIndex = remember(selectedPart.number, partOutlines, diagramBboxes, viewSize) {
                selectedBounds.indices.maxByOrNull { index ->
                    val visible = selectedBounds[index].intersect(viewport)
                    visible.width.coerceAtLeast(0f) * visible.height.coerceAtLeast(0f)
                }
            }
            val anchor = anchorIndex?.let { selectedBounds.getOrNull(it) }
            SheetPartInfoPopup(selectedPart, anchor, bounds.values.flatten(), viewSize, partInfoHazeState)
        }
        if (onRenestBadParts != null) {
            RenestBadPartsButton(partInfoHazeState, onRenestBadParts, Modifier.align(Alignment.TopStart).padding(6.dp))
        }
    }
}


@Composable
private fun SheetLoadingPlaceholder(modifier: Modifier = Modifier) {
    val shimmer = rememberInfiniteTransition(label = "sheetLoading")
    val pulseAlpha by shimmer.animateFloat(
        initialValue = 0.45f,
        targetValue = 0.8f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 700),
            repeatMode = RepeatMode.Reverse
        ),
        label = "sheetLoadingAlpha"
    )
    Box(
        modifier = modifier
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f))
            .padding(16.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(0.86f),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(18.dp)
                    .background(
                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = pulseAlpha),
                        shape = MaterialTheme.shapes.small
                    )
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.78f)
                    .height(14.dp)
                    .background(
                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = pulseAlpha * 0.9f),
                        shape = MaterialTheme.shapes.small
                    )
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp)
                    .background(
                        MaterialTheme.colorScheme.surface.copy(alpha = pulseAlpha * 0.45f),
                        shape = MaterialTheme.shapes.medium
                    )
            )
        }
    }
}


/** Vertical nudges (px) a newly selected part row makes before settling, up and down then rest. */
private val PART_ROW_WIGGLE_TARGETS_PX = listOf(-7f, 6f, -4f, 2.5f, -1f, 0f)

@Composable
@OptIn(ExperimentalFoundationApi::class)
internal fun PartsTable(
    parts: List<Part>,
    badParts: Set<Int>,
    draftBadParts: Set<Int>,
    summary: List<Pair<String, Int>>,
    isDarkTheme: Boolean,
    selectedPartType: String?,
    onSelectPartType: (String) -> Unit,
    selectedPartNumber: Int?,
    picks: XilogPartPicks,
    sortColumn: SortColumn,
    sortDirection: SortDirection,
    onSortChange: (SortColumn) -> Unit,
    numberColDp: Float,
    widthColDp: Float,
    lengthColDp: Float,
    nameWeight: Float,
    cabColDp: Float,
    roomColDp: Float,
    onResizeNumber: (Float) -> Unit,
    onResizeWidth: (Float) -> Unit,
    onResizeLength: (Float) -> Unit,
    onResizeNameWeight: (Float) -> Unit,
    onResizeCab: (Float) -> Unit,
    onResizeRoom: (Float) -> Unit,
    modifier: Modifier = Modifier,
    onPartClick: (Part) -> Unit,
    onPartLongPress: (Part) -> Unit,
    onToggleBadPart: (Part) -> Unit,
    /** Narrow pane (landscape, left of the sheet): no Room column, the room runs under the name. */
    compact: Boolean = false,
    actionsEnabled: Boolean = true
) {
    val actionColWidth = 40.dp
    var initialLoadComplete by remember(parts) { mutableStateOf(false) }
    LaunchedEffect(parts) {
        delay(300)
        initialLoadComplete = true
    }
    Column(modifier = modifier) {
        Row(
            // No horizontalScroll here: KKCSlidingTabRow scrolls itself, and nesting two
            // horizontal scrollers gives the inner one infinite max width (crash).
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (summary.isNotEmpty()) {
                val summaryPill = rememberKKCPillStyle()
                KKCPillContainer(style = summaryPill) {
                    KKCSlidingTabRow(
                        items = summary.map { (name, count) ->
                            KKCTabItem(
                                label = "$name ($count)",
                                isSelected = actionsEnabled && selectedPartType == name,
                                enabled = actionsEnabled,
                                onClick = { onSelectPartType(name) }
                            )
                        }
                    )
                }
            }
        }

        // Fixed width for the marker column — not resizable.
        val rotColWidth = if (compact) 14.dp else 20.dp
        // Compact (landscape, beside the sheet): fixed narrow columns and gaps so the sheet preview
        // gets the width; the saved portrait column widths are left alone.
        val numW = if (compact) 26.dp else numberColDp.dp
        val widthW = if (compact) 50.dp else widthColDp.dp
        val lengthW = if (compact) 50.dp else lengthColDp.dp
        val cabW = if (compact) 26.dp else cabColDp.dp
        val gap = if (compact) 8.dp else 16.dp
        val outerPad = if (compact) 8.dp else 16.dp
        val dimStyle = if (compact) DimensionTextStyle.copy(fontSize = 12.sp) else DimensionTextStyle

        // Only parts flagged bad (submitted or draft), keeping the current sort order.
        var badOnly by rememberSaveable { mutableStateOf(false) }
        val shownParts = remember(parts, badOnly, badParts, draftBadParts) {
            if (badOnly) parts.filter { it.number in badParts || it.number in draftBadParts } else parts
        }

        // Selecting a part (e.g. by tapping the sheet diagram) scrolls its row into view if needed,
        // then nudges it up and down briefly so the eye finds it.
        val listState = rememberLazyListState()
        val wiggleY = remember { Animatable(0f) }
        val animationsDisabled = LocalLowEndMode.current.animationsDisabled
        suspend fun scrollToPart(number: Int): Boolean {
            val index = shownParts.indexOfFirst { it.number == number }
            if (index < 0) return false
            val info = listState.layoutInfo
            val row = info.visibleItemsInfo.firstOrNull { it.index == index }
            if (row == null || !isListItemFullyVisible(row.offset, row.size, info.viewportStartOffset, info.viewportEndOffset)) {
                // Leave a little context above the row instead of pinning it to the top edge.
                val context = (info.viewportEndOffset - info.viewportStartOffset) / 4
                if (animationsDisabled) listState.scrollToItem(index, -context)
                else listState.animateScrollToItem(index, -context)
            }
            return true
        }
        LaunchedEffect(picks, picks.latest) { picks.latest?.let { scrollToPart(it) } }
        LaunchedEffect(selectedPartNumber, shownParts) {
            val selected = selectedPartNumber ?: return@LaunchedEffect
            if (scrollToPart(selected) && !animationsDisabled) {
                for (target in PART_ROW_WIGGLE_TARGETS_PX) {
                    wiggleY.animateTo(target, tween(durationMillis = 280))
                }
            }
        }

        // Sort header as a sliding pill: the pill sits behind the sorted column and slides to a
        // newly tapped one. Items are the table's own column widths and the resize handles sit
        // between them, so the header stays aligned with the rows below.
        val headerPill = rememberKKCPillStyle()
        KKCPillContainer(
            style = headerPill,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = outerPad, vertical = 4.dp)
        ) {
            val columns = listOfNotNull(
                Triple(SortColumn.NUMBER, "#", onResizeNumber),
                Triple(SortColumn.WIDTH, "Width", onResizeWidth),
                Triple(SortColumn.LENGTH, "Length", onResizeLength),
                Triple(SortColumn.NAME, "Name", onResizeNameWeight),
                Triple(SortColumn.CAB, "Cab", onResizeCab),
                if (compact) null else Triple(SortColumn.ROOM, "Room", onResizeRoom)
            )
            fun arrow(col: SortColumn) = if (sortColumn != col) "" else when (sortDirection) {
                SortDirection.ASC -> " ▲"
                SortDirection.DESC -> " ▼"
                SortDirection.NONE -> ""
            }
            KKCSlidingTabRow(
                items = columns.map { (col, title, _) ->
                    KKCTabItem(
                        label = title + arrow(col),
                        isSelected = actionsEnabled && sortColumn == col,
                        enabled = actionsEnabled,
                        onClick = { onSortChange(col) },
                        // "#" also spans the marker column, so its "*" header is under the pill too.
                        prefix = if (col == SortColumn.NUMBER) { color ->
                            Text(
                                "*",
                                modifier = Modifier.width(rotColWidth),
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                textAlign = TextAlign.Center,
                                color = color.copy(alpha = color.alpha * 0.6f)
                            )
                        } else null,
                        width = when (col) {
                            SortColumn.NUMBER -> rotColWidth + numW
                            SortColumn.WIDTH -> widthW
                            SortColumn.LENGTH -> lengthW
                            SortColumn.CAB -> cabW
                            SortColumn.ROOM -> roomColDp.dp
                            SortColumn.NAME -> null
                        },
                        weight = if (col == SortColumn.NAME) nameWeight else null
                    )
                },
                modifier = Modifier.fillMaxWidth(),
                scrollable = false,
                height = 40.dp,
                edgePadding = 12.dp,
                itemPadding = 0.dp,
                itemAlignment = Alignment.CenterStart,
                pillOutset = 6.dp,
                separator = { index -> ResizeHandle(onDrag = columns[index].third, width = gap) },
                trailing = {
                    // Bad-parts filter, in the rows' flag column.
                    val badColor = KKCThemeColors.statusColors.bad
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .width(actionColWidth)
                            .height(32.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (actionsEnabled && badOnly) badColor else Color.Transparent)
                            .clickable(enabled = actionsEnabled) { badOnly = !badOnly }
                    ) {
                        Icon(
                            Icons.Default.Warning,
                            contentDescription = if (badOnly) "Show all parts" else "Show only bad parts",
                            tint = when {
                                !actionsEnabled -> headerPill.unselectedText.copy(alpha = 0.38f)
                                badOnly -> contrastOn(badColor)
                                else -> headerPill.unselectedText.copy(alpha = 0.6f)
                            },
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            )
        }

        if (badOnly && shownParts.isEmpty()) {
            Text(
                "No bad parts on this sheet",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 28.dp, vertical = 16.dp)
            )
        }

        LazyColumn(state = listState, contentPadding = PaddingValues(bottom = appNavBottomPadding(160.dp))) {
            itemsIndexed(items = shownParts, key = { _, part -> part.number }) { rowIndex, part ->
                val isBad = part.number in badParts
                val isDraft = part.number in draftBadParts
                val isSelected = part.number == selectedPartNumber
                val isPicked = part.number in picks.parts
                val zebra = kkcZebraTint(rowIndex)

                val baseColor = when {
                    isBad -> KKCThemeColors.statusColors.bad.copy(alpha = 0.12f)
                    isDraft -> KKCThemeColors.statusColors.skip.copy(alpha = 0.12f)
                    isPicked -> MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
                    isSelected -> MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.75f)
                    else -> zebra
                }
                val opaqueBackgroundColor = if (baseColor.alpha < 1f) {
                    baseColor.compositeOver(MaterialTheme.colorScheme.surface)
                } else {
                    baseColor
                }

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = opaqueBackgroundColor,
                    // Selection border wins over bad/draft so a selected flagged row is still visibly selected;
                    // its fill keeps the flag tint.
                    // Picked rows use the same colour as the picked parts on the code preview.
                    border = if (isPicked) {
                        BorderStroke(3.dp, MaterialTheme.colorScheme.primary)
                    } else if (isSelected) {
                        BorderStroke(3.dp, MaterialTheme.colorScheme.tertiary)
                    } else {
                        BorderStroke(
                            1.dp,
                            when {
                                isBad -> KKCThemeColors.statusColors.bad.copy(alpha = 0.4f)
                                isDraft -> KKCThemeColors.statusColors.skip.copy(alpha = 0.4f)
                                else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                            }
                        )
                    },
                    shadowElevation = 2.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = outerPad, vertical = 4.dp)
                        .animateEntrance(rowIndex, initialLoadComplete)
                        .graphicsLayer { translationY = if (isSelected) wiggleY.value else 0f }
                ) {
                    Row(
                        modifier = Modifier
                            .semantics { selected = isPicked || isSelected }
                            .combinedClickable(
                                enabled = actionsEnabled,
                                onClick = { onPartClick(part) },
                                onLongClick = { onPartLongPress(part) }
                            )
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Rotation and banding markers share the same fixed-width column.
                        // Spacers after each data cell match the 16dp ResizeHandle gaps in the header,
                        // keeping all columns aligned.
                        PartMarkers(
                            rotated = part.rotated,
                            banding = part.banding,
                            modifier = Modifier.width(rotColWidth)
                        )
                        Text("${part.number}", Modifier.width(numW), style = dimStyle)
                        Spacer(Modifier.width(gap))
                        Text("${part.width}", Modifier.width(widthW), style = dimStyle)
                        Spacer(Modifier.width(gap))
                        Text("${part.length}", Modifier.width(lengthW), style = dimStyle)
                        Spacer(Modifier.width(gap))
                        if (compact) {
                            Column(Modifier.weight(nameWeight)) {
                                Text(part.name, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                if (part.room.isNotBlank()) {
                                    Text(
                                        part.room,
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        } else {
                            Text(part.name, Modifier.weight(nameWeight), fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Spacer(Modifier.width(gap))
                        Text("${part.cabNumber}", Modifier.width(cabW), fontSize = 13.sp)
                        Spacer(Modifier.width(gap))
                        if (!compact) {
                            Text(part.room, Modifier.width(roomColDp.dp), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Spacer(Modifier.width(16.dp))
                        }

                        IconButton(
                            onClick = { onToggleBadPart(part) },
                            enabled = actionsEnabled,
                            modifier = Modifier
                                .width(actionColWidth)
                                .height(32.dp)
                        ) {
                            Icon(
                                Icons.Default.Warning,
                                contentDescription = if (isBad) "Unflag part" else "Flag bad part",
                                tint = when {
                                    !actionsEnabled -> androidx.compose.material3.LocalContentColor.current
                                    isBad -> KKCThemeColors.statusColors.bad
                                    isDraft -> KKCThemeColors.statusColors.skip
                                    // The outline tint disappears into the picked fill.
                                    isPicked -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                                    else -> MaterialTheme.colorScheme.outlineVariant
                                },
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun PartMarkers(
    rotated: Boolean,
    banding: String?,
    modifier: Modifier = Modifier,
    rotationColor: Color = Color(0xFFE65100),
    bandingColor: Color = MaterialTheme.colorScheme.primary
) {
    val markers = partMarkers(rotated, banding)
    if (markers.isEmpty()) {
        Spacer(modifier = modifier)
        return
    }

    Box(
        modifier = modifier.height(24.dp),
        contentAlignment = Alignment.Center
    ) {
        if (PartMarker.Banding in markers) {
            Icon(
                imageVector = StationEdgeBanderIcon,
                contentDescription = "Edge banding",
                tint = bandingColor,
                modifier = Modifier.size(22.dp)
            )
        }
        if (PartMarker.Rotation in markers) {
            Text(
                "*",
                modifier = Modifier
                    .semantics { contentDescription = "Rotated" }
                    .align(Alignment.TopEnd)
                    .offset(x = 1.dp, y = (-5).dp),
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                lineHeight = 13.sp,
                color = rotationColor
            )
        }
    }
}

internal enum class PartMarker {
    Rotation,
    Banding
}

internal fun partMarkers(rotated: Boolean, banding: String?): List<PartMarker> = buildList {
    if (rotated) add(PartMarker.Rotation)
    if (!banding.isNullOrBlank()) add(PartMarker.Banding)
}



private fun formatSheetDimensions(dimensions: List<Double>?): String? {
    if (dimensions == null || dimensions.size < 2) return null
    fun fmt(value: Double): String =
        if (value == value.toLong().toDouble()) value.toLong().toString() else value.toString()
    return "${fmt(dimensions[0])} × ${fmt(dimensions[1])}"
}

private fun getSegmentShape(index: Int, count: Int, cornerRadius: androidx.compose.ui.unit.Dp): androidx.compose.ui.graphics.Shape {
    return when {
        count <= 1 -> androidx.compose.foundation.shape.RoundedCornerShape(cornerRadius)
        index == 0 -> androidx.compose.foundation.shape.RoundedCornerShape(topStart = cornerRadius, bottomStart = cornerRadius)
        index == count - 1 -> androidx.compose.foundation.shape.RoundedCornerShape(topEnd = cornerRadius, bottomEnd = cornerRadius)
        else -> androidx.compose.foundation.shape.RoundedCornerShape(0.dp)
    }
}
