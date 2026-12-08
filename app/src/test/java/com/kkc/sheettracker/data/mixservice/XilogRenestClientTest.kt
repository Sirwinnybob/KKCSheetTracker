package com.kkc.sheettracker.data.mixservice

import com.google.gson.JsonParser
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class XilogRenestClientTest {
    @Test fun savesTheReviewedSelectionUsingTheReadyJobsSheetIdentity() = runBlocking {
        MockWebServer().use { server ->
            val sha = "a".repeat(64)
            val proposalSha = "b".repeat(64)
            val metadataSha = "c".repeat(64)
            val view = """{"panel":{"width":96,"height":48,"unit":"in"},"geometry":[],"warningCount":0}"""
            server.enqueue(MockResponse().setBody("""
                {"ok":true,"machineId":"scm","program":"R560202N.pgm","expectedSha256":"$sha",
                 "proposalSha256":"$proposalSha","metadataRevision":"$metadataSha","mode":"pack",
                 "skinPassAdded":true,"parts":2,"original":$view,"proposed":$view}
            """.trimIndent()))
            server.enqueue(MockResponse().setBody("""
                {"ok":true,"program":"RAAAAAAN.pgm","material":"002 REMAKE - 19mm","trackingFile":"736 - 002 REMAKE - 19mm.pdf"}
            """.trimIndent()))
            val client = XilogRenestClient(server.url("/").toString(), "scm", "736 - Test", "736 - 19mm.pdf",
                2, "R560202N.pgm", "in")
            val draft = (client.preview(listOf(4, 7), sha) as XilogRenestTurn.Proposal).value
            val preview = server.takeRequest()
            val previewUrl = requireNotNull(preview.requestUrl)
            assertEquals(listOf("api", "cnc", "jobs", "736 - Test", "sheets", "736 - 19mm.pdf", "2", "renest", "preview"),
                previewUrl.pathSegments)
            assertEquals("scm", previewUrl.queryParameter("machine"))
            assertEquals("R560202N.pgm", previewUrl.queryParameter("program"))
            assertEquals(1, server.requestCount)
            assertTrue(draft.skinPassAdded)

            assertEquals("002 REMAKE - 19mm · RAAAAAAN.pgm", client.apply(draft, "d".repeat(32)))
            val apply = server.takeRequest()
            assertEquals("apply", apply.requestUrl?.pathSegments?.last())
            val approved = JsonParser.parseString(apply.body.readUtf8()).asJsonObject
            assertEquals(listOf(4, 7), approved["partNumbers"].asJsonArray.map { it.asInt })
            assertEquals(metadataSha, approved["metadataRevision"].asString)
            assertEquals(proposalSha, approved["proposalSha256"].asString)
        }
    }
    @Test fun reviewsBothFacesFromTheFirstProgram() = runBlocking {
        MockWebServer().use { server ->
            val sha = "a".repeat(64)
            val view = """{"panel":{"width":96,"height":48,"unit":"in"},"geometry":[],"warningCount":0}"""
            server.enqueue(MockResponse().setBody("""
                {"ok":true,"machineId":"scm-new","program":"R560201A.pgm","expectedSha256":"$sha",
                 "proposalSha256":"$sha","metadataRevision":"$sha","mode":"pack","skinPassAdded":false,
                 "parts":1,"finishProgram":"R560201Z.pgm","original":$view,"proposed":$view,
                 "firstFace":{"program":"R560201A.pgm","original":$view,"proposed":$view}}
            """.trimIndent()))
            server.enqueue(MockResponse().setBody("""
                {"ok":true,"program":"RAAAAAAZ.pgm","programs":["RAAAAAAA.pgm","RAAAAAAZ.pgm"],
                 "material":"001 REMAKE - Plywood"}
            """.trimIndent()))
            val client = XilogRenestClient(server.url("/").toString(), "scm-new", "736 - Test", "736 - Plywood.pdf",
                1, "R560201A.pgm", "in", "R560201Z.pgm")
            val draft = (client.preview(listOf(7), sha) as XilogRenestTurn.Proposal).value
            assertEquals("R560201A.pgm", draft.first?.program)
            assertEquals("R560201Z.pgm", draft.finish.program)
            assertEquals("001 REMAKE - Plywood · RAAAAAAA.pgm / RAAAAAAZ.pgm", client.apply(draft, "d".repeat(32)))
        }

    @Test fun answersTheAssistantsQuestionForTheSameMarkedParts() = runBlocking {
        MockWebServer().use { server ->
            val sha = "a".repeat(64)
            val question = "Pack these parts at the pins or cut them in place?"
            val response = """
                {"ok":true,"machineId":"scm","program":"R560202N.pgm","expectedSha256":"$sha",
                 "metadataRevision":"$sha","question":"$question"}
            """.trimIndent()
            server.enqueue(MockResponse().setBody(response))
            server.enqueue(MockResponse().setBody(response))
            val client = XilogRenestClient(server.url("/").toString(), "scm", "736 - Test", "736 - Plywood.pdf",
                1, "R560202N.pgm", "in")
            assertEquals(XilogRenestTurn.Question(question), client.preview(listOf(2, 5), sha))
            server.takeRequest()
            client.preview(listOf(2, 5), sha, listOf(listOf(question, "In place")))
            val next = JsonParser.parseString(server.takeRequest().body.readUtf8()).asJsonObject
            assertEquals(listOf(2, 5), next["partNumbers"].asJsonArray.map { it.asInt })
            assertEquals(listOf(question, "In place"), next["replies"].asJsonArray.single().asJsonArray.map { it.asString })
            assertEquals(DEFAULT_RENEST_INSTRUCTION, next["instruction"].asString)
        }
    }

    @Test fun sendsTheOperatorsOwnInstruction() = runBlocking {
        MockWebServer().use { server ->
            val sha = "a".repeat(64)
            server.enqueue(MockResponse().setBody("""
                {"ok":true,"machineId":"scm","program":"R560202N.pgm","expectedSha256":"$sha",
                 "metadataRevision":"$sha","question":"Pack or in place?"}
            """.trimIndent()))
            val client = XilogRenestClient(server.url("/").toString(), "scm", "736 - Test", "736 - Plywood.pdf",
                1, "R560202N.pgm", "in")
            client.preview(listOf(3), sha, instruction = "  Keep them where they were  ")
            val body = JsonParser.parseString(server.takeRequest().body.readUtf8()).asJsonObject
            assertEquals("Keep them where they were", body["instruction"].asString)
        }
    }
    }

}
