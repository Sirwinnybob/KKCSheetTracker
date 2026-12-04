package com.kkc.sheettracker.ui.dashboard

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.asAndroidBitmap
import com.kkc.sheettracker.data.cnc.CncMachine
import com.kkc.sheettracker.data.cnc.CncMachines
import com.kkc.sheettracker.data.mixservice.LoadedPreview
import com.kkc.sheettracker.data.mixservice.LoadedProgramPreviewLoader
import com.kkc.sheettracker.data.mixservice.XilogTopViewClient
import com.kkc.sheettracker.ui.cnc.CncPillMachine
import com.kkc.sheettracker.ui.viewer.materialTexture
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

/**
 * The Xilog Viewer top view (machined material, no toolpath lines) of a program loaded on [machine],
 * as a bitmap for a dashboard card. Null on any failure, so callers keep the card they had.
 */
internal suspend fun loadLoadedProgramBitmap(
    machine: CncMachine,
    jobHints: List<String>,
    materialHint: String?,
    program: String,
    dark: Boolean,
): Bitmap? = withContext(Dispatchers.Default) {
    try {
        when (val preview = LoadedProgramPreviewLoader(XilogTopViewClient(machine)).load(jobHints, materialHint, program, dark)) {
            is LoadedPreview.Png -> BitmapFactory.decodeByteArray(preview.bytes, 0, preview.bytes.size)
            is LoadedPreview.Material -> preview.view.stock?.materialTexture(dark)?.asAndroidBitmap()
            null -> null
        }
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        null
    }
}
