package com.kkc.sheettracker.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.google.gson.JsonParser
import com.kkc.sheettracker.data.EmployeeDirectory
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

internal const val OREGON_RAIN_THEME_ID = "oregon-rain"
internal const val SILENT_NIGHT_THEME_ID = "silent-night"

/**
 * Themes bought in the Hours Tracker Shop, by theme id, with the shop item that unlocks each. A
 * locked theme still shows in Look and feel (greyed, with a padlock) but can't be picked, and a
 * saved tablet choice or a fleet default naming it falls back until the employee owns it.
 */
internal val SHOP_THEME_ITEMS: Map<String, String> = linkedMapOf(
    OREGON_RAIN_THEME_ID to "accent_oregonrain",
    SILENT_NIGHT_THEME_ID to "accent_silentnight"
)

/**
 * Shop themes whose frosted cards skip Haze's noise layer and the inner card shadow (both show
 * as an inset inside the glass tiles on the SM-X800).
 */
internal val CLEAN_GLASS_THEME_IDS: Set<String> = SHOP_THEME_ITEMS.keys

private const val PURCHASE_REFRESH_MS = 15_000L

/**
 * The shop themes [employeeName] owns. Hours Tracker owns the inventory; the roster from this same
 * sync root resolves the PIN. Empty when the employee or their profile can't be read.
 */
internal fun ownedShopThemes(baseDir: File, employeeName: String): Set<String> {
    val name = employeeName.trim()
    if (name.isEmpty()) return emptySet()
    val employee = EmployeeDirectory.loadFromDisk(baseDir)
        ?.singleOrNull { it.name.equals(name, ignoreCase = true) || it.pin == name }
        ?: return emptySet()
    val timeCards = File(baseDir, ".time_cards")
    return runCatching {
        val profile = File(File(timeCards, employee.pin), "profile.json").canonicalFile
        if (profile.parentFile?.parentFile != timeCards.canonicalFile || profile.parentFile?.name != employee.pin) {
            return emptySet()
        }
        val inventory = JsonParser.parseString(profile.readText()).asJsonObject.getAsJsonArray("inventory")
        val items = inventory
            ?.filter { it.isJsonPrimitive && it.asJsonPrimitive.isString }
            ?.map { it.asString }
            ?.toSet()
            .orEmpty()
        SHOP_THEME_ITEMS.filterValues { it in items }.keys
    }.getOrDefault(emptySet())
}

/** Recheck after returning from Hours Tracker and while waiting for a profile to sync. */
@Composable
internal fun rememberShopThemePurchases(
    lifecycle: Lifecycle,
    basePath: String,
    employeeName: String,
    reload: Int = 0
): Set<String> {
    val owned = remember(basePath, employeeName) { mutableStateOf(emptySet<String>()) }
    LaunchedEffect(lifecycle, basePath, employeeName, reload) {
        if (employeeName.isBlank()) return@LaunchedEffect
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                owned.value = withContext(Dispatchers.IO) { ownedShopThemes(File(basePath), employeeName) }
                delay(PURCHASE_REFRESH_MS)
            }
        }
    }
    return owned.value
}

/** Keep locked options visible while gating both saved tablet choices and fleet defaults. */
internal fun KKCThemeCatalog.withShopThemeAccess(owned: Set<String>): KKCThemeCatalog {
    val locked = SHOP_THEME_ITEMS.keys - owned
    if (locked.isEmpty()) return this
    val fallback = if (activeTheme.id in locked) {
        themes.firstOrNull { it.id == syncedDefaultThemeId && it.id !in locked }
            ?: KKCThemeRepository.builtInCatalog().activeTheme
    } else {
        activeTheme
    }
    return copy(activeTheme = fallback, lockedThemeIds = locked)
}

/** The line under the theme swatches naming the locked shop themes, or null when none show. */
internal fun shopUnlockHint(lockedNames: List<String>): String? = when (lockedNames.size) {
    0 -> null
    1 -> "Buy ${lockedNames[0]} in the Hours Tracker Shop to unlock it here."
    else -> "Buy ${lockedNames.dropLast(1).joinToString(", ")} and ${lockedNames.last()} " +
        "in the Hours Tracker Shop to unlock them here."
}
