package com.kkc.sheettracker.ui.hardwoods

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kkc.sheettracker.ui.components.ProgressState
import com.kkc.sheettracker.ui.theme.KKCThemeColors

/** Shared cut-list and door-assembly tally, View and Skip controls. */
@Composable
internal fun HardwoodsRowActions(
    qty: Int,
    done: Int,
    rowState: HardwoodsRowState,
    onIncrement: () -> Unit,
    onDecrement: () -> Unit,
    onComplete: () -> Unit,
    onZero: () -> Unit,
    onSkipToggle: () -> Unit,
    onJump: () -> Unit,
    isMultiCab: Boolean = false,
    skippedCabCount: Int = 0,
    totalCabs: Int = 0,
    viewEnabled: Boolean = true,
    /** [HardwoodsControlsCompact] keeps the controls inline beside a part's size and name. */
    controls: HardwoodsControlSize = HardwoodsControlsFull
) {
    val haptic = LocalHapticFeedback.current
    val skipped = rowState == HardwoodsRowState.SKIPPED || rowState == HardwoodsRowState.PARTIAL_SKIP
    val complete = rowState == HardwoodsRowState.COMPLETE
    Row(horizontalArrangement = Arrangement.spacedBy(if (controls.compact) 6.dp else 8.dp), verticalAlignment = Alignment.CenterVertically) {
        HardwoodsTallyStepper(
            done = done,
            total = qty,
            state = rowState,
            controls = controls,
            decrementDescription = "Done -",
            incrementDescription = "Done +",
            onDecrement = onDecrement,
            onIncrement = onIncrement,
            onHoldDecrement = {
                when (hardwoodsTallyHoldTarget(skipped, done, qty, isIncrement = false)) {
                    HardwoodsTallyHoldTarget.ZERO -> {
                        onZero()
                        true
                    }
                    HardwoodsTallyHoldTarget.COMPLETE,
                    HardwoodsTallyHoldTarget.NONE -> false
                }
            },
            onHoldIncrement = {
                when (hardwoodsTallyHoldTarget(skipped, done, qty, isIncrement = true)) {
                    HardwoodsTallyHoldTarget.COMPLETE -> {
                        onComplete()
                        true
                    }
                    HardwoodsTallyHoldTarget.ZERO,
                    HardwoodsTallyHoldTarget.NONE -> false
                }
            }
        )
        FilledTonalButton(
            enabled = viewEnabled,
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                onJump()
            },
            contentPadding = PaddingValues(horizontal = controls.viewPadding, vertical = 0.dp),
            modifier = Modifier.height(controls.buttonHeight)
        ) { Text("View", style = controls.labelStyle(), fontWeight = FontWeight.Bold) }
        // A finished part can't be skipped: the slot stays (so every row's controls line up) but
        // holds nothing.
        if (complete && !skipped) {
            Spacer(Modifier.width(controls.skipWidth))
        } else {
            HardwoodsSkipButton(
                controls = controls,
                skipped = skipped,
                label = when {
                    !skipped -> "Skip"
                    isMultiCab -> "$skippedCabCount/$totalCabs"
                    else -> "Skipped"
                },
                showSkipIcon = skipped && isMultiCab,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onSkipToggle()
                }
            )
        }
    }
}

/**
 * A cut-list row's two halves. Wide: one line, [info] then [actions]. Narrow (landscape split):
 * [info] gets the full width on top and [actions] sit under it, right-aligned, so neither the
 * size nor the name gets squeezed.
 */
@Composable
internal fun HardwoodsRowLayout(
    narrow: Boolean,
    modifier: Modifier = Modifier,
    info: @Composable RowScope.() -> Unit,
    actions: @Composable () -> Unit
) {
    if (narrow) {
        Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                content = info
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.End
            ) { actions() }
        }
    } else {
        Row(
            modifier = modifier,
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            info()
            actions()
        }
    }
}

/** Below this list width, rows put their controls under the text ([HardwoodsRowLayout]). */
internal val HardwoodsNarrowListBelow = 720.dp

/** Sizes for the tally stepper, View and Skip. */
internal data class HardwoodsControlSize(
    val stepperHeight: Dp,
    val segmentWidth: Dp,
    val countWidth: Dp,
    val iconSize: Dp,
    val buttonHeight: Dp,
    val skipWidth: Dp,
    val viewPadding: Dp,
    val compact: Boolean
) {
    @Composable
    fun labelStyle(): TextStyle = if (compact) MaterialTheme.typography.labelMedium else MaterialTheme.typography.labelLarge
}

/** Door Assembly rows (and anything else with room): 48dp stepper. */
internal val HardwoodsControlsFull = HardwoodsControlSize(
    stepperHeight = 48.dp, segmentWidth = 48.dp, countWidth = 68.dp, iconSize = 24.dp,
    buttonHeight = 40.dp, skipWidth = 84.dp, viewPadding = 14.dp, compact = false
)

/** Part, rip and board-stock rows (owner: small enough to sit inline with the part's size and name). */
internal val HardwoodsControlsCompact = HardwoodsControlSize(
    stepperHeight = 40.dp, segmentWidth = 38.dp, countWidth = 54.dp, iconSize = 20.dp,
    buttonHeight = 36.dp, skipWidth = 64.dp, viewPadding = 10.dp, compact = true
)

internal val HardwoodsRowButtonHeight = HardwoodsControlsFull.buttonHeight
internal val HardwoodsSkipButtonWidth = HardwoodsControlsFull.skipWidth

/** Outlined "Skip"; filled skip color once skipped (tap again to un-skip). */
@Composable
internal fun HardwoodsSkipButton(
    skipped: Boolean,
    label: String,
    onClick: () -> Unit,
    showSkipIcon: Boolean = false,
    modifier: Modifier = Modifier,
    controls: HardwoodsControlSize = HardwoodsControlsFull
) {
    val statusColors = KKCThemeColors.statusColors
    val buttonModifier = modifier
        .width(controls.skipWidth)
        .height(controls.buttonHeight)
    if (skipped) {
        Button(
            onClick = onClick,
            colors = ButtonDefaults.buttonColors(
                containerColor = statusColors.skipBorder,
                contentColor = Color.White
            ),
            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
            modifier = buttonModifier
        ) {
            if (showSkipIcon) {
                Icon(Icons.Default.SkipNext, contentDescription = "Skipped cabinets", modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(2.dp))
            }
            Text(label, style = controls.labelStyle(), fontWeight = FontWeight.Bold, maxLines = 1)
        }
    } else {
        OutlinedButton(
            onClick = onClick,
            border = BorderStroke(1.5.dp, statusColors.skipBorder.copy(alpha = 0.85f)),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = statusColors.skipBorder),
            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
            modifier = buttonModifier
        ) {
            Text(label, style = controls.labelStyle(), fontWeight = FontWeight.Bold, maxLines = 1)
        }
    }
}

/**
 * One 48dp stepper: − | done/total | +. The count cell fills (in the row's state color) as parts
 * get cut, so the count and its progress read as one thing. Hold − to zero, hold + to finish (the
 * hold callbacks return true when they acted, which buzzes).
 */
@Composable
internal fun HardwoodsTallyStepper(
    done: Int,
    total: Int,
    state: HardwoodsRowState,
    decrementDescription: String,
    incrementDescription: String,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    onHoldDecrement: () -> Boolean = { false },
    onHoldIncrement: () -> Boolean = { false },
    decrementEnabled: Boolean = true,
    incrementEnabled: Boolean = true,
    modifier: Modifier = Modifier,
    controls: HardwoodsControlSize = HardwoodsControlsFull
) {
    val haptic = LocalHapticFeedback.current
    val statusColors = KKCThemeColors.statusColors
    val scheme = MaterialTheme.colorScheme
    val complete = state == HardwoodsRowState.COMPLETE
    val skipped = state == HardwoodsRowState.SKIPPED || state == HardwoodsRowState.PARTIAL_SKIP
    val safeTotal = total.coerceAtLeast(0)
    val safeDone = done.coerceIn(0, safeTotal)
    val fraction = if (safeTotal == 0) 0f else safeDone.toFloat() / safeTotal
    val fillColor = when {
        complete -> statusColors.completeBorder.copy(alpha = 0.16f)
        skipped -> statusColors.skipBorder.copy(alpha = 0.14f)
        else -> statusColors.inProgressBorder.copy(alpha = 0.30f)
    }
    val countColor = when {
        complete -> statusColors.completeBorder
        skipped -> statusColors.skipBorder
        else -> scheme.onSurface
    }
    val dividerColor = scheme.outlineVariant.copy(alpha = 0.7f)
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = scheme.surface,
        border = BorderStroke(1.dp, scheme.outline.copy(alpha = 0.45f)),
        modifier = modifier.height(controls.stepperHeight)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            StepperSegment(
                icon = Icons.Default.Remove,
                contentDescription = decrementDescription,
                enabled = decrementEnabled,
                tint = if (complete) scheme.onSurfaceVariant else statusColors.bad,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onDecrement()
                },
                onLongClick = onHoldDecrement,
                controls = controls
            )
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .width(controls.countWidth)
                    .fillMaxHeight()
                    .drawBehind {
                        // Fill drawn in the draw phase: a count change only redraws this cell.
                        val fillWidth = if (complete) size.width else size.width * fraction
                        if (fillWidth > 0f) drawRect(fillColor, size = Size(fillWidth, size.height))
                        drawLine(dividerColor, Offset(0f, 0f), Offset(0f, size.height), 1.dp.toPx())
                        drawLine(dividerColor, Offset(size.width, 0f), Offset(size.width, size.height), 1.dp.toPx())
                    }
            ) {
                Text(
                    text = if (complete) "✓ $safeDone/$safeTotal" else "$safeDone/$safeTotal",
                    style = if (controls.compact) MaterialTheme.typography.labelLarge else MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = countColor,
                    maxLines = 1
                )
            }
            StepperSegment(
                icon = Icons.Default.Add,
                contentDescription = incrementDescription,
                enabled = incrementEnabled,
                tint = if (complete) scheme.onSurfaceVariant else statusColors.completeBorder,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onIncrement()
                },
                onLongClick = onHoldIncrement,
                controls = controls
            )
        }
    }
}

/** Board-stock rows still derive a [ProgressState]; the stepper speaks [HardwoodsRowState]. */
internal fun ProgressState.toHardwoodsRowState(): HardwoodsRowState = when (this) {
    ProgressState.COMPLETE -> HardwoodsRowState.COMPLETE
    ProgressState.IN_PROGRESS -> HardwoodsRowState.IN_PROGRESS
    ProgressState.SKIPPED -> HardwoodsRowState.SKIPPED
    else -> HardwoodsRowState.NOT_STARTED
}

@Composable
@OptIn(ExperimentalFoundationApi::class)
private fun StepperSegment(
    icon: ImageVector,
    contentDescription: String,
    enabled: Boolean,
    tint: Color,
    onClick: () -> Unit,
    onLongClick: () -> Boolean,
    controls: HardwoodsControlSize
) {
    val haptic = LocalHapticFeedback.current
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .width(controls.segmentWidth)
            .fillMaxHeight()
            .alpha(if (enabled) 1f else 0.38f)
            .combinedClickable(
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
                onLongClick = {
                    if (onLongClick()) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                }
            )
            .semantics { this.contentDescription = contentDescription }
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(controls.iconSize))
    }
}

@Composable
@OptIn(ExperimentalFoundationApi::class)
internal fun TallyStepButton(
    icon: ImageVector,
    contentDescription: String,
    containerColor: Color,
    enabled: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Boolean,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val backgroundColor = if (enabled) containerColor else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
    val iconTint = if (enabled) Color.White else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
    Surface(
        shape = CircleShape,
        color = backgroundColor,
        modifier = modifier
            .size(hardwoodsTallyButtonSize())
            .combinedClickable(
                enabled = enabled,
                onClick = onClick,
                onLongClick = {
                    if (onLongClick()) {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    }
                }
            )
    ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = contentDescription, tint = iconTint, modifier = Modifier.size(14.dp))
        }
    }
}


internal enum class HardwoodsTallyHoldTarget {
    NONE,
    ZERO,
    COMPLETE
}

internal fun hardwoodsTallyHoldTarget(
    isSkipped: Boolean,
    done: Int,
    total: Int,
    isIncrement: Boolean
): HardwoodsTallyHoldTarget {
    if (isSkipped || total <= 0) return HardwoodsTallyHoldTarget.NONE
    val safeDone = done.coerceIn(0, total)
    return if (isIncrement) {
        if (safeDone < total) HardwoodsTallyHoldTarget.COMPLETE else HardwoodsTallyHoldTarget.NONE
    } else {
        if (safeDone > 0) HardwoodsTallyHoldTarget.ZERO else HardwoodsTallyHoldTarget.NONE
    }
}

internal fun hardwoodsTallyButtonSize() = 32.dp
