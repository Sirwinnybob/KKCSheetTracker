package com.kkc.sheettracker.data.mixfiles

import com.google.gson.Gson
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.kkc.sheettracker.data.mixservice.*

data class SecondPassRevisionSnapshot(val hashes: Map<String, String>, val previews: Map<String, PgmPreviewFile> = emptyMap())
internal class RevisionRefused(message: String) : IllegalStateException(message)

fun previewRequest(draft: SecondPassDraft, pgm: String, hash: String, requestId: String = "preview"): PgmPreviewRequest {
    check(canEditPgm(pgm)) { "A-side programs cannot be edited" }
    check(validPgmHash(hash)) { "Refresh CNC revisions before previewing" }
    val name = draft.wanted.keys.firstOrNull { it.equals(pgm, true) } ?: error("PGM is not in this draft")
    val wanted = draft.wanted.getValue(name)
    val plan = planSecondPass(SecondPassDraft(mapOf(name to wanted), draft.current.filterKeys { it.equals(name, true) }))
    val restore = plan.any { it is SecondPassStep.Revert }
    return PgmPreviewRequest(requestId, listOf(PgmPreviewRow(name, when {
        wanted.superPass -> "super"
        wanted.secondPass -> "standard"
        else -> "none"
    }, wanted.removePUnload, hash, restore)))
}

class SecondPassRevisionSupport(
    val snapshot: SecondPassRevisionSnapshot,
    val refresh: suspend () -> Map<String, String>,
    val revert: suspend (String, String, String, List<PgmRevertRow>) -> MixServiceOperation,
) {
    private fun hash(values: Map<String, String>, name: String): String =
        values.pgmValue(name)?.takeIf(::validPgmHash) ?: throw RevisionRefused("Refresh CNC revisions before editing $name")

    fun preflight(plan: List<SecondPassStep>) {
        plan.flatMap { when (it) { is SecondPassStep.Edit -> it.rows.map(PgmEditRow::name); is SecondPassStep.Revert -> it.pgms } }
            .forEach { name ->
                val captured = hash(snapshot.hashes, name)
                snapshot.previews.pgmValue(name)?.let { preview ->
                    if (preview.originalSha256 != captured) throw RevisionRefused("$name changed since preview; refresh and review")
                }
            }
    }

    fun editRows(rows: List<PgmEditRow>, activeHashes: Map<String, String>): List<PgmEditRow> = rows.map { row ->
        // A restore row's preview shows Revert+Edit (restoreOriginal); its source is never bound to the restore.
        val preview = snapshot.previews.pgmValue(row.name)?.takeIf {
            !row.restorePUnload && it.requested.mode == row.secondPass && it.requested.removePUnload == row.removePUnload
        }
        row.copy(expectedSha256 = hash(activeHashes, row.name), expectedSourceSha256 = preview?.proposedSourceSha256)
    }

    fun revertRows(names: List<String>, activeHashes: Map<String, String>): List<PgmRevertRow> =
        names.map { PgmRevertRow(it, hash(activeHashes, it)) }

    suspend fun afterRestore(names: List<String>, activeHashes: Map<String, String>): Map<String, String> {
        val fresh = refresh()
        val merged = activeHashes.toMutableMap()
        for (name in names) {
            val restored = hash(fresh, name)
            val preview = snapshot.previews.pgmValue(name)
            if (preview != null && restored != preview.baseSha256) {
                throw RevisionRefused("$name differs from the previewed original; review CNC history before applying again")
            }
            merged[merged.keys.firstOrNull { it.equals(name, true) } ?: name] = restored
        }
        return merged
    }
}

private val PGM_MODES = setOf("none", "standard", "super")
private fun JsonObject.child(key: String): JsonObject? = get(key)?.takeIf(JsonElement::isJsonObject)?.asJsonObject
private fun JsonObject.text(key: String): String? = get(key)?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isString }?.asString
private fun JsonObject.flag(key: String): Boolean? = get(key)?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isBoolean }?.asBoolean

/** The editor's per-file outcome echoes a `restorePUnload` request. */
internal fun requestsPunloadRestore(file: JsonObject): Boolean = file.child("requested")?.has("restorePUnload") == true

/**
 * A restore outcome matches when it echoes exactly the standalone restore
 * (`{"mode":"none","removePUnload":false,"restorePUnload":true}`) and ends with PUNLOAD present
 * and the program's mode before the edit kept.
 */
internal fun punloadRestoreMatches(file: JsonObject): Boolean {
    val requested = file.child("requested") ?: return false
    if (requested.keySet() != setOf("mode", "removePUnload", "restorePUnload") || requested.text("mode") != "none" ||
        requested.flag("removePUnload") != false || requested.flag("restorePUnload") != true) return false
    val final = file.child("final") ?: return false
    val kept = final.text("mode")
    return kept in PGM_MODES && final.flag("punloadRemoved") == false && kept == file.child("before")?.text("mode")
}

/** Every `restorePUnload` row sent has a matching restore outcome; rows without a restore are not checked here. */
internal fun punloadRestoresConfirmed(result: Any?, rows: List<PgmEditRow>): Boolean {
    val restores = rows.filter(PgmEditRow::restorePUnload)
    if (restores.isEmpty()) return true
    return try {
        val files = Gson().toJsonTree(result).asJsonObject.getAsJsonArray("files").map { it.asJsonObject }
        restores.all { row ->
            files.filter { it.text("name")?.equals(row.name, true) == true }.singleOrNull()?.let(::punloadRestoreMatches) == true
        }
    } catch (_: Exception) { false }
}
