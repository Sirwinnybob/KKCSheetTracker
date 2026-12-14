package com.kkc.sheettracker.data.snowball

import java.time.Instant
import java.time.ZoneId

/*
 * Snowballs: a coworker buys one in the Hours Tracker shop (15 KK) and throws it at you. It lands
 * on your screen the next time you open or touch Hours Tracker or KKCSheetTracker, and a few swipes
 * or a shake wipe it off.
 *
 * Kept in step with KKCSheetTracker's copy of this file (same rules, same file layout), because
 * either app can be the one that shows the hit.
 *
 * Files, under the shared `.time_cards` folder (Syncthing), one write-once file each so two tablets
 * never fight over a file:
 *   <recipientPin>/snowballs/<snowballId>.json            written by the thrower's Hours Tracker
 *   <recipientPin>/snowball_hits/<hitAtMs>_<snowballId>.json   written by whichever app showed it
 * The hit file's name carries the time, so a folder listing alone says which snowballs already
 * landed and when the last one did (for the 5 minute gap).
 */

/** One thrown snowball, as written to the recipient's `snowballs` folder. */
data class Snowball(
    val id: String = "",
    val fromPin: String = "",
    val fromName: String = "",
    /** ISO-8601 instant, e.g. 2026-12-14T17:02:11.123Z. */
    val thrownAt: String = "",
    /** Picks the splat's shape, so every device draws this snowball the same way. */
    val seed: Long = 0L
)

/** What the receiving app should do now. */
sealed class SnowballDecision {
    /** Nothing waiting. */
    object Nothing : SnowballDecision()

    /** Snowballs are waiting but the last hit was under 5 minutes ago; look again at [atMs]. */
    data class WaitUntil(val atMs: Long) : SnowballDecision()

    /** Land these together as one hit (oldest first). */
    data class Land(val volley: List<Snowball>) : SnowballDecision()
}

/** Who a wiped-off volley can be thrown right back at. */
data class SnowballReturnTarget(val pin: String, val name: String)

/** Write-once 5-coin receipt written when Sheet Tracker throws a snowball back; Hours Tracker folds it into profile.json. */
data class SnowballReturnCharge(
    val id: String = "",
    val price: Int = SnowballRules.RETURN_PRICE,
    val thrownAt: String = "",
    val toName: String = ""
)

object SnowballRules {
    const val ITEM_ID = "consumable_snowball"
    const val PRICE = 15

    /** Return throw after wiping/shaking a hit off: 5 coins, exempt from [DAILY_LIMIT]. */
    const val RETURN_ITEM_ID = "consumable_snowball_return"
    const val RETURN_PRICE = 5

    /** Each person can throw this many a day (their local calendar day). */
    const val DAILY_LIMIT = 5

    /** Hits on one person land at least this far apart; later ones wait and land together. */
    const val MIN_GAP_MS = 5 * 60_000L

    /** A snowball nobody saw for this long has melted and never lands. */
    const val MELT_AFTER_MS = 3 * 24 * 60 * 60_000L

    /** At most this many splats in one hit, so even a big volley clears with a few swipes. */
    const val MAX_SPLATS = 5

    const val INBOX_DIR = "snowballs"
    const val HITS_DIR = "snowball_hits"
    const val CHARGES_DIR = "snowball_charges"

    fun inboxFileName(snowballId: String) = "$snowballId.json"

    fun chargeFileName(snowballId: String) = "$snowballId.json"

    fun hitFileName(snowballId: String, hitAtMs: Long) = "${hitAtMs}_$snowballId.json"

    /** (snowballId, hitAtMs) from a hit file name, or null for anything else (temp files etc.). */
    fun parseHitFileName(name: String): Pair<String, Long>? {
        if (!name.endsWith(".json")) return null
        val stem = name.removeSuffix(".json")
        val cut = stem.indexOf('_')
        if (cut <= 0 || cut == stem.length - 1) return null
        val at = stem.substring(0, cut).toLongOrNull() ?: return null
        return stem.substring(cut + 1) to at
    }

    /** Snowball id from an inbox file name, or null for temp files and anything else. */
    fun parseInboxFileName(name: String): String? =
        if (name.endsWith(".json") && name.length > ".json".length) name.removeSuffix(".json") else null

    fun thrownAtMs(s: Snowball): Long? = try {
        Instant.parse(s.thrownAt).toEpochMilli()
    } catch (e: Exception) {
        null
    }

    /**
     * Decides what lands now.
     * - Snowballs already hit, melted (older than 3 days) or with an unreadable time are ignored.
     * - When the last hit was under 5 minutes ago, everything waits until the 5 minutes are up.
     * - Otherwise every waiting snowball lands together in one hit.
     */
    fun decide(inbox: List<Snowball>, hitFileNames: List<String>, nowMs: Long): SnowballDecision {
        val hits = hitFileNames.mapNotNull { parseHitFileName(it) }
        val hitIds = hits.map { it.first }.toSet()
        val waiting = inbox
            .filter { it.id.isNotBlank() && it.id !in hitIds }
            .mapNotNull { s -> thrownAtMs(s)?.let { s to it } }
            .filter { (_, at) -> nowMs - at < MELT_AFTER_MS }
            .sortedBy { it.second }
            .map { it.first }
            .distinctBy { it.id }
        if (waiting.isEmpty()) return SnowballDecision.Nothing
        // A hit stamped far in the future came from a tablet with a wrong clock; don't let it
        // hold snowballs back for hours.
        val lastHit = hits.map { it.second }.filter { it <= nowMs + MIN_GAP_MS }.maxOrNull()
        if (lastHit != null && nowMs - lastHit < MIN_GAP_MS) {
            return SnowballDecision.WaitUntil(lastHit + MIN_GAP_MS)
        }
        return SnowballDecision.Land(waiting)
    }

    /** How many snowballs the thrower has thrown today, from the times of their throws. */
    fun throwsToday(throwTimesIso: List<String>, nowMs: Long, zone: ZoneId): Int {
        val today = Instant.ofEpochMilli(nowMs).atZone(zone).toLocalDate()
        return throwTimesIso.count { iso ->
            try {
                Instant.parse(iso).atZone(zone).toLocalDate() == today
            } catch (e: Exception) {
                false
            }
        }
    }

    fun throwsLeftToday(throwTimesIso: List<String>, nowMs: Long, zone: ZoneId): Int =
        (DAILY_LIMIT - throwsToday(throwTimesIso, nowMs, zone)).coerceAtLeast(0)

    /**
     * Who threw this volley, for the label: "Tye got you!", "Tye got you 3 times!",
     * "Tye and Kevin got you!", "Tye, Kevin and Barry got you!", "Tye, Kevin and 2 others got you!".
     */
    fun whoGotYou(volley: List<Snowball>): String {
        val names = volley.map { it.fromName.ifBlank { "Someone" } }.distinct()
        if (names.isEmpty()) return "Someone got you!"
        if (names.size == 1) {
            return if (volley.size > 1) "${names[0]} got you ${volley.size} times!" else "${names[0]} got you!"
        }
        val who = when (names.size) {
            2 -> "${names[0]} and ${names[1]}"
            3 -> "${names[0]}, ${names[1]} and ${names[2]}"
            else -> "${names[0]}, ${names[1]} and ${names.size - 2} others"
        }
        return "$who got you!"
    }

    /** Latest thrower in [volley] other than [myPin], for the post-wipe "Throw snowball back" popup. */
    fun returnTarget(volley: List<Snowball>, myPin: String): SnowballReturnTarget? =
        volley.lastOrNull { it.fromPin.isNotBlank() && it.fromPin != myPin }
            ?.let { SnowballReturnTarget(pin = it.fromPin, name = it.fromName.ifBlank { "them" }) }
}

/**
 * Tracks the finger wiping the snow off. It clears after a total wipe of 1.2 times the screen's
 * short side, or after 3 separate swipes of at least 60 dp, whichever comes first, so a quick
 * zigzag is enough and nobody has to scrub the whole screen.
 */
class SnowWipeTracker(shortSidePx: Float, density: Float) {
    private val clearDistance = 1.2f * shortSidePx
    private val minSwipe = 60f * density
    private var total = 0f
    private var strokeLen = 0f
    private var swipes = 0
    private var lastX = Float.NaN
    private var lastY = Float.NaN

    var cleared = false
        private set

    /** 0..1, how close the wipe is to clearing (drives the fade as you wipe). */
    val progress: Float
        get() = if (cleared) 1f else maxOf(total / clearDistance, swipes / SWIPES_TO_CLEAR.toFloat()).coerceIn(0f, 1f)

    fun start(x: Float, y: Float) {
        lastX = x; lastY = y; strokeLen = 0f
    }

    fun move(x: Float, y: Float) {
        if (lastX.isNaN()) { start(x, y); return }
        val dx = x - lastX
        val dy = y - lastY
        val d = kotlin.math.sqrt(dx * dx + dy * dy)
        total += d
        strokeLen += d
        lastX = x; lastY = y
        check()
    }

    fun end() {
        if (strokeLen >= minSwipe) swipes++
        strokeLen = 0f
        lastX = Float.NaN; lastY = Float.NaN
        check()
    }

    /** A zigzag can be one long stroke: each sharp turn of 60 dp or more counts as a swipe too. */
    fun turn() {
        if (strokeLen >= minSwipe) swipes++
        strokeLen = 0f
        check()
    }

    private fun check() {
        if (total >= clearDistance || swipes >= SWIPES_TO_CLEAR) cleared = true
    }

    companion object {
        const val SWIPES_TO_CLEAR = 3
        const val WIPE_RADIUS_DP = 44f
        const val AUTO_MELT_MS = 15_000L
    }
}

/**
 * Turns accelerometer readings into a shake: two hard jolts (over 2.2 g) within 0.8 s.
 * Readings are in m/s², as Android's accelerometer gives them (gravity included).
 */
class SnowShakeDetector(private val thresholdG: Float = 2.2f, private val windowMs: Long = 800L) {
    private var firstJoltAt = -1L
    private var lastJoltAt = -1L

    /** Returns true once a shake is detected. */
    fun onReading(x: Float, y: Float, z: Float, timeMs: Long): Boolean {
        val g = kotlin.math.sqrt(x * x + y * y + z * z) / 9.80665f
        if (g < thresholdG) return false
        if (lastJoltAt >= 0 && timeMs - lastJoltAt < 120) return false // same jolt, still ringing
        if (firstJoltAt >= 0 && timeMs - firstJoltAt <= windowMs) {
            firstJoltAt = -1L; lastJoltAt = -1L
            return true
        }
        firstJoltAt = timeMs
        lastJoltAt = timeMs
        return false
    }
}

/** How a snowball flies in before it hits. Picked from the snowball's seed, so every app agrees. */
enum class SnowFlight {
    /** Hard spin, speed lines, chunks flung off the rim. */
    FASTBALL,
    /** Spirals in around the target with a glittering trail. */
    CURVEBALL,
    /** Icy glow and a frosty tail; stretches just before it hits. */
    FROST_COMET;

    companion object {
        fun forSeed(seed: Long): SnowFlight {
            // Mix the bits first: seeds from one thrower can sit close together.
            var x = seed * -0x61c8864680b583ebL
            x = x xor (x ushr 31)
            val all = values()
            return all[Math.floorMod(x, all.size.toLong()).toInt()]
        }
    }
}
