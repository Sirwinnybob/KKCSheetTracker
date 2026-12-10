package com.kkc.sheettracker.data

import java.util.Locale

internal data class ParsedJobFolderName(
    val jobNumber: String,
    val jobName: String
)

private data class ParsedJobNumber(
    val major: Int,
    val alpha: String,
    val year: Int?,
    val revision: Int?
)

internal const val JOB_FOLDER_SEPARATOR = " - "
private val yearNumberPattern = Regex("""([0-9]{3})([A-Za-z]?)-([0-9]{2})""")
private val legacyNumberPattern = Regex("""([0-9]+)([A-Za-z]*)(?:-([0-9]+))?""")
private val strictLegacyNumberPattern = Regex("""[0-9]+[A-Za-z]?""")
private val looseLegacyFolderPattern = Regex("""([0-9]+[A-Za-z]*(?:-[0-9]+)?)\s*-(?:\s+|(?![0-9]))(\S.*)""")

internal fun parseJobFolderName(folderName: String): ParsedJobFolderName? {
    val name = folderName.trim()
    val number = name.substringBefore(JOB_FOLDER_SEPARATOR).trim()
    val title = name.substringAfter(JOB_FOLDER_SEPARATOR, "").trim()
    // Stored folders may also have numeric revision suffixes from before the rollout.
    if (legacyNumberPattern.matches(number)) {
        return title.takeIf { it.isNotEmpty() }?.let { ParsedJobFolderName(number, it) }
    }
    // Older folders could omit the spaces around the separator. Do not split a
    // numeric suffix off the ID and mistake it for the title.
    val legacy = looseLegacyFolderPattern.matchEntire(name) ?: return null
    return ParsedJobFolderName(legacy.groupValues[1], legacy.groupValues[2])
}

internal fun isStrictJobNumber(value: String): Boolean {
    val number = value.trim()
    return yearNumberPattern.matches(number) || strictLegacyNumberPattern.matches(number)
}

/** Prefix used by files exported under the unsplit job, including legacy remakes. */
internal fun baseJobNumber(jobNumber: String): String {
    val yearNumber = yearNumberPattern.matchEntire(jobNumber)
    if (yearNumber != null) {
        val (sequence, _, year) = yearNumber.destructured
        return "$sequence-$year"
    }
    return jobNumber.trimEnd { it.isLetter() }
}

internal fun compareJobNumbersDesc(left: String, right: String): Int {
    val leftParsed = parseJobNumber(left)
    val rightParsed = parseJobNumber(right)

    if (leftParsed != null && rightParsed != null) {
        val yearCmp = compareValues(rightParsed.year, leftParsed.year)
        if (yearCmp != 0) return yearCmp

        val majorCmp = rightParsed.major.compareTo(leftParsed.major)
        if (majorCmp != 0) return majorCmp

        val leftAlpha = leftParsed.alpha.uppercase(Locale.US)
        val rightAlpha = rightParsed.alpha.uppercase(Locale.US)
        val alphaCmp = when {
            leftAlpha == rightAlpha -> 0
            leftAlpha.isEmpty() -> -1
            rightAlpha.isEmpty() -> 1
            else -> leftAlpha.compareTo(rightAlpha)
        }
        if (alphaCmp != 0) return alphaCmp

        val revisionCmp = when {
            leftParsed.revision == rightParsed.revision -> 0
            leftParsed.revision == null -> -1
            rightParsed.revision == null -> 1
            else -> leftParsed.revision.compareTo(rightParsed.revision)
        }
        if (revisionCmp != 0) return revisionCmp

        return left.compareTo(right, ignoreCase = true)
    }

    if (leftParsed != null) return -1
    if (rightParsed != null) return 1
    return right.compareTo(left, ignoreCase = true)
}

private fun parseJobNumber(value: String): ParsedJobNumber? {
    val number = value.trim()
    val yearNumber = yearNumberPattern.matchEntire(number)
    if (yearNumber != null) {
        val (sequence, phase, year) = yearNumber.destructured
        return ParsedJobNumber(major = sequence.toInt(), alpha = phase, year = year.toInt(), revision = null)
    }
    val legacy = legacyNumberPattern.matchEntire(number) ?: return null
    val (sequence, suffix, revision) = legacy.destructured
    val major = sequence.toIntOrNull() ?: return null
    return ParsedJobNumber(major = major, alpha = suffix, year = null, revision = revision.toIntOrNull())
}
