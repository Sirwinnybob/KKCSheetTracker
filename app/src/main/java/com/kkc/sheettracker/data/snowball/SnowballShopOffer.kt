package com.kkc.sheettracker.data.snowball

import com.google.gson.JsonParser

/** Current Snowball shop listing. Both first throws and returns use the same price and availability. */
data class SnowballShopOffer(val price: Int) {
    fun canAfford(coins: Int): Boolean = price == 0 || coins >= price

    companion object {
        const val CATALOG_FILE = "shop_catalog.json"

        /** Reads either supported catalog format. Missing, disabled, sold-out or invalid listings disable throws. */
        fun fromCatalog(json: String?): SnowballShopOffer? = runCatching {
            val root = JsonParser.parseString(json ?: return null)
            val items = when {
                root.isJsonArray -> root.asJsonArray
                root.isJsonObject -> root.asJsonObject.getAsJsonArray("items")
                else -> null
            } ?: return null
            val matches = items.filter {
                it.isJsonObject && it.asJsonObject.get("id")?.let { id ->
                    id.isJsonPrimitive && id.asJsonPrimitive.isString && id.asString == SnowballRules.ITEM_ID
                } == true
            }
            val item = matches.singleOrNull()?.asJsonObject ?: return null
            item.get("inShop")?.let {
                if (!it.isJsonPrimitive || !it.asJsonPrimitive.isBoolean || !it.asBoolean) return null
            }
            val rawPrice = item.get("price") ?: return null
            if (!rawPrice.isJsonPrimitive || !rawPrice.asJsonPrimitive.isNumber) return null
            val price = rawPrice.asBigDecimal.intValueExact()
            if (price < 0) return null
            item.get("quantity")?.takeUnless { it.isJsonNull }?.let {
                if (!it.isJsonPrimitive || !it.asJsonPrimitive.isNumber || it.asBigDecimal.intValueExact() <= 0) return null
            }
            SnowballShopOffer(price)
        }.getOrNull()
    }
}
