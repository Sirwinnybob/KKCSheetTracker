package com.kkc.sheettracker.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import java.nio.file.Files

class TrackerDirectorySignatureTest {
    @Test fun metadataChangesAndDeletesAreDetectedWithoutCountingNoise() {
        val dir = Files.createTempDirectory("tracker-signature").toFile()
        try {
            val empty = trackerDirectorySignature(dir)
            listOf("noise.txt", ".temp.json", "a.sync-conflict-1.json").forEach { dir.resolve(it).writeText("a") }
            dir.resolve("folder.json").mkdir()
            assertEquals(empty, trackerDirectorySignature(dir))
            val b = dir.resolve("z.NDJSON").apply { writeText("a") }
            val a = dir.resolve("a.JSON").apply { writeText("abc") }
            val old = listOf(a, b).fold(1125899906842597L) { acc, f ->
                ((acc * 31 + f.name.hashCode()) * 31 + f.length()) * 31 + f.lastModified()
            } * 31 + 2
            assertEquals(old, trackerDirectorySignature(dir))
            b.setLastModified(b.lastModified() - 60000)
            val touched = trackerDirectorySignature(dir)
            assertNotEquals(old, touched)
            a.appendText("b")
            val resized = trackerDirectorySignature(dir)
            assertNotEquals(touched, resized)
            b.delete()
            assertNotEquals(resized, trackerDirectorySignature(dir))
        } finally {
            dir.deleteRecursively()
        }
    }
}
