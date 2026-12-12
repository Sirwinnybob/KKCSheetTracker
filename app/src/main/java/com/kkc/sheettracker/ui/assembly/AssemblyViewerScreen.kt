package com.kkc.sheettracker.ui.assembly

import com.kkc.sheettracker.ui.components.AppContentScaffold
import com.kkc.sheettracker.ui.components.KKCHeaderTextButton
import com.kkc.sheettracker.ui.components.KKCStripButton
import com.kkc.sheettracker.ui.components.LocalKKCSideHeader
import com.kkc.sheettracker.ui.components.appNavBottomPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import com.kkc.sheettracker.ui.components.kkcPillIndicator
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.layout.onSizeChanged
import com.kkc.sheettracker.logging.AppLog
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Checkbox
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import com.kkc.sheettracker.ui.components.icons.ViewerContinuousIcon
import com.kkc.sheettracker.ui.components.icons.ViewerExitFullscreenIcon
import com.kkc.sheettracker.ui.components.icons.ViewerFullscreenIcon
import com.kkc.sheettracker.ui.components.icons.ViewerSheetListIcon
import com.kkc.sheettracker.ui.components.icons.ViewerSinglePageIcon
import com.kkc.sheettracker.ui.components.doorcutlist.CutListDocument
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.ExperimentalMaterial3Api
import com.kkc.sheettracker.ui.components.KKCSlidingTabRow
import com.kkc.sheettracker.ui.components.KKCTabItem
import androidx.compose.ui.graphics.vector.ImageVector
import com.kkc.sheettracker.ui.components.icons.LibraryStandardsIcon
import com.kkc.sheettracker.ui.components.icons.ReferenceAssemblyIcon
import com.kkc.sheettracker.ui.components.icons.ReferenceDeliverySheetIcon
import com.kkc.sheettracker.ui.components.icons.ReferenceDocumentIcon
import com.kkc.sheettracker.ui.components.icons.ReferencePlansIcon
import com.kkc.sheettracker.ui.components.icons.ReferencePullsIcon
import com.kkc.sheettracker.ui.components.icons.ReferenceView3DIcon
import com.kkc.sheettracker.ui.components.rememberKKCPillStyle
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import com.kkc.sheettracker.data.AdminModeController
import com.kkc.sheettracker.data.ArchiveLifecycleClient
import com.kkc.sheettracker.data.ClockInState
import com.kkc.sheettracker.ui.components.ClockInButton
import com.kkc.sheettracker.ui.components.LocalLowEndMode
import com.kkc.sheettracker.ui.detail.ArchiveLifecycleActionSheet
import com.kkc.sheettracker.ui.detail.archiveActionVisible
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.produceState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.PaddingValues
import com.kkc.sheettracker.ui.components.ImmersiveSystemBars
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalContext
import com.kkc.sheettracker.data.AssemblyPaneView
import com.kkc.sheettracker.data.AssemblyStateStore
import com.kkc.sheettracker.data.AssemblyViewLayout
import com.kkc.sheettracker.data.JobRepository
import com.kkc.sheettracker.data.PdfMarkupStore
import com.kkc.sheettracker.data.SpecialtyStateStore
import com.kkc.sheettracker.data.models.AssemblyBomEntry
import com.kkc.sheettracker.data.models.AssemblyCabinetParts
import com.kkc.sheettracker.data.models.AssemblyCncPart
import com.kkc.sheettracker.data.models.AssemblyHardwoodRow
import com.kkc.sheettracker.data.models.AssemblyJob
import androidx.compose.material3.Card
import com.kkc.sheettracker.data.models.CabinetSheetIndex
import com.kkc.sheettracker.data.models.JobPdfCatalog
import com.kkc.sheettracker.data.models.ReferenceDocType
import com.kkc.sheettracker.data.models.SheetStatus
import com.kkc.sheettracker.data.models.ScanStatus
import com.kkc.sheettracker.ui.components.AdaptiveSplitLayout
import com.kkc.sheettracker.ui.components.SplitFullscreen
import com.kkc.sheettracker.ui.components.headerBackground
import com.kkc.sheettracker.ui.components.ImmersiveDialogDecor
import com.kkc.sheettracker.ui.components.LocalNavBarDecoration
import com.kkc.sheettracker.ui.components.NavBarSearchDecoration
import com.kkc.sheettracker.ui.components.StatusChip
import dev.chrisbanes.haze.HazeDefaults
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.hazeSource
import com.kkc.sheettracker.ui.markup.PdfMarkupToolState
import com.kkc.sheettracker.ui.markup.rememberPdfMarkupToolState
import com.kkc.sheettracker.ui.viewer.UnifiedReferenceViewer
import com.kkc.sheettracker.ui.viewer.UnifiedVirtualPageMapping
import com.kkc.sheettracker.ui.viewer.UnifiedVirtualPageSource
import com.kkc.sheettracker.ui.viewer.buildPlanViewLabelsFromPageToRoom
import com.kkc.sheettracker.ui.viewer.extractRoomDisplayName
import com.kkc.sheettracker.ui.viewer.sanitizeVirtualAssemblyData
import com.kkc.sheettracker.viewer3d.Model3DPane
import com.kkc.sheettracker.viewer3d.findMediumGlbForRoom
import com.kkc.sheettracker.viewer3d.ViewerServer
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val ROOM_PAREN_REGEX = Regex("""\(([^)]+)\)""")
private val ROOM_ILLEGAL_CHARS_REGEX = Regex("""[/\\:*?"<>|]""")
private val ROOM_WHITESPACE_REGEX = Regex("""\s+""")

private enum class FullscreenPane {
    NONE,
    FIRST,
    SECOND
}

private enum class PaneSource {
    PLANS,
    ASSEMBLY,
    DELIVERY,
    PULLS,
    OTHER,
    THREE_D,
    CHECKLIST
}

private enum class PaneSlot {
    FIRST,
    SECOND
}

private fun PaneSource.isPdfSource(): Boolean {
    return this == PaneSource.PLANS ||
        this == PaneSource.ASSEMBLY ||
        this == PaneSource.DELIVERY ||
        this == PaneSource.PULLS ||
        this == PaneSource.OTHER
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AssemblyViewerScreen(
    jobRepository: JobRepository,
    assemblyStateStore: AssemblyStateStore,
    specialtyStateStore: SpecialtyStateStore,
    jobFolderName: String,
    basePath: String = "",
    startPageAssembly: Int,
    startPagePlans: Int,
    initialSource: String? = null,
    initialCabinet: String? = null,
    initialRoom: String? = null,
    initialLayout: AssemblyViewLayout? = null,
    initialFirstPane: AssemblyPaneView? = null,
    initialSecondPane: AssemblyPaneView? = null,
    initialHideUi: Boolean = false,
    refreshGeneration: Long = 0L,
    continuousScrollDefault: Boolean = false,
    isDarkTheme: Boolean,
    onBack: () -> Unit,
    isClockedInHere: Boolean = false,
    onClockIn: (jobNumber: String, jobName: String) -> Unit = { _, _ -> },
    onLeaveWhileClockedIn: () -> Unit = {},
    onUiVisibilityChanged: (Boolean) -> Unit = {},
    clockInState: ClockInState? = null,
    overridePdfMarkupStore: PdfMarkupStore? = null,
    pdfMarkupReadOnly: Boolean = false,
    tabletId: String = "",
    archiveClientFactory: (suspend () -> ArchiveLifecycleClient?)? = null,
    onArchiveCompleted: () -> Unit = {}
) {
    val sheetIndex by produceState<CabinetSheetIndex?>(
        initialValue = null,
        key1 = jobFolderName,
        key2 = refreshGeneration
    ) {
        value = withContext(Dispatchers.IO) {
            assemblyStateStore.getCabinetSheetIndex(jobFolderName)
        }
    }
    // Only used for the Clock-In button's job number/name label -- not needed to resolve or
    // render the Plans/Assembly PDF panes, so it loads off the main thread like the panes'
    // own data below and never blocks the split view from painting.
    val assemblyJobInfo by produceState<AssemblyJob?>(
        initialValue = null,
        key1 = jobFolderName,
        key2 = refreshGeneration
    ) {
        value = withContext(Dispatchers.IO) {
            assemblyStateStore.getJob(jobFolderName)
        }
    }
    val clockInJobNumber = assemblyJobInfo?.jobNumber ?: jobFolderName
    val clockInJobName = assemblyJobInfo?.jobName ?: ""
    fun parseInitialSource(raw: String?): PaneSource? = when (raw?.trim()?.lowercase()) {
        "3d", "three_d", "threed" -> PaneSource.THREE_D
        "assembly" -> PaneSource.ASSEMBLY
        "plans", "plans_elevations", "elevations" -> PaneSource.PLANS
        else -> null
    }
    val initialPaneSource = parseInitialSource(initialSource)

    val enteredVia3D = initialPaneSource == PaneSource.THREE_D
    // Nullable so "still resolving" (null) is distinguishable from "resolved, no such PDF" ("") --
    // produceState resets to initialValue every time a key changes (e.g. once sheetIndex itself
    // finishes loading), so without this the pane would flash "PDF not found" during that reset,
    // not just on first entry. assemblyFilename below is the non-loading-aware convenience value
    // for everything that doesn't care about the distinction.
    val assemblyFilenameOrNull by produceState<String?>(
        initialValue = null,
        key1 = sheetIndex,
        key2 = jobFolderName,
        key3 = refreshGeneration
    ) {
        value = sheetIndex?.documents?.assembly?.pdfFilename?.takeIf { it.isNotBlank() }
            ?: withContext(Dispatchers.IO) {
                jobRepository.findReferencePdfFilename(jobFolderName, ReferenceDocType.ASSEMBLY)
            }.orEmpty()
    }
    val assemblyFilename = assemblyFilenameOrNull.orEmpty()
    val assemblyVirtualRawMap = remember(sheetIndex) {
        sheetIndex?.documents?.assembly?.virtualCombined?.virtualPageToSource
            ?.mapNotNull { (virtualPageKey, source) ->
                val virtualPage = virtualPageKey.toIntOrNull() ?: return@mapNotNull null
                if (virtualPage <= 0) return@mapNotNull null
                virtualPage to UnifiedVirtualPageSource(
                    pdfFilename = source.pdfFilename,
                    page = source.page,
                    cabinet = source.cabinet,
                    sourceVariant = source.variant
                )
            }
            ?.toMap()
            .orEmpty()
    }
    val assemblyVirtualTotalPagesRaw = remember(sheetIndex) {
        (sheetIndex?.documents?.assembly?.virtualCombined?.totalVirtualPages ?: 0).coerceAtLeast(0)
    }
    val assemblyVirtualSanitized = remember(
        assemblyVirtualTotalPagesRaw,
        assemblyFilename,
        assemblyVirtualRawMap,
        sheetIndex
    ) {
        sanitizeVirtualAssemblyData(
            totalVirtualPages = assemblyVirtualTotalPagesRaw,
            defaultPdfFilename = assemblyFilename,
            sourceByDisplayPage = assemblyVirtualRawMap,
            cabinetToPages = sheetIndex?.documents?.assembly?.virtualCombined?.cabinetToPages.orEmpty()
        )
    }
    val assemblyVirtualMapping = remember(assemblyVirtualSanitized) { assemblyVirtualSanitized.mapping }
    val assemblyVirtualTotalPages = assemblyVirtualMapping?.totalDisplayPages ?: 0
    val hasVirtualAssembly = assemblyVirtualMapping != null && assemblyVirtualTotalPages > 0
    val assemblyNavigatorCabinetToPages = remember(sheetIndex, assemblyVirtualSanitized, hasVirtualAssembly) {
        if (hasVirtualAssembly) {
            assemblyVirtualSanitized.cabinetToPages
        } else {
            sheetIndex?.documents?.assembly?.cabinetToPages.orEmpty()
        }
    }
    // See assemblyFilenameOrNull above for why this stays nullable.
    val plansFilenameOrNull by produceState<String?>(
        initialValue = null,
        key1 = sheetIndex,
        key2 = jobFolderName,
        key3 = refreshGeneration
    ) {
        value = sheetIndex?.documents?.plansElevations?.pdfFilename?.takeIf { it.isNotBlank() }
            ?: withContext(Dispatchers.IO) {
                jobRepository.findReferencePdfFilename(jobFolderName, ReferenceDocType.PLANS_ELEVATIONS)
            }.orEmpty()
    }
    val plansFilename = plansFilenameOrNull.orEmpty()
    val plansNavigatorPlanViewLabels = remember(sheetIndex) {
        val pageToRoom = sheetIndex?.documents?.plansElevations?.pageDetails
            .orEmpty()
            .mapNotNull { (pageKey, detail) ->
                val page = pageKey.toIntOrNull() ?: return@mapNotNull null
                val room = extractRoomDisplayName(detail.room) ?: return@mapNotNull null
                page to room
            }
            .toMap()
        buildPlanViewLabelsFromPageToRoom(pageToRoom)
    }
    val pdfCatalog by produceState<JobPdfCatalog?>(
        initialValue = null,
        key1 = jobFolderName,
        key2 = refreshGeneration
    ) {
        value = withContext(Dispatchers.IO) {
            jobRepository.getJobPdfCatalog(jobFolderName)
        }
    }
    val deliveryFilename = remember(pdfCatalog?.deliverySheet) {
        pdfCatalog?.deliverySheet?.pdfFilename.orEmpty()
    }
    val pullsFilename = remember(pdfCatalog?.pullsSheet) {
        pdfCatalog?.pullsSheet?.pdfFilename.orEmpty()
    }
    val unmanagedOtherPdfNames = remember(pdfCatalog?.otherDocs) {
        pdfCatalog?.otherDocs?.map { it.pdfFilename }.orEmpty()
    }

    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("kkc_ui_prefs", android.content.Context.MODE_PRIVATE) }
    val resumePrefix = remember(jobFolderName) { "assembly_resume_v1_${jobFolderName}" }
    // Per-pane, NOT shared — each pane tracks its own Assembly/Plans page independently so
    // selecting the same doc type in both panes doesn't lock them together. Both panes seed
    // from the same resume value on first load (there's only ever one saved "last position"),
    // but diverge as soon as either pane is navigated on its own.
    val firstPaneAssemblyPageState: MutableIntState = rememberSaveable(startPageAssembly) {
        mutableIntStateOf(prefs.getInt("${resumePrefix}_assembly_page", startPageAssembly).coerceAtLeast(1))
    }
    val secondPaneAssemblyPageState: MutableIntState = rememberSaveable(startPageAssembly) {
        mutableIntStateOf(prefs.getInt("${resumePrefix}_assembly_page", startPageAssembly).coerceAtLeast(1))
    }
    val firstPanePlansPageState: MutableIntState = rememberSaveable(startPagePlans) {
        mutableIntStateOf(prefs.getInt("${resumePrefix}_plans_page", startPagePlans).coerceAtLeast(1))
    }
    val secondPanePlansPageState: MutableIntState = rememberSaveable(startPagePlans) {
        mutableIntStateOf(prefs.getInt("${resumePrefix}_plans_page", startPagePlans).coerceAtLeast(1))
    }
    var searchText by rememberSaveable(stateSaver = androidx.compose.ui.text.input.TextFieldValue.Saver) {
        mutableStateOf(androidx.compose.ui.text.input.TextFieldValue(""))
    }
    var lastSearchedCabinet by rememberSaveable { mutableStateOf("") }
    var contextLine by remember { mutableStateOf("") }
    var showPartsSheet by remember { mutableStateOf(false) }
    var showArchiveActionSheet by remember(jobFolderName) { mutableStateOf(false) }
    var showDrawerFrontList by rememberSaveable(jobFolderName) { mutableStateOf(false) }
    val adminEnabled by AdminModeController.enabled.collectAsState()
    var fullscreenPane by rememberSaveable(initialSource) {
    val saved = if (enteredVia3D) null else prefs.getString("${resumePrefix}_fullscreen", null)
    mutableStateOf(
        runCatching { saved?.let { FullscreenPane.valueOf(it) } }.getOrNull()
            ?: when {
                enteredVia3D -> FullscreenPane.FIRST
                initialLayout == AssemblyViewLayout.SINGLE -> FullscreenPane.FIRST
                else -> FullscreenPane.NONE
            }
    )
}

    // True fullscreen: hide system bars for the lifetime of this screen.
    ImmersiveSystemBars()
    // Tap-to-show/hide overlay UI (top bar + floating controls + bottom nav).
    var showUi by rememberSaveable { mutableStateOf(!initialHideUi) }
    // Restore bottom nav visibility when navigating back.
    DisposableEffect(Unit) { onDispose { onUiVisibilityChanged(true) } }

    var firstPaneSource by rememberSaveable(initialSource) {
    val saved = if (enteredVia3D) null else prefs.getString("${resumePrefix}_first_source", null)
    mutableStateOf(
        runCatching { saved?.let { PaneSource.valueOf(it) } }.getOrNull()
            ?: initialPaneSource
            ?: initialFirstPane?.toPaneSource()
            ?: PaneSource.PLANS
    )
}
    var secondPaneSource by rememberSaveable(initialSource) {
    val saved = if (enteredVia3D) null else prefs.getString("${resumePrefix}_second_source", null)
    mutableStateOf(
        runCatching { saved?.let { PaneSource.valueOf(it) } }.getOrNull()
            ?: initialSecondPane?.toPaneSource()
            ?: PaneSource.ASSEMBLY
    )
}
    var firstPaneOtherFilename by rememberSaveable { mutableStateOf<String?>(null) }
    var secondPaneOtherFilename by rememberSaveable { mutableStateOf<String?>(null) }
    val firstPaneDeliveryPageState: MutableIntState = rememberSaveable { mutableIntStateOf(1) }
    val secondPaneDeliveryPageState: MutableIntState = rememberSaveable { mutableIntStateOf(1) }
    val firstPanePullsPageState: MutableIntState = rememberSaveable { mutableIntStateOf(1) }
    val secondPanePullsPageState: MutableIntState = rememberSaveable { mutableIntStateOf(1) }
    val firstPaneOtherPageState: MutableIntState = rememberSaveable(firstPaneOtherFilename) { mutableIntStateOf(1) }
    val secondPaneOtherPageState: MutableIntState = rememberSaveable(secondPaneOtherFilename) { mutableIntStateOf(1) }
    // Keyed lookup for per-doc-type page state — replaces a positional-argument list that grew
    // by one parameter (and one call-site edit at every read/write site) each time a new
    // PaneSource doc type was added. THREE_D/CHECKLIST are intentionally absent: they have no
    // real page state (sourcePage/setSourcePage treat a missing key as page 1 / no-op).
    val firstPanePages: Map<PaneSource, MutableIntState> = mapOf(
        PaneSource.PLANS to firstPanePlansPageState,
        PaneSource.ASSEMBLY to firstPaneAssemblyPageState,
        PaneSource.DELIVERY to firstPaneDeliveryPageState,
        PaneSource.PULLS to firstPanePullsPageState,
        PaneSource.OTHER to firstPaneOtherPageState
    )
    val secondPanePages: Map<PaneSource, MutableIntState> = mapOf(
        PaneSource.PLANS to secondPanePlansPageState,
        PaneSource.ASSEMBLY to secondPaneAssemblyPageState,
        PaneSource.DELIVERY to secondPaneDeliveryPageState,
        PaneSource.PULLS to secondPanePullsPageState,
        PaneSource.OTHER to secondPaneOtherPageState
    )
    var firstPaneTotalPages by remember { mutableIntStateOf(0) }
    var secondPaneTotalPages by remember { mutableIntStateOf(0) }
    var sharedPdfMarkupEnabled by rememberSaveable { mutableStateOf(false) }
    var continuousScrollEnabled by rememberSaveable(jobFolderName) { mutableStateOf(continuousScrollDefault) }
    val sharedPdfMarkupToolState = rememberPdfMarkupToolState()
    var firstPaneTocRequestToken by remember { mutableIntStateOf(0) }
    var secondPaneTocRequestToken by remember { mutableIntStateOf(0) }
    var otherPickerTarget by remember { mutableStateOf<PaneSlot?>(null) }
    var serverPort by remember { mutableIntStateOf(0) }
    var viewerServerError by remember { mutableStateOf<String?>(null) }
    var detectedRoom by rememberSaveable(initialRoom) { mutableStateOf(initialRoom) }
    // Room picked inside the 3D viewer itself (it switches rooms without reloading). Resets when
    // the app-side detected room changes so "Open in 3D APP" follows whichever is most recent.
    var selected3DRoom by remember(detectedRoom) { mutableStateOf<String?>(null) }
    val modelAvailable = remember(basePath, jobFolderName, detectedRoom) {
        basePath.isNotBlank() && findMediumGlbForRoom(File(basePath), jobFolderName, detectedRoom) != null
    }
    val pdfMarkupStore = overridePdfMarkupStore ?: remember(pdfMarkupReadOnly) {
        val trackerPrefs = context.getSharedPreferences("kkc_tracker", android.content.Context.MODE_PRIVATE)
        val storedBasePath = trackerPrefs.getString("base_path", null)
        val tabletId = trackerPrefs.getString("tablet_id", null)
        if (storedBasePath.isNullOrBlank() || tabletId.isNullOrBlank()) {
            null
        } else {
            PdfMarkupStore(File(storedBasePath), tabletId, readOnly = pdfMarkupReadOnly)
        }
    }

    LaunchedEffect(firstPaneAssemblyPageState.intValue, firstPanePlansPageState.intValue, firstPaneSource, secondPaneSource, fullscreenPane) {
    if (enteredVia3D) return@LaunchedEffect
    // Resume only remembers one position per doc type — the first pane's, since that's the
    // primary/default pane. The second pane always reseeds from this same value on next open.
    prefs.edit()
            .putInt("${resumePrefix}_assembly_page", firstPaneAssemblyPageState.intValue)
            .putInt("${resumePrefix}_plans_page", firstPanePlansPageState.intValue)
            .putString("${resumePrefix}_first_source", firstPaneSource.name)
            .putString("${resumePrefix}_second_source", secondPaneSource.name)
            .putString("${resumePrefix}_fullscreen", fullscreenPane.name)
            .apply()
    }
    DisposableEffect(basePath, jobFolderName) {
        AppLog.d("AssemblyViewer", "DisposableEffect: basePath='$basePath' job='$jobFolderName'")
        if (basePath.isBlank()) {
            android.util.Log.w("AssemblyViewer", "basePath blank — skipping server start")
            serverPort = 0
            viewerServerError = "Base path is blank"
            return@DisposableEffect onDispose {}
        }
        val server = ViewerServer(context, File(basePath))
        val startResult = server.startWithRetry()
        serverPort = startResult.port
        viewerServerError = startResult.error
        AppLog.d("AssemblyViewer", "serverPort set to $serverPort, viewerServerError=${viewerServerError ?: "none"}")
        onDispose { server.stop() }
    }

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    val cabinetParts by produceState<AssemblyCabinetParts?>(
        initialValue = null,
        key1 = jobFolderName,
        key2 = lastSearchedCabinet
    ) {
        value = if (lastSearchedCabinet.isBlank()) null
        else withContext(Dispatchers.IO) {
            assemblyStateStore.deriveCabinetParts(jobFolderName, lastSearchedCabinet)
        }
    }

    fun extractRoomFolder(roomText: String?): String? =
        roomText?.let {
            val raw = ROOM_PAREN_REGEX.find(it)?.groupValues?.get(1)?.uppercase()
                ?: it.uppercase().takeIf { it.isNotBlank() }
            raw?.replace(ROOM_ILLEGAL_CHARS_REGEX, " ")
                ?.replace(ROOM_WHITESPACE_REGEX, " ")
                ?.trim()
                ?.takeIf { s -> s.isNotBlank() }
        }

    val assemblyPageDetails = remember(sheetIndex) {
        sheetIndex?.documents?.assembly?.virtualCombined?.pageDetails
            ?.takeIf { it.isNotEmpty() }
            ?: sheetIndex?.documents?.assembly?.pageDetails.orEmpty()
    }

    fun roomForAssemblyPage(page: Int): String? =
        extractRoomFolder(assemblyPageDetails[page.toString()]?.room)

    fun firstAlphabeticalRoomFromIndex(): Pair<String, Int>? {
        return assemblyPageDetails
            .mapNotNull { (pageKey, detail) ->
                val page = pageKey.toIntOrNull() ?: return@mapNotNull null
                val room = extractRoomFolder(detail.room) ?: return@mapNotNull null
                room to page
            }
            .sortedWith(compareBy<Pair<String, Int>> { it.first }.thenBy { it.second })
            .firstOrNull()
    }

    fun resolveRoomDae(room: String?): File? {
        if (room == null || basePath.isBlank()) return null
        val roomDir = File("$basePath/$jobFolderName/3D/$room")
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
        // AssimpAndroid calls uri.getPath() and needs a file:// URI with a real path.
        // Temporarily relax StrictMode to allow file:// URIs to cross process boundaries.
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

    fun jumpToCabinet(cab: String) {
        val normalized = cab.trim()
        if (normalized.isBlank()) return
        val (assemblyTarget, plansTarget) = assemblyStateStore.getCabinetJumpPages(jobFolderName, normalized)
        // Explicit jump moves BOTH panes to the searched cabinet — a deliberate navigation
        // action, unlike passive page-turning/scrolling which stays decoupled per pane.
        if (assemblyTarget != null) {
            firstPaneAssemblyPageState.intValue = assemblyTarget
            secondPaneAssemblyPageState.intValue = assemblyTarget
        }
        if (plansTarget != null) {
            firstPanePlansPageState.intValue = plansTarget
            secondPanePlansPageState.intValue = plansTarget
        }

        lastSearchedCabinet = normalized
        contextLine = assemblyStateStore.getCabinetContext(jobFolderName, normalized)

        detectedRoom = roomForAssemblyPage(assemblyTarget ?: firstPaneAssemblyPageState.intValue)

        if (assemblyTarget == null && plansTarget == null) {
            scope.launch {
                snackbarHostState.showSnackbar("Cabinet $normalized not found in Assembly or Plans")
            }
        } else {
            if (assemblyTarget == null) {
                scope.launch {
                    snackbarHostState.showSnackbar("Cabinet $normalized not in Assembly Sheets")
                }
            }
            if (plansTarget == null) {
                scope.launch {
                    snackbarHostState.showSnackbar("Cabinet $normalized not in Plans & Elevations")
                }
            }
        }
    }

    LaunchedEffect(firstPaneAssemblyPageState.intValue, secondPaneAssemblyPageState.intValue, firstPaneSource, secondPaneSource) {
        // 3D room sync needs a single "current" Assembly page — use whichever pane is actually
        // showing Assembly (the other pane is the one showing 3D).
        val assemblyPageForRoomSync = when {
            firstPaneSource == PaneSource.ASSEMBLY -> firstPaneAssemblyPageState.intValue
            secondPaneSource == PaneSource.ASSEMBLY -> secondPaneAssemblyPageState.intValue
            else -> null
        }
        if (assemblyPageForRoomSync != null && (firstPaneSource == PaneSource.THREE_D || secondPaneSource == PaneSource.THREE_D)) {
            roomForAssemblyPage(assemblyPageForRoomSync)?.let { detectedRoom = it }
        }
    }

    LaunchedEffect(initialCabinet, initialRoom, initialPaneSource) {
        val shouldAutoJumpCabinet = initialPaneSource != PaneSource.THREE_D || initialRoom.isNullOrBlank()
        if (shouldAutoJumpCabinet && !initialCabinet.isNullOrBlank() &&
            (lastSearchedCabinet.isBlank() || !initialCabinet.equals(lastSearchedCabinet, ignoreCase = true))) {
            searchText = androidx.compose.ui.text.input.TextFieldValue(initialCabinet)
            jumpToCabinet(initialCabinet)
        }
    }

    LaunchedEffect(initialPaneSource, sheetIndex, detectedRoom) {
        if (initialPaneSource == PaneSource.THREE_D && detectedRoom.isNullOrBlank()) {
            val fallback = firstAlphabeticalRoomFromIndex()
            if (fallback != null) {
                detectedRoom = fallback.first
                firstPaneAssemblyPageState.intValue = fallback.second
                secondPaneAssemblyPageState.intValue = fallback.second
            }
        }
    }

    fun sourceLabel(source: PaneSource): String = when (source) {
        PaneSource.PLANS -> "Plans"
        PaneSource.ASSEMBLY -> "Assembly"
        PaneSource.DELIVERY -> "Cover"
        PaneSource.PULLS -> "Pulls"
        PaneSource.OTHER -> "Other"
        PaneSource.THREE_D -> "3D"
        PaneSource.CHECKLIST -> "Checklist"
    }

    fun sourceFilename(source: PaneSource, otherFilename: String?): String? = when (source) {
        PaneSource.PLANS -> plansFilename.takeIf { it.isNotBlank() }
        PaneSource.ASSEMBLY -> assemblyFilename.takeIf { it.isNotBlank() }
        PaneSource.DELIVERY -> deliveryFilename.takeIf { it.isNotBlank() }
        PaneSource.PULLS -> pullsFilename.takeIf { it.isNotBlank() }
        PaneSource.OTHER -> otherFilename?.takeIf { it.isNotBlank() }
        PaneSource.THREE_D -> null
        PaneSource.CHECKLIST -> null
    }

    // True while this source's PDF filename is still being resolved asynchronously -- lets the
    // pane show a loading spinner instead of a false "PDF not found" while the lookup is in
    // flight (see assemblyFilenameOrNull/plansFilenameOrNull/pdfCatalog above).
    fun sourceIsLoading(source: PaneSource): Boolean = when (source) {
        PaneSource.PLANS -> plansFilenameOrNull == null
        PaneSource.ASSEMBLY -> assemblyFilenameOrNull == null
        PaneSource.DELIVERY -> pdfCatalog == null
        PaneSource.PULLS -> pdfCatalog == null
        PaneSource.OTHER -> false
        PaneSource.THREE_D -> false
        PaneSource.CHECKLIST -> false
    }

    // THREE_D/CHECKLIST have no entry in `pages` — page defaults to 1 / writes are no-ops.
    fun sourcePage(source: PaneSource, pages: Map<PaneSource, MutableIntState>): Int =
        pages[source]?.intValue ?: 1

    fun setSourcePage(source: PaneSource, nextPage: Int, pages: Map<PaneSource, MutableIntState>) {
        val pageState = pages[source] ?: return
        pageState.intValue = if (source == PaneSource.ASSEMBLY) {
            if (hasVirtualAssembly) {
                nextPage.coerceIn(1, assemblyVirtualTotalPages.coerceAtLeast(1))
            } else {
                nextPage.coerceAtLeast(1)
            }
        } else {
            nextPage
        }
    }

    val firstSourceName = sourceLabel(firstPaneSource)
    val secondSourceName = sourceLabel(secondPaneSource)
    val firstSourceFilename = sourceFilename(firstPaneSource, firstPaneOtherFilename)
    val secondSourceFilename = sourceFilename(secondPaneSource, secondPaneOtherFilename)
    val firstMissingText = remember(firstPaneSource, firstPaneOtherFilename, firstSourceFilename) {
        when (firstPaneSource) {
            PaneSource.OTHER -> when {
                firstPaneOtherFilename.isNullOrBlank() -> "Select an Other PDF"
                firstSourceFilename.isNullOrBlank() -> "Selected Other file is unavailable"
                else -> "Selected Other file unavailable: $firstPaneOtherFilename"
            }
            PaneSource.THREE_D -> "Select a part/room target to load its 3D model"
            PaneSource.CHECKLIST -> ""
            else -> "$firstSourceName PDF not found"
        }
    }
    val secondMissingText = remember(secondPaneSource, secondPaneOtherFilename, secondSourceFilename) {
        when (secondPaneSource) {
            PaneSource.OTHER -> when {
                secondPaneOtherFilename.isNullOrBlank() -> "Select an Other PDF"
                secondSourceFilename.isNullOrBlank() -> "Selected Other file is unavailable"
                else -> "Selected Other file unavailable: $secondPaneOtherFilename"
            }
            PaneSource.THREE_D -> "Select a part/room target to load its 3D model"
            PaneSource.CHECKLIST -> ""
            else -> "$secondSourceName PDF not found"
        }
    }
    val firstUnreadableText = remember(firstPaneSource, firstSourceName, firstSourceFilename) {
        if (firstPaneSource == PaneSource.OTHER && !firstSourceFilename.isNullOrBlank()) {
            "Unable to read ${firstSourceFilename}"
        } else {
            "Unable to read $firstSourceName"
        }
    }
    val secondUnreadableText = remember(secondPaneSource, secondSourceName, secondSourceFilename) {
        if (secondPaneSource == PaneSource.OTHER && !secondSourceFilename.isNullOrBlank()) {
            "Unable to read ${secondSourceFilename}"
        } else {
            "Unable to read $secondSourceName"
        }
    }

    androidx.compose.runtime.DisposableEffect(isClockedInHere) {
        val shouldNotify = isClockedInHere
        val notifyFn = onLeaveWhileClockedIn
        onDispose { if (shouldNotify) notifyFn() }
    }

    val topBarAlpha by animateFloatAsState(if (showUi) 1f else 0f, tween(220), label = "topBarAlpha")

    AppContentScaffold(
        shieldThemeEffects = true,
        navBarVisible = showUi,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            // graphicsLayer alpha — no layout shift, no PDF re-render during animation.
                com.kkc.sheettracker.ui.components.KKCAdaptiveTopAppBar(
                    modifier = Modifier
                        .graphicsLayer { alpha = topBarAlpha }
                        .headerBackground(),
                    title = {
                        Text(
                            "Assembly Viewer - $jobFolderName",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.titleMedium
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                    },
                    actions = {
                        if (showUi) {
                            if (LocalKKCSideHeader.current) {
                                KKCStripButton(
                                    label = "Drawer",
                                    secondLine = "Front List",
                                    onClick = { showDrawerFrontList = true },
                                )
                            } else {
                                KKCHeaderTextButton(
                                    text = CutListDocument.DRAWER_FRONTS.title,
                                    onClick = { showDrawerFrontList = true },
                                )
                            }
                        }
                        if (archiveClientFactory != null &&
                            archiveActionVisible(adminEnabled = adminEnabled, sourceIsLive = true)
                        ) {
                            com.kkc.sheettracker.ui.components.KKCHeaderTextButton(
                                text = "Archive",
                                onClick = { showArchiveActionSheet = true }
                            )
                        }
                        IconButton(onClick = { continuousScrollEnabled = !continuousScrollEnabled }) {
                            Icon(
                                if (continuousScrollEnabled) ViewerContinuousIcon else ViewerSinglePageIcon,
                                contentDescription = if (continuousScrollEnabled) "Switch to single page" else "Switch to continuous scroll",
                                tint = if (continuousScrollEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                            )
                        }
                        if (clockInState != null) {
                            ClockInButton(
                                clockInState = clockInState,
                                isClockedInHere = isClockedInHere,
                                onClockInClick = { onClockIn(clockInJobNumber, clockInJobName) },
                                headerVisible = showUi
                            )
                        } else {
                            Button(
                                onClick = { onClockIn(clockInJobNumber, clockInJobName) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFF38A169),
                                    contentColor = Color.White
                                )
                            ) {
                                Text(
                                    if (isClockedInHere) "● CLOCKED IN" else "CLOCK IN",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                            }
                        }
                    },
                    
                    )
        }
    ) { padding ->
        val containerSize = LocalWindowInfo.current.containerSize
        val isLandscape = containerSize.width > containerSize.height
        val portraitSplit = !isLandscape && fullscreenPane == FullscreenPane.NONE
        val animatedTopPad by animateDpAsState(
            targetValue = if (showUi) padding.calculateTopPadding() else 0.dp,
            animationSpec = tween(220),
            label = "scaffoldTopPad"
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = animatedTopPad, bottom = padding.calculateBottomPadding(), start = 0.dp, end = 0.dp)
                .padding(horizontal = 2.dp, vertical = 2.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            AdaptiveSplitLayout(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                initialFirstWeight = if (isLandscape) 0.5f else 0.40f,
                fullscreen = when (fullscreenPane) {
                    FullscreenPane.FIRST -> SplitFullscreen.FIRST
                    FullscreenPane.SECOND -> SplitFullscreen.SECOND
                    FullscreenPane.NONE -> SplitFullscreen.NONE
                },
                // Model3DPane's WebView must not be clipped: clipToBounds() forces it into an
                // offscreen RenderNode layer, which null-derefs Chromium's hardware-accelerated
                // GLFunctorDrawable (RenderThread SIGSEGV) on draw.
                clipFirst = firstPaneSource != PaneSource.THREE_D,
                clipSecond = secondPaneSource != PaneSource.THREE_D,
                firstContent = { paneModifier ->
                    PdfPaneWithFloatingControls(
                        modifier = paneModifier,
                        jobRepository = jobRepository,
                        jobFolderName = jobFolderName,
                        isDarkTheme = isDarkTheme,
                        title = firstSourceName,
                        compactArrows = (fullscreenPane == FullscreenPane.NONE),
                        continuousScrollEnabled = continuousScrollEnabled,
                        isSplitPaneActive = (fullscreenPane == FullscreenPane.NONE),
                        pdfFilename = firstSourceFilename,
                        currentPage = sourcePage(firstPaneSource, firstPanePages),
                        totalPages = firstPaneTotalPages,
                        onCurrentPageChange = { nextPage ->
                            setSourcePage(firstPaneSource, nextPage, firstPanePages)
                        },
                        onTotalPagesChanged = {
                            firstPaneTotalPages = if (firstPaneSource == PaneSource.ASSEMBLY && hasVirtualAssembly) {
                                assemblyVirtualTotalPages
                            } else {
                                it
                            }
                        },
                        tocRequestToken = firstPaneTocRequestToken,
                        onOpenToc = {
                            firstPaneTocRequestToken++
                        },
                        virtualMapping = if (firstPaneSource == PaneSource.ASSEMBLY && hasVirtualAssembly) {
                            assemblyVirtualMapping
                        } else {
                            null
                        },
                        navigatorCabinetToPages = if (firstPaneSource == PaneSource.ASSEMBLY) {
                            assemblyNavigatorCabinetToPages
                        } else if (firstPaneSource == PaneSource.PLANS) {
                            sheetIndex?.documents?.plansElevations?.cabinetToPages.orEmpty()
                        } else {
                            emptyMap()
                        },
                        navigatorPlanViewLabels = if (firstPaneSource == PaneSource.PLANS) {
                            plansNavigatorPlanViewLabels
                        } else {
                            emptyMap()
                        },
                        navigatorWarningMessage = if (firstPaneSource == PaneSource.ASSEMBLY) {
                            assemblyVirtualSanitized.warningMessage
                        } else {
                            null
                        },
                        missingText = firstMissingText,
                        unreadableText = firstUnreadableText,
                        isResolving = sourceIsLoading(firstPaneSource),
                        sourceControlsInline = if (portraitSplit) null else {
                            {
                                PaneSourceControlsInline(
                                    selectedSource = firstPaneSource,
                                    selectedOtherFilename = firstPaneOtherFilename,
                                    hasOtherOptions = unmanagedOtherPdfNames.isNotEmpty(),
                                    hasPulls = pullsFilename.isNotBlank(),
                                    onSelectSource = { firstPaneSource = it },
                                    onOpenIn3DApp = if (modelAvailable && detectedRoom != null) {
                                        { openIn3DApp(selected3DRoom ?: detectedRoom) }
                                    } else null,
                                    onOpenOtherPicker = { otherPickerTarget = PaneSlot.FIRST }
                                )
                            }
                        },
                        onToggleFullscreen = {
                            fullscreenPane = if (fullscreenPane == FullscreenPane.FIRST) FullscreenPane.NONE else FullscreenPane.FIRST
                        },
                        isFullscreen = (fullscreenPane == FullscreenPane.FIRST),
                        showControls = showUi,
                        onSingleTap = { showUi = !showUi; onUiVisibilityChanged(showUi) },
                        pdfMarkupStore = if (firstPaneSource.isPdfSource()) pdfMarkupStore else null,
                        markupEnabled = firstPaneSource.isPdfSource() && sharedPdfMarkupEnabled,
                        onToggleMarkupEnabled = { sharedPdfMarkupEnabled = !sharedPdfMarkupEnabled },
                        markupToolState = sharedPdfMarkupToolState,
                        hasNavBarBelow = (fullscreenPane == FullscreenPane.FIRST || isLandscape),
                        customContent = if (firstPaneSource == PaneSource.CHECKLIST) {
                            @Composable {
                                ChecklistPane(
                                    modifier = Modifier.fillMaxSize(),
                                    jobFolderName = jobFolderName,
                                    specialtyStateStore = specialtyStateStore,
                                    onJumpToCabinet = { cab -> jumpToCabinet(cab) }
                                )
                            }
                        } else if (firstPaneSource == PaneSource.THREE_D) {
                            @Composable {
                                Model3DPane(
                                    modifier = Modifier.fillMaxSize(),
                                    folderName = jobFolderName,
                                    roomName = detectedRoom,
                                    onRoomSelected = { selected3DRoom = it },
                                    modelAvailable = modelAvailable,
                                    serverPort = serverPort,
                                    serverError = viewerServerError,
                                    isDarkTheme = isDarkTheme,
                                    onFullScreen = if (fullscreenPane == FullscreenPane.NONE) { { fullscreenPane = FullscreenPane.FIRST } } else null,
                                    headerSlot = {}
                                )
                            }
                        } else null,
                    hideFloatingBar = portraitSplit
                    )
                },
                secondContent = { paneModifier ->
                    PdfPaneWithFloatingControls(
                        modifier = paneModifier,
                        jobRepository = jobRepository,
                        jobFolderName = jobFolderName,
                        isDarkTheme = isDarkTheme,
                        title = secondSourceName,
                        compactArrows = (fullscreenPane == FullscreenPane.NONE),
                        continuousScrollEnabled = continuousScrollEnabled,
                        isSplitPaneActive = (fullscreenPane == FullscreenPane.NONE),
                        pdfFilename = secondSourceFilename,
                        currentPage = sourcePage(secondPaneSource, secondPanePages),
                        totalPages = secondPaneTotalPages,
                        onCurrentPageChange = { nextPage ->
                            setSourcePage(secondPaneSource, nextPage, secondPanePages)
                        },
                        onTotalPagesChanged = {
                            secondPaneTotalPages = if (secondPaneSource == PaneSource.ASSEMBLY && hasVirtualAssembly) {
                                assemblyVirtualTotalPages
                            } else {
                                it
                            }
                        },
                        tocRequestToken = secondPaneTocRequestToken,
                        onOpenToc = {
                            secondPaneTocRequestToken++
                        },
                        virtualMapping = if (secondPaneSource == PaneSource.ASSEMBLY && hasVirtualAssembly) {
                            assemblyVirtualMapping
                        } else {
                            null
                        },
                        navigatorCabinetToPages = if (secondPaneSource == PaneSource.ASSEMBLY) {
                            assemblyNavigatorCabinetToPages
                        } else if (secondPaneSource == PaneSource.PLANS) {
                            sheetIndex?.documents?.plansElevations?.cabinetToPages.orEmpty()
                        } else {
                            emptyMap()
                        },
                        navigatorPlanViewLabels = if (secondPaneSource == PaneSource.PLANS) {
                            plansNavigatorPlanViewLabels
                        } else {
                            emptyMap()
                        },
                        navigatorWarningMessage = if (secondPaneSource == PaneSource.ASSEMBLY) {
                            assemblyVirtualSanitized.warningMessage
                        } else {
                            null
                        },
                        missingText = secondMissingText,
                        unreadableText = secondUnreadableText,
                        isResolving = sourceIsLoading(secondPaneSource),
                        sourceControlsInline = if (portraitSplit) null else {
                            {
                                PaneSourceControlsInline(
                                    selectedSource = secondPaneSource,
                                    selectedOtherFilename = secondPaneOtherFilename,
                                    hasOtherOptions = unmanagedOtherPdfNames.isNotEmpty(),
                                    hasPulls = pullsFilename.isNotBlank(),
                                    onSelectSource = { secondPaneSource = it },
                                    onOpenIn3DApp = if (modelAvailable && detectedRoom != null) {
                                        { openIn3DApp(selected3DRoom ?: detectedRoom) }
                                    } else null,
                                    onOpenOtherPicker = { otherPickerTarget = PaneSlot.SECOND }
                                )
                            }
                        },
                        onToggleFullscreen = {
                            fullscreenPane = if (fullscreenPane == FullscreenPane.SECOND) FullscreenPane.NONE else FullscreenPane.SECOND
                        },
                        isFullscreen = (fullscreenPane == FullscreenPane.SECOND),
                        showControls = showUi,
                        onSingleTap = { showUi = !showUi; onUiVisibilityChanged(showUi) },
                        pdfMarkupStore = if (secondPaneSource.isPdfSource()) pdfMarkupStore else null,
                        markupEnabled = secondPaneSource.isPdfSource() && sharedPdfMarkupEnabled,
                        onToggleMarkupEnabled = { sharedPdfMarkupEnabled = !sharedPdfMarkupEnabled },
                        markupToolState = sharedPdfMarkupToolState,
                        customContent = if (secondPaneSource == PaneSource.CHECKLIST) {
                            @Composable {
                                ChecklistPane(
                                    modifier = Modifier.fillMaxSize(),
                                    jobFolderName = jobFolderName,
                                    specialtyStateStore = specialtyStateStore,
                                    onJumpToCabinet = { cab -> jumpToCabinet(cab) }
                                )
                            }
                        } else if (secondPaneSource == PaneSource.THREE_D) {
                            @Composable {
                                Model3DPane(
                                    modifier = Modifier.fillMaxSize(),
                                    folderName = jobFolderName,
                                    roomName = detectedRoom,
                                    onRoomSelected = { selected3DRoom = it },
                                    modelAvailable = modelAvailable,
                                    serverPort = serverPort,
                                    serverError = viewerServerError,
                                    isDarkTheme = isDarkTheme,
                                    onFullScreen = if (fullscreenPane == FullscreenPane.NONE) { { fullscreenPane = FullscreenPane.SECOND } } else null,
                                    headerSlot = {}
                                )
                            }
                        } else null,
                    hideFloatingBar = portraitSplit
                    )
                },
                topDividerControls = if (portraitSplit) {
                    {
                        PaneSourceControlsInline(
                            selectedSource = firstPaneSource,
                            selectedOtherFilename = firstPaneOtherFilename,
                            hasOtherOptions = unmanagedOtherPdfNames.isNotEmpty(),
                                    hasPulls = pullsFilename.isNotBlank(),
                            onSelectSource = { firstPaneSource = it },
                            onOpenIn3DApp = if (modelAvailable && detectedRoom != null) {
                                { openIn3DApp(selected3DRoom ?: detectedRoom) }
                            } else null,
                            onOpenOtherPicker = { otherPickerTarget = PaneSlot.FIRST }
                        )
                        if (firstPaneSource != PaneSource.CHECKLIST && firstPaneSource != PaneSource.THREE_D) {
                            IconButton(
                                onClick = { firstPaneTocRequestToken++ },
                                enabled = firstPaneTotalPages > 0,
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(ViewerSheetListIcon, contentDescription = "Sheet list", modifier = Modifier.size(18.dp))
                            }
                            Text(
                                text = "${sourcePage(firstPaneSource, firstPanePages)}/${firstPaneTotalPages.coerceAtLeast(0)}",
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                        IconButton(
                            onClick = {
                                fullscreenPane = if (fullscreenPane == FullscreenPane.FIRST) FullscreenPane.NONE else FullscreenPane.FIRST
                            },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = if (fullscreenPane == FullscreenPane.FIRST) ViewerExitFullscreenIcon else ViewerFullscreenIcon,
                                contentDescription = if (fullscreenPane == FullscreenPane.FIRST) "Exit fullscreen" else "Fullscreen",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                } else null,
                bottomDividerControls = if (portraitSplit) {
                    {
                        PaneSourceControlsInline(
                            selectedSource = secondPaneSource,
                            selectedOtherFilename = secondPaneOtherFilename,
                            hasOtherOptions = unmanagedOtherPdfNames.isNotEmpty(),
                                    hasPulls = pullsFilename.isNotBlank(),
                            onSelectSource = { secondPaneSource = it },
                            onOpenIn3DApp = if (modelAvailable && detectedRoom != null) {
                                { openIn3DApp(selected3DRoom ?: detectedRoom) }
                            } else null,
                            onOpenOtherPicker = { otherPickerTarget = PaneSlot.SECOND }
                        )
                        if (secondPaneSource != PaneSource.CHECKLIST && secondPaneSource != PaneSource.THREE_D) {
                            IconButton(
                                onClick = { secondPaneTocRequestToken++ },
                                enabled = secondPaneTotalPages > 0,
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(ViewerSheetListIcon, contentDescription = "Sheet list", modifier = Modifier.size(18.dp))
                            }
                            Text(
                                text = "${sourcePage(secondPaneSource, secondPanePages)}/${secondPaneTotalPages.coerceAtLeast(0)}",
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                        IconButton(
                            onClick = {
                                fullscreenPane = if (fullscreenPane == FullscreenPane.SECOND) FullscreenPane.NONE else FullscreenPane.SECOND
                            },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = if (fullscreenPane == FullscreenPane.SECOND) ViewerExitFullscreenIcon else ViewerFullscreenIcon,
                                contentDescription = if (fullscreenPane == FullscreenPane.SECOND) "Exit fullscreen" else "Fullscreen",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                } else null,
                dividerControlsVisible = showUi
            )

            // Search bar lives inside the floating nav bar pill (see NavBarDecoration.kt).
            // State stays here; we push it up via SideEffect.
            //
            // The decoration itself must NOT be a fresh NavBarSearchDecoration instance every
            // recomposition: it's a data class, so a fresh instance (with fresh lambdas) always
            // compares unequal to what's already published, making every reader of
            // navBarDeco.searchDecoration see a "changed" value and recompose -- which re-runs
            // this SideEffect and publishes another fresh instance, forever, at full frame rate.
            // (Same bug, independently discovered, as UnifiedJobsScreen/JobsSearchNavBar.kt.)
            // Remembering it against every field that actually varies keeps its identity stable
            // across recompositions where none of them changed.
            val navBarDeco = LocalNavBarDecoration.current
            val currentSearchText = searchText  // read during composition → subscribes to state, triggers recompose on change
            val assemblySearchDecoration = remember(currentSearchText, lastSearchedCabinet, contextLine) {
                NavBarSearchDecoration(
                    searchTextValue = currentSearchText,
                    onSearchTextChange = { searchText = it },
                    // Read the live search state at click time, NOT the composition
                    // snapshot `currentSearchText`. The decoration (and its onGo) is
                    // pushed to the nav bar via SideEffect, so it trails `searchText`
                    // by a commit; capturing the snapshot made "Go" fire with the
                    // previous cabinet after fast type-then-Go (confirmed on-device:
                    // field showed the new number but navigation used the old one).
                    onGo = { jumpToCabinet(searchText.text) },
                    isPartsEnabled = lastSearchedCabinet.isNotBlank(),
                    onParts = { showPartsSheet = true },
                    contextLine = contextLine,
                    shopKeypadEnabled = true
                )
            }
            SideEffect {
                navBarDeco.searchDecoration = if (showUi) assemblySearchDecoration else null
            }
            DisposableEffect(Unit) {
                onDispose { navBarDeco.searchDecoration = null }
            }
        }
    }

    if (otherPickerTarget != null && unmanagedOtherPdfNames.isNotEmpty()) {
        ModalBottomSheet(onDismissRequest = { otherPickerTarget = null }) {
            ImmersiveDialogDecor()
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    "Other Files",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(340.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(unmanagedOtherPdfNames) { filename ->
                        Button(
                            onClick = {
                                when (otherPickerTarget) {
                                    PaneSlot.FIRST -> {
                                        firstPaneOtherFilename = filename
                                        firstPaneSource = PaneSource.OTHER
                                    }
                                    PaneSlot.SECOND -> {
                                        secondPaneOtherFilename = filename
                                        secondPaneSource = PaneSource.OTHER
                                    }
                                    null -> Unit
                                }
                                otherPickerTarget = null
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(filename, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }

    if (showPartsSheet && cabinetParts != null) {
        val parts = cabinetParts
        if (parts != null) {
            ModalBottomSheet(
                onDismissRequest = { showPartsSheet = false }
            ) {
                ImmersiveDialogDecor()
                PartsChecklistSheet(parts = parts)
            }
        }
    }

    if (showDrawerFrontList) {
        DrawerFrontListDialog(
            jobFolderName = jobFolderName,
            jobRepository = jobRepository,
            onDismiss = { showDrawerFrontList = false },
        )
    }

    val currentArchiveClientFactory = archiveClientFactory
    if (showArchiveActionSheet && currentArchiveClientFactory != null) {
        ArchiveLifecycleActionSheet(
            folderName = jobFolderName,
            adminEnabled = adminEnabled,
            tabletId = tabletId,
            clientFactory = currentArchiveClientFactory,
            onCompleted = onArchiveCompleted,
            onDismiss = { showArchiveActionSheet = false },
        )
    }
}

@Composable
private fun PdfPaneWithFloatingControls(
    modifier: Modifier = Modifier,
    jobRepository: JobRepository,
    jobFolderName: String,
    isDarkTheme: Boolean,
    title: String,
    pdfFilename: String?,
    currentPage: Int,
    totalPages: Int,
    onCurrentPageChange: (Int) -> Unit,
    onTotalPagesChanged: (Int) -> Unit,
    tocRequestToken: Int = 0,
    onOpenToc: () -> Unit,
    virtualMapping: UnifiedVirtualPageMapping? = null,
    navigatorCabinetToPages: Map<String, List<Int>> = emptyMap(),
    navigatorPlanViewLabels: Map<Int, String> = emptyMap(),
    navigatorWarningMessage: String? = null,
    missingText: String = "$title PDF not found",
    unreadableText: String = "Unable to read $title",
    isResolving: Boolean = false,
    sourceControlsInline: (@Composable RowScope.() -> Unit)? = null,
    isFullscreen: Boolean = false,
    onToggleFullscreen: () -> Unit,
    showControls: Boolean = true,
    onSingleTap: (() -> Unit)? = null,
    compactArrows: Boolean = false,
    pdfMarkupStore: PdfMarkupStore? = null,
    markupEnabled: Boolean = false,
    onToggleMarkupEnabled: (() -> Unit)? = null,
    markupToolState: PdfMarkupToolState? = null,
    customContent: (@Composable () -> Unit)? = null,
    // Portrait: true for fullscreen panes and the bottom pane (nav bar below them);
    // false for the top pane in portrait split. Landscape rail clearance belongs to the shell.
    hasNavBarBelow: Boolean = true,
    continuousScrollEnabled: Boolean = false,
    isSplitPaneActive: Boolean = false,
    hideFloatingBar: Boolean = false
) {
    // Two truly independent inset layers:
    //
    // Layer 1 — canvasPad (modifier): sizes the white Surface itself.
    //   8dp from every screen edge when UI is visible → consistent canvas frame.
    //   Collapses to 0dp when UI is hidden → true edge-to-edge full screen.
    //
    // Layer 2 — contentPadding (inside the Surface): positions the PDF fit-to-page
    //   between the floating control pill and the nav bar. The Surface stays full-size;
    //   only the PDF content origin shifts. ZoomablePdfImage's graphicsLayer transforms
    //   can pan/zoom back into the bar areas (the Surface is not clipped to the content area).
    val canvasPad by animateDpAsState(
        targetValue = if (showControls) 8.dp else 0.dp,
        animationSpec = tween(220),
        label = "canvasPad"
    )
    val topBarPad by animateDpAsState(
        targetValue = if (showControls && !hideFloatingBar) 58.dp else 0.dp,
        animationSpec = tween(220),
        label = "topBarPad"
    )
    val botBarPad by animateDpAsState(
        targetValue = if (showControls && hasNavBarBelow) appNavBottomPadding(112.dp, landscape = 0.dp) else 0.dp,
        animationSpec = tween(220),
        label = "botBarPad"
    )
    val hazeState = remember { HazeState() }
    // Separate from hazeState above on purpose: hazeState's source is UnifiedReferenceViewer's
    // whole subtree so the control pill below (a sibling, OUTSIDE that subtree) can blur it — a
    // legitimate, non-self-referential source→effect relationship. But the continuous-scroll
    // scrollbar's own frosted panel lives INSIDE that same subtree, so if it consumed hazeState
    // too it would be nested inside its own source (self-referential — confirmed on-device this
    // silently renders no blur at all, even though the pill's identical-looking pattern works
    // fine). It gets a dedicated HazeState sourced only from the PDF content itself instead — see
    // ContinuousReferencePdfPane's hazeSource wiring in UnifiedReferenceViewer.
    val scrollbarHazeState = remember { HazeState() }

    // Root Box: blue-grey background fills the full pane edge-to-edge.
    // The canvasPad inset reveals that blue-grey as a consistent 8dp border on all sides.
    // Full footprint (incl. its outer padding) of the floating control bar. Custom panes (3D,
    // checklist) have their own header, so they are pushed below the bar instead of sitting under
    // it -- PDF panes still scroll underneath it as before.
    var floatingBarHeightPx by remember { mutableIntStateOf(0) }
    val barClearance by animateDpAsState(
        targetValue = if (showControls && !hideFloatingBar) {
            with(LocalDensity.current) { floatingBarHeightPx.toDp() }
        } else {
            0.dp
        },
        animationSpec = tween(220),
        label = "floatingBarClearance"
    )
    Box(modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        if (customContent != null) {
            Box(Modifier.fillMaxSize().padding(top = barClearance).padding(canvasPad)) {
                customContent()
            }
        } else {
            UnifiedReferenceViewer(
                // canvasPad only — this is what sizes the white canvas
                modifier = Modifier
                    .fillMaxSize()
                    .padding(canvasPad)
                    .hazeSource(hazeState),
                displayPage = currentPage,
                onDisplayPageChange = onCurrentPageChange,
                defaultPdfFilename = pdfFilename.orEmpty(),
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
                navigatorWarningMessage = navigatorWarningMessage,
                missingText = missingText,
                unreadableText = unreadableText,
                isResolving = isResolving,
                onTotalPagesChanged = onTotalPagesChanged,
                showHeaderRow = false,
                showNavigationButtons = false,
                innerPadding = 0.dp,
                tocRequestToken = tocRequestToken,
                onSingleTap = onSingleTap,
                compactArrows = compactArrows,
                // contentPadding only — shifts PDF fit-to-page between bars,
                // independent of the canvas size
                contentPadding = androidx.compose.foundation.layout.PaddingValues(
                    top = topBarPad,
                    bottom = botBarPad,
                    start = 0.dp,
                    end = 0.dp
                ),
                pdfMarkupStore = pdfMarkupStore,
                pdfMarkupJobFolderName = jobFolderName,
                markupEnabled = markupEnabled,
                onToggleMarkupEnabled = onToggleMarkupEnabled,
                markupToolState = markupToolState,
                markupControlsAsSlidingTab = true,
                continuousScrollEnabled = continuousScrollEnabled,
                isSplitPaneActive = isSplitPaneActive,
                hasNavBarBelow = hasNavBarBelow,
                hazeState = scrollbarHazeState
            )
        }

        // Control pill: expands/collapses from centre like a CRT powering on/off
        if (!hideFloatingBar) {
        AnimatedVisibility(
            visible = showControls,
            enter = expandVertically(animationSpec = tween(220), expandFrom = Alignment.CenterVertically),
            exit = shrinkVertically(animationSpec = tween(180), shrinkTowards = Alignment.CenterVertically) +
                   fadeOut(animationSpec = tween(160))
        ) {
            // end padding must clear PdfLabelScrollbar's reserved idle width (36.dp) when
            // continuous scroll is on, or the pill's fullscreen icon overlaps the scrollbar.
            val pillEndPad = if (continuousScrollEnabled) {
                24.dp + com.kkc.sheettracker.ui.components.PDF_LABEL_SCROLLBAR_IDLE_WIDTH
            } else {
                24.dp
            }
            Surface(
                color = Color.Transparent,
                shadowElevation = 4.dp,
                tonalElevation = 0.dp,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .onSizeChanged { floatingBarHeightPx = it.height }
                    .fillMaxWidth()
                    .padding(start = 24.dp, top = 16.dp, end = pillEndPad, bottom = 4.dp)
            ) {
                val barStyle = rememberKKCPillStyle()
                val blurOff = LocalLowEndMode.current.blurDisabled
                Box(
                    modifier = if (barStyle.filledContainer) {
                        // Solid themed track: a frosted tint over a light page washed the primary
                        // color out to pale blue and made the white labels unreadable.
                        Modifier.background(barStyle.container)
                    } else if (blurOff) {
                        // Same tint without the blur (low-end mode, or a 3D pane is on screen).
                        Modifier.background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.88f))
                    } else {
                        Modifier.hazeEffect(
                            hazeState,
                            style = HazeDefaults.style(
                                backgroundColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.88f),
                                blurRadius = 25.dp
                            )
                        )
                    }
                ) {
                CompositionLocalProvider(
                    LocalContentColor provides if (barStyle.filledContainer) barStyle.unselectedText else LocalContentColor.current
                ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 0.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    if (sourceControlsInline != null) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            content = sourceControlsInline
                        )
                    }
                    if (customContent == null) {
                        IconButton(
                            onClick = onOpenToc,
                            enabled = totalPages > 0,
                            modifier = Modifier.size(38.dp)
                        ) {
                            Icon(ViewerSheetListIcon, contentDescription = "Sheet list", modifier = Modifier.size(20.dp))
                        }
                        Text(
                            "$currentPage/${totalPages.coerceAtLeast(0)}",
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                    IconButton(
                        onClick = onToggleFullscreen,
                        modifier = Modifier.size(38.dp)
                    ) {
                        Icon(
                            if (isFullscreen) ViewerExitFullscreenIcon else ViewerFullscreenIcon,
                            contentDescription = if (isFullscreen) "Exit fullscreen" else "Fullscreen",
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                }
                }
            }
        } // end AnimatedVisibility
        } // end if (!hideFloatingBar)
    }
}

@Composable
private fun RowScope.PaneSourceControlsInline(
    selectedSource: PaneSource,
    selectedOtherFilename: String?,
    hasOtherOptions: Boolean,
    hasPulls: Boolean,
    onSelectSource: (PaneSource) -> Unit,
    onOpenOtherPicker: () -> Unit,
    /** Shown as a pill after the tabs, only while the 3D source is selected. */
    onOpenIn3DApp: (() -> Unit)? = null
) {
    val pillStyle = rememberKKCPillStyle()
    val items = buildList {
        fun source(label: String, target: PaneSource, icon: ImageVector) = add(
            KKCTabItem(
                label = label,
                icon = icon,
                isSelected = selectedSource == target,
                onClick = { onSelectSource(target) }
            )
        )
        source("Plans", PaneSource.PLANS, ReferencePlansIcon)
        source("Assembly", PaneSource.ASSEMBLY, ReferenceAssemblyIcon)
        source("Cover", PaneSource.DELIVERY, ReferenceDeliverySheetIcon)
        if (hasPulls) source("Pulls", PaneSource.PULLS, ReferencePullsIcon)
        source("3D", PaneSource.THREE_D, ReferenceView3DIcon)
        source("Checklist", PaneSource.CHECKLIST, LibraryStandardsIcon)
        if (!selectedOtherFilename.isNullOrBlank()) {
            source("Other: $selectedOtherFilename", PaneSource.OTHER, ReferenceDocumentIcon)
        }
    }
    // Both hosts (the floating bar's scrolling Row and the split-divider Row) own their layout, so
    // the strip must not scroll itself. The bar around it (KKCPillBarSurface / the floating bar) is
    // the themed track, so the tabs themselves stay bare.
    KKCSlidingTabRow(items = items, scrollable = false)
    if (selectedSource == PaneSource.THREE_D && onOpenIn3DApp != null) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .height(32.dp)
                .kkcPillIndicator(pillStyle)
                .clip(RoundedCornerShape(6.dp))
                .clickable(onClick = onOpenIn3DApp)
                .padding(horizontal = 12.dp)
        ) {
            Text(
                "Open in 3D APP",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = pillStyle.selectedText,
                maxLines = 1
            )
        }
    }
    if (hasOtherOptions) {
        if (pillStyle.filledContainer) {
            // A primary-colored Button would vanish on the primary-colored bar.
            OutlinedButton(
                onClick = onOpenOtherPicker,
                shape = MaterialTheme.shapes.small,
                border = BorderStroke(1.dp, pillStyle.unselectedText.copy(alpha = 0.5f)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = pillStyle.unselectedText)
            ) {
                Text("Other Files")
            }
        } else {
            Button(onClick = onOpenOtherPicker, shape = MaterialTheme.shapes.small) {
                Text("Other Files")
            }
        }
    }
}

@Composable
private fun PartsChecklistSheet(parts: AssemblyCabinetParts) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Text(
            "Cabinet ${parts.cabinetNumber} - Parts",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(Modifier.height(10.dp))

        if (parts.bom.isNotEmpty()) {
            val grouped = parts.bom.groupBy { it.part.sectionType.ifBlank { "Unspecified" } }
            LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                grouped.forEach { (section, entries) ->
                    item {
                        Text(
                            section,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(top = 6.dp)
                        )
                    }
                    items(entries) { entry ->
                        BomPartRow(entry)
                    }
                }
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (parts.cncParts.isNotEmpty()) {
                    item {
                        Text(
                            "CNC",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(top = 6.dp)
                        )
                    }
                    items(parts.cncParts) { cncPart -> CncPartRow(cncPart) }
                }
                if (parts.hardwoodRows.isNotEmpty()) {
                    item {
                        Text(
                            "Hardwoods",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(top = 6.dp)
                        )
                    }
                    items(parts.hardwoodRows) { hwRow -> HardwoodPartRow(hwRow) }
                }
                if (parts.cncParts.isEmpty() && parts.hardwoodRows.isEmpty()) {
                    item {
                        Text(
                            "No indexed parts found.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun ChecklistPane(
    modifier: Modifier = Modifier,
    jobFolderName: String,
    specialtyStateStore: SpecialtyStateStore,
    onJumpToCabinet: (String) -> Unit
) {
    val scanState by specialtyStateStore.scanState.collectAsState()
    // Ticks are keyed by item here; same optimistic handling as the detail screens.
    val checklist = com.kkc.sheettracker.ui.specialty.rememberChecklistOverrides(jobFolderName)
    val resolvedItems = com.kkc.sheettracker.ui.specialty.rememberLoadedChecklist(
        specialtyStateStore = specialtyStateStore,
        jobFolderName = jobFolderName,
        overrides = checklist,
        storedValues = { items -> items.associate { it.item.id to it.isComplete } }
    ).items
    val completionOverrides = checklist.values
    val inFlight = checklist.inFlight
    val coroutineScope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    Surface(
        modifier = modifier,
        tonalElevation = 3.dp
    ) {
        if (resolvedItems.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    if (scanState.status == ScanStatus.LOADING) "Loading checklist..." else "No checklist items",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                state = listState,
                contentPadding = androidx.compose.foundation.layout.PaddingValues(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                item {
                    Text(
                        "Checklist ${resolvedItems.count { row -> completionOverrides[row.item.id] ?: row.isComplete }}/${resolvedItems.size}",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(bottom = 4.dp)
                    )
                }
                items(resolvedItems, key = { it.item.id }) { resolved ->
                    val item = resolved.item
                    val checked = completionOverrides[item.id] ?: resolved.isComplete
                    val enabled = inFlight[item.id] != true
                    val stationText = item.stations.joinToString(" • ") { s -> s.name.replace('_', ' ') }
                    val cabinetText = item.cabinetNumbers.joinToString(", ").let { if (it.isNotBlank()) "#$it" else "" }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .alpha(if (checked) 0.65f else 1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Checkbox(
                            checked = checked,
                            enabled = enabled,
                            onCheckedChange = { next ->
                                checklist.toggle(
                                    scope = coroutineScope,
                                    key = item.id,
                                    next = next,
                                    write = {
                                        specialtyStateStore.setItemCompletion(
                                            jobFolderName = jobFolderName,
                                            itemId = item.id,
                                            completed = next
                                        )
                                    }
                                )
                            }
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                            Text(
                                text = if (cabinetText.isNotBlank()) "$cabinetText - ${item.name}" else item.name,
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (stationText.isNotBlank()) {
                                Text(
                                    text = stationText,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        if (item.cabinetNumbers.isNotEmpty()) {
                            Button(
                                onClick = { onJumpToCabinet(item.cabinetNumbers.first()) },
                                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                                modifier = Modifier.heightIn(min = 32.dp)
                            ) {
                                Text("View", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BomPartRow(entry: AssemblyBomEntry) {
    val (label, bg, fg) = when {
        entry.part.isPurchased -> Triple("Purchased", MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant)
        entry.cncParts.isNotEmpty() -> {
            val anyBad = entry.cncParts.any { it.isBadPart || it.sheetStatus == SheetStatus.HAS_BAD_PARTS }
            val allComplete = entry.cncParts.all { it.sheetStatus == SheetStatus.COMPLETE || it.sheetStatus == SheetStatus.RE_NESTED }
            val anySkipped = entry.cncParts.any { it.sheetStatus == SheetStatus.SKIPPED }
            when {
                anyBad -> Triple("CNC - Bad Part", MaterialTheme.colorScheme.errorContainer, MaterialTheme.colorScheme.onErrorContainer)
                allComplete -> Triple("CNC - Complete", MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
                anySkipped -> Triple("CNC - Skipped", MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer)
                else -> Triple("CNC - Not Started", MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        entry.hardwoodRows.isNotEmpty() -> {
            val qty = entry.hardwoodRows.sumOf { it.qty.coerceAtLeast(0) }
            val done = entry.hardwoodRows.sumOf { it.doneCount.coerceAtLeast(0) }
            val anyBad = entry.hardwoodRows.any { it.badCount > 0 }
            when {
                anyBad -> Triple("HW - Bad", MaterialTheme.colorScheme.errorContainer, MaterialTheme.colorScheme.onErrorContainer)
                done >= qty && qty > 0 -> Triple("HW - $done/$qty", MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
                done > 0 -> Triple("HW - $done/$qty", MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer)
                else -> Triple("HW - 0/$qty", MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        else -> Triple("Not Indexed", MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant)
    }

    Card(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    "${entry.part.qty} x ${entry.part.description}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    "${entry.part.width}\" x ${entry.part.length}\" • ${entry.part.material}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            StatusChip(text = label, backgroundColor = bg, contentColor = fg)
        }
    }
}

@Composable
private fun CncPartRow(part: AssemblyCncPart) {
    val (label, bg, fg) = when {
        part.isBadPart || part.sheetStatus == SheetStatus.HAS_BAD_PARTS ->
            Triple("CNC - Bad", MaterialTheme.colorScheme.errorContainer, MaterialTheme.colorScheme.onErrorContainer)
        part.sheetStatus == SheetStatus.COMPLETE ->
            Triple("CNC - Done", MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
        part.sheetStatus == SheetStatus.RE_NESTED ->
            Triple("CNC - Re-Nested", MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f), MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.6f))
        part.sheetStatus == SheetStatus.SKIPPED ->
            Triple("CNC - Skipped", MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer)
        else ->
            Triple("CNC - Not Started", MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant)
    }
    Card(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    part.partName.ifBlank { "Part #${part.partNumber}" },
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    "${part.width}\" x ${part.length}\" • ${part.materialName}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            StatusChip(text = label, backgroundColor = bg, contentColor = fg)
        }
    }
}

@Composable
private fun HardwoodPartRow(row: AssemblyHardwoodRow) {
    val qty = row.qty.coerceAtLeast(0)
    val done = row.doneCount.coerceAtLeast(0)
    val (label, bg, fg) = when {
        row.badCount > 0 ->
            Triple("HW - Bad", MaterialTheme.colorScheme.errorContainer, MaterialTheme.colorScheme.onErrorContainer)
        row.skipped ->
            Triple("HW - Skipped", MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer)
        done >= qty && qty > 0 ->
            Triple("HW - $done/$qty", MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
        done > 0 ->
            Triple("HW - $done/$qty", MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer)
        else ->
            Triple("HW - 0/$qty", MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant)
    }
    Card(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    row.description,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val detail = listOfNotNull(
                    row.material?.takeIf { it.isNotBlank() },
                    "${row.width} x ${row.length}"
                ).joinToString(" • ")
                if (detail.isNotBlank()) {
                    Text(
                        detail,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            StatusChip(text = label, backgroundColor = bg, contentColor = fg)
        }
    }
}

private fun AssemblyPaneView.toPaneSource(): PaneSource = when (this) {
    AssemblyPaneView.ASSEMBLY -> PaneSource.ASSEMBLY
    AssemblyPaneView.PLANS -> PaneSource.PLANS
    AssemblyPaneView.DELIVERY -> PaneSource.DELIVERY
    AssemblyPaneView.THREE_D -> PaneSource.THREE_D
    AssemblyPaneView.CHECKLIST -> PaneSource.CHECKLIST
}
