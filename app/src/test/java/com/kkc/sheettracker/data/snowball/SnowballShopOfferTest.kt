package com.kkc.sheettracker.data.snowball

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SnowballShopOfferTest {
    @Test fun theSameListingSetsFreeAndPaidThrowsAndReturns() {
        val free = SnowballShopOffer.fromCatalog("""{"items":[{"id":"consumable_snowball","price":0,"inShop":true}]}""")!!
        assertEquals(0, free.price)
        assertTrue(free.canAfford(0))
        val paid = SnowballShopOffer.fromCatalog("""[{"id":"consumable_snowball","price":7}]""")!!
        assertEquals(7, paid.price)
        assertFalse(paid.canAfford(6))
        assertTrue(paid.canAfford(7))
    }

    @Test fun hiddenDeletedSoldOutOrUnreadableListingsDisableThrows() {
        val disabled = listOf(
            null, "", "not json", "{}", "[]", """{"items":[]}""",
            """[{"id":"another_item","price":0}]""",
            """[{"id":"consumable_snowball","price":0,"inShop":false}]""",
            """[{"id":"consumable_snowball","price":0,"quantity":0}]""",
            """[{"id":"consumable_snowball","price":0,"quantity":-1}]""",
            """[{"id":"consumable_snowball","price":0},{"id":"consumable_snowball","price":0}]"""
        )
        disabled.forEach { assertNull("Expected unavailable: $it", SnowballShopOffer.fromCatalog(it)) }
        assertEquals(3, SnowballShopOffer.fromCatalog("""[{"id":"consumable_snowball","price":3,"quantity":1}]""")!!.price)
    }

    @Test fun invalidPricesAndAvailabilityNeverBecomeFreeThrows() {
        val invalidFields = listOf(
            "", ""","price":-1""", ""","price":1.5""", ""","price":2147483648""",
            ""","price":"0"""", ""","price":null""", ""","price":true""",
            ""","price":0,"inShop":"true"""", ""","price":0,"inShop":null""",
            ""","price":0,"quantity":1.5"""
        )
        invalidFields.forEach { fields ->
            val json = """[{"id":"consumable_snowball"$fields}]"""
            assertNull("Expected unavailable: $json", SnowballShopOffer.fromCatalog(json))
        }
    }
}
