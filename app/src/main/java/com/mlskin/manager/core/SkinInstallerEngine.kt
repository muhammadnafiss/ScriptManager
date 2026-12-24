package com.mlskin.manager.core

import android.content.Context
import android.net.Uri
import com.mlskin.manager.data.AppSettings
import com.mlskin.manager.data.ExecutionBackend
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

    private suspend fun execPrivileged(script: String, settings: AppSettings): ShellResult {
        return when (settings.executionBackend) {
            ExecutionBackend.SHIZUKU -> ShizukuBackend.exec(context, script)
            ExecutionBackend.ROOT -> RootShell.exec(script, settings.useGlobalMountNamespace)
        }
    }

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
            val existingInfo = checkExistingFiles(
                targetBase = targetBase,
                files = analyzed.files,
                settings = settings
            )
            val existingIndices = existingInfo.keys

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
                val backupParents = LinkedHashSet<String>()
                existingIndices.forEach { idx ->
                    val entry = analyzed.files[idx]
                    val dstBackup = File(backupDir, entry.relativePath).absolutePath
                    backupParents.add(File(dstBackup).parent ?: backupDir.absolutePath)
                }
                backupParents.forEach { parent ->
                    backupScript.appendLine("mkdir -p ${RootShell.quote(parent)}")
                }
                existingIndices.forEach { idx ->
                    val entry = analyzed.files[idx]
                    val srcTarget = "$targetBase/${entry.relativePath}"
                    val dstBackup = File(backupDir, entry.relativePath).absolutePath
                    backupScript.appendLine("cp -f ${RootShell.quote(srcTarget)} ${RootShell.quote(dstBackup)}")
                }
                // Restrict backup access strictly to this app's UID (not world-readable/writable)
                val appUid = android.os.Process.myUid()
                backupScript.appendLine("chown -R $appUid:$appUid ${RootShell.quote(backupDir.absolutePath)} 2>/dev/null || true")
                backupScript.appendLine("chmod -R u+rwX,go-rwx ${RootShell.quote(backupDir.absolutePath)}")

                val backupRes = execPrivileged(backupScript.toString(), settings)
                if (!backupRes.isSuccess) {
                    cleanupBackupDir(backupDir, settings)
                    throw IllegalStateException("Gagal membuat backup: ${backupRes.stderr.ifBlank { "Exit ${backupRes.exitCode}" }}")
                }

                // Verify every backed-up file exists and is not truncated before modifying MLBB assets
                existingIndices.forEach { idx ->
                    val entry = analyzed.files[idx]
                    val dstBackup = File(backupDir, entry.relativePath)
                    val expectedSize = existingInfo[idx]
                    val valid = dstBackup.exists() && when {
                        expectedSize != null -> dstBackup.length() == expectedSize
                        else -> dstBackup.length() > 0L
                    }
                    if (!valid) {
                        cleanupBackupDir(backupDir, settings)
                        throw IllegalStateException(
                            "Verifikasi backup gagal untuk '${entry.relativePath}' (ukuran tidak sesuai atau file korup). Pemasangan dibatalkan demi keamanan data game."
                        )
                    }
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
                        sizeBytes = extractedFile.file.length(),
                        originalSizeBytes = existingInfo[idx]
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
            appendSafeCopyHelper(installScript)
            val installParents = LinkedHashSet<String>()
            analyzed.files.forEach { extractedFile ->
                val dstPath = "$targetBase/${extractedFile.relativePath}"
                installParents.add(dstPath.substringBeforeLast('/'))
            }
            installParents.forEach { parent ->
                installScript.appendLine("mkdir -p ${RootShell.quote(parent)}")
            }
            analyzed.files.forEach { extractedFile ->
                val dstPath = "$targetBase/${extractedFile.relativePath}"
                installScript.appendLine(
                    "_ml_copy ${RootShell.quote(extractedFile.file.absolutePath)} ${RootShell.quote(dstPath)}"
                )
            }

            val copyRes = execPrivileged(installScript.toString(), settings)
            if (!copyRes.isSuccess) {
                val rollbackNote = rollbackPartialInstall(
                    targetBase = targetBase,
                    backupDir = backupDir,
                    entries = installedEntries,
                    settings = settings
                )
                throw IllegalStateException(
                    "Gagal menyalin file ke MLBB: ${copyRes.stderr.ifBlank { "Exit ${copyRes.exitCode}" }}$rollbackNote"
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
     * Checks in one batched privileged call which files already exist at [targetBase]
     * along with their original byte sizes.
     * Fails loudly if the shell check fails or output is truncated so existing MLBB files
     * are never falsely marked as newly added (which would cause restore to delete them).
     */
    private suspend fun checkExistingFiles(
        targetBase: String,
        files: List<ExtractedFile>,
        settings: AppSettings
    ): Map<Int, Long?> {
        if (files.isEmpty()) return emptyMap()
        val sentinel = "__MLSKIN_CHECK_DONE__"
        val script = StringBuilder()
        files.forEachIndexed { idx, file ->
            val targetFile = "$targetBase/${file.relativePath}"
            val quoted = RootShell.quote(targetFile)
            script.appendLine("if [ -f $quoted ]; then _sz=\$(stat -c '%s' $quoted 2>/dev/null || echo -1); echo \"$idx:\$_sz\"; fi")
        }
        script.appendLine("echo $sentinel")

        val res = execPrivileged(script.toString(), settings)
        if (!res.isSuccess || !res.stdout.lineSequence().any { it.trim() == sentinel }) {
            val detail = res.stderr.ifBlank { "Exit ${res.exitCode} (output tidak lengkap)" }
            throw IllegalStateException("Gagal memeriksa file asli MLBB sebelum backup: $detail")
        }

        val result = LinkedHashMap<Int, Long?>()
        res.stdout.lineSequence().forEach { rawLine ->
            val line = rawLine.trim()
            if (line.isEmpty() || line == sentinel) return@forEach
            val parts = line.split(':', limit = 2)
            val idx = parts[0].toIntOrNull() ?: return@forEach
            val size = parts.getOrNull(1)?.toLongOrNull()?.takeIf { it >= 0L }
            result[idx] = size
        }
        return result
    }

    /**
     * Defines a shell helper that copies [src] to [dst] while preserving the original
     * owner/group (or parent directory owner for new files), readable mode, and SELinux context.
     */
    private fun appendSafeCopyHelper(script: StringBuilder) {
        script.appendLine("_ml_copy() {")
        script.appendLine("  _src=\"\$1\"")
        script.appendLine("  _dst=\"\$2\"")
        script.appendLine("  _dir=\$(dirname \"\$_dst\")")
        script.appendLine("  _owner=\"\"")
        script.appendLine("  if [ -e \"\$_dst\" ]; then")
        script.appendLine("    _owner=\$(stat -c '%u:%g' \"\$_dst\" 2>/dev/null || true)")
        script.appendLine("  elif [ -d \"\$_dir\" ]; then")
        script.appendLine("    _owner=\$(stat -c '%u:%g' \"\$_dir\" 2>/dev/null || true)")
        script.appendLine("  fi")
        script.appendLine("  cp -f \"\$_src\" \"\$_dst\"")
        script.appendLine("  if [ -n \"\$_owner\" ] && [ \"\$_owner\" != \"0:0\" ]; then")
        script.appendLine("    chown \"\$_owner\" \"\$_dst\" 2>/dev/null || true")
        script.appendLine("  fi")
        script.appendLine("  chmod 664 \"\$_dst\" 2>/dev/null || true")
        script.appendLine("  restorecon \"\$_dst\" 2>/dev/null || true")
        script.appendLine("}")
    }

    private fun isBackupFileValid(backupFile: File, entry: InstalledFileEntry): Boolean {
        if (!backupFile.exists()) return false
        val expected = entry.originalSizeBytes
        return if (expected != null) {
            backupFile.length() == expected
        } else {
            backupFile.length() > 0L
        }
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
            appendSafeCopyHelper(script)

            var invalidBackupCount = 0
            val restoreParents = LinkedHashSet<String>()
            record.files.forEach { entry ->
                if (entry.existedBefore && entry.backupRelativePath != null) {
                    val backupFile = File(backupDir, entry.backupRelativePath)
                    if (isBackupFileValid(backupFile, entry)) {
                        val targetFile = "$targetBase/${entry.relativePath}"
                        restoreParents.add(targetFile.substringBeforeLast('/'))
                    } else if (backupFile.exists()) {
                        invalidBackupCount++
                    }
                }
            }
            restoreParents.forEach { parent ->
                script.appendLine("mkdir -p ${RootShell.quote(parent)}")
            }

            record.files.forEach { entry ->
                val targetFile = "$targetBase/${entry.relativePath}"
                if (entry.existedBefore && entry.backupRelativePath != null) {
                    val backupFile = File(backupDir, entry.backupRelativePath)
                    if (isBackupFileValid(backupFile, entry)) {
                        script.appendLine("_ml_copy ${RootShell.quote(backupFile.absolutePath)} ${RootShell.quote(targetFile)}")
                    }
                } else if (!entry.existedBefore) {
                    script.appendLine("rm -f ${RootShell.quote(targetFile)}")
                }
            }

            val res = execPrivileged(script.toString(), settings)
            if (!res.isSuccess) {
                throw IllegalStateException("Gagal restore: ${res.stderr.ifBlank { "Exit ${res.exitCode}" }}")
            }

            if (invalidBackupCount > 0) {
                throw IllegalStateException(
                    "$invalidBackupCount file backup tidak valid/korup sehingga dilewati agar tidak merusak file game. Gunakan fitur Repair Resource di MLBB jika icon/asset hilang."
                )
            }

            // Clean up backup directory & history entry
            cleanupBackupDir(backupDir, settings)
            repository.removeHistoryRecord(record.id)
            Unit
        }
    }

    /**
     * Best-effort rollback when a batch install fails midway through copying files.
     * Restores backed-up originals and deletes any newly added files.
     */
    private suspend fun rollbackPartialInstall(
        targetBase: String,
        backupDir: File,
        entries: List<InstalledFileEntry>,
        settings: AppSettings
    ): String {
        val rollbackScript = StringBuilder()
        val restoreParents = LinkedHashSet<String>()
        entries.forEach { entry ->
            if (entry.existedBefore && entry.backupRelativePath != null) {
                val backupFile = File(backupDir, entry.backupRelativePath)
                if (isBackupFileValid(backupFile, entry)) {
                    restoreParents.add("$targetBase/${entry.relativePath}".substringBeforeLast('/'))
                }
            }
        }
        var hasCommands = false
        val bodyScript = StringBuilder()
        restoreParents.forEach { parent ->
            bodyScript.appendLine("mkdir -p ${RootShell.quote(parent)} 2>/dev/null || true")
        }
        entries.forEach { entry ->
            val targetFile = "$targetBase/${entry.relativePath}"
            if (entry.existedBefore && entry.backupRelativePath != null) {
                val backupFile = File(backupDir, entry.backupRelativePath)
                if (isBackupFileValid(backupFile, entry)) {
                    hasCommands = true
                    bodyScript.appendLine("_ml_copy ${RootShell.quote(backupFile.absolutePath)} ${RootShell.quote(targetFile)} 2>/dev/null || true")
                }
            } else if (!entry.existedBefore) {
                hasCommands = true
                bodyScript.appendLine("rm -f ${RootShell.quote(targetFile)} 2>/dev/null || true")
            }
        }

        if (hasCommands) {
            appendSafeCopyHelper(rollbackScript)
            rollbackScript.append(bodyScript)
        }
        val rollbackRes = if (hasCommands) {
            execPrivileged(rollbackScript.toString(), settings)
        } else {
            null
        }
        cleanupBackupDir(backupDir, settings)

        return when {
            rollbackRes == null -> ""
            rollbackRes.isSuccess -> " (rollback otomatis selesai)"
            else -> " (rollback otomatis sebagian gagal)"
        }
    }

    private suspend fun cleanupBackupDir(backupDir: File, settings: AppSettings) {
        if (backupDir.exists() && !backupDir.deleteRecursively()) {
            execPrivileged("rm -rf ${RootShell.quote(backupDir.absolutePath)}", settings)
        }
    }

    /**
     * Deletes only the saved backup/restore files for [record] without restoring MLBB files.
     * Keeps the installed skin active and updates its record so storage is freed.
     */
    suspend fun deleteBackupOnly(
        record: InstalledSkinRecord,
        settings: AppSettings
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val backupDir = repository.getBackupDirForSkin(record.id)
            cleanupBackupDir(backupDir, settings)
            val updated = record.copy(
                hasBackup = false,
                files = record.files.map { it.copy(backupRelativePath = null) }
            )
            repository.updateHistoryRecord(updated)
            Unit
        }
    }

    /**
     * Deletes all saved backup/restore files across all installed skins without restoring.
     */
    suspend fun deleteAllBackupsOnly(
        settings: AppSettings
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val history = repository.loadHistory()
            var clearedCount = 0
            val updatedList = history.map { record ->
                val backupDir = repository.getBackupDirForSkin(record.id)
                if (record.hasBackup || backupDir.exists()) {
                    cleanupBackupDir(backupDir, settings)
                    clearedCount++
                    record.copy(
                        hasBackup = false,
                        files = record.files.map { it.copy(backupRelativePath = null) }
                    )
                } else {
                    record
                }
            }
            repository.saveHistory(updatedList)
            clearedCount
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
