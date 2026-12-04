package com.kkc.sheettracker.data.mixservice

import com.kkc.sheettracker.data.cnc.CncMachines
import java.io.ByteArrayOutputStream
import java.util.Base64
import java.util.zip.DeflaterOutputStream
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import okio.Buffer
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LoadedProgramPreviewLoaderTest {
    private val png = byteArrayOf(-119, 80, 78, 71, 13, 10, 26, 10, 1, 2, 3)
    private val job = "709 - BRAD TAYLOR"

    private fun pngResponse(etag: String = "\"v1\"") =
        MockResponse().setHeader("Content-Type", "image/png").setHeader("ETag", etag).setBody(Buffer().write(png))

    private fun notFound() = MockResponse().setResponseCode(404).setBody("""{"ok":false,"error":"nope"}""")

    private fun locateBody(vararg matches: Pair<String, String>) = MockResponse().setBody(
        """{"ok":true,"job":"$job","matches":[${matches.joinToString(",") { """{"material":"${it.first}","pgm":"${it.second}"}""" }}]}""")

    private fun materialJson(machine: String = "scm-new"): MockResponse {
        val compressed = ByteArrayOutputStream().apply {
            DeflaterOutputStream(this).use { it.write(byteArrayOf(0, 0, 0, 64, -1, -1, 0, 0)) }
        }
        val depth = Base64.getEncoder().encodeToString(compressed.toByteArray())
        return MockResponse().setBody("""{"ok":true,"machineId":"$machine","program":"R82010BN.pgm","preview":{
            "panel":{"width":100,"height":80,"unit":"mm"},"geometry":[],
            "stock":{"columns":2,"rows":2,"cellSize":50,"origin":[0,0],"thickness":18,"depth":"$depth",
            "palettes":[[16512489,12100992,2360375877],[3091238,5919302,1941998160]],"unknownTools":[],"untooled":0},
            "warningCount":0}}""")
    }

    private class Routes(val seen: MutableList<RecordedRequest> = mutableListOf(), val answer: (RecordedRequest) -> MockResponse) : Dispatcher() {
        override fun dispatch(request: RecordedRequest): MockResponse {
            seen += request
            return answer(request)
        }
    }

    private fun loader(server: MockWebServer, cache: LoadedPreviewCache = LoadedPreviewCache()) =
        LoadedProgramPreviewLoader(XilogTopViewClient(CncMachines.scmNew.copy(baseUrl = server.url("/").toString())), cache)

    private fun RecordedRequest.endpoint() = requestUrl!!.pathSegments.drop(2).joinToString("/")

    @Test fun unmatchedProgramIsLocatedThenFetchedAsPng() = runTest {
        MockWebServer().use { server ->
            val routes = Routes { request ->
                when {
                    request.path!!.contains("pgm-locate") -> locateBody("19mm Pre_Finished" to "R82010BN.PGM")
                    request.path!!.contains("top-preview.png") -> pngResponse()
                    else -> notFound()
                }
            }
            server.dispatcher = routes
            val result = loader(server).load(listOf(job), null, "R82010BN", dark = false) as LoadedPreview.Png
            assertArrayEquals(png, result.bytes)
            assertEquals(listOf("pgm-locate", "materials/19mm Pre_Finished/pgms/R82010BN.PGM/top-preview.png"),
                routes.seen.map { it.endpoint() })
            assertEquals("R82010BN.pgm", routes.seen[0].requestUrl!!.queryParameter("program"))
            val image = routes.seen[1].requestUrl!!
            assertEquals("640", image.queryParameter("w"))
            assertEquals("light", image.queryParameter("theme"))
        }
    }

    @Test fun matchedSheetGoesStraightToThePngWithoutLocating() = runTest {
        MockWebServer().use { server ->
            val routes = Routes { pngResponse() }
            server.dispatcher = routes
            val result = loader(server).load(listOf(job), "19mm Pre_Finished", "r82010bn.PgM", dark = true)
            assertTrue(result is LoadedPreview.Png)
            assertEquals(listOf("materials/19mm Pre_Finished/pgms/r82010bn.PgM/top-preview.png"), routes.seen.map { it.endpoint() })
            assertEquals("dark", routes.seen.single().requestUrl!!.queryParameter("theme"))
        }
    }

    @Test fun serviceWithoutThePngRouteFallsBackToTheMaterialGrid() = runTest {
        MockWebServer().use { server ->
            server.dispatcher = Routes { request ->
                if (request.path!!.contains("top-preview.png")) notFound()
                else if (request.requestUrl!!.queryParameter("material") == "true") materialJson()
                else notFound()
            }
            val result = loader(server).load(listOf(job), "19mm Pre_Finished", "R82010BN", dark = false) as LoadedPreview.Material
            assertEquals(2, result.view.stock!!.columns)
        }
    }

    @Test fun wrongMaterialHintFallsBackToWhereTheCncSaysTheProgramIs() = runTest {
        MockWebServer().use { server ->
            val routes = Routes { request ->
                val path = request.path!!
                when {
                    path.contains("pgm-locate") -> locateBody("Right Material" to "R82010BN.pgm")
                    path.contains("Right%20Material") && path.contains("top-preview.png") -> pngResponse()
                    else -> notFound()
                }
            }
            server.dispatcher = routes
            val result = loader(server).load(listOf(job), "Wrong Material", "R82010BN", dark = false)
            assertTrue(result is LoadedPreview.Png)
            assertEquals("materials/Right Material/pgms/R82010BN.pgm/top-preview.png", routes.seen.last().endpoint())
        }
    }

    @Test fun olderServiceIsLocatedByScanningMaterialsWithTheOldRoutes() = runTest {
        MockWebServer().use { server ->
            val routes = Routes { request ->
                val path = request.path!!
                when {
                    path.contains("pgm-locate") -> notFound()
                    path.endsWith("/materials") -> MockResponse().setBody(
                        """{"ok":true,"materials":[{"name":"A","pgmCount":1},{"name":"B","pgmCount":2}]}""")
                    path.contains("/materials/A/pgms") && !path.contains("top-preview") -> MockResponse().setBody(
                        """{"ok":true,"pgms":[{"name":"OTHER.pgm"}]}""")
                    path.contains("/materials/B/pgms") && !path.contains("top-preview") -> MockResponse().setBody(
                        """{"ok":true,"pgms":[{"name":"X.pgm"},{"name":"R82010BN.PGM"}]}""")
                    path.contains("/materials/B/pgms/R82010BN.PGM/top-preview") && path.contains("material=true") -> materialJson()
                    else -> notFound()
                }
            }
            server.dispatcher = routes
            val result = loader(server).load(listOf(job), null, "r82010bn", dark = false)
            assertTrue(result is LoadedPreview.Material)
        }
    }

    @Test fun ambiguousOrMissingLocationsNeverGuess() = runTest {
        MockWebServer().use { server ->
            val routes = Routes { request ->
                if (request.path!!.contains("pgm-locate")) locateBody("A" to "R1.pgm", "B" to "R1.pgm") else pngResponse()
            }
            server.dispatcher = routes
            assertNull(loader(server).load(listOf(job), null, "R1", dark = false))
            assertEquals(listOf("pgm-locate"), routes.seen.map { it.endpoint() })
            assertNull(loader(server).load(emptyList(), null, "R1", dark = false))
            assertNull(loader(server).load(listOf(" "), "A", "R1", dark = false))
            assertEquals(1, routes.seen.size)
        }
    }

    @Test fun anUnchangedPngIsReusedFromTheCacheOnA304() = runTest {
        MockWebServer().use { server ->
            val routes = Routes { request ->
                if (request.getHeader("If-None-Match") == "\"v1\"") MockResponse().setResponseCode(304) else pngResponse()
            }
            server.dispatcher = routes
            val cache = LoadedPreviewCache()
            val first = loader(server, cache).load(listOf(job), "M", "R1", dark = false) as LoadedPreview.Png
            val second = loader(server, cache).load(listOf(job), "M", "R1", dark = false) as LoadedPreview.Png
            assertArrayEquals(first.bytes, second.bytes)
            assertNull(routes.seen[0].getHeader("If-None-Match"))
            assertEquals("\"v1\"", routes.seen[1].getHeader("If-None-Match"))
            val other = loader(server, cache).load(listOf(job), "M", "R1", dark = true)
            assertTrue(other is LoadedPreview.Png)
            assertNull(routes.seen[2].getHeader("If-None-Match"))
        }
    }

    @Test fun unreachableOrFailingMachinesYieldNothing() = runTest {
        MockWebServer().use { server ->
            server.dispatcher = Routes { MockResponse().setResponseCode(503).setBody("""{"ok":false,"error":"busy"}""") }
            assertNull(loader(server).load(listOf(job), "M", "R1", dark = false))
        }
        val dead = MockWebServer().apply { start() }
        val deadLoader = loader(dead)
        dead.shutdown()
        assertNull(deadLoader.load(listOf(job), "M", "R1", dark = false))
    }
}
