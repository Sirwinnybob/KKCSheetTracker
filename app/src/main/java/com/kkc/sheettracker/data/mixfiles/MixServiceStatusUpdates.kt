package com.kkc.sheettracker.data.mixfiles

import com.kkc.sheettracker.data.cnc.CncMachine
import com.kkc.sheettracker.data.cnc.CncMachines
import com.kkc.sheettracker.data.cnc.MACHINE_POLL_INTERVAL_MS
import com.kkc.sheettracker.data.cnc.MixServiceStatus
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeoutOrNull

/** Blue's service reports read-only while Maestro starts, even when the mix catalog is reachable. */
internal fun observeMixServiceStatus(machine: CncMachine, fetch: suspend () -> MixServiceStatus?) = flow {
    if (machine.id != CncMachines.scmNew.id) {
        emit(fetch())
        return@flow
    }
    while (true) {
        emit(withTimeoutOrNull(MACHINE_POLL_INTERVAL_MS) { fetch() })
        delay(MACHINE_POLL_INTERVAL_MS)
    }
}.distinctUntilChanged()
