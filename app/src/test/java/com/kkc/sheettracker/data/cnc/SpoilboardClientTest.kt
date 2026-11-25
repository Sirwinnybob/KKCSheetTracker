package com.kkc.sheettracker.data.cnc

import com.google.gson.JsonParser
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class SpoilboardClientTest {
    @Test fun sendsFixToTheSelectedMachine() = runBlocking {
        MockWebServer().use { server ->
            val client = SpoilboardClient(server.url("/").toString())
            server.enqueue(MockResponse().setBody("""{"ok":true}"""))
            assertEquals(SpoilboardResponse.Accepted, client.respond("warning", "T1", SpoilboardAction.FIX))
            val request = server.takeRequest()
            assertEquals("POST", request.method)
            assertEquals("/spoilboard/fix", request.path)
            val body = JsonParser.parseString(request.body.readUtf8()).asJsonObject
            assertEquals("warning", body.get("alertId").asString)
            assertEquals("tablet:T1", body.get("by").asString)
            assertFalse(body.has("scope"))
        }
    }

    @Test fun sendsTheSelectedIgnoreScopeToTheSelectedMachine() = runBlocking {
        MockWebServer().use { server ->
            val client = SpoilboardClient(server.url("/").toString())
            for ((action, scope) in listOf(
                SpoilboardAction.IGNORE_ONCE to "once",
                SpoilboardAction.IGNORE_FILE to "file",
            )) {
                server.enqueue(MockResponse().setBody("""{"ok":true}"""))
                assertEquals(SpoilboardResponse.Accepted, client.respond("warning", "T1", action))
                val request = server.takeRequest()
                assertEquals("POST", request.method)
                assertEquals("/spoilboard/ignore", request.path)
                val body = JsonParser.parseString(request.body.readUtf8()).asJsonObject
                assertEquals("warning", body.get("alertId").asString)
                assertEquals("tablet:T1", body.get("by").asString)
                assertEquals(scope, body.get("scope").asString)
            }
        }
    }

    @Test fun reportsConflictsAndReadOnlyResponses() = runBlocking {
        MockWebServer().use { server ->
            val client = SpoilboardClient(server.url("/").toString())
            server.enqueue(MockResponse().setResponseCode(409).setBody("""{"ok":false,"code":"alert_not_current"}"""))
            server.enqueue(MockResponse().setResponseCode(403).setBody("""{"ok":false,"error":"This machine is configured for read/preview only."}"""))
            assertEquals(SpoilboardResponse.Conflict, client.respond("warning", "T1", SpoilboardAction.FIX))
            assertEquals(SpoilboardResponse.Failed("This machine is configured for read/preview only."),
                client.respond("warning", "T1", SpoilboardAction.FIX))
        }
    }
}
