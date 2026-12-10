package com.kkc.sheettracker.data.cnc

import com.kkc.sheettracker.data.JOB_FOLDER_SEPARATOR
import com.kkc.sheettracker.data.isStrictJobNumber
import com.kkc.sheettracker.data.parseJobFolderName
import com.kkc.sheettracker.data.models.*
import com.kkc.sheettracker.data.unified.UnifiedJobInfo
import java.util.Locale

data class CncSheetRef(val jobFolderName: String, val pdfFilename: String, val page: Int)

data class CncProgramIndex(
    val foldersByNumber: Map<String, Set<String>> = emptyMap(),
    val programsByFolder: Map<String, Map<String, Set<CncSheetRef>>> = emptyMap(),
    val headPagesByMaterial: Map<JobMaterialKey, Map<Int, Int>> = emptyMap(),
    val thumbnailsBySheet: Map<CncSheetRef, String?> = emptyMap(),
) {
    companion object { val EMPTY = CncProgramIndex() }
}

internal fun String.cncKey(): String = trim().lowercase(Locale.ROOT)
internal fun String.cncStem(): String = trim().replace(Regex("\\.pgm$", RegexOption.IGNORE_CASE), "").cncKey()

internal fun cncActiveFoldersByNumber(activeJobs: List<UnifiedJobInfo>): Map<String, Set<String>> =
    activeJobs.groupBy { it.jobNumber.cncKey() }.mapValues { (_, jobs) -> jobs.map { it.folderName }.toSet() }

private val looseLegacyHintPrefix = Regex("""^([0-9]+[A-Za-z]?)(?=\s|-(?![0-9-]))""")

private fun cncJobNumberFromHint(hint: String): String? {
    val trimmed = hint.trim()
    val number = trimmed.substringBefore(JOB_FOLDER_SEPARATOR).trim()
    if (isStrictJobNumber(number)) return number
    return looseLegacyHintPrefix.find(number)?.groupValues?.get(1)
}

/** Windows paths must be split explicitly: Android's File does not recognize backslashes. */
private fun cncFolderSegments(path: String?): List<String> =
    path?.split('/', '\\')?.dropLast(1)?.map(String::trim).orEmpty()

/**
 * CNC-side job folder names a loaded program may live in, in order. Used to look a program up on the
 * CNC when no sheet matched: the status `jobFolder`, else job-looking folders in the path (the last
 * segment is the file). An ambiguous program contributes every candidate's hints.
 */
internal fun cncJobHints(program: LoadedProgram): List<String> {
    fun hints(jobFolder: String?, path: String?): List<String> {
        jobFolder?.trim()?.takeIf { it.isNotEmpty() }?.let { return listOf(it) }
        return cncFolderSegments(path).filter { parseJobFolderName(it) != null }
    }
    val sources = if (program.ambiguous) program.candidates.map { hints(it.jobFolder, it.path) }
    else listOf(hints(program.jobFolder, program.path))
    return sources.flatten().distinctBy { it.cncKey() }
}

internal fun resolveCncProgramFolders(
    jobFolder: String?,
    path: String?,
    foldersByNumber: Map<String, Set<String>>,
): Set<String> {
    val folders = foldersByNumber.values.flatten().toSet()
    fun resolveHint(hint: String): Set<String> {
        val exact = folders.filter { it.equals(hint.trim(), ignoreCase = true) }
        if (exact.isNotEmpty()) return exact.toSet().takeIf { it.size == 1 }.orEmpty()
        val number = cncJobNumberFromHint(hint)?.cncKey() ?: return emptySet()
        return foldersByNumber[number].orEmpty().takeIf { it.size == 1 }.orEmpty()
    }
    if (!jobFolder.isNullOrBlank()) return resolveHint(jobFolder)
    val segments = cncFolderSegments(path)
    val exact = segments.flatMap { segment -> folders.filter { it.equals(segment, ignoreCase = true) } }.toSet()
    if (exact.isNotEmpty()) return exact.takeIf { it.size == 1 }.orEmpty()
    val hints = segments.filter { parseJobFolderName(it) != null }
    return hints.singleOrNull()?.let(::resolveHint).orEmpty()
}

internal fun buildCncProgramIndex(activeJobs: List<UnifiedJobInfo>, loadedJobs: List<Job>): CncProgramIndex {
    val roster = cncActiveFoldersByNumber(activeJobs)
    val activeFolders = activeJobs.map { it.folderName }.toSet()
    val programs = linkedMapOf<String, MutableMap<String, MutableSet<CncSheetRef>>>()
    val heads = linkedMapOf<JobMaterialKey, Map<Int, Int>>()
    val thumbnails = linkedMapOf<CncSheetRef, String?>()
    for (job in loadedJobs.filter { it.folderName in activeFolders }) {
        val byStem = programs.getOrPut(job.folderName.cncKey()) { linkedMapOf() }
        for (material in job.materials) {
            val metadata = material.metadata?.pages.orEmpty()
            val byPage = metadata.associateBy { it.pageNumber }
            heads[JobMaterialKey(job.folderName, material.pdfFilename)] =
                (1..material.pageCount).associateWith { material.resolveHeadPage(it) }
            for (page in metadata) {
                if ((page.hiddenInApp || page.trackingExcluded) && !page.isPartListContinuation) continue
                val head = material.resolveHeadPage(page.pageNumber)
                val headMeta = byPage[head] ?: continue
                if (head !in 1..material.pageCount || headMeta.hiddenInApp ||
                    headMeta.trackingExcluded || headMeta.isPartListContinuation) continue
                val ref = CncSheetRef(job.folderName, material.pdfFilename, head)
                thumbnails[ref] = headMeta.thumbnailPath
                for (stem in inferSheetFiles(page).map { it.cncStem() }.filter { it.isNotBlank() }) {
                    byStem.getOrPut(stem) { linkedSetOf() }.add(ref)
                }
            }
        }
    }
    return CncProgramIndex(roster, programs.mapValues { (_, stems) ->
        stems.mapValues { (_, refs) -> refs.toSet() }
    }, heads.toMap(), thumbnails.toMap())
}

