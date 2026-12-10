package com.kkc.sheettracker.ui.assembly

import com.kkc.sheettracker.ui.components.AppContentScaffold
import com.kkc.sheettracker.ui.components.appNavBottomPadding
import com.kkc.sheettracker.ui.components.KKCPillAction
import com.kkc.sheettracker.ui.components.KKCPillActionRow
import com.kkc.sheettracker.ui.components.rememberJobPacketActions
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import com.kkc.sheettracker.ui.components.icons.ActionPrintIcon
import com.kkc.sheettracker.ui.components.PrintDocumentsModal
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.kkc.sheettracker.data.AssemblyStateStore
import com.kkc.sheettracker.data.JobRepository
import com.kkc.sheettracker.data.models.JobPdfRef
import com.kkc.sheettracker.data.SpecialtyStateStore
import com.kkc.sheettracker.ui.components.LocalNavBarDecoration
import com.kkc.sheettracker.ui.components.KKCTopAppBar
import com.kkc.sheettracker.ui.specialty.SpecialtyChecklistRow
import com.kkc.sheettracker.ui.specialty.SpecialtySurfaceMode
import com.kkc.sheettracker.ui.specialty.checklistTogglesForItem
import com.kkc.sheettracker.ui.specialty.isChecklistItemComplete
import com.kkc.sheettracker.ui.specialty.isItemRelevantToMode
import com.kkc.sheettracker.ui.specialty.rememberChecklistOverrides
import com.kkc.sheettracker.ui.specialty.rememberLoadedChecklist

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AssemblyJobDetailScreen(
    jobFolderName: String,
    assemblyStateStore: AssemblyStateStore,
    specialtyStateStore: SpecialtyStateStore,
    jobRepository: JobRepository,
    onOpenJobPacketDocument: (JobPdfRef) -> Unit,
    onOpenSplitView: () -> Unit,
    onJumpToCabinet: (String) -> Unit,
    onBack: () -> Unit
) {
    val navBarDeco = LocalNavBarDecoration.current
    LaunchedEffect(Unit) {
        navBarDeco.searchDecoration = null
        navBarDeco.keepSearchDeco = false
    }

    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val checklist = rememberChecklistOverrides(jobFolderName)
    val completionOverrides = checklist.values
    val inFlightUpdates = checklist.inFlight
    var toggleErrorMessage by remember(jobFolderName) { mutableStateOf<String?>(null) }
    var showPrintDialog by remember { mutableStateOf(false) }
    var showDrawerFrontList by rememberSaveable(jobFolderName) { mutableStateOf(false) }
    val jobPacketActions = rememberJobPacketActions(jobRepository, jobFolderName, onOpenJobPacketDocument)

    // Same optimistic checkbox handling as SpecialtyJobDetailScreen (see ChecklistOverrides).
    val resolvedItems = rememberLoadedChecklist(
        specialtyStateStore = specialtyStateStore,
        jobFolderName = jobFolderName,
        overrides = checklist,
        filter = { isItemRelevantToMode(it, SpecialtySurfaceMode.ASSEMBLY) }
    ).items
    val completedItems = resolvedItems.count { resolved ->
        isChecklistItemComplete(resolved, completionOverrides)
    }
    val totalItems = resolvedItems.size

    AppContentScaffold(
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            KKCTopAppBar(
                title = {
                    Text(
                        jobFolderName,
                        style = MaterialTheme.typography.titleMedium
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = { showPrintDialog = true }) {
                        Icon(ActionPrintIcon, contentDescription = "Print")
                    }
                },
                windowInsets = androidx.compose.foundation.layout.WindowInsets.statusBars
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            state = listState,
            contentPadding = PaddingValues(start = 16.dp, top = 12.dp, end = 16.dp, bottom = appNavBottomPadding(112.dp)),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "summary") {
                Text(
                    text = if (totalItems == 0) {
                        "No specialty checklist items for this job."
                    } else {
                        "$completedItems / $totalItems checklist items complete"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            item(key = "actions") {
                KKCPillActionRow(
                    actions = listOf(
                        KKCPillAction("Split View", onOpenSplitView),
                        KKCPillAction("Drawer Front List", { showDrawerFrontList = true }),
                    ),
                    trailingActions = jobPacketActions,
                    fillWidth = true,
                    wrap = true
                )
            }

            if (resolvedItems.isEmpty()) {
                item(key = "empty") {
                    Text(
                        "No specialty checklist items found. Tap Split View to open the assembly viewer.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                items(
                    items = resolvedItems,
                    key = { resolved -> resolved.item.id }
                ) { resolved ->
                    val itemToggles = checklistTogglesForItem(resolved, completionOverrides)
                    SpecialtyChecklistRow(
                        resolved = resolved,
                        toggles = itemToggles,
                        inFlightUpdates = inFlightUpdates,
                        onJumpToCabinet = if (resolved.item.cabinetNumbers.isNotEmpty()) {
                            { onJumpToCabinet(resolved.item.cabinetNumbers.first()) }
                        } else null,
                        onCheckedChange = { toggle, next ->
                            checklist.toggle(
                                scope = coroutineScope,
                                key = toggle.controlId,
                                next = next,
                                write = {
                                    specialtyStateStore.setItemCompletionKey(
                                        jobFolderName = jobFolderName,
                                        itemId = resolved.item.id,
                                        completionKey = toggle.completionKey,
                                        completed = next
                                    )
                                },
                                onSaved = { toggleErrorMessage = null },
                                onError = {
                                    val message = "Failed to update checklist item. Please retry."
                                    toggleErrorMessage = message
                                    snackbarHostState.showSnackbar(message)
                                }
                            )
                        }
                    )
                }
            }

            if (!toggleErrorMessage.isNullOrBlank()) {
                item(key = "error") {
                    Text(
                        text = toggleErrorMessage.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
    if (showPrintDialog) {
        PrintDocumentsModal(
            jobFolderName = jobFolderName,
            jobRepository = jobRepository,
            onDismissRequest = { showPrintDialog = false }
        )
    }
    if (showDrawerFrontList) {
        DrawerFrontListDialog(
            jobFolderName = jobFolderName,
            jobRepository = jobRepository,
            onDismiss = { showDrawerFrontList = false },
        )
    }
}
