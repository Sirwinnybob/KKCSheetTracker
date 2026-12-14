package com.kkc.sheettracker.ui.specialty

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import com.kkc.sheettracker.ui.components.rememberKKCPillStyle
import com.kkc.sheettracker.ui.theme.KKCThemeColors
import com.kkc.sheettracker.ui.theme.kkcZebraTint
import com.kkc.sheettracker.ui.components.icons.HardwoodsSpecialtyIcon
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kkc.sheettracker.ui.theme.KKCSpacing
import com.kkc.sheettracker.data.SpecialtyProgressStore
import com.kkc.sheettracker.data.SpecialtyStateStore
import com.kkc.sheettracker.data.models.ScanStatus
import com.kkc.sheettracker.data.models.SpecialtyItem
import com.kkc.sheettracker.data.models.SpecialtyItemCategory
import com.kkc.sheettracker.data.models.SpecialtyResolvedItem
import com.kkc.sheettracker.data.models.SpecialtyStation
import com.kkc.sheettracker.data.requiresStationSplit
import com.kkc.sheettracker.ui.effects.themeEffectsLedge

enum class SpecialtySurfaceMode {
    CNC,
    HARDWOODS,
    ASSEMBLY,
    SPECIALTY
}

internal data class SpecialtySectionRowModel(
    val resolved: SpecialtyResolvedItem,
    val isRelevantToMode: Boolean = true
)

internal fun isItemRelevantToMode(
    resolved: SpecialtyResolvedItem,
    mode: SpecialtySurfaceMode
): Boolean {
    val stations = resolved.item.stations
    val category = resolved.item.category
    return when (mode) {
        SpecialtySurfaceMode.CNC ->
            stations.contains(SpecialtyStation.CNC)
        SpecialtySurfaceMode.HARDWOODS ->
            stations.contains(SpecialtyStation.HARDWOODS) ||
            stations.contains(SpecialtyStation.DELIVERY)
        SpecialtySurfaceMode.ASSEMBLY ->
            stations.contains(SpecialtyStation.ASSEMBLY) ||
            stations.contains(SpecialtyStation.DELIVERY) ||
            category == SpecialtyItemCategory.TO_ORDER
        SpecialtySurfaceMode.SPECIALTY ->
            true
    }
}

internal fun buildSpecialtySectionRows(
    resolvedItems: List<SpecialtyResolvedItem>,
    mode: SpecialtySurfaceMode
): List<SpecialtySectionRowModel> {
    return resolvedItems
        .filter { isItemRelevantToMode(it, mode) }
        .map { SpecialtySectionRowModel(it, true) }
}

/**
 * Whether [station] is the one this compact surface cares about for [mode]. Mirrors the
 * item-level relevance used by [isItemRelevantToMode], but at per-station granularity so a
 * multi-station CUSTOM item can be matched to exactly one of its completion keys.
 */
internal fun isStationRelevantToMode(
    station: SpecialtyStation,
    mode: SpecialtySurfaceMode
): Boolean = when (mode) {
    SpecialtySurfaceMode.CNC -> station == SpecialtyStation.CNC
    SpecialtySurfaceMode.HARDWOODS -> station == SpecialtyStation.HARDWOODS || station == SpecialtyStation.DELIVERY
    SpecialtySurfaceMode.ASSEMBLY -> station == SpecialtyStation.ASSEMBLY || station == SpecialtyStation.DELIVERY
    SpecialtySurfaceMode.SPECIALTY -> true
}

/**
 * The single completion key the compact checkbox is allowed to write for [item] in [mode].
 *
 * Multi-station CUSTOM items store one completion key per station (see
 * [com.kkc.sheettracker.data.completionKeysForItem]); a single checkbox must never write all of
 * them at once (that would silently mark stations complete that the user never touched). Returns
 * null when the item doesn't resolve to exactly one relevant key for this mode, so the caller can
 * disable the checkbox instead of guessing.
 */
internal fun compactCompletionKeyForMode(
    item: SpecialtyItem,
    mode: SpecialtySurfaceMode
): String? {
    if (!requiresStationSplit(item)) return SpecialtyProgressStore.ITEM_COMPLETION_KEY
    return item.stations
        .filter { station -> isStationRelevantToMode(station, mode) }
        .singleOrNull()
        ?.name
}

/** A compact row's stored checked state: its mode's completion key if it has one, else the whole item. */
internal fun compactStoredChecked(resolved: SpecialtyResolvedItem, mode: SpecialtySurfaceMode): Boolean {
    val completionKey = compactCompletionKeyForMode(resolved.item, mode)
    return if (completionKey != null) resolved.completionByKey[completionKey]?.completed == true else resolved.isComplete
}

@Composable
fun CompactSpecialtySection(
    jobFolderName: String,
    specialtyStateStore: SpecialtyStateStore,
    mode: SpecialtySurfaceMode,
    modifier: Modifier = Modifier,
    onJumpToCabinet: ((String) -> Unit)? = null
) {
    // Ticks are keyed by item here (one checkbox per row); same optimistic handling as the
    // detail screens (see ChecklistOverrides).
    val scanState by specialtyStateStore.scanState.collectAsState()
    val checklist = rememberChecklistOverrides(jobFolderName)
    val resolvedItems = rememberLoadedChecklist(
        specialtyStateStore = specialtyStateStore,
        jobFolderName = jobFolderName,
        overrides = checklist,
        storedValues = { items -> items.associate { it.item.id to compactStoredChecked(it, mode) } }
    ).items
    val rowModels = remember(resolvedItems, mode) {
        buildSpecialtySectionRows(resolvedItems, mode)
    }

    val completionOverrides = checklist.values
    val inFlight = checklist.inFlight
    var errorMessage by remember(jobFolderName) { mutableStateOf<String?>(null) }
    val completedCount = rowModels.count { row ->
        completionOverrides[row.resolved.item.id] ?: row.resolved.isComplete
    }
    val coroutineScope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    // Themed like the sliders: neutral card with a themed header/count pill, themed checkboxes and
    // zebra rows. On two-color themes the pill and checked boxes use the secondary color.
    val pillStyle = rememberKKCPillStyle()
    val statusColors = KKCThemeColors.statusColors
    val accent = if (pillStyle.filledContainer) pillStyle.fillColor else MaterialTheme.colorScheme.primary
    val onAccent = if (pillStyle.filledContainer) pillStyle.selectedText else MaterialTheme.colorScheme.onPrimary
    val allDone = rowModels.isNotEmpty() && completedCount == rowModels.size
    Surface(
        modifier = modifier.fillMaxWidth()
            .themeEffectsLedge(MaterialTheme.shapes.large),
        tonalElevation = 0.dp,
        shadowElevation = 2.dp,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
        shape = MaterialTheme.shapes.large
    ) {
        Column(
            modifier = Modifier.padding(horizontal = KKCSpacing.cardPaddingSmall, vertical = KKCSpacing.m),
            verticalArrangement = Arrangement.spacedBy(KKCSpacing.tightSpacing)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = HardwoodsSpecialtyIcon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = if (rowModels.isEmpty() && scanState.status == ScanStatus.LOADING) {
                            "Specialty loading..."
                        } else {
                            "Specialty"
                        },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
                if (rowModels.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (allDone) statusColors.complete else pillStyle.fillColor
                    ) {
                        Text(
                            text = "$completedCount/${rowModels.size}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (allDone) Color.White else pillStyle.selectedText,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            if (rowModels.isEmpty() && scanState.status != ScanStatus.LOADING) {
                Text(
                    text = "No specialty items",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 220.dp),
                state = listState,
                verticalArrangement = Arrangement.spacedBy(KKCSpacing.xxs)
            ) {
                itemsIndexed(rowModels, key = { _, rowModel -> rowModel.resolved.item.id }) { rowIndex, rowModel ->
                    val item = rowModel.resolved.item
                    val itemId = item.id
                    val completionKey = compactCompletionKeyForMode(item, mode)
                    val checked = completionOverrides[itemId] ?: compactStoredChecked(rowModel.resolved, mode)
                    // Multi-station CUSTOM items with more than one key relevant to this mode
                    // have no single unambiguous key to toggle from a compact checkbox — disable
                    // it rather than writing (and silently completing) every station's key.
                    val itemEnabled = completionKey != null && inFlight[itemId] != true
                    val stationText = item.stations.joinToString(" • ") { station ->
                        station.name.replace('_', ' ')
                    }
                    // Two-color zebra (primary/secondary alternating, like the sheet viewer). A done item
                    // is shown by its checkbox only: a green wash here hid the primary-color rows.
                    val rowBackground = kkcZebraTint(rowIndex)
                    Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(rowBackground)
                        .padding(end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(KKCSpacing.tightSpacing)
                    ) {
                        Checkbox(
                            checked = checked,
                            enabled = itemEnabled,
                            colors = CheckboxDefaults.colors(
                                checkedColor = accent,
                                checkmarkColor = onAccent
                            ),
                            onCheckedChange = onChange@{ next ->
                                val key = completionKey ?: return@onChange
                                checklist.toggle(
                                    scope = coroutineScope,
                                    key = itemId,
                                    next = next,
                                    write = {
                                        specialtyStateStore.setItemCompletionKey(
                                            jobFolderName = jobFolderName,
                                            itemId = itemId,
                                            completionKey = key,
                                            completed = next
                                        )
                                    },
                                    onSaved = { errorMessage = null },
                                    onError = { errorMessage = "Specialty update failed. Retry." }
                                )
                            }
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(KKCSpacing.textLineGap)
                        ) {
                            Text(
                                text = item.name,
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (stationText.isNotBlank()) {
                                Text(
                                    text = stationText,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (item.quantity != null) {
                                Text(
                                    text = "Qty: ${formatSpecialtyQuantity(item.quantity)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                            if (!item.dimensions.isNullOrBlank()) {
                                Text(
                                    text = "Dims: ${item.dimensions}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (!item.material.isNullOrBlank()) {
                                Text(
                                    text = "Material: ${item.material}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (!item.supplier.isNullOrBlank()) {
                                Text(
                                    text = "Supplier: ${item.supplier}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (!item.model.isNullOrBlank()) {
                                Text(
                                    text = "Model#: ${item.model}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (!item.orderDate.isNullOrBlank()) {
                                Text(
                                    text = "Order: ${item.orderDate}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                            if (!item.tracking.isNullOrBlank()) {
                                Text(
                                    text = "Track: ${item.tracking}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (!item.notes.isNullOrBlank()) {
                                Text(
                                    text = item.notes,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontStyle = FontStyle.Italic,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        if (item.cabinetNumbers.isNotEmpty() && onJumpToCabinet != null) {
                            Button(
                                onClick = { onJumpToCabinet(item.cabinetNumbers.first()) },
                                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = KKCSpacing.tightSpacing, vertical = 0.dp),
                                modifier = Modifier.heightIn(min = 32.dp)
                            ) {
                                Text("View", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }

            if (!errorMessage.isNullOrBlank()) {
                Text(
                    text = errorMessage.orEmpty(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}
