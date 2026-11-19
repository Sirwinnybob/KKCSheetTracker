package com.kkc.sheettracker.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.kkc.sheettracker.data.cnc.CncMachine
import com.kkc.sheettracker.data.cnc.MixServiceStatus
import com.kkc.sheettracker.data.mixfiles.MixFilesClient
import com.kkc.sheettracker.data.mixfiles.observeMixServiceStatus

@Composable
internal fun rememberMixServiceStatus(machine: CncMachine, client: MixFilesClient, refresh: Int): MixServiceStatus? {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val status = remember(machine, client) { mutableStateOf<MixServiceStatus?>(null) }
    LaunchedEffect(lifecycle, machine, client, refresh) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            observeMixServiceStatus(machine, client::serviceStatus).collect { status.value = it }
        }
    }
    return status.value
}
