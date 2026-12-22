package com.kkc.sheettracker.ui.viewer

import com.kkc.sheettracker.data.mixservice.DEFAULT_RENEST_INSTRUCTION
import com.kkc.sheettracker.testutil.SourceFiles
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class XilogPartPickTest {
    private fun source(name: String) = SourceFiles.mainSource("com/kkc/sheettracker/ui/viewer/$name").readText()

    @Test fun aHoldStartsPickingThenTapsAddAndRemove() {
        val picks = XilogPartPicks().apply { pickable = setOf(4, 9) }
        assertFalse(picks.tapPicks(4))
        picks.toggle(4)
        assertTrue(picks.tapPicks(9))
        picks.toggle(9)
        assertEquals(setOf(4, 9), picks.parts)
        assertEquals(9, picks.latest)
        picks.toggle(4)
        assertEquals(setOf(9), picks.parts)
        assertNull(picks.latest)
        picks.clear()
        assertFalse(picks.tapPicks(9))
    }

    @Test fun picksStayPutWhileNothingIsPickableAndSkipUnplacedParts() {
        val picks = XilogPartPicks().apply { pickable = setOf(4) }
        picks.toggle(4)
        picks.toggle(7)
        assertEquals(setOf(4), picks.parts)
        picks.pickable = emptySet()
        assertFalse(picks.tapPicks(4))
        picks.toggle(4)
        assertEquals(setOf(4), picks.parts)
    }

    @Test fun openingInstructionDoesNotCallPickedPartsBad() {
        assertFalse(DEFAULT_RENEST_INSTRUCTION.contains("bad", ignoreCase = true))
    }

    @Test fun previewAndPartListShareOnePickSetAndReadOnlyHasNone() {
        assertTrue(source("XilogTopViewDialog.kt").contains("onClick = { requestRenest(picked) }"))
        val viewer = source("SheetViewerScreen.kt")
        assertTrue(viewer.contains("picks = partPicks.takeUnless { pdfMarkupReadOnly },"))
        assertTrue(viewer.contains("picks = partPicks,"))
        assertTrue(viewer.contains("partPicks.tapPicks(part.number)"))
        assertTrue(viewer.contains("part.number in partPicks.pickable"))
    }
}
