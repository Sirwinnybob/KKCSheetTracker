package com.kkc.sheettracker.ui.mixes

import com.kkc.sheettracker.data.cnc.*
import com.kkc.sheettracker.data.mixfiles.*
import com.kkc.sheettracker.data.models.Material
import com.kkc.sheettracker.data.models.SheetStatus
import org.junit.Assert.*
import org.junit.Test

class RemainingMixFrontendTest {
    private val entries = listOf("P1.pgm", "P2.pgm").map {
        MixFileEntry("C:\\Job\\$it", it, linkedMapOf("R" to "3"), "AD", 3, null, true, false)
    }
    private val mix = MixFileRow("Run.mix", MixFileKind.MIX, null, null, "mix-sha", "Run.FRZ", true, null, null, entries)
    private val frz = mix.copy(file = "Run.FRZ", kind = MixFileKind.FRZ, revision = "frz-sha", companion = "Run.mix",
        entries = entries.reversed().map { it.copy(remaining = 0) })
    private val catalog = MixFilesCatalog("Job", "Oak", "folder-sha", listOf(mix, frz,
        frz.copy(file = "OLD1_Run.FRZ", kind = MixFileKind.REVISION, revisionOf = "Run.FRZ", revisionNumber = 1),
        frz.copy(file = "Orphan.FRZ", companion = null)))

    @Test fun redAndBlueShowPlainMixAndOfferRemainingFromTabletStatus() {
        for (machine in CncMachines.all) {
            val material = MaterialMixesInput(machine, Material("Oak.pdf", "Oak", 2), CatalogState.Live(catalog),
                listOf(SheetPage(1, listOf("P1.pgm"), false, false, null), SheetPage(2, listOf("P2.pgm"), false, false, null)),
                mapOf(1 to SheetStatus.COMPLETE))
            val status = MixServiceStatus(features = setOf("mix-only-workflow"), machineId = machine.id)
            val ui = buildMixesUi(MixesUiInput(listOf(material), "Oak", selectedMachineId = machine.id, serviceStatus = status))
            assertEquals(listOf("run.mix"), ui.tabs.map { it.key })
            assertTrue(ui.tabs.none { it.interrupted || it.companionMismatch })
            assertTrue(ui.remainingMixAvailable)
            assertFalse(ui.access!!.frz)
            assertEquals(listOf(2), ui.groups!!.remaining.map { (it.item as MixItem.Sheet).page.pageNumber })
            assertTrue(ui.groups.remaining.none { it.disagreement })
            assertEquals(1, ui.groups.completed.size)
        }
    }

    @Test fun sessionHidesFrzAndStagesRemainingCopyWithoutChangingSource() {
        val session = MixesSession(frzEnabled = false)
        session.onCatalog(catalog)
        val visible = session.catalog!!
        assertEquals(listOf("Run.mix"), visible.files.map { it.file })
        val group = groupMixFiles(visible).single()
        assertTrue(session.startRemaining(group, listOf("P1.pgm")))
        assertEquals(listOf("P2.pgm"), session.draft!!.entries.map { it.source!!.pgm })
        assertEquals(3, session.draft!!.entries.single().quantity)
        assertEquals(mix.entries, session.draft!!.copySource!!.entries)
        assertEquals(catalog.files.size, 4) // Projection never mutates the raw/cache snapshot.
    }

    @Test fun hiddenFrzUpdatesDoNotInterruptAnOpenMixDraft() {
        val session = MixesSession(frzEnabled = false)
        session.onCatalog(catalog)
        val group = groupMixFiles(session.catalog!!).single()
        session.edit(group, emptyList()) { MixDrafts.setQuantity(it, it.entries.first().id, 2, null) }
        val draft = session.draft
        session.onCatalog(catalog.copy(folderRevision = "frz-updated",
            files = catalog.files.map { if (it.kind == MixFileKind.FRZ) it.copy(revision = "new-frz") else it }))
        assertFalse(session.conflict)
        assertEquals(draft, session.draft)
        // An actual MIX change must still conflict with the open draft.
        session.onCatalog(catalog.copy(folderRevision = "mix-updated",
            files = catalog.files.map { if (it.kind == MixFileKind.MIX) it.copy(revision = "new-mix") else it }))
        assertTrue(session.conflict)
    }
}
