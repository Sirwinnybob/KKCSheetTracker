package com.kkc.sheettracker.ui.assembly

import com.kkc.sheettracker.data.models.HardwoodCutlistIndex
import com.kkc.sheettracker.data.models.HardwoodDocType
import com.kkc.sheettracker.data.models.HardwoodDocumentIndex
import com.kkc.sheettracker.data.models.HardwoodDoorAssembly
import com.kkc.sheettracker.ui.components.doorcutlist.ColumnKey
import com.kkc.sheettracker.ui.components.doorcutlist.FooterBlock
import com.kkc.sheettracker.ui.components.doorcutlist.MaterialHeaderBlock
import com.kkc.sheettracker.ui.components.doorcutlist.RowBlock
import com.kkc.sheettracker.ui.components.doorcutlist.TableHeaderBlock
import com.kkc.sheettracker.ui.components.doorcutlist.TextMeasurer
import com.kkc.sheettracker.ui.components.doorcutlist.TitleBlock
import com.kkc.sheettracker.ui.components.doorcutlist.buildCutListModel
import com.kkc.sheettracker.ui.components.doorcutlist.defaultSelection
import com.kkc.sheettracker.ui.components.doorcutlist.layoutDoorPanelCutList
import com.kkc.sheettracker.ui.hardwoods.DoorPanelGroupMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DrawerFrontListDataTest {
    private val drawer = HardwoodDoorAssembly(
        id = "1",
        cabinet = "12",
        room = "2",
        label = "OPEN.1A",
        width = "17",
        height = "6.375",
        style = "Skinny Shaker",
        schedule = "White Oak",
        doorType = "DF",
        hinge = "N",
    )

    @Test
    fun `only explicit drawer fronts are collected across batches`() {
        val second = drawer.copy(id = "2", cabinet = "3", label = "OPEN.2A", doorType = " df ")
        val index = HardwoodCutlistIndex(documents = listOf(
            document(drawer, drawer.copy(doorType = "P"), drawer.copy(doorType = "FF")),
            document(second, drawer.copy(doorType = "BE"), drawer.copy(doorType = "")),
            document(drawer).copy(docType = HardwoodDocType.NAILER_CUT_LIST),
        ))

        assertEquals(listOf(drawer, second), drawerFrontsFrom(index))
    }

    @Test
    fun `grouping uses finished sizes and resolves rooms without merging same-size fronts`() {
        val second = drawer.copy(id = "2", cabinet = "3", label = "OPEN.2A")
        val third = drawer.copy(id = "3", cabinet = "12", width = "20", schedule = "Maple")
        val rows = listOf(drawer, second, third)
        val rooms = mapOf("12" to "Room #2 (Kitchen)")

        val materials = groupDrawerFronts(rows, DoorPanelGroupMode.ByMaterial, rooms)
        assertEquals(listOf("Maple", "White Oak"), materials.keys.toList())
        assertEquals(listOf(drawer, second), materials["White Oak"])
        val cabinets = groupDrawerFronts(rows, DoorPanelGroupMode.ByCabinet, rooms)
        assertEquals(listOf("Cabinet 3", "Cabinet 12"), cabinets.keys.toList())
        assertEquals(listOf(third, drawer), cabinets["Cabinet 12"])
        val byRoom = groupDrawerFronts(rows, DoorPanelGroupMode.ByRoom, rooms)
        assertEquals(listOf(third, drawer, second), byRoom["Room #2 (Kitchen)"])
    }

    @Test
    fun `legacy jobs without published front types are distinguished from typed jobs with no drawers`() {
        val legacy = document(drawer.copy(doorType = ""))
        val typed = document(drawer.copy(doorType = "P"))

        assertNull(drawerFrontsFrom(HardwoodCutlistIndex(documents = listOf(legacy))))
        assertEquals(emptyList<HardwoodDoorAssembly>(), drawerFrontsFrom(
            HardwoodCutlistIndex(documents = listOf(typed))
        ))
    }

    @Test
    fun `drawer front printout uses finished sizes with its own title and shared room filtering`() {
        val mdf = drawer.copy(schedule = "Paint Grade MDF")
        val otherRoom = drawer.copy(id = "2", cabinet = "3", room = "1")
        val source = buildDrawerFrontPrintSource(
            "742 - Test",
            listOf(mdf, otherRoom),
            mapOf("12" to "Room #2 (Kitchen)"),
        )
        val defaults = defaultSelection(source)
        assertEquals(setOf("Paint Grade MDF", "White Oak"), defaults.materials)

        val model = buildCutListModel(
            source,
            defaults.copy(roomTags = true, rooms = setOf("Room #2 (Kitchen)")),
            "9 December, 2026",
        )
        assertEquals(1, model.totalPieces)
        val blocks = layoutDoorPanelCutList(model, object : TextMeasurer {
            override fun width(text: String, sizePt: Float, bold: Boolean) = text.length * sizePt * 0.5f
        }).single().blocks

        assertEquals("Drawer Front List", blocks.filterIsInstance<TitleBlock>().single().title)
        assertEquals("742 · Drawer Front List · Page 1 of 1", blocks.filterIsInstance<FooterBlock>().single().text)
        assertTrue(blocks.filterIsInstance<MaterialHeaderBlock>().single().text.endsWith("Units: Each"))
        val columns = blocks.filterIsInstance<TableHeaderBlock>().single().columns
        assertEquals("Height", columns.single { it.key == ColumnKey.LENGTH }.title)
        val cells = blocks.filterIsInstance<RowBlock>().single().cells
        assertEquals(listOf("17"), cells[ColumnKey.WIDTH])
        assertEquals(listOf("6.375"), cells[ColumnKey.LENGTH])
        assertEquals(listOf("12"), cells[ColumnKey.CABINET])
        assertEquals(listOf("Kitchen"), cells[ColumnKey.ROOM])
        assertTrue(cells.getValue(ColumnKey.DESCRIPTION).joinToString(" ").contains("OPEN.1A"))
    }

    private fun document(vararg doors: HardwoodDoorAssembly) = HardwoodDocumentIndex(
        docType = HardwoodDocType.DOOR_CUT_LIST,
        sourceKind = "CV_METADATA",
        doors = doors.toList(),
    )
}
