package com.kkc.sheettracker.data.cvjob

import com.kkc.sheettracker.data.MaterialMappings
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.io.File
import java.util.Locale

const val CV_MATERIAL_TEXTURES_RELATIVE_PATH = ".metadata/material_textures"
const val CV_MATERIAL_ARCHIVES_RELATIVE_PATH = ".metadata/material_texture_library"

/** CV IDs are canonical; names support older exports without material IDs. */
data class DoorMaterialRef(val id: String? = null, val name: String = "")

data class CvMaterialTexture(
    val file: File,
    val worldWidthInches: Double?,
    val worldHeightInches: Double?,
    val tile: Boolean,
    val sha256: String? = null,
    val archive: File? = null
)

class CvMaterialTextureLibrary internal constructor(
    private val materials: Map<String, MaterialFaces> = emptyMap(),
    private val names: Map<String, List<String>> = emptyMap(),
    private val sheetNames: Map<String, List<String>> = names,
    private val legacy: CvMaterialTextureLibrary? = null
) {
    internal data class MaterialFaces(
        val typeId: String?,
        val face: CvMaterialTexture?,
        val back: CvMaterialTexture?
    )

    val isEmpty: Boolean get() = materials.isEmpty()

    fun faceTexture(materialId: String?, materialName: String): CvMaterialTexture? {
        val id = materialId?.trim()?.takeIf(String::isNotEmpty)
        val matches = if (id != null) listOf(id).filter(materials::containsKey) else matchingIds(materialName)
        if (matches.isEmpty()) return legacy?.faceTexture(materialId, materialName)
        return materials[matches.singleOrNull()]?.face?.available()
    }

    fun sheetTexture(materialName: String, back: Boolean, cvMaterialName: String? = null): CvMaterialTexture? {
        val matches = matchingSheetIds(materialName, cvMaterialName)
        if (matches.isEmpty()) return legacy?.sheetTexture(materialName, back, cvMaterialName)
        val panelStock = matches.filter { materials[it]?.typeId == "1" }
        return panelStock.ifEmpty { matches }.map { id ->
            materials[id]?.let { if (back) it.back else it.face }
        }.distinctBy { texture ->
            texture?.let { listOf(it.sha256 ?: it.file, it.worldWidthInches, it.worldHeightInches, it.tile) }
        }.singleOrNull()?.available()
    }

    private fun matchingIds(name: String) = names[name.trim().lowercase(Locale.ROOT)].orEmpty()

    private fun matchingSheetIds(materialName: String, cvMaterialName: String?): List<String> {
        val normalized = materialName.trim().lowercase(Locale.ROOT)
        sheetNames[normalized]?.takeIf { it.isNotEmpty() }?.let { return it }
        val cvNormalized = cvMaterialName?.trim()?.lowercase(Locale.ROOT).orEmpty()
        if (cvNormalized.isNotEmpty()) {
            sheetNames[cvNormalized]?.takeIf { it.isNotEmpty() }?.let { return it }
        }
        // Tagged runs (e.g. "TEST - ...", "001 REMAKE - ...") prepend labels onto the CNC name.
        var candidate = normalized
        while (true) {
            val separator = candidate.indexOf(" - ")
            if (separator < 0) return emptyList()
            candidate = candidate.substring(separator + 3).trimStart()
            if (candidate.isEmpty()) return emptyList()
            sheetNames[candidate]?.takeIf { it.isNotEmpty() }?.let { return it }
        }
    }

    private fun CvMaterialTexture.available() = takeIf { it.archive != null || it.file.isFile }

    internal fun withLegacy(legacy: CvMaterialTextureLibrary) =
        CvMaterialTextureLibrary(materials, names, sheetNames, legacy)

    companion object { val Empty = CvMaterialTextureLibrary() }
}

fun loadReadyJobsMaterialTextures(base: File): CvMaterialTextureLibrary {
    val library = loadSheetMaterialTextures(base)
    val legacy = loadCvMaterialTextures(File(base, CV_MATERIAL_TEXTURES_RELATIVE_PATH))
    return if (library.isEmpty) legacy else library.withLegacy(legacy)
}

fun loadSheetMaterialTextures(base: File): CvMaterialTextureLibrary =
    loadCvMaterialTextures(File(base, CV_MATERIAL_ARCHIVES_RELATIVE_PATH), MaterialMappings.load(base))

fun loadCvMaterialTextures(root: File, mappings: MaterialMappings? = null): CvMaterialTextureLibrary = try {
    parseCvMaterialTextures(File(root, "manifest.json").readText(), root, mappings)
} catch (_: Exception) { CvMaterialTextureLibrary.Empty }

fun parseCvMaterialTextures(json: String, root: File, mappings: MaterialMappings? = null): CvMaterialTextureLibrary = try {
    val document = JsonParser.parseString(json).asJsonObject
    val schema = document.textureText("schemaVersion")
    if (schema != "1" && schema != "2") CvMaterialTextureLibrary.Empty else {
        val archived = schema == "2"
        val textures = document.textureObjects("textures").associate { texture ->
            val name = texture.textureText("name").orEmpty().trim().lowercase(Locale.ROOT)
            val sourceName = texture.textureText("sourcePath").orEmpty().replace('\\', '/').substringAfterLast('/')
            val ignored = name in setOf("", "blank", "no texture", "paint grade") ||
                sourceName.equals("Cabinets.jpg", ignoreCase = true)
            val path = texture.textureText("file").orEmpty()
            val digest = texture.textureText("sha256")?.takeIf { it.matches(Regex("[a-fA-F0-9]{64}")) }
            val file = if (archived && (digest == null || path != "$digest.jxl")) null
                else safeFile(root, path, ".jxl")
            texture.textureText("id").orEmpty() to if (ignored || file == null) null else CvMaterialTexture(
                file = file,
                worldWidthInches = texture.textureInches("worldWidthMm"),
                worldHeightInches = texture.textureInches("worldHeightMm"),
                tile = texture.textureText("tile") == "true",
                sha256 = digest
            )
        }
        val materials = document.textureObjects("materials")
        val names = materials.groupBy({ it.textureText("name").orEmpty().trim().lowercase(Locale.ROOT) },
            { it.textureText("id").orEmpty() })
        val aliases = if (mappings == null) names else buildMap {
            for ((name, ids) in names) {
                val alias = mappings.canonical(name)
                put(alias, (get(alias).orEmpty() + ids).distinct())
            }
            for ((name, ids) in names) {
                if (name !in this) put(name, ids)
            }
        }
        CvMaterialTextureLibrary(
            materials = materials.associate { material ->
                val archive = material.textureText("archive")?.takeIf { it.startsWith("archives/") }
                    ?.let { safeFile(root, it, ".zip") }
                val layers = material.textureObjects("layers")
                fun layerTexture(type: String): CvMaterialTexture? {
                    val texture = layers.singleOrNull { it.textureText("typeId") == type }
                        ?.textureText("textureId")?.let(textures::get)
                    return if (archived) archive?.let { texture?.copy(archive = it) } else texture
                }
                material.textureText("id").orEmpty() to CvMaterialTextureLibrary.MaterialFaces(
                    material.textureText("typeId"), layerTexture("1"), layerTexture("2")
                )
            },
            names = names,
            sheetNames = aliases
        )
    }
} catch (_: Exception) { CvMaterialTextureLibrary.Empty }

private fun safeFile(root: File, relative: String, extension: String): File? {
    val path = relative.replace('\\', '/')
    if (path.isBlank() || path.startsWith('/') || ':' in path || path.split('/').any { it == ".." } ||
        !path.endsWith(extension, ignoreCase = true)) return null
    val canonicalRoot = root.canonicalFile
    return File(canonicalRoot, path).canonicalFile.takeIf { it.toPath().startsWith(canonicalRoot.toPath()) }
}

private fun JsonObject.textureText(key: String): String? =
    get(key)?.takeIf { it.isJsonPrimitive }?.asString
private fun JsonObject.textureObjects(key: String): List<JsonObject> =
    get(key)?.takeIf { it.isJsonArray }?.asJsonArray?.filter { it.isJsonObject }?.map { it.asJsonObject }.orEmpty()
private fun JsonObject.textureInches(key: String): Double? =
    textureText(key)?.toDoubleOrNull()?.takeIf { it.isFinite() && it > 0 }?.div(25.4)
