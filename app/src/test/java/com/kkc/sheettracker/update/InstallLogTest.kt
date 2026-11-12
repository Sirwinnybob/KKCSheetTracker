package com.kkc.sheettracker.update

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class InstallLogTest {

    @Test
    fun logLineIsSingleLineValidJson() {
        val line = formatInstallLogLine(
            timestampIso = "2026-11-12T14:51:38.953554Z",
            packageName = "com.kkc.sheettracker",
            result = "failed",
            versionCode = 90114L,
            urgency = UpdateUrgency.EMERGENCY,
            error = "bad \"quote\"\nsecond line",
        )

        assertFalse(line.contains('\n'))
        val json = JSONObject(line)
        assertEquals("2026-11-12T14:51:38.953554Z", json.getString("timestamp"))
        assertEquals("com.kkc.sheettracker", json.getString("packageName"))
        assertEquals("failed", json.getString("result"))
        assertEquals(90114L, json.getLong("versionCode"))
        assertEquals("EMERGENCY", json.getString("urgency"))
        assertEquals("bad \"quote\"\nsecond line", json.getString("error"))
    }

    @Test
    fun logLineOmitsNullFields() {
        val json = JSONObject(
            formatInstallLogLine("2026-11-12T00:00:00Z", "_system", "installed", null, null, null)
        )

        assertFalse(json.has("versionCode"))
        assertFalse(json.has("urgency"))
        assertFalse(json.has("error"))
        assertEquals("_system", json.getString("packageName"))
        assertEquals("installed", json.getString("result"))
    }

    @Test
    fun appendCreatesFolderAndAppends() {
        val root = Files.createTempDirectory("install-log").toFile()
        try {
            val appsDir = File(root, "apps")
            appendInstallLog(appsDir, "tablet-1", """{"n":1}""")
            appendInstallLog(appsDir, "tablet-1", """{"n":2}""")

            val log = File(root, "tablet-1/install-log.ndjson")
            assertTrue(log.isFile)
            assertEquals(listOf("""{"n":1}""", """{"n":2}"""), log.readLines())
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun appendSwallowsIoFailure() {
        val root = Files.createTempDirectory("install-log-fail").toFile()
        try {
            // The tablet "folder" already exists as a regular file, so mkdirs and the append both fail.
            val blocker = File(root, "tablet-1")
            blocker.writeText("not a folder")

            appendInstallLog(File(root, "apps"), "tablet-1", """{"n":1}""")

            assertTrue(blocker.isFile)
            assertEquals("not a folder", blocker.readText())
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun appendWithNullInputsDoesNothing() {
        val root = Files.createTempDirectory("install-log-null").toFile()
        try {
            appendInstallLog(null, "tablet-1", "x")
            appendInstallLog(File(root, "apps"), null, "x")
            appendInstallLog(File(root, "apps"), "  ", "x")

            assertTrue(root.listFiles().orEmpty().isEmpty())
        } finally {
            root.deleteRecursively()
        }
    }
}
