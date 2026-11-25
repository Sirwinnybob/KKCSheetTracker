package com.kkc.sheettracker.ui.cnc

import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.kkc.sheettracker.KKCApplication
import com.kkc.sheettracker.data.UiPreferencesStore
import com.kkc.sheettracker.data.cnc.*
import com.kkc.sheettracker.navigation.WorkMode
import java.util.Locale
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

private data class MachineAlert(val machine: CncMachine, val alert: SpoilboardAlert) {
    val key: String get() = "${machine.id}:${alert.id}"
    val requiresAttention: Boolean
        get() = alert.status == SpoilboardStatus.ACTIVE || alert.stillTooDeep
}

@Composable
internal fun SpoilboardAlerts(workMode: WorkMode, tabletId: String, readOnly: Boolean) {
    if (workMode != WorkMode.CNC) return
    val context = LocalContext.current
    val app = context.applicationContext as KKCApplication
    val owner = LocalLifecycleOwner.current
    val preferences = remember(app) { UiPreferencesStore(app) }
    val alarmMuted by produceState(preferences.isSpoilboardAlarmMuted(), preferences) {
        val stopObserving = preferences.observeSpoilboardAlarmMuted { value = it }
        value = preferences.isSpoilboardAlarmMuted()
        awaitDispose(stopObserving)
    }
    val alerts by produceState(emptyList<MachineAlert>(), app, owner) {
        val red = app.machineStatusStore
        val blue = app.newMachineStatusStore
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            val redLease = red.acquire()
            val blueLease = blue.acquire()
            try {
                combine(red.status, blue.status) { redStatus, blueStatus ->
                    listOf(CncMachines.scm to redStatus, CncMachines.scmNew to blueStatus).mapNotNull { (machine, status) ->
                        if (status is MachineStatus.Live) {
                            status.spoilboard?.let { MachineAlert(machine, it) }
                        } else {
                            // Keep an unresolved warning visible through a connection loss.
                            value.firstOrNull { it.machine.id == machine.id && it.requiresAttention }
                        }
                    }
                }.collect { value = it }
            } finally {
                blueLease.close()
                redLease.close()
            }
        }
    }
    var notified by rememberSaveable { mutableStateOf(arrayListOf<String>()) }
    LaunchedEffect(alerts) {
        val fixed = alerts.filter { !it.requiresAttention && it.key !in notified }
        if (fixed.isNotEmpty()) {
            notified = ArrayList((notified + fixed.map { it.key }).takeLast(64))
            val message = fixed.joinToString("\n") { (machine, alert) ->
                "Fixed. Reload ${alert.program} on ${machine.displayName}."
            }
            Toast.makeText(context, message, Toast.LENGTH_LONG).show()
        }
    }

    val scope = rememberCoroutineScope()
    var pendingKey by remember { mutableStateOf<String?>(null) }
    var acceptedKey by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<Pair<String, String>?>(null) }
    LaunchedEffect(alerts) {
        if (alerts.none { it.key == acceptedKey && it.alert.status == SpoilboardStatus.ACTIVE }) {
            acceptedKey = null
        }
    }
    val eligible = alerts.filter { it.requiresAttention }
    val target = eligible.firstOrNull { it.key == pendingKey } ?: eligible.firstOrNull() ?: return
    val pending = pendingKey != null || acceptedKey == target.key
    val (machine, alert) = target

    fun respond(action: SpoilboardAction) {
        if (pending) return
        pendingKey = target.key
        error = null
        scope.launch {
            try {
                val response = SpoilboardClient(machine.baseUrl).respond(alert.id, tabletId, action)
                app.statusStoreFor(machine).requestRefresh()
                when (response) {
                    SpoilboardResponse.Accepted -> acceptedKey = target.key
                    SpoilboardResponse.Conflict -> error = target.key to "The warning changed on the CNC. Refreshing its status."
                    is SpoilboardResponse.Failed -> error = target.key to response.message
                }
            } finally {
                pendingKey = null
            }
        }
    }

    LaunchedEffect(owner, target.key, alarmMuted) {
        if (alarmMuted) return@LaunchedEffect
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            playSpoilboardAlarm()
        }
    }

    SpoilboardEmergencyDialog(
        machineName = machine.displayName,
        alert = alert,
        readOnly = readOnly,
        pending = pending,
        error = error?.takeIf { it.first == target.key }?.second,
        onAction = ::respond,
    )
}

private val emergencyBackground = Color(0xFF5B1018)
private val emergencyPanel = Color(0xFFA91625)
private val emergencyText = Color(0xFFFFF7F7)

@Composable
internal fun SpoilboardEmergencyDialog(
    machineName: String,
    alert: SpoilboardAlert,
    readOnly: Boolean,
    pending: Boolean,
    error: String?,
    onAction: (SpoilboardAction) -> Unit,
) {
    val canRespond = alert.status == SpoilboardStatus.ACTIVE && !readOnly
    val canFix = canRespond && alert.fixable
    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(
            dismissOnBackPress = false,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        Surface(modifier = Modifier.fillMaxSize(), color = emergencyBackground, contentColor = emergencyText) {
            Box(Modifier.fillMaxSize().safeDrawingPadding().padding(20.dp), contentAlignment = Alignment.Center) {
                Surface(
                    modifier = Modifier.widthIn(max = 620.dp).fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    color = emergencyPanel,
                    contentColor = emergencyText,
                ) {
                    Column(
                        modifier = Modifier.verticalScroll(rememberScrollState()).padding(28.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Icon(Icons.Default.Warning, contentDescription = null, modifier = Modifier.size(42.dp))
                        Text(
                            "Spoilboard danger",
                            style = MaterialTheme.typography.headlineLarge,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.semantics { heading() },
                        )
                        Text("$machineName · ${alert.program}", style = MaterialTheme.typography.titleLarge)
                        Text(
                            if (alert.status == SpoilboardStatus.FIXED) {
                                "The file was updated, but some cuts are still too deep. Review them and reload the program at the CNC."
                            } else {
                                val depth = alert.deepestPast?.let { depthText(it, alert.unit) }
                                if (depth == null) "This program cuts too deep into the spoilboard."
                                else "This program cuts up to $depth past the bottom of the panel."
                            },
                            style = MaterialTheme.typography.bodyLarge,
                        )
                        if (alert.status == SpoilboardStatus.ACTIVE) {
                            if (canFix && alert.boreLineCount > 0) {
                                alert.boreFixDepth?.let {
                                    Text("Fix sets flagged bores to ${depthText(it, alert.unit)} past the panel bottom.")
                                }
                            }
                            if (alert.subprogramLineCount > 0) {
                                Text("Review flagged cuts in subprograms at the CNC.")
                            }
                            if (canFix || !canRespond) {
                                Text(
                                    if (canFix) "Fix the file, then reload it at the CNC."
                                    else "Resolve this warning at the CNC to continue.",
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                        if (canFix) {
                            Button(
                                onClick = { onAction(SpoilboardAction.FIX) },
                                enabled = !pending,
                                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = emergencyText,
                                    contentColor = emergencyBackground,
                                    disabledContainerColor = emergencyBackground,
                                    disabledContentColor = emergencyText,
                                ),
                            ) {
                                Text("Fix program")
                            }
                        }
                        if (canRespond) {
                            Column {
                                val colors = ButtonDefaults.textButtonColors(
                                    contentColor = emergencyText,
                                    disabledContentColor = emergencyText.copy(alpha = 0.65f),
                                )
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    TextButton(
                                        onClick = { onAction(SpoilboardAction.IGNORE_ONCE) },
                                        enabled = !pending,
                                        colors = colors,
                                    ) { Text("Ignore this time") }
                                    TextButton(
                                        onClick = { onAction(SpoilboardAction.IGNORE_FILE) },
                                        enabled = !pending,
                                        colors = colors,
                                    ) { Text("Always for this program") }
                                }
                                Text(
                                    "“Always” lasts until the program file changes.",
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                        }
                        if (pending) {
                            Text("Waiting for CNC…", modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                        }
                        if (error != null) {
                            Text(error, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Assertive })
                        }
                    }
                }
            }
        }
    }
}

private fun depthText(value: Double, unit: String?): String =
    String.format(Locale.US, "%.3f %s", value, unit.orEmpty()).trim()
