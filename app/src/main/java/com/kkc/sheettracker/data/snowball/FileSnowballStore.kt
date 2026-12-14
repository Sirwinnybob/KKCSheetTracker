package com.kkc.sheettracker.data.snowball

import com.kkc.sheettracker.data.EmployeeRecord
import java.io.File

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
