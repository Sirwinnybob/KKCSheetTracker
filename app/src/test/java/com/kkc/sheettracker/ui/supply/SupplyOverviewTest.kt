package com.kkc.sheettracker.ui.supply

import com.kkc.sheettracker.data.ToOrderGroup
import com.kkc.sheettracker.data.models.SpecialtyItem
import com.kkc.sheettracker.data.models.SpecialtyResolvedItem
import com.kkc.sheettracker.data.models.SupplyItem
import org.junit.Assert.assertEquals
import org.junit.Test

class SupplyOverviewTest {

    private fun item(name: String, status: String) = SupplyItem(
        id = name, categoryId = "c", name = name, status = status, statusBy = "", statusAt = "",
        notes = null, fields = emptyMap(), customFields = emptyMap(), attachmentIds = emptyList(),
        createdAt = "", updatedAt = ""
    )

    @Test
    fun `overview lists only items someone must act on, most urgent first`() {
        val items = listOf(
            item("Glue", "LOW"),
            item("Screws", "IN STOCK"),
            item("Hinges", "OUT"),
            item("Saw blade", "ORDERED"),
            item("Edge band", "NEED"),
        )
        assertEquals(listOf("Hinges", "Edge band", "Glue"), supplyOverviewAttention(items).map { it.name })
    }

    @Test
    fun `overview to order skips checked off items and keeps job order`() {
        fun resolved(name: String, done: Boolean) = SpecialtyResolvedItem(item = SpecialtyItem(id = name, name = name), isComplete = done)
        val groups = listOf(
            ToOrderGroup("696", "696", "Wiechert", listOf(resolved("Pulls", false), resolved("Hinges", true))),
            ToOrderGroup("679", "679", "Nayadley", listOf(resolved("Lazy Susan", false)))
        )
        assertEquals(listOf("Pulls", "Lazy Susan"), supplyOverviewToOrder(groups).map { it.second.item.name })
    }

    @Test
    fun `first tab is the overview but keeps its saved id`() {
        val first = buildSupplyTabsList(emptyList(), emptyList()).first()
        assertEquals("updates", first.id)
        assertEquals("Overview", first.name)
    }
}
