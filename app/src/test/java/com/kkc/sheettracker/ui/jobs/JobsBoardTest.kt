package com.kkc.sheettracker.ui.jobs

import com.kkc.sheettracker.data.JobBoardAdminEditor
import com.kkc.sheettracker.data.JobBoardEdit
import com.kkc.sheettracker.data.JobBoardRequestStore
import com.kkc.sheettracker.data.models.JobLabel
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class JobsBoardTest {
    @get:Rule val temp = TemporaryFolder()

    private fun writeBoard(assignedLabels: String = "[4]") {
        File(temp.root, "job_board.json").writeText(
            """
            {"labels":[{"id":4,"name":"URGENT","color":"#ef4444"}],
             "jobs":[{"folder_name":null,"label_ids":[]},
                     {"folder_name":"662r - WILLIS","label_ids":$assignedLabels}]}
            """.trimIndent()
        )
    }

    @Test
    fun reopeningJobsRestoresSavedLabelsToAnIndexOnlyCard() {
        writeBoard()
        val board = JobsBoardReader(temp.root, "tablet-a").read()

        assertEquals(listOf(JobLabel(4, "URGENT", "#ef4444")), board.applyTo(card).labels)
    }

    @Test
    fun reopeningJobsRestoresOwnQueuedRemovalWhileOffline() {
        writeBoard()
        val store = JobBoardRequestStore(temp.root)
        store.queueLabelEdit(card.folderName, emptyList(), "tablet-a")
        store.queueLabelEdit(card.folderName, listOf(4), "tablet-b")

        val board = JobsBoardReader(temp.root, "tablet-a").read()

        assertEquals(emptyList<JobLabel>(), board.applyTo(card).labels)
    }

    @Test
    fun reopenedScreenKeepsAnInFlightEditUntilTheSavedBoardCatchesUp() = runTest {
        writeBoard(assignedLabels = "[]")
        val editor = JobBoardAdminEditor(backgroundScope, temp.root, "tablet-a")
        val requestStarted = CompletableDeferred<Unit>()
        val releaseRequest = CompletableDeferred<Boolean>()
        editor.submit(
            JobBoardEdit(card.folderName, labelIds = listOf(4)),
            applyRemote = {
                requestStarted.complete(Unit)
                releaseRequest.await()
            },
            onError = { throw AssertionError(it) }
        )
        requestStarted.await()

        val reopened = JobsBoardReader(temp.root, "tablet-a").read()
        editor.reconcile(reopened.saved)
        val visible = reopened.applyTo(card, editor.changes.value.map { it.edit })
        assertEquals(listOf(JobLabel(4, "URGENT", "#ef4444")), visible.labels)

        writeBoard()
        releaseRequest.complete(true)
        testScheduler.runCurrent()
        val synced = JobsBoardReader(temp.root, "tablet-a").read()
        editor.reconcile(synced.saved)
        assertEquals(emptyList<JobBoardAdminEditor.Change>(), editor.changes.value)
        assertEquals(visible.labels, synced.applyTo(card).labels)
    }

    private val card = UnifiedJobUiModel(
        folderName = "662r - WILLIS",
        jobNumber = "662r",
        jobName = "WILLIS",
        isPinned = false,
        isPending = false,
        boardSection = 0,
        lineupPosition = 12,
        progressStyle = ProgressStyle.Specialty(emptyList(), 0, 0, 0f)
    )
}
