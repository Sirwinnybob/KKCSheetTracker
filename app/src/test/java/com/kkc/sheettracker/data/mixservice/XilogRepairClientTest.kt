package com.kkc.sheettracker.data.mixservice

import com.google.gson.JsonParser
import com.kkc.sheettracker.data.cnc.CncMachines
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class XilogRepairClientTest {
    @Test fun previewAndApplyUseTheSameMachineProgramAndProposal() = runBlocking {
        MockWebServer().use { server ->
            val id = "f".repeat(32)
            val originalHash = "a".repeat(64)
            val proposalHash = "b".repeat(64)
            val view = """"panel":{"width":96,"height":48,"unit":"in"},"geometry":[],"warningCount":0"""
            server.enqueue(MockResponse().setBody("""
                {"ok":true,"machineId":"scm","program":"R560202N.pgm","corners":1,"canApply":true,
                 "expectedSha256":"$originalHash","proposalSha256":"$proposalHash",
                 "original":{$view,"partOverlaps":[{"at":[4,2],"line":10,"tool":104}]},
                 "proposed":{$view,"partOverlaps":[]}}
            """.trimIndent()))
            server.enqueue(MockResponse().setResponseCode(202).setBody("""{"ok":true,"operation":{"id":"$id"}}"""))
            server.enqueue(MockResponse().setBody("""{"ok":true,"operation":{"id":"$id","state":"running"}}"""))
            server.enqueue(MockResponse().setBody("""
                {"ok":true,"operation":{"id":"$id","kind":"pgm_corner_repair","state":"completed","job":"Test Job",
                 "material":"19mm","result":{"ok":true,"requestId":"apply-1",
                 "files":[{"name":"R560202N.pgm","status":"succeeded"}]}}}
            """.trimIndent()))
            val machine = CncMachines.scm.copy(baseUrl = server.url("/").toString())
            val repair = XilogRepairClient(machine, "Test Job", "19mm", "R560202N.pgm")
            val draft = repair.preview()
            assertEquals(104, draft.original.partOverlaps.single().tool)
            assertTrue(draft.proposed.partOverlaps.isEmpty())
            val preview = server.takeRequest()
            val path = listOf("jobs", "Test Job", "materials", "19mm", "pgms", "R560202N.pgm", "overlap-repair")
            assertEquals(path + "preview", preview.requestUrl!!.pathSegments)
            assertEquals(1, server.requestCount)

            repair.apply(draft, "apply-1")
            val apply = server.takeRequest()
            assertEquals(path + "apply", apply.requestUrl!!.pathSegments)
            val body = JsonParser.parseString(apply.body.readUtf8()).asJsonObject
            assertEquals("scm", body["machineId"].asString)
            assertEquals(originalHash, body["expectedSha256"].asString)
            assertEquals(proposalHash, body["proposalSha256"].asString)
            assertEquals("/operations/$id", server.takeRequest().path)
            assertEquals("/operations/$id", server.takeRequest().path)
        }
    }
}
