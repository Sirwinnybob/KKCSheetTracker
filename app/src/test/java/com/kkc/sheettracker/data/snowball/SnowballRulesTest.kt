package com.kkc.sheettracker.data.snowball

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.ZoneId

class SnowballRulesTest {
    private val now = Instant.parse("2026-12-14T20:00:00Z").toEpochMilli() // 12:00 noon in LA
    private val la = ZoneId.of("America/Los_Angeles")

    private fun ball(id: String, from: String, minutesAgo: Long) =
        Snowball(id, "p$from", from, Instant.ofEpochMilli(now - minutesAgo * 60_000).toString(), id.hashCode().toLong())

    @Test
    fun `nothing waiting lands nothing`() {
        assertEquals(SnowballDecision.Nothing, SnowballRules.decide(emptyList(), emptyList(), now))
    }

    @Test
    fun `everything waiting lands together, oldest first`() {
        val d = SnowballRules.decide(listOf(ball("b", "Kevin", 2), ball("a", "Tye", 10)), emptyList(), now)
        assertEquals(listOf("a", "b"), (d as SnowballDecision.Land).volley.map { it.id })
    }

    @Test
    fun `snowballs that already hit never land again`() {
        val hits = listOf(SnowballRules.hitFileName("a", now - 60 * 60_000))
        val d = SnowballRules.decide(listOf(ball("a", "Tye", 70), ball("b", "Kevin", 1)), hits, now)
        assertEquals(listOf("b"), (d as SnowballDecision.Land).volley.map { it.id })
    }

    @Test
    fun `a snowball within 5 minutes of the last hit waits until the 5 minutes are up`() {
        val lastHit = now - 2 * 60_000
        val hits = listOf(SnowballRules.hitFileName("a", lastHit))
        val d = SnowballRules.decide(listOf(ball("a", "Tye", 3), ball("b", "Kevin", 1)), hits, now)
        assertEquals(SnowballDecision.WaitUntil(lastHit + SnowballRules.MIN_GAP_MS), d)
        // ...and lands once they are.
        val later = SnowballRules.decide(listOf(ball("a", "Tye", 3), ball("b", "Kevin", 1)), hits, lastHit + SnowballRules.MIN_GAP_MS)
        assertEquals(listOf("b"), (later as SnowballDecision.Land).volley.map { it.id })
    }

    @Test
    fun `a hit stamped far in the future by a wrong clock doesn't hold snowballs back`() {
        val hits = listOf(SnowballRules.hitFileName("x", now + 3 * 60 * 60_000))
        assertTrue(SnowballRules.decide(listOf(ball("b", "Kevin", 1)), hits, now) is SnowballDecision.Land)
    }

    @Test
    fun `unseen snowballs remain pending after three days`() {
        val old = ball("old", "Tye", 3 * 24 * 60 + 1)
        assertEquals(listOf("old"), (SnowballRules.decide(listOf(old), emptyList(), now) as SnowballDecision.Land).volley.map { it.id })
    }

    @Test
    fun `unreadable snowballs are skipped`() {
        val bad = Snowball("bad", "p1", "Tye", "yesterday-ish", 1)
        assertEquals(SnowballDecision.Nothing, SnowballRules.decide(listOf(bad, Snowball()), emptyList(), now))
    }

    @Test
    fun `hit file names round trip and junk is ignored`() {
        val id = "3f2a6b1e-1c2d-4e5f-8a9b-0c1d2e3f4a5b"
        assertEquals(id to 1765741200000L, SnowballRules.parseHitFileName(SnowballRules.hitFileName(id, 1765741200000L)))
        assertNull(SnowballRules.parseHitFileName("$id.json.tmp"))
        assertNull(SnowballRules.parseHitFileName("notanumber_$id.json"))
        assertNull(SnowballRules.parseHitFileName("_.json"))
        assertEquals(id, SnowballRules.parseInboxFileName("$id.json"))
        assertNull(SnowballRules.parseInboxFileName("$id.json.tmp"))
    }

    @Test
    fun `five throws a day reset at local midnight`() {
        val today = listOf("2026-12-14T16:00:00Z", "2026-12-14T19:59:00Z") // 8 AM and 11:59 AM in LA
        val yesterday = listOf("2026-12-14T07:00:00Z") // 11 PM on Dec 13 in LA
        assertEquals(2, SnowballRules.throwsToday(today + yesterday + "garbage", now, la))
        assertEquals(3, SnowballRules.throwsLeftToday(today + yesterday, now, la))
        val four = today + "2026-12-14T19:00:00Z" + "2026-12-14T19:30:00Z"
        assertEquals(1, SnowballRules.throwsLeftToday(four, now, la))
        val five = four + "2026-12-14T19:45:00Z"
        val midnight = Instant.parse("2026-12-15T08:00:00Z").toEpochMilli()
        assertEquals(0, SnowballRules.throwsLeftToday(five, midnight - 1, la))
        assertEquals(0, SnowballRules.throwsLeftToday(five + "2026-12-14T19:50:00Z", now, la))
        assertEquals(5, SnowballRules.throwsLeftToday(five, midnight, la))
    }

    @Test
    fun `label names everyone who threw`() {
        assertEquals("Tye got you!", SnowballRules.whoGotYou(listOf(ball("a", "Tye", 1))))
        assertEquals("Tye got you 3 times!", SnowballRules.whoGotYou(listOf(ball("a", "Tye", 3), ball("b", "Tye", 2), ball("c", "Tye", 1))))
        assertEquals("Tye and Kevin got you!", SnowballRules.whoGotYou(listOf(ball("a", "Tye", 2), ball("b", "Kevin", 1))))
        assertEquals("Winston, Tye and Kevin got you!", SnowballRules.whoGotYou(listOf(ball("a", "Winston", 3), ball("b", "Tye", 2), ball("c", "Kevin", 1))))
        assertEquals("A, B and 2 others got you!", SnowballRules.whoGotYou(listOf("A", "B", "C", "D").mapIndexed { i, n -> ball("$i", n, 1) }))
    }

    @Test
    fun `a quick zigzag of three swipes clears it`() {
        val t = SnowWipeTracker(shortSidePx = 1600f, density = 2f) // 60 dp = 120 px
        t.start(100f, 300f)
        t.move(700f, 400f); t.turn()
        t.move(100f, 600f); t.turn()
        assertFalse(t.cleared)
        t.move(700f, 800f); t.end()
        assertTrue(t.cleared)
    }

    @Test
    fun `tiny jiggles don't count as swipes`() {
        val t = SnowWipeTracker(shortSidePx = 1600f, density = 2f)
        repeat(10) { t.start(100f, 100f); t.move(150f, 100f); t.end() }
        assertFalse(t.cleared)
        assertTrue(t.progress < 1f)
    }

    @Test
    fun `one long wipe clears it`() {
        val t = SnowWipeTracker(shortSidePx = 1000f, density = 2f)
        t.start(0f, 0f)
        t.move(600f, 0f)
        assertFalse(t.cleared)
        t.move(600f, 700f) // 1300 px > 1.2 x 1000
        assertTrue(t.cleared)
    }

    @Test
    fun `two hard jolts close together are a shake`() {
        val d = SnowShakeDetector()
        assertFalse(d.onReading(0f, 9.8f, 0f, 0))            // resting
        assertFalse(d.onReading(25f, 9.8f, 0f, 100))         // first jolt
        assertFalse(d.onReading(25f, 9.8f, 0f, 150))         // same jolt ringing
        assertTrue(d.onReading(-25f, 9.8f, 0f, 400))         // second jolt
    }

    @Test
    fun `jolts far apart are not a shake`() {
        val d = SnowShakeDetector()
        assertFalse(d.onReading(25f, 9.8f, 0f, 0))
        assertFalse(d.onReading(25f, 9.8f, 0f, 2000))
    }

    @Test
    fun `return throw costs 5 coins, targets latest non-self thrower, and stays exempt from daily limit`() {
        assertEquals(5, SnowballRules.RETURN_PRICE)
        assertFalse(SnowballRules.RETURN_ITEM_ID == SnowballRules.ITEM_ID)

        val volley = listOf(
            Snowball("a", "623", "Tye", "2026-12-14T18:00:00Z", 1L),
            Snowball("b", "389", "Winston", "2026-12-14T18:01:00Z", 2L),
            Snowball("c", "189", "Kevin", "2026-12-14T18:02:00Z", 3L)
        )
        assertEquals(SnowballReturnTarget("189", "Kevin"), SnowballRules.returnTarget(volley, myPin = "389"))
        assertEquals(SnowballReturnTarget("389", "Winston"), SnowballRules.returnTarget(volley, myPin = "189"))
        assertNull(SnowballRules.returnTarget(listOf(Snowball("x", "389", "Winston", "2026-12-14T18:00:00Z", 1L)), myPin = "389"))
    }
}
