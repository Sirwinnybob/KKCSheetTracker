package com.kkc.sheettracker.ui.hardwoods

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kkc.sheettracker.data.models.HardwoodRowProgress
import com.kkc.sheettracker.ui.theme.KKCStatusColors
import com.kkc.sheettracker.ui.theme.KKCThemeColors

enum class HardwoodsRowState {
    NOT_STARTED,
    IN_PROGRESS,
    COMPLETE,
    SKIPPED,
    PARTIAL_SKIP
}

fun HardwoodsRowState.leftBorderWidth() = when (this) {
    HardwoodsRowState.NOT_STARTED -> 3.dp
    HardwoodsRowState.IN_PROGRESS -> 5.dp
    HardwoodsRowState.COMPLETE -> 5.dp
    HardwoodsRowState.SKIPPED -> 4.dp
    HardwoodsRowState.PARTIAL_SKIP -> 4.dp
}

@Immutable
data class HardwoodsRowVisualStyle(
    val rowState: HardwoodsRowState,
    val leftBorderColor: Color,
    val leftBorderWidth: Dp,
    val backgroundTint: Color,
    val widthBandColor: Color,
    val progressFillColor: Color,
    val progressTrackColor: Color,
    val skipOn: Boolean
)

fun deriveHardwoodsRowState(
    progress: HardwoodRowProgress,
    qty: Int,
    isMultiCab: Boolean,
    skippedCabCount: Int,
    totalCabs: Int
): HardwoodsRowState {
    val done = progress.doneCount.coerceIn(0, qty.coerceAtLeast(0))
    if (progress.skipped) return HardwoodsRowState.SKIPPED
    if (isMultiCab && skippedCabCount > 0) {
        return if (totalCabs > 0 && skippedCabCount >= totalCabs) {
            HardwoodsRowState.SKIPPED
        } else {
            HardwoodsRowState.PARTIAL_SKIP
        }
    }
    if (qty > 0 && done >= qty) return HardwoodsRowState.COMPLETE
    if (done > 0) return HardwoodsRowState.IN_PROGRESS
    return HardwoodsRowState.NOT_STARTED
}

@Composable
fun hardwoodsRowVisualStyle(
    state: HardwoodsRowState,
    widthBand: Color
): HardwoodsRowVisualStyle {
    val status = KKCThemeColors.statusColors
    val borderColor = when (state) {
        HardwoodsRowState.NOT_STARTED -> status.notStarted
        HardwoodsRowState.IN_PROGRESS -> status.inProgressBorder
        HardwoodsRowState.COMPLETE -> status.completeBorder
        HardwoodsRowState.SKIPPED -> status.skipBorder
        HardwoodsRowState.PARTIAL_SKIP -> status.skipBorder
    }
    val backgroundTint = hardwoodsRowBackgroundTint(state, widthBand, status)
    val progressFill = when (state) {
        HardwoodsRowState.COMPLETE -> status.completeBorder
        HardwoodsRowState.SKIPPED, HardwoodsRowState.PARTIAL_SKIP -> status.skipBorder
        HardwoodsRowState.IN_PROGRESS -> status.inProgressBorder
        HardwoodsRowState.NOT_STARTED -> status.notStarted
    }
    return HardwoodsRowVisualStyle(
        rowState = state,
        leftBorderColor = borderColor,
        leftBorderWidth = state.leftBorderWidth(),
        backgroundTint = backgroundTint,
        widthBandColor = widthBand.copy(alpha = if (state == HardwoodsRowState.COMPLETE) 0.40f else 0.82f),
        progressFillColor = progressFill,
        progressTrackColor = status.notStarted.copy(alpha = 0.28f),
        skipOn = state == HardwoodsRowState.SKIPPED || state == HardwoodsRowState.PARTIAL_SKIP
    )
}

fun hardwoodsRowBackgroundTint(
    state: HardwoodsRowState,
    widthBand: Color,
    status: KKCStatusColors
): Color = when (state) {
    // Finished parts stay in place but go quiet (a faint green-grey card, no shadow).
    HardwoodsRowState.COMPLETE -> status.completeBorder.copy(alpha = 0.07f)
    HardwoodsRowState.SKIPPED,
    HardwoodsRowState.PARTIAL_SKIP -> status.skipBg.copy(alpha = 0.08f)
    HardwoodsRowState.IN_PROGRESS -> status.inProgressBorder.copy(alpha = 0.10f)
    // Open parts are plain cards; the width color lives in the bar before the size.
    HardwoodsRowState.NOT_STARTED -> Color.Transparent
}
