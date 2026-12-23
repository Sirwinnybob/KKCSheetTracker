package com.kkc.sheettracker.data.mixservice

import com.kkc.sheettracker.data.cnc.CncMachines
import java.io.ByteArrayOutputStream
import java.util.Base64
import java.util.zip.DeflaterOutputStream
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class XilogTopViewClientTest {
    @Test fun decodesMaterialDepthAndBothDesktopLineColors() = runTest {
        MockWebServer().use { server ->
            val machine = CncMachines.scmNew.copy(baseUrl = server.url("/").toString())
            val compressed = ByteArrayOutputStream().apply {
                DeflaterOutputStream(this).use { it.write(byteArrayOf(0, 0, 0, 64, -1, -1, 0, 0)) }
            }
            val depth = Base64.getEncoder().encodeToString(compressed.toByteArray())
            val stock = """"stock":{"columns":2,"rows":2,"cellSize":50,"origin":[1,2],"thickness":18,
                "depth":"$depth","palettes":[[16512489,12100992,2360375877],[3091238,5919302,1941998160]],
                "unknownTools":[42],"untooled":0},"""
            val body = response()
                .replace("\"warningCount\"", stock + "\"warningCount\"")
                .replace("\"diameter\":8", "\"diameter\":8,\"colors\":[14251782,16098596],\"through\":true")
            server.enqueue(MockResponse().setBody(body))
            val window = XilogMaterialWindow(1f, 2f, 3f, 4f, .05f)
            val view = XilogTopViewClient(machine).load("Job", "Material", "part A.pgm", materialLayer = true, window = window)
            val request = server.takeRequest().requestUrl!!
            assertEquals("true", request.queryParameter("material"))
            assertEquals("1.0,2.0,3.0,4.0,0.05", request.queryParameter("window"))
            val surface = requireNotNull(view.stock)
            assertEquals(0, surface.sample(0, 0))
            assertEquals(16384, surface.sample(1, 0))
            assertEquals(65535, surface.sample(0, 1))
            assertEquals(listOf(42), surface.unknownTools)
            assertEquals(XilogPoint(1f, 2f), surface.origin)
            val bore = view.geometry.single() as XilogShape.Bore
            assertEquals(14251782, bore.style?.light)
            assertEquals(16098596, bore.style?.dark)
            assertTrue(bore.style?.through == true)
        }
    }
    @Test fun listsPgmOnlyRemakeMaterialsFromCncInventory() = runTest {
        MockWebServer().use { server ->
            val machine = CncMachines.scm.copy(baseUrl = server.url("/").toString())
            val client = XilogTopViewClient(machine)
            server.enqueue(MockResponse().setBody("""
                {"ok":true,"materials":[{"name":"004 REMAKE - Beech","pgmCount":1},
                {"name":"Empty","pgmCount":0}]}
            """.trimIndent()))
            assertEquals(listOf("004 REMAKE - Beech"), client.materials("Job +"))
            assertEquals(listOf("jobs", "Job +", "materials"), server.takeRequest().requestUrl!!.pathSegments)
        }
    }

    @Test fun readsTopViewFromSelectedMachineAndUsesEncodedPgmIdentity() = runTest {
        MockWebServer().use { server ->
            server.enqueue(MockResponse().setBody(response()))
            val machine = CncMachines.scmNew.copy(baseUrl = server.url("/").toString())
            val view = XilogTopViewClient(machine).load("Job +", "3/4 Beech", "part A.pgm")
            assertEquals(listOf("jobs", "Job +", "materials", "3/4 Beech", "pgms", "part A.pgm", "top-preview"),
                server.takeRequest().requestUrl!!.pathSegments)
            assertEquals(100f, view.width)
            assertEquals("mm", view.unit)
            assertTrue(view.geometry.single() is XilogShape.Bore)
            assertTrue(view.partOverlaps.isEmpty())
        }
    }

    @Test fun decodesPartOverlapMarkersFromTheProgramPreview() = runTest {
        MockWebServer().use { server ->
            val body = response().replace(
                "\"warningCount\":0",
                "\"warningCount\":0,\"partOverlaps\":[{\"at\":[26.68,2.97],\"line\":389,\"tool\":104," +
                    "\"spans\":[[[26.68,2.97],[26.8,3.09]]]}]",
            )
            server.enqueue(MockResponse().setBody(body))
            val machine = CncMachines.scmNew.copy(baseUrl = server.url("/").toString())
            val view = XilogTopViewClient(machine).load("Job", "Material", "part A.pgm")
            val span = XilogPoint(26.68f, 2.97f) to XilogPoint(26.8f, 3.09f)
            assertEquals(listOf(XilogPartOverlap(XilogPoint(26.68f, 2.97f), 389, 104, listOf(span))), view.partOverlaps)
        }
    }

    @Test fun asksAgainWhileTheCncDrawsAnotherPreview() = runTest {
        MockWebServer().use { server ->
            server.enqueue(MockResponse().setResponseCode(503)
                .setBody("""{"ok":false,"error":"Xilog Viewer is preparing another preview. Try again."}"""))
            server.enqueue(MockResponse().setBody(response()))
            server.enqueue(MockResponse().setResponseCode(503).setBody("""{"ok":false,"error":"The CNC tool table is unavailable."}"""))
            server.start()
            val client = XilogTopViewClient(CncMachines.scmNew.copy(baseUrl = server.url("/").toString()))
            client.load("Job", "Material", "part A.pgm")
            assertEquals(2, server.requestCount)
            assertEquals("The CNC tool table is unavailable.",
                runCatching { client.load("Job", "Material", "part A.pgm") }.exceptionOrNull()?.message)
            assertEquals(3, server.requestCount)
        }
    }

    @Test fun refusesMismatchedMachineAndMissingGeometry() = runTest {
        MockWebServer().use { server ->
            val machine = CncMachines.scmNew.copy(baseUrl = server.url("/").toString())
            val client = XilogTopViewClient(machine)
            server.enqueue(MockResponse().setBody(response("scm")))
            val mismatch = runCatching { client.load("Job", "Material", "part A.pgm") }.exceptionOrNull()
            assertTrue(mismatch is XilogPreviewException)
            server.enqueue(MockResponse().setBody(response().replace("[10,20]", "[10]")))
            val badGeometry = runCatching { client.load("Job", "Material", "part A.pgm") }.exceptionOrNull()
            assertTrue(badGeometry is XilogPreviewException)
        }
    }

    @Test fun pngRouteReportsServiceErrorsAndRefusesNonPngBodies() = runTest {
        MockWebServer().use { server ->
            val client = XilogTopViewClient(CncMachines.scm.copy(baseUrl = server.url("/").toString()))
            server.enqueue(MockResponse().setResponseCode(422).setBody("""{"ok":false,"error":"This PGM has no readable panel dimensions."}"""))
            val failure = runCatching { client.topPreviewPng("J", "M", "P.pgm", 640, false) }.exceptionOrNull()
            assertTrue(failure is XilogPreviewException)
            assertEquals("This PGM has no readable panel dimensions.", failure?.message)
            server.enqueue(MockResponse().setHeader("Content-Type", "text/html").setBody("<html>"))
            assertTrue(runCatching { client.topPreviewPng("J", "M", "P.pgm", 640, false) }.exceptionOrNull() is XilogPreviewException)
            server.enqueue(MockResponse().setResponseCode(405))
            assertEquals(XilogPng.Unavailable, client.topPreviewPng("J", "M", "P.pgm", 640, false))
        }
    }

    @Test fun locateReadsTheServiceAnswerAndNormalizesProgramNames() = runTest {
        MockWebServer().use { server ->
            val client = XilogTopViewClient(CncMachines.scm.copy(baseUrl = server.url("/").toString()))
            server.enqueue(MockResponse().setBody("""{"ok":true,"job":"J","matches":[{"material":"A","pgm":"R1.PGM"}]}"""))
            assertEquals(listOf(XilogProgramLocation("A", "R1.PGM")), client.locate("J +", "R1"))
            val request = server.takeRequest().requestUrl!!
            assertEquals(listOf("jobs", "J +", "pgm-locate"), request.pathSegments)
            assertEquals("R1.pgm", request.queryParameter("program"))
        }
    }

    private fun response(machine: String = "scm-new") = """
        {"ok":true,"machineId":"$machine","program":"part A.pgm","preview":{
          "panel":{"width":100,"height":80,"unit":"mm"},
          "geometry":[{"kind":"bore","at":[10,20],"diameter":8}],"warningCount":0}}
    """.trimIndent()
}
