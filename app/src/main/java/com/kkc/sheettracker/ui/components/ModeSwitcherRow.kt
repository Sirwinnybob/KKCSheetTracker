package com.kkc.sheettracker.ui.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.kkc.sheettracker.navigation.WorkMode
import com.kkc.sheettracker.navigation.shortLabel
import com.kkc.sheettracker.ui.components.icons.HardwoodsPlankIcon
import com.kkc.sheettracker.ui.components.icons.HardwoodsSpecialtyIcon
import com.kkc.sheettracker.ui.components.icons.ReferenceAssemblyIcon
import com.kkc.sheettracker.ui.components.icons.StationCncIcon

/** Each mode shows its station icon (same as the Specialty station headers). */
internal fun WorkMode.modeIcon(): ImageVector = when (this) {
    WorkMode.CNC -> StationCncIcon
    WorkMode.HARDWOODS -> HardwoodsPlankIcon
    WorkMode.ASSEMBLY -> ReferenceAssemblyIcon
    WorkMode.SPECIALTY -> HardwoodsSpecialtyIcon
}

/**
 * Compact sliding-pill switcher for a TopAppBar `actions` slot, letting the operator switch which
 * WorkMode a Dashboard/Jobs screen is currently showing. Shares [KKCSlidingPillRow] with the
 * hardwoods doc controls, so it follows the active theme. Distinct from the larger
 * WorkModeIconTile grid used in Settings.
 */
@Composable
fun ModeSwitcherRow(
    modes: List<WorkMode>,
    selected: WorkMode,
    onSelect: (WorkMode) -> Unit,
    modifier: Modifier = Modifier,
    persistKey: String? = null
) {
    val side = LocalKKCSideHeader.current
    val options = remember(modes, selected, onSelect, side) {
        modes.map { mode ->
            KKCPillOption(
                label = if (side) mode.sideLabel() else mode.shortLabel(),
                isSelected = mode == selected,
                onClick = { onSelect(mode) },
                icon = mode.modeIcon()
            )
        }
    }
    if (side) {
        // Landscape side header: a full-width vertical switcher, one 48dp row per mode, with the
        // highlight sliding up and down (draw phase only). Takes its own row in the action flow.
        KKCVerticalSlidingPillColumn(
            options = options,
            modifier = modifier.kkcTopBarItem("mode-switcher").fillMaxWidth(),
            rowHeight = 48.dp,
            fillWidth = true,
            showIcons = true
        )
        return
    }
    KKCSlidingPillRow(
        options = options,
        modifier = modifier.kkcTopBarItem("mode-switcher").padding(end = 4.dp),
        persistKey = persistKey
    )
}

/** Full mode name for the roomy landscape side header. */
private fun WorkMode.sideLabel(): String = when (this) {
    WorkMode.CNC -> "CNC"
    WorkMode.HARDWOODS -> "Hardwoods"
    WorkMode.ASSEMBLY -> "Assembly"
    WorkMode.SPECIALTY -> "Specialty"
}
