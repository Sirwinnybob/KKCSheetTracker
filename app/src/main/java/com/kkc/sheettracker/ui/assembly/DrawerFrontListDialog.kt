package com.kkc.sheettracker.ui.assembly

import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.kkc.sheettracker.data.JobRepository
import com.kkc.sheettracker.data.models.HardwoodDoorAssembly
import com.kkc.sheettracker.ui.components.KKCPillOption
import com.kkc.sheettracker.ui.components.KKCSlidingPillRow
import com.kkc.sheettracker.ui.components.SectionProgressHeader
import com.kkc.sheettracker.ui.components.doorcutlist.CutListDocument
import com.kkc.sheettracker.ui.components.doorcutlist.DoorPanelCutListScreen
import com.kkc.sheettracker.ui.components.doorcutlist.buildCabinetRoomMap
import com.kkc.sheettracker.ui.components.icons.ActionPrintIcon
import com.kkc.sheettracker.ui.hardwoods.DoorPanelGroupMode
import com.kkc.sheettracker.ui.hardwoods.HardwoodsRowDimensionStyle
import com.kkc.sheettracker.ui.supply.SupplyModalFrame
import com.kkc.sheettracker.ui.theme.KKCSpacing
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private data class DrawerFrontListLoad(
    val fronts: List<HardwoodDoorAssembly>?,
    val cabinetRooms: Map<String, String> = emptyMap(),
)

@Composable
internal fun DrawerFrontListDialog(
    jobFolderName: String,
    jobRepository: JobRepository,
    onDismiss: () -> Unit,
) {
    val load by produceState<DrawerFrontListLoad?>(null, jobFolderName, jobRepository) {
        value = null
        value = withContext(Dispatchers.IO) {
            try {
                val fronts = drawerFrontsFrom(jobRepository.loadHardwoodsIndex(jobFolderName))
                val rooms = if (fronts.isNullOrEmpty()) emptyMap() else {
                    buildCabinetRoomMap(jobRepository.getCabinetSheetIndex(jobFolderName))
                }
                DrawerFrontListLoad(fronts, rooms)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("DrawerFrontList", "Could not load drawer fronts for $jobFolderName", e)
                DrawerFrontListLoad(null)
            }
        }
    }
    var groupMode by rememberSaveable(jobFolderName) { mutableStateOf(DoorPanelGroupMode.ByMaterial) }
    var collapsed by rememberSaveable(jobFolderName, groupMode) { mutableStateOf(emptyList<String>()) }
    var showPrintPreview by rememberSaveable(jobFolderName) { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val groups = remember(load, groupMode) {
        load?.let { groupDrawerFronts(it.fronts.orEmpty(), groupMode, it.cabinetRooms) }.orEmpty()
    }

    val result = load
    val source = if (showPrintPreview && result != null && !result.fronts.isNullOrEmpty()) {
        remember(jobFolderName, result) {
            buildDrawerFrontPrintSource(jobFolderName, result.fronts, result.cabinetRooms)
        }
    } else {
        null
    }
    SupplyModalFrame(
        title = CutListDocument.DRAWER_FRONTS.title,
        onDismiss = onDismiss,
        navigationIcon = {
            if (source != null) {
                IconButton(onClick = { showPrintPreview = false }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to drawer fronts")
                }
            }
        },
        actions = {
            if (source == null && groups.isNotEmpty()) {
                TextButton(onClick = { showPrintPreview = true }) {
                    Icon(ActionPrintIcon, contentDescription = null)
                    Spacer(Modifier.width(KKCSpacing.xs))
                    Text("Print")
                }
            }
        },
    ) {
        BackHandler(enabled = source != null) { showPrintPreview = false }
        if (source != null) {
            DoorPanelCutListScreen(source = source, onPrinted = { showPrintPreview = false })
            return@SupplyModalFrame
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = KKCSpacing.screenHorizontal),
        ) {
            Text(
                text = jobFolderName,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(vertical = KKCSpacing.m),
            )
            if (result == null) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            } else if (groups.isEmpty()) {
                Text(
                    text = if (result.fronts == null) {
                        "Drawer front data is unavailable for this job."
                    } else {
                        "No drawer fronts for this job."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Text(
                    text = "Group by",
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.padding(bottom = KKCSpacing.xxs),
                )
                KKCSlidingPillRow(
                    options = DoorPanelGroupMode.entries.map { mode ->
                        KKCPillOption(mode.label, groupMode == mode, { groupMode = mode })
                    },
                )
                LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(
                        top = KKCSpacing.m,
                        bottom = KKCSpacing.m,
                    ),
                    verticalArrangement = Arrangement.spacedBy(KKCSpacing.xs),
                ) {
                    groups.forEach { (title, fronts) ->
                        val expanded = title !in collapsed
                        stickyHeader(key = "section:$title") {
                            Surface(color = MaterialTheme.colorScheme.background) {
                                SectionProgressHeader(
                                    title = title,
                                    itemCount = fronts.size,
                                    done = 0,
                                    total = fronts.size,
                                    showProgress = false,
                                    expanded = expanded,
                                    onToggleExpanded = {
                                        collapsed = if (expanded) collapsed + title else collapsed - title
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                        if (expanded) {
                            itemsIndexed(fronts, key = { index, _ -> "front:$title:$index" }) { _, front ->
                                DrawerFrontRow(front, showMaterial = groupMode != DoorPanelGroupMode.ByMaterial)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DrawerFrontRow(front: HardwoodDoorAssembly, showMaterial: Boolean) {
    val width = front.width.trim()
    val height = front.height.trim()
    val details = listOfNotNull(
        front.cabinet.trim().takeIf { it.isNotEmpty() }?.let { "Cabinet $it" },
        front.drawerFrontLabel().takeIf { it.isNotEmpty() },
        front.style.trim().takeIf { it.isNotEmpty() },
        front.schedule.trim().takeIf { showMaterial && it.isNotEmpty() },
    )
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = KKCSpacing.m, vertical = KKCSpacing.s),
            verticalArrangement = Arrangement.spacedBy(KKCSpacing.xxs),
        ) {
            if (width.isNotEmpty() && height.isNotEmpty()) {
                Text("$width × $height", style = HardwoodsRowDimensionStyle)
            } else {
                Text("Size unavailable", style = MaterialTheme.typography.titleSmall)
            }
            if (details.isNotEmpty()) {
                Text(
                    text = details.joinToString(" • "),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
