package com.kkc.sheettracker.ui.components

import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kkc.sheettracker.ui.cnc.cncMachineAccent
import com.kkc.sheettracker.ui.cnc.cncPillMachineFor

private val SEGMENT_WIDTH = 82.dp
private val SWITCH_HEIGHT = 48.dp
private const val SLIDE_MS = 280

/**
 * Remembers which segment was highlighted when a switch tap opened the other machine's viewer. The
 * switch lives in the navbar and normally stays composed across the jump (its highlight just
 * animates); this covers the case where the bar's CNC controls are briefly torn down in between,
 * so the rebuilt switch still slides from where it was. Only honored for a moment after the tap.
 */
internal object CncFileSwitchMemory {
    private const val HANDOFF_WINDOW_MS = 2_000L
    @Volatile private var index = -1
    @Volatile private var atMs = 0L

    fun remember(fromIndex: Int, now: Long = SystemClock.uptimeMillis()) {
        index = fromIndex
        atMs = now
    }

    fun take(now: Long = SystemClock.uptimeMillis()): Int {
        val value = if (index >= 0 && now - atMs <= HANDOFF_WINDOW_MS) index else -1
        index = -1
        return value
    }
}

/** "Red SCM" -> "Red": the bar is too narrow for the full machine names beside the actions. */
internal fun cncSwitchShortName(machineName: String): String =
    machineName.removeSuffix(" SCM").ifBlank { machineName }

/**
 * Red / Blue CNC file switch in the sheet viewer's action bar, left of Re-Nested. It flips between
 * the files loaded on each CNC (operators swap back and forth to label parts).
 *
 * Redraws as little as possible: both machines are always drawn in the same order and shape, and a
 * switch only slides the highlight, animated in the draw phase (graphicsLayer). A CNC with nothing
 * loaded is greyed out and not tappable; the switch never hides or re-lays out.
 */
@Composable
internal fun CncFileSwitch(spec: NavBarCncSwitch, onGlass: Color, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val currentIndex = spec.machineNames.indexOf(spec.currentMachineName)
    val lowEnd = LocalLowEndMode.current
    val highlight = remember {
        val handedOff = CncFileSwitchMemory.take()
        Animatable((if (handedOff >= 0) handedOff else currentIndex.coerceAtLeast(0)).toFloat())
    }
    LaunchedEffect(currentIndex) {
        if (currentIndex < 0) return@LaunchedEffect
        if (lowEnd.animationsDisabled) highlight.snapTo(currentIndex.toFloat())
        else highlight.animateTo(currentIndex.toFloat(), tween(SLIDE_MS, easing = FastOutSlowInEasing))
    }

    val trackShape = RoundedCornerShape(24.dp)
    val segmentShape = RoundedCornerShape(21.dp)
    Box(
        modifier = modifier
            .height(SWITCH_HEIGHT)
            .clip(trackShape)
            .background(onGlass.copy(alpha = 0.10f))
            .border(1.dp, onGlass.copy(alpha = 0.35f), trackShape)
            .padding(3.dp)
    ) {
        if (currentIndex >= 0) {
            val segmentPx = with(LocalDensity.current) { SEGMENT_WIDTH.toPx() }
            // Viewing a material that isn't the one loaded on this CNC: same highlight, greyed.
            val highlightAlpha = if (enabled && spec.currentLoaded) 1f else 0.45f
            Box(
                Modifier
                    .graphicsLayer {
                        translationX = highlight.value * segmentPx
                        alpha = highlightAlpha
                    }
                    .width(SEGMENT_WIDTH)
                    .fillMaxHeight()
                    .clip(segmentShape)
                    .background(MaterialTheme.colorScheme.surface)
            )
        }
        Row(modifier = Modifier.fillMaxHeight(), verticalAlignment = Alignment.CenterVertically) {
            spec.machineNames.forEachIndexed { index, name ->
                val isCurrent = index == currentIndex
                val isTarget = spec.onSwitch != null && name == spec.targetMachineName
                // Greyed: a CNC with nothing to jump to, or the current CNC when this material
                // isn't what's loaded on it (it keeps its highlight, just dimmed).
                val idle = (!isCurrent && !isTarget) || (isCurrent && !isTarget && !spec.currentLoaded)
                Row(
                    modifier = Modifier
                        .width(SEGMENT_WIDTH)
                        .fillMaxHeight()
                        .clip(segmentShape)
                        .then(
                            if (isTarget) Modifier.clickable(enabled = enabled, role = Role.Button) {
                                CncFileSwitchMemory.remember(currentIndex)
                                spec.onSwitch?.invoke()
                            } else Modifier
                        )
                        .semantics {
                            selected = isCurrent
                            contentDescription = when {
                                isTarget -> "Go to $name's ${if (spec.targetRunning) "running" else "loaded"} sheet"
                                isCurrent && idle -> "$name, this material is not loaded"
                                idle -> "$name has nothing loaded"
                                else -> name
                            }
                        }
                        .alpha(if (idle || !enabled) 0.4f else 1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)
                ) {
                    val dot = if (idle || !enabled) onGlass.copy(alpha = 0.6f)
                              else cncPillMachineFor(name)?.let(::cncMachineAccent) ?: Color.Transparent
                    Box(Modifier.size(10.dp).background(dot, CircleShape))
                    Text(
                        cncSwitchShortName(name),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.SemiBold,
                        // The highlight is an opaque surface chip; elsewhere text sits on the glass.
                        color = if (isCurrent) MaterialTheme.colorScheme.onSurface else onGlass,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

private val VERTICAL_SEGMENT_HEIGHT = 46.dp

/**
 * [CncFileSwitch] stacked for the landscape rail: machines top to bottom in the same order, each a
 * 46dp row (dot over short name), one highlight sliding up and down in the draw phase. Same rules:
 * nothing hides or re-lays out; a CNC with nothing loaded is greyed and not tappable.
 */
@Composable
internal fun CncFileSwitchVertical(spec: NavBarCncSwitch, onGlass: Color, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val currentIndex = spec.machineNames.indexOf(spec.currentMachineName)
    val lowEnd = LocalLowEndMode.current
    val highlight = remember {
        val handedOff = CncFileSwitchMemory.take()
        Animatable((if (handedOff >= 0) handedOff else currentIndex.coerceAtLeast(0)).toFloat())
    }
    LaunchedEffect(currentIndex) {
        if (currentIndex < 0) return@LaunchedEffect
        if (lowEnd.animationsDisabled) highlight.snapTo(currentIndex.toFloat())
        else highlight.animateTo(currentIndex.toFloat(), tween(SLIDE_MS, easing = FastOutSlowInEasing))
    }
    val trackShape = RoundedCornerShape(18.dp)
    val segmentShape = RoundedCornerShape(15.dp)
    Box(
        modifier = modifier
            .clip(trackShape)
            .background(onGlass.copy(alpha = 0.10f))
            .border(1.dp, onGlass.copy(alpha = 0.35f), trackShape)
            .padding(3.dp)
    ) {
        if (currentIndex >= 0) {
            val segmentPx = with(LocalDensity.current) { VERTICAL_SEGMENT_HEIGHT.toPx() }
            val highlightAlpha = if (enabled && spec.currentLoaded) 1f else 0.45f
            Box(
                Modifier
                    .graphicsLayer {
                        translationY = highlight.value * segmentPx
                        alpha = highlightAlpha
                    }
                    .fillMaxWidth()
                    .height(VERTICAL_SEGMENT_HEIGHT)
                    .clip(segmentShape)
                    .background(MaterialTheme.colorScheme.surface)
            )
        }
        Column {
            spec.machineNames.forEachIndexed { index, name ->
                val isCurrent = index == currentIndex
                val isTarget = spec.onSwitch != null && name == spec.targetMachineName
                val idle = (!isCurrent && !isTarget) || (isCurrent && !isTarget && !spec.currentLoaded)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(VERTICAL_SEGMENT_HEIGHT)
                        .clip(segmentShape)
                        .then(
                            if (isTarget) Modifier.clickable(enabled = enabled, role = Role.Button) {
                                CncFileSwitchMemory.remember(currentIndex)
                                spec.onSwitch?.invoke()
                            } else Modifier
                        )
                        .semantics {
                            selected = isCurrent
                            contentDescription = when {
                                isTarget -> "Go to $name's ${if (spec.targetRunning) "running" else "loaded"} sheet"
                                isCurrent && idle -> "$name, this material is not loaded"
                                idle -> "$name has nothing loaded"
                                else -> name
                            }
                        }
                        .alpha(if (idle || !enabled) 0.4f else 1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically)
                ) {
                    val dot = if (idle || !enabled) onGlass.copy(alpha = 0.6f)
                              else cncPillMachineFor(name)?.let(::cncMachineAccent) ?: Color.Transparent
                    Box(Modifier.size(9.dp).background(dot, CircleShape))
                    Text(
                        cncSwitchShortName(name),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.SemiBold,
                        color = if (isCurrent) MaterialTheme.colorScheme.onSurface else onGlass,
                        maxLines = 1
                    )
                }
            }
        }
    }
}
