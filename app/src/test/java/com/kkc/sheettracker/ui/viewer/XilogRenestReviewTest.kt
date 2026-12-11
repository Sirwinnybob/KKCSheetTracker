package com.kkc.sheettracker.ui.viewer

import com.kkc.sheettracker.data.mixservice.XilogRenestClient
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
