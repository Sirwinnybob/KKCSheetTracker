package com.kkc.sheettracker.update

import com.kkc.sheettracker.logging.AppLog
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.TimeoutException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Registry of synchronous "write pending state to disk now" hooks. An app update replaces the
 * process, so [runAll] runs right before an install begins and nothing the user just entered is lost.
 * Each hook must be quick (well under a second) and safe to call from any thread.
 */
object PreInstallFlush {
    private const val TAG = "KKC_PRE_INSTALL_FLUSH"

    private class Entry(val name: String, val flush: () -> Unit)

    private val entries = CopyOnWriteArrayList<Entry>()

    /** Registers [flush]; a later registration with the same [name] replaces the earlier one. */
    fun register(name: String, flush: () -> Unit) {
        entries.removeAll { it.name == name }
        entries.add(Entry(name, flush))
    }

    /**
     * Removes the hook registered under [name] only if it is still this exact [flush] instance, so a
     * disposing owner cannot remove a newer owner's registration of the same name.
     */
    fun unregister(name: String, flush: () -> Unit) {
        entries.removeAll { it.name == name && it.flush === flush }
    }

    /** Runs every hook in registration order, even after one throws. Returns the names that threw. */
    fun runAll(): List<String> {
        val failed = mutableListOf<String>()
        for (entry in entries) {
            try {
                entry.flush()
            } catch (t: Throwable) {
                failed += entry.name
                AppLog.w(TAG, "flush '${entry.name}' failed: ${t.message}")
            }
        }
        return failed
    }

    internal fun clearForTest() {
        entries.clear()
    }
}

/**
 * Blocks the calling thread until [block] finishes or [timeoutMs] passes. A timeout throws, so
 * [PreInstallFlush.runAll] reports the hook as failed instead of treating unfinished work as saved.
 * [block] runs in its own unstructured coroutine: a block stuck behind a busy writer cannot be
 * cancelled, and running it inside the timeout scope would make the timeout wait for it.
 */
internal fun awaitOrThrow(what: String, timeoutMs: Long, block: suspend () -> Unit) {
    val work = CoroutineScope(Dispatchers.Default).async { block() }
    val finished = runBlocking {
        withTimeoutOrNull(timeoutMs) { work.await() }
    }
    if (finished == null) throw TimeoutException("$what not finished within ${timeoutMs}ms")
}
