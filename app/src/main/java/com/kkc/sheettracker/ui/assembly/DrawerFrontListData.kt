package com.kkc.sheettracker.ui.assembly

import com.kkc.sheettracker.data.HardwoodDocuments
import com.kkc.sheettracker.data.models.HardwoodCutlistIndex
import com.kkc.sheettracker.data.models.HardwoodDocType
import com.kkc.sheettracker.data.models.HardwoodDoorAssembly
import com.kkc.sheettracker.data.parseDimension
import com.kkc.sheettracker.ui.components.doorcutlist.CabinetCount
import com.kkc.sheettracker.ui.components.doorcutlist.CutListDocument
import com.kkc.sheettracker.ui.components.doorcutlist.DoorPanelCutListSource
import com.kkc.sheettracker.ui.components.doorcutlist.ResolvedCutListRow
import com.kkc.sheettracker.ui.components.doorcutlist.RoomGroup
import com.kkc.sheettracker.ui.components.doorcutlist.UNASSIGNED_ROOM_KEY
import com.kkc.sheettracker.ui.components.doorcutlist.roomKeyComparator
import com.kkc.sheettracker.ui.hardwoods.DoorPanelGroupMode

/** The worker publishes one visible assembly per entry, with its finished width and height. */
internal fun drawerFrontsFrom(index: HardwoodCutlistIndex?): List<HardwoodDoorAssembly>? {
    val fronts = HardwoodDocuments.docsOfType(index, HardwoodDocType.DOOR_CUT_LIST)
        .flatMap { it.doors }
    if (fronts.none { it.doorType.isNotBlank() }) return null
    return fronts.filter { it.doorType.trim().equals("DF", ignoreCase = true) }
}

private val publishedRoomNumber = Regex("""^Room #\s*(\d+)\b""", RegexOption.IGNORE_CASE)

private fun HardwoodDoorAssembly.materialSchedule(): String =
    schedule.trim().ifBlank { "Unspecified material" }

internal fun HardwoodDoorAssembly.drawerFrontLabel(): String = label.trim().ifBlank { number.trim() }

private fun drawerFrontRoomResolver(
    cabinetRooms: Map<String, String>,
): (HardwoodDoorAssembly) -> String {
    val numberedRooms = cabinetRooms.values.distinct().groupBy { room ->
        publishedRoomNumber.find(room)?.groupValues?.get(1)?.toIntOrNull()
    }
    return { front ->
        val room = front.room.trim()
        val roomNumber = room.toIntOrNull()
        when {
            roomNumber != null -> numberedRooms[roomNumber]?.singleOrNull() ?: "Room #$roomNumber"
            room.isNotEmpty() -> room
            else -> cabinetRooms[front.cabinet.trim()] ?: UNASSIGNED_ROOM_KEY
        }
    }
}

internal fun groupDrawerFronts(
    fronts: List<HardwoodDoorAssembly>,
    mode: DoorPanelGroupMode,
    cabinetRooms: Map<String, String>,
): Map<String, List<HardwoodDoorAssembly>> {
    val roomFor = drawerFrontRoomResolver(cabinetRooms)
    val groups = fronts.groupBy { front ->
        when (mode) {
            DoorPanelGroupMode.ByMaterial -> front.materialSchedule()
            DoorPanelGroupMode.ByCabinet -> front.cabinet.trim().ifBlank { null }
                ?.let { "Cabinet $it" } ?: "Unassigned cabinet"
            DoorPanelGroupMode.ByRoom -> roomFor(front)
        }
    }
    val groupOrder = when (mode) {
        DoorPanelGroupMode.ByMaterial -> String.CASE_INSENSITIVE_ORDER
        DoorPanelGroupMode.ByCabinet -> compareBy<String> {
            it.removePrefix("Cabinet ").toIntOrNull() ?: Int.MAX_VALUE
        }.then(String.CASE_INSENSITIVE_ORDER)
        DoorPanelGroupMode.ByRoom -> roomKeyComparator
    }
    val sizeOrder = compareByDescending<HardwoodDoorAssembly> { parseDimension(it.width) }
        .thenByDescending { parseDimension(it.height) }
    return groups.keys.sortedWith(groupOrder).associateWith { groups.getValue(it).sortedWith(sizeOrder) }
}

internal fun buildDrawerFrontPrintSource(
    jobFolderName: String,
    fronts: List<HardwoodDoorAssembly>,
    cabinetRooms: Map<String, String>,
): DoorPanelCutListSource {
    val roomFor = drawerFrontRoomResolver(cabinetRooms)
    val rows = fronts.map { front ->
        val cabinet = front.cabinet.trim()
        val cabinets = listOfNotNull(cabinet.takeIf { it.isNotEmpty() }?.let { CabinetCount(it, 1) })
        val description = listOf(front.drawerFrontLabel(), front.style.trim())
            .filter { it.isNotEmpty() }
            .joinToString(" · ")
            .ifBlank { "Drawer front" }
        ResolvedCutListRow(
            material = front.materialSchedule(),
            qty = 1,
            description = description,
            width = front.width.trim(),
            length = front.height.trim(),
            cabinetText = cabinet,
            groups = listOf(RoomGroup(roomFor(front), cabinets, qty = 1)),
        )
    }.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.material })
    return DoorPanelCutListSource(jobFolderName, rows, CutListDocument.DRAWER_FRONTS)
}
