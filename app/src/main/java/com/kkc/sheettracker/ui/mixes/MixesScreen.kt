package com.kkc.sheettracker.ui.mixes

import com.kkc.sheettracker.ui.components.AppContentScaffold
import com.kkc.sheettracker.ui.components.appNavBottomPadding
import com.kkc.sheettracker.ui.components.KKCSummaryLine
import android.content.Context
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.kkc.sheettracker.KKCApplication
import com.kkc.sheettracker.data.ProgressStore
import com.kkc.sheettracker.data.ScanCoordinator
import com.kkc.sheettracker.data.cnc.*
import com.kkc.sheettracker.data.mixfiles.*
import com.kkc.sheettracker.data.mixorder.MixOrderLearningStore
import com.kkc.sheettracker.data.mixorder.MixOrderMode
import com.kkc.sheettracker.data.mixorder.MixOrderWeights
import com.kkc.sheettracker.data.mixorder.PRIOR_WEIGHTS
import com.kkc.sheettracker.data.mixorder.buildMixOrderRecord
import com.kkc.sheettracker.data.mixorder.smartTag
import com.kkc.sheettracker.data.mixservice.*
import com.kkc.sheettracker.data.unified.UnifiedMetadataEngineRegistry
import com.kkc.sheettracker.data.models.SheetStatus
import com.kkc.sheettracker.ui.components.CountStatusChip
import com.kkc.sheettracker.ui.components.KKCPillAccent
import com.kkc.sheettracker.ui.components.KKCPillOption
import com.kkc.sheettracker.ui.components.KKCSlidingPillRow
import com.kkc.sheettracker.ui.components.KKCTopAppBar
import com.kkc.sheettracker.ui.components.PageStatusBar
import com.kkc.sheettracker.ui.components.StatusBorderedCard
import com.kkc.sheettracker.ui.components.rememberMixServiceStatus
import com.kkc.sheettracker.ui.settings.GroupCard
import com.kkc.sheettracker.ui.theme.LocalKKCStatusColors
import com.kkc.sheettracker.ui.viewer.XilogPreviewTarget
import com.kkc.sheettracker.ui.viewer.XilogProgramBrowser
import com.kkc.sheettracker.ui.viewer.XilogTopViewDialog
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File

internal enum class MixCardAction { RENAME, SPLIT, DELETE, REVISIONS, COMPARE }

/** One entry of the material header's overflow menu ("Move to…", move recovery). */
internal data class MaterialMenuAction(val label: String, val enabled: Boolean, val onClick: () -> Unit)

private data class PendingMove(val plan: MovePlan.Prepare, val material: String, val sourceRevision: String, val preview: TransferPreview)

@Composable
fun MixesScreen(scanCoordinator: ScanCoordinator, progressStore: ProgressStore, jobFolderName: String,
    initialMaterial: String?, onBack: () -> Unit, initialMachineId: String? = null) {
    val context = LocalContext.current
    val app = context.applicationContext as KKCApplication
    val scan by scanCoordinator.state.collectAsState()
    val progressVersion by progressStore.progressVersion.collectAsState()
    // Saved like other selection state; unknown or non-mix machines (restored or deep-linked) fall back to Red.
    var selectedMachineId by rememberSaveable(jobFolderName) { mutableStateOf(CncMachines.mixMachine(initialMachineId).id) }
    val machine = CncMachines.mixMachine(selectedMachineId)
    var browsePrograms by remember(jobFolderName) { mutableStateOf(false) }
    var xilogPreview by remember(jobFolderName) { mutableStateOf<XilogPreviewTarget?>(null) }
    val service = remember(machine) { MixServiceClient(machine) }
    val client = remember(machine) { MixFilesClient(machine) }
    // Every mix mutation re-reads this machine's /status and refuses a mismatched, read-only or FRZ-less target.
    val api: MixFilesApi = remember(client) { MachineGuardedMixFilesApi(machine, client, client::serviceStatus) }
    val scope = rememberCoroutineScope()
    val engine = remember(scan.snapshot.basePath) { UnifiedMetadataEngineRegistry.getOrCreate(File(scan.snapshot.basePath), com.kkc.sheettracker.BuildConfig.DEBUG) }
    val job by produceState<com.kkc.sheettracker.data.models.Job?>(null, engine, jobFolderName, scan.snapshot.generation) {
        value = withContext(Dispatchers.IO) { engine.getCncSnapshot(jobFolderName)?.job }
    }
    val materials = job?.materials.orEmpty()
    // Smart mix order: weights trained from every tablet's shared learning records; the prior until training lands.
    val baseDir = remember(scan.snapshot.basePath) { File(scan.snapshot.basePath) }
    val mixOrderStore = remember { MixOrderLearningStore(File(context.filesDir, "mix_order_learning/pending")) }
    var smartWeights by remember { mutableStateOf<MixOrderWeights>(PRIOR_WEIGHTS) }
    LaunchedEffect(baseDir) { smartWeights = withContext(Dispatchers.IO) { loadSmartWeights(mixOrderStore, baseDir) } }
    val machines = CncMachines.mixMachines
    // Both machines' catalogs are observed so each group shows the materials whose folder it holds.
    val storesByMachine = remember(materials.map { it.materialName }, jobFolderName) {
        machines.associate { m -> m.id to materials.associate { it.materialName to app.mixFilesStores.store(m, jobFolderName, it.materialName) } }
    }
    val stores = storesByMachine.getValue(machine.id)
    val statusStores = machines.map(app::statusStoreFor)
    ForegroundMixLeases(storesByMachine.values.flatMap { it.values }, statusStores)
    val machineStatuses = machines.zip(statusStores).associate { (m, store) -> m.id to store.status.collectAsState().value }
    val machineStatus = machineStatuses[machine.id] ?: MachineStatus.Unavailable
    val catalogStatesByMachine = machines.associate { m ->
        m.id to rememberMixCatalogStates(m.id, jobFolderName, storesByMachine.getValue(m.id).mapValues { it.value.state })
    }
    val catalogStates = catalogStatesByMachine.getValue(machine.id)
    val transferStore = app.materialTransfers
    // App-scoped: moves, mix saves and second-pass changes keep being watched after this screen closes.
    val operations = app.cncOperations
    val transfers by transferStore.records.collectAsState()
    val mixOperations by operations.mixOperations.records.collectAsState()
    var selectedMaterial by rememberSaveable(jobFolderName) { mutableStateOf(initialMaterial) }
    LaunchedEffect(materials) { selectedMaterial = selectAvailableMaterial(selectedMaterial, materials.map { it.materialName }) }
    val material = materials.firstOrNull { it.materialName == selectedMaterial }
    // Drafts, history, previews and in-flight saves belong to one machine/job/material session.
    val session = remember(machine.id, jobFolderName, selectedMaterial) {
        MixesSession(key = mixesSessionKey(machine, jobFolderName, selectedMaterial), punloadFixed = machine.forcesPUnloadRemoval, frzEnabled = machine.frzFrontendEnabled)
    }
    // Without a machine from navigation, settle once on the machine that holds the requested material.
    // Held by both: stay put; both tiles are visible and the operator picks one. Never retargets a dirty session.
    var ownerResolved by rememberSaveable(jobFolderName) { mutableStateOf(initialMachineId != null || initialMaterial == null) }
    val initialStates = machines.associate { it.id to catalogStatesByMachine.getValue(it.id)[initialMaterial] }
    LaunchedEffect(ownerResolved, initialStates) {
        if (ownerResolved) return@LaunchedEffect
        if (selectedMaterial != initialMaterial || session.dirty) { ownerResolved = true; return@LaunchedEffect }
        if (!materialOwnershipSettled(initialStates, machines)) return@LaunchedEffect
        (resolveMaterialOwnership(initialStates, machines = machines) as? MaterialOwnership.Single)?.let { selectedMachineId = it.machine.id }
        ownerResolved = true
    }
    // Outcomes this screen shows inline aren't repeated as app-level notices while it is open.
    DisposableEffect(operations, machine.id, jobFolderName, selectedMaterial) {
        val lease = selectedMaterial?.let { operations.viewing(machine.id, jobFolderName, it) }
        onDispose { lease?.close() }
    }
    var inventory by remember(machine.id, selectedMaterial) { mutableStateOf<List<String>>(emptyList()) }
    var statusRefresh by remember(machine) { mutableIntStateOf(0) }
    val serviceStatus = rememberMixServiceStatus(machine, client, statusRefresh)
    val editorFeatures = serviceStatus?.features ?: if (machine.identityOptional) emptySet() else null
    val revertSupported = "pgm-edits-revert" in editorFeatures.orEmpty()
    val secondPassAvailable = machineAccess(machine, serviceStatus).secondPass
    val revisionSupported = editorFeatures?.contains("pgm-edit-revisions") == true
    val previewSupported = revisionSupported && "pgm-edit-preview" in editorFeatures
    val revisionState = remember(session) { PgmRevisionState() }
    val pgmPreview = remember(session) { PgmPreviewState() }
    var showPgmPreview by remember(session) { mutableStateOf(false) }
    var revisionResume by remember(session) { mutableIntStateOf(0) }
    var manualRevisionRefresh by remember(session) { mutableIntStateOf(0) }
    var appliedRevisionRefresh by remember(session) { mutableIntStateOf(0) }
    fun refreshPgmRevisions() { pgmPreview.invalidate(); showPgmPreview = false; manualRevisionRefresh++ }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle, session) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) revisionResume++
            if (event == Lifecycle.Event.ON_STOP) {
                revisionState.unavailable("Refresh CNC revisions after reconnecting.")
                pgmPreview.markStale("Cached preview. Reconnect and refresh CNC revisions.")
            }
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    var pendingLeave by remember { mutableStateOf<(() -> Unit)?>(null) }
    var pendingLeaveText by remember { mutableStateOf("Mix and second-pass changes haven't been applied.") }
    var editRow by remember(session) { mutableStateOf<RowModel?>(null) }
    var editEntryId by remember(session) { mutableStateOf<Long?>(null) }
    var splitMode by remember(session) { mutableStateOf(false) }
    var splitIds by remember(session) { mutableStateOf<Set<Long>>(emptySet()) }
    var splitName by remember(session) { mutableStateOf(false) }
    var actionTarget by remember(session) { mutableStateOf<MixFileRow?>(null) }
    var cardDialog by remember(session) { mutableStateOf<MixCardAction?>(null) }
    var namingNew by remember(session) { mutableStateOf(false) }
    var revisionsKey by remember(session) { mutableStateOf<String?>(null) }
    var compareFiles by remember(session) { mutableStateOf(false) }
    var deleteRevision by remember(session) { mutableStateOf<MixFileRow?>(null) }
    var historyRow by remember(session) { mutableStateOf<List<String>>(emptyList()) }
    var historyPgm by remember(session) { mutableStateOf<String?>(null) }
    var mismatches by remember(session) { mutableStateOf<List<FrzMismatch>?>(null) }
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(session.rebaseMessage) { session.rebaseMessage?.let { snackbar.showSnackbar(it); session.acknowledgeRebase() } }
    fun latestCatalog() = stores[selectedMaterial]?.state?.value.catalogSnapshot() ?: session.gate.deferredCatalog ?: session.catalog
    fun leave(action: () -> Unit) {
        if (session.saving) return
        val abandonAndLeave = { if (session.abandonAll(latestCatalog())) action() }
        pendingLeaveText = "Mix and second-pass changes haven't been applied."
        if (session.dirty) pendingLeave = abandonAndLeave else abandonAndLeave()
    }
    fun leaveMix(action: () -> Unit) {
        if (session.applying) return
        val abandon = { if (session.discardMix(latestCatalog())) { splitMode = false; splitIds = emptySet(); action() } }
        pendingLeaveText = "Mix changes haven't been applied. Second-pass changes stay with this material."
        if (session.draft != null) pendingLeave = abandon else abandon()
    }
    // Saves in flight belong to the app watcher, so leaving Mixes never abandons them; the outcome shows app-wide.
    fun leaveScreen() {
        if (!session.saving) return leave(onBack)
        if (session.applying || session.draft == null) return onBack()
        pendingLeaveText = "Mix changes haven't been applied. Second-pass changes keep applying after you leave."
        pendingLeave = onBack
    }
    BackHandler { leaveScreen() }
    val latest = catalogStates[selectedMaterial].catalogSnapshot()
    LaunchedEffect(session, latest) { latest?.let(session::onCatalog) }
    fun historyPgms() = canonicalPgms(inventory + material?.let { sheetPages(it.metadata?.pages.orEmpty()).flatMap { page -> page.pgmFiles } }.orEmpty())
    suspend fun retryHistory(name: String) { session.reloadHistory(historyPgms()) { service.listPgmEdits(jobFolderName, name) } }
    // A change submitted earlier (possibly from a closed screen) that the app watcher is still confirming.
    val pendingOperation = mixOperations.firstOrNull { !it.terminal && it.machineId == machine.id && it.job == jobFolderName && it.material == selectedMaterial }
    val materialCatalogLive = catalogStates[selectedMaterial] is CatalogState.Live
    LaunchedEffect(session, material?.materialName, editorFeatures, secondPassAvailable, materialCatalogLive,
        revisionResume, manualRevisionRefresh, session.secondApplying, pendingOperation == null) {
        val name = material?.materialName ?: return@LaunchedEffect
        if (editorFeatures == null || !materialCatalogLive || session.secondApplying) return@LaunchedEffect
        try {
            val rows = service.listPgms(jobFolderName, name, withSha256 = revisionSupported)
            if (rows.isNotEmpty() || inventory.isEmpty()) inventory = rows.map { it.name }
            if (revisionSupported) {
                val explicit = manualRevisionRefresh != appliedRevisionRefresh
                val changed = revisionState.observe(rows, dirty = (session.secondPass?.changeCount ?: 0) > 0, explicit = explicit)
                if (changed) pgmPreview.markStale("PGM revisions changed. Review a fresh preview.")
                if (rows.isNotEmpty()) appliedRevisionRefresh = manualRevisionRefresh
            }
        }
        catch (cancelled: CancellationException) { throw cancelled }
        catch (_: Exception) { revisionState.unavailable("Can't read CNC revisions. Reconnect and refresh.") }
        retryHistory(name)
    }
    fun statusesOf(m: com.kkc.sheettracker.data.models.Material) = m.metadata?.pages.orEmpty().associate {
        it.pageNumber to progressStore.getSheetStatus(jobFolderName, m.pdfFilename, it.pageNumber, m.fileFingerprint)
    }
    @Suppress("UNUSED_VARIABLE") val version = progressVersion
    val statusByMaterial = materials.associate { it.materialName to statusesOf(it) }
    val materialInputs = machines.flatMap { owner -> materials.map { m ->
        val state = catalogStatesByMachine.getValue(owner.id)[m.materialName] ?: CatalogState.Loading
        val current = owner.id == machine.id && m == material
        val visible = if (current && session.catalog != null) state.withCatalog(session.catalog!!) else state
        MaterialMixesInput(owner, m, visible, statusByPage = statusByMaterial[m.materialName].orEmpty(),
            hasPgms = sheetPages(m.metadata?.pages.orEmpty()).isNotEmpty() || (current && inventory.isNotEmpty()))
    } }
    val selected = materialInputs.firstOrNull { it.material == material && it.machine.id == machine.id }
    val presentation = buildMixesUi(MixesUiInput(materialInputs, selectedMaterial, selectedMachineId = machine.id, serviceStatus = serviceStatus,
        machines = machines, machineStatuses = machineStatuses, job = jobFolderName, transfers = transfers,
        selectedTab = session.selectedTab, draft = session.draft,
        secondPassDraft = session.secondPass, draftFolderRevision = session.draftFolderRevision, conflict = session.conflict,
        applyResult = session.applyResult, savedInterrupted = session.savedInterrupted, applying = session.applying,
        secondPassApplying = session.secondApplying, machineStatus = machineStatus,
        smartTags = session.smart?.takeIf { it.mode == MixOrderMode.SMART }?.sheets?.associate { it.headPage to smartTag(it.features) }.orEmpty()))
    val ui = presentation.copy(secondPassApplyEnabled = presentation.secondPassApplyEnabled && session.secondHistoryConfirmed && !session.historyLoading &&
        (!revisionSupported || revisionState.canApply(session.secondPass)))
    val group = session.catalog?.let(::groupMixFiles)?.firstOrNull { it.key == ui.selectedTab }
    val catalogLive = materialCatalogLive && session.applyResult !is MixFilesResult.ServiceOutdated
    val access = ui.access
    // FRZ groups stay view-only on machines without FRZ support; the guarded api refuses them as well.
    // While this material is being moved, both copies stay read-only on the tablet; the services also reserve it.
    val activeMove = transfers.firstOrNull { it.blocksMaterial && it.job == jobFolderName && it.material == selectedMaterial }
    val catalogWritable = catalogLive && activeMove == null && pendingOperation == null && access?.mixFiles != false && (access?.frz != false || group?.isInterrupted != true)
    val secondWritable = catalogLive && activeMove == null && pendingOperation == null && access?.secondPass != false
    // Read ProgressStore at the action boundary, rather than a status map from the last composition.
    fun locks(): List<String> = material?.let { m -> physicalSheetPages(sheetPages(m.metadata?.pages.orEmpty())).filter {
        isLockedStatus(progressStore.getSheetStatus(jobFolderName, m.pdfFilename, it.pageNumber, m.fileFingerprint))
    }.flatMap { it.pgmFiles }.distinct() }.orEmpty()
    fun edit(change: (MixDraft) -> MixDraft) = session.edit(group, locks(), change)
    fun publish(result: MixFilesResult<MixFilesCatalog>?, name: String) {
        if (result is MixFilesResult.Ok) stores[name]?.publish(result.value)
        else if (result is MixFilesResult.Offline || (result is MixFilesResult.Rejected && result.error.code == "revision_conflict"))
            scope.launch {
                stores[name]?.refreshNow()
                if (session.draft == null) session.acknowledgeRefresh(stores[name]?.state?.value is CatalogState.Live)
            }
        if (result is MixFilesResult.Rejected && result.error.code == "frz_completion_mismatch") mismatches = result.error.mismatches
    }
    fun applyMix(resolutions: Map<String, String> = emptyMap()) {
        val name = selectedMaterial ?: return
        if (!ui.card.let { it?.applyEnabled == true } || session.applying || (pendingOperation != null && !session.saving)) return
        scope.launch {
            // Read before saveMix clears the draft and its suggestion.
            val smartContext = session.smart
            // The record closure runs in the app scope: hold the application context, never the Activity.
            val appContext = context.applicationContext
            val result = session.saveMix(::locks, seed = group) { draft ->
                val write = buildWrite(draft, group, draft.completedPgms.toList(), resolutions)
                operations.submitMixWrite(machine, jobFolderName, name, mixWriteLabel(write)) {
                    submitMixWithLearning(app.applicationScope, record = {
                        buildMixOrderRecord(draft, smartContext, true, draft.completedPgms, jobFolderName, name,
                            tabletDeviceId(appContext), com.kkc.sheettracker.BuildConfig.VERSION_NAME, System.currentTimeMillis())
                    }, write = { mixOrderStore.record(baseDir, it) }) { api.submitMixWrite(jobFolderName, name, write) }
                }
            }
            publish(result, name)
            if (result == null) session.mixSaveBlockedReason?.let { snackbar.showSnackbar(it) }
            if (result is MixFilesResult.Ok) {
                splitMode = false; splitIds = emptySet()
            }
        }
    }
    fun mutate(label: String, submit: suspend (String) -> MixFilesResult<MixFilesCatalog>) {
        val name = selectedMaterial ?: return
        if (session.applying || !catalogWritable) return
        scope.launch { publish(session.mutateCatalog { operations.submitMixWrite(machine, jobFolderName, name, label) { submit(name) } }, name) }
    }
    fun openRevisions(key: String, compare: Boolean = false) { revisionsKey = key; compareFiles = compare }
    val takenNames = session.catalog?.files.orEmpty().filter { it.kind != MixFileKind.REVISION }.map { it.file } + session.draft?.splitOff.orEmpty().map { it.file }
    val revisionGroups = session.catalog?.let(::groupMixFiles).orEmpty()
    val eligibleSplitIds = (ui.groups?.remaining.orEmpty() + ui.groups?.unmatched.orEmpty()).filter { it.canSplit }.flatMap { it.draftEntryIds }.toSet()
    val validSplitIds = splitIds.intersect(eligibleSplitIds)
    val conflictReason = "This mix changed on the CNC. Close the dialog to resolve the conflict."
    fun openPgmPreview(pgm: String) {
        val name = selectedMaterial ?: return
        val draft = session.secondPass ?: return
        val hash = revisionState.hashes.pgmValue(pgm) ?: return
        val request = previewRequest(draft, pgm, hash, "preview-${System.nanoTime()}")
        val row = request.files.single()
        val key = PgmPreviewKey(machine.id, jobFolderName, name, pgm, hash, draft.wanted.pgmValue(pgm)!!, row.restoreOriginal)
        historyPgm = null; showPgmPreview = true; pgmPreview.start(key)
        scope.launch {
            try {
                var operation = service.submitPgmPreview(jobFolderName, name, request.requestId,
                    PgmEditRow(row.name, row.secondPass, row.removePUnload, row.expectedSha256), row.restoreOriginal)
                while (!operation.isTerminal) { delay(500); operation = service.getOperation(operation.id) }
                if (operation.state != "completed") error(operation.error ?: "Preview ${operation.state}")
                val file = decodePgmPreview(operation.result).file
                check(file.name.equals(pgm, true) && file.originalSha256 == hash && file.requested.mode == row.secondPass &&
                    file.requested.removePUnload == row.removePUnload && file.requested.restoreOriginal == row.restoreOriginal) { "Preview doesn't match this draft. Refresh CNC revisions." }
                pgmPreview.complete(key, file)
            } catch (cancelled: CancellationException) { throw cancelled }
            catch (failure: Exception) { pgmPreview.fail(key, failure.message ?: "Unable to preview. Refresh CNC revisions.") }
        }
    }
    var pendingPunload by remember { mutableStateOf<Pair<MovePlan.AskPunload, String>?>(null) }
    var pendingMove by remember { mutableStateOf<PendingMove?>(null) }
    var preparingMove by remember { mutableStateOf<String?>(null) }
    // The drop's checks and preview take network round trips; until the review (or a refusal) appears, the nav
    // shows the material as on its way to the target so the drop doesn't look like it snapped back.
    var moveChecking by remember { mutableStateOf<MoveInFlight?>(null) }
    fun prepareMove(plan: MovePlan.Prepare, materialName: String) {
        val m = materials.firstOrNull { it.materialName == materialName } ?: return
        val catalog = (catalogStatesByMachine[plan.source.id]?.get(materialName) as? CatalogState.Live)?.catalog
        if (catalog == null) { scope.launch { snackbar.showSnackbar("Connect to ${plan.source.displayName} and refresh before moving.") }; return }
        if (preparingMove != null) return
        preparingMove = materialName
        moveChecking = MoveInFlight(materialName, plan.source.id, plan.destination.id)
        scope.launch {
            try {
                // The plan's notice is the review's first line; awaiting a snackbar here held the preview back until it timed out.
                // Read progress at the action boundary; the snapshot is a copy and nothing here writes a status.
                val input = MaterialMixesInput(plan.source, m, CatalogState.Live(catalog), statusByPage = statusesOf(m))
                val worklist = groupMixFiles(catalog).firstOrNull { it.mix != null && (materialName != selectedMaterial || it.key == ui.selectedTab) }?.mix?.file
                    ?: groupMixFiles(catalog).firstOrNull { it.mix != null }?.mix?.file
                val request = TransferPreviewRequest(plan.source, plan.destination, jobFolderName, materialName, catalog.folderRevision,
                    transferProgressSnapshot(jobFolderName, input, System.currentTimeMillis()), worklist, plan.policy)
                when (val result = MaterialTransferClient(plan.destination.baseUrl).preview(request)) {
                    is TransferResult.Ok -> pendingMove = PendingMove(plan, materialName, catalog.folderRevision, result.value)
                    is TransferResult.Rejected -> snackbar.showSnackbar(result.message.ifBlank { "${plan.destination.displayName} refused the move." })
                    TransferResult.Unsupported -> snackbar.showSnackbar("Moving materials needs a CNC service update. Nothing was changed.")
                    TransferResult.Offline -> snackbar.showSnackbar("Couldn't reach ${plan.destination.displayName} to prepare the move. Nothing was changed.")
                }
            } finally { preparingMove = null; moveChecking = null }
        }
    }
    fun requestMove(fromId: String, materialName: String, toId: String) {
        if (session.saving || preparingMove != null || moveChecking != null) return
        val source = CncMachines.mixMachine(fromId)
        val destination = CncMachines.mixMachine(toId)
        moveChecking = MoveInFlight(materialName, fromId, toId)
        scope.launch {
            try {
            // Fresh identity/capability reads at the moment of the gesture, for both endpoints, in parallel.
            val (sourceStatus, destinationStatus) = coroutineScope {
                val s = async { MixFilesClient(source).serviceStatus() }
                val d = async { MixFilesClient(destination).serviceStatus() }
                s.await() to d.await()
            }
            val destinationState = catalogStatesByMachine[destination.id]?.get(materialName)
            val plan = planMaterialMove(MoveContext(source, destination, materialName, sourceStatus, destinationStatus,
                dirty = fromId == machine.id && materialName == selectedMaterial && session.dirty,
                activeTransfer = transferStore.activeFor(jobFolderName, materialName) != null,
                needsAttention = transferStore.needsAttentionFor(jobFolderName, materialName) != null,
                sourceCatalogLive = catalogStatesByMachine[source.id]?.get(materialName) is CatalogState.Live,
                destinationHasMaterial = destinationState != null && ownsMaterial(destinationState)))
            moveChecking = null
            when (plan) {
                is MovePlan.Blocked -> snackbar.showSnackbar(plan.reason)
                is MovePlan.AskPunload -> pendingPunload = plan to materialName
                is MovePlan.Prepare -> prepareMove(plan, materialName)
            }
            } finally { if (preparingMove == null) moveChecking = null }
        }
    }
    // The app watcher polls submitted moves, refreshes both machines and shows the outcome app-wide;
    // this screen only follows a verified move once, and never under an in-flight save.
    val followedMoves = remember(jobFolderName) { mutableSetOf<String>() }
    LaunchedEffect(transfers) {
        transfers.filter { it.job == jobFolderName && it.state == TransferState.COMPLETED && it.requestId !in followedMoves }.forEach { record ->
            followedMoves += record.requestId
            if (record.material == selectedMaterial && record.sourceMachineId == machine.id && !session.saving) selectedMachineId = record.destinationMachineId
        }
    }
    val selectedRecord = transfers.firstOrNull { it.job == jobFolderName && it.material == selectedMaterial && it.state != TransferState.COMPLETED }
    val materialMenu = buildList {
        machines.filter { it.id != machine.id }.forEach { target ->
            add(MaterialMenuAction("Move to ${target.displayName}\u2026", selectedRecord == null && !session.saving && preparingMove == null) {
                selectedMaterial?.let { requestMove(machine.id, it, target.id) }
            })
        }
        selectedRecord?.let { record ->
            if (record.state == TransferState.SUBMITTED) add(MaterialMenuAction("Check move status", true) { operations.checkNow(record.requestId) })
            if (record.state == TransferState.UNCERTAIN) add(MaterialMenuAction("Resend the same move request", true) {
                scope.launch { operations.resendMove(record.requestId) }
            })
            // Needs attention is terminal: no retry or resend. Its notice clears only once the office has resolved it.
            if (record.state == TransferState.NEEDS_ATTENTION) add(MaterialMenuAction("Office resolved \u2014 dismiss notice", true) {
                scope.launch {
                    transferStore.dismiss(record.requestId)
                    storesByMachine.values.forEach { it[record.material]?.refreshNow() }
                }
            })
            if (record.state == TransferState.UNCERTAIN || record.state == TransferState.FAILED) add(MaterialMenuAction("Dismiss move notice", true) {
                scope.launch {
                    transferStore.dismiss(record.requestId)
                    storesByMachine.values.forEach { it[record.material]?.refreshNow() }
                }
            })
        }
    }
    MixesWorkspace(job?.let { "${it.jobNumber} · ${it.jobName}" } ?: jobFolderName, selectedMaterial, selected?.pages?.size ?: 0,
        ui, session.secondPass, revertSupported, inventory, material?.let { File(File(scan.snapshot.basePath, "$jobFolderName/CNC"), it.pdfFilename) },
        machineName = machine.displayName,
        // Selecting another machine's tile abandons this session like a material switch; it never retargets drafts or saves.
        onSelectMaterial = { id, name -> if (id != machine.id || name != selectedMaterial) leave { selectedMachineId = id; selectedMaterial = name } },
        onMoveMaterial = { from, name, to -> requestMove(from, name, to) }, moveInFlight = moveChecking,
        materialMenu = materialMenu,
        onBrowsePrograms = { browsePrograms = true },
        onCreateRemaining = { leaveMix { group?.let { session.startRemaining(it, locks()) } } },
        onBack = { leaveScreen() }, onMaterial = { name -> leave { selectedMaterial = name } },
        onTab = { key -> leaveMix { session.selectedTab = key } },
        onNew = { leaveMix {
            scope.launch {
                session.smartWeights = smartWeights
                session.startNewInBackground(selectedMaterial ?: "Material", selected?.pages.orEmpty(), locks(), material?.metadata?.pages.orEmpty())
            }
        } },
        smartMode = session.smart?.mode, onSmartMode = session::setSmartMode,
        onDiscard = { session.discardMix(latestCatalog()) },
        onApply = { applyMix() }, onRefresh = { selectedMaterial?.let { name -> scope.launch {
            statusRefresh++
            stores[name]?.refreshNow()
            session.acknowledgeRefresh(stores[name]?.state?.value is CatalogState.Live)
            retryHistory(name)
        } } },
        onLoadTheirs = { session.discardMix(latestCatalog()) }, onReapply = { session.reapply(locks()) },
        onDragStart = session::beginDrag, onDrop = { session.drop(group, locks(), it) },
        onAdd = { page -> edit { d -> page.pgmFiles.fold(d) { next, pgm -> MixDrafts.add(next, pgm) } } },
        onSecondPass = { pgms, field, on -> pgms.forEach(pgmPreview::invalidate); session.updateSecond(pgms, field, on, locks()) },
        onSecondDiscard = { pgmPreview.invalidate(); session.discardSecond() },
        onSecondApply = {
            val name = selectedMaterial
            if (name != null && ui.secondPassApplyEnabled && !session.secondApplying && pendingOperation == null) scope.launch {
                val notices = mutableListOf<PgmNotice>()
                session.saveSecond(::locks, { submitted ->
                    val deviceId = tabletDeviceId(context)
                    val revisions = if (revisionSupported) SecondPassRevisionSupport(
                        SecondPassRevisionSnapshot(revisionState.hashes, pgmPreview.previews),
                        refresh = { service.listPgms(jobFolderName, name, withSha256 = true).filter { validPgmHash(it.sha256) }.associate { it.name to it.sha256!! } },
                        revert = client::submitPgmEditRevertRows) else null
                    pgmPreview.invalidate()
                    // One-step PUNLOAD restore only when this machine's editor advertises it; otherwise Revert then Edit.
                    val steps = planSecondPass(submitted, punloadRestore = supportsPunloadRestore(machine, editorFeatures))
                    // The plan runs and is watched in the app scope, so leaving Mixes never abandons it.
                    operations.runSecondPass(machine, jobFolderName, name) { tracker ->
                        SecondPassRunner(service, client::submitPgmEditRevert, secondPassRequestIds(deviceId),
                            revisions = revisions, onNotices = { synchronized(notices) { notices += it } }, tracker = tracker)
                            .apply(jobFolderName, name, steps) { session.secondMessage = it }
                    }.also { outcome ->
                        if (outcome is SecondPassOutcome.Failed && outcome.code in setOf("pgm_changed", "preview_changed"))
                            revisionState.requireReview("CNC files or the preview changed. Refresh revisions and review your draft.")
                    }
                }, { service.listPgmEdits(jobFolderName, name) })
                if (synchronized(notices) { notices.isNotEmpty() }) session.secondMessage = listOfNotNull(session.secondMessage,
                    notices.distinctBy { it.code to it.message }.joinToString(" ") { it.message }).joinToString(" ")
            }
        }, secondMessage = listOfNotNull(session.secondMessage, revisionState.message.takeIf { revisionSupported }).distinct().takeIf { it.isNotEmpty() }?.joinToString(" "),
        recoveryEnabled = session.gate.deferredCatalog != null,
        reapplyEnabled = session.reapplyEnabled,
        mixMessage = listOfNotNull(selectedRecord?.let(::transferNotice),
            pendingOperation?.takeIf { !session.saving }?.let { "${it.label} is still being confirmed on ${machine.displayName}. Editing resumes when it finishes." },
            session.recoveryMessage ?: RESTORE_PREVIEW_MESSAGE.takeIf { session.draft?.rawRestore != null }).joinToString("\n").ifEmpty { null },
        mixEditingEnabled = !session.applying && activeMove == null && (pendingOperation == null || session.saving), secondEditingEnabled = secondWritable && !session.secondApplying && session.secondHistoryConfirmed && !session.historyLoading,
        secondDiscardEnabled = !session.secondApplying, navigationEnabled = !session.saving,
        historyRetryVisible = !session.secondHistoryConfirmed, historyLoading = session.historyLoading,
        onHistoryRetry = { selectedMaterial?.let { name -> scope.launch { retryHistory(name) } } },
        snackbar = snackbar, splitMode = splitMode, splitIds = validSplitIds,
        catalogActionsEnabled = catalogWritable && !session.applying && group != null,
        newMix = session.draft?.newFile != null,
        onSplitSelection = { row -> splitIds = if (row.draftEntryIds.all { it in splitIds }) splitIds - row.draftEntryIds.toSet() else splitIds + row.draftEntryIds },
        onSplitConfirm = { splitIds = validSplitIds; splitName = validSplitIds.isNotEmpty() }, onSplitCancel = { splitMode = false; splitIds = emptySet() },
        companionMismatch = group?.primary?.companionMismatch == true || group?.mix?.companionMismatch == true,
        revisionGroups = revisionGroups, onMaterialRevisions = { openRevisions(it) },
        onCardAction = { action -> when (action) {
            MixCardAction.REVISIONS -> group?.let { openRevisions(it.key) }
            MixCardAction.COMPARE -> group?.let { openRevisions(it.key, true) }
            MixCardAction.SPLIT -> { edit { it }; splitMode = true; splitIds = emptySet() }
            MixCardAction.RENAME -> if (session.draft?.newFile != null) namingNew = true else leaveMix {
                actionTarget = session.catalog?.let(::groupMixFiles)?.firstOrNull { it.key == ui.selectedTab }?.primary
                cardDialog = MixCardAction.RENAME.takeIf { actionTarget != null }
            }
            MixCardAction.DELETE -> leaveMix {
                actionTarget = session.catalog?.let(::groupMixFiles)?.firstOrNull { it.key == ui.selectedTab }?.primary
                cardDialog = MixCardAction.DELETE.takeIf { actionTarget != null }
            }
        } },
        onRowAction = { row, action -> when (action) {
            MixRowAction.REMOVE -> if (row.canRemove) edit { d -> row.draftEntryIds.fold(d) { next, id -> MixDrafts.remove(next, id) } }
            MixRowAction.EDIT -> if (row.canEditCounts) { edit { it }; editRow = row; editEntryId = row.entries.firstOrNull()?.id }
            MixRowAction.SPLIT -> if (row.canSplit) { edit { it }; splitIds = row.draftEntryIds.toSet(); splitName = true }
            MixRowAction.HISTORY -> { historyRow = row.entries.map { it.source?.pgm ?: it.newPgm.orEmpty() }; historyPgm = historyRow.firstOrNull() }
        } })
    editRow?.let { row ->
        val entries = row.entries.map { old -> session.draft?.entries?.firstOrNull { it.id == old.id } ?: old }
        val entry = entries.firstOrNull { it.id == editEntryId } ?: entries.first()
        val entryLocked = locks().any { it.equals(entry.source?.pgm ?: entry.newPgm, true) }
        EntryEditSheet(entry, group?.isInterrupted == true, onSave = { updated ->
            edit { d ->
                val counted = MixDrafts.setQuantity(d, updated.id, updated.quantity, updated.remaining)
                if (d.isInterrupted) counted else MixDrafts.setParameters(counted, updated.id, LinkedHashMap(updated.parameters.orEmpty()))
            }; editRow = null
        }, onDismiss = { editRow = null }, enabled = !session.applying && !session.conflict && !entryLocked,
            siblings = entries, onSelect = { editEntryId = it.id }, dismissEnabled = !session.applying,
            blockedReason = if (session.conflict) conflictReason else if (entryLocked) "This sheet is now completed and locked." else null)
    }
    if (splitName) SplitNameDialog(nextMixName(selectedMaterial ?: "Material", takenNames), onConfirm = { file ->
        edit { d -> MixDrafts.splitOff(d, splitIds, file) }; splitName = false; splitMode = false; splitIds = emptySet()
    }, onDismiss = { splitName = false }, taken = takenNames,
        enabled = !session.applying && !session.conflict && validSplitIds == splitIds && splitIds.isNotEmpty(), dismissEnabled = !session.applying,
        blockedReason = if (session.conflict) conflictReason else if (validSplitIds != splitIds) "A selected sheet is now locked. Close and select pending sheets." else null)
    if (namingNew) session.draft?.newFile?.let { file -> RenameDialog(file,
        onConfirm = { session.renameNew(it); namingNew = false }, onDismiss = { namingNew = false },
        taken = takenNames, enabled = !session.applying && !session.conflict, dismissEnabled = !session.applying,
        blockedReason = conflictReason.takeIf { session.conflict }) }
    actionTarget?.let { target -> when (cardDialog) {
        MixCardAction.RENAME -> RenameDialog(target.file, onConfirm = { file ->
            cardDialog = null
            mutate("Rename ${target.file} to $file") { name -> api.rename(jobFolderName, name, target.file, file, target.revision) }
        }, onDismiss = { cardDialog = null }, extension = target.file.substringAfterLast('.'), taken = takenNames, enabled = !session.applying)
        MixCardAction.DELETE -> DeleteConfirm(target.file, onConfirm = {
            cardDialog = null; mutate("Delete ${target.file}") { name -> api.delete(jobFolderName, name, target.file, target.revision) }
        }, onDismiss = { cardDialog = null }, enabled = !session.applying)
        else -> Unit
    } }
    revisionsKey?.let { key -> revisionGroups.firstOrNull { it.key == key }?.let { revisions ->
        BoxWithConstraints { RevisionsPanel(revisions, onView = {}, onRestore = { revision -> leaveMix {
            val fresh = session.catalog?.let(::groupMixFiles)?.firstOrNull { it.key == key }
            if (fresh != null && session.stageRevision(fresh, revision, locks())) revisionsKey = null
        } }, onDeleteRevision = { revision -> leaveMix { deleteRevision = revision } },
            onDismiss = { revisionsKey = null }, rail = useRail(maxWidth.value.toInt()), compare = compareFiles,
            mutationsEnabled = catalogLive && !session.applying && access?.mixFiles != false &&
                (access?.frz != false || (revisions.frz == null && revisions.frzRevisions.isEmpty()))) }
    } }
    deleteRevision?.let { revision -> DeleteConfirm(revision.file, onConfirm = {
        deleteRevision = null; mutate("Delete revision ${revision.file}") { name -> api.deleteRevision(jobFolderName, name, revision.file, revision.revision) }
    }, onDismiss = { deleteRevision = null }, permanent = true, enabled = !session.applying) }
    historyPgm?.let { pgm ->
        val record = session.history?.files?.entries?.firstOrNull { it.key.equals(pgm, true) }?.value
        val locked = locks().any { it.equals(pgm, true) }
        SecondPassHistorySheet(pgm, record?.history.orEmpty(), revertSupported && !locked && !session.secondApplying && session.secondHistoryConfirmed &&
            session.secondPass?.current?.pgmValue(pgm)?.let { it.secondPass || it.removePUnload } == true,
            onRevert = { pgmPreview.invalidate(pgm); SecondPassField.entries.forEach { session.updateSecond(listOf(pgm), it, false, locks()) }; historyPgm = null },
            onDismiss = { historyPgm = null }, current = record?.current, revertSupported = revertSupported,
            pgms = historyRow, onSelect = { historyPgm = it },
            onPreview = if (previewSupported) ({ openPgmPreview(pgm) }) else null,
            previewEnabled = !session.secondApplying && revisionState.canApply(session.secondPass) &&
                session.secondPass?.let { it.wanted.pgmValue(pgm) != it.current.pgmValue(pgm) } == true,
            onRefreshRevisions = if (revisionSupported && !session.secondApplying) ::refreshPgmRevisions else null)
    }
    if (showPgmPreview) PgmPreviewSheet(pgmPreview, onRefresh = ::refreshPgmRevisions, onDismiss = { showPgmPreview = false })
    if (browsePrograms) {
        XilogProgramBrowser(jobFolderName, machine, onOpen = { xilogPreview = it }, onDismiss = { browsePrograms = false })
    }
    xilogPreview?.let { XilogTopViewDialog(it, scan.snapshot.basePath, onDismiss = { xilogPreview = null }) }
    mismatches?.let { list -> FrzMismatchDialog(list, statusOf = { pgm ->
        val page = selected?.pages?.firstOrNull { p -> p.pgmFiles.any { it.equals(pgm, true) } }
        page?.let { selected.statusOf(it.pageNumber).toString().replace('_', ' ') } ?: if (locks().any { it.equals(pgm, true) }) "Complete" else "Not complete"
    }, onResolve = { choices -> mismatches = null; applyMix(choices) }, onDismiss = { mismatches = null },
        enabled = !session.applying && !session.conflict, dismissEnabled = !session.applying, blockedReason = conflictReason.takeIf { session.conflict }) }
    pendingLeave?.let { action -> AlertDialog(onDismissRequest = { pendingLeave = null }, title = { Text("Discard unsaved changes?") },
        text = { Text(pendingLeaveText) }, confirmButton = {
            TextButton(onClick = { pendingLeave = null; action() }) { Text("Discard") }
        }, dismissButton = { TextButton(onClick = { pendingLeave = null }) { Text("Keep editing") } }) }
    pendingPunload?.let { (ask, materialName) ->
        fun choose(choice: PunloadChoice) { pendingPunload = null; ask.choose(choice)?.let { prepareMove(it, materialName) } }
        AlertDialog(onDismissRequest = { choose(PunloadChoice.CANCEL) }, title = { Text(ask.question) },
            text = { Text("$materialName moves back to ${ask.destination.displayName}. Restore its PUNLOAD lines, or keep them removed. Cancel changes nothing.") },
            confirmButton = { TextButton(onClick = { choose(PunloadChoice.RESTORE) }) { Text("Restore PUNLOAD") } },
            dismissButton = { Row {
                TextButton(onClick = { choose(PunloadChoice.KEEP_REMOVED) }) { Text("Keep removed") }
                TextButton(onClick = { choose(PunloadChoice.CANCEL) }) { Text("Cancel") }
            } })
    }
    pendingMove?.let { move ->
        val preview = move.preview
        val review = movePreviewReview(move.material, move.plan, preview)
        AlertDialog(onDismissRequest = { pendingMove = null },
            title = { Text(review.title) },
            text = { Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()).testTag("move-preview"),
                verticalArrangement = Arrangement.spacedBy(6.dp)) {
                review.summary.forEach { Text(it) }
                review.conflicts.forEach { Text(it, color = MaterialTheme.colorScheme.error) }
                review.warnings.forEach { Text(it, style = MaterialTheme.typography.bodySmall) }
            } },
            confirmButton = { if (review.startable) Button(modifier = Modifier.testTag("move-start"), onClick = {
                pendingMove = null // One tap starts at most one request; the journal refuses duplicates as well.
                scope.launch {
                    when (val started = operations.startMove(move.plan.source, move.plan.destination, jobFolderName, move.material,
                        preview, move.sourceRevision, move.plan.policy)) {
                        is TransferStart.AlreadyActive -> snackbar.showSnackbar(
                            if (started.record.state == TransferState.NEEDS_ATTENTION) MOVE_NEEDS_ATTENTION else "This material is already moving. Checking move status.")
                        is TransferStart.Started -> transferNotice(started.record)?.let { snackbar.showSnackbar(it) }
                    }
                }
            }) { Text("Start move") } },
            dismissButton = { TextButton(onClick = { pendingMove = null }) { Text(if (review.startable) "Cancel" else "Close") } })
    }
}
/** STARTED leases also release on backgrounding, even when the composition remains retained. */
@Composable
private fun ForegroundMixLeases(stores: List<MixFilesStore>, machineStores: List<MachineStatusStore>) {
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner, stores, machineStores) {
        var leases = emptyList<AutoCloseable>()
        fun sync() {
            if (owner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
                if (leases.isEmpty()) leases = stores.map { it.acquire() } + machineStores.map { it.acquire() }
            } else { leases.forEach { it.close() }; leases = emptyList() }
        }
        val observer = LifecycleEventObserver { _, _ -> sync() }
        owner.lifecycle.addObserver(observer); sync()
        onDispose { owner.lifecycle.removeObserver(observer); leases.forEach { it.close() } }
    }
}

/** Move every A/Z occurrence together, retaining lock positions through MixDrafts.move. */
internal fun moveRowBlock(draft: MixDraft, ids: List<Long>, targetIds: List<Long>): MixDraft {
    if (ids.isEmpty() || targetIds.isEmpty() || ids.any { it in targetIds }) return draft
    val all = draft.entries.map { it.id }
    val block = all.filter { it in ids }
    val target = all.indexOfFirst { it in targetIds }
    val from = all.indexOfFirst { it in ids }
    if (target < 0 || from < 0) return draft
    val order = all.filterNot { it in ids }.toMutableList()
    val at = if (from < target) order.indexOfLast { it in targetIds } + 1 else order.indexOfFirst { it in targetIds }
    order.addAll(at, block)
    return order.foldIndexed(draft) { index, d, id -> MixDrafts.move(d, id, index) }
}

/** The tablet's configured ID, else the Android ID. Shared by second-pass request IDs and mix-order learning records. */
internal fun tabletDeviceId(context: Context): String =
    context.getSharedPreferences("kkc_tracker", Context.MODE_PRIVATE).getString("tablet_id", null)
        ?.takeIf { it.isNotBlank() } ?: Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID).orEmpty()

internal fun CatalogState?.catalogSnapshot(): MixFilesCatalog? = when (this) {
    is CatalogState.Live -> catalog; is CatalogState.Offline -> cached; is CatalogState.Outdated -> cached; else -> null
}
private fun CatalogState.withCatalog(catalog: MixFilesCatalog): CatalogState = when (this) {
    is CatalogState.Offline -> CatalogState.Offline(catalog); is CatalogState.Outdated -> CatalogState.Outdated(catalog); else -> CatalogState.Live(catalog)
}

/** Pure workspace renderer shared by the route and device fixtures; Task 8 supplies dialog actions. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MixesWorkspace(title: String, material: String?, sheetCount: Int, ui: MixesUiModel,
    secondPass: SecondPassDraft?, revertSupported: Boolean, inventory: List<String>, pdf: File?,
    onBack: () -> Unit, onMaterial: (String) -> Unit, onTab: (String) -> Unit, onNew: () -> Unit,
    onDiscard: () -> Unit, onApply: () -> Unit, onRefresh: () -> Unit, onLoadTheirs: () -> Unit, onReapply: () -> Unit,
    onDragStart: () -> Unit, onDrop: (List<Pair<RowModel, RowModel>>) -> Unit, onAdd: (SheetPage) -> Unit,
    onSecondPass: (List<String>, SecondPassField, Boolean) -> Unit, onSecondDiscard: () -> Unit, onSecondApply: () -> Unit,
    secondMessage: String?, mixMessage: String? = null, onRowAction: ((RowModel, MixRowAction) -> Unit)? = null,
    onCardAction: ((MixCardAction) -> Unit)? = null, recoveryEnabled: Boolean = true, reapplyEnabled: Boolean = true,
    mixEditingEnabled: Boolean = true, secondEditingEnabled: Boolean = true, secondDiscardEnabled: Boolean = true,
    navigationEnabled: Boolean = true, historyRetryVisible: Boolean = false, historyLoading: Boolean = false,
    onHistoryRetry: () -> Unit = {}, snackbar: SnackbarHostState? = null,
    splitMode: Boolean = false, splitIds: Set<Long> = emptySet(), onSplitSelection: (RowModel) -> Unit = {},
    onSplitConfirm: () -> Unit = {}, onSplitCancel: () -> Unit = {}, companionMismatch: Boolean = false,
    revisionGroups: List<MixGroup> = emptyList(), onMaterialRevisions: (String) -> Unit = {},
    catalogActionsEnabled: Boolean = !ui.readOnly && mixEditingEnabled, newMix: Boolean = false,
    machineName: String? = null, onSelectMaterial: ((machineId: String, material: String) -> Unit)? = null,
    onMoveMaterial: ((fromMachineId: String, material: String, toMachineId: String) -> Unit)? = null,
    materialMenu: List<MaterialMenuAction> = emptyList(), onCreateRemaining: (() -> Unit)? = null,
    moveInFlight: MoveInFlight? = null, onBrowsePrograms: (() -> Unit)? = null,
    /** Selected sheet-order mode of an open new-mix draft with a smart suggestion; null hides the toggle. */
    smartMode: MixOrderMode? = null, onSmartMode: (MixOrderMode) -> Unit = {}) {
    val status = LocalKKCStatusColors.current
    AppContentScaffold(snackbarHost = { snackbar?.let { SnackbarHost(it) } }, topBar = {
        KKCTopAppBar(title = { Column { Text(title, style = MaterialTheme.typography.titleMedium)
                Text(listOfNotNull("Mixes", machineName?.let { "$it \u00b7 ${machineStatusText(ui.machineStatus)}" }).joinToString(" \u00b7 "),
                    style = MaterialTheme.typography.labelMedium) } },
            navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
            actions = { onBrowsePrograms?.let { TextButton(onClick = it) { Text("Program previews") } } })
    }) { padding ->
        BoxWithConstraints(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(padding)) {
            val widthDp = maxWidth.value.toInt()
            val rail = useRail(widthDp)
            Row(Modifier.fillMaxSize().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                val groups = ui.machineGroups.ifEmpty { listOf(MachineGroupModel(ui.nav.firstOrNull()?.machineId ?: "scm", machineName ?: "SCM CNC", ui.machineStatus, ui.nav)) }
                val select: (String, String) -> Unit = { id, name -> if (navigationEnabled) onSelectMaterial?.invoke(id, name) ?: onMaterial(name) }
                val move = onMoveMaterial.takeIf { navigationEnabled }
                // Rail wide enough for a material name and its status chip on one row.
                if (rail) MixesMaterialNav(groups, true, widthDp, select, Modifier.width(MixesRailWidth).padding(top = 8.dp, bottom = appNavBottomPadding(160.dp)), move, moveInFlight)
                Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (!rail) MixesMaterialNav(groups, false, widthDp, select, Modifier.padding(top = 8.dp), move, moveInFlight)
                    if (material == null) {
                        Text("No job materials available. Refresh the job and try again.", Modifier.padding(16.dp))
                    } else {
                        // The selected material, flat on the screen (no hero card): name and machine, the shared
                        // summary line ("2 / 6 sheets complete · 4 left · 1 mix") with the per-sheet bar, then the
                        // mix tabs and actions. Same vocabulary as Job detail and the Hardwoods screens.
                        val scheme = MaterialTheme.colorScheme
                        val selectedTab = ui.tabs.firstOrNull { it.key == ui.selectedTab }
                        Column(Modifier.fillMaxWidth()) {
                        Column(Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 8.dp)) {
                            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text(material, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold,
                                    maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                                Text(listOfNotNull(machineName, "$sheetCount sheets").joinToString(" · "),
                                    style = MaterialTheme.typography.bodyLarge, color = scheme.onSurfaceVariant, maxLines = 1)
                            }
                            val mixesLabel = "${ui.tabs.size} ${if (ui.tabs.size == 1) "mix" else "mixes"}" +
                                if (selectedTab?.interrupted == true) " · interrupted" else ""
                            ui.card?.let { card ->
                                KKCSummaryLine(done = card.cut, total = card.total, unit = "sheets",
                                    left = (card.total - card.cut).coerceAtLeast(0), itemsLabel = mixesLabel,
                                    modifier = Modifier.padding(top = 4.dp))
                            }
                        }
                        ui.groups?.let { g ->
                            val bar = remember(g) {
                                g.completed.map { SheetStatus.COMPLETE } + g.remaining.map { row -> row.tabletStatus?.takeIf { it != SheetStatus.COMPLETE } ?: SheetStatus.NOT_STARTED }
                            }
                            if (bar.isNotEmpty()) PageStatusBar(bar.size, { bar[(it - 1).coerceIn(0, bar.lastIndex)] },
                                Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp).height(10.dp))
                        }
                        // Mix tabs and the material/mix actions, wrapping on narrow screens.
                        FlowRow(Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 2.dp, bottom = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
                            itemVerticalAlignment = Alignment.CenterVertically) {
                            if (ui.tabs.isNotEmpty()) KKCSlidingPillRow(ui.tabs.map { tab ->
                                KKCPillOption(tab.title + when { tab.error -> " · Error"; tab.interrupted -> " · Interrupted"; else -> "" } + if (tab.companionMismatch) " · Files differ" else "",
                                    tab.key == ui.selectedTab, { onTab(tab.key) }, enabled = navigationEnabled,
                                    icon = when { tab.error -> Icons.Default.ErrorOutline; tab.interrupted -> Icons.Default.Pause; else -> null })
                            }, accent = if (selectedTab?.interrupted == true || selectedTab?.error == true) KKCPillAccent.ATTENTION else KKCPillAccent.PRIMARY,
                                persistKey = "mixes-tabs")
                            // One filled action (New mix); the rest are quiet menus, so the row isn't a wall of
                            // equal yellow buttons. Mix-level actions always live in the Mix menu. Each button is
                            // its own FlowRow item, so a narrow screen wraps them one by one.
                            Button(onClick = onNew, enabled = !ui.readOnly && navigationEnabled, modifier = Modifier.height(44.dp),
                                contentPadding = PaddingValues(start = 12.dp, end = 16.dp)) {
                                Icon(Icons.Default.Add, null, Modifier.size(20.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("New mix", fontWeight = FontWeight.Bold)
                            }
                            val pgms = secondPass?.wanted?.keys?.toList() ?: inventory
                            SecondPassMenu(secondPass, pgms, secondEditingEnabled, revertSupported, { field, on -> onSecondPass(pgms, field, on) })
                            var revisionsMenu by remember { mutableStateOf(false) }
                            val withRevisions = revisionGroups.filter { it.mixRevisions.isNotEmpty() || it.frzRevisions.isNotEmpty() }
                            if (materialMenu.isNotEmpty()) Box {
                                var open by remember { mutableStateOf(false) }
                                MixesMenuButton("Material", { open = true }, modifier = Modifier.testTag("mixes-material-menu"))
                                DropdownMenu(open, { open = false }) { materialMenu.forEach { action ->
                                    DropdownMenuItem(text = { Text(action.label) }, enabled = action.enabled, onClick = { open = false; action.onClick() })
                                } }
                            }
                            if (withRevisions.isNotEmpty()) Box {
                                MixesMenuButton("Revisions", { revisionsMenu = true })
                                DropdownMenu(revisionsMenu, { revisionsMenu = false }) { withRevisions.forEach { revisions ->
                                    DropdownMenuItem(text = { Text(revisions.title + if (revisions.mix == null && revisions.frz == null) " · Deleted" else "") },
                                        onClick = { revisionsMenu = false; onMaterialRevisions(revisions.key) })
                                } }
                            }
                        ui.card?.let { card ->
                                    Box {
                                        var menu by remember { mutableStateOf(false) }
                                        MixesMenuButton("Mix", { menu = true }, enabled = onCardAction != null)
                                        DropdownMenu(menu, { menu = false }) {
                                            listOf(MixCardAction.RENAME to "Rename", MixCardAction.SPLIT to "Split", MixCardAction.DELETE to "Delete", MixCardAction.REVISIONS to "Mix revisions").forEach { (action, label) ->
                                                DropdownMenuItem(text = { Text(label) }, enabled = when (action) {
                                                    MixCardAction.REVISIONS -> !newMix
                                                    MixCardAction.SPLIT -> mixEditingEnabled && card.splitEnabled
                                                    MixCardAction.RENAME -> catalogActionsEnabled || newMix && mixEditingEnabled && !ui.readOnly
                                                    else -> catalogActionsEnabled
                                                }, onClick = { menu = false; onCardAction?.invoke(action) })
                                            }
                                        }
                                    }
                                    if (ui.remainingMixAvailable && onCreateRemaining != null) {
                                        // CNC pause: a fresh MIX of the remaining sheets for review. Not an FRZ resume.
                                        MixesMenuButton("Create remaining MIX", onCreateRemaining, enabled = mixEditingEnabled && navigationEnabled,
                                            modifier = Modifier.testTag("mixes-create-remaining"), trailingIcon = null, tonal = true)
                                    }
                        }
                        }
                        smartMode?.let { mode ->
                            // Sheet-order choice for a new mix whose job has full part placements. The shared sliding pill owns the slider theming.
                            Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text("Sheet order", style = MaterialTheme.typography.labelLarge, color = scheme.onSurfaceVariant)
                                KKCSlidingPillRow(listOf(
                                    KKCPillOption("Smart suggestion", mode == MixOrderMode.SMART, { onSmartMode(MixOrderMode.SMART) }, enabled = mixEditingEnabled),
                                    KKCPillOption("Default", mode == MixOrderMode.DEFAULT, { onSmartMode(MixOrderMode.DEFAULT) }, enabled = mixEditingEnabled),
                                ), Modifier.testTag("mixes-smart-toggle"))
                            }
                        }
                        ui.card?.let { card ->
                            if (card.applyVisible) Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 10.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End), verticalAlignment = Alignment.CenterVertically) {
                                TextButton(onClick = onDiscard, enabled = mixEditingEnabled) { Text("Discard") }
                                Button(onClick = onApply, enabled = card.applyEnabled, modifier = Modifier.testTag("mixes-apply")) { Text(card.applyLabel) }
                            }
                            if (companionMismatch) Row(Modifier.padding(start = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text("MIX and FRZ entries differ", color = status.skip)
                                TextButton(onClick = { onCardAction?.invoke(MixCardAction.COMPARE) }, enabled = onCardAction != null) { Text("Compare") }
                            }
                            card.applyBlockedReason?.let { Text(it, Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp), style = MaterialTheme.typography.bodySmall, color = status.skip) }
                        }
                        if (ui.secondPassApply != null || secondMessage != null || historyRetryVisible) {
                            // Staged 2nd-pass edits get a primary-tinted strip with an accent edge (opaque, so the card shadow can't
                            // bleed); an informational message alone gets a plain footer.
                            val staged = ui.secondPassApply != null
                            Column(Modifier.fillMaxWidth()
                                .then(if (staged) Modifier.background(scheme.primaryContainer.copy(alpha = 0.35f).compositeOver(scheme.surface))
                                    .drawBehind { drawRect(scheme.primary, size = androidx.compose.ui.geometry.Size(4.dp.toPx(), size.height)) }
                                else Modifier.drawBehind { drawRect(scheme.outlineVariant, size = androidx.compose.ui.geometry.Size(size.width, 1.dp.toPx())) })
                                .padding(start = 20.dp, end = 12.dp, top = 8.dp, bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                if (ui.secondPassApply != null) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Edit, null, tint = scheme.primary)
                                    Text("Second-pass changes pending", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                                    TextButton(onClick = onSecondDiscard, enabled = secondDiscardEnabled) { Text("Discard 2nd pass") }
                                    Button(onClick = onSecondApply, enabled = ui.secondPassApplyEnabled) { Text(ui.secondPassApply) }
                                }
                                secondMessage?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant) }
                                if (historyRetryVisible) TextButton(onClick = onHistoryRetry, enabled = !historyLoading && !ui.readOnly) {
                                    Text(if (historyLoading) "Loading second-pass history" else "Retry second-pass history")
                                }
                            }
                        }
                        }
                        ui.banner?.let { banner ->
                            GroupCard {
                                Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                                    Text(when (banner) {
                                        Banner.ChangedOnCnc -> "This mix changed on the CNC"
                                        Banner.SaveUnconfirmed -> "Couldn't confirm the save. Refresh to check the CNC before trying again."
                                        Banner.ServiceOutdated -> "The CNC mix service needs updating"
                                        Banner.Offline -> "CNC offline · showing the last saved catalog"
                                        is Banner.Message -> banner.text
                                    }, color = if (banner == Banner.ChangedOnCnc || banner == Banner.SaveUnconfirmed) status.skip else MaterialTheme.colorScheme.onSurface)
                                    Row {
                                        TextButton(onClick = onRefresh) { Text("Refresh") }
                                        if (banner == Banner.ChangedOnCnc) {
                                            ConflictBanner(onLoadTheirs, onReapply, recoveryEnabled && mixEditingEnabled, recoveryEnabled && reapplyEnabled && mixEditingEnabled)
                                        }
                                    }
                                }
                            }
                        }
                        mixMessage?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                        val groups = ui.groups
                        if (groups != null) {
                            if (splitMode) Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("${splitIds.size} entries selected")
                                TextButton(onClick = onSplitConfirm, enabled = splitIds.isNotEmpty() && mixEditingEnabled && ui.banner != Banner.ChangedOnCnc) { Text("Move to new mix…") }
                                TextButton(onClick = onSplitCancel, enabled = mixEditingEnabled) { Text("Cancel split") }
                            }
                            // Rows are their own floating cards on the screen background; no container card.
                            MixesSheetList(groups, secondPass, revertSupported, !ui.readOnly && !ui.restorePreview && mixEditingEnabled && ui.banner != Banner.ChangedOnCnc,
                                pdf, onDragStart, onDrop, onAdd, onSecondPass, onRowAction, Modifier.weight(1f).fillMaxWidth(),
                                secondPassEnabled = secondEditingEnabled,
                                splitMode = splitMode, splitIds = splitIds, onSplitSelection = onSplitSelection)
                        } else {
                            Text(if (ui.readOnly) "Waiting for the CNC catalog. Refresh to reconnect." else "No mix yet. Create a new mix from this material's sheets.", Modifier.padding(16.dp))
                            TextButton(onClick = onRefresh) { Text("Refresh") }
                        }
                    }
                }
            }
        }
    }
}

internal fun machineStatusLabel(name: String, status: MachineStatus): String =
    listOf(name, machineStatusText(status)).joinToString(" \u00b7 ")

/** One word for the machine: unavailable (service unreachable), offline (Blue SCM
 *  program slots unavailable), cutting, ready, idle, or unknown. */
internal fun machineStatusWord(status: MachineStatus): String = when (status) {
    MachineStatus.Unavailable -> "unavailable"
    is MachineStatus.Live -> when {
        status.state == "offline" -> "offline"
        status.producing == true -> "cutting"
        status.producing == false -> if (status.state == "ready") "ready" else "idle"
        else -> "unknown"
    }
}

internal fun machineHeaderLabel(status: MachineStatus): String =
    machineStatusWord(status).replaceFirstChar { it.uppercase() }

internal fun machineStatusText(status: MachineStatus): String {
    val value = machineStatusWord(status)
    val program = (status as? MachineStatus.Live)?.loaded?.name?.takeIf { it.isNotBlank() }
    return listOfNotNull(value, program).joinToString(" \u00b7 ")
}

/** Operator-facing subject of a mix-files save, for the app-level notice. */
internal fun mixWriteLabel(write: MixWrite): String = when (write) {
    is MixWrite.Write -> "Save ${write.file}"
    is MixWrite.Frz -> "Save ${write.file}"
    is MixWrite.Split -> "Split ${write.file}"
    is MixWrite.Restore -> "Restore ${write.intent.targetFile}"
}
