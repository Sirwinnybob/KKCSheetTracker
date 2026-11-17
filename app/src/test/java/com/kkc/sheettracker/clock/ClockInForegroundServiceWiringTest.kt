package com.kkc.sheettracker.clock

import com.kkc.sheettracker.testutil.SourceFiles
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/**
 * Field crash 2026-11-06 (SM-X808U, Android 16): a clock-in lasts all shift, but Android 15+
 * caps `dataSync` foreground services at 6 h per 24 h. The service hit the cap
 * (ForegroundServiceDidNotStopInTimeException) and every later start threw
 * "Time limit already exhausted for foreground service type dataSync".
 */
class ClockInForegroundServiceWiringTest {
    private val androidNs = "http://schemas.android.com/apk/res/android"

    private fun manifest(): Element {
        var dir = File(System.getProperty("user.dir") ?: ".").absoluteFile
        while (true) {
            val candidate = listOf(
                File(dir, "app/src/main/AndroidManifest.xml"),
                File(dir, "src/main/AndroidManifest.xml")
            ).firstOrNull { it.isFile }
            if (candidate != null) {
                val factory = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }
                return factory.newDocumentBuilder().parse(candidate).documentElement
            }
            dir = dir.parentFile ?: error("Could not find AndroidManifest.xml")
        }
    }

    private fun clockService(): Element {
        val services = manifest().getElementsByTagName("service")
        for (i in 0 until services.length) {
            val service = services.item(i) as Element
            if (service.getAttributeNS(androidNs, "name").endsWith("ClockInForegroundService")) return service
        }
        error("ClockInForegroundService not declared")
    }

    @Test
    fun `clock-in service uses specialUse, which has no daily time limit`() {
        val service = clockService()
        assertEquals("specialUse", service.getAttributeNS(androidNs, "foregroundServiceType"))

        val properties = service.getElementsByTagName("property")
        val subtype = (0 until properties.length)
            .map { properties.item(it) as Element }
            .firstOrNull { it.getAttributeNS(androidNs, "name") == "android.app.PROPERTY_SPECIAL_USE_FGS_SUBTYPE" }
        assertTrue("specialUse needs a PROPERTY_SPECIAL_USE_FGS_SUBTYPE", subtype != null)
    }

    @Test
    fun `manifest requests the specialUse foreground permission`() {
        val permissions = manifest().getElementsByTagName("uses-permission")
        val names = (0 until permissions.length).map {
            (permissions.item(it) as Element).getAttributeNS(androidNs, "name")
        }
        assertTrue(names.contains("android.permission.FOREGROUND_SERVICE_SPECIAL_USE"))
    }

    @Test
    fun `service stops itself on a platform timeout and survives a refused promotion`() {
        val source = SourceFiles.mainSource("com/kkc/sheettracker/clock/ClockInForegroundService.kt").readText()
        assertTrue("onTimeout must stop the service", source.contains("override fun onTimeout("))
        assertTrue(
            "startForeground must be guarded so a refused promotion stops instead of crashing",
            Regex("""try\s*\{[^}]*startForeground\(""").containsMatchIn(source)
        )
    }
}
