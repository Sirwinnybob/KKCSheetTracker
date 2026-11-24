package com.kkc.sheettracker.ui.jobs

import com.kkc.sheettracker.ui.components.AppContentScaffold
import com.kkc.sheettracker.ui.components.appNavBottomPadding
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.LazyGridItemScope
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.util.lerp
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.kkc.sheettracker.ui.components.kkcCardDepth
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import android.content.res.Configuration
import com.kkc.sheettracker.data.AdminModeController
import com.kkc.sheettracker.data.ArchiveAdminClient
import com.kkc.sheettracker.data.AdminSyncClient
import com.kkc.sheettracker.data.AdminSyncConfig
import com.kkc.sheettracker.data.DeliveryScheduleEditRequest
import com.kkc.sheettracker.data.DeliveryScheduleRequestStore
import com.kkc.sheettracker.data.DeliveryEditOutcome
import com.kkc.sheettracker.data.DeliveryScheduleEditor
import com.kkc.sheettracker.data.overlayPendingDeliveryRequest
import com.kkc.sheettracker.data.pendingDeliverySlotKeys
import com.kkc.sheettracker.data.JobBoardEdit
import com.kkc.sheettracker.data.JobBoardRequestStore
import com.kkc.sheettracker.data.JobRepository
import com.kkc.sheettracker.data.ProductionOrderRequestStore
import com.kkc.sheettracker.data.UiPreferencesStore
import com.kkc.sheettracker.data.models.DeliverySchedulePickerJob
import com.kkc.sheettracker.data.models.DeliverySchedule
import com.kkc.sheettracker.data.models.JobLabel
import com.kkc.sheettracker.data.models.RefreshReason
import com.kkc.sheettracker.data.models.ScanStatus
import com.kkc.sheettracker.data.unified.UnifiedMetadataEngineRegistry
import com.kkc.sheettracker.ui.admin.JobLabelEditorNavBarControls
import com.kkc.sheettracker.ui.components.DeliveryScheduleBanner
import com.kkc.sheettracker.ui.components.DeliveryScheduleDialog
import com.kkc.sheettracker.ui.components.deliveryJobHighlight
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import com.kkc.sheettracker.ui.components.JobBoardGrid
import com.kkc.sheettracker.ui.components.JobBoardItem
import com.kkc.sheettracker.ui.components.KKCBrandedTitle
import com.kkc.sheettracker.ui.components.KKCTopAppBar
import com.kkc.sheettracker.ui.components.LocalLowEndMode
import com.kkc.sheettracker.ui.components.LocalNavBarDecoration
import com.kkc.sheettracker.ui.components.TopBarClock
import com.kkc.sheettracker.ui.components.animateEntrance
import com.kkc.sheettracker.ui.components.boardReorderEnabled
import com.kkc.sheettracker.ui.components.mergeActiveReorder
import com.kkc.sheettracker.ui.components.moveActiveByKey
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import com.kkc.sheettracker.ui.detail.RestoreArchivedJobSheet
import com.kkc.sheettracker.ui.detail.restoreActionVisible
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withContext
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyGridState
import sh.calvin.reorderable.rememberReorderableLazyListState
import java.io.File

/**
 * Pinning copies a card: the grid original keeps its schedule spot, the pinned copy fades in above
 * the grid, and every other grid item (headers, dividers, cards) springs to its new position.
 * Low-end mode (animations off) gets no item motion at all.
 *
 * No `animateContentSize` here: it always `clipToBounds()`, and this modifier sits before the
 * card's `kkcCardDepth`, so it would clip the card's shadow away entirely.
 */
private fun LazyGridItemScope.gridItemMotion(enabled: Boolean): Modifier =
    if (enabled) {
        Modifier
            .animateItem(
                placementSpec = spring(
                    dampingRatio = Spring.DampingRatioLowBouncy,
                    stiffness = Spring.StiffnessLow,
                    visibilityThreshold = IntOffset.VisibilityThreshold
                )
            )
    } else {
        Modifier
    }

internal fun shouldRunUnifiedJobsBackgroundWork(active: Boolean): Boolean = active

internal fun shouldLoadUnifiedJobsLabels(active: Boolean): Boolean = active

internal fun deliveryScheduleForJobsScreen(schedule: DeliverySchedule): DeliverySchedule = schedule

// Delivery edits must outlive the Jobs route (an offline edit waits ~10 s before it is queued) and
// stay serialized across screen instances, so the scope and lock are process-lifetime. Lazy so
// plain JVM tests that touch this file never initialize the Main dispatcher.
private val deliveryEditScope by lazy { CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate) }
private val deliveryEditMutex = Mutex()
private val deliveryEditRunner by lazy { DeliveryEditRunner(deliveryEditScope, deliveryEditMutex) }

internal fun applyCanonicalDeliverySchedule(
    schedule: DeliverySchedule?,
    callback: (DeliverySchedule) -> Unit
): Boolean {
    if (schedule != null) {
        callback(schedule)
        return true
    }
    return false
}

/**
 * Single production seam between the navigation-owned delivery state and every Jobs UI consumer.
 * Both banner variants, the edit dialog, and direct-edit success responses use this binding.
 */
internal class UnifiedJobsDeliveryScheduleBinding(
    schedule: DeliverySchedule,
    private val onDeliveryScheduleApplied: (DeliverySchedule) -> Unit
) {
    val bannerSchedule: DeliverySchedule = deliveryScheduleForJobsScreen(schedule)
    val dialogSchedule: DeliverySchedule = deliveryScheduleForJobsScreen(schedule)

    fun applyCanonicalResponse(schedule: DeliverySchedule?): Boolean =
        applyCanonicalDeliverySchedule(schedule, onDeliveryScheduleApplied)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UnifiedJobsScreen(
    spec: UnifiedJobsSpec,
    jobRepository: JobRepository,
    deliverySchedule: DeliverySchedule,
    onDeliveryScheduleApplied: (DeliverySchedule) -> Unit,
    /** The store's live schedule, read when an edit runs (outside composition). */
    currentDeliverySchedule: () -> DeliverySchedule = { deliverySchedule },
    basePath: String,
    tabletId: String,
    isDebugBuild: Boolean,
    pinnedFolderNames: List<String> = emptyList(),
    onTogglePin: (folderName: String, isCurrentlyPinned: Boolean) -> Unit = { _, _ -> },
    onJobClick: (UnifiedJobUiModel) -> Unit,
    onSearchClick: () -> Unit = {},
    onSettingsClick: () -> Unit = {},
    active: Boolean = true,
    flexibleModeEnabled: Boolean = false,
    selectedFlexMode: com.kkc.sheettracker.navigation.WorkMode? = null,
    onFlexModeSelected: ((com.kkc.sheettracker.navigation.WorkMode) -> Unit)? = null
) {
    // The Jobs list is deliberately index-only. Board configuration is full admin metadata and
    // must not be opened until the operator enters an individual job/admin workflow.
    val serverGridCols = 3
    val orientation = LocalConfiguration.current.orientation
    val gridCols = if (orientation == Configuration.ORIENTATION_LANDSCAPE) serverGridCols
                   else minOf(serverGridCols, 3)
    val context = LocalContext.current
    val uiPrefs = remember { UiPreferencesStore(context) }
    var query by rememberSaveable(stateSaver = TextFieldValue.Saver) {
        mutableStateOf(TextFieldValue(""))
    }
    var boardView by rememberSaveable { mutableStateOf(uiPrefs.getBoardView(spec.modeName.lowercase())) }
    var boardThumbnails by rememberSaveable { mutableStateOf(uiPrefs.getBoardThumbnails(spec.modeName.lowercase())) }
    var showScheduleDialog by remember { mutableStateOf(false) }
    var showRestoreArchivedJobSheet by remember { mutableStateOf(false) }
    val initialLoadComplete = rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(600)
        initialLoadComplete.value = true
    }
    val adminMode by AdminModeController.enabled.collectAsState()
    LaunchedEffect(adminMode) {
        if (adminMode) {
            query = TextFieldValue("")
        }
    }

    val navBarDeco = LocalNavBarDecoration.current
    val listBottomPadding = appNavBottomPadding(if (navBarDeco.searchDecoration != null) 172.dp else 112.dp)
    val focusManager = LocalFocusManager.current
    val ownerId = "jobs_unified_${spec.modeName.lowercase()}"
    JobsSearchNavBar(
        navBarDeco = navBarDeco,
        ownerId = ownerId,
        active = active,
        query = query,
        onQueryChange = { query = it },
        onGo = { focusManager.clearFocus() },
    )

    val scanStatus by spec.scanStatus.collectAsState()
    val scanGeneration by spec.scanGeneration.collectAsState()
    val progressVersion by spec.progressVersion.collectAsState()
    
    val deliveryScheduleBinding = remember(deliverySchedule, onDeliveryScheduleApplied) {
        UnifiedJobsDeliveryScheduleBinding(deliverySchedule, onDeliveryScheduleApplied)
    }

    val badgeCache = remember(spec.modeName, scanGeneration) { mutableStateMapOf<String, Set<JobBadge>>() }
    var localJobEdits by remember { mutableStateOf<Map<String, LocalJobEdit>>(emptyMap()) }

    val cards = remember(spec.modeName, scanGeneration, progressVersion, localJobEdits, pinnedFolderNames) {
        val pinnedSet = pinnedFolderNames.toSet()
        spec.deriveJobCards().map { baseCard ->
            val card = baseCard.copy(isPinned = baseCard.folderName in pinnedSet)
            val edit = localJobEdits[card.folderName]
            if (edit != null) {
                val newBoardSection = edit.boardSection ?: card.boardSection
                val newIsPending = newBoardSection == 1
                val newBadges = card.badges.toMutableSet()
                if (newIsPending) newBadges.add(JobBadge.PENDING_DELIVERY) else newBadges.remove(JobBadge.PENDING_DELIVERY)
                card.copy(
                    labels = edit.labels ?: card.labels,
                    boardSection = newBoardSection,
                    isPending = newIsPending,
                    badges = newBadges
                )
            } else {
                card
            }
        }
    }
    val filteredCards = remember(cards, query.text) {
        val queryStr = query.text
        if (queryStr.isBlank()) cards
        else cards.filter { card ->
            card.jobNumber.contains(queryStr, ignoreCase = true) ||
                card.jobName.contains(queryStr, ignoreCase = true) ||
                card.folderName.contains(queryStr, ignoreCase = true)
        }
    }

    val pinnedCards = remember(pinnedFolderNames, filteredCards) {
        pinnedFolderNames.mapNotNull { folder -> filteredCards.find { it.folderName == folder } }
    }
    val activeCards = remember(filteredCards) { filteredCards.filter { it.boardSection == 0 } }
    val pendingCards = remember(filteredCards) { filteredCards.filter { it.boardSection == 1 } }
    val activeCardsByFolder = remember(activeCards) { activeCards.associateBy { it.folderName } }
    // Grid cards reserve room for the job with the most Specialty stations so all cards match height.
    val gridStationRows = remember(cards) {
        cards.maxOfOrNull { (it.progressStyle as? ProgressStyle.Specialty)?.stationProgress?.size ?: 0 } ?: 0
    }

    // Built from the unfiltered Active set so search filtering and Pending<->Active edits never
    // leave it stale; rendering skips names missing from activeCardsByFolder.
    val allActiveFolderNames = remember(cards) { cards.filter { it.boardSection == 0 }.map { it.folderName } }
    val activeOrder = remember(spec.modeName, scanGeneration, allActiveFolderNames) {
        mutableStateListOf(*allActiveFolderNames.toTypedArray())
    }
    val listState = rememberLazyListState()
    val lowEndMode = LocalLowEndMode.current

    // Pin flight: grid card bounds (root coords) are recorded so pinning can fly a copy from the
    // card's schedule spot up into the pinned row. Plain map, not state — read only on tap.
    val gridCardBounds = remember { HashMap<String, Rect>() }
    var pinFlight by remember { mutableStateOf<PinFlight?>(null) }
    var overlayOrigin by remember { mutableStateOf(Offset.Zero) }
    val trackGridCardBounds: Modifier.(String) -> Modifier = { folderName ->
        if (lowEndMode.animationsDisabled) this
        else this.onGloballyPositioned { gridCardBounds[folderName] = it.boundsInRoot() }
    }
    val onGridPinToggle: (UnifiedJobUiModel) -> Unit = { card ->
        if (!lowEndMode.animationsDisabled && !card.isPinned) {
            gridCardBounds[card.folderName]?.let { pinFlight = PinFlight(card.folderName, from = it) }
        }
        onTogglePin(card.folderName, card.isPinned)
    }
    // Pinned slot never laid out (e.g. scrolled off-screen): drop the flight so the copy isn't stuck hidden.
    LaunchedEffect(pinFlight?.folderName) {
        if (pinFlight == null) return@LaunchedEffect
        delay(500)
        if (pinFlight?.to == null) pinFlight = null
    }

    // "Jump to job" from a tapped delivery — scroll the list to the matching card and highlight
    // it. Index map mirrors the LazyColumn's exact item emission order below (pinned header +
    // pinned cards + divider, then activeOrder, then pending header + pending cards).
    var pendingScrollTarget by remember { mutableStateOf<String?>(null) }
    var highlightedFolderName by remember { mutableStateOf<String?>(null) }
    val lazyIndexByFolderName = remember(pinnedCards, activeOrder.toList(), activeCardsByFolder, pendingCards) {
        val map = mutableMapOf<String, Int>()
        var idx = 2 // "header_job_count" + "header_deliveries_widget" lead every list-view LazyColumn
        if (pinnedCards.isNotEmpty()) {
            idx += 1 // pinned_header
            pinnedCards.forEach { card -> map.putIfAbsent(card.folderName, idx); idx += 1 }
            idx += 1 // pinned_divider
        }
        activeOrder.filter { it in activeCardsByFolder }.forEach { folderName -> map.putIfAbsent(folderName, idx); idx += 1 }
        if (pendingCards.isNotEmpty()) {
            idx += 1 // pending_header
            pendingCards.forEach { card -> map.putIfAbsent(card.folderName, idx); idx += 1 }
        }
        map
    }
    LaunchedEffect(pendingScrollTarget, filteredCards) {
        val target = pendingScrollTarget ?: return@LaunchedEffect
        val idx = lazyIndexByFolderName[target]
        if (idx != null) {
            if (lowEndMode.animationsDisabled) {
                listState.scrollToItem(idx)
            } else {
                listState.animateScrollToItem(idx)
            }
            highlightedFolderName = target
            pendingScrollTarget = null
        } else {
            pendingScrollTarget = null // not found (stale/deleted job) - give up cleanly
        }
    }
    // Separate effect keyed only on the highlight itself — NOT on filteredCards. Keying the
    // clear-timer on the list too meant any unrelated background refresh mid-highlight (badge
    // load, scan tick) cancelled this coroutine before delay() completed, permanently orphaning
    // highlightedFolderName since pendingScrollTarget was already null by then.
    LaunchedEffect(highlightedFolderName) {
        val target = highlightedFolderName ?: return@LaunchedEffect
        delay(3000)
        if (highlightedFolderName == target) highlightedFolderName = null
    }

    val saveScope = rememberCoroutineScope()
    val requestStore = remember(basePath) { ProductionOrderRequestStore(File(basePath)) }
    val deliveryScheduleRequestStore = remember(basePath) { DeliveryScheduleRequestStore(File(basePath)) }
    val adminSyncConfig = remember { AdminSyncConfig.create(context) }
    val adminSyncServerUrl by produceState<String?>(initialValue = null, adminSyncConfig) {
        value = adminSyncConfig.getServerUrl()
    }
    val adminSyncClient = remember(adminSyncServerUrl) { adminSyncServerUrl?.let { AdminSyncClient(it) } }
    // The server URL is read from DataStore at EACH edit (lazyDeliveryRemote), not from composition
    // state: the first edit after entering the screen would otherwise find no client yet and be
    // queued although Hours Tracker is reachable.
    val deliveryEditor = remember(adminSyncConfig, deliveryScheduleRequestStore, tabletId) {
        DeliveryScheduleEditor(
            lazyDeliveryRemote { adminSyncConfig.getServerUrl()?.let { AdminSyncClient(it) } },
            deliveryScheduleRequestStore,
            tabletId,
            // While our request file waits for HT, edits join it instead of racing it online.
            hasPendingRequest = { deliveryScheduleRequestStore.readPending(tabletId) != null }
        )
    }
    // Drag gestures outlive recompositions, so edits must never close over this composition's
    // schedule/editor/binding: read the latest through updated state, and serialize edits so each
    // one is built from the schedule (plus our own pending request) left by the previous one.
    val latestCurrentDeliverySchedule by rememberUpdatedState(currentDeliverySchedule)
    val latestDeliveryEditor by rememberUpdatedState(deliveryEditor)
    val latestDeliveryBinding by rememberUpdatedState(deliveryScheduleBinding)
    val latestDeliveryRequestStore by rememberUpdatedState(deliveryScheduleRequestStore)
    val latestTabletId by rememberUpdatedState(tabletId)
    var deliveryNotices by remember { mutableStateOf(emptyList<String>()) }
    var deliveryPendingRequest by remember { mutableStateOf<DeliveryScheduleEditRequest?>(null) }
    // The request file can vanish (HT applied it) a moment before the live schedule shows the result;
    // keep overlaying it until the schedule changes or DELIVERY_OVERLAY_HOLD_MILLIS passes.
    var deliveryHeldRequest by remember { mutableStateOf<HeldDeliveryRequest?>(null) }
    // False until the first read of this dialog session finished, so "Pending" markers are never
    // drawn from the previous session's value (or missed for a frame).
    var deliveryPendingLoaded by remember { mutableStateOf(false) }
    fun updateDeliveryPending(new: DeliveryScheduleEditRequest?) {
        deliveryHeldRequest = nextHeldDeliveryRequest(
            previous = deliveryPendingRequest,
            new = new,
            held = deliveryHeldRequest,
            schedule = latestDeliveryBinding.dialogSchedule
        )
        deliveryPendingRequest = new
    }
    // HT polls request files every 15 s and deletes them once applied; re-read ours on the same
    // cadence while the dialog is open so "Pending" clears when the edit lands.
    LaunchedEffect(showScheduleDialog, deliveryScheduleBinding.dialogSchedule) {
        while (showScheduleDialog) {
            val read = try {
                withContext(Dispatchers.IO) { deliveryScheduleRequestStore.readPending(tabletId) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                null
            }
            if (!deliveryPendingLoaded) {
                // First read of this dialog session: nothing from an earlier session (or an edit that
                // finished after it was dismissed) may seed a hold.
                deliveryPendingRequest = null
                deliveryHeldRequest = null
            }
            updateDeliveryPending(read)
            deliveryPendingLoaded = true
            delay(15_000)
        }
    }
    LaunchedEffect(deliveryHeldRequest, deliveryScheduleBinding.dialogSchedule) {
        val held = deliveryHeldRequest
        if (held != null) {
            if (held.baseSchedule == deliveryScheduleBinding.dialogSchedule) {
                delay((held.expiresAtMillis - deliveryOverlayClockMillis()).coerceAtLeast(0L))
            }
            deliveryHeldRequest = null
        }
    }
    val deliveryDialogSchedule = remember(deliveryScheduleBinding.dialogSchedule, deliveryPendingRequest, deliveryHeldRequest) {
        overlayPendingDeliveryRequest(
            deliveryScheduleBinding.dialogSchedule,
            effectiveDeliveryOverlayRequest(deliveryPendingRequest, deliveryHeldRequest, deliveryScheduleBinding.dialogSchedule)
        )
    }
    val deliveryInFlightEdits by deliveryEditRunner.inFlight.collectAsState()
    // Bumped after a refused/noticed edit so the dialog reverts its optimistic local change.
    var deliveryEditRevision by remember { mutableIntStateOf(0) }
    // Runs in a process-lifetime scope (see deliveryEditRunner): leaving the Jobs route must not
    // cancel an offline edit before it is queued. The schedule is read from the store inside the
    // runner's lock, so a queued edit sees the canonical result of the one before it. State writes
    // after this screen is gone land in forgotten remembered state and are harmless.
    fun runDeliveryEdit(edit: suspend (DeliveryScheduleEditor, DeliverySchedule) -> DeliveryEditOutcome) {
        // Capture the displayed request for this gesture. It remains available if the dialog is
        // dismissed before the serialized edit runs, but the runner checks canonical state/expiry.
        // A request can disappear before the next poll has promoted it to a hold.
        val editHeldRequest = deliveryHeldRequest ?: deliveryPendingRequest?.let {
            HeldDeliveryRequest(it, latestDeliveryBinding.dialogSchedule)
        }
        deliveryEditRunner.run(
            editor = { latestDeliveryEditor },
            currentSchedule = { deliveryScheduleForJobsScreen(latestCurrentDeliverySchedule()) },
            readPending = { latestDeliveryRequestStore.readPending(latestTabletId) },
            onApplied = { latestDeliveryBinding.applyCanonicalResponse(it) },
            onResult = { result ->
                if (result.notices.isNotEmpty()) deliveryNotices = deliveryNotices + result.notices
                updateDeliveryPending(result.pending)
                // The runner holds a revert back until the last queued edit finished, so a refused
                // edit can't wipe the optimistic state of one still waiting behind it.
                if (result.revert) deliveryEditRevision += 1
            },
            heldRequest = { editHeldRequest },
            edit = edit
        )
    }
    val deliveryPickerJobs = remember(filteredCards) {
        filteredCards.map {
            DeliverySchedulePickerJob(
                folderName = it.folderName,
                jobNumber = it.jobNumber,
                description = it.jobName
            )
        }
    }
    val reorderState = rememberReorderableLazyListState(listState) { from, to ->
        moveActiveByKey(activeOrder, from.key, to.key)
    }
    val boardReorderOn = boardReorderEnabled(adminMode, query.text)
    val cardGridState = rememberLazyGridState()
    val cardGridReorderState = rememberReorderableLazyGridState(cardGridState) { from, to ->
        moveActiveByKey(activeOrder, from.key, to.key)
    }
    val thumbGridState = rememberLazyGridState()
    val thumbGridReorderState = rememberReorderableLazyGridState(thumbGridState) { from, to ->
        moveActiveByKey(activeOrder, from.key, to.key)
    }
    val saveActiveOrder = {
        val newOrder = mergeActiveReorder(
            original = cards.map { com.kkc.sheettracker.data.models.Job(folderName = it.folderName, jobNumber = it.jobNumber, jobName = it.jobName, boardSection = it.boardSection) },
            reorderedActiveFolderNames = activeOrder,
            boardSectionOf = { it.boardSection },
            folderNameOf = { it.folderName }
        )
        saveScope.launch {
            withContext(Dispatchers.IO) { requestStore.writeRequest(newOrder, tabletId) }
        }
    }

    var editingLabelsFor by remember { mutableStateOf<UnifiedJobUiModel?>(null) }
    var allLabels by remember { mutableStateOf<List<JobLabel>>(emptyList()) }
    LaunchedEffect(active, basePath, scanGeneration) {
        if (!shouldLoadUnifiedJobsLabels(active)) return@LaunchedEffect
        allLabels = withContext(Dispatchers.IO) {
            runCatching {
                UnifiedMetadataEngineRegistry.getOrCreate(File(basePath), isDebugBuild).listAllLabels()
            }.getOrDefault(emptyList())
        }
    }

    LaunchedEffect(active) {
        if (!shouldRunUnifiedJobsBackgroundWork(active)) return@LaunchedEffect
        if (lowEndMode.lazyLoadingActive) delay(500)
        spec.refresh(RefreshReason.APP_FOREGROUND, force = false)
    }

    AppContentScaffold(
        topBar = {
            KKCTopAppBar(
                title = {
                    KKCBrandedTitle()
                },
                actions = {
                    if (restoreActionVisible(adminEnabled = adminMode)) {
                        TextButton(onClick = { showRestoreArchivedJobSheet = true }) {
                            Text("Restore")
                        }
                    }
                    if (flexibleModeEnabled && selectedFlexMode != null && onFlexModeSelected != null) {
                        com.kkc.sheettracker.ui.components.ModeSwitcherRow(
                            modes = com.kkc.sheettracker.navigation.WorkMode.entries,
                            selected = selectedFlexMode,
                            onSelect = onFlexModeSelected
                        )
                    }
                    // Cycles List -> Grid (job cards) -> Thumbnails (delivery sheets) -> List.
                    // The icon shows the view the next tap switches to.
                    IconButton(
                        onClick = {
                            val screenKey = spec.modeName.lowercase()
                            when {
                                !boardView -> { boardView = true; boardThumbnails = false }
                                !boardThumbnails -> boardThumbnails = true
                                else -> { boardView = false; boardThumbnails = false }
                            }
                            uiPrefs.setBoardView(screenKey, boardView)
                            uiPrefs.setBoardThumbnails(screenKey, boardThumbnails)
                        }
                    ) {
                        Icon(
                            imageVector = when {
                                !boardView -> Icons.Default.GridView
                                !boardThumbnails -> Icons.Default.PhotoLibrary
                                else -> Icons.AutoMirrored.Filled.ViewList
                            },
                            contentDescription = when {
                                !boardView -> "Grid View"
                                !boardThumbnails -> "Thumbnail View"
                                else -> "List View"
                            }
                        )
                    }
                    TopBarClock()
                }
            )
        }
    ) { padding ->
        Box(modifier = Modifier.padding(padding)) {
            AnimatedContent(
                targetState = boardView to (boardView && boardThumbnails),
                transitionSpec = {
                    if (lowEndMode.animationsDisabled) {
                        fadeIn(snap()) togetherWith fadeOut(snap())
                    } else {
                        slideInHorizontally { it } togetherWith slideOutHorizontally { -it }
                    }
                },
                label = "sort_anim"
            ) { (isBoardView, isThumbnailBoard) ->
                when {
                    scanStatus == ScanStatus.LOADING && cards.isEmpty() -> {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator()
                        }
                    }
                    filteredCards.isEmpty() -> {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(start = 16.dp, top = 12.dp, end = 16.dp, bottom = listBottomPadding),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            item(key = "header_job_count") {
                                Text(
                                    text = if (query.text.isBlank()) {
                                        "${filteredCards.size} jobs"
                                    } else {
                                        "Showing ${filteredCards.size} of ${cards.size} jobs"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                                )
                            }
                            item(key = "header_deliveries_widget") {
                                DeliveryScheduleBanner(
                                    schedule = deliveryScheduleBinding.bannerSchedule,
                                    isAdminMode = adminMode,
                                    onEditRequested = { showScheduleDialog = true },
                                    showWhenEmpty = adminMode,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 2.dp),
                                    onJobSelected = { folderName ->
                                        query = TextFieldValue("")
                                        boardView = false
                                        pendingScrollTarget = folderName
                                    }
                                )
                            }

                            item(key = "empty_msg") {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 40.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("No jobs found")
                                }
                            }
                        }
                    }
                    isThumbnailBoard -> {
                        JobBoardGrid(
                            items = activeOrder.mapNotNull { activeCardsByFolder[it] }
                                .map { JobBoardItem(it.folderName, it.jobNumber, it.jobName, it.labels) },
                            gridState = thumbGridState,
                            reorderState = if (adminMode) thumbGridReorderState else null,
                            showDragHandle = boardReorderOn,
                            onDragStopped = { saveActiveOrder() },
                            pendingItems = pendingCards.map { JobBoardItem(it.folderName, it.jobNumber, it.jobName, it.labels) },
                            jobRepository = jobRepository,
                            onItemClick = { boardItem ->
                                filteredCards.find { it.folderName == boardItem.folderName }
                                    ?.let { onJobClick(it) }
                            },
                            modifier = Modifier.fillMaxSize(),
                            columns = gridCols,
                            scanGeneration = scanGeneration,
                            header = {
                                item(key = "header_job_count", span = { GridItemSpan(maxLineSpan) }) {
                                    Text(
                                        text = if (query.text.isBlank()) {
                                            "${filteredCards.size} jobs"
                                        } else {
                                            "Showing ${filteredCards.size} of ${cards.size} jobs"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                                    )
                                }
                                item(key = "header_deliveries_widget", span = { GridItemSpan(maxLineSpan) }) {
                                    DeliveryScheduleBanner(
                                        schedule = deliveryScheduleBinding.bannerSchedule,
                                        isAdminMode = adminMode,
                                        onEditRequested = { showScheduleDialog = true },
                                        showWhenEmpty = adminMode,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 2.dp),
                                        onJobSelected = { folderName ->
                                            query = TextFieldValue("")
                                            boardView = false
                                            pendingScrollTarget = folderName
                                        }
                                    )
                                }
                            }
                        )
                    }
                    isBoardView -> {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(gridCols),
                            state = cardGridState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(start = 12.dp, top = 12.dp, end = 12.dp, bottom = listBottomPadding),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            item(key = "header_job_count", span = { GridItemSpan(maxLineSpan) }) {
                                Text(
                                    text = if (query.text.isBlank()) {
                                        "${filteredCards.size} jobs"
                                    } else {
                                        "Showing ${filteredCards.size} of ${cards.size} jobs"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                                )
                            }
                            item(key = "header_deliveries_widget", span = { GridItemSpan(maxLineSpan) }) {
                                DeliveryScheduleBanner(
                                    schedule = deliveryScheduleBinding.bannerSchedule,
                                    isAdminMode = adminMode,
                                    onEditRequested = { showScheduleDialog = true },
                                    showWhenEmpty = adminMode,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 2.dp),
                                    onJobSelected = { folderName ->
                                        query = TextFieldValue("")
                                        boardView = false
                                        pendingScrollTarget = folderName
                                    }
                                )
                            }

                            // Pinned jobs: standard full-width copies above the grid; the originals keep their schedule spot.
                            if (pinnedCards.isNotEmpty()) {
                                item(key = "pinned_header", span = { GridItemSpan(maxLineSpan) }) {
                                    Text(
                                        "Pinned",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = gridItemMotion(enabled = !lowEndMode.animationsDisabled)
                                            .padding(horizontal = 4.dp, vertical = 4.dp)
                                    )
                                }
                                itemsIndexed(
                                    pinnedCards,
                                    key = { _, card -> "pinned_${card.folderName}" },
                                    span = { _, _ -> GridItemSpan(maxLineSpan) }
                                ) { _, card ->
                                    val loadedBadges = badgeCache[card.folderName]
                                    LaunchedEffect(card.folderName, scanGeneration, active) {
                                        if (!shouldRunUnifiedJobsBackgroundWork(active)) return@LaunchedEffect
                                        if (!badgeCache.containsKey(card.folderName)) {
                                            badgeCache[card.folderName] = spec.resolveBadges(card.folderName)
                                        }
                                    }
                                    UnifiedJobCard(
                                        modifier = gridItemMotion(enabled = !lowEndMode.animationsDisabled)
                                            .onGloballyPositioned { coords ->
                                                val f = pinFlight
                                                if (f != null && f.folderName == card.folderName && f.to == null) {
                                                    pinFlight = f.copy(to = coords.boundsInRoot())
                                                }
                                            }
                                            // Hidden while the flying copy is still on its way here.
                                            .graphicsLayer { alpha = if (pinFlight?.folderName == card.folderName) 0f else 1f },
                                        model = card.copy(
                                            badges = card.badges + (loadedBadges ?: emptySet<JobBadge>()),
                                            onCardClick = { onJobClick(card) }
                                        ),
                                        adminMode = adminMode,
                                        onTogglePin = { onTogglePin(card.folderName, true) },
                                        onEditLabels = { editingLabelsFor = card },
                                        // Full-width pinned row in grid view: same lifted depth as the grid cards below.
                                        lifted = true,
                                        showDragHandle = false
                                    )
                                }
                                item(key = "pinned_divider", span = { GridItemSpan(maxLineSpan) }) {
                                    HorizontalDivider(
                                        modifier = gridItemMotion(enabled = !lowEndMode.animationsDisabled)
                                            .padding(vertical = 4.dp)
                                    )
                                }
                            }

                            itemsIndexed(activeOrder, key = { _, folderName -> folderName }) { _, activeFolderName ->
                                val card = activeCardsByFolder[activeFolderName]
                                if (card != null) {
                                    val loadedBadges = badgeCache[card.folderName]
                                    LaunchedEffect(card.folderName, scanGeneration, active) {
                                        if (!shouldRunUnifiedJobsBackgroundWork(active)) return@LaunchedEffect
                                        if (!badgeCache.containsKey(card.folderName)) {
                                            badgeCache[card.folderName] = spec.resolveBadges(card.folderName)
                                        }
                                    }
                                    ReorderableItem(
                                        cardGridReorderState,
                                        key = activeFolderName,
                                        animateItemModifier = gridItemMotion(enabled = !lowEndMode.animationsDisabled)
                                    ) {
                                        UnifiedJobCard(
                                            modifier = Modifier.trackGridCardBounds(card.folderName),
                                            model = card.copy(
                                                badges = card.badges + (loadedBadges ?: emptySet<JobBadge>()),
                                                onCardClick = { onJobClick(card) }
                                            ),
                                            adminMode = adminMode,
                                            onTogglePin = { onGridPinToggle(card) },
                                            onEditLabels = { editingLabelsFor = card },
                                            dragModifier = if (boardReorderOn) Modifier.draggableHandle(onDragStopped = { saveActiveOrder() }) else Modifier,
                                            showDragHandle = boardReorderOn,
                                            gridLayout = true,
                                            reservedStationRows = gridStationRows
                                        )
                                    }
                                }
                            }

                            if (pendingCards.isNotEmpty()) {
                                item(key = "pending_header", span = { GridItemSpan(maxLineSpan) }) {
                                    Box(modifier = gridItemMotion(enabled = !lowEndMode.animationsDisabled)) {
                                        SectionHeader("Pending Delivery")
                                    }
                                }
                                itemsIndexed(pendingCards, key = { _, card -> card.folderName }) { index, card ->
                                    val loadedBadges = badgeCache[card.folderName]
                                    LaunchedEffect(card.folderName, scanGeneration, active) {
                                        if (!shouldRunUnifiedJobsBackgroundWork(active)) return@LaunchedEffect
                                        if (!badgeCache.containsKey(card.folderName)) {
                                            badgeCache[card.folderName] = spec.resolveBadges(card.folderName)
                                        }
                                    }
                                    UnifiedJobCard(
                                        modifier = gridItemMotion(enabled = !lowEndMode.animationsDisabled).trackGridCardBounds(card.folderName),
                                        model = card.copy(
                                            badges = card.badges + (loadedBadges ?: emptySet<JobBadge>()),
                                            onCardClick = { onJobClick(card) }
                                        ),
                                        adminMode = adminMode,
                                        onTogglePin = { onGridPinToggle(card) },
                                        onEditLabels = { editingLabelsFor = card },
                                        showDragHandle = false,
                                        gridLayout = true,
                                        reservedStationRows = gridStationRows
                                    )
                                }
                            }
                        }
                    }
                    else -> {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            state = listState,
                            contentPadding = PaddingValues(start = 16.dp, top = 12.dp, end = 16.dp, bottom = listBottomPadding),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            item(key = "header_job_count") {
                                Text(
                                    text = if (query.text.isBlank()) {
                                        "${filteredCards.size} jobs"
                                    } else {
                                        "Showing ${filteredCards.size} of ${cards.size} jobs"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                                )
                            }
                            item(key = "header_deliveries_widget") {
                                DeliveryScheduleBanner(
                                    schedule = deliveryScheduleBinding.bannerSchedule,
                                    isAdminMode = adminMode,
                                    onEditRequested = { showScheduleDialog = true },
                                    showWhenEmpty = adminMode,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 2.dp),
                                    onJobSelected = { folderName ->
                                        query = TextFieldValue("")
                                        boardView = false
                                        pendingScrollTarget = folderName
                                    }
                                )
                            }

                            if (pinnedCards.isNotEmpty()) {
                                item(key = "pinned_header") {
                                    Text(
                                        "Pinned",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
                                    )
                                }
                                itemsIndexed(pinnedCards, key = { _, card -> "pinned_${card.folderName}" }) { index, card ->
                                    val loadedBadges = badgeCache[card.folderName]
                                    LaunchedEffect(card.folderName, scanGeneration, active) {
                                        if (!shouldRunUnifiedJobsBackgroundWork(active)) return@LaunchedEffect
                                        if (!badgeCache.containsKey(card.folderName)) {
                                            badgeCache[card.folderName] = spec.resolveBadges(card.folderName)
                                        }
                                    }
                                    UnifiedJobCard(
                                        modifier = Modifier.animateEntrance(index, initialLoadComplete.value)
                                            .deliveryJobHighlight(active = highlightedFolderName == card.folderName),
                                        model = card.copy(
                                            badges = card.badges + (loadedBadges ?: emptySet<JobBadge>()),
                                            onCardClick = { onJobClick(card) }
                                        ),
                                        adminMode = adminMode,
                                        onTogglePin = { onTogglePin(card.folderName, true) },
                                        onEditLabels = { editingLabelsFor = if (editingLabelsFor?.folderName == card.folderName) null else card }
                                    )
                                }
                                item(key = "pinned_divider") {
                                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                                }
                            }
                            itemsIndexed(activeOrder, key = { _, folderName -> folderName }) { index, activeFolderName ->
                                val card = activeCardsByFolder[activeFolderName]
                                if (card != null) {
                                    val loadedBadges = badgeCache[card.folderName]
                                    LaunchedEffect(card.folderName, scanGeneration, active) {
                                        if (!shouldRunUnifiedJobsBackgroundWork(active)) return@LaunchedEffect
                                        if (!badgeCache.containsKey(card.folderName)) {
                                            badgeCache[card.folderName] = spec.resolveBadges(card.folderName)
                                        }
                                    }
                                    ReorderableItem(reorderState, key = activeFolderName) {
                                        UnifiedJobCard(
                                            modifier = Modifier.animateEntrance(index, initialLoadComplete.value)
                                                .deliveryJobHighlight(active = highlightedFolderName == card.folderName),
                                            model = card.copy(
                                                badges = card.badges + (loadedBadges ?: emptySet<JobBadge>()),
                                                onCardClick = { onJobClick(card) }
                                            ),
                                            adminMode = adminMode,
                                            onTogglePin = { onTogglePin(card.folderName, card.isPinned) },
                                            onEditLabels = { editingLabelsFor = if (editingLabelsFor?.folderName == card.folderName) null else card },
                                            dragModifier = if (adminMode) Modifier.draggableHandle(onDragStopped = { saveActiveOrder() }) else Modifier
                                        )
                                    }
                                }
                            }

                            if (pendingCards.isNotEmpty()) {
                                item(key = "pending_header") {
                                    SectionHeader("Pending Delivery")
                                }
                                itemsIndexed(pendingCards, key = { _, card -> "pending_${card.folderName}" }) { index, card ->
                                    val loadedBadges = badgeCache[card.folderName]
                                    LaunchedEffect(card.folderName, scanGeneration, active) {
                                        if (!shouldRunUnifiedJobsBackgroundWork(active)) return@LaunchedEffect
                                        if (!badgeCache.containsKey(card.folderName)) {
                                            badgeCache[card.folderName] = spec.resolveBadges(card.folderName)
                                        }
                                    }
                                    UnifiedJobCard(
                                        modifier = Modifier.animateEntrance(index, initialLoadComplete.value)
                                            .deliveryJobHighlight(active = highlightedFolderName == card.folderName),
                                        model = card.copy(
                                            badges = card.badges + (loadedBadges ?: emptySet<JobBadge>()),
                                            onCardClick = { onJobClick(card) }
                                        ),
                                        adminMode = adminMode,
                                        onTogglePin = { onTogglePin(card.folderName, card.isPinned) },
                                        onEditLabels = { editingLabelsFor = if (editingLabelsFor?.folderName == card.folderName) null else card }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Pin "copy and fly" overlay: drawn above the grid in the same coordinate space.
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .onGloballyPositioned { overlayOrigin = it.positionInRoot() }
            ) {
                val flight = pinFlight
                val flightTarget = flight?.to
                val flightCard = flight?.let { f -> cards.find { it.folderName == f.folderName } }
                if (flight != null && flightTarget != null && flightCard != null) {
                    PinFlightOverlay(
                        flight = flight,
                        target = flightTarget,
                        origin = overlayOrigin,
                        card = flightCard.copy(
                            badges = flightCard.badges + (badgeCache[flightCard.folderName] ?: emptySet())
                        ),
                        adminMode = adminMode,
                        reservedStationRows = gridStationRows,
                        onFinished = { pinFlight = null }
                    )
                }
            }
        }
    }

    if (showRestoreArchivedJobSheet) {
        RestoreArchivedJobSheet(
            adminEnabled = adminMode,
            tabletId = tabletId,
            clientFactory = { adminSyncConfig.getServerUrl()?.let(::ArchiveAdminClient) },
            onCompleted = {
                showRestoreArchivedJobSheet = false
                spec.refresh(RefreshReason.USER_REFRESH, force = true)
            },
            onDismiss = { showRestoreArchivedJobSheet = false },
        )
    }

    if (showScheduleDialog && deliveryPendingLoaded) {
        DeliveryScheduleDialog(
            schedule = deliveryDialogSchedule,
            onDismiss = {
                showScheduleDialog = false
                deliveryNotices = emptyList()
                // Don't let this session's request/hold seed the next open's markers.
                deliveryPendingRequest = null
                deliveryHeldRequest = null
                deliveryPendingLoaded = false
            },
            isAdminMode = adminMode,
            availableJobs = deliveryPickerJobs,
            onPlaceJob = { job, toSlot, fromSlot -> runDeliveryEdit { editor, current -> editor.placeJob(current, job, toSlot, fromSlot) } },
            onRemoveJob = { job, fromSlot -> runDeliveryEdit { editor, current -> editor.removeJob(current, job, fromSlot) } },
            onReplaceSlot = { slot, jobs -> runDeliveryEdit { editor, _ -> editor.replaceSlot(slot, jobs) } },
            onResetWeek = { runDeliveryEdit { editor, current -> editor.resetWeek(current) } },
            notices = deliveryNotices,
            onDismissNotices = { deliveryNotices = emptyList() },
            pendingSlotKeys = pendingDeliverySlotKeys(deliveryPendingRequest, deliveryScheduleBinding.dialogSchedule),
            inFlightEdits = deliveryInFlightEdits,
            revision = deliveryEditRevision
        )
    }

    val labelEditJob = editingLabelsFor
    DisposableEffect(navBarDeco) {
        onDispose { navBarDeco.extendedControls = null }
    }
    // Memoized so the fresh-lambda-every-recomposition pattern (which self-feeds an infinite
    // recomposition loop once published via SideEffect and read elsewhere) doesn't recur here --
    // same bug class already fixed for this screen's search decoration, extracted to JobsSearchNavBar.kt.
    val labelEditorControls: (@Composable androidx.compose.foundation.layout.RowScope.() -> Unit)? =
        remember(labelEditJob, allLabels) {
            if (labelEditJob != null) {
                val content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit = {
                    JobLabelEditorNavBarControls(
                    jobTitle = listOf(labelEditJob.jobNumber, labelEditJob.jobName)
                        .filter { it.isNotBlank() }.joinToString(" — ").ifBlank { labelEditJob.folderName },
                    allLabels = allLabels,
                    currentLabelIds = labelEditJob.labels.map { it.id }.toSet(),
                    isPendingDelivery = labelEditJob.boardSection == 1,
                    onToggleLabel = { label ->
                        val newIds = if (label.id in labelEditJob.labels.map { it.id }) {
                            labelEditJob.labels.filterNot { it.id == label.id }.map { it.id }
                        } else {
                            labelEditJob.labels.map { it.id } + label.id
                        }
                        val newLabels = allLabels.filter { it.id in newIds }
                        localJobEdits = localJobEdits + (labelEditJob.folderName to (localJobEdits[labelEditJob.folderName]?.copy(labels = newLabels) ?: LocalJobEdit(labels = newLabels)))
                        val updatedJob = labelEditJob.copy(labels = newLabels)
                        editingLabelsFor = updatedJob

                        saveScope.launch {
                            val applied = adminSyncClient?.applyJobBoardEdits(
                                listOf(JobBoardEdit(folderName = labelEditJob.folderName, labelIds = newIds)),
                                tabletId
                            ) ?: false
                            if (!applied) {
                                withContext(Dispatchers.IO) {
                                    JobBoardRequestStore(File(basePath)).queueLabelEdit(labelEditJob.folderName, newIds, tabletId)
                                }
                            }
                            spec.refresh(RefreshReason.USER_REFRESH, force = false)
                        }
                    },
                    onSetPendingDelivery = { pending ->
                        val newSection = if (pending) 1 else 0
                        localJobEdits = localJobEdits + (labelEditJob.folderName to (localJobEdits[labelEditJob.folderName]?.copy(boardSection = newSection) ?: LocalJobEdit(boardSection = newSection)))
                        val updatedJob = labelEditJob.copy(boardSection = newSection)
                        editingLabelsFor = updatedJob

                        saveScope.launch {
                            val applied = adminSyncClient?.applyJobBoardEdits(
                                listOf(JobBoardEdit(folderName = labelEditJob.folderName, boardSection = newSection)),
                                tabletId
                            ) ?: false
                            if (!applied) {
                                withContext(Dispatchers.IO) {
                                    JobBoardRequestStore(File(basePath)).queueBoardSectionEdit(
                                        folderName = labelEditJob.folderName,
                                        boardSection = newSection,
                                        tabletId = tabletId
                                    )
                                }
                            }
                            spec.refresh(RefreshReason.USER_REFRESH, force = false)
                        }
                    },
                    onDismiss = { editingLabelsFor = null }
                    )
                }
                content
            } else null
        }
    SideEffect { navBarDeco.extendedControls = labelEditorControls }
}

private data class LocalJobEdit(
    val labels: List<JobLabel>? = null,
    val boardSection: Int? = null
)

@Composable
fun SectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
    )
}

private data class PinFlight(
    val folderName: String,
    val from: Rect,
    val to: Rect? = null
)

/**
 * Flies a copy of a pinned job card from its grid spot to its pinned slot. The box interpolates
 * position and size, so the card grows to full width as it rises and its contents re-flow at every
 * frame; the grid layout crossfades into the standard (full-width) layout along the way.
 */
@Composable
private fun PinFlightOverlay(
    flight: PinFlight,
    target: Rect,
    origin: Offset,
    card: UnifiedJobUiModel,
    adminMode: Boolean,
    reservedStationRows: Int,
    onFinished: () -> Unit
) {
    val progress = remember(flight.folderName) { Animatable(0f) }
    LaunchedEffect(flight.folderName) {
        progress.animateTo(1f, animationSpec = tween(durationMillis = 1100, easing = FastOutSlowInEasing))
        onFinished()
    }
    val density = LocalDensity.current
    val p = progress.value
    val from = flight.from
    val left = lerp(from.left, target.left, p) - origin.x
    val top = lerp(from.top, target.top, p) - origin.y
    val width = with(density) { lerp(from.width, target.width, p).toDp() }
    val height = with(density) { lerp(from.height, target.height, p).toDp() }
    // Grid layout fades out over the first half, standard layout fades in over the middle.
    val gridAlpha = (1f - p / 0.5f).coerceIn(0f, 1f)
    val standardAlpha = ((p - 0.25f) / 0.5f).coerceIn(0f, 1f)
    Box(
        modifier = Modifier
            .offset { IntOffset(left.roundToInt(), top.roundToInt()) }
            .size(width, height)
            .graphicsLayer {
                // Slight lift mid-flight so it reads as a card being picked up.
                val lift = 1f + 0.04f * sin(p * PI.toFloat())
                scaleX = lift
                scaleY = lift
            }
            // One shadow for the flying card: the two cross-faded copies below draw none, so
            // their half-transparent shadows don't double up mid-flight.
            .kkcCardDepth(MaterialTheme.shapes.medium, lifted = true)
    ) {
        if (standardAlpha > 0f) {
            UnifiedJobCard(
                modifier = Modifier.fillMaxSize().graphicsLayer { alpha = standardAlpha },
                model = card,
                adminMode = adminMode,
                showDragHandle = false,
                lifted = true,
                showDepth = false
            )
        }
        if (gridAlpha > 0f) {
            UnifiedJobCard(
                modifier = Modifier.fillMaxSize().graphicsLayer { alpha = gridAlpha },
                model = card,
                adminMode = adminMode,
                showDragHandle = false,
                gridLayout = true,
                reservedStationRows = reservedStationRows,
                showDepth = false
            )
        }
    }
}
