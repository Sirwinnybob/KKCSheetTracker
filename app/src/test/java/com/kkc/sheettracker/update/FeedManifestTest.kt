package com.kkc.sheettracker.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FeedManifestTest {

    private val pkg = "com.kkc.sheettracker"

    private fun appJson(
        packageName: String = pkg,
        versionCode: Long = 90114,
        minRequired: Long = 90100,
        channel: String = "stable",
        sha: String = "abc123",
        apkFile: String = "kkc-90114.apk",
        update: String? = "General",
    ): String =
        """{"packageName":"$packageName","versionCode":$versionCode,"versionName":"9.1.14",""" +
            """"apkFile":"$apkFile","sha256":"$sha","minRequiredVersionCode":$minRequired,""" +
            (if (update != null) """"update":"$update",""" else "") +
            """"rolloutChannel":"$channel","publishedAt":"2026-11-12T00:00:00Z","allowDowngrade":false}"""

    private fun manifest(vararg apps: String): String = """{"apps":[${apps.joinToString(",")}]}"""

    private fun entry(
        versionCode: Long = 90114,
        minRequired: Long = 90110,
        sha: String = "abc123",
    ) = FeedEntry(pkg, versionCode, minRequired, sha, "kkc-$versionCode.apk")

    @Test
    fun parsesStableEntriesOnly() {
        val text = manifest(
            appJson(),
            appJson(packageName = "com.example.timecard", versionCode = 5, channel = "beta", apkFile = "tc.apk"),
            appJson(packageName = "com.example.other", versionCode = 7, channel = "stable", apkFile = "o.apk"),
        )

        val result = parseFeedManifest(text)

        assertEquals(setOf(pkg, "com.example.other"), result.keys)
        assertEquals(
            FeedEntry(pkg, 90114L, 90100L, "abc123", "kkc-90114.apk"),
            result.getValue(pkg),
        )
    }

    @Test
    fun legacyEntryWithoutUpdateMarkerIgnoresFloorAndClassifiesGeneral() {
        // Old publisher wrote minRequiredVersionCode == versionCode and no `update` marker.
        val parsed = parseFeedManifest(manifest(appJson(versionCode = 90114, minRequired = 90114, update = null)))
        val entry = parsed.getValue(pkg)

        assertEquals(0L, entry.minRequiredVersionCode)
        assertEquals(UpdateUrgency.GENERAL, classifyUpdate(90100, 90114, entry))
    }

    @Test
    fun markedEmergencyEntryClassifiesEmergency() {
        val parsed = parseFeedManifest(manifest(appJson(versionCode = 90114, minRequired = 90114, update = "Emergency")))
        val entry = parsed.getValue(pkg)

        assertEquals(90114L, entry.minRequiredVersionCode)
        assertEquals(UpdateUrgency.EMERGENCY, classifyUpdate(90100, 90114, entry))
    }

    @Test
    fun bomPrefixedManifestParses() {
        val result = parseFeedManifest("\uFEFF" + manifest(appJson()))

        assertEquals(setOf(pkg), result.keys)
    }

    @Test
    fun malformedEntrySkipsOnlyThatEntry() {
        val missingSha = """{"packageName":"com.example.timecard","versionCode":5,"apkFile":"tc.apk",""" +
            """"minRequiredVersionCode":0,"update":"General","rolloutChannel":"stable"}"""
        val badVersion = """{"packageName":"com.kkc.vnccast","versionCode":"abc","apkFile":"v.apk","sha256":"00",""" +
            """"minRequiredVersionCode":0,"update":"General","rolloutChannel":"stable"}"""

        val result = parseFeedManifest(manifest(missingSha, appJson(), badVersion))

        assertEquals(setOf(pkg), result.keys)
        assertEquals(90114L, result.getValue(pkg).versionCode)
    }

    @Test
    fun sourceUsesUnicodeEscapeForTheBom() {
        val source = com.kkc.sheettracker.testutil.SourceFiles
            .mainSource("com/kkc/sheettracker/update/FeedManifest.kt").readText()

        assertTrue("literal BOM character in FeedManifest.kt", !source.contains('\uFEFF'))
        assertTrue(source.contains("\"\\uFEFF\""))
    }

    @Test
    fun truncatedJsonReturnsEmptyMap() {
        val full = manifest(appJson())

        assertTrue(parseFeedManifest(full.substring(0, full.length / 2)).isEmpty())
    }

    @Test
    fun emptyTextReturnsEmptyMap() {
        assertTrue(parseFeedManifest("").isEmpty())
        assertTrue(parseFeedManifest("   \n").isEmpty())
    }

    @Test
    fun installedBelowMinRequiredIsEmergency() {
        assertEquals(
            UpdateUrgency.EMERGENCY,
            classifyUpdate(installedVersionCode = 90100, apkVersionCode = 90114, entry = entry(minRequired = 90110)),
        )
    }

    @Test
    fun installedAtOrAboveMinRequiredIsGeneral() {
        assertEquals(
            UpdateUrgency.GENERAL,
            classifyUpdate(90110, 90114, entry(minRequired = 90110)),
        )
        assertEquals(
            UpdateUrgency.GENERAL,
            classifyUpdate(90112, 90114, entry(minRequired = 90110)),
        )
    }

    @Test
    fun noNewerApkIsNull() {
        assertNull(classifyUpdate(90114, 90114, entry(minRequired = 90200)))
        assertNull(classifyUpdate(90115, 90114, entry(minRequired = 90200)))
    }

    @Test
    fun nullEntryIsGeneral() {
        assertEquals(UpdateUrgency.GENERAL, classifyUpdate(90100, 90114, null))
    }

    @Test
    fun hashMismatchSameVersionIsCorrupt() {
        assertEquals(
            ApkVerdict.CORRUPT,
            verifyApk({ "deadbeef" }, 90114, entry(versionCode = 90114, sha = "abc123")),
        )
    }

    @Test
    fun matchingVersionAndHashIsOk() {
        assertEquals(
            ApkVerdict.OK,
            verifyApk({ "ABC123" }, 90114, entry(versionCode = 90114, sha = "abc123")),
        )
    }

    @Test
    fun versionDiffersFromManifestIsUnverifiedAndHashNotComputed() {
        var computed = false

        val verdict = verifyApk({ computed = true; "abc123" }, 90113, entry(versionCode = 90114))

        assertEquals(ApkVerdict.UNVERIFIED, verdict)
        assertEquals(false, computed)
        assertEquals(ApkVerdict.UNVERIFIED, verifyApk({ computed = true; "x" }, 90114, null))
        assertEquals(false, computed)
    }
}
