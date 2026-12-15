package com.kkc.sheettracker.data.snowball

import com.google.gson.Gson
import com.google.gson.JsonParser
import com.kkc.sheettracker.data.EmployeeRecord
import java.io.File
import java.time.Instant
import java.util.UUID
import kotlin.random.Random

/**
 * Snowball files straight on the synced `.time_cards` folder, the same folder Hours Tracker writes
 * to. Writes go to a temp file first and are renamed into place, so Syncthing never sends half a file.
 */
class FileSnowballStore(baseDir: File) : SnowballStore {
    private val root = File(baseDir, ".time_cards")

    private fun dir(pin: String, sub: String) = File(File(root, pin), sub)

    private fun list(pin: String, sub: String): List<String> =
        dir(pin, sub).list()?.filter { it.endsWith(".json") }.orEmpty()

    private fun write(pin: String, sub: String, fileName: String, json: String): Boolean = runCatching {
        val folder = dir(pin, sub)
        if (!folder.isDirectory && !folder.mkdirs()) return false
        val tmp = File(folder, ".$fileName.tmp")
        tmp.writeText(json)
        val target = File(folder, fileName)
        tmp.renameTo(target) || run { tmp.delete(); false }
    }.getOrDefault(false)

    override fun listInbox(pin: String) = list(pin, SnowballRules.INBOX_DIR)
    override fun readInbox(pin: String, fileName: String): String? =
        runCatching { File(dir(pin, SnowballRules.INBOX_DIR), fileName).takeIf { it.isFile }?.readText() }.getOrNull()
    override fun listHits(pin: String) = list(pin, SnowballRules.HITS_DIR)
    override fun writeHit(pin: String, fileName: String, json: String) = write(pin, SnowballRules.HITS_DIR, fileName, json)
    override fun writeInbox(pin: String, fileName: String, json: String) = write(pin, SnowballRules.INBOX_DIR, fileName, json)

    fun writeCharge(pin: String, fileName: String, json: String) = write(pin, SnowballRules.CHARGES_DIR, fileName, json)
}

/**
 * Available balance after subtracting write-once `snowball_charges` receipts
 * that Hours Tracker hasn't folded into `profile.json` yet.
 */
fun availableSnowballCoins(baseDir: File, pin: String, gson: Gson = Gson()): Int {
    val cleanPin = pin.trim()
    if (cleanPin.isEmpty()) return 0
    val timeCards = File(baseDir, ".time_cards")
    return runCatching {
        val empDir = File(timeCards, cleanPin).canonicalFile
        if (empDir.parentFile != timeCards.canonicalFile || empDir.name != cleanPin) return 0
        val profileFile = File(empDir, "profile.json")
        if (!profileFile.isFile) return 0
        val obj = JsonParser.parseString(profileFile.readText()).asJsonObject
        val coins = obj.get("coins")?.takeIf { it.isJsonPrimitive }?.asInt ?: 0
        val applied = obj.getAsJsonArray("appliedSnowballCharges")
            ?.filter { it.isJsonPrimitive && it.asJsonPrimitive.isString }
            ?.map { it.asString }
            ?.toSet()
            .orEmpty()
        val chargesDir = File(empDir, SnowballRules.CHARGES_DIR)
        val pending = chargesDir.listFiles()
            ?.filter { it.isFile && it.name.endsWith(".json") }
            ?.sumOf { file ->
                val id = SnowballRules.parseInboxFileName(file.name) ?: return@sumOf 0
                if (id in applied) 0
                else runCatching {
                    gson.fromJson(file.readText(), SnowballReturnCharge::class.java)?.price ?: SnowballReturnCharge().price
                }.getOrDefault(SnowballReturnCharge().price)
            } ?: 0
        (coins - pending).coerceAtLeast(0)
    }.getOrDefault(0)
}

/**
 * Reads the local Syncthing copy of the same shop catalog Hours Tracker uses.
 * Missing or unreadable catalogs disable new throws.
 */
fun loadSnowballShopOffer(baseDir: File): SnowballShopOffer? = runCatching {
    SnowballShopOffer.fromCatalog(File(File(baseDir, ".time_cards"), SnowballShopOffer.CATALOG_FILE).readText())
}.getOrNull()

/**
 * Throws at the current shop price. Paid returns create a write-once receipt for Hours Tracker;
 * free returns do not touch the sender's profile or create receipts.
 */
fun throwSnowballBackFromSheetTracker(
    baseDir: File,
    fromPin: String,
    fromName: String,
    toPin: String,
    toName: String,
    nowIso: String = Instant.now().toString(),
    snowballId: String = UUID.randomUUID().toString(),
    seed: Long = Random.nextLong(),
    gson: Gson = Gson(),
    /** The thrower's snowball look, SnowballIconCode.encode(); blank is the classic ball. */
    icon: String = "",
    expectedPrice: Int? = null
): Boolean {
    if (fromPin.isBlank() || toPin.isBlank() || fromPin == toPin) return false
    val offer = loadSnowballShopOffer(baseDir) ?: return false
    if (expectedPrice != null && offer.price != expectedPrice) return false
    if (offer.price > 0 && !offer.canAfford(availableSnowballCoins(baseDir, fromPin, gson))) return false
    val store = FileSnowballStore(baseDir)
    val snowball = Snowball(
        id = snowballId,
        fromPin = fromPin,
        fromName = fromName.ifBlank { fromPin },
        thrownAt = nowIso,
        seed = seed,
        icon = icon
    )
    if (!store.writeInbox(toPin, SnowballRules.inboxFileName(snowballId), gson.toJson(snowball))) return false
    if (offer.price == 0) return true
    val charge = SnowballReturnCharge(snowballId, offer.price, nowIso, toName)
    return store.writeCharge(fromPin, SnowballRules.chargeFileName(snowballId), gson.toJson(charge))
}

/**
 * Who is using this tablet, as a PIN: the name saved under Settings > Me (or by clocking in),
 * matched against the employee list. Blank or unknown means no snowballs on this tablet, since a
 * shared tablet with no name set belongs to nobody in particular.
 */
fun snowballPinFor(employeeName: String, employees: List<EmployeeRecord>): String? {
    val name = employeeName.trim()
    if (name.isBlank()) return null
    return employees.filter {
        it.name.equals(name, ignoreCase = true) ||
            it.displayName.equals(name, ignoreCase = true) ||
            it.pin == name
    }.map { it.pin }.distinct().singleOrNull()
}

/** Friendly display name for a return snowball's `fromName` label. */
fun snowballSenderNameFor(pin: String, employees: List<EmployeeRecord>, fallback: String): String {
    val record = employees.firstOrNull { it.pin == pin } ?: return fallback.ifBlank { pin }
    val custom = record.displayName.trim()
    if (custom.isNotEmpty()) return custom
    val parts = record.name.split(",").map { it.trim() }
    return if (parts.size == 2 && parts[0].isNotEmpty() && parts[1].isNotEmpty()) "${parts[1]} ${parts[0]}"
    else record.name.ifBlank { fallback.ifBlank { pin } }
}
