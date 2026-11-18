package com.kkc.sheettracker.ui.hardwoods

import com.kkc.sheettracker.ui.components.AppContentScaffold
import com.kkc.sheettracker.ui.components.appNavBottomPadding
import com.kkc.sheettracker.ui.components.rememberLazySectionExpansions

import androidx.compose.foundation.ExperimentalFoundationApi
import com.kkc.sheettracker.ui.theme.LocalKKCIsDarkTheme
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.BorderStroke
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.Spring
import androidx.compose.material.icons.Icons
import com.kkc.sheettracker.ui.components.icons.ViewerContinuousIcon
import com.kkc.sheettracker.ui.components.icons.ViewerSinglePageIcon
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.ArrowDropUp
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.SecondaryScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import com.kkc.sheettracker.data.ClockInState
import com.kkc.sheettracker.data.cvjob.CvJobDoorPreviews
import com.kkc.sheettracker.data.cvjob.DOOR_ASSEMBLY_PROGRESS_DOC_TYPE
import com.kkc.sheettracker.data.cvjob.loadCvJobDoorPreviews
import com.kkc.sheettracker.data.cvjob.CvJobWings
import com.kkc.sheettracker.data.cvjob.CvWingGeometry
import com.kkc.sheettracker.viewer3d.WingViewerScreen
import com.kkc.sheettracker.data.cvjob.loadCvJobWings
import com.kkc.sheettracker.ui.components.rememberCvJobViewerSnapshot
import com.kkc.sheettracker.ui.components.icons.SpecialtyDoorPanelsIcon
import com.kkc.sheettracker.ui.doorpreview.DoorAssemblyList
import com.kkc.sheettracker.ui.doorpreview.doorAssemblyDoors
import com.kkc.sheettracker.ui.doorpreview.doorAssemblyDoneCounts
import com.kkc.sheettracker.ui.doorpreview.filterDoorAssemblyDoors
import com.kkc.sheettracker.ui.components.NavBarSearchDecoration
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.text.input.TextFieldValue
import com.kkc.sheettracker.ui.components.ClockInButton
import com.kkc.sheettracker.ui.components.icons.HardwoodsBoardStockIcon
import com.kkc.sheettracker.ui.components.icons.HardwoodsRipIcon
import com.kkc.sheettracker.ui.components.icons.ReferenceAssemblyIcon
import com.kkc.sheettracker.ui.components.icons.ReferencePlansIcon
import com.kkc.sheettracker.ui.components.icons.ReferenceView3DIcon
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.FilledTonalIconToggleButton
import com.kkc.sheettracker.ui.components.LocalKKCSideHeader
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.ui.graphics.Color
import com.kkc.sheettracker.ui.components.KKCPillAccent
import com.kkc.sheettracker.ui.components.KKCPillContainer
import com.kkc.sheettracker.ui.components.KKCPillTrack
import com.kkc.sheettracker.ui.components.KKCPillOption
import com.kkc.sheettracker.ui.components.KKCSlidingPillRow
import com.kkc.sheettracker.ui.components.KKCSlidingTabRow
import com.kkc.sheettracker.ui.components.KKCTabItem
import com.kkc.sheettracker.ui.components.kkcPillIndicator
import com.kkc.sheettracker.ui.components.rememberKKCPillStyle
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.zIndex
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kkc.sheettracker.BuildConfig
import com.kkc.sheettracker.data.AdminSyncConfig
import com.kkc.sheettracker.data.HardwoodDocuments
import com.kkc.sheettracker.data.HardwoodsProgressStore
import com.kkc.sheettracker.data.unified.UnifiedMetadataEngineRegistry
import com.kkc.sheettracker.data.HardwoodsRepository
import com.kkc.sheettracker.data.HardwoodsScanCoordinator
import com.kkc.sheettracker.data.JobRepository
import com.kkc.sheettracker.data.HiddenMaterialsClientBinding
import com.kkc.sheettracker.data.HiddenMaterialsLifecycleGate
import com.kkc.sheettracker.data.HiddenMaterialsLiveClient
import com.kkc.sheettracker.data.HiddenMaterialsRepository
import com.kkc.sheettracker.data.HiddenMaterialsRequestStore
import com.kkc.sheettracker.data.HiddenMaterialsStateStore
import com.kkc.sheettracker.data.HiddenMaterialsVisibilityPreferencesStore
import com.kkc.sheettracker.data.isHiddenIn
import com.kkc.sheettracker.data.PdfMarkupStore
import com.kkc.sheettracker.data.SheetRipProgressStore
import com.kkc.sheettracker.data.filterDoorCutRowsToSheets
import com.kkc.sheettracker.data.loadHardwoodsCutlistIndexRawJson
import com.kkc.sheettracker.data.parseDoorCutUnitTypeMetadata
import com.kkc.sheettracker.data.resolveSheetRipTallyState
import com.kkc.sheettracker.data.submitHiddenMaterialsAction
import com.kkc.sheettracker.data.models.HardwoodCutlistRow
import com.kkc.sheettracker.data.models.HardwoodDocType
import com.kkc.sheettracker.data.models.HardwoodJob
import com.kkc.sheettracker.data.models.HardwoodRowProgress
import com.kkc.sheettracker.data.models.HiddenMaterialsDocument
import com.kkc.sheettracker.data.models.HardwoodRowRevisionState
import com.kkc.sheettracker.data.models.HardwoodRevisionHistory
import com.kkc.sheettracker.data.models.HardwoodTotalsBlock
import com.kkc.sheettracker.data.models.HiddenMaterialsMode
import com.kkc.sheettracker.data.models.ReferenceDocType
import com.kkc.sheettracker.data.models.CabinetSheetIndex
import com.kkc.sheettracker.data.models.BoardStockRow
import com.kkc.sheettracker.data.models.BoardStockSource
import com.kkc.sheettracker.ui.components.AdaptiveSplitLayout
import com.kkc.sheettracker.ui.components.DEFAULT_FIRST_WEIGHT
import com.kkc.sheettracker.ui.components.LocalNavBarDecoration
import com.kkc.sheettracker.ui.components.headerBackground
import com.kkc.sheettracker.ui.components.KKCTopAppBar
import com.kkc.sheettracker.ui.components.ChangedBadge
import com.kkc.sheettracker.ui.components.ProgressPill
import com.kkc.sheettracker.ui.components.ProgressState
import com.kkc.sheettracker.ui.components.RevisionBadge
import com.kkc.sheettracker.ui.components.SectionProgressHeader
import com.kkc.sheettracker.ui.theme.DimensionTextStyle
import com.kkc.sheettracker.ui.theme.KKCThemeColors
import com.kkc.sheettracker.ui.theme.kkcZebraTint
import com.kkc.sheettracker.ui.theme.KKCStatusColors
import com.kkc.sheettracker.ui.markup.PdfMarkupToolState
import com.kkc.sheettracker.ui.markup.rememberPdfMarkupToolState
import com.kkc.sheettracker.ui.viewer.UnifiedReferenceViewer
import com.kkc.sheettracker.ui.viewer.UnifiedVirtualPageMapping
import com.kkc.sheettracker.ui.viewer.UnifiedVirtualPageSource
import com.kkc.sheettracker.ui.viewer.buildPlanViewLabelsFromPageToRoom
import com.kkc.sheettracker.ui.viewer.extractRoomDisplayName
import com.kkc.sheettracker.ui.viewer.sanitizeVirtualAssemblyData
import com.kkc.sheettracker.viewer3d.Model3DPane
import com.kkc.sheettracker.viewer3d.ViewerServer
import com.kkc.sheettracker.data.loadAdminBoardStock
import com.kkc.sheettracker.data.handoffFlagRef
import com.kkc.sheettracker.ui.handoff.HandoffItemUi
import com.kkc.sheettracker.ui.handoff.HandoffTruckChip
import com.kkc.sheettracker.ui.handoff.rememberHandoffFlags
import com.kkc.sheettracker.data.models.AdminBoardStockItem
import com.kkc.sheettracker.data.MoldingLibraryRepository
import com.kkc.sheettracker.data.models.MoldingLibraryItem
import com.kkc.sheettracker.ui.standards.MoldingDetailOverlay
import com.kkc.sheettracker.ui.standards.rememberSvgImageLoader
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.max

private data class HardwoodsPartSection(
    val material: String,
    val pagesLabel: String,
    val rows: List<HardwoodCutlistRow>
)

private data class VisibleHardwoodsPartSection(
    val section: HardwoodsPartSection,
    val rows: List<HardwoodCutlistRow>,
    val hidden: Boolean
)

internal data class HardwoodsLazyRowEntry(
    val key: String,
    val row: HardwoodCutlistRow
)

internal data class CompletedRemovedHardwoodsRow(
    val row: HardwoodCutlistRow,
    val doneCount: Int
)

/**
 * Display-only rows removed by the most recent cutlist revision. Keeping them
 * separate from the active index means they cannot affect production totals or
 * create new tracker actions, while their prior completion remains visible.
 */
internal fun completedRemovedRowsForDocument(
    history: HardwoodRevisionHistory?,
    docType: HardwoodDocType,
    progressByRow: Map<Pair<String, String>, HardwoodRowProgress>,
    batchId: String = ""
): List<CompletedRemovedHardwoodsRow> {
    val currentRevision = history?.currentRevision ?: return emptyList()
    val revision = history.revisions.lastOrNull { it.revision == currentRevision }
        ?: return emptyList()
    return revision.removed.mapNotNull { snapshot ->
        if (snapshot.docType != docType.name || snapshot.rowId.isBlank()) return@mapNotNull null
        // Metadata row ids are "cv:<batchId>:..."; another batch's removed rows are not this batch's.
        if (batchId.isNotBlank() && !snapshot.rowId.startsWith("cv:$batchId:")) return@mapNotNull null
        val qty = snapshot.qty.coerceAtLeast(0)
        val doneCount = progressByRow[docType.name to snapshot.rowId]?.doneCount ?: 0
        if (qty <= 0 || doneCount < qty) return@mapNotNull null
        CompletedRemovedHardwoodsRow(
            row = HardwoodCutlistRow(
                rowId = snapshot.rowId,
                page = snapshot.page,
                rowOrdinal = snapshot.rowOrdinal,
                qty = qty,
                material = snapshot.material,
                description = snapshot.description,
                width = snapshot.width,
                length = snapshot.length,
                cabinets = snapshot.cabinets,
                rawCabinetText = snapshot.cabinets.joinToString(", ")
            ),
            doneCount = doneCount
        )
    }
}

internal data class BoardStockLazyRowEntry(
    val key: String,
    val row: BoardStockRow,
    val isLast: Boolean
)

internal data class AdminBoardStockLazyRowEntry(
    val key: String,
    val item: AdminBoardStockItem,
    val isLast: Boolean
)

private data class HardwoodsRowUiModel(
    val row: HardwoodCutlistRow,
    val normalizedCabs: List<String>,
    val isMultiCab: Boolean,
    val widthKey: String,
    val cabDisplayText: String
)

private data class HardwoodsSectionProgress(
    val donePieces: Int,
    val totalPieces: Int
) {
    val fraction: Float
        get() = if (totalPieces <= 0) 0f else donePieces.toFloat() / totalPieces.toFloat()
}

private enum class HardwoodsJumpTarget {
    ASSEMBLY,
    PLANS,
    THREE_D
}

internal fun hardwoodsListBottomScrollPadding() = 200.dp

/** Part sizes on cut list rows: the mono dimension style, saw-readable. */
internal val HardwoodsRowDimensionStyle = DimensionTextStyle.copy(
    fontSize = 18.sp,
    lineHeight = 22.sp,
    fontWeight = FontWeight.Bold
)

/** Landscape split: the cut list's share of the width (the PDF gets the rest). */
internal const val HardwoodsLandscapeListWeight = 0.45f

internal data class HardwoodsTabCount(val done: Int, val total: Int)

/**
 * Parts done / to cut per cut-list type, for its document tab: every batch of that type, skipped
 * rows and (unless shown) hidden materials left out -- the same parts the list itself counts.
 */
internal fun hardwoodsDocTabCounts(
    documents: List<com.kkc.sheettracker.data.models.HardwoodDocumentIndex>,
    rowProgress: Map<Pair<String, String>, HardwoodRowProgress>,
    isHidden: (docType: String, material: String) -> Boolean = { _, _ -> false }
): Map<HardwoodDocType, HardwoodsTabCount> =
    documents.groupBy { it.docType }.mapValues { (docType, docs) ->
        var done = 0
        var total = 0
        docs.forEach { doc ->
            doc.rows.forEach { row ->
                if (isHidden(docType.name, row.material.orEmpty())) return@forEach
                val progress = rowProgress[docType.name to row.rowId]
                if (progress?.skipped == true) return@forEach
                val qty = row.qty.coerceAtLeast(0)
                total += qty
                done += (progress?.doneCount ?: 0).coerceIn(0, qty)
            }
        }
        HardwoodsTabCount(done, total)
    }

/** "4/10", "✓ 2/2" when finished, or null when there is nothing to count. */
internal fun hardwoodsTabCountLabel(count: HardwoodsTabCount?): String? = when {
    count == null || count.total <= 0 -> null
    count.done >= count.total -> "✓ ${count.done}/${count.total}"
    else -> "${count.done}/${count.total}"
}

/** Short document tab names, so every tab fits without scrolling sideways. */
internal fun HardwoodDocType.tabLabel(): String = when (this) {
    HardwoodDocType.FACE_FRAME_CUT_LIST -> "Face Frame"
    HardwoodDocType.NAILER_CUT_LIST -> "Nailer"
    HardwoodDocType.DOOR_CUT_LIST -> "Doors"
    HardwoodDocType.CLOSET_ROD_CUT_LIST -> "Closet Rod"
    HardwoodDocType.DOOR_LIST -> "Door List"
}

internal fun hardwoodsLazyRowEntries(
    docTypeName: String,
    sectionKey: String,
    rows: List<HardwoodCutlistRow>
): List<HardwoodsLazyRowEntry> = rows.mapIndexed { index, row ->
    HardwoodsLazyRowEntry(
        key = "$docTypeName|$sectionKey|${row.rowId}:$index",
        row = row
    )
}

internal fun boardStockLazyRowEntries(
    sourceKey: String,
    material: String,
    rows: List<BoardStockRow>
): List<BoardStockLazyRowEntry> = rows.mapIndexed { index, row ->
    BoardStockLazyRowEntry(
        key = "rip-row:$sourceKey:$material:${row.stableKey.ifBlank { index.toString() }}",
        row = row,
        isLast = index == rows.lastIndex
    )
}

internal fun adminBoardStockLazyRowEntries(
    material: String,
    items: List<AdminBoardStockItem>
): List<AdminBoardStockLazyRowEntry> = items.mapIndexed { index, item ->
    AdminBoardStockLazyRowEntry(
        key = "admin-rip-row:$material:${item.id}",
        item = item,
        isLast = index == items.lastIndex
    )
}

internal fun isCrownAdminBoardStockItem(item: AdminBoardStockItem): Boolean =
    item.type.equals("crown", ignoreCase = true) ||
        item.moldingId?.startsWith("crown:", ignoreCase = true) == true

internal fun hardwoodsBoardStockUnitLabel(item: AdminBoardStockItem): String? =
    if (!isCrownAdminBoardStockItem(item)) null
    else if (item.mode.equals("sheet", ignoreCase = true)) "Sheet"
    else "BD FT"

internal fun showsHardwoodsBoardStockTallyControls(
    item: AdminBoardStockItem,
    isSawRipEntry: Boolean
): Boolean = !item.mode.equals("sheet", ignoreCase = true) || isSawRipEntry

internal fun allowsHardwoodsBoardStockSkip(item: AdminBoardStockItem): Boolean =
    !item.mode.equals("sheet", ignoreCase = true)

internal fun hardwoodsBoardStockRequirementLabel(boards: Int, ripLength: Int, feet: Double): String =
    "${boards}x ${ripLength}ft Board Rips"

internal fun hardwoodsEffectiveMaterialSkipped(
    items: List<AdminBoardStockItem>,
    materialSkipped: Boolean
): Boolean = materialSkipped && items.any(::allowsHardwoodsBoardStockSkip)

internal fun isHardwoodsBoardStockMaterialSkipApplied(
    item: AdminBoardStockItem,
    materialSkipped: Boolean
): Boolean = allowsHardwoodsBoardStockSkip(item) && materialSkipped

internal fun isVisibleInHardwoodsRipList(
    item: AdminBoardStockItem,
    isSawRipEntry: Boolean
): Boolean =
    if (isSawRipEntry) item.mode.equals("sheet", ignoreCase = true)
    else item.mode.equals("bd_ft", ignoreCase = true) || isCrownAdminBoardStockItem(item)

private data class HardwoodsProgressBundle(
    val rowProgressMap: Map<Pair<String, String>, HardwoodRowProgress> = emptyMap(),
    val rowRevisionStateMap: Map<Pair<String, String>, HardwoodRowRevisionState> = emptyMap(),
    val revisionHistory: HardwoodRevisionHistory? = null,
    val skippedCabinetMap: Map<Pair<String, String>, Set<String>> = emptyMap(),
    val totalsDoneMap: Map<String, Int> = emptyMap()
)

private data class HardwoodsReferenceAvailability(
    val hasAssemblyReference: Boolean = false,
    val hasPlansReference: Boolean = false,
    val hasThreeDAssets: Boolean = false
)


@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class, ExperimentalSharedTransitionApi::class)
@Composable
fun HardwoodsWorkspaceScreen(
    scanCoordinator: HardwoodsScanCoordinator,
    hardwoodsRepository: HardwoodsRepository,
    hardwoodsProgressStore: HardwoodsProgressStore,
    sheetRipProgressStore: SheetRipProgressStore,
    jobRepository: JobRepository,
    jobFolderName: String,
    initialDocType: HardwoodDocType,
    initialRowId: String?,
    hiddenMaterialsMode: HiddenMaterialsMode,
    adminSyncConfig: AdminSyncConfig,
    continuousScrollDefault: Boolean = false,
    isDarkTheme: Boolean,
    isClockedInHere: Boolean = false,
    onClockIn: (jobNumber: String, jobName: String) -> Unit = { _, _ -> },
    onOpenThreeDTarget: (cabinet: String?, assemblyPage: Int?, plansPage: Int?, room: String?) -> Unit,
    onBack: () -> Unit,
    clockInState: ClockInState? = null,
    overridePdfMarkupStore: PdfMarkupStore? = null,
    pdfMarkupReadOnly: Boolean = false,
    tabletId: String = "",
    handoffEditable: Boolean = true
) {
    val navBarDeco = LocalNavBarDecoration.current
    DisposableEffect(navBarDeco) {
        onDispose {
            navBarDeco.searchDecoration = null
            navBarDeco.keepSearchDeco = false
        }
    }

    val context = LocalContext.current
    val containerSize = LocalWindowInfo.current.containerSize
    val isLandscape = containerSize.width > containerSize.height
    val scope = rememberCoroutineScope()
    val prefs = remember { context.getSharedPreferences("kkc_tracker", android.content.Context.MODE_PRIVATE) }
    val scanState by scanCoordinator.state.collectAsState()
    val progressVersion by hardwoodsProgressStore.progressVersion.collectAsState()
    val sheetRipDone by produceState(
        initialValue = emptyMap<String, Boolean>(),
        jobFolderName,
        progressVersion
    ) {
        value = withContext(Dispatchers.IO) { sheetRipProgressStore.loadDone(jobFolderName) }
    }
    val snackbar = remember { SnackbarHostState() }
    val statusColors = KKCThemeColors.statusColors

    val engine = remember(scanState.snapshot.basePath) {
        UnifiedMetadataEngineRegistry.getOrCreate(File(scanState.snapshot.basePath), BuildConfig.DEBUG)
    }
    val job by produceState<HardwoodJob?>(
        initialValue = null,
        engine,
        scanState.snapshot.generation,
        jobFolderName
    ) {
        value = withContext(Dispatchers.IO) {
            engine.getHardwoodsSnapshot(jobFolderName)?.job
        }
    }

    val hiddenMaterialsRepository = remember(scanState.snapshot.basePath) {
        HiddenMaterialsRepository(File(scanState.snapshot.basePath))
    }
    val hiddenMaterialsRequestStore = remember(scanState.snapshot.basePath) {
        HiddenMaterialsRequestStore(File(scanState.snapshot.basePath))
    }
    val hiddenMaterialsVisibilityStore = remember { HiddenMaterialsVisibilityPreferencesStore.create(context) }
    val showHiddenMaterials by hiddenMaterialsVisibilityStore.showHiddenFlow(hiddenMaterialsMode)
        .collectAsState(initial = false)
    val hiddenMaterialsTabletId = remember { prefs.getString("tablet_id", "") ?: "" }

    val hiddenMaterialsStore = remember(jobFolderName, hiddenMaterialsMode, hiddenMaterialsRepository) {
        HiddenMaterialsStateStore(
            initialDocument = HiddenMaterialsDocument(),
            fallbackLoader = { hiddenMaterialsRepository.fetchDocument(hiddenMaterialsMode, jobFolderName) }
        )
    }
    val hiddenMaterialsDocument by hiddenMaterialsStore.document.collectAsState()
    val hiddenMaterialsLifecycleGate = remember(jobFolderName, hiddenMaterialsMode) { HiddenMaterialsLifecycleGate() }
    val hiddenMaterialsLifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(
        hiddenMaterialsLifecycleOwner,
        jobFolderName,
        hiddenMaterialsMode,
        hiddenMaterialsLifecycleGate,
        hiddenMaterialsStore,
        hiddenMaterialsTabletId,
        adminSyncConfig,
        pdfMarkupReadOnly
    ) {
        val sourceToken = hiddenMaterialsLifecycleGate.bindSource()
        // Binding and callbacks belong to this effect's source, including owner/config/store
        // replacements. Remembering the binding outside the effect reclaims it with a new token.
        val hiddenMaterialsClientBinding = HiddenMaterialsClientBinding(hiddenMaterialsLifecycleGate)
        hiddenMaterialsClientBinding.bind(sourceToken)
        val hiddenMaterialsClient = HiddenMaterialsLiveClient(
            config = adminSyncConfig,
            mode = hiddenMaterialsMode,
            tabletId = hiddenMaterialsTabletId,
            onDocument = hiddenMaterialsClientBinding.documentCallback(hiddenMaterialsStore),
            onConnectionState = hiddenMaterialsClientBinding.connectionCallback(hiddenMaterialsStore)
        )
        var lifecycleJob: Job? = null

        fun cancelLifecycleJob() {
            lifecycleJob?.cancel()
            lifecycleJob = null
        }

        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> {
                    val startToken = hiddenMaterialsLifecycleGate.begin(sourceToken)
                    if (startToken != 0L) {
                        cancelLifecycleJob()
                        lifecycleJob = scope.launch(Dispatchers.IO) {
                            if (!hiddenMaterialsLifecycleGate.isCurrent(sourceToken, startToken)) return@launch
                            hiddenMaterialsStore.refreshFallback()
                            if (!kotlinx.coroutines.currentCoroutineContext().isActive ||
                                !hiddenMaterialsLifecycleGate.isCurrent(sourceToken, startToken)
                            ) return@launch
                            if (!pdfMarkupReadOnly) {
                                hiddenMaterialsLifecycleGate.runIfCurrent(sourceToken, startToken) {
                                    hiddenMaterialsClient.start()
                                }
                            }
                        }
                    }
                }
                Lifecycle.Event.ON_STOP -> {
                    val stopToken = hiddenMaterialsLifecycleGate.stop(sourceToken)
                    cancelLifecycleJob()
                    hiddenMaterialsClient.stop()
                    if (stopToken != 0L) {
                        hiddenMaterialsStore.markLiveDisconnected()
                        lifecycleJob = scope.launch(Dispatchers.IO) {
                            if (hiddenMaterialsLifecycleGate.isCurrent(sourceToken, stopToken)) {
                                hiddenMaterialsStore.refreshFallback()
                            }
                        }
                    }
                }
                else -> Unit
            }
        }
        hiddenMaterialsLifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            hiddenMaterialsLifecycleOwner.lifecycle.removeObserver(observer)
            cancelLifecycleJob()
            val cleanupToken = hiddenMaterialsLifecycleGate.dispose(sourceToken)
            hiddenMaterialsClient.stop()
            if (cleanupToken != 0L) {
                hiddenMaterialsStore.markLiveDisconnected()
                scope.launch(Dispatchers.IO) {
                    if (hiddenMaterialsLifecycleGate.isCleanupCurrent(cleanupToken)) {
                        hiddenMaterialsStore.refreshFallback()
                    }
                }
            }
        }
    }

    val documents = remember(job?.index) { job?.index?.documents.orEmpty() }
    var availableDocuments by remember(documents, jobFolderName, isDarkTheme) { mutableStateOf<List<com.kkc.sheettracker.data.models.HardwoodDocumentIndex>>(emptyList()) }
    LaunchedEffect(documents, jobFolderName, isDarkTheme) {
        val filtered = withContext(Dispatchers.IO) {
            documents.filter { doc ->
                // Door lists are retired; metadata-backed docs need no PDF.
                HardwoodDocuments.isAvailable(doc) { pdfFilename ->
                    jobRepository.getJobRootPdfFile(
                        jobFolderName = jobFolderName,
                        pdfFilename = pdfFilename,
                        preferDarkMode = isDarkTheme
                    ) != null
                }
            }
        }
        availableDocuments = filtered
    }
    val isRipCutEntry = initialRowId == HARDWOODS_RIP_CUT_LIST_ROW_ID
    val isDoorAssemblyEntry = initialRowId == HARDWOODS_DOOR_ASSEMBLY_ROW_ID
    val isDoorPanelsEntry = initialRowId == HARDWOODS_DOOR_PANELS_SHEET_FILTER_ROW_ID
    val isSawRipEntry = initialRowId == HARDWOODS_SAW_RIP_LIST_ROW_ID
    var selectedDocType by remember(jobFolderName) { mutableStateOf(initialDocType) }

    val availableDocTypes = remember(availableDocuments) { availableDocuments.map { it.docType }.toSet() }
    if (selectedDocType !in availableDocTypes && availableDocTypes.isNotEmpty()) {
        selectedDocType = availableDocTypes.first()
    }

    val listState = rememberLazyListState()
    var selectedBatchId by rememberSaveable(jobFolderName, initialRowId) { mutableStateOf<String?>(null) }
    val selectedDoc = remember(availableDocuments, selectedDocType, selectedBatchId, initialRowId) {
        HardwoodDocuments.selectDoc(availableDocuments, selectedDocType, selectedBatchId, initialRowId)
    }
    val selectedDocName = selectedDoc?.docType?.name.orEmpty()
    val rawRows = selectedDoc?.rows.orEmpty()
    val totals = selectedDoc?.totals.orEmpty()
    var showRipCutList by rememberSaveable(jobFolderName) { mutableStateOf(isRipCutEntry) }
    // Door Assembly tab: doors drawn from CV Cutlist Query's job_data.json, with their parts.
    var showDoorAssembly by rememberSaveable(jobFolderName) { mutableStateOf(false) }
    var doorAssemblySearch by rememberSaveable(jobFolderName, stateSaver = TextFieldValue.Saver) {
        mutableStateOf(TextFieldValue(""))
    }
    var selectedRipSource: BoardStockSource? by rememberSaveable(jobFolderName) { mutableStateOf(null) }
    // Specialty entries default to the plywood (sheet) door parts, hardwoods entries to the rest.
    val defaultDoorCutMaterialFilter = if (hiddenMaterialsMode == HiddenMaterialsMode.SPECIALTY) {
        DoorCutMaterialFilter.Plywood
    } else {
        DoorCutMaterialFilter.Hardwood
    }
    var doorCutMaterialFilter by rememberSaveable(jobFolderName) {
        mutableStateOf(defaultDoorCutMaterialFilter)
    }
    var doorPanelGroupMode by rememberSaveable(jobFolderName) {
        mutableStateOf(DoorPanelGroupMode.ByMaterial)
    }
    var rawCutlistIndexJson by remember(scanState.snapshot.basePath, jobFolderName) { mutableStateOf<String?>(null) }
    LaunchedEffect(scanState.snapshot.basePath, jobFolderName) {
        val json = withContext(Dispatchers.IO) {
            loadHardwoodsCutlistIndexRawJson(
                basePath = scanState.snapshot.basePath,
                jobFolderName = jobFolderName
            )
        }
        rawCutlistIndexJson = json
    }
    // Door drawings come from CV Cutlist Query's job_data.json; read-only, re-read on each rescan.
    val viewerSnapshot by rememberCvJobViewerSnapshot(
        scanState.snapshot.basePath, jobFolderName, scanState.snapshot.generation
    )
    val doorPreviews = viewerSnapshot?.doors
    val jobWings = viewerSnapshot?.wings ?: CvJobWings.Missing
    var selectedWing by remember(jobFolderName, jobWings) { mutableStateOf<CvWingGeometry?>(null) }
    // The tab shows for any job with doors, so an older job_data.json explains itself there.
    val hasDoorAssembly = (doorPreviews as? CvJobDoorPreviews.Loaded)?.doors?.isNotEmpty() == true ||
        availableDocuments.any { it.doors.isNotEmpty() }
    val moldingLibraryRepository = remember(scanState.snapshot.basePath) {
        MoldingLibraryRepository(File(scanState.snapshot.basePath))
    }
    var previewMoldingItem by remember(jobFolderName) { mutableStateOf<AdminBoardStockItem?>(null) }
    val moldingSvgImageLoader = rememberSvgImageLoader()

    val rows = remember(
        rawRows,
        selectedDocType,
        doorCutMaterialFilter,
        rawCutlistIndexJson
    ) {
        applyDoorCutMaterialFilter(
            rows = rawRows,
            selectedDocType = selectedDocType,
            filter = doorCutMaterialFilter,
            rawCutlistIndexJson = rawCutlistIndexJson ?: ""
        )
    }
    var showChangedOnly by rememberSaveable(jobFolderName) { mutableStateOf(false) }
    var isClassicView by rememberSaveable(jobFolderName) { mutableStateOf(false) }
    // The Hardwood/Plywood filter is not reset here: it starts at the entry mode's default and
    // the operator's toggle survives returning from other screens.
    LaunchedEffect(jobFolderName, initialDocType, initialRowId) {
        when {
            isDoorAssemblyEntry -> {
                selectedDocType = initialDocType
                showRipCutList = false
                showDoorAssembly = true
                showChangedOnly = false
            }
            isDoorPanelsEntry -> {
                // Door Panels must always enter on DOOR_CUT_LIST.
                selectedDocType = initialDocType
                showRipCutList = false
                showDoorAssembly = false
                showChangedOnly = false
            }
            isSawRipEntry -> {
                selectedDocType = initialDocType
                showRipCutList = true
                showDoorAssembly = false
                // Specialty entry lands on the sheet stock items; other rip lists stay one tab away.
                selectedRipSource = BoardStockSource.MANUAL
                showChangedOnly = false
            }
            isRipCutEntry -> {
                selectedDocType = initialDocType
                showRipCutList = true
                showDoorAssembly = false
                showChangedOnly = false
            }
        }
    }
    val isDoorCutListView = selectedDocType == HardwoodDocType.DOOR_CUT_LIST

    // Bundles four engine()/disk-backed reads (row progress, revision history, skipped
    // cabinets, rip-10 totals) into one background load instead of four separate
    // synchronous main-thread calls that re-fire on every progressVersion bump.
    val progressBundle by produceState(
        initialValue = HardwoodsProgressBundle(),
        scanState.snapshot.generation, progressVersion, jobFolderName
    ) {
        value = withContext(Dispatchers.IO) {
            val revisionHistory = hardwoodsRepository.loadHardwoodsRevisionHistory(jobFolderName)
            HardwoodsProgressBundle(
                rowProgressMap = hardwoodsProgressStore.getRowProgressMap(jobFolderName),
                rowRevisionStateMap = revisionHistory?.currentRowStates
                    ?.associateBy { it.docType to it.rowId }
                    ?: emptyMap(),
                revisionHistory = revisionHistory,
                skippedCabinetMap = hardwoodsProgressStore.getSkippedCabinetMap(jobFolderName),
                totalsDoneMap = hardwoodsProgressStore.getTotalsRip10DoneMap(jobFolderName)
            )
        }
    }
    val rowProgressMap = progressBundle.rowProgressMap
    val rowRevisionStateMap = progressBundle.rowRevisionStateMap
    val revisionHistory = progressBundle.revisionHistory
    val totalsDoneMap = progressBundle.totalsDoneMap
    var highlightedRowId by remember(jobFolderName, initialRowId) {
        mutableStateOf(
            initialRowId.takeUnless {
                it == HARDWOODS_RIP_CUT_LIST_ROW_ID || it == HARDWOODS_DOOR_PANELS_SHEET_FILTER_ROW_ID || it == HARDWOODS_SAW_RIP_LIST_ROW_ID || it == HARDWOODS_DOOR_ASSEMBLY_ROW_ID
            }
        )
    }
    val boardStockRows by produceState(
        initialValue = emptyList<BoardStockRow>(),
        scanState.snapshot.basePath, jobFolderName, job?.index, rowProgressMap
    ) {
        value = withContext(Dispatchers.IO) {
            applySkippedPartRowsToBoardStockRows(
                rows = buildBoardStockRows(scanState.snapshot.basePath, jobFolderName, job?.index),
                index = job?.index,
                rowProgressMap = rowProgressMap
            )
        }
    }
    val adminBoardStock by produceState(
        initialValue = emptyList<AdminBoardStockItem>(),
        scanState.snapshot.basePath, jobFolderName, isRipCutEntry, isSawRipEntry
    ) {
        value = withContext(Dispatchers.IO) {
            loadAdminBoardStock(baseDir = File(scanState.snapshot.basePath), jobFolderName = jobFolderName)
                .filter { item -> isVisibleInHardwoodsRipList(item, isSawRipEntry) }
        }
    }
    val handoffFlags = rememberHandoffFlags(
        basePath = scanState.snapshot.basePath,
        jobFolderName = jobFolderName,
        tabletId = tabletId,
        editable = handoffEditable && !pdfMarkupReadOnly && tabletId.isNotBlank()
    )
    LaunchedEffect(handoffFlags.message) {
        handoffFlags.message?.let { text ->
            // Launch the snackbar in the screen scope first: consuming the message changes this
            // effect's key and would otherwise cancel a showSnackbar suspended in the effect.
            scope.launch { snackbar.showSnackbar(text) }
            handoffFlags.consumeMessage()
        }
    }
    val pendingChangedByDoc = remember(availableDocuments, rowRevisionStateMap, rowProgressMap) {
        HardwoodDocuments.pendingRowIdsByType(availableDocuments) { docType, row ->
            val state = rowRevisionStateMap[docType.name to row.rowId] ?: return@pendingRowIdsByType false
            if (state.latestRevision <= 0) return@pendingRowIdsByType false
            val qty = row.qty.coerceAtLeast(0)
            val done = rowProgressMap[docType.name to row.rowId]?.doneCount ?: 0
            qty > 0 && done < qty
        }
    }
    val hasAnyPendingChanged = remember(pendingChangedByDoc) {
        pendingChangedByDoc.values.any { it.isNotEmpty() }
    }
    val selectedDocPendingChanged = pendingChangedByDoc[selectedDocType].orEmpty()
    val completedRemovedRows = remember(revisionHistory, selectedDoc?.docType, selectedDoc?.batchId, rowProgressMap) {
        selectedDoc?.let { document ->
            completedRemovedRowsForDocument(
                history = revisionHistory,
                docType = document.docType,
                progressByRow = rowProgressMap,
                batchId = document.batchId
            )
        } ?: emptyList()
    }

    // The pending map is a union across batches, so CHANGED must land on the batch that has the changes.
    LaunchedEffect(showChangedOnly, selectedDocType, selectedDoc, pendingChangedByDoc) {
        if (!showChangedOnly) return@LaunchedEffect
        val pending = pendingChangedByDoc[selectedDocType].orEmpty()
        val target = HardwoodDocuments.firstDocWithPending(availableDocuments, selectedDocType, pending, preferred = selectedDoc)
        if (target != null && target !== selectedDoc) selectedBatchId = target.batchId
    }

    LaunchedEffect(hasAnyPendingChanged) {
        if (!hasAnyPendingChanged && showChangedOnly) {
            showChangedOnly = false
        }
    }

    var referenceDocType by remember(jobFolderName) {
        val stored = prefs.getString("hardwoods_last_ref_$jobFolderName", ReferenceDocType.ASSEMBLY.name)
        mutableStateOf(runCatching { ReferenceDocType.valueOf(stored ?: ReferenceDocType.ASSEMBLY.name) }.getOrDefault(ReferenceDocType.ASSEMBLY))
    }
    var jumpTarget by remember(jobFolderName) {
        mutableStateOf(
            if (referenceDocType == ReferenceDocType.PLANS_ELEVATIONS) HardwoodsJumpTarget.PLANS
            else HardwoodsJumpTarget.ASSEMBLY
        )
    }
    var serverPort by remember { mutableIntStateOf(0) }
    var viewerServerError by remember { mutableStateOf<String?>(null) }
    var detectedRoom by rememberSaveable(jobFolderName) { mutableStateOf<String?>(null) }
    // Room picked inside the 3D viewer itself; resets when the detected room changes.
    var selected3DRoom by remember(detectedRoom) { mutableStateOf<String?>(null) }

    val viewerBasePath = scanState.snapshot.basePath
    DisposableEffect(viewerBasePath, jobFolderName) {
        if (viewerBasePath.isBlank()) {
            serverPort = 0
            viewerServerError = "Base path is blank"
            return@DisposableEffect onDispose {}
        }
        val server = ViewerServer(context, File(viewerBasePath))
        val result = server.startWithRetry()
        serverPort = result.port
        viewerServerError = result.error
        onDispose { server.stop() }
    }
    LaunchedEffect(referenceDocType) {
        prefs.edit().putString("hardwoods_last_ref_$jobFolderName", referenceDocType.name).apply()
    }

    var cabPickerRow by remember { mutableStateOf<HardwoodCutlistRow?>(null) }
    var cabSkipRow by remember { mutableStateOf<HardwoodCutlistRow?>(null) }
    var promptSwitchDocForCab by remember { mutableStateOf<String?>(null) }
    var promptSwitchTarget by remember { mutableStateOf<ReferenceDocType?>(null) }
    var lastJumpCab by remember(jobFolderName) { mutableStateOf<String?>(null) }
    // Collapse state is per batch; every other per-doc key (progress, skips, revisions) stays docType-wide.
    val selectedDocStateKey = selectedDoc
        ?.let { it.docType.name + if (it.batchId.isBlank()) "" else "#${it.batchId}" }
        ?: selectedDocType.name
    var collapsedPartSectionsByDoc by rememberSaveable(jobFolderName) { mutableStateOf(mapOf<String, Set<String>>()) }
    var showReferencePane by remember(jobFolderName) { mutableStateOf(true) }
    var continuousScrollEnabled by rememberSaveable(jobFolderName) { mutableStateOf(continuousScrollDefault) }
    var referenceMarkupEnabled by rememberSaveable(jobFolderName) { mutableStateOf(false) }
    val sharedMarkupToolState = rememberPdfMarkupToolState()
    val skippedCabinetMap = progressBundle.skippedCabinetMap

    val resumePrefs = remember { context.getSharedPreferences("kkc_ui_prefs", android.content.Context.MODE_PRIVATE) }
    val referenceResumeKey = remember(jobFolderName) { "hardwoods_reference_page_v1_${jobFolderName}" }
    var referencePage by remember(jobFolderName) { mutableIntStateOf(resumePrefs.getInt(referenceResumeKey, 1).coerceAtLeast(1)) }
    LaunchedEffect(referencePage, referenceResumeKey) {
        resumePrefs.edit().putInt(referenceResumeKey, referencePage).apply()
    }
    val cabinetIndex by produceState<CabinetSheetIndex?>(initialValue = null, jobFolderName) {
        value = withContext(Dispatchers.IO) { jobRepository.getCabinetSheetIndex(jobFolderName) }
    }
    val assemblyCabinetToPages = remember(cabinetIndex) {
        cabinetIndex?.documents?.assembly?.virtualCombined?.cabinetToPages
            ?.takeIf { it.isNotEmpty() }
            ?: cabinetIndex?.documents?.assembly?.cabinetToPages.orEmpty()
    }
    val assemblyPageDetails = remember(cabinetIndex) {
        cabinetIndex?.documents?.assembly?.virtualCombined?.pageDetails
            ?.takeIf { it.isNotEmpty() }
            ?: cabinetIndex?.documents?.assembly?.pageDetails.orEmpty()
    }

    fun mappedPage(docType: ReferenceDocType, cab: String): Int? {
        val map = when (docType) {
            ReferenceDocType.ASSEMBLY -> assemblyCabinetToPages
            ReferenceDocType.PLANS_ELEVATIONS -> cabinetIndex?.documents?.plansElevations?.cabinetToPages
            ReferenceDocType.DELIVERY_SHEETS -> null
            ReferenceDocType.SHEET -> null
            ReferenceDocType.PULLS -> null
        }
        return map?.get(cab)?.firstOrNull()
    }

    fun normalizeRoomFolder(roomText: String?): String? {
        val raw = roomText?.let {
            Regex("""\(([^)]+)\)""").find(it)?.groupValues?.get(1)?.uppercase()
                ?: it.uppercase().takeIf { s -> s.isNotBlank() }
        } ?: return null
        return raw.replace(Regex("""[/\\:*?"<>|]"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
            .takeIf { it.isNotBlank() }
    }

    // Cabinet number → normalized room name, built once from the assembly page index.
    val cabinetToRoom = remember(assemblyCabinetToPages, assemblyPageDetails) {
        assemblyCabinetToPages.mapValues { (_, pages) ->
            pages.firstOrNull()
                ?.let { page -> normalizeRoomFolder(assemblyPageDetails[page.toString()]?.room) }
                ?: ""
        }
    }
    val partSections = remember(rows, totals, isDoorCutListView, doorPanelGroupMode, cabinetToRoom) {
        when {
            isDoorCutListView && doorPanelGroupMode == DoorPanelGroupMode.ByCabinet ->
                buildCabinetSections(rows)
            isDoorCutListView && doorPanelGroupMode == DoorPanelGroupMode.ByRoom ->
                buildRoomSections(rows, cabinetToRoom)
            else ->
                buildHardwoodsPartSections(rows, totals, HardwoodsRowSortMode.CutlistOrder)
        }
    }
    val displayRows = remember(partSections) { partSections.flatMap { it.rows } }
    val collapsedPartSections = remember(selectedDocStateKey, partSections, collapsedPartSectionsByDoc) {
        collapsedPartSectionsByDoc[selectedDocStateKey]
            ?: partSections.mapTo(linkedSetOf()) { hardwoodsPartSectionStateKey(selectedDocStateKey, it.material) }
    }
    val visiblePartSections = remember(
        partSections, showChangedOnly, selectedDocPendingChanged, hiddenMaterialsDocument,
        jobFolderName, selectedDocType.name, showHiddenMaterials
    ) {
        partSections.mapNotNull { section ->
            val sectionRows = if (showChangedOnly) section.rows.filter { it.rowId in selectedDocPendingChanged } else section.rows
            val hidden = isHiddenIn(hiddenMaterialsDocument, jobFolderName, selectedDocType.name, section.material)
            if (sectionRows.isEmpty() || (hidden && !showHiddenMaterials)) null
            else VisibleHardwoodsPartSection(section, sectionRows, hidden)
        }
    }
    val partSectionKeys = visiblePartSections.map { hardwoodsPartSectionStateKey(selectedDocStateKey, it.section.material) }
    val partExpansions = rememberLazySectionExpansions(
        partSectionKeys, partSectionKeys.toSet() - collapsedPartSections, listState,
        // Programmatic row jumps need the complete list immediately for their index.
        snapKeys = visiblePartSections.filter { visible -> visible.rows.any { it.rowId == initialRowId } }
            .mapTo(linkedSetOf()) { hardwoodsPartSectionStateKey(selectedDocStateKey, it.section.material) },
        minimumRowHeight = 64.dp
    )
    val lazyIndexByRowId = remember(visiblePartSections, selectedDocStateKey, collapsedPartSections) {
        hardwoodsVisibleRowIndices(
            visiblePartSections.map { visible ->
                hardwoodsPartSectionStateKey(selectedDocStateKey, visible.section.material) to visible.rows.map { it.rowId }
            },
            collapsedPartSections
        )
    }
    var initialRowJumpHandled by remember(jobFolderName, initialRowId, selectedDocType) {
        mutableStateOf(false)
    }
    val widthColorBands = remember(displayRows, statusColors.widthBandPalette) {
        val palette = statusColors.widthBandPalette
        val seen = LinkedHashMap<String, Color>()
        var next = 0
        displayRows.forEach { row ->
            val key = normalizeWidthForGrouping(row.width)
            if (key.isNotEmpty() && !seen.containsKey(key)) {
                seen[key] = palette[next % palette.size]
                next++
            }
        }
        seen
    }
    val rowDisplayMap = remember(displayRows) {
        displayRows.associate { row ->
            val normalizedCabs = row.cabinets.map { it.trim() }.filter { it.isNotBlank() }.distinct()
            row.rowId to HardwoodsRowUiModel(
                row = row,
                normalizedCabs = normalizedCabs,
                isMultiCab = normalizedCabs.size > 1,
                widthKey = normalizeWidthForGrouping(row.width),
                cabDisplayText = formatCabinetDisplay(row.rawCabinetText, row.cabinets)
            )
        }
    }
    LaunchedEffect(initialRowId, selectedDocType, visiblePartSections, collapsedPartSections) {
        if (initialRowJumpHandled) return@LaunchedEffect
        val target = initialRowId
            ?.takeUnless { it == HARDWOODS_RIP_CUT_LIST_ROW_ID || it == HARDWOODS_DOOR_PANELS_SHEET_FILTER_ROW_ID || it == HARDWOODS_SAW_RIP_LIST_ROW_ID || it == HARDWOODS_DOOR_ASSEMBLY_ROW_ID }
            ?: return@LaunchedEffect
        val targetSection = visiblePartSections.firstOrNull { visible -> visible.rows.any { it.rowId == target } }
            ?: return@LaunchedEffect
        val targetSectionKey = hardwoodsPartSectionStateKey(selectedDocStateKey, targetSection.section.material)
        if (targetSectionKey in collapsedPartSections) {
            collapsedPartSectionsByDoc = collapsedPartSectionsByDoc +
                (selectedDocStateKey to (collapsedPartSections - targetSectionKey))
            return@LaunchedEffect // Resume after the expanded list has been composed.
        }
        val idx = lazyIndexByRowId[target]
        if (idx != null) {
            initialRowJumpHandled = true
            listState.animateScrollToItem(idx)
            highlightedRowId = target
        }
    }
    LaunchedEffect(highlightedRowId) {
        val target = highlightedRowId ?: return@LaunchedEffect
        delay(1800)
        if (highlightedRowId == target) highlightedRowId = null
    }

    fun firstAlphabeticalRoomFromIndex(): Pair<String, Int>? {
        return assemblyPageDetails
            .mapNotNull { (pageKey, detail) ->
                val page = pageKey.toIntOrNull() ?: return@mapNotNull null
                val room = normalizeRoomFolder(detail.room) ?: return@mapNotNull null
                room to page
            }
            .sortedWith(compareBy<Pair<String, Int>> { it.first }.thenBy { it.second })
            .firstOrNull()
    }

    fun roomForCurrentReferencePage(): Pair<String, Int>? {
        if (referenceDocType == ReferenceDocType.ASSEMBLY) {
            val room = normalizeRoomFolder(assemblyPageDetails[referencePage.toString()]?.room)
            if (room != null) return room to referencePage
        }
        if (referenceDocType == ReferenceDocType.PLANS_ELEVATIONS) {
            val cab = cabinetIndex?.documents?.plansElevations?.cabinetToPages
                ?.entries
                ?.firstOrNull { it.value.contains(referencePage) }
                ?.key
            val assemblyPage = cab?.let { mappedPage(ReferenceDocType.ASSEMBLY, it) }
            val room = assemblyPage?.let { page ->
                normalizeRoomFolder(assemblyPageDetails[page.toString()]?.room)
            }
            if (room != null) return room to assemblyPage
        }
        return null
    }

    fun resolveRoomDae(room: String?): File? {
        if (room == null || viewerBasePath.isBlank()) return null
        val roomDir = File("$viewerBasePath/$jobFolderName/3D/$room")
        if (!roomDir.isDirectory) return null
        val preferred = listOf("3d.dae", "3D.dae")
            .map { File(roomDir, it) }
            .firstOrNull { it.exists() && it.isFile }
        if (preferred != null) return preferred
        return roomDir.listFiles()
            ?.firstOrNull { it.isFile && it.extension.equals("dae", ignoreCase = true) }
    }

    fun openIn3DApp(room: String?) {
        val daeFile = resolveRoomDae(room) ?: return
        val oldPolicy = android.os.StrictMode.getVmPolicy()
        android.os.StrictMode.setVmPolicy(android.os.StrictMode.VmPolicy.Builder().build())
        try {
            context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW).apply {
                setDataAndType(android.net.Uri.fromFile(daeFile), "application/octet-stream")
                setPackage("com.anandmuralidhar.assimpandroid")
            })
        } finally {
            android.os.StrictMode.setVmPolicy(oldPolicy)
        }
    }

    data class ThreeDTarget(
        val cabinet: String?,
        val assemblyPage: Int?,
        val plansPage: Int?,
        val room: String?
    )

    fun resolveThreeDTarget(cabinetHint: String? = lastJumpCab, roomHint: String? = detectedRoom): ThreeDTarget {
        val cabinet = cabinetHint?.trim()?.takeIf { it.isNotBlank() }
        val assemblyTarget = cabinet?.let { mappedPage(ReferenceDocType.ASSEMBLY, it) }
        val plansTarget = cabinet?.let { mappedPage(ReferenceDocType.PLANS_ELEVATIONS, it) }
        val fallbackRoom = roomForCurrentReferencePage()?.first ?: firstAlphabeticalRoomFromIndex()?.first
        val room = roomHint ?: assemblyTarget?.let { page ->
            normalizeRoomFolder(cabinetIndex?.documents?.assembly?.pageDetails?.get(page.toString())?.room)
        } ?: fallbackRoom
        val fallbackAssemblyPage = roomForCurrentReferencePage()?.second ?: firstAlphabeticalRoomFromIndex()?.second
        return ThreeDTarget(
            cabinet = cabinet,
            assemblyPage = assemblyTarget ?: fallbackAssemblyPage,
            plansPage = plansTarget,
            room = room
        )
    }

    suspend fun jumpToCab(cab: String) {
        val normalizedCab = cab.trim()
        if (normalizedCab.isBlank()) {
            snackbar.showSnackbar("No cabinet mapping on this row")
            return
        }
        lastJumpCab = normalizedCab
        if (jumpTarget != HardwoodsJumpTarget.THREE_D) {
            showReferencePane = true
        }
        if (jumpTarget == HardwoodsJumpTarget.THREE_D) {
            val assemblyTarget = mappedPage(ReferenceDocType.ASSEMBLY, normalizedCab)
            val plansTarget = mappedPage(ReferenceDocType.PLANS_ELEVATIONS, normalizedCab)
            if (assemblyTarget == null && plansTarget == null) {
                snackbar.showSnackbar("Not found in Assembly or Plans/Elevations for cabinet $normalizedCab")
                return
            }
            val room = assemblyTarget?.let { page ->
                normalizeRoomFolder(cabinetIndex?.documents?.assembly?.pageDetails?.get(page.toString())?.room)
            } ?: roomForCurrentReferencePage()?.first
                ?: firstAlphabeticalRoomFromIndex()?.first
            detectedRoom = room
            when (referenceDocType) {
                ReferenceDocType.ASSEMBLY -> assemblyTarget?.let { referencePage = it }
                ReferenceDocType.PLANS_ELEVATIONS -> plansTarget?.let { referencePage = it }
                ReferenceDocType.DELIVERY_SHEETS -> Unit
                ReferenceDocType.SHEET -> Unit
                ReferenceDocType.PULLS -> Unit
            }
            showReferencePane = true
            return
        }
        val current = mappedPage(referenceDocType, normalizedCab)
        if (current != null) {
            referencePage = current
            return
        }
        val fallbackType = if (referenceDocType == ReferenceDocType.ASSEMBLY) {
            ReferenceDocType.PLANS_ELEVATIONS
        } else {
            ReferenceDocType.ASSEMBLY
        }
        val fallback = mappedPage(fallbackType, normalizedCab)
        if (fallback != null) {
            promptSwitchDocForCab = normalizedCab
            promptSwitchTarget = fallbackType
        } else {
            snackbar.showSnackbar("Not found in Assembly or Plans/Elevations for cabinet $normalizedCab")
        }
    }

    val doorAssemblySearchGo by rememberUpdatedState<() -> Unit> {
        val query = doorAssemblySearch.text.trim()
        if (query.isNotEmpty()) {
            val cabinet = filterDoorAssemblyDoors(doorAssemblyDoors(doorPreviews), query)
                .firstOrNull { it.cabinet.isNotBlank() }?.cabinet ?: query
            referenceDocType = ReferenceDocType.ASSEMBLY
            jumpTarget = HardwoodsJumpTarget.ASSEMBLY
            scope.launch { jumpToCab(cabinet) }
        }
    }
    val (assemblyDone, assemblyTotal) = doorAssemblyDoneCounts(doorAssemblyDoors(doorPreviews), rowProgressMap)
    val doorSearchDecoration = remember(doorAssemblySearch, assemblyDone, assemblyTotal) {
        NavBarSearchDecoration(
            searchTextValue = doorAssemblySearch,
            onSearchTextChange = { doorAssemblySearch = it },
            onGo = { doorAssemblySearchGo() },
            isPartsEnabled = false,
            onParts = {},
            contextLine = "$assemblyDone/$assemblyTotal doors done",
            placeholder = "Cabinet, door or style",
            showParts = false,
            shopKeypadEnabled = true
        )
    }
    SideEffect {
        navBarDeco.searchDecoration = if (showDoorAssembly && hasDoorAssembly) doorSearchDecoration else null
        navBarDeco.keepSearchDeco = false
    }

    LaunchedEffect(jumpTarget, referenceDocType, referencePage) {
        if (jumpTarget == HardwoodsJumpTarget.THREE_D && detectedRoom.isNullOrBlank()) {
            val fallback = roomForCurrentReferencePage() ?: firstAlphabeticalRoomFromIndex()
            detectedRoom = fallback?.first
        }
    }

    fun startRowJump(row: HardwoodCutlistRow) {
        val cabs = row.cabinets.map { it.trim() }.filter { it.isNotBlank() }.distinct()
        when {
            cabs.isEmpty() -> {
                scope.launch {
                    snackbar.showSnackbar("No cabinet mapping on this row")
                }
            }
            cabs.size == 1 -> {
                scope.launch { jumpToCab(cabs.first()) }
            }
            else -> {
                cabPickerRow = row
            }
        }
    }

    if (cabPickerRow != null) {
        val row = cabPickerRow!!
        AlertDialog(
            onDismissRequest = { cabPickerRow = null },
            title = { Text("Choose Cabinet") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    row.cabinets.map { it.trim() }.filter { it.isNotBlank() }.distinct().forEach { cab ->
                        Button(
                            onClick = {
                                cabPickerRow = null
                                scope.launch { jumpToCab(cab) }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Cabinet $cab")
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = { cabPickerRow = null }) { Text("Close") }
            }
        )
    }

    if (promptSwitchDocForCab != null && promptSwitchTarget != null) {
        AlertDialog(
            onDismissRequest = {
                promptSwitchDocForCab = null
                promptSwitchTarget = null
            },
            title = { Text("Not found in selected document") },
            text = {
                Text("Cabinet ${promptSwitchDocForCab ?: ""} is mapped in ${if (promptSwitchTarget == ReferenceDocType.ASSEMBLY) "Assembly Sheets" else "Plans & Elevations"}. Switch?")
            },
            confirmButton = {
                Button(onClick = {
                    val cab = promptSwitchDocForCab
                    val target = promptSwitchTarget
                    if (cab != null && target != null) {
                        referenceDocType = target
                        mappedPage(target, cab)?.let { referencePage = it }
                    }
                    promptSwitchDocForCab = null
                    promptSwitchTarget = null
                }) { Text("Switch") }
            },
            dismissButton = {
                Button(onClick = {
                    promptSwitchDocForCab = null
                    promptSwitchTarget = null
                }) { Text("Stay") }
            }
        )
    }

    if (cabSkipRow != null) {
        val row = cabSkipRow!!
        val cabs = row.cabinets.map { it.trim() }.filter { it.isNotBlank() }.distinct()
        val skippedSet = skippedCabinetMap[selectedDocType.name to row.rowId].orEmpty()
        AlertDialog(
            onDismissRequest = { cabSkipRow = null },
            title = { Text("Skip Cabinets") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    cabs.forEach { cab ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Cab $cab", modifier = Modifier.weight(1f))
                            Button(
                                onClick = {
                                    hardwoodsProgressStore.setCabinetSkipped(
                                        jobFolderName = jobFolderName,
                                        docType = selectedDocType.name,
                                        rowId = row.rowId,
                                        cabinet = cab,
                                        skipped = !skippedSet.contains(cab)
                                    )
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (skippedSet.contains(cab)) {
                                        statusColors.skipBorder.copy(alpha = 0.72f)
                                    } else {
                                        statusColors.skipBg.copy(alpha = 0.62f)
                                    },
                                    contentColor = MaterialTheme.colorScheme.onSurface
                                ),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                modifier = Modifier.height(26.dp)
                            ) {
                                Text(if (skippedSet.contains(cab)) "Skipped" else "Skip", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = { cabSkipRow = null }) { Text("Done") }
            }
        )
    }

    val scaffoldContent: @Composable () -> Unit = {
    AppContentScaffold(
        topBar = {
            KKCTopAppBar(
                title = {
                    // One line: the job is what matters here; the tabs already say which list.
                    Text(
                        job?.folderName ?: jobFolderName,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    val clockInJob = job
                    if (clockInJob != null) {
                        if (clockInState != null) {
                            ClockInButton(
                                clockInState = clockInState,
                                isClockedInHere = isClockedInHere,
                                onClockInClick = { onClockIn(clockInJob.jobNumber, clockInJob.jobName) }
                            )
                        } else {
                            Button(
                                onClick = { onClockIn(clockInJob.jobNumber, clockInJob.jobName) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFF38A169),
                                    contentColor = Color.White
                                )
                            ) {
                                Text(
                                    if (isClockedInHere) "● CLOCKED IN" else "CLOCK IN",
                                    fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                            }
                        }
                    }
                    // A toggle: lit while the PDF pane is open. In the narrow landscape header
                    // strip it is an icon button like the eye below it.
                    if (LocalKKCSideHeader.current) {
                        FilledTonalIconToggleButton(
                            checked = showReferencePane,
                            onCheckedChange = { showReferencePane = it },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                ReferenceAssemblyIcon,
                                contentDescription = if (showReferencePane) "Hide PDF" else "Show PDF"
                            )
                        }
                    } else FilterChip(
                        selected = showReferencePane,
                        onClick = { showReferencePane = !showReferencePane },
                        label = { Text("PDF", fontWeight = FontWeight.Bold) },
                        leadingIcon = {
                            Icon(
                                ReferenceAssemblyIcon,
                                contentDescription = null,
                                modifier = Modifier.size(FilterChipDefaults.IconSize)
                            )
                        },
                        modifier = Modifier
                            .height(40.dp)
                            .semantics {
                                contentDescription = if (showReferencePane) "Hide PDF" else "Show PDF"
                            }
                    )
                    if (showReferencePane) {
                        IconButton(onClick = { continuousScrollEnabled = !continuousScrollEnabled }) {
                            Icon(
                                if (continuousScrollEnabled) ViewerContinuousIcon else ViewerSinglePageIcon,
                                contentDescription = if (continuousScrollEnabled) "Switch to single page" else "Switch to continuous scroll",
                                tint = if (continuousScrollEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                    IconButton(onClick = {
                        scope.launch {
                            hiddenMaterialsVisibilityStore.setShowHidden(hiddenMaterialsMode, !showHiddenMaterials)
                        }
                    }) {
                        Icon(
                            if (showHiddenMaterials) Icons.Filled.Visibility else Icons.Filled.VisibilityOff,
                            contentDescription = if (showHiddenMaterials) "Hide hidden materials" else "Show hidden materials",
                            tint = if (showHiddenMaterials) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                        )
                    }
                },
                
                )
        },
        snackbarHost = { SnackbarHost(snackbar) }
    ) { padding ->
        val cutlistPane: @Composable (Modifier) -> Unit = { firstMod ->
            // A narrow pane (the landscape split) puts each row's controls under its text.
            val paneDensity = LocalDensity.current
            var paneWidthPx by remember { mutableIntStateOf(0) }
            val narrowList = paneWidthPx > 0 &&
                with(paneDensity) { paneWidthPx.toDp() } < HardwoodsNarrowListBelow
            Column(
                modifier = firstMod
                    .fillMaxSize()
                    .onSizeChanged { paneWidthPx = it.width }
                    .padding(start = 8.dp, end = 8.dp, top = 6.dp, bottom = 0.dp)
            ) {
                val primaryPill = rememberKKCPillStyle(KKCPillAccent.PRIMARY)
                KKCPillContainer(style = primaryPill, modifier = Modifier.fillMaxWidth()) {
                    val availableTypes = remember(HardwoodDocType.entries, availableDocTypes) {
                        HardwoodDocType.entries.filter { it in availableDocTypes }
                    }
                    val docCount = availableTypes.size
                    val doorAssemblyTabCount = if (hasDoorAssembly) 1 else 0
                    val selectedIndex = remember(showRipCutList, showDoorAssembly, showChangedOnly, selectedDocType, availableTypes, doorAssemblyTabCount) {
                        when {
                            showDoorAssembly && hasDoorAssembly -> docCount
                            showRipCutList -> docCount + doorAssemblyTabCount
                            showChangedOnly -> docCount + doorAssemblyTabCount + 1
                            else -> availableTypes.indexOf(selectedDocType).coerceAtLeast(0)
                        }
                    }

                    val changedPill = rememberKKCPillStyle(KKCPillAccent.ATTENTION)
                    // Each tab says how far along its list is, so the lists still to do show
                    // without opening them.
                    val docTabCounts = remember(availableDocuments, rowProgressMap, hiddenMaterialsDocument, showHiddenMaterials) {
                        hardwoodsDocTabCounts(availableDocuments, rowProgressMap) { docType, material ->
                            !showHiddenMaterials && isHiddenIn(hiddenMaterialsDocument, jobFolderName, docType, material)
                        }
                    }
                    val ripTabCount = remember(boardStockRows, totalsDoneMap) {
                        var ripDone = 0
                        var ripTotal = 0
                        boardStockRows.forEach { line ->
                            val source = line.source.name
                            val skipped = hardwoodsProgressStore.isBoardStockMaterialSkipped(jobFolderName, line.material, source) ||
                                (totalsDoneMap[hardwoodsProgressStore.makeBoardStockRipSkipKey(line.material, line.normalizedWidth, source)] ?: 0) > 0
                            if (!skipped) {
                                val needed = line.neededRips.coerceAtLeast(0)
                                ripTotal += needed
                                ripDone += (totalsDoneMap[hardwoodsProgressStore.makeBoardStockTallyKey(line.material, line.normalizedWidth, source)] ?: 0)
                                    .coerceIn(0, needed)
                            }
                        }
                        HardwoodsTabCount(ripDone, ripTotal)
                    }
                    val changedPartCount = pendingChangedByDoc.values.sumOf { it.size }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 2.dp)
                    ) {
                        KKCSlidingTabRow(
                            items = buildList {
                                availableTypes.forEachIndexed { idx, docType ->
                                    add(
                                        KKCTabItem(
                                            label = docType.tabLabel(),
                                            sublabel = hardwoodsTabCountLabel(docTabCounts[docType]),
                                            isSelected = selectedIndex == idx,
                                            onClick = {
                                                selectedDocType = docType
                                                showRipCutList = false
                                                showDoorAssembly = false
                                                showChangedOnly = false
                                                selectedRipSource = null
                                            }
                                        )
                                    )
                                }
                                if (hasDoorAssembly) {
                                    add(
                                        KKCTabItem(
                                            label = "Door Assy",
                                            sublabel = hardwoodsTabCountLabel(HardwoodsTabCount(assemblyDone, assemblyTotal)),
                                            isSelected = selectedIndex == docCount,
                                            onClick = {
                                                showDoorAssembly = true
                                                showRipCutList = false
                                                showChangedOnly = false
                                                selectedRipSource = null
                                            }
                                        )
                                    )
                                }
                                add(
                                    KKCTabItem(
                                        label = "Rip",
                                        sublabel = hardwoodsTabCountLabel(ripTabCount),
                                        isSelected = showRipCutList && !showDoorAssembly,
                                        onClick = {
                                            showRipCutList = true
                                            showDoorAssembly = false
                                            showChangedOnly = false
                                            selectedRipSource = null
                                        }
                                    )
                                )
                                if (hasAnyPendingChanged) {
                                    add(
                                        KKCTabItem(
                                            label = "Changed",
                                            sublabel = "$changedPartCount part${if (changedPartCount == 1) "" else "s"}",
                                            isSelected = !showRipCutList && !showDoorAssembly && showChangedOnly,
                                            accent = KKCPillAccent.ATTENTION,
                                            alwaysBold = true,
                                            onClick = {
                                                showRipCutList = false
                                                showDoorAssembly = false
                                                showChangedOnly = true
                                                selectedRipSource = null
                                                if (selectedDocPendingChanged.isEmpty()) {
                                                    val firstDocWithPending = pendingChangedByDoc
                                                        .entries
                                                        .firstOrNull { it.value.isNotEmpty() }
                                                        ?.key
                                                    if (firstDocWithPending != null) {
                                                        selectedDocType = firstDocWithPending
                                                    }
                                                }
                                            }
                                        )
                                    )
                                }
                            },
                            // Two-line tabs (name + progress), tall enough for a gloved tap.
                            height = 56.dp,
                            pillHeight = 48.dp,
                            // Tighter in the narrow landscape list so every tab still fits.
                            itemPadding = if (narrowList) 7.dp else 12.dp,
                            modifier = Modifier.weight(1f)
                        )

                        // Divider line before Mode dropdown button
                        Box(
                            modifier = Modifier
                                .padding(horizontal = 4.dp)
                                .width(1.dp)
                                .height(22.dp)
                                .background(primaryPill.containerBorder)
                        )

                        // Mode Dropdown button on the right end
                        var showModeMenu by remember { mutableStateOf(false) }
                        Box(modifier = Modifier.padding(end = 2.dp)) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = primaryPill.container,
                                border = BorderStroke(
                                    1.dp,
                                    if (isClassicView) primaryPill.border else primaryPill.containerBorder
                                ),
                                modifier = Modifier
                                    .height(32.dp)
                                    .clickable { showModeMenu = true }
                            ) {
                                val modeContentColor = if (isClassicView) primaryPill.selectedText else primaryPill.unselectedText
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                                    modifier = Modifier
                                        .then(if (isClassicView) Modifier.background(primaryPill.fill) else Modifier)
                                        .padding(horizontal = 8.dp)
                                ) {
                                    // Short, so all the document tabs fit beside it.
                                    Text(
                                        text = if (isClassicView) "Classic" else "List",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Medium,
                                        color = modeContentColor
                                    )
                                    Icon(
                                        imageVector = Icons.Default.ArrowDropDown,
                                        contentDescription = "Select Mode",
                                        tint = modeContentColor,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            DropdownMenu(
                                expanded = showModeMenu,
                                onDismissRequest = { showModeMenu = false },
                                containerColor = MaterialTheme.colorScheme.surfaceContainer
                            ) {
                                DropdownMenuItem(
                                    text = { Text("List View") },
                                    onClick = {
                                        isClassicView = false
                                        showModeMenu = false
                                    },
                                    leadingIcon = if (!isClassicView) {
                                        { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp)) }
                                    } else null
                                )
                                DropdownMenuItem(
                                    text = { Text("Classic View") },
                                    onClick = {
                                        isClassicView = true
                                        showModeMenu = false
                                    },
                                    leadingIcon = if (isClassicView) {
                                        { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp)) }
                                    } else null
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(2.dp))
                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.62f),
                    thickness = 1.dp,
                    modifier = Modifier.fillMaxWidth()
                )
                val docsOfSelectedType = availableDocuments.filter { it.docType == selectedDocType }
                val doorAssemblyActive = showDoorAssembly && hasDoorAssembly
                if (!showRipCutList && !doorAssemblyActive && docsOfSelectedType.size > 1) {
                    HardwoodsBatchChips(
                        docs = docsOfSelectedType,
                        selected = selectedDoc,
                        onSelect = { selectedBatchId = it.batchId }
                    )
                }
                if (isDoorCutListView && !showRipCutList && !doorAssemblyActive && selectedDoc != null) {
                    Spacer(Modifier.height(2.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Group by:",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(end = 2.dp)
                        )
                        KKCSlidingPillRow(
                            options = DoorPanelGroupMode.entries.map { mode ->
                                KKCPillOption(
                                    label = when (mode) {
                                        DoorPanelGroupMode.ByMaterial -> "Material"
                                        DoorPanelGroupMode.ByCabinet -> "Cabinet #"
                                        DoorPanelGroupMode.ByRoom -> "Room"
                                    },
                                    isSelected = doorPanelGroupMode == mode,
                                    onClick = { doorPanelGroupMode = mode }
                                )
                            }
                        )
                        Spacer(Modifier.weight(1f))
                        KKCSlidingPillRow(
                            options = DoorCutMaterialFilter.entries.map { filter ->
                                KKCPillOption(
                                    label = when (filter) {
                                        DoorCutMaterialFilter.Hardwood -> "Hardwood"
                                        DoorCutMaterialFilter.Plywood -> "Plywood"
                                    },
                                    isSelected = doorCutMaterialFilter == filter,
                                    onClick = { doorCutMaterialFilter = filter }
                                )
                            }
                        )
                    }
                }
                AnimatedVisibility(
                    visible = showRipCutList && !doorAssemblyActive,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    val categoryList = remember { listOf<BoardStockSource?>(null) + BoardStockSource.entries }
                    // A compact filter (the same pill row as Door Cut List's "Group by"), not a
                    // second full-width tab bar under the document tabs.
                    Box(Modifier.fillMaxWidth().padding(start = 4.dp, top = 6.dp, bottom = 2.dp)) {
                        KKCSlidingPillRow(
                            options = categoryList.map { source ->
                                KKCPillOption(
                                    label = source?.toRipFilterLabel() ?: "All",
                                    isSelected = selectedRipSource == source,
                                    onClick = { selectedRipSource = source }
                                )
                            }
                        )
                    }
                }
                if (doorAssemblyActive) {
                    DoorAssemblyList(
                        previews = doorPreviews,
                        readyJobsBasePath = scanState.snapshot.basePath,
                        jobWings = jobWings,
                        onViewWing = { selectedWing = it },
                        stateKey = jobFolderName,
                        bottomPadding = appNavBottomPadding(hardwoodsListBottomScrollPadding()),
                        modifier = Modifier.fillMaxSize(),
                        rowProgress = rowProgressMap,
                        query = doorAssemblySearch.text,
                        onToggleDone = { doorId, done ->
                            hardwoodsProgressStore.setDoneCount(
                                jobFolderName, DOOR_ASSEMBLY_PROGRESS_DOC_TYPE, doorId,
                                qty = 1, doneCount = if (done) 1 else 0
                            )
                        },
                        onViewInPdf = { cabinet ->
                            referenceDocType = ReferenceDocType.ASSEMBLY
                            jumpTarget = HardwoodsJumpTarget.ASSEMBLY
                            scope.launch { jumpToCab(cabinet) }
                        },
                        onToggleSkip = { doorId, skipped ->
                            hardwoodsProgressStore.setSkipped(
                                jobFolderName, DOOR_ASSEMBLY_PROGRESS_DOC_TYPE, doorId, skipped
                            )
                        },
                        narrow = narrowList
                    )
                } else if (showRipCutList) {
                    val allSections = buildBoardStockSourceSections(boardStockRows)
                    HardwoodsBoardStockList(
                        sections = allSections,
                        selectedSource = selectedRipSource,
                        adminItems = adminBoardStock,
                        jobFolderName = jobFolderName,
                        progressStore = hardwoodsProgressStore,
                        sheetRipProgressStore = sheetRipProgressStore,
                        sheetRipDone = sheetRipDone,
                        isSawRipEntry = isSawRipEntry,
                        totalsDoneMap = totalsDoneMap,
                        sectionTitle = if (isSawRipEntry) "Rip List" else "Board Stock",
                        onPreviewMolding = { previewMoldingItem = it },
                        handoffFor = { item -> handoffFlags.uiFor(handoffFlagRef(item)) },
                        narrow = narrowList,
                        modifier = Modifier.fillMaxSize()
                    )
                } else if (selectedDoc == null) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("No metadata for selected cut list", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                } else if (isClassicView) {
                    val activeStrokes = remember(progressVersion, jobFolderName) {
                        hardwoodsProgressStore.getActiveStrokes(jobFolderName)
                    }
                    ClassicCutListTable(
                        docType = selectedDoc.docType,
                        rows = rows,
                        rowProgressMap = rowProgressMap,
                        onIncrementProgress = { rowId, currentDone, maxQty ->
                            hardwoodsProgressStore.incrementDoneCount(
                                jobFolderName = jobFolderName,
                                docType = selectedDoc.docType.name,
                                rowId = rowId,
                                qty = maxQty
                            )
                        },
                        onDecrementProgress = { rowId, currentDone, maxQty ->
                            hardwoodsProgressStore.decrementDoneCount(
                                jobFolderName = jobFolderName,
                                docType = selectedDoc.docType.name,
                                rowId = rowId,
                                qty = maxQty
                            )
                        },
                        onToggleSkip = { rowId, currentSkipped ->
                            val rowUi = rowDisplayMap[rowId]
                            if (rowUi?.isMultiCab == true) {
                                val targetRow = rows.firstOrNull { it.rowId == rowId }
                                if (targetRow != null) {
                                    cabSkipRow = targetRow
                                }
                            } else {
                                hardwoodsProgressStore.setSkipped(
                                    jobFolderName = jobFolderName,
                                    docType = selectedDoc.docType.name,
                                    rowId = rowId,
                                    skipped = !currentSkipped
                                )
                            }
                        },
                        onCompleteProgress = { rowId, qty ->
                            hardwoodsProgressStore.setDoneCount(
                                jobFolderName = jobFolderName,
                                docType = selectedDoc.docType.name,
                                rowId = rowId,
                                qty = qty,
                                doneCount = qty
                            )
                        },
                        onZeroProgress = { rowId, qty ->
                            hardwoodsProgressStore.setDoneCount(
                                jobFolderName = jobFolderName,
                                docType = selectedDoc.docType.name,
                                rowId = rowId,
                                qty = qty,
                                doneCount = 0
                            )
                        },
                        activeStrokes = activeStrokes,
                        onSaveStrokes = { strokes, deletedIds ->
                            hardwoodsProgressStore.saveTabletMarkup(
                                jobFolderName = jobFolderName,
                                strokes = strokes,
                                deletedStrokeIds = deletedIds
                            )
                        },
                        onRowLongPress = { row -> startRowJump(row) },
                        isDarkTheme = isDarkTheme,
                        widthColorBands = widthColorBands,
                        toolState = sharedMarkupToolState,
                        showMarkupToolbar = false,
                        hostMarkupToolbarInNavBar = true,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    var showRemovedRows by rememberSaveable(jobFolderName) { mutableStateOf(false) }
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = appNavBottomPadding(hardwoodsListBottomScrollPadding())),
                        verticalArrangement = Arrangement.spacedBy(0.dp)
                    ) {
                        visiblePartSections.forEach { visibleSection ->
                            val section = visibleSection.section
                            val sectionRows = visibleSection.rows
                            val sectionHidden = visibleSection.hidden
                            val sectionKey = section.material
                            val sectionStateKey = hardwoodsPartSectionStateKey(selectedDocStateKey, sectionKey)
                            val isCollapsed = sectionStateKey in collapsedPartSections
                            val sectionProgress = run {
                                val totalPieces = sectionRows.sumOf { row ->
                                    val qty = row.qty.coerceAtLeast(0)
                                    val skipped = rowProgressMap[selectedDoc.docType.name to row.rowId]?.skipped == true
                                    if (skipped) 0 else qty
                                }
                                val donePieces = sectionRows.sumOf { row ->
                                    if (rowProgressMap[selectedDoc.docType.name to row.rowId]?.skipped == true) return@sumOf 0
                                    val done = rowProgressMap[selectedDoc.docType.name to row.rowId]?.doneCount ?: 0
                                    done.coerceIn(0, row.qty.coerceAtLeast(0))
                                }
                                HardwoodsSectionProgress(donePieces = donePieces, totalPieces = totalPieces)
                            }
                            val isNailerDoc = selectedDoc.docType == HardwoodDocType.NAILER_CUT_LIST
                            val sectionAllSkipped = sectionRows.all { row ->
                                (rowProgressMap[selectedDoc.docType.name to row.rowId]?.skipped == true)
                            }
                            stickyHeader(key = "part-section:${selectedDoc.docType.name}:$sectionKey") {
                                SectionProgressHeader(
                                    title = section.material,
                                    itemCount = section.rows.size,
                                    done = sectionProgress.donePieces,
                                    total = sectionProgress.totalPieces,
                                    dimmed = sectionAllSkipped || sectionHidden,
                                    skipped = sectionAllSkipped,
                                    expanded = !isCollapsed,
                                    onToggleExpanded = {
                                        val updated = if (isCollapsed) {
                                            collapsedPartSections - sectionStateKey
                                        } else {
                                            collapsedPartSections + sectionStateKey
                                        }
                                        collapsedPartSectionsByDoc =
                                            collapsedPartSectionsByDoc + (selectedDocStateKey to updated)
                                    },
                                    headerActions = {
                                        if (isNailerDoc) {
                                            MaterialSkipPill(
                                                skipped = sectionAllSkipped,
                                                onClick = {
                                                    val nextSkipped = !sectionAllSkipped
                                                    sectionRows.forEach { row ->
                                                        hardwoodsProgressStore.setSkipped(
                                                            jobFolderName = jobFolderName,
                                                            docType = selectedDoc.docType.name,
                                                            rowId = row.rowId,
                                                            skipped = nextSkipped
                                                        )
                                                    }
                                                }
                                            )
                                            Spacer(Modifier.width(6.dp))
                                        }
                                        if (sectionHidden) {
                                            Text(
                                                text = "HIDDEN",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.error,
                                                modifier = Modifier.padding(end = 6.dp)
                                            )
                                        }
                                        if (!pdfMarkupReadOnly) {
                                            HiddenMaterialMenuButton(
                                                hidden = sectionHidden,
                                                onAction = { action, requestScope ->
                                                    scope.launch {
                                                        submitHiddenMaterialsAction(
                                                            serverUrl = adminSyncConfig.getServerUrl(),
                                                            requestStore = hiddenMaterialsRequestStore,
                                                            mode = hiddenMaterialsMode,
                                                            action = action,
                                                            scope = requestScope,
                                                            jobId = jobFolderName,
                                                            docType = selectedDoc.docType.name,
                                                            material = section.material,
                                                            tabletId = hiddenMaterialsTabletId,
                                                            requestedAt = java.time.Instant.now().toString()
                                                        )
                                                    }
                                                }
                                            )
                                        }
                                    },
                                    inlineProgress = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            val expansion = partExpansions.getValue(sectionStateKey)
                            if (expansion.rowCount(sectionRows.size) > 0) {
                                val sectionEntries = hardwoodsLazyRowEntries(
                                    docTypeName = selectedDoc.docType.name,
                                    sectionKey = sectionKey,
                                    rows = sectionRows.take(expansion.rowCount(sectionRows.size))
                                )
                                itemsIndexed(items = sectionEntries, key = { _, entry -> entry.key }) { entryIndex, entry ->
                                    // Only a screenful participates in the expansion.
                                    val row = entry.row
                                    val rowUi = rowDisplayMap[row.rowId] ?: return@itemsIndexed
                                    val progress = rowProgressMap[selectedDoc.docType.name to row.rowId] ?: HardwoodRowProgress()
                                    val qty = row.qty.coerceAtLeast(0)
                                    val skippedCabs = skippedCabinetMap[selectedDoc.docType.name to row.rowId].orEmpty()
                                    val isHighlighted = highlightedRowId == row.rowId
                                    val widthBand = widthColorBands[rowUi.widthKey] ?: statusColors.notStarted
                                    val onIncrement = remember(row.rowId, qty, selectedDoc.docType.name, jobFolderName) {
                                        {
                                            hardwoodsProgressStore.incrementDoneCount(
                                                jobFolderName = jobFolderName,
                                                docType = selectedDoc.docType.name,
                                                rowId = row.rowId,
                                                qty = qty
                                            )
                                        }
                                    }
                                    val onDecrement = remember(row.rowId, qty, selectedDoc.docType.name, jobFolderName) {
                                        {
                                            hardwoodsProgressStore.decrementDoneCount(
                                                jobFolderName = jobFolderName,
                                                docType = selectedDoc.docType.name,
                                                rowId = row.rowId,
                                                qty = qty
                                            )
                                        }
                                    }
                                    val onComplete = remember(row.rowId, qty, selectedDoc.docType.name, jobFolderName) {
                                        {
                                            hardwoodsProgressStore.setDoneCount(
                                                jobFolderName = jobFolderName,
                                                docType = selectedDoc.docType.name,
                                                rowId = row.rowId,
                                                qty = qty,
                                                doneCount = qty
                                            )
                                        }
                                    }
                                    val onZero = remember(row.rowId, qty, selectedDoc.docType.name, jobFolderName) {
                                        {
                                            hardwoodsProgressStore.setDoneCount(
                                                jobFolderName = jobFolderName,
                                                docType = selectedDoc.docType.name,
                                                rowId = row.rowId,
                                                qty = qty,
                                                doneCount = 0
                                            )
                                        }
                                    }
                                    val onSkipToggle = remember(row.rowId, progress.skipped, rowUi.isMultiCab, selectedDoc.docType.name, jobFolderName) {
                                        {
                                            if (rowUi.isMultiCab) {
                                                cabSkipRow = row
                                            } else {
                                                hardwoodsProgressStore.setSkipped(
                                                    jobFolderName = jobFolderName,
                                                    docType = selectedDoc.docType.name,
                                                    rowId = row.rowId,
                                                    skipped = !progress.skipped
                                                )
                                            }
                                        }
                                    }
                                    HardwoodsPartRow(
                                        modifier = expansion.modifier().padding(horizontal = 6.dp),
                                        zebraIndex = entryIndex,
                                        rowUi = rowUi,
                                        qty = qty,
                                        progress = progress,
                                        revisionState = rowRevisionStateMap[selectedDoc.docType.name to row.rowId],
                                        skippedCabs = skippedCabs,
                                        isHighlighted = isHighlighted,
                                        widthBand = widthBand,
                                        onIncrement = onIncrement,
                                        onDecrement = onDecrement,
                                        onComplete = onComplete,
                                        onZero = onZero,
                                        onSkipToggle = onSkipToggle,
                                        onJump = { startRowJump(row) },
                                        narrow = narrowList
                                    )
                                }
                            }
                        }
                        if (completedRemovedRows.isNotEmpty()) {
                            item(key = "removed-section:${selectedDoc.docType.name}") {
                                // History only, so it folds to one line until asked for.
                                val removedCount = completedRemovedRows.size
                                Surface(
                                    onClick = { showRemovedRows = !showRemovedRows },
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 8.dp, end = 8.dp, top = 12.dp, bottom = 4.dp)
                                        .heightIn(min = 48.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                    ) {
                                        Text(
                                            text = "Removed from cut list · $removedCount completed part${if (removedCount == 1) "" else "s"} (history only)",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Icon(
                                            if (showRemovedRows) Icons.Default.ArrowDropUp else Icons.Default.ArrowDropDown,
                                            contentDescription = if (showRemovedRows) "Hide removed parts" else "Show removed parts",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                            if (showRemovedRows) items(
                                items = completedRemovedRows,
                                key = { entry -> "removed:${selectedDoc.docType.name}:${entry.row.rowId}" }
                            ) { entry ->
                                RemovedHardwoodsPartRow(
                                    entry = entry,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        val referencePane: @Composable (Modifier) -> Unit = { secondMod ->
            ReferencePane(
                modifier = secondMod.fillMaxSize(),
                jobRepository = jobRepository,
                jobFolderName = jobFolderName,
                cabinetIndex = cabinetIndex,
                continuousScrollEnabled = continuousScrollEnabled,
                // Portrait: this pane sits above the split divider, not the nav bar. Landscape:
                // side-by-side, this pane spans full height and the nav bar overlaps its bottom.
                hasNavBarBelow = isLandscape,
                isDarkTheme = isDarkTheme,
                referenceDocType = referenceDocType,
                jumpTarget = jumpTarget,
                onReferenceDocTypeChange = { target ->
                    referenceDocType = target
                    jumpTarget = if (target == ReferenceDocType.PLANS_ELEVATIONS) {
                        HardwoodsJumpTarget.PLANS
                    } else {
                        HardwoodsJumpTarget.ASSEMBLY
                    }
                    val cab = lastJumpCab
                    if (cab != null) {
                        mappedPage(target, cab)?.let { page ->
                            referencePage = page
                        }
                    }
                },
                onJumpTargetChange = { target ->
                    jumpTarget = target
                    if (target == HardwoodsJumpTarget.THREE_D) {
                        val cab = lastJumpCab
                        if (cab != null) {
                            scope.launch { jumpToCab(cab) }
                        } else {
                            scope.launch {
                                val roomTarget = roomForCurrentReferencePage() ?: firstAlphabeticalRoomFromIndex()
                                if (roomTarget != null) {
                                    detectedRoom = roomTarget.first
                                    if (referenceDocType == ReferenceDocType.ASSEMBLY) {
                                        referencePage = roomTarget.second
                                    }
                                } else {
                                    snackbar.showSnackbar("No room model mapping found for this job.")
                                }
                            }
                        }
                    }
                },
                currentPage = referencePage,
                onCurrentPageChange = { referencePage = it },
                roomName = detectedRoom,
                serverPort = serverPort,
                serverError = viewerServerError,
                onThreeDFullScreen = {
                    scope.launch {
                        val target = resolveThreeDTarget()
                        if (target.room == null) {
                            snackbar.showSnackbar("No room model mapping found for this job.")
                        } else {
                            onOpenThreeDTarget(
                                target.cabinet,
                                target.assemblyPage,
                                target.plansPage,
                                target.room
                            )
                        }
                    }
                },
                onOpenIn3DApp = { openIn3DApp(selected3DRoom ?: detectedRoom ?: resolveThreeDTarget().room) },
                onThreeDRoomSelected = { selected3DRoom = it },
                markupEnabled = isClassicView || referenceMarkupEnabled,
                onToggleMarkupEnabled = { referenceMarkupEnabled = !referenceMarkupEnabled },
                markupToolState = sharedMarkupToolState,
                ownsNavBarMarkupControls = !isClassicView,
                overridePdfMarkupStore = overridePdfMarkupStore,
                pdfMarkupReadOnly = pdfMarkupReadOnly
            )
        }

        if (showReferencePane) {
            // Model3DPane's WebView must not be clipped: clipToBounds() forces it into an
            // offscreen RenderNode layer, which null-derefs Chromium's hardware-accelerated
            // GLFunctorDrawable (RenderThread SIGSEGV) on draw.
            val clipReferencePane = jumpTarget != HardwoodsJumpTarget.THREE_D
            AdaptiveSplitLayout(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                // Landscape: cut list (left) 45%, PDF 55% to start; the divider still drags.
                initialFirstWeight = if (isLandscape) HardwoodsLandscapeListWeight else DEFAULT_FIRST_WEIGHT,
                clipFirst = if (isLandscape) true else clipReferencePane,
                clipSecond = if (isLandscape) clipReferencePane else true,
                firstContent = if (isLandscape) cutlistPane else referencePane,
                secondContent = if (isLandscape) referencePane else cutlistPane
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
            ) {
                cutlistPane(Modifier.fillMaxSize())
            }
        }
    }
    }

    // Local SharedTransitionLayout scoped to just this screen, purely to satisfy
    // MoldingDetailOverlay's API (no matching shared-element source exists here).
    // Hoisted to the outermost Box so the overlay renders truly full-screen —
    // HardwoodsBoardStockList's row is nested inside a LazyColumn item, which can't
    // itself expand to cover the whole screen, and the Rip Cut List pane may only be
    // half the display width when the reference PDF pane is showing.
    SharedTransitionLayout {
        Box(modifier = Modifier.fillMaxSize()) {
            scaffoldContent()
            AnimatedVisibility(
                visible = previewMoldingItem != null,
                enter = fadeIn() + scaleIn(initialScale = 0.95f),
                exit = fadeOut() + scaleOut(targetScale = 0.95f)
            ) {
                previewMoldingItem?.let { item ->
                    val moldingId = item.moldingId
                    if (moldingId != null) {
                        val (category, fileId) = moldingId.split(":", limit = 2)
                            .let { it.getOrElse(0) { "" } to it.getOrElse(1) { "" } }
                        MoldingDetailOverlay(
                            item = MoldingLibraryItem(
                                id = moldingId,
                                category = category,
                                fileId = fileId,
                                name = item.name
                            ),
                            repository = moldingLibraryRepository,
                            svgImageLoader = moldingSvgImageLoader,
                            sharedTransitionScope = this@SharedTransitionLayout,
                            animatedVisibilityScope = this@AnimatedVisibility,
                            isDarkPreview = isDarkTheme,
                            onDismiss = { previewMoldingItem = null }
                        )
                    }
                }
            }
            selectedWing?.let { wing ->
                WingViewerScreen(
                    basePath = scanState.snapshot.basePath,
                    jobFolderName = jobFolderName,
                    wing = wing,
                    doorsById = (doorPreviews as? CvJobDoorPreviews.Loaded)?.allDoors.orEmpty().associateBy { it.doorId },
                    onDismiss = { selectedWing = null }
                )
            }
        }
    }
}

@Composable
private fun RemovedHardwoodsPartRow(
    entry: CompletedRemovedHardwoodsRow,
    modifier: Modifier = Modifier
) {
    val row = entry.row
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.52f),
        shape = RoundedCornerShape(10.dp)
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Text(
                text = "REMOVED • COMPLETED",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = muted
            )
            Text(
                text = row.description.ifBlank { "Cutlist part" },
                style = MaterialTheme.typography.bodyLarge,
                color = muted,
                textDecoration = TextDecoration.LineThrough
            )
            Text(
                text = "${entry.doneCount}/${row.qty} completed • ${cutlistDimensionDisplay(row)}",
                style = MaterialTheme.typography.bodySmall,
                color = muted,
                textDecoration = TextDecoration.LineThrough
            )
            row.material?.takeIf { it.isNotBlank() }?.let { material ->
                Text(
                    text = material,
                    style = MaterialTheme.typography.bodySmall,
                    color = muted,
                    textDecoration = TextDecoration.LineThrough
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HardwoodsPartRow(
    modifier: Modifier = Modifier,
    zebraIndex: Int,
    rowUi: HardwoodsRowUiModel,
    qty: Int,
    progress: HardwoodRowProgress,
    revisionState: HardwoodRowRevisionState?,
    skippedCabs: Set<String>,
    isHighlighted: Boolean,
    widthBand: Color,
    onIncrement: () -> Unit,
    onDecrement: () -> Unit,
    onComplete: () -> Unit,
    onZero: () -> Unit,
    onSkipToggle: () -> Unit,
    onJump: () -> Unit,
    /** Narrow list (landscape split): the part name moves under the size, before the cabinets. */
    narrow: Boolean = false
) {
    val haptic = LocalHapticFeedback.current
    val row = rowUi.row
    val done = progress.doneCount.coerceAtLeast(0)
    val skippedCabCount = skippedCabs.size
    val rowState = remember(progress, qty, rowUi.isMultiCab, skippedCabCount, rowUi.normalizedCabs.size) {
        deriveHardwoodsRowState(
            progress = progress,
            qty = qty,
            isMultiCab = rowUi.isMultiCab,
            skippedCabCount = skippedCabCount,
            totalCabs = rowUi.normalizedCabs.size
        )
    }
    val visuals = hardwoodsRowVisualStyle(state = rowState, widthBand = widthBand)
    val statusColors = KKCThemeColors.statusColors
    val completionFlash = remember(rowUi.row.rowId) { Animatable(0f) }
    val isComplete = qty > 0 && done >= qty && rowState == HardwoodsRowState.COMPLETE
    val completionTransition = remember(rowUi.row.rowId) { HardwoodsCompletionTransition(isComplete) }
    LaunchedEffect(rowState, done, qty) {
        val becameComplete = completionTransition.update(isComplete)
        // Reset any animation cancelled by another status change.
        completionFlash.snapTo(0f)
        if (becameComplete) {
            completionFlash.animateTo(1f, animationSpec = tween(durationMillis = 100))
            completionFlash.animateTo(0f, animationSpec = tween(durationMillis = 200))
        }
    }
    val highlightColor = if (isHighlighted) {
        val animated by animateColorAsState(
            targetValue = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.52f),
            label = "hardwoodsRowHighlight"
        )
        animated
    } else {
        Color.Transparent
    }
    // Rows are separate cards now, so no zebra striping (zebraIndex kept for callers).
    val baseRowColor = if (isHighlighted) highlightColor else visuals.backgroundTint
    val completionTint = statusColors.completeBorder.copy(alpha = 0.22f * completionFlash.value)
    val isChangedPendingRecut = revisionState?.changedPendingRecut == true && done < qty.coerceAtLeast(0)
    val changedTint = if (isChangedPendingRecut) {
        MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f)
    } else {
        Color.Transparent
    }
    val rowColor = completionTint.compositeOver(changedTint.compositeOver(baseRowColor))
    val isDark = LocalKKCIsDarkTheme.current
    val backdropColor = if (isDark) Color(0xFF22252A) else Color.White
    val opaqueRowColor = rowColor.compositeOver(backdropColor)
    val gradientTopColor = visuals.leftBorderColor.copy(alpha = 1f)
    val gradientBottomColor = visuals.leftBorderColor.copy(alpha = 0.45f)
    val borderStrokeColor = when (rowState) {
        HardwoodsRowState.COMPLETE -> statusColors.completeBorder.copy(alpha = 0.4f)
        HardwoodsRowState.SKIPPED, HardwoodsRowState.PARTIAL_SKIP -> statusColors.skipBorder.copy(alpha = 0.4f)
        HardwoodsRowState.IN_PROGRESS -> statusColors.inProgressBorder.copy(alpha = 0.4f)
        HardwoodsRowState.NOT_STARTED -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
    }
    val quiet = rowState == HardwoodsRowState.COMPLETE
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 2.dp, vertical = 3.dp)
            .heightIn(min = 60.dp)
            .combinedClickable(
                onClick = {},
                onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onJump()
                }
            ),
        shape = RoundedCornerShape(10.dp),
        color = opaqueRowColor,
        // Opaque fill (composited over the backdrop above), so the shadow can't bleed through.
        shadowElevation = if (quiet) 0.dp else 1.dp,
        border = BorderStroke(1.dp, borderStrokeColor)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(visuals.leftBorderWidth)
                    .fillMaxHeight()
                    .drawBehind {
                        if (rowState == HardwoodsRowState.PARTIAL_SKIP) {
                            drawLine(
                                color = visuals.leftBorderColor,
                                start = Offset(size.width / 2f, 0f),
                                end = Offset(size.width / 2f, size.height),
                                strokeWidth = size.width,
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 7f), 0f)
                            )
                        } else if (rowState == HardwoodsRowState.COMPLETE || rowState == HardwoodsRowState.IN_PROGRESS) {
                            drawRect(
                                brush = Brush.verticalGradient(
                                    colors = listOf(gradientTopColor, gradientBottomColor),
                                    startY = 0f,
                                    endY = size.height
                                )
                            )
                        } else {
                            drawRect(color = visuals.leftBorderColor)
                        }
                    }
            )
            // Compact controls sit inline beside the size and name on every width (owner); in a narrow
            // list the part name moves under the size instead of the controls moving under the text.
            HardwoodsRowLayout(
                narrow = false,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 10.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                info = {
                // Same-width parts share a color: a short bar before the size.
                Box(
                    modifier = Modifier
                        .size(width = 6.dp, height = 30.dp)
                        .background(visuals.widthBandColor, RoundedCornerShape(3.dp))
                )
                val muted = MaterialTheme.colorScheme.onSurfaceVariant
                val dimColor = if (quiet) muted else MaterialTheme.colorScheme.onSurface
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (revisionState != null && revisionState.latestRevision > 0) {
                            RevisionBadge(
                                state = revisionState,
                                isChangedPendingRecut = isChangedPendingRecut
                            )
                        }
                        if (isChangedPendingRecut) {
                            ChangedBadge()
                        }
                        // The size is what gets read at the saw: biggest thing on the row.
                        Text(
                            cutlistDimensionDisplay(row),
                            style = HardwoodsRowDimensionStyle,
                            color = dimColor,
                            maxLines = 1
                        )
                        if (!narrow) Text(
                            row.description,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = if (quiet) FontWeight.Medium else FontWeight.SemiBold,
                            color = dimColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = if (narrow && row.description.isNotBlank()) {
                            buildAnnotatedString {
                                withStyle(SpanStyle(color = dimColor, fontWeight = FontWeight.SemiBold)) { append(row.description) }
                                append(" · Cab(s) ${rowUi.cabDisplayText}")
                            }
                        } else {
                            AnnotatedString("Cab(s) ${rowUi.cabDisplayText}")
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                },
                actions = {
                    HardwoodsRowActions(
                        qty = qty, done = done, rowState = rowState,
                        isMultiCab = rowUi.isMultiCab, skippedCabCount = skippedCabCount,
                        totalCabs = rowUi.normalizedCabs.size,
                        onIncrement = onIncrement, onDecrement = onDecrement,
                        onComplete = onComplete, onZero = onZero,
                        onSkipToggle = onSkipToggle, onJump = onJump,
                        controls = HardwoodsControlsCompact
                    )
                }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReferencePane(
    modifier: Modifier,
    jobRepository: JobRepository,
    jobFolderName: String,
    cabinetIndex: CabinetSheetIndex?,
    isDarkTheme: Boolean,
    referenceDocType: ReferenceDocType,
    jumpTarget: HardwoodsJumpTarget,
    onReferenceDocTypeChange: (ReferenceDocType) -> Unit,
    onJumpTargetChange: (HardwoodsJumpTarget) -> Unit,
    currentPage: Int,
    onCurrentPageChange: (Int) -> Unit,
    continuousScrollEnabled: Boolean,
    hasNavBarBelow: Boolean,
    roomName: String?,
    serverPort: Int,
    serverError: String?,
    onThreeDFullScreen: () -> Unit,
    onOpenIn3DApp: () -> Unit,
    onThreeDRoomSelected: (String) -> Unit = {},
    markupEnabled: Boolean,
    onToggleMarkupEnabled: () -> Unit,
    markupToolState: PdfMarkupToolState,
    ownsNavBarMarkupControls: Boolean,
    overridePdfMarkupStore: PdfMarkupStore? = null,
    pdfMarkupReadOnly: Boolean = false
) {
    val context = LocalContext.current
    val pdfMarkupStore = overridePdfMarkupStore ?: remember(pdfMarkupReadOnly) {
        val trackerPrefs = context.getSharedPreferences("kkc_tracker", android.content.Context.MODE_PRIVATE)
        val basePath = trackerPrefs.getString("base_path", null)
        val tabletId = trackerPrefs.getString("tablet_id", null)
        if (basePath.isNullOrBlank() || tabletId.isNullOrBlank()) {
            null
        } else {
            PdfMarkupStore(File(basePath), tabletId, readOnly = pdfMarkupReadOnly)
        }
    }
    val referenceAvailability by produceState(
        initialValue = HardwoodsReferenceAvailability(),
        jobFolderName
    ) {
        value = withContext(Dispatchers.IO) {
            HardwoodsReferenceAvailability(
                hasAssemblyReference = jobRepository.hasReferenceDocument(jobFolderName, ReferenceDocType.ASSEMBLY),
                hasPlansReference = jobRepository.hasReferenceDocument(jobFolderName, ReferenceDocType.PLANS_ELEVATIONS),
                hasThreeDAssets = jobRepository.hasThreeDAssets(jobFolderName)
            )
        }
    }
    val hasAssemblyReference = referenceAvailability.hasAssemblyReference
    val hasPlansReference = referenceAvailability.hasPlansReference
    val hasThreeDAssets = referenceAvailability.hasThreeDAssets
    val docIndex = remember(cabinetIndex, referenceDocType) {
        when (referenceDocType) {
            ReferenceDocType.ASSEMBLY -> cabinetIndex?.documents?.assembly
            ReferenceDocType.PLANS_ELEVATIONS -> cabinetIndex?.documents?.plansElevations
            ReferenceDocType.DELIVERY_SHEETS -> null
            ReferenceDocType.SHEET -> null
            ReferenceDocType.PULLS -> null
        }
    }
    val assemblyVirtualRawMap = remember(cabinetIndex) {
        cabinetIndex?.documents?.assembly?.virtualCombined?.virtualPageToSource
            ?.mapNotNull { (virtualPageKey, source) ->
                val page = virtualPageKey.toIntOrNull() ?: return@mapNotNull null
                if (page <= 0) return@mapNotNull null
                page to UnifiedVirtualPageSource(
                    pdfFilename = source.pdfFilename,
                    page = source.page,
                    cabinet = source.cabinet,
                    sourceVariant = source.variant
                )
            }
            ?.toMap()
            .orEmpty()
    }
    val assemblyVirtualTotalPages = remember(cabinetIndex) {
        (cabinetIndex?.documents?.assembly?.virtualCombined?.totalVirtualPages ?: 0).coerceAtLeast(0)
    }
    val assemblyDefaultPdfFilenameFallback by produceState(
        initialValue = "",
        docIndex, jobFolderName
    ) {
        value = docIndex?.pdfFilename?.takeIf { it.isNotBlank() }
            ?: withContext(Dispatchers.IO) {
                jobRepository.findReferencePdfFilename(jobFolderName, ReferenceDocType.ASSEMBLY).orEmpty()
            }
    }
    val assemblyVirtualSanitized = remember(
        referenceDocType,
        assemblyVirtualTotalPages,
        assemblyVirtualRawMap,
        cabinetIndex,
        assemblyDefaultPdfFilenameFallback
    ) {
        sanitizeVirtualAssemblyData(
            totalVirtualPages = assemblyVirtualTotalPages,
            defaultPdfFilename = assemblyDefaultPdfFilenameFallback,
            sourceByDisplayPage = assemblyVirtualRawMap,
            cabinetToPages = cabinetIndex?.documents?.assembly?.virtualCombined?.cabinetToPages.orEmpty()
        )
    }
    val virtualMapping = remember(referenceDocType, assemblyVirtualSanitized) {
        if (referenceDocType != ReferenceDocType.ASSEMBLY || assemblyVirtualTotalPages <= 0) {
            null
        } else {
            assemblyVirtualSanitized.mapping
        }
    }
    val navigatorCabinetToPages = remember(referenceDocType, docIndex, assemblyVirtualSanitized, virtualMapping) {
        when (referenceDocType) {
            ReferenceDocType.ASSEMBLY -> if (virtualMapping != null) {
                assemblyVirtualSanitized.cabinetToPages
            } else {
                docIndex?.cabinetToPages.orEmpty()
            }
            ReferenceDocType.PLANS_ELEVATIONS -> docIndex?.cabinetToPages.orEmpty()
            ReferenceDocType.DELIVERY_SHEETS -> emptyMap()
            ReferenceDocType.SHEET -> emptyMap()
            ReferenceDocType.PULLS -> emptyMap()
        }
    }
    val navigatorPlanViewLabels = remember(referenceDocType, docIndex) {
        if (referenceDocType != ReferenceDocType.PLANS_ELEVATIONS) {
            emptyMap()
        } else {
            val pageToRoom = docIndex?.pageDetails
                .orEmpty()
                .mapNotNull { (pageKey, detail) ->
                    val page = pageKey.toIntOrNull() ?: return@mapNotNull null
                    val room = extractRoomDisplayName(detail.room) ?: return@mapNotNull null
                    page to room
                }
                .toMap()
            buildPlanViewLabelsFromPageToRoom(pageToRoom)
        }
    }

    val defaultPdfFilename by produceState(
        initialValue = "",
        docIndex, referenceDocType, jobFolderName
    ) {
        value = docIndex?.pdfFilename?.takeIf { it.isNotBlank() }
            ?: withContext(Dispatchers.IO) {
                jobRepository.findReferencePdfFilename(jobFolderName, referenceDocType)
            }.orEmpty()
    }

    val docControls: @Composable RowScope.() -> Unit = {
        data class DocControlOption(val label: String, val icon: ImageVector, val isSelected: Boolean, val onClick: () -> Unit)
        val options = remember(hasAssemblyReference, hasPlansReference, hasThreeDAssets, jumpTarget, referenceDocType) {
            buildList {
                if (hasAssemblyReference) {
                    add(DocControlOption("Assembly", ReferenceAssemblyIcon, jumpTarget == HardwoodsJumpTarget.ASSEMBLY && referenceDocType == ReferenceDocType.ASSEMBLY) {
                        onReferenceDocTypeChange(ReferenceDocType.ASSEMBLY)
                        onJumpTargetChange(HardwoodsJumpTarget.ASSEMBLY)
                    })
                }
                if (hasPlansReference) {
                    add(DocControlOption("Plans & Elevs.", ReferencePlansIcon, jumpTarget == HardwoodsJumpTarget.PLANS && referenceDocType == ReferenceDocType.PLANS_ELEVATIONS) {
                        onReferenceDocTypeChange(ReferenceDocType.PLANS_ELEVATIONS)
                        onJumpTargetChange(HardwoodsJumpTarget.PLANS)
                    })
                }
                if (hasThreeDAssets) {
                    add(DocControlOption("View 3D", ReferenceView3DIcon, jumpTarget == HardwoodsJumpTarget.THREE_D) {
                        onJumpTargetChange(HardwoodsJumpTarget.THREE_D)
                    })
                }
            }
        }
        KKCSlidingPillRow(
            options = options.map { KKCPillOption(it.label, it.isSelected, it.onClick, icon = it.icon) }
        )
    }

    if (jumpTarget == HardwoodsJumpTarget.THREE_D && hasThreeDAssets) {
        Model3DPane(
            modifier = modifier,
            folderName = jobFolderName,
            roomName = roomName,
            modelAvailable = hasThreeDAssets,
            serverPort = serverPort,
            serverError = serverError,
            isDarkTheme = isDarkTheme,
            onFullScreen = onThreeDFullScreen,
            onOpenIn3DApp = onOpenIn3DApp,
            onRoomSelected = onThreeDRoomSelected,
            headerSlot = docControls
        )
    } else {
        UnifiedReferenceViewer(
            navigatorInHeader = true,
            modifier = modifier,
            displayPage = currentPage,
            onDisplayPageChange = onCurrentPageChange,
            defaultPdfFilename = defaultPdfFilename,
            pdfFileForFilename = { filename ->
                jobRepository.getJobRootPdfFile(
                    jobFolderName = jobFolderName,
                    pdfFilename = filename,
                    preferDarkMode = isDarkTheme
                )
            },
            preferDarkMode = isDarkTheme,
            virtualMapping = virtualMapping,
            navigatorCabinetToPages = navigatorCabinetToPages,
            navigatorPlanViewLabels = navigatorPlanViewLabels,
            navigatorWarningMessage = if (referenceDocType == ReferenceDocType.ASSEMBLY) {
                assemblyVirtualSanitized.warningMessage
            } else {
                null
            },
            showDocControls = docControls,
            hasNavBarBelow = hasNavBarBelow,
            pdfMarkupStore = pdfMarkupStore,
            pdfMarkupJobFolderName = jobFolderName,
            markupEnabled = markupEnabled,
            onToggleMarkupEnabled = onToggleMarkupEnabled,
            markupToolState = markupToolState,
            ownsNavBarMarkupControls = ownsNavBarMarkupControls,
            continuousScrollEnabled = continuousScrollEnabled
        )
    }
}

@Composable
private fun HiddenMaterialMenuButton(
    hidden: Boolean,
    onAction: (action: String, scope: String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { expanded = true }, modifier = Modifier.size(40.dp)) {
            Icon(
                Icons.Default.MoreVert,
                contentDescription = "Hide material options",
                modifier = Modifier.size(22.dp)
            )
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        ) {
            if (hidden) {
                DropdownMenuItem(
                    text = { Text("Unhide for this job") },
                    onClick = {
                        expanded = false
                        onAction("unhide", "job")
                    }
                )
                DropdownMenuItem(
                    text = { Text("Remove from all-jobs auto-hide") },
                    onClick = {
                        expanded = false
                        onAction("unhide", "global")
                    }
                )
            } else {
                DropdownMenuItem(
                    text = { Text("Hide for this job") },
                    onClick = {
                        expanded = false
                        onAction("hide", "job")
                    }
                )
                DropdownMenuItem(
                    text = { Text("Hide for all future jobs") },
                    onClick = {
                        expanded = false
                        onAction("hide", "global")
                    }
                )
            }
        }
    }
}

@Composable
private fun MaterialSkipPill(
    skipped: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = KKCThemeColors.statusColors
    val borderColor = colors.skipBorder
    val fillColor = if (skipped) colors.skipBorder.copy(alpha = 0.88f) else Color.Transparent
    // Skips the whole material section; says so, so it isn't mistaken for a row's Skip.
    Surface(
        modifier = modifier
            .height(32.dp)
            .widthIn(min = 24.dp)
            .clickable(role = Role.Button) { onClick() },
        shape = RoundedCornerShape(8.dp),
        color = fillColor,
        border = BorderStroke(1.5.dp, borderColor.copy(alpha = 0.85f))
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = if (skipped) "Material skipped" else "Skip material",
                style = MaterialTheme.typography.labelMedium,
                color = if (skipped) Color.White else borderColor,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }
    }
}


fun hardwoodsBoardStockRowBackgroundTint(
    materialSkipped: Boolean,
    isNoneItem: Boolean,
    rowSkipped: Boolean,
    surfaceVariant: Color,
    status: KKCStatusColors
): Color = when {
    materialSkipped -> surfaceVariant.copy(alpha = 0.72f)
    isNoneItem -> surfaceVariant.copy(alpha = 0.38f)
    rowSkipped -> status.skipBg.copy(alpha = 0.08f)
    else -> surfaceVariant.copy(alpha = 0.46f)
}

@Composable
@OptIn(ExperimentalFoundationApi::class)
private fun HardwoodsBoardStockList(
    sections: List<BoardStockSourceSection>,
    jobFolderName: String,
    progressStore: HardwoodsProgressStore,
    sheetRipProgressStore: SheetRipProgressStore,
    sheetRipDone: Map<String, Boolean>,
    isSawRipEntry: Boolean,
    totalsDoneMap: Map<String, Int>,
    modifier: Modifier = Modifier,
    adminItems: List<AdminBoardStockItem> = emptyList(),
    sectionTitle: String = "Board Stock",
    onPreviewMolding: ((AdminBoardStockItem) -> Unit)? = null,
    selectedSource: BoardStockSource? = null,
    handoffFor: (AdminBoardStockItem) -> HandoffItemUi? = { null },
    /** Narrow list (landscape split): each row's controls go under its text. */
    narrow: Boolean = false
) {
    val statusColors = KKCThemeColors.statusColors
    val scope = rememberCoroutineScope()

    // Filter sections by selected source
    val sectionsToShow = if (selectedSource != null) {
        sections.filter { it.source == selectedSource }
    } else {
        sections
    }

    if (sectionsToShow.isEmpty() && adminItems.isEmpty()) {
        Box(modifier = modifier, contentAlignment = Alignment.Center) {
            Text("No rip cut lines found", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        return
    }

    // Rip cut list material sections start collapsed; the operator expands the ones they need.
    var expandedMaterialSections by rememberSaveable(jobFolderName, sectionsToShow, adminItems) {
        mutableStateOf(emptySet<String>())
    }
    val boardStockListState = rememberLazyListState()
    val boardStockSectionKeys = adminItems.map { "ADMIN|${it.material.ifBlank { "—" }}" }.distinct() +
        sectionsToShow.flatMap { section -> section.materials.map { "${section.source.name}|${it.material}" } }
    val boardStockExpansions = rememberLazySectionExpansions(boardStockSectionKeys, expandedMaterialSections, boardStockListState)
    val widthBandPalette = statusColors.widthBandPalette
    val widthColorBands = remember(sectionsToShow, widthBandPalette) {
        val seen = LinkedHashMap<String, Color>()
        var next = 0
        sectionsToShow.forEach { section ->
            section.materials.forEach { materialSection ->
                materialSection.rows.forEach { line ->
                    val key = normalizeWidthForGrouping(line.width)
                    if (key.isNotEmpty() && !seen.containsKey(key)) {
                        seen[key] = widthBandPalette[next % widthBandPalette.size]
                        next++
                    }
                }
            }
        }
        seen
    }

    LazyColumn(
        modifier = modifier,
        state = boardStockListState,
        contentPadding = PaddingValues(bottom = appNavBottomPadding(hardwoodsListBottomScrollPadding())),
        verticalArrangement = Arrangement.spacedBy(0.dp)
    ) {
        // Admin section shown for "All" (null) and "Stock/Custom" (MANUAL source)
        val showAdmin = selectedSource == null || selectedSource == BoardStockSource.MANUAL
        if (adminItems.isNotEmpty() && showAdmin) {
            val adminGroups = adminItems
                .groupBy { it.material.ifBlank { "—" } }
                .entries.sortedBy { it.key.lowercase() }
            stickyHeader(key = "admin-board-stock-label") {
                Surface(
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.28f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = HardwoodsBoardStockIcon,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = sectionTitle,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "${adminItems.size} items",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                        )
                    }
                }
            }
            adminGroups.forEach { (material, groupItems) ->
                val adminMatKey = "ADMIN|$material"
                val storedMaterialSkipped = progressStore.isAdminBoardStockMaterialSkipped(jobFolderName, material)
                val materialSkipped = hardwoodsEffectiveMaterialSkipped(groupItems, storedMaterialSkipped)
                val matTarget = if (materialSkipped) 0 else groupItems.sumOf { item ->
                    if (!showsHardwoodsBoardStockTallyControls(item, isSawRipEntry)) return@sumOf 0
                    if (item.feet == null) return@sumOf 0
                    val itemSkipped = allowsHardwoodsBoardStockSkip(item) &&
                        (totalsDoneMap[progressStore.makeAdminBoardStockSkipKey(material, item.id)] ?: 0) > 0
                    if (itemSkipped) 0 else kotlin.math.ceil(item.feet / item.ripLength.toDouble()).toInt().coerceAtLeast(0)
                }
                val matDone = if (materialSkipped) 0 else groupItems.sumOf { item ->
                    if (!showsHardwoodsBoardStockTallyControls(item, isSawRipEntry)) return@sumOf 0
                    if (item.feet == null) return@sumOf 0
                    val boards = kotlin.math.ceil(item.feet / item.ripLength.toDouble()).toInt().coerceAtLeast(0)
                    val itemSkipped = allowsHardwoodsBoardStockSkip(item) &&
                        (totalsDoneMap[progressStore.makeAdminBoardStockSkipKey(material, item.id)] ?: 0) > 0
                    if (itemSkipped) 0
                    else if (item.mode.equals("sheet", ignoreCase = true) && isSawRipEntry) {
                        resolveSheetRipTallyState(
                            totalsDoneMap[progressStore.makeAdminBoardStockTallyKey(material, item.id)],
                            sheetRipDone[item.id] == true,
                            boards
                        ).done.coerceAtMost(boards)
                    } else {
                        (totalsDoneMap[progressStore.makeAdminBoardStockTallyKey(material, item.id)] ?: 0).coerceIn(0, boards)
                    }
                }
                val matExpanded = adminMatKey in expandedMaterialSections
                stickyHeader(key = "admin-mat-header:$material") {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.38f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                    ) {
                        SectionProgressHeader(
                            title = material,
                            itemCount = groupItems.size,
                            done = matDone,
                            total = matTarget,
                            dimmed = materialSkipped,
                            skipped = materialSkipped,
                            expanded = matExpanded,
                            onToggleExpanded = {
                                expandedMaterialSections = if (matExpanded) {
                                    expandedMaterialSections - adminMatKey
                                } else {
                                    expandedMaterialSections + adminMatKey
                                }
                            },
                            headerActions = {
                                if (groupItems.any(::allowsHardwoodsBoardStockSkip)) {
                                    MaterialSkipPill(
                                        skipped = materialSkipped,
                                        onClick = {
                                            progressStore.setAdminBoardStockMaterialSkipped(
                                                jobFolderName, material, !materialSkipped
                                            )
                                        }
                                    )
                                }
                            },
                            inlineProgress = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
                val expansion = boardStockExpansions.getValue(adminMatKey)
                val adminEntries = adminBoardStockLazyRowEntries(material, groupItems.take(expansion.rowCount(groupItems.size)))
                items(items = adminEntries, key = { it.key }) { entry ->
                    val item = entry.item
                    val isDark = LocalKKCIsDarkTheme.current
                    val backdropColor = if (isDark) Color(0xFF22252A) else Color.White
                    Surface(
                        shape = if (entry.isLast) {
                            RoundedCornerShape(topStart = 0.dp, topEnd = 0.dp, bottomStart = 10.dp, bottomEnd = 10.dp)
                        } else {
                            RoundedCornerShape(0.dp)
                        },
                        color = backdropColor,
                        border = if (entry.isLast) BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)) else null,
                        shadowElevation = if (entry.isLast) 2.dp else 0.dp,
                        modifier = expansion.modifier().fillMaxWidth().padding(top = 0.dp, bottom = if (entry.isLast) 6.dp else 0.dp)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(6.dp),
                            verticalArrangement = Arrangement.spacedBy(0.dp)
                        ) {
                                handoffFor(item)?.let { HandoffTruckChip(it) }
                                @Suppress("NAME_SHADOWING")
                                val isNoneItem = item.feet == null
                                val showsTallyControls = showsHardwoodsBoardStockTallyControls(item, isSawRipEntry)
                                val allowsSkip = allowsHardwoodsBoardStockSkip(item)
                                val boards = if (isNoneItem) 0
                                             else kotlin.math.ceil(item.feet / item.ripLength.toDouble()).toInt().coerceAtLeast(0)
                                val tallyKey = progressStore.makeAdminBoardStockTallyKey(material, item.id)
                                val skipKey = progressStore.makeAdminBoardStockSkipKey(material, item.id)
                                val materialSkipApplied = isHardwoodsBoardStockMaterialSkipApplied(item, materialSkipped)
                                val itemSkipApplied = allowsSkip && (totalsDoneMap[skipKey] ?: 0) > 0
                                val itemSkipped = !isNoneItem && (materialSkipApplied || itemSkipApplied)
                                val sheetSawTally = item.mode.equals("sheet", ignoreCase = true) && isSawRipEntry
                                val sheetTallyState = if (sheetSawTally) {
                                    resolveSheetRipTallyState(
                                        totalsDoneMap[tallyKey],
                                        sheetRipDone[item.id] == true,
                                        boards
                                    )
                                } else null
                                val done = if (itemSkipped || isNoneItem) 0
                                           else sheetTallyState?.done
                                               ?: (totalsDoneMap[tallyKey] ?: 0).coerceAtLeast(0)
                                val rowState = when {
                                    isNoneItem   -> ProgressState.SKIPPED
                                    itemSkipped  -> ProgressState.SKIPPED
                                    boards <= 0  -> ProgressState.NOT_STARTED
                                    done >= boards -> ProgressState.COMPLETE
                                    done > 0     -> ProgressState.IN_PROGRESS
                                    else         -> ProgressState.NOT_STARTED
                                }
                                Surface(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp).heightIn(min = 60.dp),
                                    shape = RoundedCornerShape(10.dp),
                                    color = hardwoodsBoardStockRowBackgroundTint(
                                        materialSkipped = materialSkipApplied,
                                        isNoneItem = isNoneItem,
                                        rowSkipped = itemSkipped,
                                        surfaceVariant = MaterialTheme.colorScheme.surfaceVariant,
                                        status = statusColors
                                    ),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
                                    tonalElevation = 0.5.dp
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .width(3.dp).fillMaxHeight()
                                                .background(
                                                    if (isNoneItem) MaterialTheme.colorScheme.outlineVariant
                                                    else statusColors.inProgress
                                                )
                                        )
                                        // Items without a tally ("none needed", sheets off the saw) stay one line.
                                        HardwoodsRowLayout(
                                            // Compact controls stay inline with the item at every width.
                                            narrow = false,
                                            modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                                            info = {
                                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                Text(
                                                    item.name.ifBlank { "—" },
                                                    style = DimensionTextStyle.copy(fontSize = 16.sp, lineHeight = 20.sp, fontWeight = FontWeight.Bold),
                                                    maxLines = 1, overflow = TextOverflow.Ellipsis
                                                )
                                                hardwoodsBoardStockUnitLabel(item)?.let { unitLabel ->
                                                    Text(
                                                        unitLabel,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                                                    )
                                                }
                                                if (isNoneItem) {
                                                    Text("None needed for this job",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f))
                                                } else {
                                                    Text(hardwoodsBoardStockRequirementLabel(boards, item.ripLength, item.feet),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                }
                                            }
                                            if (item.moldingId != null && onPreviewMolding != null) {
                                                IconButton(onClick = { onPreviewMolding(item) }) {
                                                    Icon(Icons.Filled.Visibility, contentDescription = "Preview ${item.name}")
                                                }
                                            }
                                            },
                                            actions = {
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            if (isNoneItem) {
                                                Surface(shape = RoundedCornerShape(3.dp),
                                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)) {
                                                    Text("NONE", modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                                        style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                }
                                            } else if (showsTallyControls) {
                                                fun projectSheetSawCompletion(actualDone: Int) {
                                                    val projectionRevision = sheetRipProgressStore.nextProjectionRevision(jobFolderName, item.id)
                                                    scope.launch(Dispatchers.IO) {
                                                        sheetRipProgressStore.setDone(
                                                            jobFolderName,
                                                            item.id,
                                                            actualDone >= boards && boards > 0,
                                                            projectionRevision = projectionRevision
                                                        )
                                                    }
                                                }
                                                fun setSheetSawTally(nextDone: Int) {
                                                    val clampedDone = nextDone.coerceAtLeast(0)
                                                    progressStore.setAdminBoardStockDone(jobFolderName, material, item.id, clampedDone)
                                                    projectSheetSawCompletion(clampedDone)
                                                }
                                                fun adjustSheetSawTally(delta: Int) {
                                                    val actualDone = progressStore.adjustAdminBoardStockDone(
                                                        jobFolderName,
                                                        material,
                                                        item.id,
                                                        maxCount = boards,
                                                        delta = delta,
                                                        fallbackDoneCount = sheetTallyState?.done ?: 0
                                                    )
                                                    projectSheetSawCompletion(actualDone)
                                                }
                                                HardwoodsTallyStepper(
                                                    done = done,
                                                    total = boards,
                                                    state = rowState.toHardwoodsRowState(),
                                                    decrementDescription = "Done -",
                                                    incrementDescription = "Done +",
                                                    // Same enable rules as the old round buttons.
                                                    decrementEnabled = !itemSkipped && done > 0,
                                                    incrementEnabled = !itemSkipped,
                                                    onDecrement = {
                                                        if (sheetSawTally) adjustSheetSawTally(delta = -1)
                                                        else progressStore.decrementAdminBoardStockDone(jobFolderName, material, item.id, maxCount = boards)
                                                    },
                                                    onIncrement = {
                                                        if (sheetSawTally) adjustSheetSawTally(delta = 1)
                                                        else progressStore.incrementAdminBoardStockDone(jobFolderName, material, item.id, maxCount = boards)
                                                    },
                                                    onHoldDecrement = {
                                                        if (sheetSawTally) setSheetSawTally(0)
                                                        else progressStore.setAdminBoardStockDone(jobFolderName, material, item.id, doneCount = 0)
                                                        true
                                                    },
                                                    onHoldIncrement = {
                                                        if (done < boards && sheetSawTally) setSheetSawTally(boards)
                                                        else if (done < boards) progressStore.setAdminBoardStockDone(jobFolderName, material, item.id, doneCount = boards)
                                                        true
                                                    },
                                                    controls = HardwoodsControlsCompact
                                                )
                                                if (allowsSkip && !materialSkipped) {
                                                    HardwoodsSkipButton(
                                                        controls = HardwoodsControlsCompact,
                                                        skipped = itemSkipped,
                                                        label = if (itemSkipped) "Skipped" else "Skip",
                                                        onClick = { progressStore.setAdminBoardStockSkipped(jobFolderName, material, item.id, !itemSkipped) }
                                                    )
                                                }
                                            }
                                            }
                                            }
                                        )
                                    }
                            }
                        }
                    }
                }
            }
        }
        sectionsToShow.forEach { sourceSection ->
            val sourceKey = sourceSection.source.name
            if (selectedSource == null) {
                stickyHeader(key = "source-label:$sourceKey") {
                    Surface(
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f))
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = sourceSection.source.icon(),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(text = sourceSection.title,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            val rowCount = sourceSection.materials.sumOf { it.rows.size }
                            Text(text = "$rowCount items", style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f))
                        }
                    }
                }
            }
            sourceSection.materials.forEach { materialSection ->
                val materialKey = "$sourceKey|${materialSection.material}"
                val materialExpanded = materialKey in expandedMaterialSections
                val materialSkipped = progressStore.isBoardStockMaterialSkipped(
                    jobFolderName = jobFolderName, material = materialSection.material, source = sourceSection.source.name
                )
                val materialTarget = materialSection.rows.sumOf { line ->
                    val lineSkippedKey = progressStore.makeBoardStockRipSkipKey(line.material, line.normalizedWidth, line.source.name)
                    val lineSkipped = materialSkipped || ((totalsDoneMap[lineSkippedKey] ?: 0) > 0)
                    if (lineSkipped) 0 else line.neededRips
                }
                val materialDone = materialSection.rows.sumOf { line ->
                    val key = progressStore.makeBoardStockTallyKey(line.material, line.normalizedWidth, line.source.name)
                    val lineSkippedKey = progressStore.makeBoardStockRipSkipKey(line.material, line.normalizedWidth, line.source.name)
                    val lineSkipped = materialSkipped || ((totalsDoneMap[lineSkippedKey] ?: 0) > 0)
                    if (lineSkipped) 0 else (totalsDoneMap[key] ?: 0).coerceIn(0, line.neededRips)
                }
                stickyHeader(key = "rip-material:$sourceKey:${materialSection.material}") {
                    SectionProgressHeader(
                        title = materialSection.material,
                        itemCount = materialSection.rows.size,
                        done = materialDone,
                        total = materialTarget,
                        dimmed = materialSkipped,
                        skipped = materialSkipped,
                        expanded = materialExpanded,
                        onToggleExpanded = {
                            expandedMaterialSections = if (materialExpanded) {
                                expandedMaterialSections - materialKey
                            } else {
                                expandedMaterialSections + materialKey
                            }
                        },
                        headerActions = {
                            MaterialSkipPill(skipped = materialSkipped, onClick = {
                                progressStore.setBoardStockMaterialSkipped(jobFolderName = jobFolderName,
                                    material = materialSection.material, source = sourceSection.source.name, skipped = !materialSkipped)
                            })
                        },
                        inlineProgress = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                val expansion = boardStockExpansions.getValue(materialKey)
                val lineEntries = boardStockLazyRowEntries(
                    sourceKey = sourceKey,
                    material = materialSection.material,
                    rows = materialSection.rows.take(expansion.rowCount(materialSection.rows.size))
                )
                items(items = lineEntries, key = { it.key }) { entry ->
                    val line = entry.row
                    val isDark = LocalKKCIsDarkTheme.current
                    val backdropColor = if (isDark) Color(0xFF22252A) else Color.White
                    Surface(
                        shape = if (entry.isLast) {
                            RoundedCornerShape(topStart = 0.dp, topEnd = 0.dp, bottomStart = 10.dp, bottomEnd = 10.dp)
                        } else {
                            RoundedCornerShape(0.dp)
                        },
                        color = backdropColor,
                        border = if (entry.isLast) BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)) else null,
                        shadowElevation = if (entry.isLast) 2.dp else 0.dp,
                        modifier = expansion.modifier().fillMaxWidth().padding(top = 0.dp, bottom = if (entry.isLast) 6.dp else 0.dp)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(6.dp),
                            verticalArrangement = Arrangement.spacedBy(0.dp)
                        ) {
                                val key = progressStore.makeBoardStockTallyKey(line.material, line.normalizedWidth, line.source.name)
                                val lineSkippedKey = progressStore.makeBoardStockRipSkipKey(line.material, line.normalizedWidth, line.source.name)
                                val lineSkipped = materialSkipped || ((totalsDoneMap[lineSkippedKey] ?: 0) > 0)
                                val done = (totalsDoneMap[key] ?: 0).coerceAtLeast(0)
                                val widthBand = widthColorBands[normalizeWidthForGrouping(line.width)] ?: statusColors.notStarted
                                val rowState = when {
                                    lineSkipped -> ProgressState.SKIPPED
                                    line.neededRips <= 0 -> ProgressState.NOT_STARTED
                                    done >= line.neededRips -> ProgressState.COMPLETE
                                    done > 0 -> ProgressState.IN_PROGRESS
                                    else -> ProgressState.NOT_STARTED
                                }
                                val lineComplete = rowState == ProgressState.COMPLETE
                                Surface(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp).heightIn(min = 60.dp),
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (lineComplete) {
                                        statusColors.completeBorder.copy(alpha = 0.07f)
                                    } else {
                                        hardwoodsBoardStockRowBackgroundTint(
                                            materialSkipped = materialSkipped,
                                            isNoneItem = false,
                                            rowSkipped = lineSkipped,
                                            surfaceVariant = MaterialTheme.colorScheme.surfaceVariant,
                                            status = statusColors
                                        )
                                    },
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                                ) {
                                    val lineTextColor = if (lineComplete) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
                                    val canDecrementRip = !lineSkipped && done > 0
                                    val canIncrementRip = !lineSkipped && done < line.neededRips
                                    HardwoodsRowLayout(
                                        // Compact controls stay inline with the rip line at every width.
                                        narrow = false,
                                        modifier = Modifier.fillMaxWidth().padding(start = 10.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                                        info = {
                                        Box(
                                            modifier = Modifier
                                                .size(width = 6.dp, height = 30.dp)
                                                .background(widthBand, RoundedCornerShape(3.dp))
                                        )
                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                Text(line.width, style = HardwoodsRowDimensionStyle, color = lineTextColor, maxLines = 1)
                                                Text(
                                                    "Need ${line.neededRips} rip${if (line.neededRips == 1) "" else "s"}",
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = lineTextColor,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            Text("Total ${formatLinearFeet(line.totalFeet)} ft",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                        },
                                        actions = {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        HardwoodsTallyStepper(
                                            controls = HardwoodsControlsCompact,
                                            done = done,
                                            total = line.neededRips,
                                            state = rowState.toHardwoodsRowState(),
                                            decrementDescription = "Rip done -",
                                            incrementDescription = "Rip done +",
                                            onDecrement = { progressStore.decrementBoardStockRipDone(jobFolderName = jobFolderName, material = line.material, normalizedWidth = line.normalizedWidth, source = line.source.name, maxCount = line.neededRips) },
                                            onIncrement = { progressStore.incrementBoardStockRipDone(jobFolderName = jobFolderName, material = line.material, normalizedWidth = line.normalizedWidth, source = line.source.name, maxCount = line.neededRips) },
                                            onHoldDecrement = { if (canDecrementRip) { progressStore.setBoardStockRipDone(jobFolderName, line.material, line.normalizedWidth, line.source.name, 0); true } else false },
                                            onHoldIncrement = { if (canIncrementRip) { progressStore.setBoardStockRipDone(jobFolderName, line.material, line.normalizedWidth, line.source.name, line.neededRips); true } else false }
                                        )
                                        if (lineComplete && !lineSkipped) {
                                            Spacer(Modifier.width(HardwoodsControlsCompact.skipWidth))
                                        } else {
                                            HardwoodsSkipButton(
                                                controls = HardwoodsControlsCompact,
                                                skipped = lineSkipped,
                                                label = if (lineSkipped) "Skipped" else "Skip",
                                                onClick = {
                                                    progressStore.setBoardStockRipSkipped(jobFolderName, line.material, line.normalizedWidth, line.source.name, !lineSkipped)
                                                }
                                            )
                                        }
                                        }
                                        }
                                    )
                            }
                        }
                    }
                }
            }
        }
    }
}

// Shared with ClassicCutListTable.kt so the width-color-band map (built here) and the classic
// table's per-row lookup use the exact same normalization — a divergent normalizer would cause
// lookups to silently miss the map and fall back to no color band.
internal fun normalizeWidthForGrouping(width: String): String {
    val parsed = parseDimensionForSort(width)
    if (parsed != null) return "%.4f".format(parsed)
    return width.trim().lowercase()
}

private fun parseDimensionForSort(raw: String): Double? {
    val text = raw.trim().replace("\"", "")
    if (text.isEmpty()) return null
    text.toDoubleOrNull()?.let { return it }
    val mixedMatch = Regex("""^(-?\d+)\s+(\d+)\s*/\s*(\d+)$""").matchEntire(text)
    if (mixedMatch != null) {
        val whole = mixedMatch.groupValues[1].toDoubleOrNull() ?: return null
        val num = mixedMatch.groupValues[2].toDoubleOrNull() ?: return null
        val den = mixedMatch.groupValues[3].toDoubleOrNull()?.takeIf { it != 0.0 } ?: return null
        val frac = num / den
        return if (whole >= 0) whole + frac else whole - frac
    }
    val fracMatch = Regex("""^(-?\d+)\s*/\s*(\d+)$""").matchEntire(text)
    if (fracMatch != null) {
        val num = fracMatch.groupValues[1].toDoubleOrNull() ?: return null
        val den = fracMatch.groupValues[2].toDoubleOrNull()?.takeIf { it != 0.0 } ?: return null
        return num / den
    }
    val dashMixed = Regex("""^(-?\d+)-(\d+)\s*/\s*(\d+)$""").matchEntire(text)
    if (dashMixed != null) {
        val whole = dashMixed.groupValues[1].toDoubleOrNull() ?: return null
        val num = dashMixed.groupValues[2].toDoubleOrNull() ?: return null
        val den = dashMixed.groupValues[3].toDoubleOrNull()?.takeIf { it != 0.0 } ?: return null
        val frac = num / den
        return if (whole >= 0) whole + frac else whole - frac
    }
    return Regex("""-?\d+(?:\.\d+)?""").find(text)?.value?.toDoubleOrNull()
}


private fun buildHardwoodsPartSections(
    rows: List<HardwoodCutlistRow>,
    totals: List<HardwoodTotalsBlock>,
    sortMode: HardwoodsRowSortMode
): List<HardwoodsPartSection> {
    if (rows.isEmpty()) return emptyList()
    val rowsWithMaterial = rows.filter { !it.material.isNullOrBlank() }
    if (rowsWithMaterial.size == rows.size) {
        val grouped = LinkedHashMap<String, MutableList<HardwoodCutlistRow>>()
        rows.sortedWith(cutlistOrderComparator()).forEach { row ->
            val material = row.material?.trim().orEmpty().ifBlank { "Unassigned" }
            grouped.getOrPut(material) { mutableListOf() }.add(row)
        }
        return grouped.entries.map { (material, groupedRows) ->
            HardwoodsPartSection(
                material = material,
                pagesLabel = groupedRows.map { it.page }.distinct().sorted().joinToString(","),
                rows = groupedRows.sortedFor(sortMode)
            )
        }
    }
    if (totals.isEmpty()) {
        return listOf(
            HardwoodsPartSection(
                material = "Parts",
                pagesLabel = "",
                rows = rows.sortedFor(sortMode)
            )
        )
    }

    data class MaterialSpec(
        val material: String,
        val pagesLabel: String,
        val sourcePages: Set<Int>,
        val pairKeys: Set<String>
    )

    val specs = totals.mapIndexed { index, block ->
        val pages = block.sourcePages.ifEmpty { listOf(block.page) }.distinct().sorted()
        val pairCount = minOf(block.widthValues.size, block.lengthValues.size)
        val pairs = buildSet {
            for (i in 0 until pairCount) {
                val pair = dimensionPairKey(block.widthValues[i], block.lengthValues[i])
                if (pair.isNotEmpty()) add(pair)
            }
        }
        MaterialSpec(
            material = block.material?.takeIf { it.isNotBlank() } ?: "Material ${index + 1}",
            pagesLabel = pages.joinToString(","),
            sourcePages = pages.toSet(),
            pairKeys = pairs
        )
    }

    val sectionRows = LinkedHashMap<String, MutableList<HardwoodCutlistRow>>()
    val sectionPages = LinkedHashMap<String, String>()
    specs.forEach { spec ->
        sectionRows.putIfAbsent(spec.material, mutableListOf())
        sectionPages.putIfAbsent(spec.material, spec.pagesLabel)
    }
    val unassigned = mutableListOf<HardwoodCutlistRow>()
    var previousMaterial: String? = null

    val orderedRows = rows.sortedWith(cutlistOrderComparator())
    orderedRows.forEach { row ->
        val pair = dimensionPairKey(row.width, row.length)
        val pairMatches = specs.filter { pair.isNotEmpty() && pair in it.pairKeys }
        val pageMatches = specs.filter { row.page in it.sourcePages }

        val chosenMaterial = when {
            pairMatches.size == 1 -> pairMatches.first().material
            pairMatches.size > 1 -> pairMatches.firstOrNull { it.material == previousMaterial }?.material ?: pairMatches.first().material
            pageMatches.size == 1 -> pageMatches.first().material
            pageMatches.size > 1 -> pageMatches.firstOrNull { it.material == previousMaterial }?.material ?: pageMatches.first().material
            previousMaterial != null -> previousMaterial
            else -> null
        }

        if (chosenMaterial == null) {
            unassigned += row
        } else {
            sectionRows.getOrPut(chosenMaterial) { mutableListOf() }.add(row)
            previousMaterial = chosenMaterial
        }
    }

    val sections = mutableListOf<HardwoodsPartSection>()
    specs.forEach { spec ->
        val rowsForSection = sectionRows[spec.material].orEmpty()
        if (rowsForSection.isNotEmpty()) {
            sections += HardwoodsPartSection(
                material = spec.material,
                pagesLabel = sectionPages[spec.material].orEmpty(),
                rows = rowsForSection.sortedFor(sortMode)
            )
        }
    }

    if (unassigned.isNotEmpty()) {
        sections += HardwoodsPartSection(
            material = "Unassigned",
            pagesLabel = "",
            rows = unassigned.sortedFor(sortMode)
        )
    }

    return if (sections.isEmpty()) {
        listOf(
            HardwoodsPartSection(
                material = "Parts",
                pagesLabel = "",
                rows = rows.sortedFor(sortMode)
            )
        )
    } else {
        sections
    }
}

/** Groups door-panel rows into one section per cabinet number, sorted numerically. */
private fun buildCabinetSections(rows: List<HardwoodCutlistRow>): List<HardwoodsPartSection> {
    if (rows.isEmpty()) return emptyList()
    val grouped = LinkedHashMap<String, MutableList<HardwoodCutlistRow>>()
    rows.forEach { row ->
        val firstCab = row.cabinets.firstOrNull()?.trim()?.takeIf { it.isNotBlank() }
            ?: row.rawCabinetText.split(",").firstOrNull()
                ?.trim()?.replace(Regex("""\(.*"""), "")?.trim()?.takeIf { it.isNotBlank() }
            ?: "—"
        grouped.getOrPut(firstCab) { mutableListOf() }.add(row)
    }
    return grouped.entries
        .sortedWith(compareBy { it.key.toIntOrNull() ?: Int.MAX_VALUE })
        .map { (cab, groupedRows) ->
            HardwoodsPartSection(
                material = "Cabinet $cab",
                pagesLabel = "",
                rows = groupedRows.sortedWith(cutlistOrderComparator())
            )
        }
}

/** Groups door-panel rows into one section per room, using a cabinet→room lookup. */
private fun buildRoomSections(
    rows: List<HardwoodCutlistRow>,
    cabinetToRoom: Map<String, String>
): List<HardwoodsPartSection> {
    if (rows.isEmpty()) return emptyList()
    val grouped = LinkedHashMap<String, MutableList<HardwoodCutlistRow>>()
    rows.forEach { row ->
        val firstCab = row.cabinets.firstOrNull()?.trim()?.takeIf { it.isNotBlank() }
            ?: row.rawCabinetText.split(",").firstOrNull()
                ?.trim()?.replace(Regex("""\(.*"""), "")?.trim()
        val room = (firstCab?.let { cabinetToRoom[it] })?.takeIf { it.isNotBlank() }
            ?: "Unassigned"
        grouped.getOrPut(room) { mutableListOf() }.add(row)
    }
    return grouped.entries
        .sortedBy { it.key }
        .map { (room, groupedRows) ->
            HardwoodsPartSection(
                material = room,
                pagesLabel = "",
                rows = groupedRows.sortedWith(
                    compareBy<HardwoodCutlistRow> { it.cabinets.firstOrNull()?.toIntOrNull() ?: Int.MAX_VALUE }
                        .then(cutlistOrderComparator())
                )
            )
        }
}

private fun dimensionPairKey(width: String, length: String): String {
    val w = dimensionKey(width)
    val l = dimensionKey(length)
    if (w.isEmpty() && l.isEmpty()) return ""
    return "$w|$l"
}

private fun dimensionKey(raw: String): String {
    val parsed = parseDimensionForSort(raw)
    if (parsed != null) return "%.4f".format(parsed)
    return raw.trim().lowercase()
}

private fun parseLinearFeetValue(raw: String): Double {
    return parseDimensionForSort(raw)?.coerceAtLeast(0.0) ?: 0.0
}

private fun formatLinearFeet(value: Double): String {
    val safe = value.coerceAtLeast(0.0)
    val whole = safe.toInt().toDouble()
    if (kotlin.math.abs(safe - whole) < 0.0001) {
        return whole.toInt().toString()
    }
    return "%.3f".format(safe).trimEnd('0').trimEnd('.')
}

internal fun applyDoorCutMaterialFilter(
    rows: List<HardwoodCutlistRow>,
    selectedDocType: HardwoodDocType,
    filter: DoorCutMaterialFilter,
    rawCutlistIndexJson: String?
): List<HardwoodCutlistRow> {
    if (selectedDocType != HardwoodDocType.DOOR_CUT_LIST) return rows
    val metadata = parseDoorCutUnitTypeMetadata(rawCutlistIndexJson)
    // Without unit-type metadata sheet rows can't be told apart, so both filters show everything.
    if (!metadata.hasUnitTypeMetadata) return rows
    val sheetRows = filterDoorCutRowsToSheets(rows, metadata)
    return when (filter) {
        DoorCutMaterialFilter.Plywood -> sheetRows
        DoorCutMaterialFilter.Hardwood -> {
            val sheetRowSet = sheetRows.toHashSet()
            rows.filterNot { it in sheetRowSet }
        }
    }
}

