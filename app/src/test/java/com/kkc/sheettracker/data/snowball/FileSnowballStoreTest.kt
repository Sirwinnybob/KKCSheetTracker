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

    @Before fun setUp() {
        base = Files.createTempDirectory("snowball").toFile()
        catalog(base)
    }
    @After fun tearDown() { base.deleteRecursively() }

    private fun catalog(root: File, price: Int = 0, inShop: Boolean = true) {
        val file = File(root, ".time_cards/shop_catalog.json")
        file.parentFile!!.mkdirs()
        file.writeText("""{"items":[{"id":"consumable_snowball","price":$price,"inShop":$inShop}]}""")
    }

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

    @Test
    fun throwingBackLeavesTheProfileAndExistingChargeReceiptsUnchanged() {
        val meDir = File(base, ".time_cards/389").apply { mkdirs() }
        File(meDir, "profile.json").writeText(
            """{"coins":12,"appliedSnowballCharges":["already-folded"]}"""
        )
        File(meDir, "snowball_charges").apply { mkdirs() }
            .let { File(it, "already-folded.json").writeText("""{"id":"already-folded","price":5,"thrownAt":"2026-12-14T17:00:00Z"}""") }

        assertEquals(12, availableSnowballCoins(base, "389"))
        val originalProfile = File(meDir, "profile.json").readText()

        // Throwing back creates only an inbox file for the recipient.
        assertTrue(
            throwSnowballBackFromSheetTracker(
                baseDir = base,
                fromPin = "389",
                fromName = "Winston",
                toPin = "623",
                toName = "Tye",
                nowIso = "2026-12-14T18:00:00Z",
                snowballId = "ret-1",
                seed = 77L
            )
        )
        assertEquals(12, availableSnowballCoins(base, "389"))
        val landed = SnowballInbox(FileSnowballStore(base)).check("623", java.time.Instant.parse("2026-12-14T18:01:00Z").toEpochMilli())
        assertEquals(listOf("ret-1"), (landed as SnowballDecision.Land).volley.map { it.id })

        // Another throw is also free and keeps the sender's themed look.
        assertTrue(
            throwSnowballBackFromSheetTracker(
                baseDir = base,
                fromPin = "389",
                fromName = "Winston",
                toPin = "623",
                toName = "Tye",
                nowIso = "2026-12-14T18:02:00Z",
                snowballId = "ret-2",
                seed = 88L,
                icon = "football|FF002244|FF69BE28|l"
            )
        )
        // The throw back carries this tablet's snowball look, so Tye sees a Seahawks snowball.
        val sent = com.google.gson.Gson().fromJson(File(base, ".time_cards/623/snowballs/ret-2.json").readText(), Snowball::class.java)
        assertEquals(SnowballIconCode.FOOTBALL, SnowballIconCode.decode(sent.icon).style)
        assertEquals(12, availableSnowballCoins(base, "389"))

        assertTrue(
            throwSnowballBackFromSheetTracker(
                baseDir = base,
                fromPin = "389",
                fromName = "Winston",
                toPin = "623",
                toName = "Tye",
                nowIso = "2026-12-14T18:03:00Z",
                snowballId = "ret-3",
                seed = 99L
            )
        )
        assertEquals(originalProfile, File(meDir, "profile.json").readText())
        assertEquals(listOf("already-folded.json"), File(meDir, "snowball_charges").list().orEmpty().toList())
    }

    @Test
    fun throwingBackWorksWithZeroCoinsOrNoProfile() {
        for (coins in listOf(null, 0)) {
            val root = File(base, if (coins == null) "missing-profile" else "zero-coins")
            catalog(root)
            val profile = File(root, ".time_cards/389/profile.json")
            if (coins != null) {
                profile.parentFile!!.mkdirs()
                profile.writeText("""{"coins":0}""")
            }
            assertTrue(throwSnowballBackFromSheetTracker(
                root, "389", "Winston", "623", "Tye", snowballId = "free-return"
            ))
            assertTrue(File(root, ".time_cards/623/snowballs/free-return.json").isFile)
            assertFalse(File(root, ".time_cards/389/snowball_charges").exists())
            if (coins == null) assertFalse(profile.exists())
            else assertEquals("""{"coins":0}""", profile.readText())
        }
    }

    @Test
    fun aFailedReturnLeavesTheSendersProfileUntouched() {
        catalog(base, price = 7)
        val profile = File(base, ".time_cards/389/profile.json")
        profile.parentFile!!.mkdirs()
        profile.writeText("""{"coins":12}""")
        File(base, ".time_cards/623").writeText("not a folder")

        assertFalse(throwSnowballBackFromSheetTracker(
            base, "389", "Winston", "623", "Tye", snowballId = "failed-return"
        ))
        assertEquals("""{"coins":12}""", profile.readText())
        assertFalse(File(base, ".time_cards/389/snowball_charges").exists())
    }

    @Test
    fun aPaidReturnUsesTheListingPriceAndPendingReceiptsForAffordability() {
        catalog(base, price = 7)
        val profile = File(base, ".time_cards/389/profile.json")
        profile.parentFile!!.mkdirs()
        profile.writeText("""{"coins":12}""")
        assertTrue(throwSnowballBackFromSheetTracker(
            base, "389", "Winston", "623", "Tye", snowballId = "paid", expectedPrice = 7
        ))
        val charge = com.google.gson.Gson().fromJson(
            File(base, ".time_cards/389/snowball_charges/paid.json").readText(), SnowballReturnCharge::class.java
        )
        assertEquals(7, charge.price)
        assertEquals(5, availableSnowballCoins(base, "389"))
        assertEquals("""{"coins":12}""", profile.readText())
        assertFalse(throwSnowballBackFromSheetTracker(
            base, "389", "Winston", "623", "Tye", snowballId = "too-expensive", expectedPrice = 7
        ))
        assertFalse(File(base, ".time_cards/623/snowballs/too-expensive.json").exists())
    }

    @Test
    fun hiddenDeletedUnreadableOrRepricedListingsBlockAnOpenReturnPrompt() {
        val file = File(base, ".time_cards/shop_catalog.json")
        val changes = listOf<String?>(
            """{"items":[{"id":"consumable_snowball","price":0,"inShop":false}]}""",
            """{"items":[]}""", "not json", null,
            """{"items":[{"id":"consumable_snowball","price":9,"inShop":true}]}"""
        )
        changes.forEachIndexed { index, json ->
            if (json == null) file.delete() else file.writeText(json)
            assertFalse(throwSnowballBackFromSheetTracker(
                base, "389", "Winston", "623", "Tye", snowballId = "blocked-$index", expectedPrice = 0
            ))
            assertFalse(File(base, ".time_cards/623/snowballs/blocked-$index.json").exists())
            assertFalse(File(base, ".time_cards/389/snowball_charges").exists())
        }
    }
}
