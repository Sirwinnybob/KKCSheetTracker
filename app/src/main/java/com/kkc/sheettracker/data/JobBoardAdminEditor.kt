package com.kkc.sheettracker.data

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

/** Serializes board writes and keeps recent changes visible while the synced board catches up. */
internal class JobBoardAdminEditor(
    private val scope: CoroutineScope,
    baseDir: File,
    private val tabletId: String
) {
    internal class Change(val edit: JobBoardEdit, val written: Boolean = false)

    private val store = JobBoardRequestStore(baseDir)
    private val mutex = Mutex()
    private val state = MutableStateFlow<List<Change>>(emptyList())
    val changes = state.asStateFlow()

    // Called from the UI thread. The scope outlives the Jobs screen.
    fun submit(
        edit: JobBoardEdit,
        applyRemote: suspend (JobBoardEdit) -> Boolean,
        onError: (Exception) -> Unit
    ) {
        val change = Change(edit)
        state.value = state.value.filterNot {
            it.edit.folderName == edit.folderName && (it.edit.labelIds != null) == (edit.labelIds != null)
        } + change
        scope.launch {
            val written = mutex.withLock {
                try {
                    val queued = withContext(Dispatchers.IO) { store.pendingEdits(tabletId).isNotEmpty() }
                    val applied = if (queued) false else try {
                        applyRemote(edit)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        false
                    }
                    if (!applied) withContext(Dispatchers.IO) { store.queueEdit(edit, tabletId) }
                    true
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    onError(e)
                    false
                }
            }
            val completed = Change(edit, written = true)
            state.value = if (written) state.value.map { if (it === change) completed else it }
            else state.value - change
            if (completed in state.value) {
                // The synced file normally acknowledges the write first. Bound the overlay if
                // another client changed the job again or if file sync is unavailable.
                delay(60_000)
                state.value = state.value - completed
            }
        }
    }

    fun reconcile(board: JobBoardSnapshot) {
        state.value = state.value.filterNot { change ->
            if (!change.written) return@filterNot false
            val edit = change.edit
            val saved = board.jobs[edit.folderName] ?: return@filterNot false
            val labelsMatch = edit.labelIds?.let { ids -> ids.toSet() == saved.labels.map { it.id }.toSet() } ?: true
            val sectionMatches = edit.boardSection?.let { it == saved.boardSection } ?: true
            labelsMatch && sectionMatches
        }
    }
}
