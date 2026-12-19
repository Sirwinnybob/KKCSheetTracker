package com.kkc.sheettracker.data

import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.attribute.BasicFileAttributes

/** Keep the old name/size/mtime fingerprint, including in-place edits that do not touch
 * the parent directory. Filter names before asking Android shared storage for metadata. */
internal fun trackerDirectorySignature(dir: File): Long {
    val names = dir.list { _, name ->
        !name.startsWith(".") && !name.contains(".sync-conflict-") &&
            (name.endsWith(".json", true) || name.endsWith(".ndjson", true))
    }
    names?.sort()
    var signature = 1125899906842597L
    var count = 0L
    names?.forEach { name ->
        val file = File(dir, name)
        val stat = try {
            Files.readAttributes(file.toPath(), BasicFileAttributes::class.java)
        } catch (_: IOException) {
            // Includes concurrent removals and providers without a working stat.
            null
        }
        if (stat?.isRegularFile ?: file.isFile) {
            signature = signature * 31 + name.hashCode()
            signature = signature * 31 + (stat?.size() ?: file.length())
            signature = signature * 31 + (stat?.lastModifiedTime()?.toMillis() ?: file.lastModified())
            count++
        }
    }
    return signature * 31 + count
}
