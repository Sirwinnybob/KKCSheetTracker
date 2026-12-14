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
private const val OREGON_RAIN_SHOP_ITEM = "accent_oregonrain"
private const val PURCHASE_REFRESH_MS = 15_000L

/** Hours Tracker owns the inventory. Use the roster from this same sync root to resolve the PIN. */
internal fun ownsOregonRain(baseDir: File, employeeName: String): Boolean {
    val name = employeeName.trim()
    if (name.isEmpty()) return false
    val employee = EmployeeDirectory.loadFromDisk(baseDir)
        ?.singleOrNull { it.name.equals(name, ignoreCase = true) || it.pin == name }
        ?: return false
    val timeCards = File(baseDir, ".time_cards")
    return runCatching {
        val profile = File(File(timeCards, employee.pin), "profile.json").canonicalFile
        if (profile.parentFile?.parentFile != timeCards.canonicalFile || profile.parentFile?.name != employee.pin) {
            return false
        }
        val inventory = JsonParser.parseString(profile.readText()).asJsonObject.getAsJsonArray("inventory")
        inventory?.any { it.isJsonPrimitive && it.asJsonPrimitive.isString && it.asString == OREGON_RAIN_SHOP_ITEM } == true
    }.getOrDefault(false)
}

/** Recheck after returning from Hours Tracker and while waiting for a profile to sync. */
@Composable
internal fun rememberOregonRainPurchase(
    lifecycle: Lifecycle,
    basePath: String,
    employeeName: String,
    reload: Int = 0
): Boolean {
    val purchased = remember(basePath, employeeName) { mutableStateOf(false) }
    LaunchedEffect(lifecycle, basePath, employeeName, reload) {
        if (employeeName.isBlank()) return@LaunchedEffect
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                purchased.value = withContext(Dispatchers.IO) { ownsOregonRain(File(basePath), employeeName) }
                delay(PURCHASE_REFRESH_MS)
            }
        }
    }
    return purchased.value
}

/** Keep the locked option visible while gating both saved tablet choices and fleet defaults. */
internal fun KKCThemeCatalog.withOregonRainAccess(purchased: Boolean): KKCThemeCatalog {
    if (purchased) return this
    val fallback = if (activeTheme.id == OREGON_RAIN_THEME_ID) {
        themes.firstOrNull { it.id == syncedDefaultThemeId && it.id != OREGON_RAIN_THEME_ID }
            ?: KKCThemeRepository.builtInCatalog().activeTheme
    } else {
        activeTheme
    }
    return copy(activeTheme = fallback, lockedThemeIds = setOf(OREGON_RAIN_THEME_ID))
}
