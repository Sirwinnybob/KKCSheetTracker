package com.kkc.sheettracker.data

import android.util.Log
import com.kkc.sheettracker.data.cnc.*
import kotlinx.coroutines.CoroutineDispatcher
import com.kkc.sheettracker.data.models.AppDerivationStatus
import com.kkc.sheettracker.data.models.AppUiState
import com.kkc.sheettracker.data.models.DashboardRecentMaterialItem
import com.kkc.sheettracker.data.models.DashboardUiModel
import com.kkc.sheettracker.data.models.JobMaterialKey
import com.kkc.sheettracker.data.models.JobUiModel
import com.kkc.sheettracker.data.models.Material
import com.kkc.sheettracker.data.models.MaterialUiModel
import com.kkc.sheettracker.data.models.ScanSnapshotState
import com.kkc.sheettracker.data.models.ScanStatus
import com.kkc.sheettracker.data.models.SheetStatus
import com.kkc.sheettracker.data.models.SheetStatusKey
import com.kkc.sheettracker.data.models.SheetStatusSnapshot
import com.kkc.sheettracker.data.models.StatusCounts
import com.kkc.sheettracker.logging.AppLog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** What a single app-state derive runs against. */
internal data class DeriveInput(
    val scanState: ScanSnapshotState,
    val progressVersion: Long,
    val cncProgramHints: CncProgramHints = CncProgramHints.EMPTY,
)

/**
 * Emits when app state needs re-deriving: scan generation, progress, or structural CNC hints.
 * scan status (LOADING/READY) and error text carry no new data, and including them made every
 * rescan derive twice — once on LOADING with the old data, once on READY — and again on rescans
 * that changed nothing. See [withScanStatus] for how those flags are kept current instead.
 */
@OptIn(FlowPreview::class)
internal fun deriveTriggers(
    scanState: Flow<ScanSnapshotState>,
    progressVersion: Flow<Long>,
    recomputeIntents: Flow<Long>,
    progressDebounceMs: () -> Long,
    cncProgramHints: Flow<CncProgramHints> = MutableStateFlow(CncProgramHints.EMPTY),
): Flow<DeriveInput> =
    combine(
        scanState,
        progressVersion.debounce { progressDebounceMs() },
        recomputeIntents,
        cncProgramHints,
    ) { scan, progress, _, hints -> DeriveInput(scan, progress, hints) }
        .distinctUntilChangedBy { Triple(it.scanState.snapshot.generation, it.progressVersion, it.cncProgramHints) }

/** True when the derived index lost jobs since the previous derive (ignores the first derive). */
internal fun isIndexShrink(previousCount: Int, currentCount: Int): Boolean =
    previousCount >= 0 && currentCount < previousCount

/** The UI flags a scan status change drives, without re-deriving anything. */
internal fun AppUiState.withScanStatus(status: ScanStatus, errorMessage: String?): AppUiState =
    copy(isRefreshing = status == ScanStatus.LOADING, errorMessage = errorMessage)

private const val APP_STATE_TAG = "KKC_APP_STATE"
private const val DASHBOARD_RECENT_LIMIT = 4

class AppStateStore(
    private val scanCoordinator: ScanCoordinator,
    private val progressStore: ProgressStore,
    val machineStatusEnabled: Boolean = true,
    private val dispatcher: CoroutineDispatcher = Dispatchers.Default,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + dispatcher),
) {
    private val cncHints = MutableStateFlow(CncProgramHints.EMPTY)
    private val _cncProjection = MutableStateFlow(CncAppStateProjection())
    val cncProjection: StateFlow<CncAppStateProjection> = _cncProjection.asStateFlow()
    private var cncIndexKey: Pair<Long, CncProgramHints>? = null
    private var cncIndex = CncProgramIndex.EMPTY

    fun setCncProgramHints(hints: CncProgramHints) {
        if (machineStatusEnabled) cncHints.value = hints
    }
    private val recomputeIntents = MutableSharedFlow<Long>(replay = 1, extraBufferCapacity = 1)
    private val _uiState = MutableStateFlow(AppUiState())
    private val _dashboardUiModel = MutableStateFlow(DashboardUiModel())
    private val _jobUiModels = MutableStateFlow<List<JobUiModel>>(emptyList())
    private val _materialUiModels = MutableStateFlow<Map<JobMaterialKey, MaterialUiModel>>(emptyMap())
    private val _sheetStatusSnapshots = MutableStateFlow<Map<SheetStatusKey, SheetStatusSnapshot>>(emptyMap())

    private var lastDerivedIndexJobCount = -1

    private val _lastProgressVersion = MutableStateFlow(0L)
    val lastProgressVersion: StateFlow<Long> = _lastProgressVersion.asStateFlow()

    private val _activeJobFolderName = MutableStateFlow<String?>(null)

    fun notifyJobFocus(folderName: String?) {
        _activeJobFolderName.value = folderName
    }

    val uiState: StateFlow<AppUiState> = _uiState.asStateFlow()
    val dashboardUiModel: StateFlow<DashboardUiModel> = _dashboardUiModel.asStateFlow()
    val jobUiModels: StateFlow<List<JobUiModel>> = _jobUiModels.asStateFlow()
    val materialUiModels: StateFlow<Map<JobMaterialKey, MaterialUiModel>> = _materialUiModels.asStateFlow()
    val sheetStatusSnapshots: StateFlow<Map<SheetStatusKey, SheetStatusSnapshot>> = _sheetStatusSnapshots.asStateFlow()

    init {
        recomputeIntents.tryEmit(System.currentTimeMillis())
        monitorProgressBursts()
        startDerivation()
    }

    fun requestRecompute() {
        recomputeIntents.tryEmit(System.currentTimeMillis())
    }

    @OptIn(FlowPreview::class)
    private fun startDerivation() {
        // A rescan flips LOADING -> READY, which carries no new data unless the generation moved.
        // Keep the "refreshing" flag and error text current without paying for a full derive.
        scope.launch {
            scanCoordinator.state
                .map { it.status to it.errorMessage }
                .distinctUntilChanged()
                .collect { (status, errorMessage) ->
                    _uiState.update { it.withScanStatus(status, errorMessage) }
                }
        }
        scope.launch {
            deriveTriggers(
                scanState = scanCoordinator.state,
                progressVersion = progressStore.progressVersion.onStart { emit(progressStore.progressVersion.value) },
                recomputeIntents = recomputeIntents.onStart { emit(System.currentTimeMillis()) },
                progressDebounceMs = { if (_activeJobFolderName.value != null) 3_000L else 120L },
                cncProgramHints = cncHints,
            )
                .collectLatest { (scanState, progressVersion, machineHints) ->
                _lastProgressVersion.value = progressVersion
                val derivingStartedAt = System.currentTimeMillis()
                _uiState.value = _uiState.value.copy(
                    status = AppDerivationStatus.DERIVING,
                    isRefreshing = true,
                    scanGeneration = scanState.snapshot.generation,
                    progressVersion = progressVersion,
                    scanIssues = scanState.snapshot.issues,
                    errorMessage = scanState.errorMessage
                )

                try {
                    val engine = scanCoordinator.unifiedEngine
                    val jobInfos = engine.getCachedJobInfos()
                    // The Jobs screen is index-only. The dashboard needs a PDF filename and
                    // page metadata to make its Recent and Remake cards actionable, so hydrate
                    // only jobs the index says can contribute one of those cards.
                    val dashboardCandidates = jobInfos.filter { info ->
                        val materials = info.indexProgress?.cnc?.materials.orEmpty()
                        materials.any { material ->
                            isRecentInProgressMaterial(material.toStatusCounts()) ||
                                (material.isRemake && (material.done + material.renested) < material.totalSheets) ||
                                (material.isMisc && (material.done + material.renested) < material.totalSheets)
                        }
                    }
                    val loadedJobs = scanState.snapshot.jobs.associateBy { it.folderName }.toMutableMap()
                    val originalFolders = loadedJobs.keys.toSet() + dashboardCandidates.map { it.folderName }
                    val machineFolders = cncHydrationFolders(machineHints, jobInfos)
                    jobInfos.filter { it in dashboardCandidates || it.folderName in machineFolders }.forEach { info ->
                        val snapshot = engine.getCncSnapshot(info.folderName) ?: return@forEach
                        loadedJobs[info.folderName] = snapshot.job.copy(
                            lineupPosition = info.lineupPosition,
                            labels = info.labels,
                            hiddenFromProduction = info.hiddenFromProduction,
                            isPending = info.isPending,
                            boardSection = info.boardSection
                        )
                    }
                    val structuralKey = scanState.snapshot.generation to machineHints
                    if (machineStatusEnabled && cncIndexKey != structuralKey) {
                        cncIndex = buildCncProgramIndex(jobInfos, loadedJobs.values.toList())
                        cncIndexKey = structuralKey
                    }
                    val derivation = withContext(dispatcher) {
                        derive(loadedJobs.values.toList(), originalFolders, cncIndex)
                    }
                    val indexCncJobs = jobInfos.filter { it.indexProgress?.cnc != null }
                    val dashboard = DashboardUiModel(
                        totalJobs = if (indexCncJobs.isNotEmpty()) indexCncJobs.size else derivation.dashboard.totalJobs,
                        totalSheets = if (indexCncJobs.isNotEmpty()) indexCncJobs.sumOf { (it.indexProgress?.cnc?.totalSheets ?: 0) - (it.indexProgress?.cnc?.renested ?: 0) } else derivation.dashboard.totalSheets,
                        completedSheets = if (indexCncJobs.isNotEmpty()) indexCncJobs.sumOf { it.indexProgress?.cnc?.done ?: 0 } else derivation.dashboard.completedSheets,
                        badPartsSheets = if (indexCncJobs.isNotEmpty()) indexCncJobs.sumOf { it.indexProgress?.cnc?.bad ?: 0 } else derivation.dashboard.badPartsSheets,
                        skippedSheets = if (indexCncJobs.isNotEmpty()) indexCncJobs.sumOf { it.indexProgress?.cnc?.skipped ?: 0 } else derivation.dashboard.skippedSheets,
                        recentInProgressMaterials = derivation.dashboard.recentInProgressMaterials,
                        incompleteRemakeMaterials = derivation.dashboard.incompleteRemakeMaterials,
                        incompleteMiscMaterials = derivation.dashboard.incompleteMiscMaterials
                    )
                    emitDistinctSnapshots(derivation.copy(dashboard = dashboard))

                    _uiState.value = AppUiState(
                        status = AppDerivationStatus.READY,
                        isRefreshing = scanState.status == com.kkc.sheettracker.data.models.ScanStatus.LOADING,
                        scanGeneration = scanState.snapshot.generation,
                        progressVersion = progressVersion,
                        lastUpdatedAt = System.currentTimeMillis(),
                        scanIssues = scanState.snapshot.issues,
                        errorMessage = scanState.errorMessage
                    )

                    if (isIndexShrink(lastDerivedIndexJobCount, jobInfos.size)) {
                        // A job vanishing from the index between derives shows on the Dashboard as
                        // fewer jobs/sheets until the next rescan; make it provable on release builds.
                        AppLog.w(
                            APP_STATE_TAG,
                            "index_jobs decreased ${lastDerivedIndexJobCount} -> ${jobInfos.size} " +
                                "generation=${scanState.snapshot.generation} progress_version=$progressVersion"
                        )
                    }
                    lastDerivedIndexJobCount = jobInfos.size

                    AppLog.i(
                        APP_STATE_TAG,
                        "derive_done duration_ms=${System.currentTimeMillis() - derivingStartedAt} " +
                            "index_jobs=${jobInfos.size} dashboard_candidates=${dashboardCandidates.size} " +
                            "hydrated_jobs=${loadedJobs.size} generation=${scanState.snapshot.generation} " +
                            "progress_version=$progressVersion"
                    )
                } catch (e: Exception) {
                    Log.e(APP_STATE_TAG, "derive_failed", e)
                    _uiState.value = AppUiState(
                        status = AppDerivationStatus.ERROR,
                        isRefreshing = false,
                        scanGeneration = scanState.snapshot.generation,
                        progressVersion = progressVersion,
                        lastUpdatedAt = System.currentTimeMillis(),
                        scanIssues = scanState.snapshot.issues,
                        errorMessage = e.message ?: "Derivation error"
                    )
                }
                }
        }
    }

    private fun monitorProgressBursts() {
        scope.launch {
            var burstCount = 0
            var lastEventAt = 0L
            progressStore.progressVersion.collect { version ->
                val now = System.currentTimeMillis()
                burstCount = if (now - lastEventAt <= 300L) burstCount + 1 else 1
                lastEventAt = now
                if (burstCount >= 3) {
                    AppLog.d(
                        APP_STATE_TAG,
                        "progress_burst count=$burstCount latest_version=$version"
                    )
                }
            }
        }
    }

    private data class DerivationOutput(
        val dashboard: DashboardUiModel,
        val jobs: List<JobUiModel>,
        val materialsByKey: Map<JobMaterialKey, MaterialUiModel>,
        val sheetStatuses: Map<SheetStatusKey, SheetStatusSnapshot>,
        val cncProjection: CncAppStateProjection,
    )

    private fun derive(
        jobs: List<com.kkc.sheettracker.data.models.Job>,
        pruneFolders: Set<String>,
        machineIndex: CncProgramIndex,
    ): DerivationOutput {
        val cncRows = linkedMapOf<JobMaterialKey, DashboardRecentMaterialItem>()
        val sheetStatusMap = LinkedHashMap<SheetStatusKey, SheetStatusSnapshot>()
        val materialMap = LinkedHashMap<JobMaterialKey, MaterialUiModel>()
        val jobModels = ArrayList<JobUiModel>(jobs.size)
        val recentInProgressMaterials = mutableListOf<DashboardRecentMaterialItem>()
        val incompleteRemakeMaterials = mutableListOf<DashboardRecentMaterialItem>()
        val incompleteMiscMaterials = mutableListOf<DashboardRecentMaterialItem>()

        var totalSheets = 0
        var completedSheets = 0
        var badPartsSheets = 0
        var skippedSheets = 0

        for (job in jobs) {
            if (job.folderName in pruneFolders) progressStore.pruneLocalStateForJob(job.folderName, job.materials)
            val lastTouchesByPdf = progressStore.getMaterialLastTouches(job.folderName)

            val materialModels = mutableListOf<MaterialUiModel>()
            var jobComplete = 0
            var jobBad = 0
            var jobSkipped = 0
            var jobNotStarted = 0
            var jobReNested = 0
            var jobTotal = 0

            for (material in job.materials) {
                val materialDerivation = deriveMaterial(
                    jobFolderName = job.folderName,
                    material = material
                )
                val materialUiModel = materialDerivation.uiModel
                materialModels += materialUiModel
                materialMap[JobMaterialKey(job.folderName, material.pdfFilename)] = materialUiModel
                sheetStatusMap.putAll(materialDerivation.sheetStatuses)

                jobComplete += materialUiModel.counts.complete
                jobBad += materialUiModel.counts.bad
                jobSkipped += materialUiModel.counts.skipped
                jobNotStarted += materialUiModel.counts.notStarted
                jobReNested += materialUiModel.counts.reNested
                jobTotal += materialUiModel.counts.total

                val touch = lastTouchesByPdf[material.pdfFilename]?.takeIf { it.appliesTo(material) }
                val materialKey = JobMaterialKey(job.folderName, material.pdfFilename)
                if (machineStatusEnabled && materialKey in machineIndex.headPagesByMaterial) {
                    cncRows[materialKey] = buildCncMaterialRow(job, material, materialUiModel,
                        materialDerivation.pageStatusByNumber, touch)
                }
                if (touch != null) {
                    val counts = materialUiModel.counts
                    val isPartiallyWorked = isRecentInProgressMaterial(counts)
                    if (isPartiallyWorked) {
                        val visiblePages = trackablePages(material)
                        val clampedPage = nearestTrackablePage(touch.page, visiblePages)
                        val nextIncompletePage = nextIncompletePage(
                            trackablePages = visiblePages,
                            pageStatusByNumber = materialDerivation.pageStatusByNumber,
                            fallbackPage = clampedPage
                        )
                        val pageMeta = material.metadata?.pages?.firstOrNull { it.pageNumber == nextIncompletePage }
                            ?: material.metadata?.pages?.getOrNull((nextIncompletePage - 1).coerceAtLeast(0))
                        recentInProgressMaterials += DashboardRecentMaterialItem(
                            jobFolderName = job.folderName,
                            jobNumber = job.jobNumber,
                            materialName = material.materialName,
                            pdfFilename = material.pdfFilename,
                            fileFingerprint = material.fileFingerprint,
                            lastTouchedPage = clampedPage,
                            nextIncompletePage = nextIncompletePage,
                            lastTouchedAtMs = touch.touchedAtMs,
                            counts = counts,
                            completionFraction = materialUiModel.completionFraction,
                            thumbnailPath = pageMeta?.thumbnailPath,
                            thumbnailJxlPath = pageMeta?.thumbnailJxlPath,
                            hasPdf = material.hasPdf
                        )
                    }
                }

                buildIncompleteTaggedMaterialItem(
                    label = material.metadata?.remakeLabel,
                    job = job,
                    material = material,
                    materialUiModel = materialUiModel,
                    pageStatusByNumber = materialDerivation.pageStatusByNumber
                )?.let { incompleteRemakeMaterials += it }

                buildIncompleteTaggedMaterialItem(
                    label = material.metadata?.miscLabel,
                    job = job,
                    material = material,
                    materialUiModel = materialUiModel,
                    pageStatusByNumber = materialDerivation.pageStatusByNumber
                )?.let { incompleteMiscMaterials += it }
            }

            totalSheets += jobTotal - jobReNested
            completedSheets += jobComplete
            badPartsSheets += jobBad
            skippedSheets += jobSkipped

            jobModels += JobUiModel(
                folderName = job.folderName,
                jobNumber = job.jobNumber,
                jobName = job.jobName,
                counts = StatusCounts(
                    total = jobTotal - jobReNested,
                    complete = jobComplete,
                    bad = jobBad,
                    skipped = jobSkipped,
                    notStarted = jobNotStarted,
                    reNested = jobReNested
                ),
                completionFraction = if (jobTotal - jobReNested > 0) jobComplete.toFloat() / (jobTotal - jobReNested).toFloat() else 0f,
                materials = materialModels
            )
        }

        val dashboardModel = DashboardUiModel(
            totalJobs = jobs.size,
            totalSheets = totalSheets,
            completedSheets = completedSheets,
            badPartsSheets = badPartsSheets,
            skippedSheets = skippedSheets,
            recentInProgressMaterials = recentInProgressMaterials
                .sortedByDescending { it.lastTouchedAtMs }
                .take(DASHBOARD_RECENT_LIMIT),
            incompleteRemakeMaterials = incompleteRemakeMaterials
                .sortedWith(compareBy({ it.jobFolderName }, { it.materialName }))
                .take(DASHBOARD_RECENT_LIMIT),
            incompleteMiscMaterials = incompleteMiscMaterials
                .sortedWith(compareBy({ it.jobFolderName }, { it.materialName }))
                .take(DASHBOARD_RECENT_LIMIT)
        )

        return DerivationOutput(
            dashboard = dashboardModel,
            jobs = jobModels,
            materialsByKey = materialMap,
            sheetStatuses = sheetStatusMap,
            cncProjection = if (machineStatusEnabled) CncAppStateProjection(machineIndex, cncRows) else CncAppStateProjection(),
        )
    }

    private data class MaterialDerivation(
        val uiModel: MaterialUiModel,
        val sheetStatuses: Map<SheetStatusKey, SheetStatusSnapshot>,
        val pageStatusByNumber: Map<Int, SheetStatusSnapshot>
    )

    private fun deriveMaterial(
        jobFolderName: String,
        material: Material
    ): MaterialDerivation {
        val fileFingerprint = material.fileFingerprint
        val visiblePages = trackablePages(material)
        val pageStatuses = ArrayList<SheetStatusSnapshot>(visiblePages.size)
        val keyedStatuses = LinkedHashMap<SheetStatusKey, SheetStatusSnapshot>()
        val pageStatusByNumber = LinkedHashMap<Int, SheetStatusSnapshot>()

        var complete = 0
        var bad = 0
        var skipped = 0
        var notStarted = 0
        var reNestedCount = 0

        for (page in visiblePages) {
            val status = progressStore.getSheetStatus(
                jobFolderName = jobFolderName,
                pdfFilename = material.pdfFilename,
                page = page,
                fileFingerprint = fileFingerprint
            )
            val committedBadCount = progressStore.getBadParts(
                jobFolderName = jobFolderName,
                pdfFilename = material.pdfFilename,
                page = page,
                fileFingerprint = fileFingerprint,
                includeDraft = false
            ).size
            val hasDraftBadParts = progressStore.getDraftBadParts(
                jobFolderName = jobFolderName,
                pdfFilename = material.pdfFilename,
                page = page,
                fileFingerprint = fileFingerprint
            ).isNotEmpty()

            val snapshot = SheetStatusSnapshot(
                status = status,
                committedBadCount = committedBadCount,
                hasDraftBadParts = hasDraftBadParts
            )
            pageStatuses += snapshot
            pageStatusByNumber[page] = snapshot
            keyedStatuses[SheetStatusKey(jobFolderName, material.pdfFilename, page, fileFingerprint)] = snapshot

            when (status) {
                SheetStatus.HAS_BAD_PARTS -> {
                    complete++
                    bad++
                }
                SheetStatus.SKIPPED -> skipped++
                SheetStatus.COMPLETE -> complete++
                SheetStatus.RE_NESTED -> reNestedCount++
                else -> notStarted++
            }
        }

        val total = visiblePages.size
        val counts = StatusCounts(
            total = total,
            complete = complete,
            bad = bad,
            skipped = skipped,
            notStarted = notStarted,
            reNested = reNestedCount
        )

        val pendingBadPartCount = progressStore.getPendingBadPartsForMaterial(
            jobFolderName = jobFolderName,
            pdfFilename = material.pdfFilename,
            fileFingerprint = fileFingerprint
        )

        return MaterialDerivation(
            uiModel = MaterialUiModel(
                pdfFilename = material.pdfFilename,
                materialName = material.materialName,
                counts = counts,
                completionFraction = if (total > 0) complete.toFloat() / total.toFloat() else 0f,
                pageStatuses = pageStatuses,
                pendingBadPartCount = pendingBadPartCount
            ),
            sheetStatuses = keyedStatuses,
            pageStatusByNumber = pageStatusByNumber
        )
    }

    private fun nearestTrackablePage(targetPage: Int, pages: List<Int>): Int {
        if (pages.isEmpty()) return targetPage.coerceAtLeast(1)
        if (targetPage in pages) return targetPage
        return pages.minByOrNull { kotlin.math.abs(it - targetPage) } ?: pages.first()
    }

    private fun emitDistinctSnapshots(output: DerivationOutput) {
        _cncProjection.value = output.cncProjection
        if (_dashboardUiModel.value != output.dashboard) {
            _dashboardUiModel.value = output.dashboard
        }
        if (_jobUiModels.value != output.jobs) {
            _jobUiModels.value = output.jobs
        }
        if (_materialUiModels.value != output.materialsByKey) {
            _materialUiModels.value = output.materialsByKey
        }
        if (_sheetStatusSnapshots.value != output.sheetStatuses) {
            _sheetStatusSnapshots.value = output.sheetStatuses
        }
    }
}
