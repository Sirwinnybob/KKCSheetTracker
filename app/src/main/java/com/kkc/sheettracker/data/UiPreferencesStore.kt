package com.kkc.sheettracker.data

import android.content.Context
import android.content.SharedPreferences
import com.kkc.sheettracker.data.models.SupplyCategory

private const val SPOILBOARD_ALARM_MUTED = "spoilboard_alarm_muted"

/**
 * Persists lightweight UI preferences (e.g. board vs list view per screen)
 * using the same "kkc_tracker" SharedPreferences file as the rest of the app.
 */
class UiPreferencesStore(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences("kkc_tracker", Context.MODE_PRIVATE)

    fun isSpoilboardAlarmMuted(): Boolean =
        prefs.getBoolean(SPOILBOARD_ALARM_MUTED, false)

    fun setSpoilboardAlarmMuted(muted: Boolean) =
        prefs.edit().putBoolean(SPOILBOARD_ALARM_MUTED, muted).apply()

    fun observeSpoilboardAlarmMuted(onChange: (Boolean) -> Unit): () -> Unit {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == SPOILBOARD_ALARM_MUTED) onChange(isSpoilboardAlarmMuted())
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        return { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }

    fun getBoardView(screen: String): Boolean =
        prefs.getBoolean("board_view_$screen", false)

    fun setBoardView(screen: String, value: Boolean) =
        prefs.edit().putBoolean("board_view_$screen", value).apply()

    /** When board view is on, show delivery-sheet thumbnails instead of job cards. */
    fun getBoardThumbnails(screen: String): Boolean =
        prefs.getBoolean("board_thumbnails_$screen", false)

    fun setBoardThumbnails(screen: String, value: Boolean) =
        prefs.edit().putBoolean("board_thumbnails_$screen", value).apply()

    /**
     * Experimental kanban layout for specialty job screens. One choice for every job on this
     * tablet (not per job); may move to Settings if the layout is kept.
     */
    fun getSpecialtyKanbanLayout(): Boolean =
        prefs.getBoolean("specialty_kanban_layout", false)

    fun setSpecialtyKanbanLayout(enabled: Boolean) =
        prefs.edit().putBoolean("specialty_kanban_layout", enabled).apply()

    /**
     * Calls [onChange] with the new value whenever the specialty kanban layout setting changes, so
     * every open specialty screen (e.g. one kept on another tab's back stack) follows a toggle.
     * Returns the function that stops observing.
     */
    fun observeSpecialtyKanbanLayout(onChange: (Boolean) -> Unit): () -> Unit {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { changed, key ->
            if (key == "specialty_kanban_layout") onChange(changed.getBoolean(key, false))
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        return { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }

    /**
     * Admin mode is a simple, non-security hide/show gate unlocked by a plain-text
     * password in Settings. When on, extra UI (the supply "To Order" tab and job-lineup
     * editing) becomes visible. This is intentionally not real authentication.
     */
    fun getAdminMode(): Boolean =
        prefs.getBoolean("admin_mode", false)

    fun setAdminMode(enabled: Boolean) =
        prefs.edit().putBoolean("admin_mode", enabled).apply()

    fun getSupplyTabOrder(): List<String> {
        val raw = prefs.getString("supply_tab_order", "") ?: ""
        if (raw.isBlank()) return emptyList()
        return raw.split(",")
    }

    fun setSupplyTabOrder(order: List<String>) {
        prefs.edit().putString("supply_tab_order", order.joinToString(",")).apply()
    }

    /**
     * Last-known supply categories. They rarely change, so the Supply screen paints its full tab
     * bar from this on open and refreshes it after the real load; items then stream in.
     */
    fun getSupplyCategoriesCache(): List<SupplyCategory> {
        val raw = prefs.getString("supply_categories_cache", null) ?: return emptyList()
        return runCatching {
            val array = org.json.JSONArray(raw)
            List(array.length()) { index ->
                val obj = array.getJSONObject(index)
                SupplyCategory(
                    id = obj.getString("id"),
                    name = obj.getString("name"),
                    position = obj.optInt("position", index)
                )
            }
        }.getOrDefault(emptyList())
    }

    fun setSupplyCategoriesCache(categories: List<SupplyCategory>) {
        val array = org.json.JSONArray()
        categories.forEach { category ->
            array.put(
                org.json.JSONObject()
                    .put("id", category.id)
                    .put("name", category.name)
                    .put("position", category.position)
            )
        }
        prefs.edit().putString("supply_categories_cache", array.toString()).apply()
    }

    fun isSafetySubscriber(): Boolean =
        prefs.getBoolean("safety_subscriber", false)

    fun setSafetySubscriber(subscribed: Boolean) =
        prefs.edit().putBoolean("safety_subscriber", subscribed).apply()

    fun getSafetyAuthorName(): String =
        prefs.getString("safety_author_name", "") ?: ""

    fun setSafetyAuthorName(name: String) =
        prefs.edit().putString("safety_author_name", name.trim()).apply()

    /**
     * Low-end device mode master toggle. When enabled, granular toggles below
     * are consulted to selectively disable expensive UI effects. Stored per-device
     * (no Syncthing sync).
     */
    fun getLowEndMode(): Boolean =
        prefs.getBoolean("low_end_mode", false)

    fun setLowEndMode(enabled: Boolean) =
        prefs.edit().putBoolean("low_end_mode", enabled).apply()

    /**
     * Granular UI effect toggles. Default true so effects are on unless
     * low_end_mode is enabled and user explicitly disables them.
     */
    fun getAnimationsEnabled(): Boolean =
        prefs.getBoolean("low_end_animations_enabled", true)

    fun setAnimationsEnabled(enabled: Boolean) =
        prefs.edit().putBoolean("low_end_animations_enabled", enabled).apply()

    fun getShadowsEnabled(): Boolean =
        prefs.getBoolean("low_end_shadows_enabled", true)

    fun setShadowsEnabled(enabled: Boolean) =
        prefs.edit().putBoolean("low_end_shadows_enabled", enabled).apply()

    fun getBlurEnabled(): Boolean =
        prefs.getBoolean("low_end_blur_enabled", true)

    fun setBlurEnabled(enabled: Boolean) =
        prefs.edit().putBoolean("low_end_blur_enabled", enabled).apply()

    fun getLazyLoadingEnabled(): Boolean =
        prefs.getBoolean("low_end_lazy_loading_enabled", true)

    fun setLazyLoadingEnabled(enabled: Boolean) =
        prefs.edit().putBoolean("low_end_lazy_loading_enabled", enabled).apply()

    /**
     * Independent style preference (not tied to Low-end device mode) for the PDF scrollbar's
     * drag preview: shows only the current entry's text label instead of decoded page
     * thumbnails. Always forced on in split view regardless of this value — see
     * PdfLabelScrollbar's isSplitPaneActive handling.
     */
    fun getScrollPreviewLabelOnly(): Boolean =
        prefs.getBoolean("scroll_preview_label_only", false)

    fun setScrollPreviewLabelOnly(enabled: Boolean) =
        prefs.edit().putBoolean("scroll_preview_label_only", enabled).apply()

    /**
     * Theme animations (snow, string lights, sparkles) for themes that define them. Independent of
     * Low-end device mode, which turns them off on its own when it disables animations.
     */
    fun getThemeEffectsEnabled(): Boolean =
        prefs.getBoolean(AppStateFeatureFlags.KEY_THEME_EFFECTS_ENABLED, true)

    fun setThemeEffectsEnabled(enabled: Boolean) =
        prefs.edit().putBoolean(AppStateFeatureFlags.KEY_THEME_EFFECTS_ENABLED, enabled).apply()

    fun getOpenCncCodeByDefault(): Boolean =
        prefs.getBoolean("open_cnc_code_by_default", false)

    fun setOpenCncCodeByDefault(enabled: Boolean) =
        prefs.edit().putBoolean("open_cnc_code_by_default", enabled).apply()
}
