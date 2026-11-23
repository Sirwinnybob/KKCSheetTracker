package com.kkc.sheettracker.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import java.io.File
import java.security.MessageDigest

/**
 * On-disk cache of the delivery-sheet thumbnails shown in the job board grid. Files live in the
 * app cache dir (the OS may reclaim them), so every read must tolerate a miss.
 *
 * The key hashes the source PDF's path, size and modified time plus the thumbnail width and
 * dark flag, so a replaced PDF naturally maps to a new file and stale entries just age out.
 */
internal class BoardThumbnailDiskCache(private val dir: File) {

    fun load(key: String): Bitmap? {
        val file = File(dir, "$key.$EXTENSION")
        if (!file.isFile) return null
        val bitmap = runCatching { BitmapFactory.decodeFile(file.path) }.getOrNull()
        if (bitmap == null) {
            file.delete()
            return null
        }
        // Touch so pruning drops least-recently-used entries first.
        file.setLastModified(System.currentTimeMillis())
        return bitmap
    }

    fun store(key: String, bitmap: Bitmap) {
        runCatching {
            dir.mkdirs()
            val target = File(dir, "$key.$EXTENSION")
            val temp = File(dir, "$key.tmp")
            temp.outputStream().use { out ->
                bitmap.compress(compressFormat(), QUALITY, out)
            }
            if (!temp.renameTo(target)) temp.delete()
        }
    }

    /** Deletes the oldest entries beyond [maxFiles] and any orphaned temp files. */
    fun prune(maxFiles: Int = MAX_FILES) {
        runCatching {
            val files = dir.listFiles() ?: return
            files.filter { it.extension == "tmp" }.forEach { it.delete() }
            val entries = files.filter { it.extension == EXTENSION }
            if (entries.size <= maxFiles) return
            entries.sortedBy { it.lastModified() }
                .take(entries.size - maxFiles)
                .forEach { it.delete() }
        }
    }

    companion object {
        private const val EXTENSION = "webp"
        private const val QUALITY = 90
        const val MAX_FILES = 300

        @Suppress("DEPRECATION")
        private fun compressFormat(): Bitmap.CompressFormat =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) Bitmap.CompressFormat.WEBP_LOSSY
            else Bitmap.CompressFormat.WEBP

        /** Identity of the PDF the thumbnail was rendered from; changes when the PDF changes. */
        fun signature(pdf: File): String = "${pdf.path}|${pdf.length()}|${pdf.lastModified()}"

        fun key(signature: String, width: Int, preferDarkMode: Boolean): String {
            val digest = MessageDigest.getInstance("SHA-1")
                .digest("$signature|w=$width|dark=$preferDarkMode".toByteArray(Charsets.UTF_8))
            return digest.joinToString("") { "%02x".format(it) }
        }
    }
}
