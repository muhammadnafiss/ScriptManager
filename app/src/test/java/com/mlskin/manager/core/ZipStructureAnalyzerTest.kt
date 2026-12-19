package com.mlskin.manager.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class ZipStructureAnalyzerTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private fun buildZipBytes(entries: Map<String, ByteArray>): ByteArray {
        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zos ->
            entries.forEach { (name, content) ->
                zos.putNextEntry(ZipEntry(name))
                zos.write(content)
                zos.closeEntry()
            }
        }
        return baos.toByteArray()
    }

    @Test
    fun `extractZip and analyze detects nested assets folder and skips junk`() {
        val zipBytes = buildZipBytes(
            mapOf(
                "__MACOSX/._junk" to "x".toByteArray(),
                "Skin_Gusion_KOF/files/dragon2017/assets/Art/android/hero_gusion.unity3d" to "data".toByteArray(),
                "Skin_Gusion_KOF/files/dragon2017/assets/Audio/android/gusion.bnk" to "audio".toByteArray(),
                "Skin_Gusion_KOF/.DS_Store" to "ds".toByteArray()
            )
        )
        val dest = tempFolder.newFolder("extracted")
        ZipStructureAnalyzer.extractZip(ByteArrayInputStream(zipBytes), dest)

        val analyzed = ZipStructureAnalyzer.analyzeExtractedDir(dest)
        assertEquals(2, analyzed.files.size)
        assertEquals(
            listOf("Art/android/hero_gusion.unity3d", "Audio/android/gusion.bnk"),
            analyzed.files.map { it.relativePath }
        )
    }

    @Test
    fun `listRelativePathsFromZip strips wrapper prefix before known MLBB folder`() {
        val zipBytes = buildZipBytes(
            mapOf(
                "MySkinPack/Art/android/model.unity3d" to "1".toByteArray(),
                "MySkinPack/UI/android/icon.png" to "2".toByteArray(),
                "__MACOSX/MySkinPack/._icon.png" to "junk".toByteArray()
            )
        )

        val paths = ZipStructureAnalyzer.listRelativePathsFromZip(ByteArrayInputStream(zipBytes))
        assertEquals(
            setOf("art/android/model.unity3d", "ui/android/icon.png"),
            paths
        )
    }

    @Test
    fun `listRelativePathsFromZip handles assets root directly`() {
        val zipBytes = buildZipBytes(
            mapOf(
                "assets/Document/android/config.bytes" to "cfg".toByteArray(),
                "assets/Scenes/android/map.unity3d" to "scn".toByteArray()
            )
        )

        val paths = ZipStructureAnalyzer.listRelativePathsFromZip(ByteArrayInputStream(zipBytes))
        assertTrue(paths.contains("document/android/config.bytes"))
        assertTrue(paths.contains("scenes/android/map.unity3d"))
        assertEquals(2, paths.size)
    }
}
