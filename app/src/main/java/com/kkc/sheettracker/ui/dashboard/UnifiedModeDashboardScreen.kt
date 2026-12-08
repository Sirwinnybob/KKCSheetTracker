package com.kkc.sheettracker.ui.dashboard

import com.kkc.sheettracker.ui.viewer.loadCncSidecarBitmap

import com.kkc.sheettracker.data.cnc.*
import com.kkc.sheettracker.ui.cnc.*

import android.graphics.Bitmap
import com.kkc.sheettracker.ui.viewer.XilogPreviewTarget
import android.graphics.BitmapFactory
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import com.kkc.sheettracker.ui.components.bounceClick
import androidx.compose.ui.graphics.vector.ImageVector
import com.kkc.sheettracker.ui.components.icons.DashboardSheetMiscIcon
import com.kkc.sheettracker.ui.components.icons.DashboardSheetRemakeIcon
import com.kkc.sheettracker.ui.components.icons.DashboardSheetStackIcon
import com.kkc.sheettracker.ui.components.ScrollShadowBleed
import com.kkc.sheettracker.ui.components.scrollShadowBleed
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Description
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kkc.sheettracker.data.AppStateFeatureFlags
import com.kkc.sheettracker.data.unified.UnifiedMetadataEngine
import com.kkc.sheettracker.data.AppStateStore
import com.kkc.sheettracker.data.AssemblyScanCoordinator
import com.kkc.sheettracker.data.AssemblyStateStore
import com.kkc.sheettracker.data.HardwoodsProgressStore
import com.kkc.sheettracker.data.HardwoodsScanCoordinator
import com.kkc.sheettracker.data.JobRepository
import com.kkc.sheettracker.data.ProgressStore
import com.kkc.sheettracker.data.ScanCoordinator
import com.kkc.sheettracker.data.SpecialtyStateStore
import com.kkc.sheettracker.data.models.AssemblyJobCard
import com.kkc.sheettracker.data.models.DashboardFlaggedSheetItem
import com.kkc.sheettracker.data.models.DashboardRecentMaterialItem
import com.kkc.sheettracker.data.models.DashboardUiModel
import com.kkc.sheettracker.data.models.HardwoodJob

import com.kkc.sheettracker.data.models.HardwoodScanState
import com.kkc.sheettracker.data.models.HardwoodStatusCounts
import com.kkc.sheettracker.data.models.JobMaterialKey
import com.kkc.sheettracker.data.models.MaterialUiModel
import com.kkc.sheettracker.data.models.ScanStatus
import com.kkc.sheettracker.data.models.SheetStatus
import com.kkc.sheettracker.data.models.SheetStatusKey
import com.kkc.sheettracker.data.models.SheetStatusSnapshot
import com.kkc.sheettracker.data.models.StatusCounts
import com.kkc.sheettracker.data.models.SpecialtyJob
import com.kkc.sheettracker.data.models.SpecialtyScanState
import com.kkc.sheettracker.ui.components.LocalLowEndMode
import com.kkc.sheettracker.ui.components.ProgressPill
import com.kkc.sheettracker.ui.components.emptyProgressSegmentColor
import com.kkc.sheettracker.ui.components.ProgressState
import com.kkc.sheettracker.ui.theme.KKCThemeColors
import com.kkc.sheettracker.ui.theme.LocalKKCIsDarkTheme
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

enum class UnifiedModeDashboardMode {
    CNC,
    HARDWOODS,
    ASSEMBLY,
    SPECIALTY
}

// modeSwitcher is intentionally CNC/Hardwoods-only (product decision, Flexible Mode's
// Dashboard switcher never offers Assembly/Specialty) — do not add it to those variants.
sealed interface UnifiedModeDashboardSpec {
    data class Cnc(
        val scanCoordinator: ScanCoordinator,
        val appStateStore: AppStateStore,
        val jobRepository: JobRepository,
        val progressStore: ProgressStore,
        val appStateFlags: AppStateFeatureFlags,
        val onNavigateToJobs: () -> Unit,
        val onOpenSheet: (jobFolderName: String, pdfFilename: String, page: Int) -> Unit,
        /** [machineId] is the CNC holding the card's loaded sheet, so the viewer can follow its running mix. */
        val onOpenLoadedSheet: (jobFolderName: String, pdfFilename: String, page: Int, machineId: String?) -> Unit =
            { job, pdf, page, _ -> onOpenSheet(job, pdf, page) },
        val modeSwitcher: (@Composable RowScope.() -> Unit)? = null,
        /** Opens one job's detail from the "Jobs in progress" list; null falls back to the Jobs tab. */
        val onOpenJob: ((jobFolderName: String) -> Unit)? = null
    ) : UnifiedModeDashboardSpec

    data class Hardwoods(
        val scanCoordinator: HardwoodsScanCoordinator,
        val progressStore: HardwoodsProgressStore,
        val liveEngine: UnifiedMetadataEngine,
        val onOpenJob: (HardwoodJob) -> Unit,
        val modeSwitcher: (@Composable RowScope.() -> Unit)? = null
    ) : UnifiedModeDashboardSpec

    data class Assembly(
        val scanCoordinator: AssemblyScanCoordinator,
        val assemblyStateStore: AssemblyStateStore,
        val cncProgressStore: ProgressStore,
        val hardwoodsProgressStore: HardwoodsProgressStore,
        val specialtyStateStore: SpecialtyStateStore,
        val onOpenJob: (String) -> Unit
    ) : UnifiedModeDashboardSpec

    data class Specialty(
        val specialtyStateStore: SpecialtyStateStore,
        val onNavigateToJobs: () -> Unit,
        val onOpenJob: (String) -> Unit
    ) : UnifiedModeDashboardSpec
}

@Composable
fun UnifiedModeDashboardScreen(spec: UnifiedModeDashboardSpec) {
    when (spec) {
        is UnifiedModeDashboardSpec.Cnc -> CncDashboardContent(
            scanCoordinator = spec.scanCoordinator,
            appStateStore = spec.appStateStore,
            jobRepository = spec.jobRepository,
            progressStore = spec.progressStore,
            appStateFlags = spec.appStateFlags,
            onNavigateToJobs = spec.onNavigateToJobs,
            onOpenSheet = spec.onOpenSheet,
            onOpenLoadedSheet = spec.onOpenLoadedSheet,
            modeSwitcher = spec.modeSwitcher,
            onOpenJob = spec.onOpenJob ?: { _ -> spec.onNavigateToJobs() }
        )
        is UnifiedModeDashboardSpec.Hardwoods -> HardwoodsDashboardContent(
            scanCoordinator = spec.scanCoordinator,
            progressStore = spec.progressStore,
            liveEngine = spec.liveEngine,
            onOpenJob = spec.onOpenJob,
            modeSwitcher = spec.modeSwitcher
        )
        is UnifiedModeDashboardSpec.Assembly -> AssemblyDashboardContent(
            scanCoordinator = spec.scanCoordinator,
            assemblyStateStore = spec.assemblyStateStore,
            cncProgressStore = spec.cncProgressStore,
            hardwoodsProgressStore = spec.hardwoodsProgressStore,
            specialtyStateStore = spec.specialtyStateStore,
            onOpenJob = spec.onOpenJob
        )
        is UnifiedModeDashboardSpec.Specialty -> SpecialtyDashboardContent(
            specialtyStateStore = spec.specialtyStateStore,
            onNavigateToJobs = spec.onNavigateToJobs,
            onOpenJob = spec.onOpenJob
        )
    }
}

@Composable
private fun CncDashboardContent(
    scanCoordinator: ScanCoordinator,
    appStateStore: AppStateStore,
    jobRepository: JobRepository,
    progressStore: ProgressStore,
    appStateFlags: AppStateFeatureFlags,
    onNavigateToJobs: () -> Unit,
    onOpenSheet: (jobFolderName: String, pdfFilename: String, page: Int) -> Unit,
    onOpenLoadedSheet: (jobFolderName: String, pdfFilename: String, page: Int, machineId: String?) -> Unit,
    modeSwitcher: (@Composable RowScope.() -> Unit)? = null,
    onOpenJob: (jobFolderName: String) -> Unit = { onNavigateToJobs() }
) {
    val scanState by scanCoordinator.state.collectAsState()
    val dashboard by appStateStore.dashboardUiModel.collectAsState()
    val cncProjection by appStateStore.cncProjection.collectAsState()
    val cncMarks = rememberCncMachineMarks(appStateStore)
    val appUiState by appStateStore.uiState.collectAsState()
    val appFlags = appStateFlags.snapshot()
    val lowEnd = LocalLowEndMode.current
    var showBadList by rememberSaveable { mutableStateOf(false) }
    var showSkippedList by rememberSaveable { mutableStateOf(false) }

    // Built on demand only while a dialog is open — the full per-sheet snapshot map is already
    // maintained for Job Browser/Detail, so this is a cheap filter rather than a fresh derivation.
    val sheetStatusSnapshots by appStateStore.sheetStatusSnapshots.collectAsState()
    val materialUiModels by appStateStore.materialUiModels.collectAsState()
    val badItems = remember(showBadList, sheetStatusSnapshots, materialUiModels) {
        if (!showBadList) emptyList() else flaggedSheetItems(sheetStatusSnapshots, materialUiModels, SheetStatus.HAS_BAD_PARTS)
    }
    val skippedItems = remember(showSkippedList, sheetStatusSnapshots, materialUiModels) {
        if (!showSkippedList) emptyList() else flaggedSheetItems(sheetStatusSnapshots, materialUiModels, SheetStatus.SKIPPED)
    }

    LaunchedEffect(appFlags.dashboardEnabled, scanState.snapshot.generation, appUiState.scanGeneration, appUiState.progressVersion) {
        if (appFlags.dashboardEnabled) {
            appStateStore.requestRecompute()
        }
    }

    val widgets = remember(dashboard) { buildCncDashboardWidgets(dashboard) }
    val nonRecentWidgets = remember(widgets) {
        widgets.filterNot { widget ->
            widget is DashboardWidgetModel.RecentItemsBlock && widget.key == "cnc-recents"
        }
    }

    val hasLoadedOnce = appUiState.lastUpdatedAt > 0L

    // Same index (plus live overlay) the Jobs board reads, built off the main thread.
    val jobsInProgress by produceState(
        initialValue = emptyList<DashboardJobProgressRow>(),
        dashboard,
        appUiState.progressVersion,
        scanState.snapshot.generation
    ) {
        value = withContext(Dispatchers.IO) {
            buildCncJobsInProgress(scanCoordinator.unifiedEngine.getCachedJobInfos()) { folder, canonicalTotal ->
                progressStore.getIndexJobStatusCountsOrNull(folder, canonicalTotal)
            }
        }
    }

    DashboardShell(
        title = "Dashboard",
        subtitle = "CNC",
        loading = false,
        errorMessage = scanState.errorMessage ?: appUiState.errorMessage,
        emptyMessage = "No CNC dashboard widgets are available yet.",
        hasContent = widgets.isNotEmpty(),
        topBarActions = { modeSwitcher?.invoke(this) }
    ) {
        DashboardWidgetRenderer(
            widgets = nonRecentWidgets,
            onStatAction = {
                when (it) {
                    DashboardStatAction.BAD_PARTS -> showBadList = true
                    DashboardStatAction.SKIPPED -> showSkippedList = true
                }
            },
            onAlertAction = { showBadList = true }
        )
        // "Working now": materials on/through the CNCs plus open remake and misc materials, in one row.
        CncRecentMaterialsSection(
            items = dashboard.recentInProgressMaterials,
            hasLoadedOnce = hasLoadedOnce,
            jobRepository = jobRepository,
            onOpenSheet = onOpenSheet,
            cncProjection = cncProjection,
            cncMarks = cncMarks,
            onOpenLoadedSheet = onOpenLoadedSheet,
            remakeItems = dashboard.incompleteRemakeMaterials,
            miscItems = dashboard.incompleteMiscMaterials,
            readyJobsBasePath = scanState.snapshot.basePath,
        )
        JobsInProgressSection(
            rows = jobsInProgress,
            hasLoadedOnce = hasLoadedOnce,
            onOpenJob = onOpenJob,
            onNavigateToJobs = onNavigateToJobs
        )
    }

    if (showBadList) {
        DashboardFlagSheetDialog(
            title = "Bad Parts Sheets",
            items = badItems,
            onDismiss = { showBadList = false },
            onOpen = { item -> onOpenSheet(item.jobFolderName, item.pdfFilename, item.sheetPage) },
            onResolve = { item ->
                progressStore.resolveBadPartsOnSheet(
                    item.jobFolderName,
                    item.pdfFilename,
                    item.sheetPage,
                    item.fileFingerprint
                )
            },
            showResolve = true
        )
    }

    if (showSkippedList) {
        DashboardFlagSheetDialog(
            title = "Skipped Sheets",
            items = skippedItems,
            onDismiss = { showSkippedList = false },
            onOpen = { item -> onOpenSheet(item.jobFolderName, item.pdfFilename, item.sheetPage) },
            onResolve = {},
            showResolve = false
        )
    }
}

@Composable
internal fun CncRecentMaterialsSection(
    items: List<DashboardRecentMaterialItem>,
    hasLoadedOnce: Boolean,
    jobRepository: JobRepository,
    onOpenSheet: (jobFolderName: String, pdfFilename: String, page: Int) -> Unit,
    cncProjection: CncAppStateProjection = CncAppStateProjection(),
    cncMarks: List<Pair<String, CncSheetMarks>> = emptyList(),
    onOpenLoadedSheet: (jobFolderName: String, pdfFilename: String, page: Int, machineId: String?) -> Unit =
        { job, pdf, page, _ -> onOpenSheet(job, pdf, page) },
    remakeItems: List<DashboardRecentMaterialItem> = emptyList(),
    miscItems: List<DashboardRecentMaterialItem> = emptyList(),
    readyJobsBasePath: String = "",
) {
    val presentation = remember(items, cncProjection, cncMarks) { projectCncDashboard(items, cncProjection, cncMarks) }
    val hasTagged = remakeItems.isNotEmpty() || miscItems.isNotEmpty()
    // A card drawn from the program's code opens that same code preview full screen when tapped.
    var codePreview by remember { mutableStateOf<XilogPreviewTarget?>(null) }
    codePreview?.let { LoadedProgramFullScreen(it, readyJobsBasePath, onDismiss = { codePreview = null }) }
    DashboardSurfaceCard {
        DashboardSectionHeader(
            title = "Working now",
            subtitle = workingNowSubtitle(presentation.rows.size, remakeItems.size, miscItems.size),
            icon = DashboardSheetStackIcon
        )
        // No animateContentSize: it always clipToBounds(), which cuts the material cards'
        // shadows and defeats scrollShadowBleed below.
        Box {
            when {
                !hasLoadedOnce && presentation.rows.isEmpty() -> {
                    Row(
                        modifier = Modifier
                            .scrollShadowBleed()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = ScrollShadowBleed),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CncRecentMaterialCard(item = null, thumbnail = null, onClick = {})
                    }
                }
                presentation.rows.isEmpty() && !hasTagged -> {
                    Text(
                        "Nothing is in progress right now.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                else -> {
                    Row(
                        modifier = Modifier
                            .scrollShadowBleed()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = ScrollShadowBleed),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        presentation.rows.forEach { row ->
                            if (row is CncDashboardRow.Unknown) {
                                UnknownLoadedProgramCard(row, onOpenCode = { codePreview = it })
                                return@forEach
                            }
                            val materialRow = row as CncDashboardRow.Material
                            val item = materialRow.item
                            key(item.jobFolderName, item.pdfFilename, materialRow.openPage, materialRow.pill?.dashboardText) {
                                // No sheet image to show for a file loaded on a CNC: use the CNC's Xilog top view.
                                val dark = LocalKKCIsDarkTheme.current
                                val loadedMachine = cncMachineForPill(materialRow.pill?.machine)
                                val loadedProgram = loadedMachine?.let { machine ->
                                    cncMarks.firstOrNull { cncMachineForRow(it.first).id == machine.id }
                                        ?.second?.loaded.let { it as? CncLoadedMark.Matched }?.name
                                }
                                val picture by produceState<Pair<Bitmap?, LoadedProgramImage?>>(
                                    initialValue = null to null,
                                    item.jobFolderName,
                                    item.pdfFilename,
                                    item.thumbnailPath,
                                    item.thumbnailJxlPath,
                                    item.hasPdf,
                                    item.nextIncompletePage,
                                    loadedMachine?.id,
                                    loadedProgram,
                                    dark
                                ) {
                                    val sheetImage = withContext(Dispatchers.IO) {
                                        loadRecentMaterialThumbnail(jobRepository, item)
                                    }
                                    value = sheetImage to null
                                    if (sheetImage == null && loadedMachine != null && loadedProgram != null) {
                                        val code = loadLoadedProgramImage(loadedMachine, listOf(item.jobFolderName),
                                            item.materialName, loadedProgram, dark)
                                        value = code?.bitmap to code
                                    }
                                }
                                val codeImage = picture.second
                                CncRecentMaterialCard(
                                    item = item,
                                    thumbnail = picture.first,
                                    pill = materialRow.pill,
                                    onClick = {
                                        val pill = materialRow.pill
                                        if (codeImage != null) {
                                            codePreview = codeImage.target
                                        } else if (pill != null) {
                                            val machineId = when (pill.machine) {
                                                CncPillMachine.RED -> CncMachines.scm.id
                                                CncPillMachine.BLUE -> CncMachines.scmNew.id
                                                null -> null
                                            }
                                            onOpenLoadedSheet(item.jobFolderName, item.pdfFilename, materialRow.openPage, machineId)
                                        } else {
                                            onOpenSheet(item.jobFolderName, item.pdfFilename, materialRow.openPage)
                                        }
                                    }
                                )
                            }
                        }
                        // Open remake and misc materials share the row, after what is on the machines.
                        remakeItems.forEach { item ->
                            key("remake", item.jobFolderName, item.pdfFilename) {
                                TaggedWorkingNowCard(
                                    item = item,
                                    jobRepository = jobRepository,
                                    accentColor = KKCThemeColors.statusColors.remakeBg,
                                    thumbnailContentDescription = "Remake material preview",
                                    progressAnimationLabel = "remakeProgress",
                                    onOpenSheet = onOpenSheet
                                )
                            }
                        }
                        miscItems.forEach { item ->
                            key("misc", item.jobFolderName, item.pdfFilename) {
                                TaggedWorkingNowCard(
                                    item = item,
                                    jobRepository = jobRepository,
                                    accentColor = KKCThemeColors.statusColors.miscBg,
                                    thumbnailContentDescription = "Miscellaneous material preview",
                                    progressAnimationLabel = "miscProgress",
                                    onOpenSheet = onOpenSheet
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Three Working-now cards fit across a portrait tablet (~824dp) without scrolling. */
private val WorkingNowCardWidth = 236.dp

/** A file loaded on a CNC that matches no sheet: text, plus the CNC's own top view once it loads. */
@Composable
private fun UnknownLoadedProgramCard(row: CncDashboardRow.Unknown, onOpenCode: (XilogPreviewTarget) -> Unit) {
    val dark = LocalKKCIsDarkTheme.current
    val machine = remember(row.machine) { cncMachineForRow(row.machine) }
    val preview by produceState<LoadedProgramImage?>(null, machine.id, row.name, row.jobHints, dark) {
        value = if (row.jobHints.isEmpty()) null else loadLoadedProgramImage(machine, row.jobHints, null, row.name, dark)
    }
    Column(Modifier.width(WorkingNowCardWidth).padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        preview?.let { loaded ->
            Image(
                bitmap = loaded.bitmap.asImageBitmap(),
                contentDescription = "Loaded program preview",
                modifier = Modifier
                    .fillMaxWidth()
                    .height(120.dp)
                    .background(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.shapes.medium)
                    .clickable { onOpenCode(loaded.target) },
                contentScale = ContentScale.Fit
            )
        }
        Text(listOfNotNull(row.machine, row.name).joinToString(" · "), style = MaterialTheme.typography.titleMedium)
        Text(if (row.running) "Running" else "Loaded · idle",
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

internal fun workingNowSubtitle(machineRows: Int, remakes: Int, misc: Int): String? {
    val parts = buildList {
        if (machineRows > 0) add("$machineRows material${if (machineRows == 1) "" else "s"}")
        if (remakes > 0) add("$remakes remake${if (remakes == 1) "" else "s"}")
        if (misc > 0) add("$misc misc item${if (misc == 1) "" else "s"}")
    }
    return parts.takeIf { it.isNotEmpty() }?.joinToString(" · ")
}

@Composable
private fun TaggedWorkingNowCard(
    item: DashboardRecentMaterialItem,
    jobRepository: JobRepository,
    accentColor: androidx.compose.ui.graphics.Color,
    thumbnailContentDescription: String,
    progressAnimationLabel: String,
    onOpenSheet: (jobFolderName: String, pdfFilename: String, page: Int) -> Unit
) {
    val thumbnail by produceState<Bitmap?>(
        initialValue = null,
        item.jobFolderName,
        item.pdfFilename,
        item.thumbnailPath,
        item.thumbnailJxlPath,
        item.hasPdf,
        item.nextIncompletePage
    ) {
        value = withContext(Dispatchers.IO) {
            loadRecentMaterialThumbnail(jobRepository, item)
        }
    }
    TaggedMaterialCard(
        item = item,
        accentColor = accentColor,
        thumbnailContentDescription = thumbnailContentDescription,
        progressAnimationLabel = progressAnimationLabel,
        thumbnail = thumbnail,
        onClick = { onOpenSheet(item.jobFolderName, item.pdfFilename, item.nextIncompletePage) }
    )
}

/**
 * CNC jobs that still have open sheets, in production order. Rows only, never the whole board:
 * the Jobs tab stays the full board ("All jobs").
 */
@Composable
private fun JobsInProgressSection(
    rows: List<DashboardJobProgressRow>,
    hasLoadedOnce: Boolean,
    onOpenJob: (String) -> Unit,
    onNavigateToJobs: () -> Unit
) {
    if (hasLoadedOnce && rows.isEmpty()) {
        TextButton(onClick = onNavigateToJobs) { Text("View All Jobs") }
        return
    }
    DashboardSurfaceCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            DashboardSectionHeader(
                title = "Jobs in progress",
                subtitle = if (rows.isEmpty()) null else "${rows.size} with sheets left · production order",
                icon = com.kkc.sheettracker.ui.components.icons.NavJobsSelected,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = onNavigateToJobs) { Text("All jobs") }
        }
        Column {
            rows.forEach { row ->
                key(row.folderName) {
                    JobProgressRow(row = row, onClick = { onOpenJob(row.folderName) })
                }
            }
        }
    }
}

@Composable
private fun JobProgressRow(row: DashboardJobProgressRow, onClick: () -> Unit) {
    Column {
        androidx.compose.material3.HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(60.dp)
                .clickable(onClick = onClick),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            row.lineupPosition?.let { pos ->
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .background(MaterialTheme.colorScheme.primary, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        pos.toString(),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                }
            }
            Text(
                row.jobNumber,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                modifier = Modifier.width(64.dp)
            )
            Text(
                row.jobName,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            LinearProgressIndicator(
                progress = { row.fraction },
                modifier = Modifier
                    .width(170.dp)
                    .height(10.dp),
                color = KKCThemeColors.statusColors.completeBg,
                trackColor = emptyProgressSegmentColor(),
                drawStopIndicator = {}
            )
            Text(
                "${row.complete}/${row.total}",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
            Text(
                "${row.left} left",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun TaggedMaterialCard(
    item: DashboardRecentMaterialItem?,
    accentColor: androidx.compose.ui.graphics.Color,
    thumbnailContentDescription: String,
    progressAnimationLabel: String,
    thumbnail: Bitmap?,
    onClick: () -> Unit
) {
    val lowEnd = LocalLowEndMode.current
    val tileShape = DashboardSurfaceDefaults.sectionShape
    DashboardSurfaceCard(
        modifier = Modifier
            .width(WorkingNowCardWidth)
            .bounceClick(onClick = onClick)
            .border(width = 2.dp, color = accentColor, shape = tileShape),
        shape = tileShape,
        contentPadding = PaddingValues(12.dp)
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(120.dp)
                    .background(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.shapes.medium),
                contentAlignment = Alignment.Center
            ) {
                if (thumbnail != null) {
                    Image(
                        bitmap = thumbnail.asImageBitmap(),
                        contentDescription = thumbnailContentDescription,
                        modifier = Modifier.fillMaxWidth(),
                        contentScale = ContentScale.Fit
                    )
                } else {
                    androidx.compose.material3.Icon(
                        Icons.Default.Description,
                        contentDescription = "Description icon",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Text(
                item?.materialName ?: " ",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = accentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                item?.let { "${it.jobFolderName} • Next sheet ${it.nextIncompletePage}" } ?: " ",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    item?.let { "${it.counts.complete}/${it.counts.total} complete" } ?: " ",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                ProgressPill(
                    done = item?.counts?.complete ?: 0,
                    total = item?.counts?.total ?: 0,
                    state = ProgressState.from(item?.counts?.complete ?: 0, item?.counts?.total ?: 0)
                )
            }
            val fraction = item?.completionFraction?.coerceIn(0f, 1f) ?: 0f
            val animSpec = if (lowEnd.animationsDisabled) {
                androidx.compose.animation.core.snap<Float>()
            } else {
                androidx.compose.animation.core.spring(
                    stiffness = androidx.compose.animation.core.Spring.StiffnessLow,
                    dampingRatio = androidx.compose.animation.core.Spring.DampingRatioNoBouncy
                )
            }
            val animatedFraction by androidx.compose.animation.core.animateFloatAsState(
                targetValue = fraction,
                animationSpec = animSpec,
                label = progressAnimationLabel
            )
            LinearProgressIndicator(
                progress = { animatedFraction },
                modifier = Modifier.fillMaxWidth(),
                color = accentColor,
                trackColor = com.kkc.sheettracker.ui.components.tintedProgressTrackColor(accentColor)
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                DashboardAccentPill(
                    item?.let { "C ${it.counts.complete}" } ?: "C",
                    if (item != null) DashboardAccent.SUCCESS else DashboardAccent.NEUTRAL
                )
                DashboardAccentPill(
                    item?.let { "B ${it.counts.bad}" } ?: "B",
                    if (item != null) DashboardAccent.DANGER else DashboardAccent.NEUTRAL
                )
                DashboardAccentPill(
                    item?.let { "S ${it.counts.skipped}" } ?: "S",
                    if (item != null) DashboardAccent.WARNING else DashboardAccent.NEUTRAL
                )
                DashboardAccentPill(
                    item?.let { "R ${it.counts.notStarted}" } ?: "R",
                    if (item != null) DashboardAccent.INFO else DashboardAccent.NEUTRAL
                )
            }
        }
    }
}

private fun flaggedSheetItems(
    snapshots: Map<SheetStatusKey, SheetStatusSnapshot>,
    materials: Map<JobMaterialKey, MaterialUiModel>,
    status: SheetStatus
): List<DashboardFlaggedSheetItem> {
    return snapshots.entries
        .filter { it.value.status == status }
        .map { (key, snapshot) ->
            val materialName = materials[JobMaterialKey(key.jobFolderName, key.pdfFilename)]?.materialName
                ?: key.pdfFilename
            DashboardFlaggedSheetItem(
                jobFolderName = key.jobFolderName,
                materialName = materialName,
                pdfFilename = key.pdfFilename,
                fileFingerprint = key.fileFingerprint,
                sheetPage = key.page,
                committedBadCount = snapshot.committedBadCount,
                hasDraftBadParts = snapshot.hasDraftBadParts
            )
        }
        .sortedBy { "${it.jobFolderName}|${it.materialName}|${it.sheetPage}" }
}

private fun loadRecentMaterialThumbnail(
    jobRepository: JobRepository,
    item: DashboardRecentMaterialItem
): Bitmap? {
    if (!item.hasPdf) {
        val anchor = jobRepository.getPdfFile(item.jobFolderName, item.pdfFilename)
        return loadCncSidecarBitmap(anchor, null, item.thumbnailJxlPath, maxWidth = 520, maxHeight = 420)
    }
    val relativeOrAbsolute = item.thumbnailPath?.trim().orEmpty()
    if (relativeOrAbsolute.isNotBlank()) {
        val sidecarThumb = try {
            val pdfFile = jobRepository.getPdfFile(item.jobFolderName, item.pdfFilename)
            val thumbFile = if (File(relativeOrAbsolute).isAbsolute) {
                File(relativeOrAbsolute)
            } else {
                File(pdfFile.parentFile, relativeOrAbsolute)
            }
            if (thumbFile.exists() && thumbFile.isFile) {
                BitmapFactory.decodeFile(thumbFile.absolutePath)
            } else {
                null
            }
        } catch (_: Exception) {
            null
        }
        if (sidecarThumb != null) return sidecarThumb
    }
    return renderPdfThumbnail(jobRepository, item)
}

private fun renderPdfThumbnail(
    jobRepository: JobRepository,
    item: DashboardRecentMaterialItem
): Bitmap? {
    return try {
        val pdfFile = jobRepository.getPdfFile(item.jobFolderName, item.pdfFilename)
        val fd = ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY)
        val renderer = PdfRenderer(fd)
        if (renderer.pageCount <= 0) {
            renderer.close()
            fd.close()
            return null
        }
        val pageIndex = (item.nextIncompletePage - 1).coerceIn(0, renderer.pageCount - 1)
        val page = renderer.openPage(pageIndex)
        val maxWidth = 520
        val scale = maxWidth.toFloat() / page.width.toFloat()
        val outWidth = (page.width * scale).toInt().coerceAtLeast(1)
        val outHeight = (page.height * scale).toInt().coerceAtLeast(1)
        val bitmap = Bitmap.createBitmap(outWidth, outHeight, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(android.graphics.Color.WHITE)
        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
        page.close()
        renderer.close()
        fd.close()
        bitmap
    } catch (_: Exception) {
        null
    }
}

@Composable
private fun CncRecentMaterialCard(
    item: DashboardRecentMaterialItem?,
    thumbnail: Bitmap?,
    onClick: () -> Unit,
    pill: CncPill? = null,
) {
    val lowEnd = LocalLowEndMode.current
    val tileAccent = item?.let { recentMaterialAccent(it.counts) } ?: DashboardAccent.NEUTRAL
    val tileShape = DashboardSurfaceDefaults.sectionShape
    DashboardSurfaceCard(
        modifier = Modifier
            .width(WorkingNowCardWidth)
            .bounceClick(onClick = onClick)
            .border(
                width = 1.dp,
                color = DashboardSurfaceDefaults.outlineColor(tileAccent).copy(alpha = 0.45f),
                shape = tileShape
            ),
        accent = tileAccent,
        shape = tileShape,
        contentPadding = PaddingValues(12.dp)
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            pill?.let { CncStatusPill(it, placement = CncPillPlacement.DASHBOARD) }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(120.dp)
                    .background(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.shapes.medium),
                contentAlignment = Alignment.Center
            ) {
                if (thumbnail != null) {
                    Image(
                        bitmap = thumbnail.asImageBitmap(),
                        contentDescription = "Recent material preview",
                        modifier = Modifier.fillMaxWidth(),
                        contentScale = ContentScale.Fit
                    )
                } else {
                    androidx.compose.material3.Icon(
                        Icons.Default.Description,
                        contentDescription = "Description icon",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Text(
                item?.materialName ?: " ",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
            Text(
                item?.let { "${it.jobFolderName} • ${if (pill == null) "Next sheet" else "Sheet"} ${it.nextIncompletePage}" } ?: " ",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    item?.let { "${it.counts.complete}/${it.counts.total} complete" } ?: " ",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                ProgressPill(
                    done = item?.counts?.complete ?: 0,
                    total = item?.counts?.total ?: 0,
                    state = if (item != null && item.counts.skipped >= item.counts.total && item.counts.total > 0) {
                        ProgressState.SKIPPED
                    } else {
                        ProgressState.from(item?.counts?.complete ?: 0, item?.counts?.total ?: 0)
                    }
                )
            }
            val fraction = item?.completionFraction?.coerceIn(0f, 1f) ?: 0f
            val animSpec = if (lowEnd.animationsDisabled) {
                androidx.compose.animation.core.snap<Float>()
            } else {
                androidx.compose.animation.core.spring(
                    stiffness = androidx.compose.animation.core.Spring.StiffnessLow,
                    dampingRatio = androidx.compose.animation.core.Spring.DampingRatioNoBouncy
                )
            }
            val animatedFraction by androidx.compose.animation.core.animateFloatAsState(
                targetValue = fraction,
                animationSpec = animSpec,
                label = "recentProgress"
            )
            LinearProgressIndicator(
                progress = { animatedFraction },
                modifier = Modifier.fillMaxWidth(),
                color = KKCThemeColors.statusColors.completeBorder,
                trackColor = emptyProgressSegmentColor()
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                DashboardAccentPill(
                    item?.let { "C ${it.counts.complete}" } ?: "C",
                    if (item != null) DashboardAccent.SUCCESS else DashboardAccent.NEUTRAL
                )
                DashboardAccentPill(
                    item?.let { "B ${it.counts.bad}" } ?: "B",
                    if (item != null) DashboardAccent.DANGER else DashboardAccent.NEUTRAL
                )
                DashboardAccentPill(
                    item?.let { "S ${it.counts.skipped}" } ?: "S",
                    if (item != null) DashboardAccent.WARNING else DashboardAccent.NEUTRAL
                )
                DashboardAccentPill(
                    item?.let { "R ${it.counts.notStarted}" } ?: "R",
                    if (item != null) DashboardAccent.INFO else DashboardAccent.NEUTRAL
                )
            }
        }
    }
}

private fun recentMaterialAccent(counts: StatusCounts): DashboardAccent = when {
    counts.bad > 0 -> DashboardAccent.DANGER
    counts.skipped > 0 -> DashboardAccent.WARNING
    counts.complete > 0 -> DashboardAccent.INFO
    else -> DashboardAccent.NEUTRAL
}

@Composable
private fun HardwoodsDashboardContent(
    scanCoordinator: HardwoodsScanCoordinator,
    progressStore: HardwoodsProgressStore,
    liveEngine: UnifiedMetadataEngine,
    onOpenJob: (HardwoodJob) -> Unit,
    modeSwitcher: (@Composable RowScope.() -> Unit)? = null
) {
    val scanState by scanCoordinator.state.collectAsState()
    val engine = liveEngine
    // Lightweight: use cache_index progress, no getHardwoodsSnapshot() needed
    val jobInfos = engine.getCachedJobInfos()
    val totalCounts = remember(jobInfos) {
        jobInfos.fold(HardwoodStatusCounts()) { acc, info ->
            val hw = engine.getProgressFromIndex(info.folderName)?.hardwoods
            if (hw != null) {
                HardwoodStatusCounts(
                    totalPieces = acc.totalPieces + hw.totalPieces,
                    donePieces = acc.donePieces + hw.donePieces,
                    badPieces = acc.badPieces + hw.badPieces,
                    skippedPieces = acc.skippedPieces + hw.skippedPieces
                )
            } else acc
        }
    }
    val recentJobs = remember(jobInfos) {
        jobInfos.take(6).map { info ->
            DashboardProgressItemModel(
                id = info.folderName,
                title = info.jobNumber.ifBlank { info.folderName },
                subtitle = info.folderName,
                supportingText = null,
                accent = DashboardAccent.INFO
            )
        }
    }
    val widgets = remember(jobInfos, totalCounts, recentJobs) {
        buildHardwoodsDashboardWidgets(
            totalJobs = jobInfos.size,
            totalCounts = totalCounts,
            recentJobs = recentJobs
        )
    }
    DashboardShell(
        title = "Hardwoods Dashboard",
        subtitle = "Hardwoods",
        loading = scanState.status == ScanStatus.LOADING,
        errorMessage = scanState.errorMessage,
        emptyMessage = "No hardwood jobs are available yet.",
        hasContent = jobInfos.isNotEmpty(),
        topBarActions = { modeSwitcher?.invoke(this) }
    ) {
        DashboardWidgetRenderer(
            widgets = widgets,
            onItemClick = { item ->
                if (item is DashboardProgressItemModel) {
                    val selected = engine.getCachedJobInfos().find { it.folderName == item.id }
                    if (selected != null) {
                        val hwJob = engine.getHardwoodsSnapshot(selected.folderName)?.job
                            ?: HardwoodJob(selected.folderName, selected.jobNumber, selected.jobName)
                        onOpenJob(hwJob)
                    }
                }
            }
        )
    }
}

@Composable
private fun AssemblyDashboardContent(
    scanCoordinator: AssemblyScanCoordinator,
    assemblyStateStore: AssemblyStateStore,
    cncProgressStore: ProgressStore,
    hardwoodsProgressStore: HardwoodsProgressStore,
    specialtyStateStore: SpecialtyStateStore,
    onOpenJob: (String) -> Unit
) {
    val scanState by scanCoordinator.state.collectAsState()
    val cncProgressVersion by cncProgressStore.progressVersion.collectAsState()
    val hardwoodsProgressVersion by hardwoodsProgressStore.progressVersion.collectAsState()
    val specialtyProgressVersion by specialtyStateStore.progressVersion.collectAsState()
    var cardItems by remember { mutableStateOf<List<AssemblyJobCard>>(emptyList()) }

    LaunchedEffect(scanState.snapshot.generation, cncProgressVersion, hardwoodsProgressVersion) {
        val jobs = withContext(Dispatchers.IO) {
            assemblyStateStore.deriveJobCards()
        }
        cardItems = jobs
    }

    val specialtyJobs = specialtyStateStore.getJobs()
    val specialtySummary = remember(specialtyJobs) {
        SpecialtySummary(
            jobCount = specialtyJobs.size,
            completedItems = specialtyJobs.sumOf { it.completedItems },
            totalItems = specialtyJobs.sumOf { it.totalItems }
        )
    }

    val widgets = remember(cardItems, scanState.status, specialtySummary) {
        buildAssemblyDashboardWidgets(
            cards = cardItems,
            specialtyStatus = scanState.status,
            specialtySummary = specialtySummary,
            totalCabinets = cardItems.size
        )
    }
    DashboardShell(
        title = "Assembly Dashboard",
        subtitle = "Assembly",
        loading = scanState.status == ScanStatus.LOADING,
        errorMessage = scanState.errorMessage,
        emptyMessage = "No assembly jobs are available yet.",
        hasContent = cardItems.isNotEmpty()
    ) {
        DashboardWidgetRenderer(
            widgets = widgets,
            onItemClick = { item ->
                if (item is DashboardProgressItemModel) {
                    onOpenJob(item.id)
                }
            }
        )
    }
}

@Composable
private fun SpecialtyDashboardContent(
    specialtyStateStore: SpecialtyStateStore,
    onNavigateToJobs: () -> Unit,
    onOpenJob: (String) -> Unit
) {
    val scanState by specialtyStateStore.scanState.collectAsState()
    val progressVersion by specialtyStateStore.progressVersion.collectAsState()
    val jobs = remember(scanState.snapshot.generation, progressVersion) { specialtyStateStore.getJobs() }

    val recentJobs = remember(jobs) {
        jobs.take(8).map { job ->
            DashboardProgressItemModel(
                id = job.folderName,
                title = job.jobNumber.ifBlank { job.folderName },
                subtitle = job.folderName,
                accent = DashboardAccent.INFO
            )
        }
    }
    val inProgressItems = remember(jobs) {
        jobs.flatMap { job ->
            job.resolvedItems.mapNotNull { resolved ->
                val totalSteps = resolved.completionByKey.size.coerceAtLeast(1)
                val completedSteps = resolved.completionByKey.values.count { it.completed }
                if (completedSteps <= 0 || completedSteps >= totalSteps) return@mapNotNull null
                DashboardProgressItemModel(
                    id = "${job.folderName}::${resolved.item.id}",
                    title = resolved.item.name,
                    subtitle = job.folderName,
                    supportingText = "$completedSteps/$totalSteps steps complete",
                    accent = DashboardAccent.INFO
                )
            }
        }
    }
    val jobItems = remember(jobs) {
        jobs.map { job ->
            DashboardProgressItemModel(
                id = job.folderName,
                title = job.jobNumber.ifBlank { job.folderName },
                subtitle = job.folderName,
                accent = DashboardAccent.INFO
            )
        }
    }

    val widgets = remember(jobs, recentJobs, jobItems, inProgressItems) {
        buildSpecialtyDashboardWidgets(
            totalJobs = jobs.size,
            totalItems = jobs.sumOf { it.totalItems },
            completedItems = jobs.sumOf { it.completedItems },
            recentJobs = recentJobs,
            jobItems = jobItems,
            inProgressItems = inProgressItems
        )
    }
    DashboardShell(
        title = "Specialty Dashboard",
        subtitle = "Specialty",
        loading = scanState.status == ScanStatus.LOADING,
        errorMessage = scanState.errorMessage,
        emptyMessage = "No specialty jobs are available yet.",
        hasContent = jobs.isNotEmpty() || inProgressItems.isNotEmpty() || recentJobs.isNotEmpty()
    ) {
        DashboardWidgetRenderer(
            widgets = widgets,
            onItemClick = { item ->
                if (item is DashboardProgressItemModel) {
                    onOpenJob(item.subtitle.ifBlank { item.id.substringBefore("::").ifBlank { item.id } })
                }
            },
            onAlertAction = onNavigateToJobs
        )
    }
}

@Composable
private fun DashboardFlagSheetDialog(
    title: String,
    items: List<DashboardFlaggedSheetItem>,
    onDismiss: () -> Unit,
    onOpen: (DashboardFlaggedSheetItem) -> Unit,
    onResolve: (DashboardFlaggedSheetItem) -> Unit,
    showResolve: Boolean
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        },
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (items.isEmpty()) {
                    Text("No sheets currently in this section.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    Text("${items.size} sheet${if (items.size == 1) "" else "s"}")
                    items.take(6).forEach { item ->
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(item.jobFolderName, fontWeight = FontWeight.SemiBold)
                                Text(
                                    "${item.materialName} • Sheet ${item.sheetPage}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                TextButton(onClick = { onOpen(item) }) { Text("Open") }
                                if (showResolve) {
                                    Text(
                                        "Flagged parts: ${item.committedBadCount}",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                    Button(onClick = { onResolve(item) }) { Text("Mark Resolved") }
                                }
                            }
                        }
                    }
                }
            }
        }
    )
}
