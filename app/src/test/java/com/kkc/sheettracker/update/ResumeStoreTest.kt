package com.kkc.sheettracker.update

import com.kkc.sheettracker.testutil.SourceFiles
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class ResumeStoreTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private fun storeFile(): File = File(tmp.root, "resume.json")

    @Test
    fun consumeReturnsSnapshotWhenVersionAdvanced() {
        val store = ResumeStore(storeFile())
        val snapshot = ResumeSnapshot(fromVersionCode = 90114L, tab = "jobs", route = "job/530a")
        store.write(snapshot)
        assertTrue(store.hasPending())

        assertEquals(snapshot, store.consume(installedVersionCode = 90115L))
    }

    @Test
    fun reopenRoundTrips() {
        val store = ResumeStore(storeFile())
        store.write(ResumeSnapshot(90114L, "jobs", "jobs", reopen = false))
        assertEquals(false, store.peek()?.reopen)
    }

    @Test
    fun legacyFileWithoutReopenReadsTrue() {
        storeFile().writeText("""{"fromVersionCode":1,"tab":"jobs","route":"jobs"}""")
        assertEquals(true, ResumeStore(storeFile()).peek()?.reopen)
    }

    @Test
    fun navbarTapWinsOverAStaleResume() {
        val snapshot = ResumeSnapshot(1L, "jobs", "job/530a", reopen = false)
        assertNull(resumeToReplay(snapshot, launchedForNavDestination = true))
        assertEquals(snapshot, resumeToReplay(snapshot, launchedForNavDestination = false))
        assertNull(resumeToReplay(null, launchedForNavDestination = false))
    }

    @Test
    fun noRelaunchWhenReopenFalse() {
        assertFalse(shouldRelaunchAfterUpdate(ResumeSnapshot(1L, "jobs", "jobs", reopen = false), 2L))
        assertTrue(shouldRelaunchAfterUpdate(ResumeSnapshot(1L, "jobs", "jobs", reopen = true), 2L))
    }

    @Test
    fun consumeDiscardsWhenVersionNotAdvanced() {
        val store = ResumeStore(storeFile())
        store.write(ResumeSnapshot(90114L, "jobs", "job/530a"))

        assertNull(store.consume(installedVersionCode = 90114L))
        assertFalse(storeFile().exists())
        assertFalse(store.hasPending())
    }

    @Test
    fun consumeDeletesFileAfterRead() {
        val store = ResumeStore(storeFile())
        store.write(ResumeSnapshot(1L, "dashboard", "dashboard"))

        assertNotNull(store.consume(2L))
        assertFalse(storeFile().exists())
        assertNull(store.consume(3L))
    }

    @Test
    fun peekDoesNotDeleteTheFile() {
        val store = ResumeStore(storeFile())
        val snapshot = ResumeSnapshot(90114L, "jobs", "job/530a")
        store.write(snapshot)

        assertEquals(snapshot, store.peek())
        assertTrue(storeFile().exists())
        assertEquals(snapshot, store.peek())
    }

    @Test
    fun peekReturnsNullForMalformedFile() {
        storeFile().writeText("{ not json")
        val store = ResumeStore(storeFile())

        assertNull(store.peek())
    }

    @Test
    fun relaunchOnlyWhenInstalledVersionIsNewer() {
        val snapshot = ResumeSnapshot(90114L, "jobs", "job/530a")
        assertFalse(shouldRelaunchAfterUpdate(null, 90115L))
        assertFalse(shouldRelaunchAfterUpdate(snapshot, 90114L))
        assertFalse(shouldRelaunchAfterUpdate(snapshot, 90113L))
        assertTrue(shouldRelaunchAfterUpdate(snapshot, 90115L))
    }

    @Test
    fun versionRuleAppliesOnlyToANewerInstall() {
        val snapshot = ResumeSnapshot(90114L, "jobs", "job/530a")
        assertTrue(resumeAppliesAfterUpdate(snapshot, 90115L))
        assertFalse(resumeAppliesAfterUpdate(snapshot, 90114L))
        assertFalse(resumeAppliesAfterUpdate(snapshot, 90113L))
    }

    @Test
    fun consumeAndRelaunchShareOneVersionRule() {
        val store = SourceFiles.mainSource("com/kkc/sheettracker/update/ResumeStore.kt").readText()
        val receiver = SourceFiles.mainSource("com/kkc/sheettracker/update/AppUpdatedReceiver.kt").readText()
        val comparison = Regex("""installedVersionCode\s*>\s*\w+\.fromVersionCode""")

        assertEquals("the comparison lives in exactly one place", 1, comparison.findAll(store + receiver).count())
        assertTrue(store.substringAfter("fun consume(").substringBefore("\n    }").contains("resumeAppliesAfterUpdate("))
        assertTrue(receiver.substringAfter("fun shouldRelaunchAfterUpdate(").substringBefore("\n\n").contains("resumeAppliesAfterUpdate("))
    }

    @Test
    fun selfInstallFlagIsSetUntilCleared() {
        SelfInstallInFlight.clear()
        assertFalse(SelfInstallInFlight.active)
        SelfInstallInFlight.markStarted()
        assertTrue(SelfInstallInFlight.active)
        SelfInstallInFlight.clear()
        assertFalse(SelfInstallInFlight.active)
    }

    @Test
    fun malformedFileReturnsNullAndIsDeleted() {
        storeFile().writeText("{ not json")
        val store = ResumeStore(storeFile())

        assertNull(store.consume(99999L))
        assertFalse(storeFile().exists())
    }

    @Test
    fun oldFileStillHonoredWhenVersionAdvanced() {
        val store = ResumeStore(storeFile())
        store.write(ResumeSnapshot(90114L, "supply", "supply"))
        // The resume file never expires; only the version check guards staleness.
        assertTrue(storeFile().setLastModified(System.currentTimeMillis() - 3L * 365 * 24 * 60 * 60 * 1000))

        assertEquals(ResumeSnapshot(90114L, "supply", "supply"), store.consume(90115L))
    }

    @Test
    fun missingFileReturnsNull() {
        val store = ResumeStore(storeFile())

        assertFalse(store.hasPending())
        assertNull(store.consume(5L))
    }

    @Test
    fun clearRemovesPendingFile() {
        val store = ResumeStore(storeFile())
        store.write(ResumeSnapshot(1L, "jobs", "jobs"))
        store.clear()

        assertFalse(store.hasPending())
    }

    @Test
    fun contextSnapshotDefaultsAndReflectsUpdates() {
        ResumeContext.update("dashboard", "dashboard")
        assertEquals(ResumeSnapshot(7L, "dashboard", "dashboard"), ResumeContext.snapshot(7L))

        ResumeContext.update("jobs", "job/530a")
        assertEquals(ResumeSnapshot(8L, "jobs", "job/530a"), ResumeContext.snapshot(8L))

        ResumeContext.update("dashboard", "dashboard")
    }

    @Test
    fun fillRouteSubstitutesPathArgs() {
        val args = mapOf("folderName" to "530a Smith", "pdfFilename" to "Sheet 1.pdf", "startPage" to "3")
        val route = fillRoute("viewer/{folderName}/{pdfFilename}/{startPage}") { args[it] }

        assertEquals("viewer/530a%20Smith/Sheet%201.pdf/3", route)
    }

    @Test
    fun fillRouteReturnsNullForUnresolvedPath() {
        val route = fillRoute("job/{folderName}") { null }

        assertNull(route)
    }

    @Test
    fun fillRouteDropsNullQueryArgs() {
        val args = mapOf("folderName" to "530a", "pdf" to "a.pdf", "mixName" to "Mix 2")
        val route = fillRoute("viewer/{folderName}/{pdf}?mixName={mixName}&mixFile={mixFile}&machine={machine}") { args[it] }

        assertEquals("viewer/530a/a.pdf?mixName=Mix%202", route)
    }

    @Test
    fun fillRouteDropsQuestionMarkWhenAllQueryArgsNull() {
        val route = fillRoute("manage_code/{folderName}?material={material}&machine={machine}") {
            if (it == "folderName") "530a" else null
        }

        assertEquals("manage_code/530a", route)
    }

    @Test
    fun fillRouteEncodesReservedCharactersInPathAndQuery() {
        val args = mapOf("folderName" to "a&b/c%d+e", "mixName" to "a&b/c%d+e")
        val route = fillRoute("job/{folderName}?mixName={mixName}") { args[it] }

        assertEquals("job/a%26b%2Fc%25d%2Be?mixName=a%26b%2Fc%25d%2Be", route)
    }

    @Test
    fun fillRouteMatchesTheAppsOwnViewerRouteBuilder() {
        val folder = "530a Smith & Co/x+y%"
        val pdf = "Sheet 1+2.pdf"
        val args = mapOf("folderName" to folder, "pdfFilename" to pdf, "startPage" to "3")

        assertEquals(
            com.kkc.sheettracker.navigation.viewerRoute(folder, pdf, 3),
            fillRoute("viewer/{folderName}/{pdfFilename}/{startPage}?mixName={mixName}") { args[it] },
        )
    }

    @Test
    fun writeReplacesAnExistingFile() {
        val store = ResumeStore(storeFile())
        store.write(ResumeSnapshot(1L, "jobs", "jobs"))
        store.write(ResumeSnapshot(2L, "supply", "supply"))

        assertEquals(ResumeSnapshot(2L, "supply", "supply"), store.peek())
        assertFalse(File(tmp.root, "resume.json.tmp").exists())
    }

    @Test
    fun failedWriteLeavesNoTempFile() {
        // The target is a non-empty folder, so the final move fails.
        val target = storeFile()
        assertTrue(target.mkdirs())
        File(target, "keep").writeText("x")
        val store = ResumeStore(target)

        var threw = false
        try {
            store.write(ResumeSnapshot(1L, "jobs", "jobs"))
        } catch (_: java.io.IOException) {
            threw = true
        }

        assertTrue("write must report the failure to its caller", threw)
        assertFalse(File(tmp.root, "resume.json.tmp").exists())
    }

    @Test
    fun fillRouteLeavesPlainRoutesUntouched() {
        assertEquals("jobs", fillRoute("jobs") { null })
    }
}
