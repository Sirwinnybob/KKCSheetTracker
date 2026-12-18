package com.kkc.sheettracker.data.unified

import com.google.gson.JsonParser
import com.kkc.sheettracker.data.ProgressStore
import com.kkc.sheettracker.data.cnc.CncMachines
import com.kkc.sheettracker.data.mixfiles.CatalogState
import com.kkc.sheettracker.data.models.SheetStatus
import com.kkc.sheettracker.ui.components.scanJobDirectory
import com.kkc.sheettracker.ui.mixes.MaterialMixesInput
import com.kkc.sheettracker.ui.mixes.transferProgressSnapshot
import com.kkc.sheettracker.ui.viewer.loadCncDrawingForDisplay
import com.kkc.sheettracker.ui.viewer.loadPreferredCncSidecar
import com.kkc.sheettracker.ui.viewer.toSidecarPartOutlines
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class S2mCncMaterialTest {
    @get:Rule val temporary = TemporaryFolder()
    private val jobFolder = "743 - WIECHERT 88174 WYMORE"
    private val mdf = "743 - 1_4 MDF.pdf"

    private fun seedSample(): File {
        val fixture = File(System.getProperty("kkc.cncFixtures"), "$jobFolder/CNC/.metadata")
        check(fixture.isDirectory) { "Missing CNC test metadata at $fixture" }
        val cnc = File(temporary.root, "$jobFolder/CNC").apply { mkdirs() }
        check(fixture.copyRecursively(File(cnc, ".metadata")))
        val jobMetadata = File(cnc.parentFile, ".metadata").apply { mkdirs() }
        File(jobMetadata, "deployment_gate.json").writeText("""{"deployed":true}""")
        return cnc
    }

    @Test
    fun siblingPhaseRemakeAppearsUnderDestinationJobWithOriginalTrackerIdentity() {
        val folder = "365a - EXAMPLE"
        val cnc = temporary.newFolder(folder, "CNC")
        val metadata = File(cnc, ".metadata").apply { mkdir() }
        val published = File(cnc.parentFile, ".metadata").apply { mkdir() }
        File(published, "deployment_gate.json").writeText("""{"deployed":true}""")
        val material = "001 REMAKE - 19mm Pre_Finished"
        File(cnc, "365c - $material.pdf").writeText("unrelated PDF")
        File(published, "cache_static.json").writeText(
            """{"jobInfo":{"folderName":"$folder","jobNumber":"365a","jobName":"EXAMPLE"},
                "cncJob":{"folderName":"$folder","jobNumber":"365a","jobName":"EXAMPLE","materials":[]}}"""
        )
        val engine = FileBackedUnifiedMetadataEngine(temporary.root.path, false)
        fun snapshot() = checkNotNull(engine.getCncSnapshot(folder)).job
        assertTrue(snapshot().materials.isEmpty())
        val trackingFile = "365b - $material.pdf"
        fun export(number: String, remake: Boolean = true, key: String = "$number - $material.pdf") {
            File(metadata, "$number - $material.json").writeText(
                """{"source":"s2m","jobNumber":"$number","jobName":"$folder","material":"$material",
                    "remake":$remake,"trackingFile":"$key","fileFingerprint":"s2m-R22",
                    "pages":[{"pageNumber":1,"sheetId":"R220101N"}]}"""
            )
        }
        export("365b")
        export("365c", remake = false)
        export("365d", key = "999a - $material.pdf")
        export("366b")
        export("365b-27")
        export("365bb")

        val job = snapshot()
        assertEquals("365a", job.jobNumber)
        val sheet = job.materials.single()
        assertEquals(material, sheet.materialName)
        assertEquals(trackingFile, sheet.pdfFilename)
        assertEquals("s2m-R22", sheet.fileFingerprint)
        assertTrue(sheet.metadata!!.remake)
        assertEquals("Remake", sheet.metadata.remakeLabel)
        val progress = ProgressStore(temporary.root, "test-tablet", File(temporary.root, "local"))
        progress.markSheetComplete(folder, sheet.pdfFilename, 1, sheet.fileFingerprint)
        assertTrue(progress.isSheetComplete(folder, trackingFile, 1, "s2m-R22"))
        assertFalse(progress.isSheetComplete(folder, "365a - $material.pdf", 1, "s2m-R22"))
    }

    @Test
    fun yearNumberedFolderDiscoveryKeepsMaterialAndProgressKeysIntact() {
        val folder = "007A-27 - EXAMPLE JOB - KITCHEN"
        val cnc = temporary.newFolder(folder, "CNC")
        val jobMetadata = File(cnc.parentFile, ".metadata").apply { mkdir() }
        File(jobMetadata, "deployment_gate.json").writeText("""{"deployed":true}""")
        val cncMetadata = File(cnc, ".metadata").apply { mkdir() }
        val trackingFile = "007a-27 - Maple.pdf"
        File(cncMetadata, "007a-27 - Maple.json").writeText(
            """{"source":"s2m","material":"Maple","trackingFile":"$trackingFile",
                "fileFingerprint":"maple-run","pages":[{"pageNumber":1}]}"""
        )
        val remake = "007-27 - REMAKE - Birch.pdf"
        File(cnc, remake).writeText("fixture PDF")
        val phaseRemake = "007b-27 - REMAKE - Oak.pdf"
        for (key in listOf(phaseRemake, "007b-28 - REMAKE - Oak.pdf", "007b - REMAKE - Oak.pdf")) {
            File(cncMetadata, key.removeSuffix(".pdf") + ".json").writeText(
                """{"source":"s2m","jobNumber":"${key.substringBefore(" - ")}","material":"REMAKE - Oak",
                    "remake":true,"trackingFile":"$key","fileFingerprint":"oak-run","pages":[{"pageNumber":1}]}"""
            )
        }
        for (other in listOf("007 - Legacy.pdf", "007-28 - Other year.pdf", "007b-27 - Other phase.pdf")) {
            File(cnc, other).writeText("fixture PDF")
        }
        val engine = FileBackedUnifiedMetadataEngine(temporary.root.path, false) { UnifiedPdfPageCountResult(1) }
        val job = engine.listJobs().single()
        assertEquals(folder, job.folderName)
        assertEquals("007A-27", job.jobNumber)
        assertEquals("EXAMPLE JOB - KITCHEN", job.jobName)

        val snapshot = checkNotNull(engine.getCncSnapshot(job.folderName)).job
        assertEquals("007A-27", snapshot.jobNumber)
        assertEquals(setOf(trackingFile, remake, phaseRemake), snapshot.materials.map { it.pdfFilename }.toSet())
        val maple = snapshot.materials.single { it.pdfFilename == trackingFile }
        val progress = ProgressStore(temporary.root, "year-tablet", File(temporary.root, "local"))
        progress.markSheetComplete(folder, maple.pdfFilename, 1, maple.fileFingerprint)
        val event = File(cnc, ".tracker/events/year-tablet.ndjson").readLines().single()
        val payload = JsonParser.parseString(event).asJsonObject.getAsJsonObject("payload")
        assertEquals(trackingFile, payload["file"].asString)
        assertEquals("maple-run", payload["fileFingerprint"].asString)
        val reopened = ProgressStore(temporary.root, "year-tablet", File(temporary.root, "local"))
        assertTrue(reopened.isSheetComplete(folder, trackingFile, 1, "maple-run"))
    }

    @Test
    fun listsRealMaterialsAndPreviewsWithOrWithoutALeftoverPdf() {
        val cnc = seedSample()
        val leftover = File(cnc, mdf).apply { writeText("stale PDF") }
        File(cnc, ".metadata/743 - orphan.json").writeText("""{"pdfFilename":"743 - orphan.pdf"}""")
        val pdfsOpened = mutableListOf<String>()
        val engine = FileBackedUnifiedMetadataEngine(temporary.root.path, false) {
            pdfsOpened += it.name
            UnifiedPdfPageCountResult(99)
        }

        val materials = engine.getCncSnapshot(jobFolder)!!.job.materials
        assertEquals(listOf(1, 1, 6), materials.map { it.pageCount })
        assertEquals(emptyList<String>(), pdfsOpened)
        val signature = engine.getSignatures(jobFolder).staticSignature
        leftover.writeText("stale PDF changed on disk")
        assertEquals(signature, engine.getSignatures(jobFolder).staticSignature)
        val material = materials.single { it.pdfFilename == mdf }
        assertFalse(material.hasPdf)
        assertEquals("s2m-R75-7873728230f26cb9", material.fileFingerprint)
        val page = material.metadata!!.pages.single()
        assertEquals("cv_placement", page.ocrSource)
        assertEquals(1288, page.ocrImageHeight)
        assertTrue(page.parts.isNotEmpty() && !page.partBoxes.isNullOrEmpty())
        val shape = page.toSidecarPartOutlines().getValue(1).single()
        assertEquals(listOf(7 to 450, 804 to 450, 804 to 7, 7 to 7), shape.polygon.map { it.x.toInt() to it.y.toInt() })
        for (asset in listOf(page.thumbnailJxlPath, page.diagramJxlPath)) {
            val image = loadPreferredCncSidecar(File(cnc, mdf), null, asset) { it }
            assertEquals("jxl", image?.extension)
            assertTrue(image!!.length() > 0)
        }
        assertEquals(
            page.thumbnailJxlPath!!.substringAfterLast('/'),
            loadCncDrawingForDisplay(
                sidecar = { null },
                embeddedPdfImage = { error("A missing diagram must not open the stale PDF") },
                thumbnail = { loadPreferredCncSidecar(File(cnc, mdf), null, page.thumbnailJxlPath) { it.name } },
                hasPdf = material.hasPdf
            )
        )

        val mixes = MaterialMixesInput(CncMachines.scm, material, CatalogState.Loading)
        assertEquals(page.thumbnailJxlPath, mixes.pages.single().thumbnailJxlPath)
        assertFalse(mixes.pages.single().hasPdf)
        val entry = transferProgressSnapshot(jobFolder, mixes, 1).entries.single()
        assertEquals(mdf, entry.pdfFilename)
        assertEquals(material.fileFingerprint, entry.fileFingerprint)
        assertTrue(entry.pgms.isNotEmpty())

        File(cnc, "743 - Legacy.pdf").writeText("legacy")
        assertEquals(
            listOf("743 - Legacy.pdf"),
            scanJobDirectory(cnc.parentFile!!).filterNot { it.isDirectory }.map { it.name }
        )
    }

    @Test
    fun sidecarOverridesPublishedCacheAndReplaceResetsTrackers() {
        val cnc = seedSample()
        val sidecar = File(cnc, ".metadata/743 - 1_4 MDF.json")
        val published = File(cnc.parentFile, ".metadata/cache_static.json")
        published.writeText(
            """{"jobInfo":{"folderName":"$jobFolder","jobNumber":"743","jobName":"WYMORE"},
                "cncJob":{"folderName":"$jobFolder","jobNumber":"743","jobName":"WYMORE","materials":[
                    {"pdfFilename":"$mdf","materialName":"Stale cached PDF","pageCount":90,"fileFingerprint":"100_200"}
                ]}}"""
        )
        check(published.setLastModified(System.currentTimeMillis() + 60_000))
        val engine = FileBackedUnifiedMetadataEngine(temporary.root.path, false)
        val progress = ProgressStore(temporary.root, "test-tablet", File(temporary.root, "local"))
        fun mdfMaterial() = engine.getCncSnapshot(jobFolder)!!.job.materials.single { it.pdfFilename == mdf }

        val initial = mdfMaterial()
        assertEquals("1_4 MDF", initial.materialName)
        assertEquals(1, initial.pageCount)
        progress.markSheetViewed(jobFolder, initial.pdfFilename, 1, initial.fileFingerprint)
        progress.markSheetRenested(jobFolder, initial.pdfFilename, 1, initial.fileFingerprint)
        progress.markSheetComplete(jobFolder, initial.pdfFilename, 1, initial.fileFingerprint)
        assertTrue(progress.isSheetComplete(jobFolder, initial.pdfFilename, 1, initial.fileFingerprint))
        progress.toggleBadPart(jobFolder, initial.pdfFilename, 1, initial.fileFingerprint, 1)
        progress.submitPendingBadParts(jobFolder, initial.pdfFilename, initial.fileFingerprint)
        val events = File(cnc, ".tracker/events/test-tablet.ndjson").readLines().map { JsonParser.parseString(it).asJsonObject }
        assertEquals(
            listOf("view", "set_skipped_true", "set_skipped_false", "set_complete_true", "set_bad_part_true", "bad_part_submitted"),
            events.map { it["op"].asString }
        )
        events.forEach { event ->
            val payload = event.getAsJsonObject("payload")
            assertEquals(mdf, payload["file"].asString)
            assertEquals(initial.fileFingerprint, payload["fileFingerprint"].asString)
        }

        val replacement = " replacement:opaque-identifier "
        sidecar.writeText(sidecar.readText().replace(initial.fileFingerprint, replacement))
        assertEquals(replacement, mdfMaterial().fileFingerprint)
        // Simulate a second Replace before the worker republishes its cache.
        sidecar.writeText(sidecar.readText().replace(replacement, " $replacement "))
        assertTrue(engine.refreshJobDeep(jobFolder))
        val current = mdfMaterial()
        assertEquals(" $replacement ", current.fileFingerprint)
        assertEquals(SheetStatus.NOT_STARTED, progress.getSheetStatus(jobFolder, current.pdfFilename, 1, current.fileFingerprint))
        assertFalse(progress.isSheetRenested(jobFolder, current.pdfFilename, 1, current.fileFingerprint))
        assertEquals(emptySet<Int>(), progress.getBadParts(jobFolder, current.pdfFilename, 1, current.fileFingerprint))
        progress.markSheetComplete(jobFolder, current.pdfFilename, 1, current.fileFingerprint)
        val reopened = ProgressStore(temporary.root, "test-tablet", File(temporary.root, "local"))
        assertTrue(reopened.isSheetComplete(jobFolder, current.pdfFilename, 1, current.fileFingerprint))
    }

    @Test
    fun archiveNeverAppliesFingerprintlessOrSameSizePdfProgressToS2m() {
        val cnc = seedSample()
        val sidecar = File(cnc, ".metadata/743 - 1_4 MDF.json")
        sidecar.writeText(sidecar.readText().replace("s2m-R75-7873728230f26cb9", "100_200"))
        val tracker = File(cnc, ".tracker").apply { mkdirs() }
        File(tracker, "old-tablet.json").writeText(
            """{"tabletId":"old-tablet","actions":[
                {"file":"$mdf","page":1,"action":"skip","timestamp":"2025-01-01T00:00:00Z"},
                {"file":"$mdf","page":1,"action":"complete","fileFingerprint":"100_100","timestamp":"2025-01-02T00:00:00Z"}
            ]}"""
        )
        val archiveProgress = ProgressStore(
            temporary.root, "test-tablet", File(temporary.root, "local"),
            readOnly = true, archiveFingerprintCompatibility = true
        )
        assertEquals(SheetStatus.NOT_STARTED, archiveProgress.getSheetStatus(jobFolder, mdf, 1, "100_200"))
    }
}
