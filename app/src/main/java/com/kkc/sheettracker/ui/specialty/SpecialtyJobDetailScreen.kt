package com.kkc.sheettracker.ui.specialty

import com.kkc.sheettracker.ui.components.AppContentScaffold
import com.kkc.sheettracker.ui.components.appNavBottomPadding
import com.kkc.sheettracker.ui.components.rememberLazySectionExpansions

import com.kkc.sheettracker.ui.jobs.stationBarColor

import com.kkc.sheettracker.ui.components.KKCPillAction
import com.kkc.sheettracker.ui.components.rememberJobPacketActions
import androidx.compose.ui.graphics.vector.ImageVector
import com.kkc.sheettracker.ui.components.icons.ActionPrintIcon
import com.kkc.sheettracker.ui.components.icons.ViewKanbanIcon
import com.kkc.sheettracker.ui.components.icons.ViewListIcon
import com.kkc.sheettracker.ui.components.icons.ActionSplitViewIcon
import com.kkc.sheettracker.ui.components.icons.HardwoodsPlankIcon
import com.kkc.sheettracker.ui.components.icons.HardwoodsSpecialtyIcon
import com.kkc.sheettracker.ui.components.icons.StationCncIcon
import com.kkc.sheettracker.ui.components.icons.StationEdgeBanderIcon
import com.kkc.sheettracker.ui.components.icons.StationSawIcon
import com.kkc.sheettracker.ui.components.icons.StationSheetRipsIcon
import com.kkc.sheettracker.ui.components.icons.HardwoodsClosetRodIcon
import com.kkc.sheettracker.ui.components.icons.HardwoodsRipIcon
import com.kkc.sheettracker.ui.components.icons.ReferenceAssemblyIcon
import com.kkc.sheettracker.ui.components.icons.ReferenceDeliveryIcon
import com.kkc.sheettracker.ui.components.icons.ReferenceDeliverySheetIcon
import com.kkc.sheettracker.ui.components.icons.ReferencePlansIcon
import com.kkc.sheettracker.ui.components.icons.ReferencePullsIcon
import com.kkc.sheettracker.ui.components.icons.ReferenceView3DIcon
import com.kkc.sheettracker.ui.components.icons.SpecialtyDoorPanelsIcon
import com.kkc.sheettracker.ui.components.KKCHeaderTextButton
import com.kkc.sheettracker.ui.components.KKCPillActionColumn
import com.kkc.sheettracker.ui.components.KKCPillActionRow
import com.kkc.sheettracker.ui.components.LocalLandscapeChrome
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import com.kkc.sheettracker.ui.theme.LocalKKCIsDarkTheme
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.ViewKanban
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.TextButton
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.MoreVert
import com.kkc.sheettracker.ui.components.LocalLowEndMode
import com.kkc.sheettracker.ui.theme.KKCThemeColors
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.draw.scale
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import com.kkc.sheettracker.ui.components.KKCTopAppBar
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.ArrowDropUp
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.RoundedCornerShape
import com.kkc.sheettracker.ui.components.SectionProgressHeader
import com.kkc.sheettracker.ui.components.LocalNavBarDecoration
import com.kkc.sheettracker.ui.components.NavBarSpecialtyDecoration
import com.kkc.sheettracker.ui.components.StatusBorderedCard
import com.kkc.sheettracker.data.JobRepository
import com.kkc.sheettracker.data.UiPreferencesStore
import com.kkc.sheettracker.data.SPECIALTY_VIEWER_SECTION_ID_OTHER
import com.kkc.sheettracker.data.SPECIALTY_VIEWER_SECTION_ID_SHEET_RIPS
import com.kkc.sheettracker.data.SpecialtyStateStore
import com.kkc.sheettracker.data.SpecialtyViewerDefaults
import com.kkc.sheettracker.data.SpecialtyViewerDefaultsStore
import com.kkc.sheettracker.data.completionKeysForItem
import com.kkc.sheettracker.data.handoffFlagRef
import com.kkc.sheettracker.ui.handoff.HandoffItemUi
import com.kkc.sheettracker.ui.handoff.HandoffTruckChip
import com.kkc.sheettracker.ui.handoff.rememberHandoffFlags
import com.kkc.sheettracker.data.loadAdminBoardStock
import com.kkc.sheettracker.data.models.HardwoodCutlistIndex
import com.kkc.sheettracker.data.models.HardwoodDocType
import com.kkc.sheettracker.data.models.ReferenceDocType
import com.kkc.sheettracker.data.models.JobPdfRef
import androidx.compose.material.icons.filled.Visibility
import com.kkc.sheettracker.data.MoldingLibraryRepository
import com.kkc.sheettracker.data.models.AdminBoardStockItem
import com.kkc.sheettracker.data.models.MoldingLibraryItem
import com.kkc.sheettracker.ui.components.PrintDocumentsModal
import com.kkc.sheettracker.data.AdminModeController
import com.kkc.sheettracker.data.ArchiveLifecycleClient
import com.kkc.sheettracker.ui.detail.ArchiveLifecycleActionSheet
import com.kkc.sheettracker.ui.detail.archiveActionVisible
import com.kkc.sheettracker.data.models.SheetStatus
import com.kkc.sheettracker.data.models.SpecialtyItemAttachment
import com.kkc.sheettracker.data.models.SpecialtyResolvedItem
import com.kkc.sheettracker.data.models.SpecialtyStation
import com.kkc.sheettracker.data.models.StatusCounts
import com.kkc.sheettracker.ui.components.StatusChip
import com.kkc.sheettracker.ui.standards.MoldingDetailOverlay
import com.kkc.sheettracker.ui.standards.rememberSvgImageLoader
import com.kkc.sheettracker.data.cvjob.CvJobDoorPreviews
import com.kkc.sheettracker.data.cvjob.CvJobWings
import com.kkc.sheettracker.data.cvjob.CvWingGeometry
import com.kkc.sheettracker.data.cvjob.loadCvJobDoorPreviews
import com.kkc.sheettracker.data.cvjob.loadCvJobWings
import com.kkc.sheettracker.data.cvjob.resolveSpecialtyWings
import com.kkc.sheettracker.viewer3d.WingViewerScreen
import com.kkc.sheettracker.ui.components.rememberCvJobViewerSnapshot
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class, ExperimentalSharedTransitionApi::class)
@Composable
internal fun SpecialtyJobDetailScreen(
    jobFolderName: String,
    /**
     * Archive and view-only mode: the stores drop every write, so the screen shows the checklist
     * without checkboxes, edit, delete or Add Item that would look saved but change nothing.
     */
    readOnly: Boolean = false,
    specialtyStateStore: SpecialtyStateStore,
    specialtyViewerDefaultsStore: SpecialtyViewerDefaultsStore,
    jobRepository: JobRepository,
    cncProgressStore: com.kkc.sheettracker.data.ProgressStore,
    onOpenJobPacketDocument: (JobPdfRef) -> Unit,
    availability: com.kkc.sheettracker.navigation.SpecialtyAvailability,
    onOpenReferenceDocument: (ReferenceDocType, Int) -> Unit,
    onOpenThreeD: () -> Unit,
    onOpenDoorPanels: () -> Unit,
    onOpenSawRipList: () -> Unit,
    onOpenClosetRods: () -> Unit,
    onOpenSplitView: () -> Unit,
    onJumpToCabinet: ((String) -> Unit)? = null,
    tabletId: String,
    archiveClientFactory: suspend () -> ArchiveLifecycleClient?,
    onArchiveCompleted: () -> Unit,
    onBack: () -> Unit
) {
    val scanState by specialtyStateStore.scanState.collectAsState()
    val viewerDefaults by specialtyViewerDefaultsStore.defaults.collectAsState(initial = SpecialtyViewerDefaults())
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val checklist = rememberChecklistOverrides(jobFolderName)
    val completionOverrides = checklist.values
    val inFlightUpdates = checklist.inFlight
    var toggleErrorMessage by remember(jobFolderName) { mutableStateOf<String?>(null) }
    var showAddSheet by remember(jobFolderName) { mutableStateOf(false) }
    var showPrintDialog by remember { mutableStateOf(false) }
    var showArchiveActionSheet by remember(jobFolderName) { mutableStateOf(false) }
    val adminEnabled by AdminModeController.enabled.collectAsState()
    var editingItem by remember(jobFolderName) { mutableStateOf<com.kkc.sheettracker.data.models.SpecialtyItem?>(null) }
    var deleteTargetItemId by remember(jobFolderName) { mutableStateOf<String?>(null) }
    var expandedSectionIds by remember(jobFolderName) { mutableStateOf<Set<String>?>(null) }
    val viewerSnapshot by rememberCvJobViewerSnapshot(
        scanState.snapshot.basePath, jobFolderName, scanState.snapshot.generation
    )
    val jobWings = viewerSnapshot?.wings ?: CvJobWings.Missing
    val jobDoors = viewerSnapshot?.doors ?: CvJobDoorPreviews.NoJobData
    var selectedWing by remember(jobFolderName) { mutableStateOf<CvWingGeometry?>(null) }
    var wingChoices by remember(jobFolderName) { mutableStateOf<List<CvWingGeometry>?>(null) }
    LaunchedEffect(scanState.snapshot.generation, scanState.snapshot.basePath, jobFolderName) {
        selectedWing = null
        wingChoices = null
    }
    val loadedChecklist = rememberLoadedChecklist(
        specialtyStateStore = specialtyStateStore,
        jobFolderName = jobFolderName,
        overrides = checklist,
        filter = { isItemRelevantToMode(it, SpecialtySurfaceMode.SPECIALTY) }
    )
    val resolvedItems = loadedChecklist.items
    val handoffFlags = rememberHandoffFlags(
        basePath = scanState.snapshot.basePath,
        jobFolderName = jobFolderName,
        tabletId = tabletId,
        editable = !readOnly && tabletId.isNotBlank()
    )
    LaunchedEffect(handoffFlags.message) {
        handoffFlags.message?.let { text ->
            // Launch the snackbar in the screen scope first: consuming the message changes this
            // effect's key and would otherwise cancel a showSnackbar suspended in the effect.
            coroutineScope.launch { snackbarHostState.showSnackbar(text) }
            handoffFlags.consumeMessage()
        }
    }

    val sheetRipDoneVersion by specialtyStateStore.sheetRipDoneVersion.collectAsState()
    val hardwoodsProgressVersion by specialtyStateStore.hardwoodsProgressVersion.collectAsState()
    // Both read files (the done states parse every tablet's tracker on a cache miss), and
    // hardwoodsProgressVersion bumps on any job's hardwoods sync, so they load on IO.
    val sheetRipItems by produceState(emptyList<AdminBoardStockItem>(), scanState.snapshot.basePath, jobFolderName) {
        value = withContext(Dispatchers.IO) {
            specialtySheetRipItems(loadAdminBoardStock(File(scanState.snapshot.basePath), jobFolderName))
        }
    }
    val sheetRipDoneStates by produceState(
        emptyMap<String, Boolean>(),
        sheetRipItems,
        jobFolderName,
        sheetRipDoneVersion,
        hardwoodsProgressVersion
    ) {
        value = withContext(Dispatchers.IO) {
            specialtyStateStore.loadSheetRipDoneStates(jobFolderName, sheetRipItems, ::specialtySheetRipTarget)
        }
    }
    val cncProgressVersion by cncProgressStore.progressVersion.collectAsState()
    val sawMaterialBundle by produceState("" to emptyList<com.kkc.sheettracker.data.SawSheetMaterial>(),
        jobFolderName, scanState.snapshot.generation, cncProgressVersion, resolvedItems) {
        value = withContext(Dispatchers.IO) {
            jobFolderName to specialtyStateStore.loadSawSheetMaterials(jobFolderName, jobRepository.loadCncJob(jobFolderName), cncProgressStore)
        }
    }
    val sawMaterials = if (sawMaterialBundle.first == jobFolderName) sawMaterialBundle.second else emptyList()
    val usageBundle by produceState("" to emptyMap<String, Int>(), jobFolderName, hardwoodsProgressVersion) {
        value = withContext(Dispatchers.IO) { jobFolderName to specialtyStateStore.loadSheetUsageTotals(jobFolderName) }
    }
    val usageTotals = if (usageBundle.first == jobFolderName) usageBundle.second else emptyMap()
    val sawSheetMaterials: @Composable (Boolean) -> Unit = { compact ->
        SawSheetMaterialsDropdown(sawMaterials, usageTotals, jobFolderName, readOnly,
            onAdjust = { material, delta -> specialtyStateStore.adjustSheetUsage(jobFolderName, material, delta) },
            onSetCount = { material, count -> specialtyStateStore.saveSheetUsage(jobFolderName, material, count) },
            onHide = { material, hidden -> specialtyStateStore.hideSheetMaterial(jobFolderName, material, hidden) },
            modifier = Modifier.fillMaxWidth(), compact = compact)
    }
    // Molding preview — same pattern as HardwoodsWorkspaceScreen
    val moldingLibraryRepository = remember(scanState.snapshot.basePath) {
        MoldingLibraryRepository(File(scanState.snapshot.basePath))
    }
    var previewMoldingItem by remember(jobFolderName) { mutableStateOf<AdminBoardStockItem?>(null) }
    val moldingSvgImageLoader = rememberSvgImageLoader()
    val isDarkTheme = LocalKKCIsDarkTheme.current
    val context = LocalContext.current
    val uiPrefs = remember { UiPreferencesStore(context) }
    var kanbanLayout by remember { mutableStateOf(uiPrefs.getSpecialtyKanbanLayout()) }
    // Follow a toggle made on another open specialty screen (the setting is per tablet).
    DisposableEffect(uiPrefs) {
        val stopObserving = uiPrefs.observeSpecialtyKanbanLayout { kanbanLayout = it }
        onDispose { stopObserving() }
    }

    // Show current content immediately, then verify this job in the background.
    LaunchedEffect(jobFolderName) {
        specialtyStateStore.refreshJobOnOpen(jobFolderName)
    }
    LaunchedEffect(jobFolderName, viewerDefaults.expandedSectionIds) {
        if (expandedSectionIds == null) {
            expandedSectionIds = viewerDefaults.expandedSectionIds
        }
    }

    val stationOrder = remember(viewerDefaults.stationOrder) {
        specialtyDetailStationOrder(viewerDefaults.stationOrder)
    }
    val sections = remember(resolvedItems, stationOrder, sawMaterials.isNotEmpty()) {
        buildSpecialtyDetailSections(resolvedItems, stationOrder, hasSheetMaterials = sawMaterials.isNotEmpty())
    }
    val activeExpandedSectionIds = expandedSectionIds ?: viewerDefaults.expandedSectionIds
    val sectionExpansions = rememberLazySectionExpansions(
        sections.map { it.id } + SPECIALTY_VIEWER_SECTION_ID_SHEET_RIPS,
        activeExpandedSectionIds, listState
    )

    val completedItems = resolvedItems.count { isChecklistItemComplete(it, completionOverrides) }
    val totalItems = resolvedItems.size
    val summaryText = when {
        resolvedItems.isEmpty() && scanState.status != com.kkc.sheettracker.data.models.ScanStatus.READY ->
            "Specialty checklist details are loading."
        readOnly -> "$completedItems / $totalItems items complete (read-only)"
        else -> "$completedItems / $totalItems items complete"
    }
    // While loading, the plain text says so; once there are items, the shared summary line shows.
    val showSummaryAsText = resolvedItems.isEmpty()

    val navBarDeco = LocalNavBarDecoration.current
    LaunchedEffect(Unit) {
        navBarDeco.searchDecoration = null
        navBarDeco.keepSearchDeco = false
    }
    DisposableEffect(navBarDeco) {
        onDispose { navBarDeco.specialtyDecoration = null }
    }
    // Must NOT be a fresh NavBarSpecialtyDecoration instance every recomposition: it's a data
    // class, so a fresh instance (with a fresh onAddItem lambda) always compares unequal to
    // what's already published, making every reader of navBarDeco.specialtyDecoration see a
    // "changed" value and recompose -- which re-runs this SideEffect and publishes another
    // fresh instance, forever, at full frame rate. (Same bug as UnifiedJobsScreen/JobsSearchNavBar.kt
    // and AssemblyViewerScreen's assemblySearchDecoration.) onAddItem only closes over the
    // editingItem/showAddSheet vars remembered against jobFolderName, so keying on jobFolderName
    // keeps this decoration's identity stable across recompositions where nothing relevant changed.
    val specialtyDecoration = remember(jobFolderName) {
        NavBarSpecialtyDecoration(
            onAddItem = { editingItem = null; showAddSheet = true }
        )
    }
    SideEffect {
        navBarDeco.specialtyDecoration = if (readOnly) null else specialtyDecoration
    }

    // Specialty actions on the left of the action row, reference-document pills on the right.
    // Remembered so the row (a SubcomposeLayout) isn't handed new lists on every recomposition.
    val specialtyActions = remember(availability.hasClosetRods, onOpenDoorPanels, onOpenSawRipList, onOpenClosetRods, onOpenSplitView) {
        buildList {
            add(KKCPillAction("Door Panels", onOpenDoorPanels, SpecialtyDoorPanelsIcon, shortLabel = "Doors"))
            add(KKCPillAction("Rip List", onOpenSawRipList, HardwoodsRipIcon, shortLabel = "Rip"))
            if (availability.hasClosetRods) add(KKCPillAction("Closet Rods", onOpenClosetRods, HardwoodsClosetRodIcon, shortLabel = "Rods"))
            add(KKCPillAction("Split View", onOpenSplitView, ActionSplitViewIcon, shortLabel = "Split"))
        }
    }
    val referenceActions = remember(availability, onOpenReferenceDocument, onOpenThreeD) {
        buildList {
            if (availability.hasAssemblySheet) add(KKCPillAction("Assembly", { onOpenReferenceDocument(ReferenceDocType.ASSEMBLY, 1) }, ReferenceAssemblyIcon))
            if (availability.hasPlansElevations) add(KKCPillAction("Plans & Elevations", { onOpenReferenceDocument(ReferenceDocType.PLANS_ELEVATIONS, 1) }, ReferencePlansIcon))
            if (availability.hasDeliverySheet) add(KKCPillAction("Cover", { onOpenReferenceDocument(ReferenceDocType.DELIVERY_SHEETS, 1) }, ReferenceDeliverySheetIcon))
            if (availability.hasPullsSheet) add(KKCPillAction("Pulls", { onOpenReferenceDocument(ReferenceDocType.PULLS, 1) }, ReferencePullsIcon))
            if (availability.hasThreeDAssets) add(KKCPillAction("3D", onOpenThreeD, ReferenceView3DIcon))
        }
    }
    val jobPacketActions = rememberJobPacketActions(
        jobRepository = jobRepository,
        jobFolderName = jobFolderName,
        onOpenJobPacketDocument = onOpenJobPacketDocument
    )
    val landscape = LocalLandscapeChrome.current

    val onToggleChecked: (SpecialtyResolvedItem, SpecialtyChecklistToggle, Boolean) -> Unit = toggle@{ resolved, toggle, next ->
        if (readOnly) return@toggle
        checklist.toggle(
            scope = coroutineScope,
            key = toggle.controlId,
            next = next,
            write = {
                specialtyStateStore.setItemCompletionKey(
                    jobFolderName = jobFolderName,
                    itemId = resolved.item.id,
                    completionKey = toggle.completionKey,
                    completed = next
                )
            },
            onSaved = { toggleErrorMessage = null },
            onError = {
                val message = "Failed to update checklist item. Please retry."
                toggleErrorMessage = message
                snackbarHostState.showSnackbar(message)
            }
        )
    }
    val onPatchItemDims: (SpecialtyResolvedItem, String?, Double?, String?) -> Unit = patch@{ resolved, dims, qty, mat ->
        if (readOnly) return@patch
        coroutineScope.launch {
            try {
                specialtyStateStore.patchSpecialtyItemFields(jobFolderName, resolved.item.id, dims, qty, mat)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                snackbarHostState.showSnackbar("Failed to save dimensions.")
            }
        }
    }
    val onEditItem: (com.kkc.sheettracker.data.models.SpecialtyItem) -> Unit = { item ->
        editingItem = item
        showAddSheet = true
    }
    val sheetRipTarget: (AdminBoardStockItem) -> Int = ::specialtySheetRipTarget
    val sheetRipIsDone: (AdminBoardStockItem) -> Boolean = { item -> sheetRipDoneStates[item.id] == true }
    val onSetSheetRipDone: (AdminBoardStockItem, Boolean) -> Unit = rip@{ item, completed ->
        if (readOnly) return@rip
        coroutineScope.launch {
            try {
                specialtyStateStore.setSheetRipCompletion(
                    jobFolderName = jobFolderName,
                    item = item,
                    target = sheetRipTarget(item),
                    completed = completed
                )
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                snackbarHostState.showSnackbar("Failed to update sheet rip. Please retry.")
            }
        }
    }

    SharedTransitionLayout {
    Box(modifier = Modifier.fillMaxSize()) {
    AppContentScaffold(
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            KKCTopAppBar(
                title = {
                    // Landscape: the job name heads the content; the strip holds the buttons.
                    if (!landscape) {
                        Text(
                            jobFolderName,
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = { showPrintDialog = true }) {
                        Icon(ActionPrintIcon, contentDescription = "Print")
                    }
                    IconButton(onClick = {
                        kanbanLayout = !kanbanLayout
                        uiPrefs.setSpecialtyKanbanLayout(kanbanLayout)
                    }) {
                        Icon(
                            imageVector = if (kanbanLayout) ViewListIcon else ViewKanbanIcon,
                            contentDescription = if (kanbanLayout) "List layout" else "Kanban layout"
                        )
                    }
                    if (archiveActionVisible(adminEnabled = adminEnabled, sourceIsLive = true)) {
                        KKCHeaderTextButton(text = "Archive", onClick = { showArchiveActionSheet = true })
                    }
                    if (landscape) {
                        KKCPillActionColumn(actions = specialtyActions, trailingActions = referenceActions + jobPacketActions)
                    }
                },
                )
        },
    ) { padding ->
        if (kanbanLayout) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(top = 12.dp)
            ) {
                if (landscape) {
                    SpecialtyLandscapeTitle(jobFolderName, Modifier.padding(horizontal = 16.dp))
                }
                SpecialtySummary(
                    loadingText = summaryText.takeIf { showSummaryAsText },
                    done = completedItems,
                    total = totalItems,
                    stationCount = sections.size,
                    readOnly = readOnly,
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp)
                )
                if (!landscape) {
                    // Same inset/height as the station pill row below it, so both bars line up full-width.
                    KKCPillActionRow(
                        actions = specialtyActions,
                        trailingActions = referenceActions + jobPacketActions,
                        fillWidth = true,
                        wrap = true,
                        modifier = Modifier.padding(start = 12.dp, end = 12.dp, bottom = 12.dp)
                    )
                }
                // Same inline save-failure text the list shows (in addition to the snackbar).
                toggleErrorMessage?.takeIf { it.isNotBlank() }?.let { message ->
                    SpecialtyChecklistError(message, Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp))
                }
                if (resolvedItems.isEmpty() && sheetRipItems.isEmpty() && sawMaterials.isEmpty()) {
                    SpecialtyChecklistEmpty(Modifier.padding(horizontal = 16.dp))
                } else {
                    val kanbanColumns = remember(sections, sheetRipItems) {
                        buildSpecialtyKanbanColumns(sections, hasSheetRips = sheetRipItems.isNotEmpty())
                    }
                    SpecialtyKanbanBoard(
                        columns = kanbanColumns,
                        stationOrder = stationOrder,
                        completionOverrides = completionOverrides,
                        inFlightUpdates = inFlightUpdates,
                        sheetRipItems = sheetRipItems,
                        sheetRipIsDone = sheetRipIsDone,
                        sheetRipRow = { rip ->
                            SpecialtySheetRipRow(
                                item = rip,
                                isDone = sheetRipIsDone(rip),
                                target = sheetRipTarget(rip),
                                onSetDone = { completed -> onSetSheetRipDone(rip, completed) },
                                enabled = !readOnly,
                                onPreviewMolding = if (rip.moldingId != null) ({ previewMoldingItem = rip }) else null,
                                handoff = handoffFlags.uiFor(handoffFlagRef(rip)),
                                compact = true
                            )
                        },
                        handoffFor = { item -> handoffFlags.uiFor(handoffFlagRef(item)) },
                        sawSheetMaterials = { sawSheetMaterials(true) },
                        onToggle = onToggleChecked,
                        onView = onJumpToCabinet,
                        onEdit = onEditItem,
                        onDelete = { itemId -> deleteTargetItemId = itemId },
                        onPatchDims = onPatchItemDims,
                        basePath = scanState.snapshot.basePath,
                        jobFolderName = jobFolderName,
                        readOnly = readOnly,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        } else {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            state = listState,
            // Clears the nav bar plus its "Add Item" decoration so the last section is fully visible.
            contentPadding = PaddingValues(start = 16.dp, top = 12.dp, end = 16.dp, bottom = appNavBottomPadding(172.dp))
        ) {
            if (landscape) {
                item(key = "job-title") {
                    SpecialtyLandscapeTitle(jobFolderName)
                }
            }
            item(key = "summary") {
                SpecialtySummary(
                    loadingText = summaryText.takeIf { showSummaryAsText },
                    done = completedItems,
                    total = totalItems,
                    stationCount = sections.size,
                    readOnly = readOnly,
                    modifier = Modifier.padding(bottom = 12.dp)
                )
            }

            if (!landscape) {
                item(key = "actions") {
                    KKCPillActionRow(
                        actions = specialtyActions,
                        trailingActions = referenceActions + jobPacketActions,
                        fillWidth = true,
                        wrap = true,
                        modifier = Modifier.padding(bottom = 12.dp)
                    )
                }
            }

            if (sheetRipItems.isNotEmpty()) {
                val sheetDoneCount = sheetRipItems.count(sheetRipIsDone)
                val sheetExpanded = SPECIALTY_VIEWER_SECTION_ID_SHEET_RIPS in activeExpandedSectionIds
                item(key = "sheet-rips-spacing") {
                    Spacer(Modifier.height(12.dp))
                }
                stickyHeader(key = "sheet-rips-header") {
                    SectionProgressHeader(
                        title = "Sheet Rips",
                        icon = StationSheetRipsIcon,
                        itemCount = sheetRipItems.size,
                        done = sheetDoneCount,
                        total = sheetRipItems.size,
                        expanded = sheetExpanded,
                        onToggleExpanded = {
                            expandedSectionIds = toggleSpecialtySection(
                                current = activeExpandedSectionIds,
                                sectionId = SPECIALTY_VIEWER_SECTION_ID_SHEET_RIPS
                            )
                        },
                        modifier = Modifier.fillMaxWidth(),
                        showPill = false
                    )
                }

                val expansion = sectionExpansions.getValue(SPECIALTY_VIEWER_SECTION_ID_SHEET_RIPS)
                val sheetRipEntries = specialtySheetRipLazyRowEntries(orderKanbanCards(sheetRipItems, sheetRipIsDone).take(expansion.rowCount(sheetRipItems.size)))
                itemsIndexed(items = sheetRipEntries, key = { _, entry -> entry.key }) { index, entry ->
                    val item = entry.item
                    val isDark = LocalKKCIsDarkTheme.current
                    val backdropColor = if (isDark) Color(0xFF22252A) else Color.White
                    val isLast = index == sheetRipEntries.lastIndex
                    Box(
                        modifier = expansion.modifier()
                            .animateItem(fadeInSpec = null, fadeOutSpec = null)
                            .padding(bottom = if (isLast) 8.dp else 0.dp)
                            .fillMaxWidth()
                            .specialtySectionBackdrop(
                                color = backdropColor,
                                borderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                                isLast = isLast
                            )
                    ) {
                        SpecialtySheetRipRow(
                            item = item,
                            isDone = sheetRipIsDone(item),
                            target = sheetRipTarget(item),
                            onSetDone = { completed -> onSetSheetRipDone(item, completed) },
                            enabled = !readOnly,
                            onPreviewMolding = if (item.moldingId != null) ({ previewMoldingItem = item }) else null,
                            handoff = handoffFlags.uiFor(handoffFlagRef(item)),
                            modifier = Modifier.padding(
                                start = 8.dp,
                                top = if (index == 0) 8.dp else 0.dp,
                                end = 8.dp,
                                bottom = 8.dp
                            )
                        )
                    }
                }
            }

            if (resolvedItems.isEmpty() && sawMaterials.isEmpty()) {
                item(key = "empty") {
                    SpecialtyChecklistEmpty(Modifier.padding(top = 12.dp))
                }
            } else {
                sections.forEach { section ->
                    val sectionKey = section.id
                    val sectionDone = section.items.count { isChecklistItemComplete(it, completionOverrides) }
                    val sectionExpanded = section.id in activeExpandedSectionIds
                    // Match the station bar colors on the job list cards.
                    val sectionTint = if (section.id == SPECIALTY_VIEWER_SECTION_ID_OTHER) null
                                      else stationBarColor(section.id)

                    item(key = "section-$sectionKey-spacing") {
                        Spacer(Modifier.height(12.dp))
                    }
                    stickyHeader(key = "section-$sectionKey") {
                        SectionProgressHeader(
                            title = section.label,
                            itemCount = section.items.size,
                            done = sectionDone,
                            total = section.items.size,
                            expanded = sectionExpanded,
                            onToggleExpanded = {
                                expandedSectionIds = toggleSpecialtySection(
                                    current = activeExpandedSectionIds,
                                    sectionId = section.id
                                )
                            },
                            modifier = Modifier.fillMaxWidth(),
                            tintColor = sectionTint,
                            icon = specialtySectionIcon(section.id),
                            showPill = false
                        )
                    }

                    if (section.id == SpecialtyStation.SAW.name && sectionExpanded && sawMaterials.isNotEmpty()) {
                        item(key = "saw-sheet-materials") { sawSheetMaterials(false) }
                    }

                    // Open items stay on top in list order; finished ones sink to the bottom.
                    val expansion = sectionExpansions.getValue(sectionKey)
                    val sectionEntries = specialtyChecklistLazyRowEntries(
                        sectionKey,
                        orderKanbanCards(section.items) { isChecklistItemComplete(it, completionOverrides) }.take(expansion.rowCount(section.items.size))
                    )
                    itemsIndexed(items = sectionEntries, key = { _, entry -> entry.key }) { index, entry ->
                        val resolved = entry.item
                        val itemToggles = checklistTogglesForItem(resolved, completionOverrides)
                        val isDark = LocalKKCIsDarkTheme.current
                        val baseBackdrop = if (isDark) Color(0xFF22252A) else Color.White
                        // Faint wash of the section color, continuing the header's gradient.
                        val backdropColor = sectionTint
                            ?.copy(alpha = if (isDark) 0.12f else 0.05f)
                            ?.compositeOver(baseBackdrop)
                            ?: baseBackdrop
                        val backdropBorder = sectionTint?.copy(alpha = 0.35f)
                            ?: MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                        val isLast = index == sectionEntries.lastIndex
                        Box(
                            modifier = expansion.modifier()
                            .animateItem(fadeInSpec = null, fadeOutSpec = null)
                                .padding(bottom = if (isLast) 8.dp else 0.dp)
                                .fillMaxWidth()
                                .specialtySectionBackdrop(
                                    color = backdropColor,
                                    borderColor = backdropBorder,
                                    isLast = isLast
                                )
                        ) {
                            Column(
                                modifier = Modifier.padding(
                                    start = 8.dp,
                                    top = if (index == 0) 8.dp else 0.dp,
                                    end = 8.dp,
                                    bottom = 8.dp
                                )
                            ) {
                                SpecialtyChecklistRow(
                                    resolved = resolved,
                                    toggles = itemToggles,
                                    inFlightUpdates = inFlightUpdates,
                                    stationOrder = stationOrder,
                                    onJumpToCabinet = onJumpToCabinet,
                                    onOpenWing = { specialtyItem: com.kkc.sheettracker.data.models.SpecialtyItem ->
                                        val matches = resolveSpecialtyWings(specialtyItem, jobWings)
                                        when (matches.size) {
                                            0 -> Unit
                                            1 -> selectedWing = matches.single()
                                            else -> wingChoices = matches
                                        }
                                    }.takeIf { resolveSpecialtyWings(resolved.item, jobWings).isNotEmpty() },
                                    basePath = scanState.snapshot.basePath,
                                    jobFolderName = jobFolderName,
                                    onEditItem = onEditItem,
                                    onDeleteItem = { itemId ->
                                        deleteTargetItemId = itemId
                                    },
                                    myTabletId = specialtyStateStore.tabletId,
                                    onPatchDims = { dims, qty, mat -> onPatchItemDims(resolved, dims, qty, mat) },
                                    onCheckedChange = { toggle, next -> onToggleChecked(resolved, toggle, next) },
                                    readOnly = readOnly,
                                    collapseWhenComplete = true,
                                    handoff = handoffFlags.uiFor(handoffFlagRef(resolved.item)),
                                    sectionStation = section.id.takeUnless { it == SPECIALTY_VIEWER_SECTION_ID_OTHER },
                                    tintColor = sectionTint
                                )
                            }
                        }
                    }
                }
            }

            toggleErrorMessage?.takeIf { it.isNotBlank() }?.let { message ->
                item(key = "error") { SpecialtyChecklistError(message) }
            }
        }
        }

        // Add / Edit sheet
        if (showAddSheet) {
            AddSpecialtyItemSheet(
                existingItem = editingItem,
                tabletId = specialtyStateStore.tabletId,
                onDismiss = { showAddSheet = false; editingItem = null },
                onSave = { item ->
                    coroutineScope.launch {
                        try {
                            specialtyStateStore.saveTabletItem(jobFolderName, item)
                            showAddSheet = false
                            editingItem = null
                        } catch (e: Exception) {
                            snackbarHostState.showSnackbar("Failed to save item: ${e.message}")
                        }
                    }
                },
                onDelete = { itemId ->
                    deleteTargetItemId = itemId
                }
            )
        }

        // Delete confirmation dialog
        val deletingItemId = deleteTargetItemId
        if (deletingItemId != null) {
            AlertDialog(
                onDismissRequest = { deleteTargetItemId = null },
                title = { Text("Delete Item") },
                text = { Text("Delete this item? This cannot be undone.") },
                confirmButton = {
                    TextButton(onClick = {
                        deleteTargetItemId = null
                        coroutineScope.launch {
                            try {
                                specialtyStateStore.deleteTabletItem(jobFolderName, deletingItemId)
                            } catch (e: CancellationException) {
                                throw e
                            } catch (_: Exception) {
                                snackbarHostState.showSnackbar("Failed to delete item. Please retry.")
                            }
                        }
                    }) { Text("Delete") }
                },
                dismissButton = {
                    TextButton(onClick = { deleteTargetItemId = null }) { Text("Cancel") }
                }
            )
        }
        if (showPrintDialog) {
            PrintDocumentsModal(
                jobFolderName = jobFolderName,
                jobRepository = jobRepository,
                onDismissRequest = { showPrintDialog = false }
            )
        }
        wingChoices?.let { choices ->
            AlertDialog(
                onDismissRequest = { wingChoices = null },
                title = { Text("Choose island wing") },
                text = {
                    Column {
                        choices.forEach { wing ->
                            TextButton(onClick = { selectedWing = wing; wingChoices = null }) {
                                Text("Cabinet ${wing.cabinet}")
                            }
                        }
                    }
                },
                confirmButton = { TextButton(onClick = { wingChoices = null }) { Text("Cancel") } }
            )
        }
        if (showArchiveActionSheet) {
            ArchiveLifecycleActionSheet(
                folderName = jobFolderName,
                adminEnabled = adminEnabled,
                tabletId = tabletId,
                clientFactory = archiveClientFactory,
                onCompleted = onArchiveCompleted,
                onDismiss = { showArchiveActionSheet = false },
            )
        }
    }

        // Molding detail overlay — renders above the full screen, same pattern as HardwoodsWorkspaceScreen
        AnimatedVisibility(
            visible = previewMoldingItem != null,
            enter = fadeIn() + scaleIn(initialScale = 0.95f),
            exit  = fadeOut() + scaleOut(targetScale = 0.95f)
        ) {
            previewMoldingItem?.let { item ->
                val moldingId = item.moldingId
                if (moldingId != null) {
                    val parts    = moldingId.split(":", limit = 2)
                    val category = parts.getOrElse(0) { "" }
                    val fileId   = parts.getOrElse(1) { "" }
                    MoldingDetailOverlay(
                        item = MoldingLibraryItem(
                            id       = moldingId,
                            category = category,
                            fileId   = fileId,
                            name     = item.name
                        ),
                        repository              = moldingLibraryRepository,
                        svgImageLoader          = moldingSvgImageLoader,
                        sharedTransitionScope   = this@SharedTransitionLayout,
                        animatedVisibilityScope = this@AnimatedVisibility,
                        isDarkPreview           = isDarkTheme,
                        onDismiss               = { previewMoldingItem = null }
                    )
                }
            }
        }
    } // Box
    selectedWing?.let { wing ->
        val doorsById = (jobDoors as? CvJobDoorPreviews.Loaded)
            ?.allDoors?.associateBy { it.doorId }.orEmpty()
        WingViewerScreen(
            basePath = scanState.snapshot.basePath,
            jobFolderName = jobFolderName,
            wing = wing,
            doorsById = doorsById,
            onDismiss = { selectedWing = null }
        )
    }
    } // SharedTransitionLayout
}
internal fun hasClosetRodCutList(index: HardwoodCutlistIndex?): Boolean {
    return index
        ?.documents
        .orEmpty()
        .any { doc ->
            doc.docType == HardwoodDocType.CLOSET_ROD_CUT_LIST && doc.rows.isNotEmpty()
        }
}

/**
 * Finds an item's attachment where Hours Tracker stores it: checklist-backed items
 * ("checklist:<id>") under `.metadata/admin/checklist_attachments/<id>/`, specialty items under
 * `.metadata/admin/specialty_attachments/<id>/`. Tries the stored filename first, then any file
 * containing the attachment ID (legacy uploads saved with an item-ID prefix).
 */
internal fun resolveSpecialtyAttachmentFile(
    basePath: String,
    jobFolderName: String,
    itemId: String,
    attachment: SpecialtyItemAttachment
): File? {
    val isChecklist = itemId.startsWith("checklist:")
    val folder = if (isChecklist) "checklist_attachments" else "specialty_attachments"
    val attDir = File(basePath, "$jobFolderName/.metadata/admin/$folder/${itemId.removePrefix("checklist:")}")
    return File(attDir, attachment.filename).takeIf { attachment.filename.isNotBlank() && it.isFile }
        ?: attachment.id.takeIf { it.isNotBlank() }?.let { attId ->
            attDir.listFiles()?.firstOrNull { it.isFile && it.name.contains(attId) }
        }
}

@Composable
private fun SpecialtySectionHeader(
    label: String,
    completed: Int,
    total: Int,
    expanded: Boolean,
    onToggleExpanded: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggleExpanded)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = "$completed / $total",
                style = MaterialTheme.typography.labelMedium,
                color = if (completed >= total && total > 0)
                    MaterialTheme.colorScheme.primary
                else
                    MaterialTheme.colorScheme.onSurfaceVariant
            )
            Icon(
                imageVector = if (expanded) Icons.Default.ArrowDropUp else Icons.Default.ArrowDropDown,
                contentDescription = if (expanded) "Collapse $label" else "Expand $label",
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
@Composable
internal fun SpecialtyChecklistRow(
    resolved: SpecialtyResolvedItem,
    toggles: List<SpecialtyChecklistToggle>,
    inFlightUpdates: Map<String, Boolean>,
    stationOrder: List<SpecialtyStation> = SpecialtyStation.entries.toList(),
    onCheckedChange: (SpecialtyChecklistToggle, Boolean) -> Unit,
    onJumpToCabinet: ((String) -> Unit)? = null,
    onOpenWing: ((com.kkc.sheettracker.data.models.SpecialtyItem) -> Unit)? = null,
    onPatchDims: ((String?, Double?, String?) -> Unit)? = null,
    basePath: String = "",
    jobFolderName: String = "",
    onEditItem: ((com.kkc.sheettracker.data.models.SpecialtyItem) -> Unit)? = null,
    onDeleteItem: ((String) -> Unit)? = null,
    myTabletId: String = "",
    readOnly: Boolean = false,
    /** Shrinks a fully checked item to its checkbox(es) and name so open items stand out; tap to expand. */
    collapseWhenComplete: Boolean = false,
    handoff: HandoffItemUi? = null,
    /** The station section this row is listed under; other stations show as "also in …". */
    sectionStation: String? = null,
    /** Station color for the card's faint wash and the check outlines; null = neutral. */
    tintColor: Color? = null
) {
    val item = resolved.item
    val title = specialtyItemTitle(item.cabinetLabel, item.cabinetNumbers, item.name)
    val allChecked = toggles.isNotEmpty() && toggles.all { it.checked }
    // Keyed on allChecked so a row ticked complete collapses again after it was expanded.
    var expandedWhenComplete by remember(item.id, allChecked) { mutableStateOf(false) }
    val collapsed = collapseWhenComplete && allChecked && !expandedWhenComplete
    if (collapsed) {
        Column {
            CollapsedSpecialtyChecklistRow(
                title = title,
                toggles = toggles,
                inFlightUpdates = inFlightUpdates,
                onCheckedChange = onCheckedChange,
                onExpand = { expandedWhenComplete = true },
                readOnly = readOnly,
                accent = tintColor
            )
        }
        return
    }
    val completionKeys = completionKeysForItem(item)
    val totalSteps = completionKeys.size.coerceAtLeast(1)
    val completedSteps = toggles.count { it.checked }.coerceAtMost(totalSteps)
    val orderedStations = remember(item.stations, stationOrder) {
        orderSpecialtyStations(item.stations, stationOrder)
    }
    val meta = specialtyItemMetaLine(completedSteps, totalSteps, orderedStations, sectionStation)

    // Layout refresh (kkc-layout-direction): quiet step checks above the name, one meta line,
    // View + an overflow menu (Edit / Delete) instead of a red trash can on every item.
    SpecialtyItemCard(tintColor = tintColor) {
        Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                val hasChecksRow = toggles.isNotEmpty() || toggles.isEmpty() && orderedStations.isNotEmpty() ||
                    item.category == com.kkc.sheettracker.data.models.SpecialtyItemCategory.TO_ORDER
                if (hasChecksRow) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        modifier = Modifier.offset(x = (-6).dp)
                    ) {
                        SpecialtyInlineChecks(
                            title = title,
                            toggles = toggles,
                            inFlightUpdates = inFlightUpdates,
                            onCheckedChange = onCheckedChange,
                            readOnly = readOnly,
                            accent = tintColor
                        )
                        // Station checkboxes already name each station, so the chips only show when
                        // there is nothing to check.
                        if (toggles.isEmpty()) orderedStations.forEach { station ->
                            val chip = stationChipSpec(station)
                            StatusChip(text = chip.label, backgroundColor = chip.background, contentColor = chip.content)
                        }
                        if (item.category == com.kkc.sheettracker.data.models.SpecialtyItemCategory.TO_ORDER) {
                            StatusChip(
                                text = "To Order",
                                backgroundColor = MaterialTheme.colorScheme.tertiaryContainer,
                                contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                        }
                    }
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = meta,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (item.cabinetNumbers.isNotEmpty() && onJumpToCabinet != null) {
                    FilledTonalButton(
                        onClick = { onJumpToCabinet(item.cabinetNumbers.first()) },
                        contentPadding = PaddingValues(horizontal = 14.dp),
                        modifier = Modifier.height(40.dp)
                    ) { Text("View", style = MaterialTheme.typography.labelLarge) }
                }
                if (onOpenWing != null) {
                    FilledTonalButton(
                        onClick = { onOpenWing(item) },
                        contentPadding = PaddingValues(horizontal = 12.dp),
                        modifier = Modifier.height(40.dp)
                    ) { Text("View 3D", style = MaterialTheme.typography.labelLarge) }
                }
                if (!readOnly && (onEditItem != null || onDeleteItem != null)) {
                    SpecialtyItemOverflowMenu(
                        title = title,
                        onEdit = onEditItem?.let { edit -> { edit(item) } },
                        onDelete = onDeleteItem?.let { delete -> { delete(item.id) } }
                    )
                }
            }
        }
        // Delivery handoff and dims/material share one line instead of stacking.
        // Skipped entirely when neither has content so the card leaves no blank gap.
        val saving = toggles.any { toggle -> !isToggleEnabled(toggle.controlId, inFlightUpdates) }
        if (handoff != null || specialtyItemHasDetails(item, saving)) Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            handoff?.let { HandoffTruckChip(it) }
            Box(modifier = Modifier.weight(1f)) {
                SpecialtyItemDetails(
                    item = item,
                    onPatchDims = onPatchDims,
                    basePath = basePath,
                    jobFolderName = jobFolderName,
                    saving = saving,
                    readOnly = readOnly
                )
            }
        }
    }
}

/** "0/3 steps · also in Hardwoods" — the stations other than the section it is listed under. */
internal fun specialtyItemMetaLine(
    completedSteps: Int,
    totalSteps: Int,
    orderedStations: List<SpecialtyStation>,
    sectionStation: String?
): String {
    val others = if (sectionStation == null) emptyList()
        else orderedStations.filter { it.name != sectionStation }.map(::stationFilterLabel)
    return buildList {
        add("$completedSteps/$totalSteps step${if (totalSteps == 1) "" else "s"}")
        if (others.isNotEmpty()) add("also in ${others.joinToString(", ")}")
    }.joinToString(" · ")
}

/** Open item card: opaque surface with a very faint wash of the station color. */
@Composable
private fun SpecialtyItemCard(tintColor: Color?, content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    val surface = MaterialTheme.colorScheme.surface
    val dark = LocalKKCIsDarkTheme.current
    // Always opaque (composited over surface): a translucent fill under a shadow bleeds (CLAUDE.md).
    val container = tintColor?.copy(alpha = if (dark) 0.14f else 0.06f)?.compositeOver(surface) ?: surface
    val border = tintColor?.copy(alpha = 0.35f) ?: MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = container,
        border = BorderStroke(1.dp, border),
        shadowElevation = if (LocalLowEndMode.current.shadowsDisabled) 0.dp else 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .padding(start = 12.dp, top = 8.dp, end = 6.dp, bottom = 8.dp)
                .animateContentSize(),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            content = content
        )
    }
}

/** Edit / Delete behind ⋮ so delete isn't one stray tap away from the checkboxes. */
@Composable
private fun SpecialtyItemOverflowMenu(title: String, onEdit: (() -> Unit)?, onDelete: (() -> Unit)?) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }) {
            Icon(Icons.Filled.MoreVert, contentDescription = "More actions for $title")
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            onEdit?.let { edit ->
                DropdownMenuItem(
                    text = { Text("Edit item") },
                    leadingIcon = { Icon(Icons.Filled.Edit, contentDescription = null) },
                    onClick = { open = false; edit() }
                )
            }
            onDelete?.let { delete ->
                DropdownMenuItem(
                    text = { Text("Delete item", color = MaterialTheme.colorScheme.error) },
                    leadingIcon = { Icon(Icons.Filled.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                    onClick = { open = false; delete() }
                )
            }
        }
    }
}

/**
 * Quiet step checks: a small box outlined in the station color plus a short label (CNC / HW /
 * SAW …). The whole label is the touch target (36dp tall, wider than the box).
 */
@Composable
private fun SpecialtyInlineChecks(
    title: String,
    toggles: List<SpecialtyChecklistToggle>,
    inFlightUpdates: Map<String, Boolean>,
    onCheckedChange: (SpecialtyChecklistToggle, Boolean) -> Unit,
    readOnly: Boolean,
    accent: Color?
) {
    val outline = accent ?: MaterialTheme.colorScheme.outline
    val checkedFill = KKCThemeColors.statusColors.completeBorder
    toggles.forEach { toggle ->
        val enabled = !readOnly && isToggleEnabled(toggle.controlId, inFlightUpdates)
        val label = if (toggles.size > 1) shortDivisionLabel(toggle.label ?: toggle.completionKey) else null
        val description = if (toggles.size > 1) "$title done at ${toggle.label ?: toggle.completionKey}" else "$title done"
        Row(
            modifier = Modifier
                .heightIn(min = 36.dp)
                .widthIn(min = 40.dp)
                .clip(RoundedCornerShape(8.dp))
                .toggleable(
                    value = toggle.checked,
                    enabled = enabled,
                    role = androidx.compose.ui.semantics.Role.Checkbox,
                    onValueChange = { next: Boolean -> onCheckedChange(toggle, next) }
                )
                .semantics { contentDescription = description }
                .padding(horizontal = 6.dp)
                .alpha(if (enabled || readOnly) 1f else 0.5f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally)
        ) {
            Box(
                modifier = Modifier
                    .size(16.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(if (toggle.checked) checkedFill else Color.Transparent)
                    .border(1.5.dp, if (toggle.checked) checkedFill else outline, RoundedCornerShape(4.dp)),
                contentAlignment = Alignment.Center
            ) {
                if (toggle.checked) {
                    Icon(Icons.Filled.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(12.dp))
                }
            }
            if (label != null) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/** A finished item reduced to its checkbox(es) and name; tapping the card expands the full row. */
@Composable
private fun CollapsedSpecialtyChecklistRow(
    title: String,
    toggles: List<SpecialtyChecklistToggle>,
    inFlightUpdates: Map<String, Boolean>,
    onCheckedChange: (SpecialtyChecklistToggle, Boolean) -> Unit,
    onExpand: () -> Unit,
    readOnly: Boolean,
    accent: Color? = null
) {
    StatusBorderedCard(
        status = SheetStatus.COMPLETE,
        shape = MaterialTheme.shapes.medium,
        tonalElevation = 2.dp,
        onClick = onExpand
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            SpecialtyInlineChecks(
                title = title,
                toggles = toggles,
                inFlightUpdates = inFlightUpdates,
                onCheckedChange = onCheckedChange,
                readOnly = readOnly,
                accent = accent
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

/** True when [SpecialtyItemDetails] would draw anything; mirrors its conditions so callers can skip an empty slot. */
internal fun specialtyItemHasDetails(item: com.kkc.sheettracker.data.models.SpecialtyItem, saving: Boolean): Boolean =
    saving ||
        !item.notes.isNullOrBlank() ||
        !item.supplier.isNullOrBlank() ||
        !item.model.isNullOrBlank() ||
        !item.tracking.isNullOrBlank() ||
        !item.orderDate.isNullOrBlank() ||
        !item.orderUrl.isNullOrBlank() ||
        item.category == com.kkc.sheettracker.data.models.SpecialtyItemCategory.TO_ORDER ||
        SpecialtyStation.SAW in item.stations ||
        item.dimensions != null ||
        item.quantity != null ||
        !item.material.isNullOrBlank() ||
        item.attachments.isNotEmpty()

/**
 * An item's notes, order details, dims / quantity editor, attachments menu and "Saving..." line:
 * everything under the header. Shared by the list row and the kanban card so both show the same.
 */
@Composable
internal fun SpecialtyItemDetails(
    item: com.kkc.sheettracker.data.models.SpecialtyItem,
    onPatchDims: ((String?, Double?, String?) -> Unit)?,
    basePath: String,
    jobFolderName: String,
    saving: Boolean,
    readOnly: Boolean
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val notes = item.notes?.trim().orEmpty()
    val attachmentCount = item.attachments.size
    val supplier = item.supplier?.trim().orEmpty()
    val model = item.model?.trim().orEmpty()
    val tracking = item.tracking?.trim().orEmpty()
    val orderDate = item.orderDate?.trim().orEmpty()
    val orderUrl = item.orderUrl?.trim().orEmpty()
    var attachmentsExpanded by remember(item.id) { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        if (notes.isNotBlank()) SpecialtyMetaRow(label = "Notes", value = notes)
        if (supplier.isNotBlank()) SpecialtyMetaRow(label = "Supplier", value = supplier)
        if (model.isNotBlank()) SpecialtyMetaRow(label = "Model", value = model)
        if (tracking.isNotBlank()) SpecialtyMetaRow(label = "Tracking", value = tracking)
        if (orderDate.isNotBlank()) SpecialtyMetaRow(label = "Order Date", value = orderDate)
        if (orderUrl.isNotBlank()) SpecialtyMetaRow(label = "Order URL", value = orderUrl)
        if (item.category == com.kkc.sheettracker.data.models.SpecialtyItemCategory.TO_ORDER) {
            SpecialtyQuantitySection(
                item = item,
                onPatchQuantity = { q -> onPatchDims?.invoke(item.dimensions, q, item.material) },
                readOnly = readOnly
            )
        } else {
            val isSawStation = SpecialtyStation.SAW in item.stations
            if (isSawStation || item.dimensions != null || item.quantity != null || !item.material.isNullOrBlank()) {
                SpecialtyDimsSection(
                    item = item,
                    isSawStation = isSawStation,
                    onPatchDims = { d, q, m -> onPatchDims?.invoke(d, q, m) },
                    readOnly = readOnly
                )
            }
        }
        if (attachmentCount > 0) {
            Box {
                Surface(
                    tonalElevation = 0.dp,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.clickable { attachmentsExpanded = !attachmentsExpanded }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Attachments ($attachmentCount)",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Icon(
                            imageVector = if (attachmentsExpanded) Icons.Default.ArrowDropUp else Icons.Default.ArrowDropDown,
                            contentDescription = "Arrow Drop Down icon",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                DropdownMenu(
                    expanded = attachmentsExpanded,
                    onDismissRequest = { attachmentsExpanded = false }
                ) {
                    item.attachments.forEach { att ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = att.originalName.ifBlank { att.filename },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            onClick = {
                                attachmentsExpanded = false
                                if (basePath.isNotBlank() && jobFolderName.isNotBlank()) {
                                    val file = resolveSpecialtyAttachmentFile(basePath, jobFolderName, item.id, att)
                                    if (file != null) {
                                        try {
                                            val uri = androidx.core.content.FileProvider.getUriForFile(
                                                context,
                                                "${context.packageName}.provider",
                                                file
                                            )
                                            val intent = android.content.Intent(android.content.Intent.ACTION_VIEW).apply {
                                                setDataAndType(uri, att.mimeType ?: "application/octet-stream")
                                                addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                                                addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                            }
                                            context.startActivity(intent)
                                        } catch (e: Exception) {
                                            android.util.Log.e("KKC", "Failed to open attachment: ${file.absolutePath}", e)
                                        }
                                    }
                                }
                            }
                        )
                    }
                }
            }
        }
        if (saving) {
            Text(
                text = "Saving...",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

/**
 * "2 / 8 items complete · 6 left · 6 stations" (layout refresh; same KKCSummaryLine as CNC and
 * Hardwoods job detail). [loadingText] replaces it while the checklist has no items yet.
 */
@Composable
private fun SpecialtySummary(
    loadingText: String?,
    done: Int,
    total: Int,
    stationCount: Int,
    readOnly: Boolean,
    modifier: Modifier = Modifier
) {
    if (loadingText != null) {
        Text(
            text = loadingText,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = modifier
        )
        return
    }
    com.kkc.sheettracker.ui.components.KKCSummaryLine(
        done = done,
        total = total,
        unit = "items",
        left = (total - done).coerceAtLeast(0),
        itemsLabel = "$stationCount station${if (stationCount == 1) "" else "s"}" + if (readOnly) " · read-only" else "",
        modifier = modifier
    )
}

/** The inline checklist save-failure text (shown with the snackbar) in both layouts. */
@Composable
private fun SpecialtyChecklistError(message: String, modifier: Modifier = Modifier) {
    Text(
        text = message,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.error,
        modifier = modifier
    )
}

/** The empty-checklist text in both layouts. */
@Composable
private fun SpecialtyChecklistEmpty(modifier: Modifier = Modifier) {
    Text(
        "No specialty checklist items found.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier
    )
}

/** One sheet-rip tally row (material, label, feet, rip count). Used by the list and the board. */
@Composable
internal fun SpecialtySheetRipRow(
    item: AdminBoardStockItem,
    isDone: Boolean,
    target: Int,
    onSetDone: (Boolean) -> Unit,
    onPreviewMolding: (() -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    handoff: HandoffItemUi? = null,
    compact: Boolean = false
) {
    if (compact) {
        StatusBorderedCard(
            status = if (isDone) SheetStatus.COMPLETE else SheetStatus.NOT_STARTED,
            onClick = if (enabled) ({ onSetDone(!isDone) }) else null,
            shape = MaterialTheme.shapes.medium,
            tonalElevation = 2.dp,
            modifier = modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = isDone,
                        onCheckedChange = onSetDone,
                        enabled = enabled,
                        colors = CheckboxDefaults.colors(
                            checkedColor = kanbanColumnColor(SPECIALTY_VIEWER_SECTION_ID_SHEET_RIPS)
                        )
                    )
                    Spacer(Modifier.weight(1f))
                    if (onPreviewMolding != null) {
                        IconButton(onClick = onPreviewMolding) {
                            Icon(Icons.Filled.Visibility, contentDescription = "Preview ${item.name} molding profile")
                        }
                    }
                }
                Column(
                    modifier = Modifier.alpha(if (isDone) 0.6f else 1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(text = item.material, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text(
                        text = specialtySheetRipItemLabel(item),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Spacer(Modifier.weight(1f))
                        SpecialtySheetRipMetrics(item = item, target = target)
                    }
                }
                // A separate row prevents the handoff chip from squeezing card content.
                handoff?.let { HandoffTruckChip(it, Modifier.widthIn(max = 180.dp)) }
            }
        }
    } else {
        Surface(
            tonalElevation = 3.dp,
            shape = MaterialTheme.shapes.medium,
            modifier = modifier
                .fillMaxWidth()
                .alpha(if (isDone) 0.5f else 1f)
                .clickable(enabled = enabled) { onSetDone(!isDone) }
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Checkbox(checked = isDone, onCheckedChange = onSetDone, enabled = enabled)
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = item.material, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    Text(
                        text = specialtySheetRipItemLabel(item),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (onPreviewMolding != null) {
                    IconButton(onClick = onPreviewMolding) {
                        Icon(Icons.Filled.Visibility, contentDescription = "Preview ${item.name} molding profile")
                    }
                }
                // Capped so a long label ellipsizes in the chip instead of squeezing the material name.
                handoff?.let { HandoffTruckChip(it, Modifier.padding(start = 6.dp).widthIn(max = 180.dp)) }
                SpecialtySheetRipMetrics(item = item, target = target)
            }
        }
    }
}

@Composable
private fun SpecialtySheetRipMetrics(item: AdminBoardStockItem, target: Int) {
    Column(horizontalAlignment = Alignment.End) {
        Text(text = "${(item.feet ?: 0.0).toInt()} ft", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
        Text(
            text = specialtySheetRipLengthLabel(target, item.ripLength),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

internal fun specialtyItemTitle(cabinetLabel: String?, cabinetNumbers: List<String>, name: String): String {
    val explicitLabel = cabinetLabel?.trim().orEmpty()
    if (explicitLabel.isNotBlank()) return "$explicitLabel - $name"
    val cleaned = cabinetNumbers
        .map { it.trim() }
        .filter { it.isNotBlank() }
    if (cleaned.isEmpty()) return name
    val cabinetLabel = cleaned.joinToString(", ") { cab ->
        if (cab.startsWith("#")) cab else "#$cab"
    }
    return "$cabinetLabel - $name"
}

/**
 * One slice of a section's shared backdrop. Each lazy row draws its own slice so the rows
 * read as a single connected panel under the sticky header: sides always, and the rounded
 * bottom edge only on the last row. The top stays open because the header sits above it.
 */
private fun Modifier.specialtySectionBackdrop(
    color: Color,
    borderColor: Color,
    isLast: Boolean,
    cornerRadius: Dp = 10.dp,
    borderWidth: Dp = 3.dp
): Modifier = drawBehind {
    val stroke = borderWidth.toPx()
    val half = stroke / 2f
    val w = size.width
    val h = size.height
    val r = if (isLast) cornerRadius.toPx().coerceAtMost(h / 2f) else 0f
    val corner = CornerRadius(r, r)
    drawPath(
        path = Path().apply {
            addRoundRect(
                RoundRect(
                    left = 0f, top = 0f, right = w, bottom = h,
                    topLeftCornerRadius = CornerRadius.Zero,
                    topRightCornerRadius = CornerRadius.Zero,
                    bottomRightCornerRadius = corner,
                    bottomLeftCornerRadius = corner
                )
            )
        },
        color = color
    )
    val outline = Path().apply {
        if (isLast) {
            val ir = (r - half).coerceAtLeast(0f)
            moveTo(half, 0f)
            lineTo(half, h - half - ir)
            arcTo(Rect(half, h - half - 2 * ir, half + 2 * ir, h - half), 180f, -90f, false)
            lineTo(w - half - ir, h - half)
            arcTo(Rect(w - half - 2 * ir, h - half - 2 * ir, w - half, h - half), 90f, -90f, false)
            lineTo(w - half, 0f)
        } else {
            moveTo(half, 0f)
            lineTo(half, h)
            moveTo(w - half, 0f)
            lineTo(w - half, h)
        }
    }
    drawPath(path = outline, color = borderColor, style = Stroke(width = stroke))
}

internal data class SpecialtyLazyRowEntry<T>(
    val key: String,
    val item: T
)

internal fun specialtySheetRipLazyRowEntries(
    items: List<AdminBoardStockItem>
): List<SpecialtyLazyRowEntry<AdminBoardStockItem>> = items.map { item ->
    SpecialtyLazyRowEntry(
        key = "sheet-rip|${item.id}",
        item = item
    )
}

/** How many rips a sheet-rip row needs: its feet over the rip length, rounded up. */
internal fun specialtySheetRipTarget(item: AdminBoardStockItem): Int =
    Math.ceil((item.feet ?: 0.0) / item.ripLength).toInt().coerceAtLeast(0)

internal fun specialtySheetRipItems(
    items: List<AdminBoardStockItem>
): List<AdminBoardStockItem> = items.filter {
    it.mode.equals("sheet", ignoreCase = true) && it.feet != null && it.feet > 0
}

internal fun specialtySheetRipLengthLabel(rips: Int, ripLength: Int): String = "${rips}x ${ripLength}ft Sheet Rips"

internal fun specialtySheetRipItemLabel(item: AdminBoardStockItem): String =
    if (item.mode.equals("sheet", ignoreCase = true) && item.type.equals("crown", ignoreCase = true)) {
        "Plywood Crown — ${item.name}"
    } else {
        item.name
    }

internal fun specialtyChecklistLazyRowEntries(
    sectionId: String,
    items: List<SpecialtyResolvedItem>
): List<SpecialtyLazyRowEntry<SpecialtyResolvedItem>> = items.map { item ->
    SpecialtyLazyRowEntry(
        key = "section|$sectionId|${item.item.id}",
        item = item
    )
}

internal fun SpecialtyStation.icon(): ImageVector = when (this) {
    SpecialtyStation.CNC -> StationCncIcon
    SpecialtyStation.HARDWOODS -> HardwoodsPlankIcon
    SpecialtyStation.SAW -> StationSawIcon
    SpecialtyStation.EDGE_BANDER -> StationEdgeBanderIcon
    SpecialtyStation.ASSEMBLY -> ReferenceAssemblyIcon
    SpecialtyStation.SPECIALTY -> HardwoodsSpecialtyIcon
    SpecialtyStation.DELIVERY -> ReferenceDeliveryIcon
}

/** Section ids are station names (plus sheet rips); the "other" bucket has no icon. */
internal fun specialtySectionIcon(sectionId: String): ImageVector? =
    if (sectionId == SPECIALTY_VIEWER_SECTION_ID_SHEET_RIPS) StationSheetRipsIcon
    else SpecialtyStation.entries.firstOrNull { it.name == sectionId }?.icon()

internal data class SpecialtyDetailSection(
    val id: String,
    val label: String,
    val items: List<SpecialtyResolvedItem>
)

internal fun specialtyDetailStationOrder(savedOrder: List<SpecialtyStation>): List<SpecialtyStation> {
    val ordered = LinkedHashSet<SpecialtyStation>()
    savedOrder.forEach { ordered += it }
    SpecialtyStation.entries.forEach { ordered += it }
    return ordered.toList()
}

internal fun buildSpecialtyDetailSections(
    resolvedItems: List<SpecialtyResolvedItem>,
    stationOrder: List<SpecialtyStation>,
    hasSheetMaterials: Boolean = false
): List<SpecialtyDetailSection> {
    if (resolvedItems.isEmpty() && !hasSheetMaterials) return emptyList()
    val effectiveOrder = specialtyDetailStationOrder(stationOrder)
    val buckets = linkedMapOf<String, MutableList<SpecialtyResolvedItem>>()
    effectiveOrder.forEach { buckets[it.name] = mutableListOf() }
    buckets[SPECIALTY_VIEWER_SECTION_ID_OTHER] = mutableListOf()

    resolvedItems.forEach { resolved ->
        val stations = orderSpecialtyStations(resolved.item.stations, effectiveOrder)
        if (stations.isEmpty()) {
            buckets.getValue(SPECIALTY_VIEWER_SECTION_ID_OTHER) += resolved
        } else {
            stations.forEach { station ->
                buckets.getValue(station.name) += resolved
            }
        }
    }

    return buildList {
        effectiveOrder.forEach { station ->
            val items = buckets[station.name].orEmpty()
            if (items.isNotEmpty() || (hasSheetMaterials && station == SpecialtyStation.SAW)) {
                add(
                    SpecialtyDetailSection(
                        id = station.name,
                        label = stationFilterLabel(station),
                        items = items.toList()
                    )
                )
            }
        }
        val otherItems = buckets[SPECIALTY_VIEWER_SECTION_ID_OTHER].orEmpty()
        if (otherItems.isNotEmpty()) {
            add(
                SpecialtyDetailSection(
                    id = SPECIALTY_VIEWER_SECTION_ID_OTHER,
                    label = "Other",
                    items = otherItems.toList()
                )
            )
        }
    }
}

internal fun toggleSpecialtySection(current: Set<String>, sectionId: String): Set<String> {
    val next = LinkedHashSet(current)
    if (!next.add(sectionId)) {
        next.remove(sectionId)
    }
    return next
}

internal fun orderSpecialtyStations(
    stations: List<SpecialtyStation>,
    stationOrder: List<SpecialtyStation>
): List<SpecialtyStation> {
    if (stations.isEmpty()) return emptyList()
    return orderSpecialtyStations(stations, specialtyStationRank(stationOrder))
}

/** Each station's position in the effective station order, for [orderSpecialtyStations]. */
internal fun specialtyStationRank(stationOrder: List<SpecialtyStation>): Map<SpecialtyStation, Int> =
    specialtyDetailStationOrder(stationOrder).withIndex().associate { (index, station) -> station to index }

internal fun orderSpecialtyStations(
    stations: List<SpecialtyStation>,
    stationRank: Map<SpecialtyStation, Int>
): List<SpecialtyStation> {
    if (stations.isEmpty()) return emptyList()
    return stations
        .distinct()
        .sortedBy { stationRank[it] ?: Int.MAX_VALUE }
}

private fun shortDivisionLabel(label: String): String {
    val key = label.trim().uppercase()
    return when {
        "HARDWOODS" in key -> "HW"
        "ASSEMBLY" in key -> "ASM"
        "SPECIALTY" in key -> "SPEC"
        "EDGE" in key -> "EDGE"
        else -> key.take(4)
    }
}

private data class StationChipSpec(
    val label: String,
    val background: androidx.compose.ui.graphics.Color,
    val content: androidx.compose.ui.graphics.Color
)

@Composable
private fun stationChipSpec(station: SpecialtyStation): StationChipSpec {
    val scheme = MaterialTheme.colorScheme
    return when (station) {
        SpecialtyStation.CNC -> StationChipSpec("CNC", scheme.primaryContainer, scheme.onPrimaryContainer)
        SpecialtyStation.HARDWOODS -> StationChipSpec("HW", scheme.secondaryContainer, scheme.onSecondaryContainer)
        SpecialtyStation.SAW -> StationChipSpec("SAW", scheme.tertiaryContainer, scheme.onTertiaryContainer)
        SpecialtyStation.EDGE_BANDER -> StationChipSpec("EDGE", scheme.tertiaryContainer, scheme.onTertiaryContainer)
        SpecialtyStation.ASSEMBLY -> StationChipSpec("ASM", scheme.secondaryContainer, scheme.onSecondaryContainer)
        SpecialtyStation.SPECIALTY -> StationChipSpec("SPEC", scheme.surfaceVariant, scheme.onSurfaceVariant)
        SpecialtyStation.DELIVERY -> StationChipSpec("DELIVERY", Color(0xFFDCFCE7), Color(0xFF15803D))
    }
}


@Composable
private fun SpecialtyMetaRow(
    label: String,
    value: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = "$label:",
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
    }
}

internal data class SpecialtyChecklistToggle(
    val controlId: String,
    val completionKey: String,
    val label: String?,
    val checked: Boolean
)

internal fun checklistTogglesForItem(
    resolved: SpecialtyResolvedItem,
    completionOverrides: Map<String, Boolean>
): List<SpecialtyChecklistToggle> {
    val completionKeys = completionKeysForItem(resolved.item)
    return completionKeys.map { completionKey ->
        val controlId = checklistControlId(resolved.item.id, completionKey)
        val checked = completionOverrides[controlId] ?: (resolved.completionByKey[completionKey]?.completed == true)
        SpecialtyChecklistToggle(
            controlId = controlId,
            completionKey = completionKey,
            label = if (completionKeys.size >= 2) completionKey.replace('_', ' ') else null,
            checked = checked
        )
    }
}

internal fun isChecklistItemComplete(
    resolved: SpecialtyResolvedItem,
    completionOverrides: Map<String, Boolean>
): Boolean {
    return checklistTogglesForItem(resolved, completionOverrides).all { toggle -> toggle.checked }
}

private fun checklistControlId(itemId: String, completionKey: String): String {
    return "$itemId::$completionKey"
}

internal fun isToggleEnabled(controlId: String, inFlightUpdates: Map<String, Boolean>): Boolean {
    return inFlightUpdates[controlId] != true
}

/** Human-readable label for a station — used in filter chips and summary text. */
private fun stationFilterLabel(station: SpecialtyStation): String = when (station) {
    SpecialtyStation.SAW -> "Saw"
    SpecialtyStation.EDGE_BANDER -> "Edge Bander"
    SpecialtyStation.ASSEMBLY -> "Assembly"
    SpecialtyStation.CNC -> "CNC"
    SpecialtyStation.HARDWOODS -> "Hardwoods"
    SpecialtyStation.SPECIALTY -> "Specialty"
    SpecialtyStation.DELIVERY -> "Delivery"
}

@Composable
internal fun SpecialtyDimsSection(
    item: com.kkc.sheettracker.data.models.SpecialtyItem,
    isSawStation: Boolean,
    onPatchDims: (String?, Double?, String?) -> Unit,
    readOnly: Boolean = false
) {
    var editing by remember(item.id) { mutableStateOf(false) }
    var editDims by remember(item.id) { mutableStateOf(item.dimensions ?: "") }
    var editQty by remember(item.id) { mutableStateOf(item.quantity?.let(::formatSpecialtyQuantity) ?: "") }
    var editMat by remember(item.id) { mutableStateOf(item.material ?: "") }
    val hasData = !item.dimensions.isNullOrBlank() || item.quantity != null || !item.material.isNullOrBlank()

    if (isSawStation && !readOnly) {
        if (editing) {
            Column(modifier = Modifier.fillMaxWidth().padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(value = editDims, onValueChange = { editDims = it }, label = { Text("Dims") }, modifier = Modifier.weight(2f), singleLine = true)
                    OutlinedTextField(value = editQty, onValueChange = { editQty = it }, label = { Text("Qty") }, modifier = Modifier.weight(1f), singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                    OutlinedTextField(value = editMat, onValueChange = { editMat = it }, label = { Text("Material") }, modifier = Modifier.weight(2f), singleLine = true)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = {
                        onPatchDims(editDims.trim().takeIf { it.isNotBlank() }, editedSpecialtyQuantity(item.quantity, editQty), editMat.trim().takeIf { it.isNotBlank() })
                        editing = false
                    }) { Text("Save") }
                    TextButton(onClick = {
                        editDims = item.dimensions ?: ""
                        editQty = item.quantity?.let(::formatSpecialtyQuantity) ?: ""
                        editMat = item.material ?: ""
                        editing = false
                    }) { Text("Cancel") }
                }
            }
        } else {
            Row(modifier = Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (!hasData) {
                    SuggestionChip(onClick = { editing = true }, label = { Text("Add dims...", style = MaterialTheme.typography.labelSmall) })
                } else {
                    if (!item.dimensions.isNullOrBlank()) SuggestionChip(onClick = { editing = true }, label = { Text(item.dimensions, style = MaterialTheme.typography.labelSmall) })
                    if (item.quantity != null) SuggestionChip(onClick = { editing = true }, label = { Text("Qty: ${formatSpecialtyQuantity(item.quantity)}", style = MaterialTheme.typography.labelSmall) })
                    if (!item.material.isNullOrBlank()) SuggestionChip(onClick = { editing = true }, label = { Text(item.material, style = MaterialTheme.typography.labelSmall) })
                }
            }
        }
    } else if (hasData) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            if (!item.dimensions.isNullOrBlank()) Row { Text("Dims: ", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold); Text(item.dimensions, style = MaterialTheme.typography.bodySmall) }
            if (item.quantity != null) Row { Text("Qty: ", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold); Text(formatSpecialtyQuantity(item.quantity), style = MaterialTheme.typography.bodySmall) }
            if (!item.material.isNullOrBlank()) Row { Text("Material: ", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold); Text(item.material, style = MaterialTheme.typography.bodySmall) }
        }
    }
}

/**
 * Quantity for display and edit fields: at most 4 decimals, trailing zeros dropped. Stored values
 * carry float noise (e.g. 51.042500000000004) that otherwise showed up verbatim.
 */
internal fun formatSpecialtyQuantity(quantity: Double): String {
    // BigDecimal(Double) throws on NaN/Infinity, which lenient JSON and the Qty field can produce.
    if (!quantity.isFinite()) return quantity.toString()
    return java.math.BigDecimal(quantity)
        .setScale(4, java.math.RoundingMode.HALF_UP)
        .stripTrailingZeros()
        .toPlainString()
}

/**
 * The quantity to save from a Qty field. The field is pre-filled with the rounded display text, so
 * text still equal to that means "unchanged" and keeps the exact stored value instead of writing
 * the rounded one back. Blank clears it; unparseable or non-finite text also saves null, as before.
 */
internal fun editedSpecialtyQuantity(original: Double?, fieldText: String): Double? {
    val text = fieldText.trim()
    if (original != null && text == formatSpecialtyQuantity(original)) return original
    return text.toDoubleOrNull()?.takeIf { it.isFinite() }
}

@Composable
internal fun SpecialtyQuantitySection(
    item: com.kkc.sheettracker.data.models.SpecialtyItem,
    onPatchQuantity: (Double?) -> Unit,
    readOnly: Boolean = false
) {
    if (readOnly) {
        if (item.quantity != null) {
            Text(
                text = "Qty: ${formatSpecialtyQuantity(item.quantity)}",
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
        return
    }
    var editing by remember(item.id) { mutableStateOf(false) }
    var editQty by remember(item.id) { mutableStateOf(item.quantity?.let(::formatSpecialtyQuantity) ?: "") }

    if (editing) {
        Row(modifier = Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedTextField(value = editQty, onValueChange = { editQty = it }, label = { Text("Qty") }, modifier = Modifier.weight(1f), singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
            Button(onClick = {
                onPatchQuantity(editedSpecialtyQuantity(item.quantity, editQty))
                editing = false
            }) { Text("Save") }
            TextButton(onClick = {
                editQty = item.quantity?.let(::formatSpecialtyQuantity) ?: ""
                editing = false
            }) { Text("Cancel") }
        }
    } else {
        Row(modifier = Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (item.quantity != null) {
                SuggestionChip(onClick = { editing = true }, label = { Text("Qty: ${formatSpecialtyQuantity(item.quantity)}", style = MaterialTheme.typography.labelSmall) })
            } else {
                SuggestionChip(onClick = { editing = true }, label = { Text("Add quantity...", style = MaterialTheme.typography.labelSmall) })
            }
        }
    }
}

/** Landscape job name at the top of the content (the header strip holds only buttons). */
@Composable
private fun SpecialtyLandscapeTitle(jobFolderName: String, modifier: Modifier = Modifier) {
    Text(
        text = jobFolderName,
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.Bold,
        maxLines = 2,
        modifier = modifier.padding(bottom = 4.dp)
    )
}
