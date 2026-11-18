package com.kkc.sheettracker.ui.supply

import com.kkc.sheettracker.data.ToOrderGroup
import com.kkc.sheettracker.data.models.SUPPLY_STATUS_PRIORITY
import com.kkc.sheettracker.data.models.SpecialtyResolvedItem
import com.kkc.sheettracker.data.models.SupplyCategory
import com.kkc.sheettracker.data.models.SupplyItem

/** Statuses the Overview lists as "needs attention": act now, not already ordered/in progress. */
internal val OVERVIEW_ATTENTION_STATUSES = setOf("OUT", "ASAP", "MALFUNCTIONING", "NEED", "LOW")

/** Items that need someone to act, most urgent first (same order as the status priority). */
internal fun supplyOverviewAttention(items: List<SupplyItem>): List<SupplyItem> = items
    .filter { it.status.uppercase() in OVERVIEW_ATTENTION_STATUSES }
    .sortedWith(compareBy({ SUPPLY_STATUS_PRIORITY[it.status.uppercase()] ?: 99 }, { it.name.lowercase() }))

/** Open (not yet checked off) To Order items across jobs, keeping job order. */
internal fun supplyOverviewToOrder(groups: List<ToOrderGroup>): List<Pair<ToOrderGroup, SpecialtyResolvedItem>> =
    groups.flatMap { group -> group.items.filterNot { it.isComplete }.map { group to it } }

sealed interface SupplyTabType {
    object Updates : SupplyTabType
    object NeedsAttention : SupplyTabType
    object ToOrder : SupplyTabType
    data class CategoryTab(val category: SupplyCategory) : SupplyTabType
}

data class SupplyTabItem(
    val id: String,
    val type: SupplyTabType,
    val name: String
)

fun buildSupplyTabsList(
    categories: List<SupplyCategory>,
    savedTabOrder: List<String>
): List<SupplyTabItem> {
    val availableTabs = mutableListOf<SupplyTabItem>()
    // Id stays "updates" so saved tab orders keep working; the tab is now the Overview
    // (needs attention + to order + updates), so Supply never opens on an empty page.
    availableTabs.add(SupplyTabItem("updates", SupplyTabType.Updates, "Overview"))
    availableTabs.add(SupplyTabItem("needs_attention", SupplyTabType.NeedsAttention, "Needs Attention"))
    availableTabs.add(SupplyTabItem("to_order", SupplyTabType.ToOrder, "To Order"))
    categories.forEach { category ->
        availableTabs.add(SupplyTabItem(category.id, SupplyTabType.CategoryTab(category), category.name))
    }

    if (savedTabOrder.isEmpty()) {
        return availableTabs
    }

    val sortedList = mutableListOf<SupplyTabItem>()
    // First, place tabs that are found in the saved order
    savedTabOrder.forEach { tabId ->
        val found = availableTabs.find { it.id == tabId }
        if (found != null) {
            sortedList.add(found)
            availableTabs.remove(found)
        }
    }
    // Then, append any remaining available tabs (e.g. newly added categories or admin tabs)
    sortedList.addAll(availableTabs)
    return sortedList
}
