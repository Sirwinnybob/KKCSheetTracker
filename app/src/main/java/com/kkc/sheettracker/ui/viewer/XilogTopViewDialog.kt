package com.kkc.sheettracker.ui.viewer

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
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.kkc.sheettracker.data.cnc.CncMachine
import com.kkc.sheettracker.data.cvjob.CvMaterialTexture
import com.kkc.sheettracker.data.cvjob.loadCvTextureBitmap
import com.kkc.sheettracker.data.mixservice.XilogPreviewException
import com.kkc.sheettracker.data.mixservice.XilogMaterialWindow
import com.kkc.sheettracker.data.mixservice.XilogTopView
import com.kkc.sheettracker.data.mixservice.XilogTopViewClient
import com.kkc.sheettracker.data.models.OcrBoxMetadata
import com.kkc.sheettracker.data.models.Part
import com.kkc.sheettracker.data.models.PartOutlineRing
import com.kkc.sheettracker.ui.components.rememberCvMaterialTextures
import com.kkc.sheettracker.ui.theme.LocalKKCIsDarkTheme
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
    val base by key(target, program, retry) {
        produceState<Result<XilogTopView>?>(null) { value = loadPreview(client, target, program, false) }
    }
    val baseView = base?.getOrNull()
    val material by key(target, program, materialRetry, baseView, requestedMaterial) {
        produceState<Result<XilogTopView>?>(null) {
            if (baseView != null && requestedMaterial) value = loadPreview(client, target, program, true)
        }
    }
    val materialView = material?.getOrNull()
    val view = if (showMaterial) materialView ?: baseView else baseView
    val stock = materialView?.stock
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
    val activeTexture = stockImage.takeIf { showMaterial }
    var window by remember(target, program, showMaterial) { mutableStateOf<XilogMaterialWindow?>(null) }
    var detail by remember(target, program, stock, dark, cutFloor, showMaterial) { mutableStateOf<XilogStockImage?>(null) }
    androidx.compose.runtime.LaunchedEffect(target, program, stock, dark, window, cutFloor, showMaterial) {
        val request = window
        if (request == null || !showMaterial || materialView == null || stock == null) {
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
        sheet?.partBoxes, sheet?.partOutlines, canUsePlacements) {
        if (view == null || sheet == null || !canUsePlacements) emptyList()
        else xilogPartAreas(view, sheet.dimensions, sheet.parts, sheet.partBoxes, sheet.partOutlines)
    }
    Box(modifier.background(MaterialTheme.colorScheme.surfaceVariant), contentAlignment = Alignment.Center) {
        val failure = base?.exceptionOrNull()
        when {
            displayedView != null -> key(target.machine, target.job, target.material) {
                XilogTopViewCanvas(
                    displayedView, program, fit, activeTexture, detail.takeIf { activeTexture != null },
                    showPaths || (activeTexture == null && surface == null), areas,
                    sheet?.parts?.firstOrNull { it.number == sheet.selected }, sheet?.onTap,
                    surface = surface,
                ) { window = it }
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
        if (view != null && showMaterial && activeTexture == null && surface == null && material?.isFailure != true) {
            CircularProgressIndicator(Modifier.semantics { contentDescription = "Loading material preview" })
        }
        Row(Modifier.align(Alignment.TopStart).padding(6.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            FilterChip(selected = controlsExpanded, onClick = { controlsExpanded = !controlsExpanded }, label = {
                Icon(Icons.Default.ChevronRight, if (controlsExpanded) "Hide preview controls" else "Show preview controls",
                    Modifier.size(18.dp).rotate(if (controlsExpanded) 180f else 0f))
            })
            AnimatedVisibility(controlsExpanded, enter = expandHorizontally(expandFrom = Alignment.Start),
                exit = shrinkHorizontally(shrinkTowards = Alignment.Start)) {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(selected = showMaterial, enabled = baseView != null, onClick = {
                        showMaterial = !showMaterial
                        if (showMaterial) requestedMaterial = true else showPaths = true
                    }, label = { Text("Material") })
                    FilterChip(selected = showPaths, enabled = baseView != null && showMaterial,
                        onClick = { showPaths = !showPaths }, label = { Text("Toolpaths") })
                    FilterChip(selected = false, onClick = { fit++ }, enabled = view != null, label = { Text("Fit") })
                    if (onDismiss != null && target.programs.size > 1) target.programs.forEach { name ->
                        FilterChip(selected = program == name, onClick = { dialogProgram = name }, label = { Text(name) })
                    }
                }
            }
        }
        if (onDismiss != null) {
            Surface(Modifier.align(Alignment.TopEnd).padding(6.dp), shape = MaterialTheme.shapes.small) {
                TextButton(onClick = onDismiss) { Text("Close") }
            }
        }
        val materialFailure = material?.exceptionOrNull().takeIf { showMaterial }
        val missing = if (showMaterial && stock != null && (stock.unknownTools.isNotEmpty() || stock.untooled > 0)) {
            val tools = stock.unknownTools.joinToString { "T$it" }
            val names = listOfNotNull(tools.ifBlank { null }, "paths without a tool".takeIf { stock.untooled > 0 })
            "Material view is missing cuts for ${names.joinToString(" and ")}."
        } else null
        val warning = materialFailure?.message ?: missing ?: "Some operations could not be drawn.".takeIf { (view?.warningCount ?: 0) > 0 }
        val overlapCount = view?.partOverlaps?.size ?: 0
        Column(Modifier.align(Alignment.BottomStart).padding(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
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
): Result<XilogTopView> = try {
    Result.success(client.load(target.job, target.material, program, material, window))
} catch (error: XilogPreviewException) {
    Result.failure(error)
} catch (_: IOException) {
    Result.failure(XilogPreviewException("Could not reach ${target.machine.displayName}. Check the connection and retry."))
}

