package com.kkc.sheettracker.update

import com.kkc.sheettracker.logging.AppLog
import java.util.concurrent.CopyOnWriteArrayList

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
