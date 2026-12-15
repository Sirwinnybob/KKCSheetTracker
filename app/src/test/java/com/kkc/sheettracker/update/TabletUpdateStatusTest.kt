package com.kkc.sheettracker.update

import com.google.gson.JsonParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class TabletUpdateStatusTest {
    @get:Rule val temp = TemporaryFolder()

    @Test fun publishesSavedNameAndFourInstalledStatesAndReplacesPreviousSnapshot() {
        val root = temp.newFolder("ready-jobs")
        File(root, ".appupdates").mkdir()
        val versions = listOf(
            InstalledAppStatus(monitoredAppPackages[0], "installed", "9.2.37", 90237),
            InstalledAppStatus(monitoredAppPackages[1], "installed", "4.0.20", 188),
            InstalledAppStatus(monitoredAppPackages[2], "not_installed"),
            InstalledAppStatus(monitoredAppPackages[3], "unknown"),
        )
        val report = TabletUpdateStatus(tabletId = "tablet-1", employeeName = "Matthew Imlach", reportedAt = "2026-12-15T00:00:00Z", apps = versions)
        assertTrue(writeTabletUpdateStatus(root, report))
        val file = File(root, ".appupdates/tablet-1/tablet-status.json")
        val json = JsonParser.parseString(file.readText()).asJsonObject
        assertEquals("Matthew Imlach", json["employeeName"].asString)
        assertEquals("2026-12-15T00:00:00Z", json["reportedAt"].asString)
        val apps = json.getAsJsonArray("apps")
        assertEquals(monitoredAppPackages, apps.map { it.asJsonObject["packageName"].asString })
        assertEquals("4.0.20", apps[1].asJsonObject["versionName"].asString)
        assertEquals(188, apps[1].asJsonObject["versionCode"].asInt)
        assertEquals("not_installed", apps[2].asJsonObject["status"].asString)
        assertTrue(apps[2].asJsonObject["versionCode"].isJsonNull)
        assertEquals("unknown", apps[3].asJsonObject["status"].asString)

        assertTrue(writeTabletUpdateStatus(root, report.copy(employeeName = null)))
        assertTrue(JsonParser.parseString(file.readText()).asJsonObject["employeeName"].isJsonNull)
    }

    @Test fun refusesInvalidTabletIdsAndMissingUpdateRoot() {
        val root = temp.newFolder("offline")
        val report = TabletUpdateStatus(tabletId = "tablet-1", employeeName = null, reportedAt = "now", apps = emptyList())
        assertFalse(writeTabletUpdateStatus(root, report))
        assertFalse(File(root, ".appupdates").exists())
        File(root, ".appupdates").mkdir()
        for (id in listOf("", ".", "..", "../other", "a\\b", "C:other")) {
            assertFalse(writeTabletUpdateStatus(root, report.copy(tabletId = id)))
        }
        assertEquals(0, File(root, ".appupdates").listFiles()!!.size)
    }
}
