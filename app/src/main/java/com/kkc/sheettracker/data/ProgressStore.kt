package com.kkc.sheettracker.data

import android.graphics.Bitmap
import android.util.Log
import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.google.gson.JsonObject
import com.kkc.sheettracker.data.cnc.CncMaterialSidecars
import com.kkc.sheettracker.data.models.Material
import com.kkc.sheettracker.data.models.SheetStatus
import com.kkc.sheettracker.data.models.StatusCounts
import com.kkc.sheettracker.data.models.TabletProgress
import com.kkc.sheettracker.data.models.TrackerAction
import com.kkc.sheettracker.logging.AppLog
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.time.Instant
import java.util.ArrayDeque
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CompletableDeferred

/** CNC op-name mapping mirroring Ready Jobs Watcher's tracker_action_stream.py _CNC_OP_MAP.
 * Top-level (not private) so tests in this package can decode ndjson events directly. */
internal fun cncOpForAction(action: String): String = when (action) {
    "complete" -> "set_complete_true"
    "uncomplete" -> "set_complete_false"
    "skip" -> "set_skipped_true"
    "unskip" -> "set_skipped_false"
    "bad_part" -> "set_bad_part_true"
    "unbad_part" -> "set_bad_part_false"
    "bad_part_submitted" -> "bad_part_submitted"
    "view" -> "view"
    else -> action
}

internal fun cncActionForOp(op: String): String = when (op) {
    "set_complete_true" -> "complete"
    "set_complete_false" -> "uncomplete"
    "set_skipped_true" -> "skip"
    "set_skipped_false" -> "unskip"
    "set_bad_part_true" -> "bad_part"
    "set_bad_part_false" -> "unbad_part"
    "bad_part_submitted" -> "bad_part_submitted"
    "view" -> "view"
    else -> op
}

internal fun cncTrackerActionToEvent(action: TrackerAction): TrackerEvent {
    val payload = JsonObject()
    // CROSS-PROGRAM: Hours Tracker merges the per-tablet event stream by file, page and
    // fileFingerprint. These carry S2M trackingFile and the exact source revision for S2M.
    payload.addProperty("file", action.file)
    payload.addProperty("page", action.page)
    action.part?.let { payload.addProperty("part", it) }
    action.fileFingerprint?.let { payload.addProperty("fileFingerprint", it) }
    payload.addProperty("timestamp", action.timestamp)
    action.reNested?.let { payload.addProperty("reNested", it) }
    return TrackerEvent(
        op = cncOpForAction(action.action),
        payload = payload,
        wallTime = action.timestamp,
        lamport = TrackerLamportClock.next()
    )
}

internal fun decodeCncTrackerEvent(event: JsonObject): TrackerAction? = runCatching {
    val payload = event.getAsJsonObject("payload") ?: return@runCatching null
    val file = payload.get("file")?.takeIf { !it.isJsonNull }?.asString?.takeIf { it.isNotBlank() } ?: return@runCatching null
    val page = payload.get("page")?.takeIf { !it.isJsonNull }?.asInt ?: return@runCatching null
    val opField = event.get("op")?.takeIf { !it.isJsonNull }?.asString ?: return@runCatching null
    val action = cncActionForOp(opField)
    val timestamp = payload.get("timestamp")?.takeIf { !it.isJsonNull }?.asString
        ?: event.get("wallTime")?.takeIf { !it.isJsonNull }?.asString
        ?: ""
    // AUD-08: preserve the Lamport counter and event id so replay uses the same total order
    // as the watcher instead of discarding them and sorting on timestamp alone.
    val lamport = event.get("lamport")?.takeIf { !it.isJsonNull }?.asLong ?: 0L
    val eventId = event.get("eventId")?.takeIf { !it.isJsonNull }?.asString ?: ""
    TrackerAction(
        file = file,
        page = page,
        part = payload.get("part")?.takeIf { !it.isJsonNull }?.asInt,
        action = action,
        timestamp = timestamp,
        fileFingerprint = payload.get("fileFingerprint")?.takeIf { !it.isJsonNull }?.asString,
        reNested = payload.get("reNested")?.takeIf { !it.isJsonNull }?.asBoolean,
        lamport = lamport,
        eventId = eventId
    )
}.getOrNull()

private data class DraftBadPartEntry(
    val file: String,
    val page: Int,
    val fileFingerprint: String,
    val parts: List<Int> = emptyList()
)

private data class DraftBadPartState(
    val tabletId: String,
    val entries: List<DraftBadPartEntry> = emptyList()
)

private data class SheetKey(
    val file: String,
    val page: Int
)

private data class SheetIndexEntry(
    val usesS2mTrackingKey: () -> Boolean,
    val completeByFingerprint: MutableMap<String, Boolean> = mutableMapOf(),
    var completeLegacy: Boolean = false,
    var completeHasFingerprint: Boolean = false,
    val skippedByFingerprint: MutableMap<String, Boolean> = mutableMapOf(),
    var skippedLegacy: Boolean = false,
    var skippedHasFingerprint: Boolean = false,
    val badPartsByFingerprint: MutableMap<String, MutableMap<Int, Boolean>> = mutableMapOf(),
    val badPartsLegacy: MutableMap<Int, Boolean> = mutableMapOf(),
    var badPartsHasFingerprint: Boolean = false,
    val renestedByFingerprint: MutableMap<String, Boolean> = mutableMapOf(),
    var renestedLegacy: Boolean = false,
    var renestedHasFingerprint: Boolean = false,
    val observedFingerprints: MutableList<String> = mutableListOf(),
)

private data class MaterialTouchEntry(
    var lastTouchedPage: Int = 1,
    var lastTouchedAtMs: Long = 0L,
    var lastTouchedTimestamp: String = "",
    var fileFingerprint: String? = null
)

private data class JobProgressIndex(
    var actionCount: Int,
    val sheets: MutableMap<SheetKey, SheetIndexEntry>,
    val materialTouches: MutableMap<String, MaterialTouchEntry>,
    val allActions: MutableList<TrackerAction>
)

data class PreparedPageKey(
    val jobFolderName: String,
    val pdfFilename: String,
    val page: Int,
    val fileFingerprint: String
)

data class PreparedDiagram(
    val bitmap: Bitmap,
    /**
     * Diagram pixels per source-image pixel. Sidecar OCR boxes are in source-image pixels, so a
     * diagram decoded at reduced size carries the factor needed to map them onto [bitmap].
     */
    val sourceScale: Float = 1f
)

data class PreparedPageEntry(
    val diagram: PreparedDiagram,
    val createdAt: Long,
    val source: String
) {
    val diagramBitmap: Bitmap get() = diagram.bitmap
    val byteCount: Long get() = diagram.bitmap.allocationByteCount.toLong()
}

enum class PreparedStateInvalidationReason {
    IdentityChanged,
    FingerprintChanged,
    MemoryPressure,
    ManualRefresh,
    PathChanged
}

data class MaterialLastTouch(
    val page: Int,
    val touchedAtMs: Long,
    val timestamp: String,
    val fileFingerprint: String? = null
) {
    fun appliesTo(material: Material): Boolean = material.hasPdf || fileFingerprint == material.fileFingerprint
}

class ProgressStore(
    private val baseDir: File,
    private val tabletId: String,
    private val localStateDir: File,
    private val readOnly: Boolean = false,
    archiveFingerprintCompatibility: Boolean = false,
) {

    // Historical fingerprint matching is an archive-read concern only. Keep the safety boundary
    // inside the store as well as at ArchiveSession's call site so a writable/live store cannot
    // accidentally opt into archive semantics.
    private val archiveFingerprintCompatibility = archiveFingerprintCompatibility && readOnly

    private val gson: Gson = GsonBuilder().setPrettyPrinting().create()
    private val cncSidecars = CncMaterialSidecars()
    private val preparedPageCache = mutableMapOf<PreparedPageKey, PreparedPageEntry>()
    private val preparedPageOrder = ArrayDeque<PreparedPageKey>()
    private val preparedPageInFlight = mutableMapOf<PreparedPageKey, CompletableDeferred<PreparedDiagram?>>()
    private val preparedPageLock = Any()
    private val indexLock = Any()
    private val indexOperationLock = Any()
    private val writeLockByJob = ConcurrentHashMap<String, Any>()
    private val jobIndexes = mutableMapOf<String, JobProgressIndex>()
    private val draftStateCache = mutableMapOf<String, Pair<Long, DraftBadPartState>>()
    private val _progressVersion = MutableStateFlow(0L)
    val progressVersion: StateFlow<Long> = _progressVersion.asStateFlow()

    @Volatile
    var onSheetStatusChangedListener: ((jobFolderName: String, pdfFilename: String, page: Int, fileFingerprint: String, isComplete: Boolean) -> Unit)? = null

    internal companion object {
        private const val PREPARED_CACHE_MAX_ENTRIES = 24
        /** Diagrams are large (~13 MB each at display size); bound the cache by bytes too. */
        internal const val PREPARED_CACHE_MAX_BYTES = 160L * 1024 * 1024
    }

    init {
        if (!readOnly) localStateDir.mkdirs()
    }

    private fun bumpProgressVersion() {
        _progressVersion.value = _progressVersion.value + 1L
    }

    fun invalidateJobIndex(jobFolderName: String) {
        synchronized(indexOperationLock) {
            synchronized(indexLock) {
                jobIndexes.remove(jobFolderName)
            }
        }
        bumpProgressVersion()
    }

    fun invalidateJobIndexes(jobFolderNames: Collection<String>) {
        if (jobFolderNames.isEmpty()) return
        synchronized(indexOperationLock) {
            synchronized(indexLock) {
                jobFolderNames.forEach { jobIndexes.remove(it) }
            }
        }
        bumpProgressVersion()
    }

    fun invalidateAllIndexes() {
        synchronized(indexOperationLock) {
            synchronized(indexLock) {
                jobIndexes.clear()
            }
        }
        bumpProgressVersion()
    }

    fun invalidateFromTrackerFile(trackerFile: File): Boolean {
        val trackerDir = trackerFile.parentFile ?: return false
        if (!trackerDir.name.equals(".tracker", ignoreCase = true)) return false
        val cncDir = trackerDir.parentFile ?: return false
        if (!cncDir.name.equals("CNC", ignoreCase = true)) return false
        val jobDir = cncDir.parentFile ?: return false
        if (jobDir.name.isBlank()) return false
        invalidateJobIndex(jobDir.name)
        return true
    }

    private fun trackerDir(jobFolderName: String): File {
        return File(baseDir, "$jobFolderName/CNC/.tracker")
    }

    private fun eventsFile(jobFolderName: String): File {
        return File(trackerDir(jobFolderName), "events/$tabletId.ndjson")
    }

    private fun draftDir(jobFolderName: String): File {
        return File(localStateDir, "drafts/$jobFolderName")
    }

    private fun draftFile(jobFolderName: String): File {
        return File(draftDir(jobFolderName), "$tabletId.json")
    }

    private fun loadDraftState(jobFolderName: String): DraftBadPartState {
        val file = draftFile(jobFolderName)
        if (!file.exists()) {
            synchronized(indexLock) { draftStateCache.remove(jobFolderName) }
            return DraftBadPartState(tabletId)
        }
        val mtime = file.lastModified()
        synchronized(indexLock) {
            val cached = draftStateCache[jobFolderName]
            if (cached != null && cached.first == mtime) return cached.second
        }
        val state = try {
            val parsed = gson.fromJson(file.readText(), DraftBadPartState::class.java)
            sanitizeDraftBadPartState(parsed, tabletId)
        } catch (_: Exception) {
            DraftBadPartState(tabletId)
        }
        synchronized(indexLock) { draftStateCache[jobFolderName] = mtime to state }
        return state
    }

    private fun saveDraftState(jobFolderName: String, state: DraftBadPartState) {
        val dir = draftDir(jobFolderName)
        dir.mkdirs()
        val file = draftFile(jobFolderName)
        file.writeText(gson.toJson(state))
        synchronized(indexLock) { draftStateCache[jobFolderName] = file.lastModified() to state }
    }

    private fun trackerAction(
        pdfFilename: String,
        page: Int,
        action: String,
        fileFingerprint: String,
        part: Int? = null
    ) = TrackerAction(
        file = pdfFilename,
        page = page,
        part = part,
        action = action,
        timestamp = Instant.now().toString(),
        fileFingerprint = fileFingerprint
    )

    private fun appendAction(
        jobFolderName: String,
        pdfFilename: String,
        page: Int,
        action: String,
        fileFingerprint: String,
        part: Int? = null
    ) {
        if (readOnly) return
        appendActions(jobFolderName, listOf(trackerAction(pdfFilename, page, action, fileFingerprint, part)))
    }

    /**
     * Appends multiple actions as individual ndjson lines to this tablet's own event stream
     * (never rewriting prior lines -- see METADATA_AUDIT.md R-01), instead of the old
     * load-whole/rewrite-whole-file pattern. Callers that emit several actions at once
     * (markSheetComplete, resolveBadPartsOnSheet, resolveSpecificBadParts) still get one
     * coalesced index update, so the change monitor sees one version bump rather than many.
     *
     * Intentional tradeoff: append-only per-line durability replaces the old whole-file atomic
     * rewrite. That rewrite pattern (load-all → mutate → rewrite-all) is exactly what caused the
     * bugs R-01 fixes (lost concurrent peer writes, torn whole-file snapshots). With per-line
     * appends, a partial batch (e.g. entry 3 of 5 throws) leaves the successfully-appended events
     * durably recorded — which is correct for an event log — and we still bump the version for
     * those landed entries so listeners see them. The original exception still propagates.
     */
    private fun appendActions(jobFolderName: String, entries: List<TrackerAction>) {
        if (readOnly || entries.isEmpty()) return
        // appendTrackerEvent creates missing parents: a stale tap must not recreate a renamed or
        // archived job folder. Nothing is appended and the in-memory index is left untouched.
        if (!isLiveJobFolder(baseDir, jobFolderName)) {
            android.util.Log.w("ProgressStore", "Skipping write: job folder $jobFolderName is missing")
            JobFolderGuardEvents.report(jobFolderName)
            return
        }
        val writeLock = writeLockByJob.getOrPut(jobFolderName) { Any() }
        var appendedAny = false
        try {
            synchronized(indexOperationLock) {
                synchronized(writeLock) {
                    val file = eventsFile(jobFolderName)
                    entries.forEach { entry ->
                        appendTrackerEvent(file, cncTrackerActionToEvent(entry))
                        applyActionToIndex(jobFolderName, entry)
                        appendedAny = true
                    }
                }
            }
        } finally {
            if (appendedAny) bumpProgressVersion()
        }
    }

    fun loadAllProgress(jobFolderName: String): List<TabletProgress> {
        val dir = trackerDir(jobFolderName)
        if (!dir.exists()) return emptyList()

        val legacyProgress = dir.listFiles()
            ?.filter { it.isFile && it.extension.equals("json", ignoreCase = true) && !it.name.startsWith(".") && !it.name.contains(".sync-conflict-") }
            ?.mapNotNull { file ->
                try {
                    sanitizeProgress(
                        gson.fromJson(file.readText(), TabletProgress::class.java),
                        fallbackTabletId = file.nameWithoutExtension
                    )
                } catch (_: Exception) {
                    Log.w("KKC_PROGRESS", "Skipping malformed tracker file: ${file.absolutePath}")
                    null
                }
            }
            ?: emptyList()

        val eventsDir = File(dir, "events")
        val ndjsonProgress = eventsDir.listFiles()
            ?.filter { it.isFile && it.extension.equals("ndjson", ignoreCase = true) && !it.name.startsWith(".") && !it.name.contains(".sync-conflict-") }
            ?.map { file ->
                TabletProgress(
                    tabletId = file.nameWithoutExtension,
                    actions = readTrackerEvents(file).mapNotNull { decodeCncTrackerEvent(it) }
                )
            }
            ?: emptyList()

        val merged = linkedMapOf<String, MutableList<TrackerAction>>()
        (legacyProgress + ndjsonProgress).forEach { progress ->
            merged.getOrPut(progress.tabletId) { mutableListOf() }.addAll(progress.actions)
        }
        return merged.map { (id, actions) -> TabletProgress(tabletId = id, actions = actions) }
    }

    private fun sanitizeProgress(progress: TabletProgress?, fallbackTabletId: String): TabletProgress? {
        progress ?: return null
        val safeTabletId = (progress.tabletId as String?).orEmpty().ifBlank { fallbackTabletId }
        val safeActions = (progress.actions as? List<*>).orEmpty()
            .mapNotNull { it as? TrackerAction }
            .mapNotNull { sanitizeAction(it) }
        return TabletProgress(
            tabletId = safeTabletId,
            actions = safeActions
        )
    }

    private fun sanitizeAction(action: TrackerAction): TrackerAction? {
        val safeFile = (action.file as String?).orEmpty().trim()
        val safeAction = (action.action as String?).orEmpty().trim()
        val safeTimestamp = (action.timestamp as String?).orEmpty().trim()
        if (safeFile.isEmpty() || safeAction.isEmpty()) return null
        return TrackerAction(
            file = safeFile,
            page = action.page,
            part = action.part,
            action = safeAction,
            timestamp = safeTimestamp,
            fileFingerprint = action.fileFingerprint,
            reNested = action.reNested,
            lamport = action.lamport,
            // Pre-AUD-08 legacy JSON (consolidated.json, older per-tablet snapshots) has no
            // eventId key at all; Gson leaves this non-null field as a raw null for such files
            // instead of applying the "" default, so it must be defensively cast like the other
            // fields above rather than passed straight into TrackerAction's non-null parameter.
            eventId = (action.eventId as String?).orEmpty()
        )
    }

    // Cache freshness relies on explicit invalidation (TrackerChangeMonitor's FileObserver/poll
    // for other tablets' writes, applyActionToIndex for this tablet's own writes) rather than
    // re-validating against disk on every read — re-listing the tracker dir on every page lookup
    // was the dominant cost in dashboard/job-browser derivation on networked job boards.
    private fun ensureJobIndex(jobFolderName: String): JobProgressIndex {
        synchronized(indexOperationLock) {
            synchronized(indexLock) {
                jobIndexes[jobFolderName]?.let { return it }
            }

            val built = buildJobIndex(jobFolderName)
            synchronized(indexLock) {
                val current = jobIndexes[jobFolderName]
                if (current == null) {
                    jobIndexes[jobFolderName] = built
                    bumpProgressVersion()
                    return built
                }
                return current
            }
        }
    }

    private fun buildJobIndex(jobFolderName: String): JobProgressIndex {
        val startedAt = System.currentTimeMillis()
        val allActions = loadAllProgress(jobFolderName)
            .flatMap { it.actions }
            .sortedWith(TRACKER_TOTAL_ORDER)

        val sheets = mutableMapOf<SheetKey, SheetIndexEntry>()
        val materialTouches = mutableMapOf<String, MaterialTouchEntry>()
        allActions.forEach { action -> applyActionToSheets(jobFolderName, sheets, materialTouches, action) }

        AppLog.i(
            "KKC_PROGRESS",
            "Built index job=$jobFolderName actions=${allActions.size} sheets=${sheets.size} in ${System.currentTimeMillis() - startedAt}ms"
        )

        return JobProgressIndex(
            actionCount = allActions.size,
            sheets = sheets,
            materialTouches = materialTouches,
            allActions = allActions.toMutableList()
        )
    }

    private fun applyActionToIndex(jobFolderName: String, action: TrackerAction) {
        synchronized(indexLock) {
            val index = jobIndexes[jobFolderName] ?: return
            applyActionToSheets(jobFolderName, index.sheets, index.materialTouches, action)
            index.actionCount += 1
            index.allActions += action
        }
    }

    private fun parseTimestampMillis(timestamp: String?): Long {
        if (timestamp.isNullOrBlank()) return 0L
        return try {
            Instant.parse(timestamp).toEpochMilli()
        } catch (_: Exception) {
            0L
        }
    }

    private fun applyActionToSheets(
        jobFolderName: String,
        sheets: MutableMap<SheetKey, SheetIndexEntry>,
        materialTouches: MutableMap<String, MaterialTouchEntry>,
        action: TrackerAction
    ) {
        val entry = sheets.getOrPut(SheetKey(action.file, action.page)) {
            val file = action.file
            SheetIndexEntry(usesS2mTrackingKey = { usesS2mTrackingKey(jobFolderName, file) })
        }
        val fp = action.fileFingerprint?.takeIf { it.isNotBlank() }
        if (archiveFingerprintCompatibility && fp != null) {
            entry.observedFingerprints += fp
        }
        val touchedAtMs = parseTimestampMillis(action.timestamp)
        val touchEntry = materialTouches.getOrPut(action.file) { MaterialTouchEntry() }
        if (touchedAtMs >= touchEntry.lastTouchedAtMs) {
            touchEntry.lastTouchedAtMs = touchedAtMs
            touchEntry.lastTouchedPage = action.page.coerceAtLeast(1)
            touchEntry.lastTouchedTimestamp = action.timestamp
            touchEntry.fileFingerprint = fp
        }

        when (action.action) {
            "view" -> Unit
            "complete", "uncomplete" -> {
                val value = action.action == "complete"
                if (fp == null) {
                    entry.completeLegacy = value
                    if (value) {
                        entry.skippedLegacy = false
                        entry.renestedLegacy = false
                    }
                } else {
                    entry.completeHasFingerprint = true
                    entry.completeByFingerprint[fp] = value
                    if (value) {
                        entry.skippedByFingerprint[fp] = false
                        entry.renestedByFingerprint[fp] = false
                    }
                }
            }
            "skip", "unskip" -> {
                val value = action.action == "skip"
                val renestedValue = value && (action.reNested == true)
                if (fp == null) {
                    val wasRenested = entry.renestedLegacy
                    entry.skippedLegacy = value
                    entry.renestedLegacy = renestedValue
                    if (renestedValue) {
                        entry.completeLegacy = false
                    } else if (!value && wasRenested) {
                        entry.completeLegacy = true
                    }
                } else {
                    val wasRenested = entry.renestedByFingerprint[fp] ?: false
                    entry.skippedHasFingerprint = true
                    entry.skippedByFingerprint[fp] = value
                    entry.renestedHasFingerprint = true
                    entry.renestedByFingerprint[fp] = renestedValue
                    if (renestedValue) {
                        entry.completeHasFingerprint = true
                        entry.completeByFingerprint[fp] = false
                    } else if (!value && wasRenested) {
                        entry.completeHasFingerprint = true
                        entry.completeByFingerprint[fp] = true
                    }
                }
            }
            "bad_part", "unbad_part" -> {
                val partNum = action.part ?: return
                val value = action.action == "bad_part"
                if (fp == null) {
                    entry.badPartsLegacy[partNum] = value
                } else {
                    entry.badPartsHasFingerprint = true
                    val partMap = entry.badPartsByFingerprint.getOrPut(fp) { mutableMapOf() }
                    partMap[partNum] = value
                }
            }
            "bad_part_submitted" -> Unit // reporting marker only — touch timestamp already updated above
        }
    }

    private fun resolveSheetEntry(
        jobFolderName: String,
        pdfFilename: String,
        page: Int
    ): SheetIndexEntry? {
        val index = ensureJobIndex(jobFolderName)
        return index.sheets[SheetKey(pdfFilename, page)]
    }

    private fun resolveComplete(entry: SheetIndexEntry?, fileFingerprint: String): Boolean {
        if (entry == null) return false
        return if (entry.completeHasFingerprint) {
            val resolvedFingerprint = resolveFingerprint(entry, fileFingerprint, entry.completeByFingerprint)
            resolvedFingerprint?.let { entry.completeByFingerprint[it] ?: false } ?: false
        } else {
            entry.completeLegacy && !entry.usesS2mTrackingKey()
        }
    }

    private fun resolveSkipped(entry: SheetIndexEntry?, fileFingerprint: String): Boolean {
        if (entry == null) return false
        return if (entry.skippedHasFingerprint) {
            val resolvedFingerprint = resolveFingerprint(entry, fileFingerprint, entry.skippedByFingerprint)
            resolvedFingerprint?.let { entry.skippedByFingerprint[it] ?: false } ?: false
        } else {
            entry.skippedLegacy && !entry.usesS2mTrackingKey()
        }
    }

    private fun resolveRenested(entry: SheetIndexEntry?, fileFingerprint: String): Boolean {
        if (entry == null) return false
        return if (entry.renestedHasFingerprint) {
            val resolvedFingerprint = resolveFingerprint(entry, fileFingerprint, entry.renestedByFingerprint)
            resolvedFingerprint?.let { entry.renestedByFingerprint[it] ?: false } ?: false
        } else {
            entry.renestedLegacy && !entry.usesS2mTrackingKey()
        }
    }

    private fun resolveCommittedBadParts(entry: SheetIndexEntry?, fileFingerprint: String): Set<Int> {
        if (entry == null) return emptySet()
        val raw = if (entry.badPartsHasFingerprint) {
            val resolvedFingerprint = resolveFingerprint(entry, fileFingerprint, entry.badPartsByFingerprint)
            resolvedFingerprint?.let { entry.badPartsByFingerprint[it] ?: emptyMap() } ?: emptyMap()
        } else {
            entry.badPartsLegacy.takeUnless { it.isNotEmpty() && entry.usesS2mTrackingKey() }.orEmpty()
        }
        return raw.filterValues { it }.keys
    }

    private fun <T> resolveFingerprint(
        entry: SheetIndexEntry,
        requestedFingerprint: String,
        statesByFingerprint: Map<String, T>,
    ): String? {
        if (statesByFingerprint.containsKey(requestedFingerprint)) return requestedFingerprint
        if (!archiveFingerprintCompatibility) return null

        val requestedSize = fingerprintByteLength(requestedFingerprint) ?: return null
        if (entry.usesS2mTrackingKey()) return null
        return entry.observedFingerprints.asReversed().firstOrNull { historicalFingerprint ->
            fingerprintByteLength(historicalFingerprint) == requestedSize
        }
    }

    private fun usesS2mTrackingKey(jobFolderName: String, file: String): Boolean {
        val jobNumber = parseJobFolderName(jobFolderName)?.jobNumber ?: return false
        return cncSidecars.read(File(baseDir, "$jobFolderName/CNC"), jobNumber)
            .any { it.metadata.trackingFile == file }
    }

    private fun fingerprintByteLength(fileFingerprint: String): Long? {
        val separator = fileFingerprint.indexOf('_')
        if (separator <= 0 || separator == fileFingerprint.lastIndex) return null
        if (fileFingerprint.indexOf('_', separator + 1) >= 0) return null
        val byteLength = fileFingerprint.substring(0, separator).toLongOrNull() ?: return null
        if (byteLength < 0L) return null
        return fileFingerprint.substring(separator + 1).toLongOrNull()?.let { byteLength }
    }

    fun markSheetComplete(jobFolderName: String, pdfFilename: String, page: Int, fileFingerprint: String) {
        if (readOnly) return
        val actions = mutableListOf<TrackerAction>()
        if (isSheetSkipped(jobFolderName, pdfFilename, page, fileFingerprint)) {
            actions += trackerAction(pdfFilename, page, "unskip", fileFingerprint)
        }
        actions += trackerAction(pdfFilename, page, "complete", fileFingerprint)
        val draftParts = getDraftBadParts(jobFolderName, pdfFilename, page, fileFingerprint)
        draftParts.forEach { part ->
            actions += trackerAction(pdfFilename, page, "bad_part", fileFingerprint, part = part)
        }
        appendActions(jobFolderName, actions)
        clearDraftBadParts(jobFolderName, pdfFilename, page, fileFingerprint)
        onSheetStatusChangedListener?.invoke(jobFolderName, pdfFilename, page, fileFingerprint, true)
    }

    fun unmarkSheetComplete(jobFolderName: String, pdfFilename: String, page: Int, fileFingerprint: String) {
        if (readOnly) return
        appendAction(jobFolderName, pdfFilename, page, "uncomplete", fileFingerprint)
        onSheetStatusChangedListener?.invoke(jobFolderName, pdfFilename, page, fileFingerprint, false)
    }

    fun markSheetSkipped(jobFolderName: String, pdfFilename: String, page: Int, fileFingerprint: String) {
        if (readOnly) return
        appendAction(jobFolderName, pdfFilename, page, "skip", fileFingerprint)
    }

    fun unmarkSheetSkipped(jobFolderName: String, pdfFilename: String, page: Int, fileFingerprint: String) {
        if (readOnly) return
        appendAction(jobFolderName, pdfFilename, page, "unskip", fileFingerprint)
    }

    fun markSheetRenested(jobFolderName: String, pdfFilename: String, page: Int, fileFingerprint: String) {
        if (readOnly) return
        appendActions(
            jobFolderName,
            listOf(
                TrackerAction(
                    file = pdfFilename,
                    page = page,
                    action = "skip",
                    timestamp = Instant.now().toString(),
                    fileFingerprint = fileFingerprint,
                    reNested = true
                )
            )
        )
    }

    fun unmarkSheetRenested(jobFolderName: String, pdfFilename: String, page: Int, fileFingerprint: String) {
        if (readOnly) return
        appendActions(
            jobFolderName,
            listOf(
                TrackerAction(
                    file = pdfFilename,
                    page = page,
                    action = "unskip",
                    timestamp = Instant.now().toString(),
                    fileFingerprint = fileFingerprint,
                    reNested = false
                )
            )
        )
    }

    fun isSheetRenested(jobFolderName: String, pdfFilename: String, page: Int, fileFingerprint: String): Boolean {
        val entry = resolveSheetEntry(jobFolderName, pdfFilename, page)
        return resolveRenested(entry, fileFingerprint)
    }

    fun markSheetViewed(jobFolderName: String, pdfFilename: String, page: Int, fileFingerprint: String) {
        if (readOnly) return
        appendAction(jobFolderName, pdfFilename, page, "view", fileFingerprint)
    }

    fun isSheetComplete(jobFolderName: String, pdfFilename: String, page: Int, fileFingerprint: String): Boolean {
        val entry = resolveSheetEntry(jobFolderName, pdfFilename, page)
        return resolveComplete(entry, fileFingerprint)
    }

    fun isSheetSkipped(jobFolderName: String, pdfFilename: String, page: Int, fileFingerprint: String): Boolean {
        val entry = resolveSheetEntry(jobFolderName, pdfFilename, page)
        return resolveSkipped(entry, fileFingerprint)
    }

    fun getDraftBadParts(
        jobFolderName: String,
        pdfFilename: String,
        page: Int,
        fileFingerprint: String
    ): Set<Int> {
        val state = loadDraftState(jobFolderName)
        return state.entries.firstOrNull {
            it.file == pdfFilename && it.page == page && it.fileFingerprint == fileFingerprint
        }?.parts?.toSet() ?: emptySet()
    }

    fun clearDraftBadParts(
        jobFolderName: String,
        pdfFilename: String,
        page: Int,
        fileFingerprint: String
    ) {
        if (readOnly) return
        val state = loadDraftState(jobFolderName)
        val next = state.copy(
            entries = state.entries.filterNot {
                it.file == pdfFilename && it.page == page && it.fileFingerprint == fileFingerprint
            }
        )
        saveDraftState(jobFolderName, next)
        bumpProgressVersion()
    }

    private fun toggleDraftBadPart(
        jobFolderName: String,
        pdfFilename: String,
        page: Int,
        fileFingerprint: String,
        partNumber: Int
    ) {
        val state = loadDraftState(jobFolderName)
        val idx = state.entries.indexOfFirst {
            it.file == pdfFilename && it.page == page && it.fileFingerprint == fileFingerprint
        }
        val existingParts = if (idx >= 0) state.entries[idx].parts.toMutableSet() else mutableSetOf()
        if (partNumber in existingParts) existingParts.remove(partNumber) else existingParts.add(partNumber)

        val nextEntries = state.entries.toMutableList()
        if (idx >= 0) {
            if (existingParts.isEmpty()) {
                nextEntries.removeAt(idx)
            } else {
                nextEntries[idx] = nextEntries[idx].copy(parts = existingParts.sorted())
            }
        } else if (existingParts.isNotEmpty()) {
            nextEntries += DraftBadPartEntry(
                file = pdfFilename,
                page = page,
                fileFingerprint = fileFingerprint,
                parts = existingParts.sorted()
            )
        }
        saveDraftState(jobFolderName, state.copy(entries = nextEntries))
        bumpProgressVersion()
    }

    fun toggleBadPart(jobFolderName: String, pdfFilename: String, page: Int, fileFingerprint: String, partNumber: Int) {
        if (readOnly) return
        if (isSheetComplete(jobFolderName, pdfFilename, page, fileFingerprint)) {
            val isBad = isPartBad(jobFolderName, pdfFilename, page, fileFingerprint, partNumber)
            appendAction(
                jobFolderName = jobFolderName,
                pdfFilename = pdfFilename,
                page = page,
                action = if (isBad) "unbad_part" else "bad_part",
                fileFingerprint = fileFingerprint,
                part = partNumber
            )
        } else {
            toggleDraftBadPart(jobFolderName, pdfFilename, page, fileFingerprint, partNumber)
        }
    }

    fun isPartBad(
        jobFolderName: String,
        pdfFilename: String,
        page: Int,
        fileFingerprint: String,
        partNumber: Int
    ): Boolean {
        val committed = getCommittedBadParts(jobFolderName, pdfFilename, page, fileFingerprint)
        val drafts = getDraftBadParts(jobFolderName, pdfFilename, page, fileFingerprint)
        return partNumber in committed || partNumber in drafts
    }

    private fun getCommittedBadParts(
        jobFolderName: String,
        pdfFilename: String,
        page: Int,
        fileFingerprint: String
    ): Set<Int> {
        val entry = resolveSheetEntry(jobFolderName, pdfFilename, page)
        return resolveCommittedBadParts(entry, fileFingerprint)
    }

    fun getBadParts(
        jobFolderName: String,
        pdfFilename: String,
        page: Int,
        fileFingerprint: String,
        includeDraft: Boolean = true
    ): Set<Int> {
        val committed = getCommittedBadParts(jobFolderName, pdfFilename, page, fileFingerprint)
        if (!includeDraft) return committed
        return committed + getDraftBadParts(jobFolderName, pdfFilename, page, fileFingerprint)
    }

    /**
     * Returns the count of bad parts on [pdfFilename]/[fileFingerprint] that have not yet been
     * submitted for engineer notification. Includes both committed bad_part actions (no matching
     * bad_part_submitted) AND draft bad parts (marked bad but sheet not yet completed), so the
     * "Report Bad Parts" button appears as soon as any part is marked bad.
     */
    fun getPendingBadPartsForMaterial(
        jobFolderName: String,
        pdfFilename: String,
        fileFingerprint: String
    ): Int {
        // Committed pending: bad_part actions with no corresponding bad_part_submitted.
        // Reuses the cached job index's action list instead of re-reading/re-parsing the
        // tracker directory from scratch for every material.
        val index = ensureJobIndex(jobFolderName)
        val allActions = synchronized(indexLock) { index.allActions.toList() }
            .filter { action ->
                if (action.file != pdfFilename) return@filter false
                val entry = index.sheets[SheetKey(action.file, action.page)]
                if (entry?.badPartsHasFingerprint == true) {
                    val resolvedFingerprint = resolveFingerprint(
                        entry,
                        fileFingerprint,
                        entry.badPartsByFingerprint,
                    )
                    resolvedFingerprint != null && action.fileFingerprint == resolvedFingerprint
                } else {
                    (action.fileFingerprint ?: "") == fileFingerprint
                }
            }
            .sortedWith(TRACKER_TOTAL_ORDER)
        val pending = mutableSetOf<Pair<Int, Int>>() // (page, partNumber)
        for (action in allActions) {
            val partNum = action.part ?: continue
            val pair = Pair(action.page, partNum)
            when (action.action) {
                "bad_part" -> pending.add(pair)
                "unbad_part" -> pending.remove(pair)
                "bad_part_submitted" -> pending.remove(pair)
            }
        }
        // Draft pending: bad parts marked on incomplete sheets (not yet in tracker JSON)
        val draftCount = loadDraftState(jobFolderName).entries
            .filter { it.file == pdfFilename && it.fileFingerprint == fileFingerprint }
            .sumOf { it.parts.size }
        return pending.size + draftCount
    }

    /**
     * Appends a "bad_part_submitted" action for every currently-pending bad part on
     * [pdfFilename]/[fileFingerprint], signalling the Ready Jobs Watcher to alert the engineer.
     */
    fun submitPendingBadParts(
        jobFolderName: String,
        pdfFilename: String,
        fileFingerprint: String
    ) {
        if (readOnly) return
        val index = ensureJobIndex(jobFolderName)
        val allActions = synchronized(indexLock) { index.allActions.toList() }
            .filter { it.file == pdfFilename && (it.fileFingerprint ?: "") == fileFingerprint }
            .sortedWith(TRACKER_TOTAL_ORDER)
        val pending = mutableSetOf<Pair<Int, Int>>() // (page, partNumber)
        for (action in allActions) {
            val partNum = action.part ?: continue
            val pair = Pair(action.page, partNum)
            when (action.action) {
                "bad_part" -> pending.add(pair)
                "unbad_part" -> pending.remove(pair)
                "bad_part_submitted" -> pending.remove(pair)
            }
        }
        for ((page, partNum) in pending.sortedWith(compareBy({ it.first }, { it.second }))) {
            appendAction(
                jobFolderName = jobFolderName,
                pdfFilename = pdfFilename,
                page = page,
                action = "bad_part_submitted",
                fileFingerprint = fileFingerprint,
                part = partNum
            )
        }
    }

    fun resolveBadPartsOnSheet(
        jobFolderName: String,
        pdfFilename: String,
        page: Int,
        fileFingerprint: String
    ) {
        if (readOnly) return
        val committed = getCommittedBadParts(jobFolderName, pdfFilename, page, fileFingerprint)
        appendActions(
            jobFolderName,
            committed.map { partNumber ->
                trackerAction(pdfFilename, page, "unbad_part", fileFingerprint, part = partNumber)
            }
        )
        clearDraftBadParts(jobFolderName, pdfFilename, page, fileFingerprint)
    }

    fun resolveSpecificBadParts(
        jobFolderName: String,
        pdfFilename: String,
        page: Int,
        fileFingerprint: String,
        partNumbers: Set<Int>
    ): Int {
        if (readOnly) return 0
        if (partNumbers.isEmpty()) return 0
        val committed = getCommittedBadParts(jobFolderName, pdfFilename, page, fileFingerprint)
        val targets = committed.intersect(partNumbers)
        appendActions(
            jobFolderName,
            targets.map { partNumber ->
                trackerAction(pdfFilename, page, "unbad_part", fileFingerprint, part = partNumber)
            }
        )
        return targets.size
    }

    fun getSheetStatus(jobFolderName: String, pdfFilename: String, page: Int, fileFingerprint: String): SheetStatus {
        val entry = resolveSheetEntry(jobFolderName, pdfFilename, page)
        val isComplete = resolveComplete(entry, fileFingerprint)
        val isSkipped = resolveSkipped(entry, fileFingerprint)
        val isRenested = resolveRenested(entry, fileFingerprint)
        val hasCommittedBadParts = isComplete && resolveCommittedBadParts(entry, fileFingerprint).isNotEmpty()

        return when {
            hasCommittedBadParts -> SheetStatus.HAS_BAD_PARTS
            isComplete -> SheetStatus.COMPLETE
            isRenested -> SheetStatus.RE_NESTED
            isSkipped -> SheetStatus.SKIPPED
            else -> SheetStatus.NOT_STARTED
        }
    }

    fun getMaterialTrackablePages(material: Material): List<Int> {
        val metadataPages = material.metadata?.pages.orEmpty()
        val visibleFromMetadata = metadataPages
            .filterNot { it.hiddenInApp || it.trackingExcluded || it.isPartListContinuation }
            .mapNotNull { page ->
                val number = page.pageNumber
                number.takeIf { it in 1..material.pageCount }
            }
            .distinct()
            .sorted()
        return if (visibleFromMetadata.isNotEmpty()) visibleFromMetadata else (1..material.pageCount).toList()
    }

    fun getMaterialStatusCounts(jobFolderName: String, material: Material): StatusCounts {
        var complete = 0
        var bad = 0
        var skipped = 0
        var notStarted = 0
        var reNested = 0

        val index = ensureJobIndex(jobFolderName)
        val visiblePages = getMaterialTrackablePages(material)
        for (page in visiblePages) {
            val entry = index.sheets[SheetKey(material.pdfFilename, page)]
            val isComplete = resolveComplete(entry, material.fileFingerprint)
            val isSkipped = resolveSkipped(entry, material.fileFingerprint)
            val isRenested = resolveRenested(entry, material.fileFingerprint)
            val hasBad = isComplete && resolveCommittedBadParts(entry, material.fileFingerprint).isNotEmpty()

            when {
                hasBad -> {
                    complete++
                    bad++
                }
                isComplete -> complete++
                isRenested -> reNested++
                isSkipped -> skipped++
                else -> notStarted++
            }
        }

        return StatusCounts(
            total = visiblePages.size,
            complete = complete,
            bad = bad,
            skipped = skipped,
            notStarted = notStarted,
            reNested = reNested
        )
    }

    fun getJobStatusCounts(jobFolderName: String, materials: List<Material>): StatusCounts {
        var total = 0
        var complete = 0
        var bad = 0
        var skipped = 0
        var notStarted = 0

        var reNested = 0
        val index = ensureJobIndex(jobFolderName)
        materials.forEach { material ->
            for (page in getMaterialTrackablePages(material)) {
                val entry = index.sheets[SheetKey(material.pdfFilename, page)]
                val isComplete = resolveComplete(entry, material.fileFingerprint)
                val isSkipped = resolveSkipped(entry, material.fileFingerprint)
                val isRenested = resolveRenested(entry, material.fileFingerprint)
                val hasBad = isComplete && resolveCommittedBadParts(entry, material.fileFingerprint).isNotEmpty()

                total++
                when {
                    hasBad -> {
                        complete++
                        bad++
                    }
                    isComplete -> complete++
                    isRenested -> reNested++
                    isSkipped -> skipped++
                    else -> notStarted++
                }
            }
        }

        return StatusCounts(total, complete, bad, skipped, notStarted, reNested)
    }

    /**
     * Returns live tracker-state counts against a caller-owned canonical sheet total.
     *
     * The tracker index records only pages that have actions, so it cannot establish a
     * job denominator on its own. Callers without a canonical total must fall back to
     * cache_index instead of turning one acted-on sheet into a one-sheet job.
     */
    fun getIndexJobStatusCountsOrNull(
        jobFolderName: String,
        canonicalTotal: Int? = null
    ): StatusCounts? {
        val index = synchronized(indexLock) { jobIndexes[jobFolderName] } ?: return null
        val total = canonicalTotal?.coerceAtLeast(0) ?: return null
        var complete = 0
        var bad = 0
        var skipped = 0
        var reNested = 0
        index.sheets.forEach { (_, entry) ->
            val hasFP = entry.completeByFingerprint.isNotEmpty() ||
                    entry.skippedByFingerprint.isNotEmpty() ||
                    entry.renestedByFingerprint.isNotEmpty()
            val isComplete = if (hasFP) entry.completeByFingerprint.values.any { it } else entry.completeLegacy
            val isSkipped = if (hasFP) entry.skippedByFingerprint.values.any { it } else entry.skippedLegacy
            val hasRenested = if (hasFP) entry.renestedByFingerprint.values.any { it } else entry.renestedLegacy
            val hasBad = isComplete && (entry.badPartsByFingerprint.any { (_, parts) -> parts.any { it.value } } ||
                         entry.badPartsLegacy.any { it.value })
            when {
                hasBad -> { complete++; bad++ }
                isComplete -> complete++
                hasRenested -> reNested++
                isSkipped -> skipped++
                else -> {}
            }
        }
        return StatusCounts(
            total = total - reNested,
            complete = complete,
            bad = bad,
            skipped = skipped,
            notStarted = (total - complete - skipped - reNested).coerceAtLeast(0),
            reNested = reNested
        )
    }

    fun getMaterialLastTouches(jobFolderName: String): Map<String, MaterialLastTouch> {
        val index = ensureJobIndex(jobFolderName)
        return index.materialTouches.mapValues { (_, touch) ->
            MaterialLastTouch(
                page = touch.lastTouchedPage.coerceAtLeast(1),
                touchedAtMs = touch.lastTouchedAtMs,
                timestamp = touch.lastTouchedTimestamp,
                fileFingerprint = touch.fileFingerprint
            )
        }
    }

    /**
     * Returns last-touch data for this tablet only — used for per-tablet
     * "recent jobs" lists so each device shows its own history.
     */
    fun getLocalMaterialLastTouches(jobFolderName: String): Map<String, MaterialLastTouch> {
        val ownActions = readTrackerEvents(eventsFile(jobFolderName)).mapNotNull { decodeCncTrackerEvent(it) }
        val touches = mutableMapOf<String, MaterialTouchEntry>()
        ownActions.sortedWith(TRACKER_TOTAL_ORDER).forEach { action ->
            val ms = parseTimestampMillis(action.timestamp)
            val entry = touches.getOrPut(action.file) { MaterialTouchEntry() }
            if (ms >= entry.lastTouchedAtMs) {
                entry.lastTouchedAtMs = ms
                entry.lastTouchedPage = action.page.coerceAtLeast(1)
                entry.lastTouchedTimestamp = action.timestamp
                entry.fileFingerprint = action.fileFingerprint
            }
        }
        return touches.mapValues { (_, touch) ->
            MaterialLastTouch(
                page = touch.lastTouchedPage.coerceAtLeast(1),
                touchedAtMs = touch.lastTouchedAtMs,
                timestamp = touch.lastTouchedTimestamp,
                fileFingerprint = touch.fileFingerprint
            )
        }
    }

    fun getPreparedPageEntry(key: PreparedPageKey): PreparedPageEntry? {
        synchronized(preparedPageLock) {
            val existing = preparedPageCache[key] ?: return null
            preparedPageOrder.remove(key)
            preparedPageOrder.addLast(key)
            return existing
        }
    }

    suspend fun getOrPrepareDiagram(
        key: PreparedPageKey,
        source: String,
        producer: suspend () -> PreparedDiagram?
    ): PreparedDiagram? {
        getPreparedPageEntry(key)?.let { entry ->
            AppLog.d("KKC_PREPARED_STATE", "prewarm_reused key=$key source=$source")
            return entry.diagram
        }

        val deferred: CompletableDeferred<PreparedDiagram?>
        val isOwner: Boolean
        synchronized(preparedPageLock) {
            getPreparedPageEntry(key)?.let { entry ->
                AppLog.d("KKC_PREPARED_STATE", "prewarm_reused key=$key source=$source")
                return entry.diagram
            }
            val inFlight = preparedPageInFlight[key]
            if (inFlight != null) {
                deferred = inFlight
                isOwner = false
            } else {
                deferred = CompletableDeferred()
                preparedPageInFlight[key] = deferred
                isOwner = true
            }
        }

        if (!isOwner) {
            AppLog.d("KKC_PREPARED_STATE", "prewarm_reused key=$key source=${source}_inflight")
            return deferred.await()
        }

        AppLog.d("KKC_PREPARED_STATE", "prewarm_started key=$key source=$source")
        return try {
            val produced = producer()
            if (produced != null) {
                putPreparedPageEntry(
                    key = key,
                    entry = PreparedPageEntry(
                        diagram = produced,
                        createdAt = System.currentTimeMillis(),
                        source = source
                    )
                )
            }
            deferred.complete(produced)
            produced
        } catch (t: Throwable) {
            deferred.completeExceptionally(t)
            throw t
        } finally {
            synchronized(preparedPageLock) {
                preparedPageInFlight.remove(key)
            }
        }
    }

    fun invalidatePreparedPage(
        key: PreparedPageKey,
        reason: PreparedStateInvalidationReason
    ) {
        synchronized(preparedPageLock) {
            preparedPageCache.remove(key)
            preparedPageOrder.remove(key)
            preparedPageInFlight.remove(key)
        }
        AppLog.d("KKC_PREPARED_STATE", "prewarm_invalidated_reason=$reason key=$key")
    }

    fun invalidatePreparedPagesForDocument(
        jobFolderName: String,
        pdfFilename: String,
        reason: PreparedStateInvalidationReason
    ) {
        synchronized(preparedPageLock) {
            val keys = preparedPageCache.keys.filter {
                it.jobFolderName == jobFolderName && it.pdfFilename == pdfFilename
            }
            keys.forEach {
                preparedPageCache.remove(it)
                preparedPageOrder.remove(it)
                preparedPageInFlight.remove(it)
            }
        }
        AppLog.d(
            "KKC_PREPARED_STATE",
            "prewarm_invalidated_reason=$reason scope=document job=$jobFolderName pdf=$pdfFilename"
        )
    }

    fun invalidatePreparedPagesForJob(
        jobFolderName: String,
        reason: PreparedStateInvalidationReason
    ) {
        synchronized(preparedPageLock) {
            val keys = preparedPageCache.keys.filter { it.jobFolderName == jobFolderName }
            keys.forEach {
                preparedPageCache.remove(it)
                preparedPageOrder.remove(it)
                preparedPageInFlight.remove(it)
            }
        }
        AppLog.d("KKC_PREPARED_STATE", "prewarm_invalidated_reason=$reason scope=job job=$jobFolderName")
    }

    fun invalidateAllPreparedPages(reason: PreparedStateInvalidationReason) {
        synchronized(preparedPageLock) {
            preparedPageCache.clear()
            preparedPageOrder.clear()
            preparedPageInFlight.clear()
        }
        AppLog.d("KKC_PREPARED_STATE", "prewarm_invalidated_reason=$reason scope=all")
    }

    private fun putPreparedPageEntry(
        key: PreparedPageKey,
        entry: PreparedPageEntry
    ) {
        synchronized(preparedPageLock) {
            preparedPageCache[key] = entry
            preparedPageOrder.remove(key)
            preparedPageOrder.addLast(key)
            var totalBytes = preparedPageCache.values.sumOf { it.byteCount }
            // Always keep the newest entry, even if it alone exceeds the byte budget.
            while (
                preparedPageOrder.size > 1 &&
                (preparedPageOrder.size > PREPARED_CACHE_MAX_ENTRIES || totalBytes > PREPARED_CACHE_MAX_BYTES)
            ) {
                val stale = preparedPageOrder.removeFirst()
                totalBytes -= preparedPageCache.remove(stale)?.byteCount ?: 0L
                AppLog.d(
                    "KKC_PREPARED_STATE",
                    "prewarm_invalidated_reason=${PreparedStateInvalidationReason.MemoryPressure} key=$stale"
                )
            }
        }
    }

    fun pruneLocalStateForJob(jobFolderName: String, materials: List<Material>) {
        if (readOnly) return
        // A missing/empty metadata result is not authoritative. Pruning it would erase
        // local bad-part drafts and prepared-page caches for the whole job.
        if (materials.isEmpty()) return
        val validFingerprintsByPdf = materials.associate { it.pdfFilename to it.fileFingerprint }

        val draft = loadDraftState(jobFolderName)
        val filteredDraftEntries = draft.entries.filter { entry ->
            validFingerprintsByPdf[entry.file] == entry.fileFingerprint
        }
        if (filteredDraftEntries.size != draft.entries.size) {
            saveDraftState(jobFolderName, draft.copy(entries = filteredDraftEntries))
            bumpProgressVersion()
        }

        synchronized(preparedPageLock) {
            val validPreparedKeys = mutableSetOf<PreparedPageKey>()
            materials.forEach { material ->
                (1..material.pageCount).forEach { page ->
                    validPreparedKeys += PreparedPageKey(
                        jobFolderName = jobFolderName,
                        pdfFilename = material.pdfFilename,
                        page = page,
                        fileFingerprint = material.fileFingerprint
                    )
                }
            }
            val stale = preparedPageCache.keys.filter {
                it.jobFolderName == jobFolderName && it !in validPreparedKeys
            }
            stale.forEach {
                preparedPageCache.remove(it)
                preparedPageOrder.remove(it)
                preparedPageInFlight.remove(it)
                AppLog.d(
                    "KKC_PREPARED_STATE",
                    "prewarm_invalidated_reason=${PreparedStateInvalidationReason.FingerprintChanged} key=$it"
                )
            }
        }
    }

    private fun <T> gsonNullable(value: T): T? = value

    private fun sanitizeDraftBadPartState(state: DraftBadPartState?, defaultTabletId: String): DraftBadPartState {
        if (state == null) return DraftBadPartState(defaultTabletId)
        return DraftBadPartState(
            tabletId = gsonNullable(state.tabletId) ?: defaultTabletId,
            entries = (gsonNullable(state.entries) ?: emptyList()).map { entry ->
                DraftBadPartEntry(
                    file = gsonNullable(entry.file) ?: "",
                    page = entry.page,
                    fileFingerprint = gsonNullable(entry.fileFingerprint) ?: "",
                    parts = gsonNullable(entry.parts) ?: emptyList()
                )
            }
        )
    }

}
