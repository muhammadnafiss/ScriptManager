package com.mlskin.manager.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

class StorageRepository(private val context: Context) {

    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val settingsFile: File
        get() = File(context.filesDir, "settings.json")

    private val historyFile: File
        get() = File(context.filesDir, "installed_skins.json")

    private val localRecipesFile: File
        get() = File(context.filesDir, "local_recipes.json")

    private val legacyBackupsRootDir: File
        get() = File(context.filesDir, "backups")

    val backupsRootDir: File
        get() = File(context.noBackupFilesDir, ".res_state").apply { mkdirs() }

    val stagingRootDir: File
        get() = File(context.cacheDir, "staging").apply { mkdirs() }

    suspend fun loadSettings(): AppSettings = withContext(Dispatchers.IO) {
        if (!settingsFile.exists()) return@withContext AppSettings()
        runCatching {
            json.decodeFromString<AppSettings>(settingsFile.readText())
        }.getOrDefault(AppSettings())
    }

    suspend fun saveSettings(settings: AppSettings) = withContext(Dispatchers.IO) {
        settingsFile.writeText(json.encodeToString(settings))
    }

    suspend fun loadHistory(): List<InstalledSkinRecord> = withContext(Dispatchers.IO) {
        if (!historyFile.exists()) return@withContext emptyList()
        runCatching {
            json.decodeFromString<List<InstalledSkinRecord>>(historyFile.readText())
        }.getOrDefault(emptyList())
    }

    suspend fun saveHistory(records: List<InstalledSkinRecord>) = withContext(Dispatchers.IO) {
        historyFile.writeText(json.encodeToString(records))
    }

    suspend fun addHistoryRecord(record: InstalledSkinRecord): List<InstalledSkinRecord> {
        val current = loadHistory().toMutableList()
        current.add(0, record)
        saveHistory(current)
        return current
    }

    suspend fun removeHistoryRecord(recordId: String): List<InstalledSkinRecord> {
        val updated = loadHistory().filterNot { it.id == recordId }
        saveHistory(updated)
        return updated
    }

    suspend fun updateHistoryRecord(updatedRecord: InstalledSkinRecord): List<InstalledSkinRecord> {
        val updated = loadHistory().map { if (it.id == updatedRecord.id) updatedRecord else it }
        saveHistory(updated)
        return updated
    }

    suspend fun loadLocalRecipes(): List<LocalSkinRecipe> = withContext(Dispatchers.IO) {
        if (!localRecipesFile.exists()) return@withContext emptyList()
        runCatching {
            json.decodeFromString<List<LocalSkinRecipe>>(localRecipesFile.readText())
        }.getOrDefault(emptyList())
    }

    suspend fun saveLocalRecipes(recipes: List<LocalSkinRecipe>) = withContext(Dispatchers.IO) {
        localRecipesFile.writeText(json.encodeToString(recipes))
    }

    suspend fun upsertLocalRecipe(recipe: LocalSkinRecipe): List<LocalSkinRecipe> {
        val current = loadLocalRecipes().toMutableList()
        val existingIdx = current.indexOfFirst {
            it.id == recipe.id || it.displayName.equals(recipe.displayName, ignoreCase = true)
        }
        if (existingIdx >= 0) {
            current[existingIdx] = recipe
        } else {
            current.add(0, recipe)
        }
        saveLocalRecipes(current)
        return current
    }

    suspend fun removeLocalRecipe(recipeId: String): List<LocalSkinRecipe> {
        val updated = loadLocalRecipes().filterNot { it.id == recipeId }
        saveLocalRecipes(updated)
        return updated
    }

    fun getBackupDirForSkin(skinId: String): File {
        val newDir = File(backupsRootDir, skinId)
        if (newDir.exists()) return newDir
        val legacyDir = File(legacyBackupsRootDir, skinId)
        return if (legacyDir.exists()) legacyDir else newDir
    }

    suspend fun calculateBackupSizeBytes(): Long = withContext(Dispatchers.IO) {
        val currentSize = backupsRootDir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
        val legacySize = if (legacyBackupsRootDir.exists()) {
            legacyBackupsRootDir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
        } else {
            0L
        }
        currentSize + legacySize
    }

    suspend fun clearStagingCache() = withContext(Dispatchers.IO) {
        stagingRootDir.deleteRecursively()
        stagingRootDir.mkdirs()
    }
}
