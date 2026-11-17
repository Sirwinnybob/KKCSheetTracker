package com.kkc.sheettracker.ui.dashboard

import androidx.compose.ui.graphics.vector.ImageVector

enum class DashboardAccent {
    NEUTRAL,
    INFO,
    SUCCESS,
    WARNING,
    DANGER
}

data class DashboardStatModel(
    val label: String,
    val value: String,
    val supportingText: String? = null,
    val accent: DashboardAccent = DashboardAccent.NEUTRAL,
    val action: DashboardStatAction? = null,
    val icon: ImageVector? = null
)

enum class DashboardStatAction {
    BAD_PARTS,
    SKIPPED
}

sealed interface DashboardItemModel {
    val id: String
    val title: String
    val subtitle: String
    val supportingText: String?
    val accent: DashboardAccent
}

data class DashboardProgressItemModel(
    override val id: String,
    override val title: String,
    override val subtitle: String,
    override val supportingText: String? = null,
    val progressLabel: String? = null,
    val progressFraction: Float? = null,
    override val accent: DashboardAccent = DashboardAccent.NEUTRAL
): DashboardItemModel

data class DashboardInventoryItemModel(
    override val id: String,
    override val title: String,
    override val subtitle: String,
    override val supportingText: String? = null,
    val badge: String? = null,
    override val accent: DashboardAccent = DashboardAccent.NEUTRAL,
    val sku: String? = null,
    val quantity: String? = null,
    val notes: String? = null
): DashboardItemModel

/** One CNC job that still has open sheets, for the dashboard's "Jobs in progress" list. */
data class DashboardJobProgressRow(
    val folderName: String,
    val jobNumber: String,
    val jobName: String,
    val lineupPosition: Int?,
    val complete: Int,
    val total: Int
) {
    val left: Int get() = (total - complete).coerceAtLeast(0)
    val fraction: Float get() = if (total <= 0) 0f else (complete.toFloat() / total).coerceIn(0f, 1f)
}

data class SpecialtySummary(
    val jobCount: Int = 0,
    val completedItems: Int = 0,
    val totalItems: Int = 0
)

sealed interface DashboardWidgetModel {
    val key: String

    data class Hero(
        override val key: String,
        val title: String,
        val primaryValue: String,
        val secondaryValue: String? = null,
        val tertiaryValue: String? = null,
        val progressFraction: Float? = null,
        val accent: DashboardAccent = DashboardAccent.INFO
    ) : DashboardWidgetModel

    /**
     * Overall progress and the headline counts in one band (replaces Hero + StatsRow, which showed
     * the same numbers twice). [qualityClearLabel] is the one-line "no alerts" chip; when there are
     * quality alerts it is null and the builder emits an [AlertBlock] card instead.
     */
    data class SummaryBand(
        override val key: String,
        val title: String,
        val primaryValue: String,
        val percentLabel: String,
        val progressFraction: Float,
        val chips: List<DashboardStatModel>,
        val qualityClearLabel: String? = null,
        val accent: DashboardAccent = DashboardAccent.INFO
    ) : DashboardWidgetModel

    data class StatsRow(
        override val key: String,
        val stats: List<DashboardStatModel>
    ) : DashboardWidgetModel

    data class AlertBlock(
        override val key: String,
        val title: String,
        val message: String,
        val supportingText: String? = null,
        val accent: DashboardAccent = DashboardAccent.NEUTRAL,
        val icon: ImageVector? = null
    ) : DashboardWidgetModel

    data class RecentItemsBlock(
        override val key: String,
        val title: String,
        val items: List<DashboardProgressItemModel>,
        val emptyMessage: String = "Nothing is in progress right now.",
        val icon: ImageVector? = null
    ) : DashboardWidgetModel

    data class JobsBlock(
        override val key: String,
        val title: String,
        val items: List<DashboardProgressItemModel>,
        val summary: String? = null,
        val emptyMessage: String = "No jobs are available yet.",
        val icon: ImageVector? = null
    ) : DashboardWidgetModel

    data class InventoryBlock(
        override val key: String,
        val title: String,
        val subtitle: String? = null,
        val items: List<DashboardInventoryItemModel>,
        val summary: String? = null,
        val emptyMessage: String = "No inventory items are available.",
        val onHeaderAction: (() -> Unit)? = null
    ) : DashboardWidgetModel
}
