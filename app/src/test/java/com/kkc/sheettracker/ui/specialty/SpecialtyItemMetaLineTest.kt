package com.kkc.sheettracker.ui.specialty

import com.kkc.sheettracker.data.models.SpecialtyStation
import org.junit.Assert.assertEquals
import org.junit.Test

class SpecialtyItemMetaLineTest {

    @Test
    fun `lists the other stations an item is also under`() {
        assertEquals(
            "0/3 steps · also in Hardwoods",
            specialtyItemMetaLine(0, 3, listOf(SpecialtyStation.CNC, SpecialtyStation.HARDWOODS), sectionStation = "CNC")
        )
    }

    @Test
    fun `single station item shows only its steps`() {
        assertEquals("1/2 steps", specialtyItemMetaLine(1, 2, listOf(SpecialtyStation.SAW), sectionStation = "SAW"))
    }

    @Test
    fun `no section context means no also-in note`() {
        assertEquals("0/1 step", specialtyItemMetaLine(0, 1, listOf(SpecialtyStation.SAW, SpecialtyStation.EDGE_BANDER), sectionStation = null))
    }
}
