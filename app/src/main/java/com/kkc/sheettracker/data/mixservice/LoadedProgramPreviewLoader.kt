package com.kkc.sheettracker.data.mixservice

import java.io.IOException

/** What the dashboard can show for a program loaded on a CNC. */
internal sealed interface LoadedPreview {
    /** Where the program was found on the CNC. */
    val source: LoadedSource

    /** Rendered by the CNC: a small shaded PNG of the machined material, no toolpaths. */
    class Png(val bytes: ByteArray, val etag: String?, override val source: LoadedSource) : LoadedPreview

    /** Service predates the PNG route: the material grid, which the tablet shades itself (lines hidden). */
    class Material(val view: XilogTopView, override val source: LoadedSource) : LoadedPreview
}

/** The CNC job folder, material and PGM file name a preview was made from. */
internal data class LoadedSource(val job: String, val material: String, val file: String)

/** Remembers the last few PNGs so a revisit sends `If-None-Match` and reuses the bytes on a 304. */
internal class LoadedPreviewCache(private val capacity: Int = 6) {
    private val entries = object : LinkedHashMap<String, LoadedPreview.Png>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, LoadedPreview.Png>) = size > capacity
    }

    @Synchronized operator fun get(key: String): LoadedPreview.Png? = entries[key]

    @Synchronized operator fun set(key: String, value: LoadedPreview.Png) {
        entries[key] = value
    }
}

internal const val LOADED_PREVIEW_WIDTH = 640

/**
 * Finds and loads the Xilog Viewer top view for a program loaded on a CNC. The CNC renders the image
 * (one small PNG); a service without that route is answered locally from the material grid. Every
 * failure yields null so the dashboard card stays exactly as it was.
 */
internal class LoadedProgramPreviewLoader(
    private val client: XilogTopViewClient,
    private val cache: LoadedPreviewCache = sharedCache,
) {
    /**
     * [jobHints] are CNC job folder names to try in order. With a [materialHint] (a matched sheet) that
     * material is tried first; otherwise, or when it fails, the CNC is asked which material holds [program]
     * and the answer is used only when it is unique.
     */
    suspend fun load(
        jobHints: List<String>,
        materialHint: String?,
        program: String,
        dark: Boolean,
        width: Int = LOADED_PREVIEW_WIDTH,
    ): LoadedPreview? {
        val file = xilogPgmFileName(program)
        for (job in jobHints.map { it.trim() }.filter { it.isNotEmpty() }.distinct()) {
            if (materialHint != null) {
                when (val result = attempt(job, materialHint, file, dark, width)) {
                    is Attempt.Done -> return result.preview
                    Attempt.Unreachable -> return null
                    Attempt.Failed -> Unit
                }
            }
            val found = try {
                client.locate(job, file)
            } catch (_: XilogPreviewException) {
                continue
            } catch (_: IOException) {
                return null
            }
            val match = found.singleOrNull() ?: continue
            if (materialHint != null && match.material == materialHint) continue
            when (val result = attempt(job, match.material, match.pgm, dark, width)) {
                is Attempt.Done -> return result.preview
                Attempt.Unreachable -> return null
                Attempt.Failed -> Unit
            }
        }
        return null
    }

    private sealed interface Attempt {
        class Done(val preview: LoadedPreview) : Attempt
        data object Failed : Attempt
        data object Unreachable : Attempt
    }

    private suspend fun attempt(job: String, material: String, file: String, dark: Boolean, width: Int): Attempt {
        val key = listOf(client.machineId, job, material, file, dark, width).joinToString("|").lowercase()
        val cached = cache[key]
        val source = LoadedSource(job, material, file)
        return try {
            when (val png = client.topPreviewPng(job, material, file, width, dark, cached?.etag)) {
                is XilogPng.Image -> return Attempt.Done(LoadedPreview.Png(png.bytes, png.etag, source).also { cache[key] = it })
                XilogPng.NotModified -> if (cached != null) return Attempt.Done(cached)
                XilogPng.Unavailable -> Unit
            }
            Attempt.Done(LoadedPreview.Material(client.load(job, material, file, materialLayer = true), source))
        } catch (_: XilogPreviewException) {
            Attempt.Failed
        } catch (_: IOException) {
            Attempt.Unreachable
        }
    }

    private companion object {
        val sharedCache = LoadedPreviewCache()
    }
}
