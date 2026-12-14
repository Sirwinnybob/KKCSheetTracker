package com.kkc.sheettracker.data.snowball

import com.kkc.sheettracker.data.EmployeeRecord
import java.io.File
import java.nio.file.Files
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class FileSnowballStoreTest {
    private lateinit var base: File

    @Before fun setUp() { base = Files.createTempDirectory("snowball").toFile() }
    @After fun tearDown() { base.deleteRecursively() }

    @Test
    fun aSnowballThrownFromHoursTrackerLandsHereAndIsRecordedForBothApps() {
        // Exactly what Hours Tracker writes into <pin>/snowballs/.
        val inboxDir = File(base, ".time_cards/389/snowballs").apply { mkdirs() }
        val thrownAt = "2026-12-14T17:00:00Z"
        File(inboxDir, "sb-1.json").writeText(
            """{"id":"sb-1","fromPin":"623","fromName":"Tye","thrownAt":"$thrownAt","seed":42}"""
        )
        val store = FileSnowballStore(base)
        val inbox = SnowballInbox(store)
        val now = java.time.Instant.parse(thrownAt).toEpochMilli() + 60_000

        val first = inbox.check("389", now)
        assertTrue(first is SnowballDecision.Land)
        val volley = (first as SnowballDecision.Land).volley
        assertEquals("Tye got you!", SnowballRules.whoGotYou(volley))

        assertTrue(inbox.markLanded("389", volley, now))
        val hits = File(base, ".time_cards/389/snowball_hits").list().orEmpty().toList()
        assertEquals(listOf(SnowballRules.hitFileName("sb-1", now)), hits)
        // A fresh reader (Hours Tracker, or another tablet) sees it as already landed.
        assertEquals(SnowballDecision.Nothing, SnowballInbox(FileSnowballStore(base)).check("389", now + 1_000))
    }

    @Test
    fun writesLeaveNoTempFilesAndMissingFoldersReadAsEmpty() {
        val store = FileSnowballStore(base)
        assertEquals(emptyList<String>(), store.listInbox("101"))
        assertEquals(emptyList<String>(), store.listHits("101"))
        assertNull(store.readInbox("101", "nope.json"))

        assertTrue(store.writeInbox("101", "a.json", "{}"))
        val files = File(base, ".time_cards/101/snowballs").list().orEmpty().toList()
        assertEquals(listOf("a.json"), files)
        assertEquals("{}", store.readInbox("101", "a.json"))
    }

    @Test
    fun aWriteThatCannotHappenReportsFalse() {
        // A plain file where the PIN folder should be: nothing can be written under it.
        File(base, ".time_cards").mkdirs()
        File(base, ".time_cards/555").writeText("not a folder")
        assertFalse(FileSnowballStore(base).writeHit("555", "1_x.json", "{}"))
    }

    @Test
    fun theTabletsNameFindsOnePinOrNone() {
        val people = listOf(
            EmployeeRecord("389", "Winston Ferguson", displayName = "Winston"),
            EmployeeRecord("189", "Kevin Leafdale", displayName = "Kevin"),
            EmployeeRecord("901", "Kevin Olson", displayName = "Kevin"),
        )
        assertEquals("389", snowballPinFor("winston ferguson", people))
        assertEquals("389", snowballPinFor(" Winston ", people))
        assertEquals("189", snowballPinFor("189", people))
        // Two people share the short name, so it could be either: no snowballs rather than the wrong person's.
        assertNull(snowballPinFor("Kevin", people))
        assertNull(snowballPinFor("", people))
        assertNull(snowballPinFor("Someone New", people))
    }
}
