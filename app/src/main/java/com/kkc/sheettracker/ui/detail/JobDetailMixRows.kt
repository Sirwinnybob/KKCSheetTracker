package com.kkc.sheettracker.ui.detail

import com.kkc.sheettracker.data.cnc.CncMachine
import com.kkc.sheettracker.data.cnc.CncMachines
import com.kkc.sheettracker.data.mixfiles.*
import com.kkc.sheettracker.data.mixservice.ViewerMixSelection
import com.kkc.sheettracker.data.models.Material
import com.kkc.sheettracker.data.models.SheetStatus

internal data class JobDetailMaterialEntry(
    val material: Material,
    val mixSelection: ViewerMixSelection?,
    val location: JobDetailMaterialLocation,
)

/** [machine] supplies a mix context only when supported by a live or cached catalog. */
internal data class JobDetailMaterialLocation(
    val label: String?,
    val machine: CncMachine? = null,
    val folderMissing: Boolean = false,
)

data class JobDetailMixRow(val title: String, val selection: ViewerMixSelection?, val interrupted: Boolean,
    val unmatched: Int, val error: Boolean, val needsRefresh: Boolean)

/**
 * Rows for one machine's catalog. The default remaining-MIX frontend never offers an FRZ:
 * FRZ-only groups are hidden and a MIX/FRZ pair is presented by its MIX.
 */
internal fun jobDetailMixRows(material: Material, catalog: MixFilesCatalog?, frzSupported: Boolean = false,
    statusOf: (Int) -> SheetStatus): List<JobDetailMixRow> {
    val groups = catalog?.let(::groupMixFiles).orEmpty().filter { it.mix != null || (frzSupported && it.frz != null) }
    return groups.map { group ->
        val file = if (frzSupported) group.primary else group.mix!!
        val interrupted = frzSupported && group.isInterrupted
        val items = matchEntries(file.entries, sheetPages(material.metadata?.pages.orEmpty()))
        JobDetailMixRow("${group.title} - ${material.materialName}", ViewerMixSelection(group.title, file.file),
            interrupted, items.count { it is MixItem.Unmatched }, if (frzSupported) group.errorFile != null else file.error != null,
            file.entries.any { it.headerDrift } || items.filterIsInstance<MixItem.Sheet>().any {
                interrupted && it.remaining != null && (isLockedStatus(statusOf(it.page.pageNumber)) != (it.remaining == 0))
            })
    }.ifEmpty { listOf(JobDetailMixRow(material.materialName, null, false, 0, false, false)) }
}

/**
 * Show live and saved locations separately. If the reachable CNC reports the folder missing,
 * name the offline CNC as an unverified location and keep the natural sheet order.
 */
internal fun jobDetailMaterialLocations(
    enabled: Boolean,
    statesByMachine: Map<String, CatalogState?>,
    warningsReady: Boolean,
    machines: List<CncMachine> = CncMachines.mixMachines,
): List<JobDetailMaterialLocation> {
    if (!enabled) return listOf(JobDetailMaterialLocation(label = null))
    val offline = machines.filter { (statesByMachine[it.id] as? CatalogState.Offline)?.connectionFailed == true }
    val bothOffline = offline.size == machines.size && offline.size > 1
    val holders = machines.filter { machine ->
        when (val state = statesByMachine[machine.id]) {
            is CatalogState.Outdated -> state.cached != null // An unsupported endpoint alone gives no location.
            else -> catalogHoldsMaterial(state)
        }
    }
    if (holders.isNotEmpty()) {
        return holders.map { machine ->
            val name = machine.displayName
            val label = when {
                bothOffline -> "Both CNCs offline · Last known: $name"
                statesByMachine[machine.id] is CatalogState.Live -> name
                machine in offline -> "$name offline · Last known"
                else -> "$name · Unverified"
            }
            JobDetailMaterialLocation(label, machine)
        }
    }

    val unavailable = offline.singleOrNull()
    val folderMissing = machines.isNotEmpty() && machines.all { statesByMachine[it.id] == CatalogState.NoFolder }
    val label = when {
        bothOffline -> "Both CNCs offline"
        unavailable != null && machines.size > 1 && machines.all {
            it == unavailable || statesByMachine[it.id] == CatalogState.NoFolder
        } -> "${unavailable.displayName} offline · Unverified"
        folderMissing -> "No CNC folder"
        warningsReady -> "Location unverified"
        else -> "Verifying"
    }
    return listOf(JobDetailMaterialLocation(label, folderMissing = folderMissing))
}
