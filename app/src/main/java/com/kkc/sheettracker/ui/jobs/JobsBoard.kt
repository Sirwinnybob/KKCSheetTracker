package com.kkc.sheettracker.ui.jobs

import com.kkc.sheettracker.data.JobBoardEdit
import com.kkc.sheettracker.data.JobBoardRequestStore
import com.kkc.sheettracker.data.JobBoardSnapshot
import com.kkc.sheettracker.data.JobBoardAdminEditor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import java.io.File

internal data class JobsBoard(
    val saved: JobBoardSnapshot = JobBoardSnapshot(),
    val queued: List<JobBoardEdit> = emptyList()
) {
    fun applyTo(card: UnifiedJobUiModel, unsettled: List<JobBoardEdit> = emptyList()): UnifiedJobUiModel {
        val entry = saved.jobs[card.folderName]
        var labels = entry?.labels ?: card.labels
        var section = entry?.boardSection ?: card.boardSection
        for (edit in queued + unsettled) {
            if (edit.folderName != card.folderName) continue
            edit.labelIds?.let { ids -> labels = saved.labels.filter { it.id in ids } }
            edit.boardSection?.let { section = it }
        }
        val pending = section == 1
        val badges = if (pending) card.badges + JobBadge.PENDING_DELIVERY
        else card.badges - JobBadge.PENDING_DELIVERY
        return card.copy(labels = labels, boardSection = section, isPending = pending, badges = badges)
    }
}

internal class JobsBoardReader(private val baseDir: File, private val tabletId: String) {
    private val requests = JobBoardRequestStore(baseDir)
    private val boardFile = File(baseDir, "job_board.json")
    private val requestFile = requests.requestFile(tabletId)
    private var boardStamp: Pair<Long, Long>? = null
    private var requestStamp: Pair<Long, Long>? = null
    private var board = JobsBoard()

    fun read(): JobsBoard {
        val currentBoardStamp = boardFile.lastModified() to boardFile.length()
        if (currentBoardStamp != boardStamp) {
            // Keep the last usable board if Syncthing is replacing the file. Retry on the next read.
            JobBoardSnapshot.read(baseDir)?.let {
                board = board.copy(saved = it)
                boardStamp = currentBoardStamp
            }
        }
        val currentRequestStamp = requestFile.lastModified() to requestFile.length()
        if (currentRequestStamp != requestStamp) {
            board = board.copy(queued = requests.pendingEdits(tabletId))
            requestStamp = currentRequestStamp
        }
        return board
    }
}

internal object JobsBoardEditors {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val editors = mutableMapOf<Pair<File, String>, JobBoardAdminEditor>()

    fun forTablet(baseDir: File, tabletId: String): JobBoardAdminEditor =
        editors.getOrPut(baseDir to tabletId) { JobBoardAdminEditor(scope, baseDir, tabletId) }
}
