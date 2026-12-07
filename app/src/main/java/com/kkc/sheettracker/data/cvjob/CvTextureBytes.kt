package com.kkc.sheettracker.data.cvjob

import java.io.DataInputStream
import java.io.IOException
import java.security.MessageDigest
import java.util.zip.ZipFile

internal val CvMaterialTexture.cacheKey: String
    get() = sha256 ?: "${file.absolutePath}:${file.length()}:${file.lastModified()}"

internal fun CvMaterialTexture.readBytes(): ByteArray? {
    return try {
        val limit = 32_000_000L
        val bytes = if (archive != null) {
            ZipFile(archive).use { zip ->
                val entry = zip.getEntry(file.name)?.takeIf { !it.isDirectory && it.size in 1..limit }
                    ?: return null
                DataInputStream(zip.getInputStream(entry)).use { stream ->
                    ByteArray(entry.size.toInt()).also {
                        stream.readFully(it)
                        if (stream.read() != -1) return null
                    }
                }
            }
        } else {
            val length = file.length()
            if (length !in 1..limit || !file.isFile) return null
            DataInputStream(file.inputStream()).use { stream ->
                ByteArray(length.toInt()).also {
                    stream.readFully(it)
                    if (stream.read() != -1) return null
                }
            }
        }
        val digest = sha256 ?: return bytes
        val actual = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
        bytes.takeIf { digest.equals(actual, ignoreCase = true) }
    } catch (_: IOException) {
        null
    }
}
