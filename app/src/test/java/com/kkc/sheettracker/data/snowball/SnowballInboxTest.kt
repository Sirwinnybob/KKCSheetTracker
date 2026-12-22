package com.kkc.sheettracker.data.snowball

import com.google.gson.Gson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class SnowballInboxTest {
    /** In-memory stand-in for the shared folder. */
    private class FakeStore : SnowballStore {
        val inbox = HashMap<String, MutableMap<String, String>>()
        val hits = HashMap<String, MutableMap<String, String>>()
        var reads = 0
        override fun listInbox(pin: String) = inbox[pin]?.keys?.toList() ?: emptyList()
        override fun readInbox(pin: String, fileName: String): String? { reads++; return inbox[pin]?.get(fileName) }
        override fun listHits(pin: String) = hits[pin]?.keys?.toList() ?: emptyList()
        override fun writeHit(pin: String, fileName: String, json: String): Boolean { hits.getOrPut(pin) { HashMap() }[fileName] = json; return true }
        override fun writeInbox(pin: String, fileName: String, json: String): Boolean { inbox.getOrPut(pin) { HashMap() }[fileName] = json; return true }
    }

    private val t0 = Instant.parse("2026-12-14T20:00:00Z").toEpochMilli()

    private fun throwAt(store: FakeStore, pin: String, id: String, from: String, atMs: Long) {
        val s = Snowball(id, "p$from", from, Instant.ofEpochMilli(atMs).toString(), 42)
        store.writeInbox(pin, SnowballRules.inboxFileName(id), Gson().toJson(s))
    }

    @Test
    fun `three coworkers throw, one hit, then the 30-second gap, then the next`() {
        val store = FakeStore()
        val inbox = SnowballInbox(store)
        throwAt(store, "389", "a", "Tye", t0 - 60_000)
        throwAt(store, "389", "b", "Kevin", t0 - 30_000)
        throwAt(store, "389", "c", "Barry", t0 - 10_000)

        val first = inbox.check("389", t0) as SnowballDecision.Land
        assertEquals(3, first.volley.size)
        assertTrue(inbox.markLanded("389", first.volley, t0))
        assertEquals(SnowballDecision.Nothing, inbox.check("389", t0 + 1_000))

        // Tye throws again ten seconds into the cooldown.
        throwAt(store, "389", "d", "Tye", t0 + 10_000)
        assertEquals(SnowballDecision.WaitUntil(t0 + SnowballRules.MIN_GAP_MS), inbox.check("389", t0 + 11_000))
        val second = inbox.check("389", t0 + SnowballRules.MIN_GAP_MS) as SnowballDecision.Land
        assertEquals(listOf("d"), second.volley.map { it.id })
    }

    @Test
    fun `a hit recorded by the other app counts here too`() {
        val store = FakeStore()
        throwAt(store, "389", "a", "Tye", t0 - 60_000)
        // KKC showed it and wrote the hit file: Hours Tracker doesn't show it again.
        store.writeHit("389", SnowballRules.hitFileName("a", t0 - 30_000), "{}")
        assertEquals(SnowballDecision.Nothing, SnowballInbox(store).check("389", t0))
        // The next throw uses the same cooldown across both apps.
        throwAt(store, "389", "b", "Kevin", t0 - 10_000)
        val inbox = SnowballInbox(store)
        assertEquals(SnowballDecision.WaitUntil(t0), inbox.check("389", t0 - 1))
        val next = inbox.check("389", t0) as SnowballDecision.Land
        assertEquals(listOf("b"), next.volley.map { it.id })
    }

    @Test
    fun `each snowball file is read once and temp or broken files are ignored`() {
        val store = FakeStore()
        val inbox = SnowballInbox(store)
        throwAt(store, "389", "a", "Tye", t0 - 60_000)
        store.inbox["389"]!!["b.json.tmp"] = "{"
        store.inbox["389"]!!["c.json"] = "not json"
        inbox.check("389", t0); inbox.check("389", t0 + 1)
        assertEquals(2, store.reads) // a.json and c.json, once each
        assertEquals(listOf("a"), (inbox.check("389", t0) as SnowballDecision.Land).volley.map { it.id })
    }

    @Test
    fun `no PIN, no snowballs`() {
        assertEquals(SnowballDecision.Nothing, SnowballInbox(FakeStore()).check("", t0))
    }
}
