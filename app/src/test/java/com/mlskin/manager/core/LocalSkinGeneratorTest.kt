package com.mlskin.manager.core

import com.mlskin.manager.data.AssetLayerSummary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalSkinGeneratorTest {

    @Test
    fun `groupScannedFilesIntoRecipes pairs skin slots to default slot and skips UI folder`() {
        val lines = listOf(
            "Art/android/gusion_skin01_battle.unity3d|1200000",
            "Art/android/gusion_skin01_effect.unity3d|600000",
            "Art/android/gusion_skin04_battle.unity3d|1850000",
            "Art/android/gusion_skin04_effect.unity3d|920000",
            "Audio/android/gusion_skin01_vo.bnk|300000",
            "Audio/android/gusion_skin04_vo.bnk|410000",
            "UI/android/gusion_skin01_icon.unity3d|50000",
            "UI/android/gusion_skin04_icon.unity3d|50000"
        )

        val recipes = LocalSkinGenerator.groupScannedFilesIntoRecipes(lines) { null }
        assertEquals(1, recipes.size)

        val recipe = recipes.first()
        assertEquals("Gusion", recipe.heroName)
        assertEquals(3, recipe.swaps.size)
        assertTrue(recipe.swaps.none { it.targetRelativePath.startsWith("UI/", ignoreCase = true) })

        val summary = recipe.layerSummary
        assertEquals(AssetLayerSummary(artCount = 2, audioCount = 1, uiCount = 0, otherCount = 0), summary)
    }

    @Test
    fun `UpdateChecker ignores prerelease beta tags and treats stable as newer than beta`() {
        assertTrue(UpdateChecker.isPrereleaseTag("v2.2.0-beta.1"))
        assertTrue(UpdateChecker.isPrereleaseTag("2.2.0-rc.2"))
        assertFalse(UpdateChecker.isPrereleaseTag("v2.2.0"))

        // Stable 2.2.0 is newer than 2.2.0-beta.1, while 2.1.3 is NOT newer than 2.2.0-beta.1
        assertTrue(UpdateChecker.isNewerVersion("2.2.0", "2.2.0-beta.1"))
        assertFalse(UpdateChecker.isNewerVersion("2.1.3", "2.2.0-beta.1"))
    }
}
