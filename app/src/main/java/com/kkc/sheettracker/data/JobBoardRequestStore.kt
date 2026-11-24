package com.kkc.sheettracker.data

import com.google.gson.GsonBuilder
import java.io.File
import java.time.Instant

/**
 * One queued edit to a job's job_board.json entry — a label assignment, a board-section
 * (active/pending delivery) change, or both.
 */
data class JobBoardEdit(
    val folderName: String,
    val labelIds: List<Int>? = null,
    val boardSection: Int? = null
)

data class JobBoardEditRequest(
    val edits: List<JobBoardEdit>,
    val tabletId: String,
    val requestedAt: String
)

/**
 * The tablet's queued label/pending-delivery edits. The Hours Tracker backend polls for
 * per-tablet `job_board_request.<tabletId>.json` files (beside `job_board.json`), applies each
 * edit to the master `job_board.json` (oldest-first by `requestedAt`), then deletes each request
 * file individually. Multiple edits queued by THIS tablet before the next poll are merged by
 * folderName rather than overwritten, since an admin may tag several jobs within one poll window.
 *
 * CROSS-PROGRAM (see METADATA_AUDIT.md M-04): this used to be one shared
 * `job_board_request.json` — two tablets queuing edits before the same poll cycle collided
 * (lost update / unread `.sync-conflict-*` copy). Each tablet now owns a distinct filename keyed
 * on its own tabletId; the backend poller (`main_v2.py` `_apply_job_board_edit_requests`) globs
 * all matching files and applies them in timestamp order.
 */
class JobBoardRequestStore(private val baseDir: File) {

    private val gson = GsonBuilder().setPrettyPrinting().create()

    fun queueLabelEdit(folderName: String, labelIds: List<Int>, tabletId: String) {
        queueEdit(JobBoardEdit(folderName, labelIds = labelIds), tabletId)
    }

    fun queueBoardSectionEdit(folderName: String, boardSection: Int, tabletId: String) {
        queueEdit(JobBoardEdit(folderName, boardSection = boardSection), tabletId)
    }

    internal fun pendingEdits(tabletId: String): List<JobBoardEdit> = readExisting(requestFile(tabletId))

    internal fun requestFile(tabletId: String): File = File(baseDir, "job_board_request.$tabletId.json")

    internal fun queueEdit(edit: JobBoardEdit, tabletId: String) {
        val dest = requestFile(tabletId)
        // Guard the whole read-merge-write against concurrent edits FROM THIS TABLET. The lock is
        // keyed by the request file's absolute path (not the store instance) because separate
        // screens each build their own JobBoardRequestStore over the same file — a per-instance
        // lock would let two of them clobber each other's queued edits. This remains only an
        // in-process mutex — it does NOT protect against a second DEVICE writing concurrently
        // (see METADATA_AUDIT.md L-05, intentionally not fixed here); the cross-device collision
        // this file used to cause (M-04) is avoided because each tablet now writes its own file.
        synchronized(lockFor(dest)) {
            val existing = readExisting(dest)
            val existingEdit = existing.find { it.folderName == edit.folderName }
            val updatedEdit = edit.copy(
                labelIds = edit.labelIds ?: existingEdit?.labelIds,
                boardSection = edit.boardSection ?: existingEdit?.boardSection
            )
            val edits = existing.filterNot { it.folderName == edit.folderName } + updatedEdit

            val payload = JobBoardEditRequest(
                edits = edits,
                tabletId = tabletId,
                requestedAt = Instant.now().toString()
            )
            atomicWriteFile(dest, gson.toJson(payload))
        }
    }

    private fun readExisting(file: File): List<JobBoardEdit> {
        if (!file.exists()) return emptyList()
        return try {
            gson.fromJson(file.readText(), JobBoardEditRequest::class.java)?.edits ?: emptyList()
        } catch (e: Exception) {
            emptyList()
        }
    }

    companion object {
        // Per-request-file monitor shared across all store instances in this process.
        private val fileLocks = java.util.concurrent.ConcurrentHashMap<String, Any>()

        private fun lockFor(file: File): Any = fileLocks.getOrPut(file.absolutePath) { Any() }
    }
}
