package com.kkc.sheettracker.ui.dashboard

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.RectF
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.kkc.sheettracker.ui.viewer.XilogPreviewPane
import com.kkc.sheettracker.data.cnc.CncMachine
import com.kkc.sheettracker.data.cnc.CncMachines
import com.kkc.sheettracker.data.mixservice.LOADED_PREVIEW_WIDTH
import com.kkc.sheettracker.data.mixservice.LoadedPreview
import com.kkc.sheettracker.data.mixservice.LoadedProgramPreviewLoader
import com.kkc.sheettracker.data.mixservice.XilogTopView
import com.kkc.sheettracker.data.mixservice.XilogTopViewClient
import com.kkc.sheettracker.ui.cnc.CncPillMachine
import com.kkc.sheettracker.ui.viewer.XilogPreviewTarget
import com.kkc.sheettracker.ui.viewer.materialTexture
import com.kkc.sheettracker.ui.viewer.withXilogToolpaths
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The CNC a dashboard row names by display name ("Red SCM"); the original CNC when the row names none. */
internal fun cncMachineForRow(displayName: String?): CncMachine =
    CncMachines.all.firstOrNull { it.displayName == displayName } ?: CncMachines.scm

internal fun cncMachineForPill(machine: CncPillMachine?): CncMachine? = when (machine) {
    CncPillMachine.RED -> CncMachines.scm
    CncPillMachine.BLUE -> CncMachines.scmNew
    null -> null
}

/** A dashboard card picture made from a program's code, and what the full-screen code preview needs to open it. */
internal class LoadedProgramImage(val bitmap: Bitmap, val target: XilogPreviewTarget)

/**
 * The Xilog Viewer top view (machined material with the machining lines drawn over it) of a program loaded
 * on [machine], for a dashboard card, plus the target that opens the same program full screen. Null on any
 * failure, so callers keep the card they had. A failure to get the machining lines still gives the picture.
 */
internal suspend fun loadLoadedProgramImage(
    machine: CncMachine,
    jobHints: List<String>,
    materialHint: String?,
    program: String,
    dark: Boolean,
): LoadedProgramImage? = withContext(Dispatchers.Default) {
    try {
        val client = XilogTopViewClient(machine)
        val preview = LoadedProgramPreviewLoader(client).load(jobHints, materialHint, program, dark) ?: return@withContext null
        val (panel, lines) = when (preview) {
            is LoadedPreview.Png -> {
                val bitmap = BitmapFactory.decodeByteArray(preview.bytes, 0, preview.bytes.size) ?: return@withContext null
                bitmap to runCatching { client.load(preview.source.job, preview.source.material, preview.source.file) }
                    .onFailure { if (it is CancellationException) throw it }.getOrNull()
            }
            is LoadedPreview.Material -> materialPanelBitmap(preview.view, dark)?.let { it to preview.view }
                ?: return@withContext null
        }
        val picture = if (lines != null) withXilogToolpaths(panel, lines, dark) else panel
        val source = preview.source
        LoadedProgramImage(picture, XilogPreviewTarget(machine, source.job, source.material, listOf(source.file)))
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        null
    }
}

/** The local-render fallback: the stock grid placed on a panel-shaped canvas, so lines line up with it. */
private suspend fun materialPanelBitmap(view: XilogTopView, dark: Boolean): Bitmap? {
    val stock = view.stock ?: return null
    val texture = stock.materialTexture(dark).asAndroidBitmap()
    val width = LOADED_PREVIEW_WIDTH
    val height = (width * view.height / view.width).toInt().coerceIn(1, 4 * width)
    val panel = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(panel)
    canvas.drawColor(0xff000000.toInt() or stock.palettes[if (dark) 1 else 0].board)
    val scaleX = width / view.width
    val scaleY = height / view.height
    canvas.drawBitmap(
        texture, null,
        RectF(
            stock.origin.x * scaleX, stock.origin.y * scaleY,
            (stock.origin.x + stock.columns * stock.cellSize) * scaleX,
            (stock.origin.y + stock.rows * stock.cellSize) * scaleY,
        ),
        android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG),
    )
    return panel
}

/** The code preview of a loaded program, rendered on the tablet from the program itself, covering the screen. */
@Composable
internal fun LoadedProgramFullScreen(target: XilogPreviewTarget, readyJobsBasePath: String, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize()) {
            XilogPreviewPane(target, Modifier.fillMaxSize().padding(12.dp), readyJobsBasePath, onDismiss = onDismiss)
        }
    }
}
