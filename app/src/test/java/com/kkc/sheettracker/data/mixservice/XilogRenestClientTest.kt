package com.kkc.sheettracker.data.mixservice

import com.google.gson.JsonParser
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class XilogRenestClientTest {
    @Test fun combinedApprovalKeepsBothInstancesOfTheSamePartNumber() = runBlocking {
        MockWebServer().use { server ->
            val sha = "a".repeat(64)
            val view = """{"panel":{"width":96,"height":48,"unit":"in"},"geometry":[],"warningCount":0}"""
            val sheets = listOf(RenestSheet(2, "R560202N.pgm", listOf(4)), RenestSheet(3, "R560203N.pgm", listOf(4)))
            val groups = com.google.gson.Gson().toJson(sheets)
            server.enqueue(MockResponse().setBody("""
                {"ok":true,"version":3,"machineId":"scm","program":"R560202N.pgm","expectedSha256":"$sha",
                 "proposalSha256":"$sha","metadataRevision":"$sha","mode":"pack","sheets":$groups,
                 "skinPassAdded":true,"parts":2,"partNumbers":[1,2],"original":$view,"proposed":$view}
            """.trimIndent()))
            server.enqueue(MockResponse().setBody("""{"ok":true,"program":"RAAAAAAN.pgm","material":"002 REMAKE - Fir"}"""))
            val client = XilogRenestClient(server.url("/").toString(), "scm", "736 - Test", "736 - Fir.pdf",
                2, "R560202N.pgm", "in")
            val draft = client.combine(sheets, sha, "pack")
            assertEquals(sheets, draft.sheets)
            client.apply(draft, "d".repeat(32))
            repeat(2) {
                val body = JsonParser.parseString(server.takeRequest().body.readUtf8()).asJsonObject
                assertEquals(3, body["version"].asInt)
                assertEquals(JsonParser.parseString(groups), body["sheets"])
                assertTrue(!body.has("partNumbers"))
            }
        }
    }

    @Test fun mixedRemakeReviewsAndSavesBothFacesFromAnNSheet() = runBlocking {
        MockWebServer().use { server ->
            val sha = "a".repeat(64)
            val view = """{"panel":{"width":96,"height":48,"unit":"in"},"geometry":[],"warningCount":0}"""
            val sheets = listOf(RenestSheet(2, "R560202N.pgm", listOf(4)), RenestSheet(3, "R560203Z.pgm", listOf(4)))
            val groups = com.google.gson.Gson().toJson(sheets)
            server.enqueue(MockResponse().setBody("""
                {"ok":true,"version":3,"machineId":"scm","program":"R560202N.pgm","expectedSha256":"$sha",
                 "proposalSha256":"$sha","metadataRevision":"$sha","mode":"pack","sheets":$groups,
                 "skinPassAdded":true,"parts":2,"partNumbers":[1,2],"original":$view,"proposed":$view,
                 "finishProgram":"R560203Z.pgm","firstFace":{"program":"R560203A.pgm","original":$view,"proposed":$view}}
            """.trimIndent()))
            server.enqueue(MockResponse().setBody("""{"ok":true,"program":"RAAAAAAZ.pgm","programs":["RAAAAAAA.pgm","RAAAAAAZ.pgm"],"material":"002 REMAKE - Fir"}"""))
            val client = XilogRenestClient(server.url("/").toString(), "scm", "736 - Test", "736 - Fir.pdf",
                2, "R560202N.pgm", "in")
            val draft = client.combine(sheets, sha, "pack")
            assertEquals(sheets, draft.sheets)
            assertEquals("R560203A.pgm", draft.first?.program)
            assertTrue(client.apply(draft, "d".repeat(32)).endsWith("RAAAAAAA.pgm / RAAAAAAZ.pgm"))
            repeat(2) {
                val body = JsonParser.parseString(server.takeRequest().body.readUtf8()).asJsonObject
                assertEquals(3, body["version"].asInt)
                assertEquals(JsonParser.parseString(groups), body["sheets"])
                assertTrue(!body.has("partNumbers"))
            }
        }
    }

    @Test fun savesTheReviewedSelectionUsingTheReadyJobsSheetIdentity() = runBlocking {
        MockWebServer().use { server ->
            val sha = "a".repeat(64)
            val proposalSha = "b".repeat(64)
            val metadataSha = "c".repeat(64)
            val view = """{"panel":{"width":96,"height":48,"unit":"in"},"geometry":[],"warningCount":0}"""
            server.enqueue(MockResponse().setBody("""
                {"ok":true,"version":2,"machineId":"scm","program":"R560202N.pgm","expectedSha256":"$sha",
                 "proposalSha256":"$proposalSha","metadataRevision":"$metadataSha","mode":"pack_y",
                 "skinPassAdded":true,"parts":2,"partNumbers":[4,7],"original":$view,"proposed":$view}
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
            assertEquals("pack_y", draft.mode)

            assertEquals("002 REMAKE - 19mm · RAAAAAAN.pgm", client.apply(draft, "d".repeat(32)))
            val apply = server.takeRequest()
            assertEquals("apply", apply.requestUrl?.pathSegments?.last())
            assertEquals("Approval must use a fresh connection", 0, apply.sequenceNumber)
            assertEquals(2, server.requestCount)
            val approved = JsonParser.parseString(apply.body.readUtf8()).asJsonObject
            assertEquals(listOf(4, 7), approved["partNumbers"].asJsonArray.map { it.asInt })
            assertEquals(metadataSha, approved["metadataRevision"].asString)
            assertEquals(proposalSha, approved["proposalSha256"].asString)
            assertEquals(2, approved["version"].asInt)
            assertEquals("pack_y", approved["mode"].asString)
        }
    }
    @Test fun reviewsBothFacesFromTheFirstProgram() = runBlocking {
        MockWebServer().use { server ->
            val sha = "a".repeat(64)
            val view = """{"panel":{"width":96,"height":48,"unit":"in"},"geometry":[],"warningCount":0}"""
            server.enqueue(MockResponse().setBody("""
                {"ok":true,"version":2,"machineId":"scm-new","program":"R560201A.pgm","expectedSha256":"$sha",
                 "proposalSha256":"$sha","metadataRevision":"$sha","mode":"isolate_corner","corner":[6,12],"skinPassAdded":false,
                 "parts":1,"partNumbers":[4],"finishProgram":"R560201Z.pgm","original":$view,"proposed":$view,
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
            assertEquals(listOf(4), draft.partNumbers)
            assertEquals(listOf(6.0, 12.0), draft.corner)
            assertEquals("001 REMAKE - Plywood · RAAAAAAA.pgm / RAAAAAAZ.pgm", client.apply(draft, "d".repeat(32)))
            server.takeRequest()
            val approved = JsonParser.parseString(server.takeRequest().body.readUtf8()).asJsonObject
            assertEquals(listOf(4), approved["partNumbers"].asJsonArray.map { it.asInt })
            assertEquals(listOf(6.0, 12.0), approved["corner"].asJsonArray.map { it.asDouble })
        }
    }

    @Test fun answersTheAssistantsQuestionForTheSameMarkedParts() = runBlocking {
        MockWebServer().use { server ->
            val sha = "a".repeat(64)
            val question = "Pack these parts at the pins or cut them in place?"
            val response = """
                {"ok":true,"version":2,"machineId":"scm","program":"R560202N.pgm","expectedSha256":"$sha",
                 "metadataRevision":"$sha","question":"$question"}
            """.trimIndent()
            server.enqueue(MockResponse().setBody(response))
            server.enqueue(MockResponse().setBody(response))
            val client = XilogRenestClient(server.url("/").toString(), "scm", "736 - Test", "736 - Plywood.pdf",
                1, "R560202N.pgm", "in")
            assertEquals(XilogRenestTurn.Question(question), client.preview(listOf(2, 5), sha))
            server.takeRequest()
            client.preview(listOf(2, 5), sha, listOf(listOf(question, "In place")))
            val reply = server.takeRequest()
            assertEquals("A reply must not reuse the previous turn's connection", 0, reply.sequenceNumber)
            assertEquals(2, server.requestCount)
            val next = JsonParser.parseString(reply.body.readUtf8()).asJsonObject
            assertEquals(listOf(2, 5), next["partNumbers"].asJsonArray.map { it.asInt })
            assertEquals(listOf(question, "In place"), next["replies"].asJsonArray.single().asJsonArray.map { it.asString })
            assertEquals(DEFAULT_RENEST_INSTRUCTION, next["instruction"].asString)
        }
    }

    @Test fun sendsTheOperatorsOwnInstruction() = runBlocking {
        MockWebServer().use { server ->
            val sha = "a".repeat(64)
            server.enqueue(MockResponse().setBody("""
                {"ok":true,"version":2,"machineId":"scm","program":"R560202N.pgm","expectedSha256":"$sha",
                 "metadataRevision":"$sha","question":"Pack or in place?"}
            """.trimIndent()))
            val client = XilogRenestClient(server.url("/").toString(), "scm", "736 - Test", "736 - Plywood.pdf",
                1, "R560202N.pgm", "in")
            client.preview(listOf(3), sha, instruction = "  Keep them where they were  ")
            val body = JsonParser.parseString(server.takeRequest().body.readUtf8()).asJsonObject
            assertEquals("Keep them where they were", body["instruction"].asString)
        }
    }

    @Test fun displaysTheVerifiersRefusalVerbatim() = runBlocking {
        MockWebServer().use { server ->
            val refusal = "Back face: The cutter at line 17 would extend beyond the sheet at the pins."
            server.enqueue(MockResponse().setResponseCode(400).setBody("""{"error":"$refusal"}"""))
            val client = XilogRenestClient(server.url("/").toString(), "scm", "593 - Test",
                "593 - Fir.pdf", 1, "R510802Z.pgm", "in")
            val failure = runCatching { client.preview(emptyList(), "a".repeat(64),
                instruction = "Re-nest all parts") }.exceptionOrNull()
            assertEquals(refusal, failure?.message)
        }
    }

}
