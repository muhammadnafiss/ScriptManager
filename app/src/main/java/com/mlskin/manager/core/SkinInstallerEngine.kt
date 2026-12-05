package com.mlskin.manager.core

import android.content.Context
import android.net.Uri
import com.mlskin.manager.data.AppSettings
import com.mlskin.manager.data.InstalledFileEntry
import com.mlskin.manager.data.InstalledSkinRecord
import com.mlskin.manager.data.QueueItemStatus
import com.mlskin.manager.data.StorageRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

class SkinInstallerEngine(
    private val context: Context,
    private val repository: StorageRepository
) {

    suspend fun installZip(
        uri: Uri,
        fileName: String,
        settings: AppSettings,
        onStatusUpdate: (status: QueueItemStatus, detectedLabel: String?, fileCount: Int, detail: String?) -> Unit
    ): InstalledSkinRecord = withContext(Dispatchers.IO) {
        val skinId = UUID.randomUUID().toString()
        val jobDir = File(repository.stagingRootDir, skinId).apply { mkdirs() }
        val extractedDir = File(jobDir, "extracted").apply { mkdirs() }
        val targetBase = settings.targetAssetsPath.trimEnd('/')

        try {
            // 1. Extract ZIP into private cache
            onStatusUpdate(QueueItemStatus.EXTRACTING, null, 0, "Mengekstrak file ZIP...")
            context.contentResolver.openInputStream(uri)?.use { input ->
                ZipStructureAnalyzer.extractZip(input, extractedDir)
            } ?: throw IllegalStateException("Tidak dapat membuka file: $fileName")

            // 2. Smart-detect MLBB assets structure
            val analyzed = ZipStructureAnalyzer.analyzeExtractedDir(extractedDir)
            onStatusUpdate(
                QueueItemStatus.EXTRACTING,
                analyzed.detectedLabel,
                analyzed.files.size,
                "Ditemukan ${analyzed.files.size} file (${analyzed.detectedLabel})"
            )

            // 3. Check which files already exist in target & auto-backup if enabled
            val backupDir = repository.getBackupDirForSkin(skinId)
            val existingIndices = checkExistingFiles(
                targetBase = targetBase,
                files = analyzed.files,
                useGlobalMount = settings.useGlobalMountNamespace
            )

            val installedEntries = mutableListOf<InstalledFileEntry>()

            if (settings.autoBackup && existingIndices.isNotEmpty()) {
                onStatusUpdate(
                    QueueItemStatus.BACKING_UP,
                    analyzed.detectedLabel,
                    analyzed.files.size,
                    "Mem-backup ${existingIndices.size} file asli..."
                )
                backupDir.mkdirs()

                val backupScript = StringBuilder()
                backupScript.appendLine("set -e")
                existingIndices.forEach { idx ->
                    val entry = analyzed.files[idx]
                    val srcTarget = "$targetBase/${entry.relativePath}"
                    val dstBackup = File(backupDir, entry.relativePath).absolutePath
                    val dstParent = File(dstBackup).parent ?: backupDir.absolutePath
                    backupScript.appendLine("mkdir -p ${RootShell.quote(dstParent)}")
                    backupScript.appendLine("cp -f ${RootShell.quote(srcTarget)} ${RootShell.quote(dstBackup)}")
                }
                // Make backup readable/deletable by app UID as well
                backupScript.appendLine("chmod -R a+rwX ${RootShell.quote(backupDir.absolutePath)}")

                val backupRes = RootShell.exec(backupScript.toString(), settings.useGlobalMountNamespace)
                if (!backupRes.isSuccess) {
                    throw IllegalStateException("Gagal membuat backup: ${backupRes.stderr.ifBlank { "Exit ${backupRes.exitCode}" }}")
                }
            }

            // Build file entry metadata
            analyzed.files.forEachIndexed { idx, extractedFile ->
                val existed = idx in existingIndices
                installedEntries.add(
                    InstalledFileEntry(
                        relativePath = extractedFile.relativePath,
                        existedBefore = existed,
                        backupRelativePath = if (existed && settings.autoBackup) extractedFile.relativePath else null,
                        sizeBytes = extractedFile.file.length()
                    )
                )
            }

            // 4. Batch copy all extracted files into MLBB assets via a single su script
            onStatusUpdate(
                QueueItemStatus.INSTALLING,
                analyzed.detectedLabel,
                analyzed.files.size,
                "Menyalin ${analyzed.files.size} file ke assets MLBB..."
            )

            val installScript = StringBuilder()
            installScript.appendLine("set -e")
            analyzed.files.forEach { extractedFile ->
                val dstPath = "$targetBase/${extractedFile.relativePath}"
                val dstParent = dstPath.substringBeforeLast('/')
                installScript.appendLine("mkdir -p ${RootShell.quote(dstParent)}")
                installScript.appendLine(
                    "cp -f ${RootShell.quote(extractedFile.file.absolutePath)} ${RootShell.quote(dstPath)}"
                )
                installScript.appendLine("chmod 664 ${RootShell.quote(dstPath)} 2>/dev/null || true")
            }

            val copyRes = RootShell.exec(installScript.toString(), settings.useGlobalMountNamespace)
            if (!copyRes.isSuccess) {
                throw IllegalStateException(
                    "Gagal menyalin file ke MLBB: ${copyRes.stderr.ifBlank { "Exit ${copyRes.exitCode}" }}"
                )
            }

            // 5. Save installation record
            val cleanName = fileName
                .removeSuffix(".zip")
                .removeSuffix(".ZIP")
                .replace('_', ' ')
                .trim()
                .ifBlank { fileName }

            val record = InstalledSkinRecord(
                id = skinId,
                displayName = cleanName,
                sourceFileName = fileName,
                installedAtMillis = System.currentTimeMillis(),
                targetBasePath = targetBase,
                detectedRootLabel = analyzed.detectedLabel,
                hasBackup = settings.autoBackup && existingIndices.isNotEmpty(),
                totalFiles = installedEntries.size,
                totalBytes = analyzed.totalBytes,
                files = installedEntries
            )

            repository.addHistoryRecord(record)

            onStatusUpdate(
                QueueItemStatus.SUCCESS,
                analyzed.detectedLabel,
                analyzed.files.size,
                "Berhasil dipasang (${installedEntries.size} file)"
            )
            record
        } finally {
            jobDir.deleteRecursively()
        }
    }

    /**
     * Checks in one batched root call which files already exist at [targetBase].
     * Returns the set of matching indices from [files].
     */
    private suspend fun checkExistingFiles(
        targetBase: String,
        files: List<ExtractedFile>,
        useGlobalMount: Boolean
    ): Set<Int> {
        if (files.isEmpty()) return emptySet()
        val script = StringBuilder()
        files.forEachIndexed { idx, file ->
            val targetFile = "$targetBase/${file.relativePath}"
            script.appendLine("if [ -f ${RootShell.quote(targetFile)} ]; then echo $idx; fi")
        }
        val res = RootShell.exec(script.toString(), useGlobalMount)
        if (!res.isSuccess && res.stdout.isBlank()) return emptySet()

        return res.stdout
            .lineSequence()
            .mapNotNull { it.trim().toIntOrNull() }
            .toSet()
    }

    /**
     * Restores original backed-up files and deletes newly added files for [record].
     */
    suspend fun restoreSkin(
        record: InstalledSkinRecord,
        settings: AppSettings
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val backupDir = repository.getBackupDirForSkin(record.id)
            val targetBase = record.targetBasePath.trimEnd('/')
            val script = StringBuilder()
            script.appendLine("set -e")

            record.files.forEach { entry ->
                val targetFile = "$targetBase/${entry.relativePath}"
                if (entry.existedBefore && entry.backupRelativePath != null) {
                    val backupFile = File(backupDir, entry.backupRelativePath)
                    if (backupFile.exists()) {
                        val dstParent = targetFile.substringBeforeLast('/')
                        script.appendLine("mkdir -p ${RootShell.quote(dstParent)}")
                        script.appendLine("cp -f ${RootShell.quote(backupFile.absolutePath)} ${RootShell.quote(targetFile)}")
                        script.appendLine("chmod 664 ${RootShell.quote(targetFile)} 2>/dev/null || true")
                    }
                } else if (!entry.existedBefore) {
                    script.appendLine("rm -f ${RootShell.quote(targetFile)}")
                }
            }

            val res = RootShell.exec(script.toString(), settings.useGlobalMountNamespace)
            if (!res.isSuccess) {
                throw IllegalStateException("Gagal restore: ${res.stderr.ifBlank { "Exit ${res.exitCode}" }}")
            }

            // Clean up backup directory & history entry
            if (backupDir.exists()) {
                if (!backupDir.deleteRecursively()) {
                    RootShell.exec("rm -rf ${RootShell.quote(backupDir.absolutePath)}", settings.useGlobalMountNamespace)
                }
            }
            repository.removeHistoryRecord(record.id)
            Unit
        }
    }

    /**
     * Restores all installed skins in LIFO order (newest first) so original files
     * from the oldest overlapping backup are restored last.
     */
    suspend fun restoreAll(
        settings: AppSettings,
        onProgress: (current: Int, total: Int, skinName: String) -> Unit
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val history = repository.loadHistory()
            var restoredCount = 0
            history.forEachIndexed { index, record ->
                onProgress(index + 1, history.size, record.displayName)
                restoreSkin(record, settings).getOrThrow()
                restoredCount++
            }
            restoredCount
        }
    }
}
