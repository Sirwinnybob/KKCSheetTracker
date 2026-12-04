package com.kkc.sheettracker.ui.viewer

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.kkc.sheettracker.data.cnc.CncMachine
import com.kkc.sheettracker.data.cnc.CncMachines
import com.kkc.sheettracker.data.mixservice.XilogPreviewException
import com.kkc.sheettracker.data.mixservice.XilogTopViewClient
import java.io.IOException

@Composable
internal fun XilogProgramBrowser(
    job: String,
    initialMachine: CncMachine,
    onOpen: (XilogPreviewTarget) -> Unit,
    onDismiss: () -> Unit,
) {
    var machine by remember(job, initialMachine) { mutableStateOf(initialMachine) }
    var material by remember(job, machine) { mutableStateOf<String?>(null) }
    var retry by remember(job, machine, material) { mutableIntStateOf(0) }
    val selected = material
    val client = remember(machine) { XilogTopViewClient(machine) }
    val result by key(job, machine, selected, retry) {
        produceState<Result<List<String>>?>(null) {
            value = try {
                Result.success(if (selected == null) client.materials(job) else client.programs(job, selected))
            } catch (error: XilogPreviewException) {
                Result.failure(error)
            } catch (_: IOException) {
                Result.failure(XilogPreviewException("Could not reach ${machine.displayName}. Check the connection and retry."))
            }
        }
    }
    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = MaterialTheme.shapes.large) {
            Column(Modifier.fillMaxHeight(.8f).fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Program previews", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                    TextButton(onClick = onDismiss) { Text("Close") }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CncMachines.mixMachines.forEach { choice ->
                        FilterChip(selected = machine == choice, onClick = { machine = choice },
                            label = { Text(choice.displayName) })
                    }
                }
                if (selected != null) {
                    TextButton(onClick = { material = null }) { Text("All materials") }
                    Text(selected, style = MaterialTheme.typography.titleMedium)
                }
                val current = result
                when {
                    current == null -> Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                    current.isFailure -> Column {
                        Text(current.exceptionOrNull()?.message.orEmpty())
                        TextButton(onClick = { retry++ }) { Text("Retry") }
                    }
                    current.getOrThrow().isEmpty() -> Text("No programs found.")
                    else -> LazyColumn(Modifier.weight(1f)) {
                        items(current.getOrThrow(), key = { it }) { name ->
                            Text(
                                name,
                                Modifier.fillMaxWidth().clickable {
                                    if (selected == null) material = name
                                    else onOpen(XilogPreviewTarget(machine, job, selected, listOf(name)))
                                }.padding(vertical = 13.dp, horizontal = 4.dp),
                            )
                            HorizontalDivider()
                        }
                    }
                }
            }
        }
    }
}
