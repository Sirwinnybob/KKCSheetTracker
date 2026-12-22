package com.kkc.sheettracker.ui.viewer

import com.kkc.sheettracker.data.mixservice.XilogRenestClient
import com.kkc.sheettracker.data.mixservice.RenestSheet
import com.kkc.sheettracker.data.models.PageMetadata
import kotlinx.coroutines.Job
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.util.Base64
import java.util.zip.DeflaterOutputStream

class XilogRenestReviewTest {
    @Test fun offersOnlyCompatibleMarkedPagesAndKeepsTheOpenSheetFirst() {
        val anchor = RenestSheet(3, "R010103N.pgm", listOf(7))
        fun page(i: Int) = PageMetadata(pageNumber = i, sheetFiles = listOf("R01010${i}N"),
            sheetDimensions = listOf(48.0, 96.0))
        val pages = listOf(page(1), page(2), page(3), page(4).copy(doubleSided = true),
            page(5).copy(hiddenInApp = true), page(6).copy(isPartListContinuation = true),
            page(7).copy(sheetDimensions = listOf(48.0, 120.0)), page(8).copy(trackingExcluded = true))
        val pair = page(9).copy(doubleSided = true, sheetFiles = listOf("R010109A", "R010109Z"))
        val otherRun = pair.copy(pageNumber = 10, sheetFiles = listOf("R020110A", "R020110Z"))
        val otherMaterial = pair.copy(pageNumber = 11, sheetFiles = listOf("R010211A", "R010211Z"))
        val mixed = matchingRemakeSheets(anchor, pages + pair + otherRun + otherMaterial, true) { setOf(7) }
        assertEquals(RenestSheet(9, "R010109Z.pgm", listOf(7)), mixed.last())
        val first = RenestSheet(9, "R010109A.pgm", listOf(7))
        assertEquals(listOf(first, anchor), matchingRemakeSheets(first, listOf(pair, page(3)), true) { setOf(7) })
        val groups = matchingRemakeSheets(anchor, pages, true) { if (it == 2) emptySet() else setOf(7) }
        assertEquals(listOf(anchor, RenestSheet(1, "R010101N.pgm", listOf(7))), groups)
        assertEquals(emptyList<RenestSheet>(), matchingRemakeSheets(anchor, pages, false) { setOf(1) })
    }

    @Test fun dismissesPartDetailsOnEveryProposalButKeepsThemOpenForQuestions() = runBlocking {
        MockWebServer().use { server ->
            val revision = "a".repeat(64)
            val program = "R560201Z.pgm"
            val response = """{"ok":true,"version":2,"machineId":"scm","program":"$program",
                "expectedSha256":"$revision","metadataRevision":"$revision""""
            val view = """{"panel":{"width":96,"height":48,"unit":"in"},"geometry":[],"warningCount":0}"""
            val proposal = """$response,"proposalSha256":"$revision","mode":"pack","skinPassAdded":false,
                "parts":1,"partNumbers":[4],"original":$view,"proposed":$view}"""
            server.enqueue(MockResponse().setBody("""$response,"question":"Pack at the pins?"}"""))
            server.enqueue(MockResponse().setBody(proposal))
            server.enqueue(MockResponse().setBody(proposal))
            var selectedPart: Int? = 4
            val client = XilogRenestClient(server.url("/").toString(), "scm", "736 - Test", "736 - Plywood.pdf",
                1, program, "in")
            val review = XilogRenestReview(client, this, program, onProposal = { selectedPart = null })
            suspend fun finishTurn() = coroutineContext[Job]!!.children.toList().forEach { it.join() }

            review.preview(listOf(4), revision)
            finishTurn()
            assertEquals("Pack at the pins?", review.question)
            assertEquals(4, selectedPart)

            review.send("Yes")
            finishTurn()
            assertEquals(listOf(4), review.proposal?.partNumbers)
            assertNull(selectedPart)

            selectedPart = 7
            review.send("Keep this layout")
            finishTurn()
            assertEquals(listOf(4), review.proposal?.partNumbers)
            assertNull(selectedPart)
        }
    }

    @Test fun aRefusedSaveShowsTheReasonAndKeepsTheProposalForARetry() = runBlocking {
        MockWebServer().use { server ->
            val revision = "a".repeat(64)
            val program = "R560201Z.pgm"
            val view = """{"panel":{"width":96,"height":48,"unit":"in"},"geometry":[],"warningCount":0}"""
            server.enqueue(MockResponse().setBody("""{"ok":true,"version":2,"machineId":"scm","program":"$program",
                "expectedSha256":"$revision","metadataRevision":"$revision","proposalSha256":"$revision",
                "mode":"pack","skinPassAdded":false,"parts":1,"partNumbers":[4],"original":$view,"proposed":$view}"""))
            fun refuse(status: Int, code: String, reason: String) = server.enqueue(MockResponse()
                .setResponseCode(status).setBody("""{"ok":false,"code":"$code","error":"$reason"}"""))
            refuse(409, "machine_busy_with_pgm", "The machine is cutting a selected PGM.")
            refuse(500, "internal", "Disk is full.")
            refuse(409, "preview_changed", "The proposed remake changed. Preview it again.")
            val client = XilogRenestClient(server.url("/").toString(), "scm", "736 - Test", "736 - Plywood.pdf",
                1, program, "in")
            val review = XilogRenestReview(client, this, program, onProposal = {})
            suspend fun finishTurn() = coroutineContext[Job]!!.children.toList().forEach { it.join() }
            fun lastFailure() = (review.log.last() as RenestChatEntry.Failure).text

            review.preview(listOf(4), revision)
            finishTurn()
            server.takeRequest()
            review.apply()
            finishTurn()
            assertEquals("Not saved. The machine is cutting a selected PGM. Then tap Save remake sheet again.", lastFailure())
            assertEquals(listOf(4), review.proposal?.partNumbers)
            val first = server.takeRequest().body.readUtf8()

            review.apply()
            finishTurn()
            assertEquals("The save could not be confirmed. Disk is full. " +
                "Tap Save remake sheet again to check the same request.", lastFailure())
            assertEquals(first, server.takeRequest().body.readUtf8())

            review.apply()
            finishTurn()
            assertEquals("The proposed remake changed. Preview it again.", lastFailure())
            assertNull(review.proposal)
        }
    }

    @Test fun materialSamplesFollowTheSelectedFaceAndLayout() = runBlocking {
        MockWebServer().use { server ->
            fun view(sample: Int): String {
                val compressed = ByteArrayOutputStream().apply {
                    DeflaterOutputStream(this).use { it.write(byteArrayOf(sample.toByte(), 0)) }
                }
                val depth = Base64.getEncoder().encodeToString(compressed.toByteArray())
                return """{"panel":{"width":96,"height":48,"unit":"in"},"geometry":[],"warningCount":0,
                    "stock":{"columns":1,"rows":1,"cellSize":96,"thickness":0.75,"depth":"$depth",
                    "palettes":[[16512489,12100992,2360375877],[3091238,5919302,1941998160]],
                    "unknownTools":[],"untooled":0}}"""
            }
            val revision = "a".repeat(64)
            val a = "R560201A.pgm"
            val z = "R560201Z.pgm"
            server.enqueue(MockResponse().setBody("""
                {"ok":true,"version":2,"machineId":"scm","program":"$z","expectedSha256":"$revision",
                 "metadataRevision":"$revision","proposalSha256":"$revision","mode":"pack","skinPassAdded":false,
                 "parts":1,"partNumbers":[4],"finishProgram":"$z","original":${view(30)},"proposed":${view(40)},
                 "firstFace":{"program":"$a","original":${view(10)},"proposed":${view(20)}}}
            """.trimIndent()))
            val client = XilogRenestClient(server.url("/").toString(), "scm", "736 - Test", "736 - Plywood.pdf",
                1, z, "in", a)
            val review = XilogRenestReview(client, this, z, onProposal = {})

            review.preview(listOf(4), revision)
            coroutineContext[Job]!!.children.toList().forEach { it.join() }
            assertEquals(40, review.view?.stock?.sample(0, 0))
            review.firstFace = true
            assertEquals(20, review.view?.stock?.sample(0, 0))
            review.proposed = false
            assertEquals(10, review.view?.stock?.sample(0, 0))
            review.firstFace = false
            assertEquals(30, review.view?.stock?.sample(0, 0))
        }
    }
}
