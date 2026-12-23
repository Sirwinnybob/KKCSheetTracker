package com.kkc.sheettracker.ui.viewer

import com.kkc.sheettracker.data.mixservice.RenestSheet

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.kkc.sheettracker.data.cnc.CncMachine
import com.kkc.sheettracker.data.AdminSyncConfig
import com.kkc.sheettracker.data.cvjob.CvMaterialTexture
import com.kkc.sheettracker.data.cvjob.loadCvTextureBitmap
import com.kkc.sheettracker.data.mixservice.XilogPreviewException
import com.kkc.sheettracker.data.mixservice.XilogMaterialWindow
import com.kkc.sheettracker.data.mixservice.XilogRepairClient
import com.kkc.sheettracker.data.mixservice.XilogRepairException
import com.kkc.sheettracker.data.mixservice.XilogSheetStart
import com.kkc.sheettracker.data.mixservice.XilogRenestClient
import com.kkc.sheettracker.data.mixservice.XilogTopView
import com.kkc.sheettracker.data.mixservice.XilogTopViewClient
import com.kkc.sheettracker.data.mixorder.placedCorners
import com.kkc.sheettracker.data.models.OcrBoxMetadata
import com.kkc.sheettracker.data.models.Part
import com.kkc.sheettracker.data.models.PartOutlineRing
import com.kkc.sheettracker.ui.components.icons.ViewerExitFullscreenIcon
import com.kkc.sheettracker.ui.components.icons.ViewerFullscreenIcon
import com.kkc.sheettracker.ui.components.rememberCvMaterialTextures
import com.kkc.sheettracker.ui.theme.LocalKKCIsDarkTheme
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import kotlin.math.abs

internal data class XilogPreviewTarget(
    val machine: CncMachine,
    val job: String,
    val material: String,
    val programs: List<String>,
    val cvMaterialName: String? = null,
)

internal data class XilogSheetSelection(
    val dimensions: List<Double>?,
    val parts: List<Part>,
    val selected: Int?,
    /** Sidecar placement rectangles and true outlines in diagram pixels; give the highlight its real shape. */
    val partBoxes: Map<String, List<OcrBoxMetadata>>? = null,
    val partOutlines: Map<String, List<PartOutlineRing?>?>? = null,
    val trackingFile: String = "",
    val page: Int = 0,
    val hasCncPlacement: Boolean = false,
    val badParts: List<Int> = emptyList(),
    /** Any parts picked for a re-nest, not only the ones marked bad. Null where picking is not allowed. */
    val picks: XilogPartPicks? = null,
    val onTap: (Int) -> Unit,
)

@Composable
internal fun XilogTopViewDialog(target: XilogPreviewTarget, readyJobsBasePath: String, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(modifier = Modifier.fillMaxWidth(.95f).fillMaxHeight(.9f), shape = MaterialTheme.shapes.large) {
            XilogPreviewPane(target, Modifier.fillMaxSize().padding(16.dp), readyJobsBasePath, onDismiss = onDismiss)
        }
    }
}

@Composable
internal fun XilogPreviewPane(
    target: XilogPreviewTarget,
    modifier: Modifier = Modifier,
    readyJobsBasePath: String = "",
    sheet: XilogSheetSelection? = null,
    onDismiss: (() -> Unit)? = null,
    selectedProgram: String? = null,
    queuedBadParts: List<Int>? = null,
    remakeSheets: List<RenestSheet>? = emptyList(),
    remakePages: List<com.kkc.sheettracker.data.models.PageMetadata> = emptyList(),
    onRenestStarted: () -> Unit = {},
    onDismissPartDetails: () -> Unit = {},
    onOpenPartReference: (Int) -> Unit = {},
    renestPanel: XilogRenestPanelState? = null,
    editPanel: XilogSheetEditPanelState? = null,
    fullscreen: Boolean = false,
    /** Null where the preview has no fullscreen. */
    onFullscreen: ((Boolean) -> Unit)? = null,
) {
    var dialogProgram by remember(target) { mutableStateOf(target.programs.first()) }
    val program = selectedProgram ?: dialogProgram
    var retry by remember(target) { mutableIntStateOf(0) }
    var materialRetry by remember(target) { mutableIntStateOf(0) }
    var fit by remember(target) { mutableIntStateOf(0) }
    var showMaterial by remember(target.job, target.material) { mutableStateOf(true) }
    var showPaths by remember(target.job, target.material) { mutableStateOf(true) }
    var controlsExpanded by remember(target.job, target.material) { mutableStateOf(false) }
    var requestedMaterial by remember(target, program) { mutableStateOf(showMaterial) }
    val client = remember(target.machine) { XilogTopViewClient(target.machine) }
    val repair = key(target, program) {
        val scope = rememberCoroutineScope()
        remember { XilogRepairReview(XilogRepairClient(target.machine, target.job, target.material, program), scope) }
    }
    val repairView = repair.view
    val edit = editPanel?.review
    val editing = edit != null && (edit.draft != null || edit.busy)
    val canRenest = sheet?.hasCncPlacement == true && sheet.badParts.isNotEmpty()
    val counterpart = target.programs.singleOrNull { !it.equals(program, ignoreCase = true) }
    val placedNumbers = remember(sheet?.parts) {
        sheet?.parts.orEmpty().groupBy { it.number }.values.mapNotNull { choices ->
            choices.singleOrNull()?.takeIf { it.number > 0 && it.width > 0 && it.length > 0 && it.placedCorners() != null }?.number
        }.toSet()
    }
    val base by key(target, program, retry) {
        produceState<Result<XilogTopView>?>(null) {
            value = loadPreview(client, target, program, false, revision = sheet?.hasCncPlacement == true || edit != null)
        }
    }
    val baseView = base?.getOrNull()
    val context = LocalContext.current
    val serverResult by produceState<Result<String?>?>(null, sheet?.hasCncPlacement, context) {
        if (sheet?.hasCncPlacement == true) value = Result.success(AdminSyncConfig.create(context).getServerUrl())
    }
    val server = serverResult?.getOrNull()
    val dismissPartDetails by rememberUpdatedState(onDismissPartDetails)
    val renest = key(target, program, sheet?.trackingFile, sheet?.page, server, baseView?.unit) {
        val scope = rememberCoroutineScope()
        val url = server
        val unit = baseView?.unit
        if (sheet?.hasCncPlacement == true && url != null && unit != null) {
            remember {
                XilogRenestReview(XilogRenestClient(url, target.machine.id, target.job, sheet.trackingFile,
                    sheet.page, program, unit, counterpart), scope, program, onProposal = { dismissPartDetails() })
            }
        } else null
    }
    val reviewView = repairView ?: edit?.view(program) ?: renest?.view
    val material by key(target, program, materialRetry, baseView, requestedMaterial) {
        produceState<Result<XilogTopView>?>(null) {
            if (baseView != null && requestedMaterial) value = loadPreview(client, target, program, true)
        }
    }
    val materialView = material?.getOrNull()
    val view = reviewView ?: if (showMaterial) materialView ?: baseView else baseView
    val stock = view?.stock.takeIf { showMaterial && repairView == null }
    val dark = LocalKKCIsDarkTheme.current
    val library = rememberCvMaterialTextures(readyJobsBasePath.takeIf { showMaterial }.orEmpty(), includeLegacy = false)
    val frontTexture = library.sheetTexture(target.material, back = false, cvMaterialName = target.cvMaterialName)
    val backTexture = library.sheetTexture(target.material, back = true, cvMaterialName = target.cvMaterialName)
    val frontImage = rememberSheetSurface(readyJobsBasePath, target.material, frontTexture)
    val backImage = if (backTexture == frontTexture) frontImage
        else rememberSheetSurface(readyJobsBasePath, target.material, backTexture)
    var retainedFrame by remember(target.machine, target.job, target.material) {
        mutableStateOf<XilogTopView?>(null)
    }
    val currentFrame = remember(view) { view?.withoutMachining() }
    SideEffect { if (currentFrame != null) retainedFrame = currentFrame }
    val surface = (if ((view ?: retainedFrame)?.backFace != null) backImage else frontImage)
        .takeIf { showMaterial }
    val loadingFrame = retainedFrame.takeIf { base == null && surface != null }
    val displayedView = view ?: loadingFrame
    val cutFloor = surface?.cutFloor
    val stockImage by key(stock, dark, cutFloor) {
        produceState<XilogStockImage?>(null) {
            if (stock != null) value = withContext(Dispatchers.Default) { stock.materialLayer(dark, cutFloor) }
        }
    }
    val canLoadDetail = reviewView == null
    var window by remember(target, program, showMaterial, canLoadDetail) { mutableStateOf<XilogMaterialWindow?>(null) }
    var detail by remember(target, program, stock, dark, cutFloor, canLoadDetail) { mutableStateOf<XilogStockImage?>(null) }
    LaunchedEffect(target, program, stock, dark, window, cutFloor, canLoadDetail) {
        val request = window
        if (request == null || !canLoadDetail || materialView == null || stock == null) {
            detail = null
        } else {
            // Keep the previous detail on screen while the next region loads.
            val result = loadPreview(client, target, program, true, request).getOrNull()
            val newStock = result?.stock
            if (newStock != null && newStock.cellSize < stock.cellSize &&
                abs(newStock.origin.x - request.left) < newStock.cellSize &&
                abs(newStock.origin.y - request.top) < newStock.cellSize &&
                result.width == materialView.width && result.height == materialView.height &&
                result.unit == materialView.unit && result.geometry == materialView.geometry) {
                detail = withContext(Dispatchers.Default) { newStock.materialLayer(dark, cutFloor) }
            }
        }
    }
    val canUsePlacements = view?.backFace != null || target.programs.size < 2 || !program.substringBeforeLast('.').endsWith("A", true)
    val areas = remember(view?.width, view?.height, view?.unit, view?.backFace, sheet?.dimensions, sheet?.parts,
        sheet?.partBoxes, sheet?.partOutlines, canUsePlacements, baseView?.movedParts, edit?.draft, edit?.proposed) {
        if (view == null || sheet == null || !canUsePlacements) emptyList()
        else baseView?.movedParts.orEmpty().let { moved ->
            xilogPartAreas(view, sheet.dimensions, sheet.parts, sheet.partBoxes, sheet.partOutlines)
                .movedTo(edit?.places(moved) ?: moved, view)
        }
    }
    val canvasHaze = remember { HazeState() }
    val haptic = LocalHapticFeedback.current
    val picks = sheet?.picks
    val picked = picks?.parts.orEmpty().filter { it in placedNumbers }.sorted()
    // The assistant works on the parts it was sent, so the picks are fixed until its turn is settled.
    val assistantOpen = renest?.proposal != null || renest?.busy == true || renest?.question != null
    val canPick = renestPanel != null && picks != null && sheet.hasCncPlacement && !assistantOpen && repairView == null &&
        edit?.busy != true
    SideEffect { picks?.pickable = if (canPick) placedNumbers else emptySet() }
    LaunchedEffect(renest?.savedTo) { if (renest?.savedTo != null) picks?.clear() }
    BackHandler(enabled = canPick && picked.isNotEmpty() && renestPanel.expanded != true) { picks?.clear() }
    SideEffect {
        edit?.source = {
            val now = client.load(target.job, target.material, edit.program, revision = true)
            val revision = now.sourceSha256 ?: throw XilogRepairException(
                "Update the Mix Service on ${target.machine.displayName} to edit programs.", terminal = true)
            // The program changed since it was drawn here.
            if (program == edit.program && baseView?.sourceSha256 != revision) retry++
            XilogSheetStart(revision, sheet?.takeIf { it.hasCncPlacement }
                ?.let { xilogSheetParts(now, it.dimensions, it.parts) }.orEmpty())
        }
        edit?.marked = { picked }
        edit?.onSaved = {
            picks?.clear()
            retry++
        }
    }
    LaunchedEffect(editPanel, program) { editPanel?.showBack = program != editPanel?.review?.program }
    fun requestTurn(edit: XilogSheetEditReview, number: Int, degrees: Int) {
        if (repair.busy || repair.proposal != null) edit.refuse("Close the overlap repair review before turning a part.")
        // The back face is drawn mirrored, so a left turn there is a right turn on the finishing face.
        else edit.turn(number, if (degrees == 180 || program == edit.program) degrees else 360 - degrees)
    }
    var combining by remember(target, program, sheet?.page) { mutableStateOf(false) }
    fun requestRenest(numbers: List<Int>, runImmediately: Boolean = true,
                      groups: List<RenestSheet> = emptyList(), mode: String = "pack") {
        val revision = baseView?.sourceSha256
        val message = when {
            sheet?.hasCncPlacement != true -> "This sheet needs Cabinet Vision CNC part placement data."
            numbers.size > 256 -> "Select up to 256 parts per remake."
            !placedNumbers.containsAll(numbers) -> "A marked part is missing usable CNC placement data."
            repair.busy || repair.proposal != null -> "Close the overlap repair review before re-nesting."
            editing -> "Save or discard the program edit before re-nesting."
            base?.isFailure == true -> "The CNC preview failed to load. Tap Retry in the preview."
            baseView == null -> "Wait for the CNC preview to finish loading."
            revision == null -> "The CNC did not return a revision. Check the Mix Service update."
            renest == null -> "Connect this tablet to the Hours Tracker server."
            else -> null
        }
        editPanel?.expanded = false
        if (message == null && renest != null && revision != null) {
            renestPanel?.show(renest)
            if (groups.isEmpty()) renest.preview(numbers, revision, runImmediately)
            else renest.combine(groups, revision, mode)
        } else {
            renestPanel?.show(message = message)
        }
    }
    val available = remakeSheets.orEmpty().takeIf {
        it.size > 1 && it.first().page == sheet?.page && it.first().program == program && it.first().partNumbers == sheet.badParts
    }.orEmpty()
    if (combining && available.isNotEmpty()) {
        CombineBadPartsDialog(available, remakePages, onDismiss = { combining = false }, onThisSheet = {
            combining = false
            requestRenest(available.first().partNumbers)
        }) { groups, mode ->
            combining = false
            requestRenest(groups.first().partNumbers, groups = groups, mode = mode)
        }
    }
    LaunchedEffect(queuedBadParts, base, serverResult, canRenest, remakeSheets) {
        if (queuedBadParts != null && remakeSheets != null && (base != null && serverResult != null || !canRenest)) {
            onRenestStarted()
            if (available.isNotEmpty()) combining = true else requestRenest(queuedBadParts)
        }
    }
    Box(modifier.background(MaterialTheme.colorScheme.surfaceVariant), contentAlignment = Alignment.Center) {
        val failure = base?.exceptionOrNull()
        Box(Modifier.fillMaxSize().hazeSource(canvasHaze), contentAlignment = Alignment.Center) {
            when {
                displayedView != null -> key(target.machine, target.job, target.material) {
                    XilogTopViewCanvas(
                        displayedView, renest?.displayedProgram ?: program, fit, stockImage, detail.takeIf { stockImage != null },
                        reviewView != null || showPaths || (stockImage == null && surface == null),
                        areas.takeUnless { renest?.proposal != null }.orEmpty(),
                        sheet?.parts?.firstOrNull { it.number == sheet.selected },
                        onPartTap = sheet?.let { { number -> if (picks?.tapPicks(number) == true) picks.toggle(number) else it.onTap(number) } },
                        pickedParts = picked.toSet(),
                        onPartHold = picks?.takeIf { canPick }?.let { { number ->
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            dismissPartDetails()
                            it.toggle(number)
                        } },
                        surface = surface,
                    ) { if (canLoadDetail) window = it }
                }
                failure != null -> Column(Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(failure.message.orEmpty())
                    TextButton(onClick = { retry++ }) { Text("Retry") }
                }
                else -> CircularProgressIndicator(Modifier.semantics { contentDescription = "Loading program preview" })
            }
            if (loadingFrame != null && view == null) {
                CircularProgressIndicator(Modifier.semantics { contentDescription = "Loading program preview" })
            }
            if (view != null && reviewView == null && showMaterial && stockImage == null && surface == null && material?.isFailure != true) {
                CircularProgressIndicator(Modifier.semantics { contentDescription = "Loading material preview" })
            }
        }
        Row(Modifier.align(Alignment.TopStart).padding(6.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            PreviewChip(selected = controlsExpanded, onClick = { controlsExpanded = !controlsExpanded }, label = {
                Icon(Icons.Default.ChevronRight, if (controlsExpanded) "Hide preview controls" else "Show preview controls",
                    Modifier.size(18.dp).rotate(if (controlsExpanded) 180f else 0f))
            })
            if (canPick && picked.isNotEmpty()) {
                if (!editing) RenestPickedPartsButton(canvasHaze, picked.size, onClick = { requestRenest(picked) })
                PreviewChip(selected = false, onClick = { picks.clear() }, label = { Text("Clear") })
                // Holding a part picks it here, so the reference sheets that a hold opens elsewhere get a button.
                picked.singleOrNull()?.let { number ->
                    if (edit != null && edit.canTurn) XilogTurnButton { degrees -> requestTurn(edit, number, degrees) }
                    PreviewChip(selected = false, onClick = { onOpenPartReference(number) }, label = { Text("Reference") })
                }
            } else if (renestPanel != null && sheet != null && sheet.badParts.isNotEmpty() && !assistantOpen && !editing) {
                RenestBadPartsButton(canvasHaze, onClick = { requestRenest(sheet.badParts) })
                if (available.isNotEmpty()) {
                    PreviewChip(selected = false, onClick = { combining = true }, label = { Text("Combine sheets") })
                }
            }
            if (renestPanel != null && sheet?.hasCncPlacement == true && renest?.started != true && !editing) {
                PreviewChip(selected = false, enabled = baseView != null, onClick = {
                    requestRenest(picked.ifEmpty { listOfNotNull(sheet.selected).filter { it in placedNumbers } },
                        runImmediately = false)
                }, label = { Text("Shop Assistant") })
            }
            if (edit != null && picks != null && !assistantOpen && repairView == null) {
                PreviewChip(selected = editPanel.expanded, enabled = baseView != null || edit.draft != null,
                    onClick = { editPanel.expanded = !editPanel.expanded }, label = { Text("Edit program") })
            }
            AnimatedVisibility(controlsExpanded, enter = expandHorizontally(expandFrom = Alignment.Start),
                exit = shrinkHorizontally(shrinkTowards = Alignment.Start)) {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PreviewChip(selected = showMaterial, enabled = baseView != null && repairView == null, onClick = {
                        showMaterial = !showMaterial
                        if (showMaterial) requestedMaterial = true else showPaths = true
                    }, label = { Text("Material") })
                    PreviewChip(selected = showPaths,
                        enabled = baseView != null && showMaterial && repairView == null && (reviewView == null || stock != null),
                        onClick = { showPaths = !showPaths }, label = { Text("Toolpaths") })
                    PreviewChip(selected = false, onClick = { fit++ }, enabled = view != null, label = { Text("Fit") })
                    if (onDismiss != null && target.programs.size > 1) target.programs.forEach { name ->
                        PreviewChip(selected = program == name, onClick = { dialogProgram = name }, label = { Text(name) })
                    }
                }
            }
        }
        if (onFullscreen != null) {
            PreviewChip(selected = fullscreen, onClick = { onFullscreen(!fullscreen) },
                modifier = Modifier.align(Alignment.BottomEnd).padding(6.dp),
                label = { Text(if (fullscreen) "Exit fullscreen" else "Fullscreen") },
                leadingIcon = {
                    Icon(if (fullscreen) ViewerExitFullscreenIcon else ViewerFullscreenIcon, null, Modifier.size(18.dp))
                })
        }
        if (onDismiss != null) {
            Surface(Modifier.align(Alignment.TopEnd).padding(6.dp), shape = MaterialTheme.shapes.small) {
                TextButton(onClick = onDismiss) { Text("Close") }
            }
        }
        val materialFailure = material?.exceptionOrNull().takeIf { showMaterial && reviewView == null }
        val missing = if (showMaterial && stock != null && (stock.unknownTools.isNotEmpty() || stock.untooled > 0)) {
            val tools = stock.unknownTools.joinToString { "T$it" }
            val names = listOfNotNull(tools.ifBlank { null }, "paths without a tool".takeIf { stock.untooled > 0 })
            "Material view is missing cuts for ${names.joinToString(" and ")}."
        } else null
        val warning = materialFailure?.message ?: missing ?: "Some operations could not be drawn.".takeIf { (view?.warningCount ?: 0) > 0 }
        val overlapCount = view?.partOverlaps?.size ?: 0
        Column(Modifier.align(Alignment.BottomStart).padding(6.dp)
            .padding(end = if (onFullscreen != null) 156.dp else 0.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            val canReviewRepair = target.programs.size == 1 && !program.endsWith("a.pgm", ignoreCase = true) &&
                baseView?.partOverlaps?.isNotEmpty() == true
            if (edit != null) XilogSheetEditControls(edit, quiet = edit.asking && editPanel.expanded)
            if (renest?.proposal == null && renest?.busy != true && renest?.question == null && !editing) {
                XilogRepairControls(repair, canReviewRepair, onApplied = { retry++ })
            }
            val moved = baseView?.movedParts.orEmpty().map { it.number }
            if (moved.isNotEmpty() && !editing && !assistantOpen) {
                Surface(shape = MaterialTheme.shapes.small) {
                    Text("An edit moved or removed ${partList(moved)}. Labels and the printed sheet show the old layout.",
                        Modifier.padding(horizontal = 8.dp, vertical = 5.dp), style = MaterialTheme.typography.bodySmall)
                }
            }
            if (overlapCount > 0) {
                Surface(color = MaterialTheme.colorScheme.errorContainer, shape = MaterialTheme.shapes.small) {
                    val text = if (overlapCount == 1) "1 part overlap warning" else "$overlapCount part overlap warnings"
                    Text(text, Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                        color = MaterialTheme.colorScheme.onErrorContainer, style = MaterialTheme.typography.bodySmall)
                }
            }
            if (warning != null) Surface(Modifier.wrapContentSize(), shape = MaterialTheme.shapes.small) {
                Row(Modifier.padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(warning, Modifier.padding(vertical = 5.dp), style = MaterialTheme.typography.bodySmall)
                    if (materialFailure != null) TextButton(onClick = { materialRetry++ }) { Text("Retry") }
                }
            }
        }
    }
}

internal fun XilogTopView.withoutMachining(): XilogTopView =
    copy(geometry = emptyList(), warningCount = 0, stock = null, partOverlaps = emptyList())

@Composable
private fun rememberSheetSurface(basePath: String, material: String, texture: CvMaterialTexture?): XilogSurfaceImage? =
    key(basePath, material, texture != null) {
        produceState<XilogSurfaceImage?>(null, texture) {
            if (texture == null) return@produceState
            while (isActive) {
                val bitmap = withContext(Dispatchers.IO) { loadCvTextureBitmap(texture) }
                if (bitmap != null) {
                    value = withContext(Dispatchers.Default) { XilogSurfaceImage(bitmap, texture) }
                    return@produceState
                }
                delay(3_000)
            }
        }.value
    }

private suspend fun loadPreview(
    client: XilogTopViewClient,
    target: XilogPreviewTarget,
    program: String,
    material: Boolean,
    window: XilogMaterialWindow? = null,
    revision: Boolean = false,
): Result<XilogTopView> = try {
    Result.success(client.load(target.job, target.material, program, material, window, revision))
} catch (error: XilogPreviewException) {
    Result.failure(error)
} catch (_: IOException) {
    Result.failure(XilogPreviewException("Could not reach ${target.machine.displayName}. Check the connection and retry."))
}

