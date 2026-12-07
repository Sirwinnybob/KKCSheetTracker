package com.kkc.sheettracker.data.cvjob

import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class CvMaterialTexturesTest {
    @get:Rule val temporary = TemporaryFolder()

    private fun library(textureName: String = "Brown Hickory", source: String = "Brown Hickory.jpg",
        image: String = "images/wood.jxl", width: Double = 508.0, height: Double = 1016.0,
        materialName: String = "Catalog name") = parseCvMaterialTextures("""{
        "schemaVersion":1,
        "textures":[{"id":1355,"name":"$textureName","sourcePath":"$source","file":"$image",
          "worldWidthMm":$width,"worldHeightMm":$height,"tile":true}],
        "materials":[{"id":1185,"name":"$materialName","layers":[
          {"typeId":2,"textureId":999},{"typeId":1,"textureId":1355}]}]
        }""", temporary.root)

    private fun asset() = File(temporary.root, "images/wood.jxl").apply { parentFile!!.mkdirs(); writeText("stub") }

    @Test fun categoryCatalogPrefersStockNamesAndReadsOnlyTheRequestedArchiveEntry() {
        val readyJobs = temporary.root
        val root = File(readyJobs, ".metadata/material_texture_library").apply { mkdirs() }
        File(readyJobs, ".metadata/material_mappings.json").writeText("""{"Oak Board":"Oak CNC"}""")
        val digest = "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad"
        val file = "$digest.jxl"
        val archive = File(root, "archives/panels.zip")
        File(root, "manifest.json").writeText("""
            {"schemaVersion":2, "textures":[{"id":10,"name":"Oak","file":"$file","sha256":"$digest"}],
             "materials":[
                {"id":1,"name":"Oak Board","typeId":1,"archive":"archives/panels.zip",
                    "layers":[{"typeId":1,"textureId":10}]},
                {"id":2,"name":"Oak Board","typeId":4,"layers":[]},
                {"id":3,"name":"Other Board","typeId":1,"archive":"archives/../outside.zip",
                    "layers":[{"typeId":1,"textureId":10}]}
             ]}
        """.trimIndent())
        val catalog = loadReadyJobsMaterialTextures(readyJobs)
        val texture = catalog.sheetTexture(" oak board ", back = false)!!
        assertEquals(texture, catalog.sheetTexture("Oak CNC", back = false))
        assertNull(texture.readBytes())
        archive.parentFile!!.mkdirs()
        java.util.zip.ZipOutputStream(archive.outputStream()).use { zip ->
            zip.putNextEntry(java.util.zip.ZipEntry(file))
            zip.write("abc".toByteArray())
        }
        assertArrayEquals("abc".toByteArray(), texture.readBytes())
        assertEquals(archive.canonicalFile, texture.archive)
        assertNull(catalog.sheetTexture("Oak Board", back = true))
        assertNull(catalog.sheetTexture("Other Board", back = false))
        assertEquals(texture, catalog.sheetTexture("TEST - Oak CNC", back = false))
        assertEquals(texture, catalog.sheetTexture("001 REMAKE - Oak CNC", back = false))
        assertEquals(texture, catalog.sheetTexture("TEST - Unmapped Name", back = false, cvMaterialName = "Oak Board"))
    }

    @Test fun taggedPrefixStrippingPreservesMaterialNamesWithHyphens() {
        val readyJobs = temporary.root
        val root = File(readyJobs, ".metadata/material_texture_library").apply { mkdirs() }
        File(readyJobs, ".metadata/material_mappings.json").writeText(
            """{"3/4 2s Mirlux - Mid Century Walnut":"3_4 Mirlux - Mid Century Walnut"}"""
        )
        val digest = "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad"
        val file = "$digest.jxl"
        val archive = File(root, "archives/panels.zip")
        archive.parentFile!!.mkdirs()
        java.util.zip.ZipOutputStream(archive.outputStream()).use { zip ->
            zip.putNextEntry(java.util.zip.ZipEntry(file))
            zip.write("abc".toByteArray())
        }
        File(root, "manifest.json").writeText("""
            {"schemaVersion":2, "textures":[{"id":10,"name":"Walnut","file":"$file","sha256":"$digest"}],
             "materials":[
                {"id":1,"name":"3/4 2s Mirlux - Mid Century Walnut","typeId":1,"archive":"archives/panels.zip",
                    "layers":[{"typeId":1,"textureId":10}]}
             ]}
        """.trimIndent())
        val catalog = loadReadyJobsMaterialTextures(readyJobs)
        val texture = catalog.sheetTexture("3_4 Mirlux - Mid Century Walnut", back = false)!!
        assertEquals(texture, catalog.sheetTexture("TEST - 3_4 Mirlux - Mid Century Walnut", back = false))
        assertEquals(texture, catalog.sheetTexture("001 REMAKE - TEST - 3_4 Mirlux - Mid Century Walnut", back = false))
        assertNull(catalog.sheetTexture("TEST - Mid Century Walnut", back = false))
    }

    @Test fun materialIdWinsOverNamesAndOnlyTheFaceLayerSuppliesThePhysicalRepeat() {
        asset()
        val catalog = library()
        val texture = catalog.faceTexture("1185", "Different report name")!!
        assertEquals(20.0, texture.worldWidthInches!!, 0.00001)
        assertEquals(40.0, texture.worldHeightInches!!, 0.00001)
        assertTrue(texture.tile)
        assertEquals(asset().canonicalFile, texture.file)
        assertEquals(texture, catalog.faceTexture(null, "Catalog name"))
        assertNull("An unknown published ID must not guess a material by name", catalog.faceTexture("777", "Catalog name"))
    }

    @Test fun paintGradeAndCabinetsFilenameAlwaysUseWhiteButMaterialNamesDoNotOverrideRealWood() {
        asset()
        assertNull(library(textureName = "pAiNt GrAdE").faceTexture("1185", ""))
        assertNull(library(source = "System/CABINETS.JPG").faceTexture("1185", ""))
        assertNull(library(textureName = "Blank").faceTexture("1185", ""))
        assertNull(library(textureName = "No Texture").faceTexture("1185", ""))
        assertNotNull(library(materialName = "Paint Grade Wood").faceTexture("1185", "Paint Grade Wood"))
        assertNotNull(library(materialName = "1/4 MDF").faceTexture("1185", "1/4 MDF"))
    }

    @Test fun absentFilesAssignmentsAndUnsafePathsHaveNoTexture() {
        assertNull(library().faceTexture("1185", ""))
        asset()
        for (path in listOf("../outside.jxl", "/outside.jxl", "C:/outside.jxl", "images/../../wood.jxl")) {
            assertNull(path, library(image = path).faceTexture("1185", ""))
        }
        assertNull(library().faceTexture(null, "Unknown"))
        assertTrue(parseCvMaterialTextures("broken", temporary.root).isEmpty)
        assertTrue(parseCvMaterialTextures("""{"schemaVersion":99}""", temporary.root).isEmpty)
    }

    @Test fun missingPhysicalSizeStaysUnspecifiedAndAnAmbiguousNameIsNeverGuessed() {
        asset()
        val texture = library(width = 0.0, height = -1.0).faceTexture("1185", "")!!
        assertNull(texture.worldWidthInches)
        assertNull(texture.worldHeightInches)
        val catalog = parseCvMaterialTextures("""{"schemaVersion":1,"textures":[],"materials":[
            {"id":1,"name":"Duplicate","layers":[]},{"id":2,"name":"Duplicate","layers":[]}]}""", temporary.root)
        assertNull(catalog.faceTexture(null, "Duplicate"))
    }
}
