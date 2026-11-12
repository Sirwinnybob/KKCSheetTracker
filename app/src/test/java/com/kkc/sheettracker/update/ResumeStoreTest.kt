package com.kkc.sheettracker.update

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
    fun fillRouteLeavesPlainRoutesUntouched() {
        assertEquals("jobs", fillRoute("jobs") { null })
    }
}
