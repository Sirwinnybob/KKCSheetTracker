package com.kkc.sheettracker.data.cnc

import com.google.gson.Gson
import com.kkc.sheettracker.data.JOB_FOLDER_SEPARATOR
import com.kkc.sheettracker.data.baseJobNumber
import com.kkc.sheettracker.data.models.Material
import com.kkc.sheettracker.data.models.MaterialMetadata
import java.io.File
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/** Stem matching is shared by scanning, cache reconciliation and document printing. */
internal fun cncMaterialName(stem: String, jobNumber: String): String? {
    if ("ALL SHEETS" in stem || ".sync-conflict-" in stem) return null
    // Split jobs can have remake or custom materials exported under the base number.
    val prefix = stem.substringBefore(JOB_FOLDER_SEPARATOR)
    if (!prefix.equals(jobNumber, ignoreCase = true) &&
        !prefix.equals(baseJobNumber(jobNumber), ignoreCase = true)
    ) return null
    return stem.substringAfter(JOB_FOLDER_SEPARATOR, "").takeIf(String::isNotBlank)
}

internal fun cncMaterialStemKey(filename: String): String =
    filename.substringBeforeLast('.').lowercase(Locale.ROOT)

internal data class S2mCncSidecar(val file: File, val metadata: MaterialMetadata, val stamp: Long) {
    val stemKey: String get() = cncMaterialStemKey(file.name)

    fun toMaterial(metadata: MaterialMetadata = this.metadata): Material = Material(
        pdfFilename = checkNotNull(metadata.trackingFile),
        materialName = metadata.material,
        pageCount = metadata.pages.size,
        fileFingerprint = checkNotNull(metadata.fileFingerprint),
        metadata = metadata
    )
}

internal fun List<S2mCncSidecar>.shadowedPdfStems(): Set<String> = flatMap {
    listOf(it.stemKey, cncMaterialStemKey(checkNotNull(it.metadata.trackingFile)))
}.toSet()

internal class CncMaterialSidecars {
    private val gson = Gson()
    private data class Entry(val stamp: Long, val sidecar: S2mCncSidecar?)
    private val byDirectory = ConcurrentHashMap<File, Map<File, Entry>>()

    fun read(cncDir: File, jobNumber: String): List<S2mCncSidecar> {
        val candidates = File(cncDir, ".metadata").listFiles { file ->
            file.extension.equals("json", ignoreCase = true) &&
                cncMaterialName(file.nameWithoutExtension, jobNumber) != null && file.isFile
        }.orEmpty().sortedBy { it.name }
        if (candidates.isEmpty()) {
            byDirectory.remove(cncDir)
            return emptyList()
        }
        return byDirectory.compute(cncDir) { _, previous ->
            candidates.associateWith { file ->
                val stamp = file.lastModified() * 31L + file.length()
                previous?.get(file)?.takeIf { it.stamp == stamp }
                    ?: Entry(stamp, readS2m(file)?.let { S2mCncSidecar(file, it, stamp) })
            }
        }.orEmpty().values.mapNotNull { it.sidecar }
    }

    fun clear() = byDirectory.clear()

    private fun readS2m(file: File): MaterialMetadata? = runCatching {
        // CROSS-PROGRAM: PGM Sorting Process Everything owns this sidecar. Tablet reads only.
        // trackingFile is the tracker key and fileFingerprint is an opaque material revision.
        val metadata = file.bufferedReader().use { gson.fromJson(it, MaterialMetadata::class.java) }
        val key = metadata?.trackingFile ?: return null
        if (metadata.source != "s2m" || !key.endsWith(".pdf", ignoreCase = true) ||
            key.any { it == '/' || it == '\\' || it == ':' || it == '\u0000' } ||
            metadata.fileFingerprint.isNullOrBlank() ||
            (metadata.material as String?).isNullOrBlank() || (metadata.pages as List<*>?).isNullOrEmpty()
        ) return null
        metadata
    }.getOrNull()
}
