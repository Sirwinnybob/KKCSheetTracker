package com.kkc.sheettracker.ui.theme

import android.content.SharedPreferences
import androidx.compose.ui.graphics.Color
import com.google.gson.Gson
import com.google.gson.JsonObject
import java.io.File

interface KKCThemePreferenceStore {
    var followSyncedDefault: Boolean
    var overrideThemeId: String?
}

class SharedPreferencesKKCThemePreferenceStore(
    private val prefs: SharedPreferences
) : KKCThemePreferenceStore {
    override var followSyncedDefault: Boolean
        get() = prefs.getBoolean(KEY_FOLLOW_SYNCED_DEFAULT, true)
        set(value) {
            prefs.edit().putBoolean(KEY_FOLLOW_SYNCED_DEFAULT, value).apply()
        }

    override var overrideThemeId: String?
        get() = prefs.getString(KEY_OVERRIDE_THEME_ID, null)
        set(value) {
            prefs.edit().apply {
                if (value.isNullOrBlank()) remove(KEY_OVERRIDE_THEME_ID)
                else putString(KEY_OVERRIDE_THEME_ID, value)
            }.apply()
        }

    companion object {
        const val KEY_FOLLOW_SYNCED_DEFAULT = "theme_follow_synced_default"
        const val KEY_OVERRIDE_THEME_ID = "theme_override_id"
    }
}

data class KKCThemeDefinition(
    val id: String,
    val name: String,
    val version: Int,
    val category: String = "custom",
    val tokens: KKCThemeTokens
)

data class KKCThemeCatalog(
    val themes: List<KKCThemeDefinition>,
    val activeTheme: KKCThemeDefinition,
    val syncedDefaultThemeId: String?,
    val invalidThemes: List<KKCInvalidTheme>,
    val loadMessages: List<String>,
    val followSyncedDefault: Boolean,
    val overrideThemeId: String?,
    val lockedThemeIds: Set<String> = emptySet()
)

data class KKCInvalidTheme(
    val filename: String,
    val message: String
)

class KKCThemeRepository(
    private val baseDir: File,
    private val preferences: KKCThemePreferenceStore
) {
    private val gson = Gson()

    fun loadCatalog(): KKCThemeCatalog {
        val builtIn = builtInThemeDefinition()
        val themeDir = File(baseDir, THEME_DIR)
        val invalidThemes = mutableListOf<KKCInvalidTheme>()
        val loadMessages = mutableListOf<String>()
        val syncedThemes = themeDir
            .listFiles { file -> file.isFile && file.extension.equals("json", ignoreCase = true) && file.name != ACTIVE_THEME_FILE }
            ?.sortedBy { it.name.lowercase() }
            ?.mapNotNull { file ->
                parseThemeFile(file, loadMessages).fold(
                    onSuccess = { it },
                    onFailure = { error ->
                        invalidThemes += KKCInvalidTheme(file.name, error.message ?: "Invalid theme")
                        null
                    }
                )
            }
            .orEmpty()

        val themes = listOf(builtIn) + syncedThemes.distinctBy { it.id }
        val syncedDefaultThemeId = readSyncedDefault(themeDir)
        val localThemeId = preferences.overrideThemeId.takeUnless { it.isNullOrBlank() }
        val candidateId = localThemeId ?: syncedDefaultThemeId ?: BUILT_IN_THEME_ID
        val activeTheme = themes.firstOrNull { it.id == candidateId } ?: builtIn
        val messages = buildList {
            addAll(loadMessages)
            if (!syncedDefaultThemeId.isNullOrBlank() && activeTheme.id != syncedDefaultThemeId && localThemeId == null) {
                add("Synced theme '$syncedDefaultThemeId' was not found or is invalid. Using ${builtIn.name}.")
            }
            if (!localThemeId.isNullOrBlank() && activeTheme.id != localThemeId) {
                add("Tablet theme '$localThemeId' was not found or is invalid. Using ${activeTheme.name}.")
            }
        }
        return KKCThemeCatalog(
            themes = themes,
            activeTheme = activeTheme,
            syncedDefaultThemeId = syncedDefaultThemeId,
            invalidThemes = invalidThemes,
            loadMessages = messages,
            followSyncedDefault = preferences.followSyncedDefault,
            overrideThemeId = preferences.overrideThemeId
        )
    }

    fun setFollowSyncedDefault(value: Boolean) {
        preferences.followSyncedDefault = value
    }

    fun setOverrideThemeId(themeId: String?) {
        preferences.overrideThemeId = themeId?.takeUnless { it.isBlank() }
    }

    private fun parseThemeFile(file: File, loadMessages: MutableList<String>): Result<KKCThemeDefinition> {
        return runCatching {
            val root = gson.fromJson(file.readText(), JsonObject::class.java)
                ?: throw IllegalArgumentException("Theme file is empty")
            val id = string(root, "id")?.takeIf { it.isNotBlank() }
                ?: throw IllegalArgumentException("Missing id")
            val name = string(root, "name")?.takeIf { it.isNotBlank() } ?: id
            val version = int(root, "version") ?: 1
            val category = string(root, "category")?.trim()?.takeIf { it.isNotBlank() } ?: "custom"
            val boldMode = boolean(root, "boldMode") ?: false
            val light = palette(root, "light")
            val dark = palette(root, "dark")
            val statusObj = root.getAsJsonObject("status")
            // Each derived bg/border reads its own dedicated key first, then falls back to
            // the base status key, then to the built-in default. This lets a theme JSON set
            // distinct shades (e.g. a soft completeBg with a darker completeBorder) instead of
            // forcing all three to the single base color.
            val widthBand = colorArray(statusObj, "widthBand")
            val lightStatus = LightStatusColors.copy(
                complete = color(statusObj, "complete") ?: LightStatusColors.complete,
                completeBg = color(statusObj, "completeBg") ?: color(statusObj, "complete") ?: LightStatusColors.completeBg,
                completeBgRow = color(statusObj, "completeBgRow") ?: color(statusObj, "complete") ?: LightStatusColors.completeBgRow,
                completeBorder = color(statusObj, "completeBorder") ?: color(statusObj, "complete") ?: LightStatusColors.completeBorder,
                bad = color(statusObj, "bad") ?: LightStatusColors.bad,
                badBg = color(statusObj, "badBg") ?: color(statusObj, "bad") ?: LightStatusColors.badBg,
                skip = color(statusObj, "skip") ?: LightStatusColors.skip,
                skipBg = color(statusObj, "skipBg") ?: color(statusObj, "skip") ?: LightStatusColors.skipBg,
                skipBgRow = color(statusObj, "skipBgRow") ?: color(statusObj, "skip") ?: LightStatusColors.skipBgRow,
                skipBorder = color(statusObj, "skipBorder") ?: color(statusObj, "skip") ?: LightStatusColors.skipBorder,
                inProgress = color(statusObj, "inProgress") ?: LightStatusColors.inProgress,
                inProgressBorder = color(statusObj, "inProgressBorder") ?: color(statusObj, "inProgress") ?: LightStatusColors.inProgressBorder,
                notStarted = color(statusObj, "notStarted") ?: LightStatusColors.notStarted,
                remakeBg = color(statusObj, "remakeBg") ?: LightStatusColors.remakeBg,
                miscBg = color(statusObj, "miscBg") ?: LightStatusColors.miscBg,
                widthBandPalette = widthBand ?: LightStatusColors.widthBandPalette,
                progressGradientStart = color(statusObj, "progressGradientStart") ?: LightStatusColors.progressGradientStart,
                progressGradientEnd = color(statusObj, "progressGradientEnd") ?: LightStatusColors.progressGradientEnd
            )
            val darkStatus = DarkStatusColors.copy(
                complete = color(statusObj, "complete") ?: DarkStatusColors.complete,
                completeBg = color(statusObj, "completeBg") ?: color(statusObj, "complete") ?: DarkStatusColors.completeBg,
                completeBgRow = color(statusObj, "completeBgRow") ?: color(statusObj, "complete") ?: DarkStatusColors.completeBgRow,
                completeBorder = color(statusObj, "completeBorder") ?: color(statusObj, "complete") ?: DarkStatusColors.completeBorder,
                bad = color(statusObj, "bad") ?: DarkStatusColors.bad,
                badBg = color(statusObj, "badBg") ?: color(statusObj, "bad") ?: DarkStatusColors.badBg,
                skip = color(statusObj, "skip") ?: DarkStatusColors.skip,
                skipBg = color(statusObj, "skipBg") ?: color(statusObj, "skip") ?: DarkStatusColors.skipBg,
                skipBgRow = color(statusObj, "skipBgRow") ?: color(statusObj, "skip") ?: DarkStatusColors.skipBgRow,
                skipBorder = color(statusObj, "skipBorder") ?: color(statusObj, "skip") ?: DarkStatusColors.skipBorder,
                inProgress = color(statusObj, "inProgress") ?: DarkStatusColors.inProgress,
                inProgressBorder = color(statusObj, "inProgressBorder") ?: color(statusObj, "inProgress") ?: DarkStatusColors.inProgressBorder,
                notStarted = color(statusObj, "notStarted") ?: DarkStatusColors.notStarted,
                remakeBg = color(statusObj, "remakeBg") ?: DarkStatusColors.remakeBg,
                miscBg = color(statusObj, "miscBg") ?: DarkStatusColors.miscBg,
                widthBandPalette = widthBand ?: DarkStatusColors.widthBandPalette,
                progressGradientStart = color(statusObj, "progressGradientStart") ?: DarkStatusColors.progressGradientStart,
                progressGradientEnd = color(statusObj, "progressGradientEnd") ?: DarkStatusColors.progressGradientEnd
            )
            val surfaceObj = root.getAsJsonObject("surface")
            val headerObj = root.getAsJsonObject("header")
            val frostedObj = root.getAsJsonObject("frosted")
            val shapeObj = root.getAsJsonObject("shape")
            val effects = effectsTokens(obj(root, "effects"))
            KKCThemeDefinition(
                id = id,
                name = name,
                version = version,
                category = category,
                tokens = KKCThemeTokens(
                    id = id,
                    name = name,
                    light = light,
                    dark = dark,
                    lightStatus = lightStatus,
                    darkStatus = darkStatus,
                    surface = KKCThemeSurfaceTokens(
                        cardAlpha = float(surfaceObj, "cardAlpha") ?: BuiltInKKCThemeTokens.surface.cardAlpha,
                        headerTintAlpha = float(surfaceObj, "headerTintAlpha") ?: BuiltInKKCThemeTokens.surface.headerTintAlpha,
                        glass = glassTokens(obj(surfaceObj, "glass"), file.parentFile ?: themeDir(baseDir), loadMessages)
                    ),
                    header = headerTokens(headerObj, file.parentFile ?: themeDir(baseDir), loadMessages),
                    frosted = KKCThemeFrostedTokens(
                        backgroundAlpha = float(frostedObj, "backgroundAlpha") ?: BuiltInKKCThemeTokens.frosted.backgroundAlpha,
                        blurDp = float(frostedObj, "blurDp") ?: BuiltInKKCThemeTokens.frosted.blurDp
                    ),
                    shape = KKCThemeShapeTokens(
                        smallDp = float(shapeObj, "smallDp") ?: BuiltInKKCThemeTokens.shape.smallDp,
                        mediumDp = float(shapeObj, "mediumDp") ?: BuiltInKKCThemeTokens.shape.mediumDp,
                        largeDp = float(shapeObj, "largeDp") ?: BuiltInKKCThemeTokens.shape.largeDp
                    ),
                    spacingScale = float(root, "spacingScale") ?: BuiltInKKCThemeTokens.spacingScale,
                    boldMode = boldMode,
                    effects = effects
                )
            )
        }
    }

    /**
     * Reads the optional `effects` object. Each effect is on when its key holds an object (even an
     * empty one) and off when it's missing or anything else; numbers are clamped to
     * [KKCThemeEffectLimits] so a synced typo can't make every tablet crawl. A malformed effect
     * never fails the theme.
     */
    private fun effectsTokens(effectsObj: JsonObject?): KKCThemeEffects {
        if (effectsObj == null) return KKCThemeEffects.None
        val snowObj = obj(effectsObj, "snow")
        val lightsObj = obj(effectsObj, "stringLights")
        val sparklesObj = obj(effectsObj, "sparkles")
        val snowDefaults = KKCSnowEffect()
        val snow = snowObj?.let {
            KKCSnowEffect(
                amount = finite(float(it, "amount"))?.coerceIn(0f, KKCThemeEffectLimits.MAX_SNOW_AMOUNT) ?: snowDefaults.amount,
                speed = finite(float(it, "speed"))
                    ?.coerceIn(KKCThemeEffectLimits.MIN_SNOW_SPEED, KKCThemeEffectLimits.MAX_SNOW_SPEED) ?: snowDefaults.speed,
                wind = finite(float(it, "wind"))?.coerceIn(-1f, 1f) ?: snowDefaults.wind,
                sizeDp = finite(float(it, "sizeDp"))
                    ?.coerceIn(KKCThemeEffectLimits.MIN_SNOW_SIZE_DP, KKCThemeEffectLimits.MAX_SNOW_SIZE_DP) ?: snowDefaults.sizeDp,
                lightColor = color(it, "lightColor") ?: snowDefaults.lightColor,
                darkColor = color(it, "darkColor") ?: snowDefaults.darkColor,
                pileOnNavBar = boolean(it, "pileOnNavBar") ?: snowDefaults.pileOnNavBar,
                maxPileDp = finite(float(it, "maxPileDp"))?.coerceIn(0f, KKCThemeEffectLimits.MAX_PILE_DP) ?: snowDefaults.maxPileDp
            )
        }
        val lightsDefaults = KKCStringLightsEffect()
        val stringLights = lightsObj?.let {
            KKCStringLightsEffect(
                colors = colorArray(it, "colors")?.take(KKCThemeEffectLimits.MAX_LIGHT_COLORS) ?: lightsDefaults.colors,
                spacingDp = finite(float(it, "spacingDp"))
                    ?.coerceIn(KKCThemeEffectLimits.MIN_LIGHT_SPACING_DP, KKCThemeEffectLimits.MAX_LIGHT_SPACING_DP)
                    ?: lightsDefaults.spacingDp,
                twinkle = boolean(it, "twinkle") ?: lightsDefaults.twinkle
            )
        }
        val sparklesDefaults = KKCSparklesEffect()
        val sparkles = sparklesObj?.let {
            KKCSparklesEffect(
                count = int(it, "count")?.coerceIn(0, KKCThemeEffectLimits.MAX_SPARKLES) ?: sparklesDefaults.count,
                lightColor = color(it, "lightColor") ?: sparklesDefaults.lightColor,
                darkColor = color(it, "darkColor") ?: sparklesDefaults.darkColor
            )
        }
        val sleigh = obj(effectsObj, "sleigh")?.let {
            KKCSleighEffect(
                everySec = finite(float(it, "everySec"))
                    ?.coerceIn(KKCThemeEffectLimits.MIN_SLEIGH_EVERY_SEC, KKCThemeEffectLimits.MAX_SLEIGH_EVERY_SEC)
                    ?: KKCSleighEffect().everySec
            )
        }
        val countdown = obj(effectsObj, "countdown")?.let {
            KKCCountdownEffect(
                fromDay = int(it, "fromDay")?.coerceIn(1, 24) ?: KKCCountdownEffect().fromDay,
                style = when (string(it, "style")?.trim()?.lowercase()) {
                    "nights" -> KKCCountdownStyle.NIGHTS
                    else -> KKCCountdownStyle.SLEEPS
                }
            )
        }
        val finishBurst = obj(effectsObj, "finishBurst")?.let {
            KKCFinishBurstEffect(
                flakes = int(it, "flakes")?.coerceIn(1, KKCThemeEffectLimits.MAX_BURST_FLAKES) ?: KKCFinishBurstEffect().flakes
            )
        }
        // Tapping the lights needs lights to tap.
        val tapLights = obj(effectsObj, "tapLights")?.takeIf { stringLights != null }?.let {
            KKCTapLightsEffect(sound = boolean(it, "sound") ?: KKCTapLightsEffect().sound)
        }
        val shakeFlurry = obj(effectsObj, "shakeFlurry")?.let {
            KKCShakeFlurryEffect(
                seconds = finite(float(it, "seconds"))
                    ?.coerceIn(KKCThemeEffectLimits.MIN_FLURRY_SEC, KKCThemeEffectLimits.MAX_FLURRY_SEC)
                    ?: KKCShakeFlurryEffect().seconds
            )
        }
        val rainDefaults = KKCRainEffect()
        val rain = obj(effectsObj, "rain")?.let {
            KKCRainEffect(
                amount = finite(float(it, "amount"))?.coerceIn(0f, KKCThemeEffectLimits.MAX_RAIN_AMOUNT) ?: rainDefaults.amount,
                wind = finite(float(it, "wind"))
                    ?.coerceIn(-KKCThemeEffectLimits.MAX_RAIN_WIND, KKCThemeEffectLimits.MAX_RAIN_WIND) ?: rainDefaults.wind
            )
        }
        val capsDefaults = KKCSnowCapsEffect()
        val snowCaps = obj(effectsObj, "snowCaps")?.let {
            KKCSnowCapsEffect(
                maxDp = finite(float(it, "maxDp"))?.coerceIn(0f, KKCThemeEffectLimits.MAX_CAP_DP) ?: capsDefaults.maxDp,
                fillSec = finite(float(it, "fillSec"))
                    ?.coerceIn(KKCThemeEffectLimits.MIN_CAP_FILL_SEC, KKCThemeEffectLimits.MAX_CAP_FILL_SEC)
                    ?: capsDefaults.fillSec
            )
        }
        val icicles = obj(effectsObj, "icicles")?.let {
            KKCIciclesEffect(
                lengthDp = finite(float(it, "lengthDp"))
                    ?.coerceIn(KKCThemeEffectLimits.MIN_ICICLE_DP, KKCThemeEffectLimits.MAX_ICICLE_DP)
                    ?: KKCIciclesEffect().lengthDp
            )
        }
        val starsDefaults = KKCSkyStarsEffect()
        val stars = obj(effectsObj, "stars")?.let {
            KKCSkyStarsEffect(
                count = int(it, "count")?.coerceIn(0, KKCThemeEffectLimits.MAX_STARS) ?: starsDefaults.count,
                color = color(it, "color") ?: starsDefaults.color,
                showInLight = boolean(it, "showInLight") ?: starsDefaults.showInLight
            )
        }
        val guidingDefaults = KKCGuidingStarEffect()
        val guidingStar = obj(effectsObj, "guidingStar")?.let {
            KKCGuidingStarEffect(
                scale = finite(float(it, "scale"))
                    ?.coerceIn(KKCThemeEffectLimits.MIN_GUIDING_STAR_SCALE, KKCThemeEffectLimits.MAX_GUIDING_STAR_SCALE)
                    ?: guidingDefaults.scale,
                color = color(it, "color") ?: guidingDefaults.color
            )
        }
        return KKCThemeEffects(
            snow = snow,
            stringLights = stringLights,
            sparkles = sparkles,
            sleigh = sleigh,
            countdown = countdown,
            finishBurst = finishBurst,
            tapLights = tapLights,
            shakeFlurry = shakeFlurry,
            rain = rain,
            snowCaps = snowCaps,
            icicles = icicles,
            stars = stars,
            guidingStar = guidingStar
        )
    }

    /**
     * Reads the optional `surface.glass` object. Present (even empty) turns glass cards on; numbers
     * are clamped, and a missing or bad backdrop file is reported and left out (the glass then
     * blurs the plain background), never failing the theme.
     */
    private fun glassTokens(
        glassObj: JsonObject?,
        themeDir: File,
        loadMessages: MutableList<String>
    ): KKCThemeGlassTokens? {
        if (glassObj == null) return null
        val defaults = KKCThemeGlassTokens()
        fun backdrop(key: String): String? = string(glassObj, key)?.trim()?.takeIf { it.isNotBlank() }
            ?.let { resolveThemeSvg(themeDir, it, "Glass backdrop", "Glass cards blur the plain background.", loadMessages) }
        return KKCThemeGlassTokens(
            tintAlpha = finite(float(glassObj, "tintAlpha"))?.coerceIn(0f, 1f) ?: defaults.tintAlpha,
            blurDp = finite(float(glassObj, "blurDp"))?.coerceIn(0f, MAX_GLASS_BLUR_DP) ?: defaults.blurDp,
            backdropLightPath = backdrop("backdropLight"),
            backdropDarkPath = backdrop("backdropDark"),
            backdropAlpha = finite(float(glassObj, "backdropAlpha"))?.coerceIn(0f, 1f) ?: defaults.backdropAlpha,
            sheen = boolean(glassObj, "sheen") ?: defaults.sheen
        )
    }

    private fun obj(parent: JsonObject?, key: String): JsonObject? =
        parent?.get(key)?.takeIf { it.isJsonObject }?.asJsonObject

    private fun finite(value: Float?): Float? = value?.takeIf { it.isFinite() }

    private fun headerTokens(
        obj: JsonObject?,
        themeDir: File,
        loadMessages: MutableList<String>
    ): KKCThemeHeaderTokens {
        val background = string(obj, "background")?.trim()
        val resolvedPath = if (background.isNullOrBlank()) {
            null
        } else {
            resolveHeaderBackground(themeDir, background, loadMessages)
        }
        val backgroundDark = string(obj, "backgroundDark")?.trim()?.takeIf { it.isNotBlank() }
            ?.let { resolveHeaderBackground(themeDir, it, loadMessages) }
        val badgeText = string(obj, "badgeText")?.trim()?.takeIf { it.isNotBlank() }
        val badgeLogo = string(obj, "badgeLogoPath")?.trim()
        val resolvedBadgeLogoPath = if (badgeLogo.isNullOrBlank()) {
            null
        } else {
            resolveBadgeLogoPath(themeDir, badgeLogo, loadMessages)
        }
        return KKCThemeHeaderTokens(
            backgroundPath = resolvedPath,
            alpha = (float(obj, "alpha") ?: BuiltInKKCThemeTokens.header.alpha).coerceIn(0f, 1f),
            contentScale = headerContentScale(string(obj, "contentScale")),
            badgeText = badgeText,
            badgeLogoPath = resolvedBadgeLogoPath,
            backgroundDarkPath = backgroundDark
        )
    }

    private fun isPathWithinThemeDir(root: File, file: File): Boolean {
        // Separator-aware containment: a raw startsWith would let a sibling like
        // "<root>-evil/x.svg" pass because its path shares the "<root>" prefix.
        return file.path == root.path || file.path.startsWith(root.path + File.separator)
    }

    private fun resolveHeaderBackground(
        themeDir: File,
        relativePath: String,
        loadMessages: MutableList<String>
    ): String? = resolveThemeSvg(themeDir, relativePath, "Header background", "Using header gradient fallback.", loadMessages)

    /** An `.svg` path relative to the themes folder that must stay inside it; null (with a message) otherwise. */
    private fun resolveThemeSvg(
        themeDir: File,
        relativePath: String,
        label: String,
        fallback: String,
        loadMessages: MutableList<String>
    ): String? {
        if (!relativePath.endsWith(".svg", ignoreCase = true)) {
            loadMessages += "$label '$relativePath' is not an SVG. $fallback"
            return null
        }
        val root = themeDir.canonicalFile
        val file = File(root, relativePath).canonicalFile
        if (!isPathWithinThemeDir(root, file)) {
            loadMessages += "$label '$relativePath' points outside the theme folder. $fallback"
            return null
        }
        if (!file.isFile) {
            loadMessages += "$label '$relativePath' was not found. $fallback"
            return null
        }
        return file.absolutePath
    }

    private fun resolveBadgeLogoPath(
        themeDir: File,
        relativePath: String,
        loadMessages: MutableList<String>
    ): String? {
        val allowedExtensions = setOf("svg", "png", "jpg", "jpeg")
        val extension = relativePath.substringAfterLast('.', missingDelimiterValue = "").lowercase()
        if (extension !in allowedExtensions) {
            loadMessages += "Badge logo '$relativePath' must be .svg, .png, or .jpg. Ignoring badge logo."
            return null
        }
        val root = themeDir.canonicalFile
        val file = File(root, relativePath).canonicalFile
        if (!isPathWithinThemeDir(root, file)) {
            loadMessages += "Badge logo '$relativePath' points outside the theme folder. Ignoring badge logo."
            return null
        }
        if (!file.isFile) {
            loadMessages += "Badge logo '$relativePath' was not found. Ignoring badge logo."
            return null
        }
        return file.absolutePath
    }

    private fun headerContentScale(value: String?): KKCThemeHeaderContentScale {
        return when (value?.trim()?.lowercase()) {
            "fit" -> KKCThemeHeaderContentScale.FIT
            "fillwidth", "fill_width", "fill-width" -> KKCThemeHeaderContentScale.FILL_WIDTH
            else -> KKCThemeHeaderContentScale.CROP
        }
    }

    private fun readSyncedDefault(themeDir: File): String? {
        val activeFile = File(themeDir, ACTIVE_THEME_FILE)
        if (!activeFile.isFile) return null
        return runCatching {
            val root = gson.fromJson(activeFile.readText(), JsonObject::class.java)
            string(root, "themeId")?.takeIf { it.isNotBlank() }
        }.getOrNull()
    }

    private fun palette(root: JsonObject, key: String): KKCThemePalette {
        val obj = root.getAsJsonObject(key) ?: throw IllegalArgumentException("Missing $key")
        return KKCThemePalette(
            primary = requiredColor(obj, "primary", "$key.primary"),
            background = requiredColor(obj, "background", "$key.background"),
            surface = requiredColor(obj, "surface", "$key.surface"),
            secondary = color(obj, "secondary")
        )
    }

    private fun requiredColor(obj: JsonObject, key: String, label: String): Color {
        return color(obj, key) ?: throw IllegalArgumentException("Invalid $label")
    }

    private fun color(obj: JsonObject?, key: String): Color? {
        val value = string(obj, key) ?: return null
        return parseHexColor(value)
    }

    private fun colorArray(obj: JsonObject?, key: String): List<Color>? {
        val array = obj?.get(key)?.takeIf { it.isJsonArray }?.asJsonArray ?: return null
        val hexStrings = array.mapNotNull { runCatching { it.asString }.getOrNull() }
        val colors = hexStrings.mapNotNull { hex -> parseHexColor(hex) }
        return colors.takeIf { it.isNotEmpty() }
    }

    private fun parseHexColor(hex: String): Color? {
        if (!HEX_COLOR.matches(hex)) return null
        val normalized = hex.removePrefix("#")
        val argb = when (normalized.length) {
            6 -> "FF$normalized"
            8 -> normalized
            else -> return null
        }
        return Color(argb.toLong(16).toInt())
    }

    private fun string(obj: JsonObject?, key: String): String? {
        val value = obj?.get(key) ?: return null
        return runCatching {
            if (value.isJsonPrimitive && value.asJsonPrimitive.isString) value.asString else null
        }.getOrNull()
    }

    private fun int(obj: JsonObject?, key: String): Int? {
        val value = obj?.get(key) ?: return null
        return runCatching {
            if (value.isJsonPrimitive && value.asJsonPrimitive.isNumber) value.asInt else null
        }.getOrNull()
    }

    private fun float(obj: JsonObject?, key: String): Float? {
        val value = obj?.get(key) ?: return null
        return runCatching {
            if (value.isJsonPrimitive && value.asJsonPrimitive.isNumber) value.asFloat else null
        }.getOrNull()
    }

    private fun boolean(obj: JsonObject?, key: String): Boolean? {
        val value = obj?.get(key) ?: return null
        return runCatching {
            if (value.isJsonPrimitive && value.asJsonPrimitive.isBoolean) value.asBoolean else null
        }.getOrNull()
    }

    companion object {
        const val BUILT_IN_THEME_ID = "kkc-default"
        private const val THEME_DIR = ".metadata/themes"
        /** Blur beyond this costs a lot on older tablets and looks no different. */
        private const val MAX_GLASS_BLUR_DP = 40f
        private const val ACTIVE_THEME_FILE = "active_theme.json"
        private val HEX_COLOR = Regex("^#([0-9a-fA-F]{6}|[0-9a-fA-F]{8})$")

        fun builtInThemeDefinition(): KKCThemeDefinition {
            return KKCThemeDefinition(
                id = BuiltInKKCThemeTokens.id,
                name = BuiltInKKCThemeTokens.name,
                version = 1,
                tokens = BuiltInKKCThemeTokens
            )
        }

        fun builtInCatalog(): KKCThemeCatalog {
            val theme = builtInThemeDefinition()
            return KKCThemeCatalog(
                themes = listOf(theme),
                activeTheme = theme,
                syncedDefaultThemeId = null,
                invalidThemes = emptyList(),
                loadMessages = emptyList(),
                followSyncedDefault = true,
                overrideThemeId = null
            )
        }
    }

    private fun themeDir(baseDir: File): File = File(baseDir, THEME_DIR)
}
