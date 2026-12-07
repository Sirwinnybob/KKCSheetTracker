package com.kkc.sheettracker.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import com.kkc.sheettracker.data.cvjob.CV_MATERIAL_ARCHIVES_RELATIVE_PATH
import com.kkc.sheettracker.data.cvjob.CV_MATERIAL_TEXTURES_RELATIVE_PATH
import com.kkc.sheettracker.data.cvjob.CvMaterialTextureLibrary
import com.kkc.sheettracker.data.cvjob.loadReadyJobsMaterialTextures
import com.kkc.sheettracker.data.cvjob.loadSheetMaterialTextures
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext

@Composable
internal fun rememberCvMaterialTextures(basePath: String, includeLegacy: Boolean = true): CvMaterialTextureLibrary =
    produceState(CvMaterialTextureLibrary.Empty, basePath, includeLegacy) {
        value = CvMaterialTextureLibrary.Empty
        if (basePath.isBlank()) return@produceState
        val base = File(basePath)
        val archived = File(base, CV_MATERIAL_ARCHIVES_RELATIVE_PATH)
        val manifests = buildList {
            add(File(archived, "manifest.json"))
            add(File(base, ".metadata/material_mappings.json"))
            if (includeLegacy) add(File(base, "$CV_MATERIAL_TEXTURES_RELATIVE_PATH/manifest.json"))
        }
        var version: List<Pair<Long, Long>>? = null
        while (isActive) {
            val current = withContext(Dispatchers.IO) { manifests.map { it.lastModified() to it.length() } }
            if (version != current) {
                val library = withContext(Dispatchers.IO) {
                    if (includeLegacy) loadReadyJobsMaterialTextures(base) else loadSheetMaterialTextures(base)
                }
                if (!library.isEmpty) {
                    value = library
                    version = current
                }
            }
            delay(3_000)
        }
    }.value
