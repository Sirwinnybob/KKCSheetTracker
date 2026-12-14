package com.kkc.sheettracker.data.snowball

import com.google.gson.Gson

/** Where one app keeps the snowball files (see SnowballRules for the layout). */
interface SnowballStore {
    /** File names in <pin>/snowballs/. */
    fun listInbox(pin: String): List<String>
    fun readInbox(pin: String, fileName: String): String?
    /** File names in <pin>/snowball_hits/. */
    fun listHits(pin: String): List<String>
    /** Writes <pin>/snowball_hits/<fileName>; true when it was written. */
    fun writeHit(pin: String, fileName: String, json: String): Boolean
    /** Writes <pin>/snowballs/<fileName>; true when it was written. */
    fun writeInbox(pin: String, fileName: String, json: String): Boolean
}

/**
 * Reads one person's snowballs and records hits. Pure logic over a [SnowballStore], so the same
 * code runs in both apps and in tests. Not thread-safe: call it from one coroutine at a time.
 */
class SnowballInbox(private val store: SnowballStore, private val gson: Gson = Gson()) {
    // Snowball files never change once written, so each is read once.
    private val parsed = HashMap<String, Snowball?>()

    fun check(pin: String, nowMs: Long): SnowballDecision {
        if (pin.isBlank()) return SnowballDecision.Nothing
        val hitNames = store.listHits(pin)
        val hitIds = hitNames.mapNotNull { SnowballRules.parseHitFileName(it)?.first }.toSet()
        val waiting = store.listInbox(pin)
            .mapNotNull { name -> SnowballRules.parseInboxFileName(name)?.let { name to it } }
            .filter { (_, id) -> id !in hitIds }
            .mapNotNull { (name, _) -> read(pin, name) }
        return SnowballRules.decide(waiting, hitNames, nowMs)
    }

    /** Records that [volley] landed at [nowMs], so neither app shows it again. */
    fun markLanded(pin: String, volley: List<Snowball>, nowMs: Long): Boolean =
        volley.map { s ->
            store.writeHit(
                pin,
                SnowballRules.hitFileName(s.id, nowMs),
                gson.toJson(mapOf("id" to s.id, "hitAtMs" to nowMs))
            )
        }.all { it }

    private fun read(pin: String, name: String): Snowball? {
        val key = "$pin/$name"
        if (parsed.containsKey(key)) return parsed[key]
        val json = store.readInbox(pin, name) ?: return null // not synced yet: try again next time
        val s = try {
            gson.fromJson(json, Snowball::class.java)?.takeIf { it.id.isNotBlank() }
        } catch (e: Exception) {
            null
        }
        parsed[key] = s
        return s
    }
}
