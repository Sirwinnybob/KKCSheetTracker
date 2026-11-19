package com.kkc.sheettracker.ui.components

import androidx.compose.foundation.layout.RowScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.kkc.sheettracker.data.models.SheetStatus

data class NavBarSearchDecoration(
    val searchTextValue: TextFieldValue,
    val onSearchTextChange: (TextFieldValue) -> Unit,
    val onGo: () -> Unit,
    val isPartsEnabled: Boolean,
    val onParts: () -> Unit,
    val contextLine: String,
    val placeholder: String = "Cabinet #",
    val showParts: Boolean = true,
    val onScan: (() -> Unit)? = null,
    val shopKeypadEnabled: Boolean = false
)

/** Appends or deletes a character through the restricted shop keypad. */
fun applyShopKeypadKey(value: TextFieldValue, key: String): TextFieldValue {
    val text = value.text
    return when {
        key == "\b" || key == "⌫" -> {
            val newText = text.dropLast(1)
            value.copy(
                text = newText,
                selection = TextRange(newText.length)
            )
        }
        key.length == 1 && (key[0] in '0'..'9' || key[0] in 'A'..'G') -> value.copy(
            text = text + key,
            selection = TextRange(text.length + 1)
        )
        else -> value
    }
}

data class NavBarCncDecoration(
    val currentPage: Int,
    val totalPages: Int,
    val sheetStatus: SheetStatus,
    val onPrevPage: () -> Unit,
    val onNextPage: () -> Unit,
    val onOpenToc: () -> Unit,
    val onToggleSkip: () -> Unit,
    val onToggleComplete: () -> Unit,
    val onOpenSearch: () -> Unit,
    val onToggleRenested: () -> Unit,
    /** Red SCM / Blue SCM file switch shown left of Re-Nested; null on archived/non-CNC sheets. */
    val cncSwitch: NavBarCncSwitch? = null,
    /** Bad parts flagged but not yet reported; the landscape rail shows a Report button when > 0. */
    val pendingBadPartCount: Int = 0,
    val onReportBadParts: () -> Unit = {}
) {
    val isRenested: Boolean get() = sheetStatus == SheetStatus.RE_NESTED
}

/**
 * Two-machine file switch in the viewer's action bar. Always drawn in [machineNames] order; the
 * [currentMachineName] segment is highlighted, [targetMachineName] (the machine with another file
 * loaded) is tappable, and a machine with nothing loaded is greyed out ([targetMachineName] null).
 */
data class NavBarCncSwitch(
    val machineNames: List<String>,
    val currentMachineName: String?,
    val targetMachineName: String?,
    val targetRunning: Boolean,
    val onSwitch: (() -> Unit)?,
    /** False when the material on screen isn't the one loaded on [currentMachineName]: still highlighted, but greyed. */
    val currentLoaded: Boolean = true
)

data class NavBarSpecialtyDecoration(
    val onAddItem: () -> Unit
)

/**
 * Pen/markup controls rendered as a sliding decoration tab in the minimized nav bar.
 * Carries the real toolbar content (RowScope-scoped) so it can slide in/out horizontally
 * against the search tab instead of forcing a separate full-bar swap via [extendedControls].
 */
data class NavBarPenDecoration(
    val content: @Composable RowScope.() -> Unit
)

class NavBarDecorationState {
    var owner: String by mutableStateOf("")
    var searchDecoration: NavBarSearchDecoration? by mutableStateOf(null)
    var cncDecoration: NavBarCncDecoration? by mutableStateOf(null)
    var specialtyDecoration: NavBarSpecialtyDecoration? by mutableStateOf(null)
    var penDecoration: NavBarPenDecoration? by mutableStateOf(null)
    var extendedControls: (@Composable RowScope.() -> Unit)? by mutableStateOf(null)
    var keepSearchDeco: Boolean by mutableStateOf(false)
}

val LocalNavBarDecoration = compositionLocalOf { NavBarDecorationState() }
