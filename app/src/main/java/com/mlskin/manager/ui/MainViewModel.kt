package com.mlskin.manager.ui

import android.app.Application
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.mlskin.manager.BuildConfig
import com.mlskin.manager.core.LocalSkinGenerator
import com.mlskin.manager.core.RootShell
import com.mlskin.manager.core.ShizukuBackend
import com.mlskin.manager.core.SkinInstallerEngine
import com.mlskin.manager.core.UpdateCheckResult
import com.mlskin.manager.core.UpdateChecker
import com.mlskin.manager.core.ZipStructureAnalyzer
import com.mlskin.manager.data.AcquisitionMode
import com.mlskin.manager.data.AppSettings
import com.mlskin.manager.data.AppUpdateInfo
import com.mlskin.manager.data.AssetLayerSummary
import com.mlskin.manager.data.ExecutionBackend
import com.mlskin.manager.data.InstalledSkinRecord
import com.mlskin.manager.data.LocalSkinRecipe
import com.mlskin.manager.data.QueueItem
import com.mlskin.manager.data.QueueItemStatus
import com.mlskin.manager.data.RootCheckResult
import com.mlskin.manager.data.StorageRepository
import com.mlskin.manager.data.ZipInspectionReport
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

data class MainUiState(
    val rootStatus: RootCheckResult? = null,
    val isCheckingRoot: Boolean = true,
    val settings: AppSettings = AppSettings(),
    val queue: List<QueueItem> = emptyList(),
    val isInstalling: Boolean = false,
    val history: List<InstalledSkinRecord> = emptyList(),
    val savedRecipes: List<LocalSkinRecipe> = emptyList(),
    val scannedRecipes: List<LocalSkinRecipe> = emptyList(),
    val isScanningLocal: Boolean = false,
    val isInspectingZip: Boolean = false,
    val lastInspectionReport: ZipInspectionReport? = null,
    val localSearchQuery: String = "",
    val isRestoring: Boolean = false,
    val restoreProgressText: String? = null,
    val backupSizeBytes: Long = 0L,
    val availableUpdate: AppUpdateInfo? = null,
    val isCheckingUpdate: Boolean = false,
    val isDownloadingUpdate: Boolean = false,
    val updateDownloadProgress: Float = 0f,
    val updateDownloadedBytes: Long = 0L,
    val updateTotalBytes: Long = 0L,
    val updateDownloadError: String? = null,
    val snackbarMessage: String? = null
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = StorageRepository(application.applicationContext)
    private val engine = SkinInstallerEngine(application.applicationContext, repository)
    private var updateDownloadJob: Job? = null

    private val _uiState = MutableStateFlow(MainUiState())
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    init {
        loadInitialData()
    }

    private fun loadInitialData() {
        viewModelScope.launch {
            val settings = repository.loadSettings()
            val history = repository.loadHistory()
            val savedRecipes = repository.loadLocalRecipes()
            val backupSize = repository.calculateBackupSizeBytes()
            _uiState.update {
                it.copy(
                    settings = settings,
                    history = history,
                    savedRecipes = savedRecipes,
                    backupSizeBytes = backupSize
                )
            }
            refreshRootStatus()
            checkForUpdates(silent = true)
        }
    }

    fun checkForUpdates(silent: Boolean = false) {
        if (_uiState.value.isCheckingUpdate) return
        viewModelScope.launch {
            _uiState.update { it.copy(isCheckingUpdate = true) }
            when (val result = UpdateChecker.checkLatestRelease(BuildConfig.VERSION_NAME)) {
                is UpdateCheckResult.UpdateAvailable -> {
                    _uiState.update {
                        it.copy(
                            isCheckingUpdate = false,
                            availableUpdate = result.info
                        )
                    }
                }
                is UpdateCheckResult.UpToDate -> {
                    _uiState.update {
                        it.copy(
                            isCheckingUpdate = false,
                            snackbarMessage = if (!silent) {
                                "Aplikasi sudah versi terbaru (v${result.currentVersion})"
                            } else {
                                it.snackbarMessage
                            }
                        )
                    }
                }
                is UpdateCheckResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isCheckingUpdate = false,
                            snackbarMessage = if (!silent) result.message else it.snackbarMessage
                        )
                    }
                }
            }
        }
    }

    fun dismissUpdateDialog() {
        cancelUpdateDownload()
        _uiState.update {
            it.copy(
                availableUpdate = null,
                updateDownloadError = null
            )
        }
    }

    fun startUpdateDownload(onApkReady: (File) -> Unit) {
        val info = _uiState.value.availableUpdate ?: return
        if (_uiState.value.isDownloadingUpdate) return

        val downloadUrl = info.apkDownloadUrl.ifBlank {
            UpdateChecker.buildDirectApkUrl(info.versionName)
        }
        val updatesDir = File(getApplication<Application>().cacheDir, "updates")
        val destFile = File(updatesDir, "ScriptManager-v${info.versionName}.apk")

        updateDownloadJob?.cancel()
        updateDownloadJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isDownloadingUpdate = true,
                    updateDownloadProgress = 0f,
                    updateDownloadedBytes = 0L,
                    updateTotalBytes = info.apkSizeBytes,
                    updateDownloadError = null
                )
            }

            val result = UpdateChecker.downloadApk(
                downloadUrl = downloadUrl,
                destFile = destFile,
                currentVersion = BuildConfig.VERSION_NAME
            ) { downloaded, total ->
                val effectiveTotal = if (total > 0L) total else info.apkSizeBytes
                val progress = if (effectiveTotal > 0L) {
                    (downloaded.toFloat() / effectiveTotal.toFloat()).coerceIn(0f, 1f)
                } else {
                    0f
                }
                _uiState.update {
                    it.copy(
                        updateDownloadedBytes = downloaded,
                        updateTotalBytes = effectiveTotal,
                        updateDownloadProgress = progress
                    )
                }
            }

            if (result.isSuccess) {
                val apkFile = result.getOrThrow()
                _uiState.update {
                    it.copy(
                        isDownloadingUpdate = false,
                        updateDownloadProgress = 1f,
                        availableUpdate = null,
                        updateDownloadError = null
                    )
                }
                onApkReady(apkFile)
            } else {
                val err = result.exceptionOrNull()
                if (err is kotlinx.coroutines.CancellationException) return@launch
                _uiState.update {
                    it.copy(
                        isDownloadingUpdate = false,
                        updateDownloadError = "Gagal mengunduh otomatis (${err?.message ?: "server bermasalah"}). Coba lagi atau unduh manual lewat GitHub."
                    )
                }
            }
        }
    }

    fun cancelUpdateDownload() {
        updateDownloadJob?.cancel()
        updateDownloadJob = null
        _uiState.update {
            it.copy(
                isDownloadingUpdate = false,
                updateDownloadProgress = 0f,
                updateDownloadedBytes = 0L,
                updateTotalBytes = 0L
            )
        }
    }

    fun refreshRootStatus() {
        viewModelScope.launch {
            _uiState.update { it.copy(isCheckingRoot = true) }
            val currentSettings = _uiState.value.settings
            val result = when (currentSettings.executionBackend) {
                ExecutionBackend.SHIZUKU -> ShizukuBackend.checkShizukuAndTarget(
                    context = getApplication<Application>().applicationContext,
                    targetPath = currentSettings.targetAssetsPath
                )
                ExecutionBackend.ROOT -> RootShell.checkRootAndTarget(
                    targetPath = currentSettings.targetAssetsPath,
                    useGlobalMountNamespace = currentSettings.useGlobalMountNamespace
                )
            }
            _uiState.update {
                it.copy(
                    rootStatus = result,
                    isCheckingRoot = false
                )
            }
        }
    }

    fun selectExecutionBackend(backend: ExecutionBackend) {
        viewModelScope.launch {
            val updated = _uiState.value.settings.copy(executionBackend = backend)
            repository.saveSettings(updated)
            _uiState.update {
                it.copy(
                    settings = updated,
                    snackbarMessage = "Mode eksekusi diubah ke ${backend.label}"
                )
            }
            refreshRootStatus()
        }
    }

    fun selectAcquisitionMode(mode: AcquisitionMode) {
        viewModelScope.launch {
            val updated = _uiState.value.settings.copy(preferredAcquisitionMode = mode)
            repository.saveSettings(updated)
            _uiState.update { it.copy(settings = updated) }
        }
    }

    fun toggleSkipUiFolder(enabled: Boolean) {
        viewModelScope.launch {
            val updated = _uiState.value.settings.copy(skipUiFolder = enabled)
            repository.saveSettings(updated)
            _uiState.update {
                it.copy(
                    settings = updated,
                    snackbarMessage = if (enabled) {
                        "Proteksi icon aktif: folder UI/ di dalam script akan dilewati."
                    } else {
                        "Proteksi folder UI/ dinonaktifkan."
                    }
                )
            }
        }
    }

    fun onLocalSearchQueryChange(query: String) {
        _uiState.update { it.copy(localSearchQuery = query) }
    }

    fun dismissInspectionReport() {
        _uiState.update { it.copy(lastInspectionReport = null) }
    }

    fun scanLocalMlbbSkins() {
        val state = _uiState.value
        if (state.isScanningLocal) return
        if (state.rootStatus?.isRooted != true) {
            showMessage("Aktifkan akses ${state.settings.executionBackend.label} terlebih dahulu.")
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isScanningLocal = true) }
            val res = LocalSkinGenerator.scanDeviceMlbbVariants(
                context = getApplication<Application>().applicationContext,
                settings = state.settings
            )
            if (res.isSuccess) {
                val found = res.getOrThrow()
                _uiState.update {
                    it.copy(
                        isScanningLocal = false,
                        scannedRecipes = found,
                        snackbarMessage = if (found.isEmpty()) {
                            "Tidak ditemukan pasangan varian skin yang cocok di folder Art/Audio MLBB."
                        } else {
                            "Ditemukan ${found.size} varian skin lokal siap rakit!"
                        }
                    )
                }
            } else {
                _uiState.update {
                    it.copy(
                        isScanningLocal = false,
                        snackbarMessage = res.exceptionOrNull()?.message ?: "Gagal memindai data MLBB"
                    )
                }
            }
        }
    }

    fun inspectZipAndBuildRecipe(uri: Uri, explicitName: String? = null) {
        val state = _uiState.value
        if (state.isInspectingZip) return
        if (state.rootStatus?.isRooted != true) {
            showMessage("Aktifkan akses ${state.settings.executionBackend.label} untuk mencocokkan hash dengan MLBB.")
            return
        }
        val resolvedName = explicitName ?: resolveFileName(uri)
        viewModelScope.launch {
            _uiState.update { it.copy(isInspectingZip = true, lastInspectionReport = null) }
            val res = LocalSkinGenerator.inspectAndConvertZip(
                context = getApplication<Application>().applicationContext,
                uri = uri,
                fileName = resolvedName,
                repository = repository,
                settings = state.settings
            )
            if (res.isSuccess) {
                val (report, recipe) = res.getOrThrow()
                val updatedRecipes = if (recipe != null) {
                    repository.upsertLocalRecipe(recipe)
                } else {
                    repository.loadLocalRecipes()
                }
                _uiState.update {
                    it.copy(
                        isInspectingZip = false,
                        savedRecipes = updatedRecipes,
                        lastInspectionReport = report,
                        snackbarMessage = if (recipe != null) {
                            "Resep lokal dibuat (${recipe.swaps.size} file cocok dari MLBB)!"
                        } else {
                            "Tidak ada file yang identik dengan data MLBB lokal saat ini."
                        }
                    )
                }
            } else {
                _uiState.update {
                    it.copy(
                        isInspectingZip = false,
                        snackbarMessage = res.exceptionOrNull()?.message ?: "Gagal menginspeksi ZIP"
                    )
                }
            }
        }
    }

    fun inspectLocalZipPath(filePath: String, displayName: String) {
        val file = File(filePath)
        if (!file.exists()) {
            showMessage("File tidak ditemukan: $displayName")
            return
        }
        selectAcquisitionMode(AcquisitionMode.LOCAL_GENERATOR)
        inspectZipAndBuildRecipe(Uri.fromFile(file), displayName)
    }

    fun saveScannedRecipe(recipe: LocalSkinRecipe) {
        viewModelScope.launch {
            val updated = repository.upsertLocalRecipe(recipe)
            _uiState.update {
                it.copy(
                    savedRecipes = updated,
                    snackbarMessage = "Resep \"${recipe.displayName}\" disimpan ke koleksi lokal."
                )
            }
        }
    }

    fun deleteSavedRecipe(recipeId: String) {
        viewModelScope.launch {
            val updated = repository.removeLocalRecipe(recipeId)
            _uiState.update {
                it.copy(
                    savedRecipes = updated,
                    snackbarMessage = "Resep lokal dihapus."
                )
            }
        }
    }

    fun installLocalRecipe(recipe: LocalSkinRecipe) {
        val state = _uiState.value
        if (state.isInstalling || state.isRestoring) return
        if (state.rootStatus?.isRooted != true) {
            showMessage("Akses ${state.settings.executionBackend.label} belum siap.")
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isInstalling = true) }
            val result = runCatching {
                engine.installLocalRecipe(recipe, _uiState.value.settings)
            }
            val updatedHistory = repository.loadHistory()
            val backupSize = repository.calculateBackupSizeBytes()
            _uiState.update {
                it.copy(
                    isInstalling = false,
                    history = updatedHistory,
                    backupSizeBytes = backupSize,
                    snackbarMessage = if (result.isSuccess) {
                        "Skin lokal \"${recipe.displayName}\" berhasil dipasang!"
                    } else {
                        "Gagal memasang resep lokal: ${result.exceptionOrNull()?.message}"
                    }
                )
            }
        }
    }

    fun addZipFiles(uris: List<Uri>) {
        if (uris.isEmpty()) return
        val existingUris = _uiState.value.queue.map { it.uri }.toSet()
        val newItems = uris.filterNot { it in existingUris }.map { uri ->
            QueueItem(
                id = UUID.randomUUID().toString(),
                uri = uri,
                fileName = resolveFileName(uri)
            )
        }
        if (newItems.isEmpty()) {
            showMessage("File yang dipilih sudah ada di antrean.")
            return
        }
        _uiState.update { it.copy(queue = it.queue + newItems) }
        checkConflictsForItems(newItems)
    }

    fun addLocalZipFile(filePath: String, displayName: String) {
        val file = File(filePath)
        if (!file.exists()) {
            showMessage("File tidak ditemukan: $displayName")
            return
        }
        val uri = Uri.fromFile(file)
        if (_uiState.value.queue.any { it.uri == uri }) {
            showMessage("$displayName sudah ada di antrean pasang.")
            return
        }
        val item = QueueItem(
            id = UUID.randomUUID().toString(),
            uri = uri,
            fileName = displayName
        )
        _uiState.update {
            it.copy(
                queue = it.queue + item,
                snackbarMessage = "$displayName ditambahkan ke antrean pasang!"
            )
        }
        checkConflictsForItems(listOf(item))
    }

    private fun checkConflictsForItems(items: List<QueueItem>) {
        if (items.isEmpty()) return
        val activeHistory = _uiState.value.history

        viewModelScope.launch {
            val resolver = getApplication<Application>().contentResolver
            val historyIndex = activeHistory.map { record ->
                record.displayName to record.files.map { it.relativePath.lowercase() }.toHashSet()
            }

            for (item in items) {
                val inspected = withContext(Dispatchers.IO) {
                    runCatching {
                        resolver.openInputStream(item.uri)?.use { stream ->
                            val zipPaths = ZipStructureAnalyzer.listRelativePathsFromZip(stream)
                            if (zipPaths.isEmpty()) return@use (emptyList<String>() to null)
                            val summary = AssetLayerSummary.fromPaths(zipPaths)
                            val conflicts = historyIndex.mapNotNull { (skinName, existingPaths) ->
                                val overlap = zipPaths.count { it in existingPaths }
                                if (overlap > 0) "$skinName ($overlap file)" else null
                            }
                            conflicts to summary
                        } ?: (emptyList<String>() to null)
                    }.getOrDefault(emptyList<String>() to null)
                }
                val (conflicts, summary) = inspected
                if (conflicts.isNotEmpty() || summary != null) {
                    updateQueueItem(item.id) { current ->
                        current.copy(
                            conflictingSkins = if (conflicts.isNotEmpty()) conflicts else current.conflictingSkins,
                            layerSummary = summary ?: current.layerSummary,
                            fileCount = summary?.totalCount ?: current.fileCount
                        )
                    }
                }
            }
        }
    }

    fun removeQueueItem(id: String) {
        if (_uiState.value.isInstalling) return
        _uiState.update { state ->
            state.copy(queue = state.queue.filterNot { it.id == id })
        }
    }

    fun clearQueue() {
        if (_uiState.value.isInstalling) return
        _uiState.update { it.copy(queue = emptyList()) }
    }

    fun startBatchInstall() {
        val state = _uiState.value
        if (state.isInstalling) return

        val pendingItems = state.queue.filter {
            it.status == QueueItemStatus.PENDING || it.status == QueueItemStatus.FAILED
        }
        if (pendingItems.isEmpty()) {
            showMessage("Tidak ada file ZIP yang perlu dipasang.")
            return
        }

        if (state.rootStatus?.isRooted != true) {
            showMessage("Akses root belum aktif. Ketuk 'Cek Ulang' dan izinkan akses root.")
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isInstalling = true) }
            val settings = _uiState.value.settings
            var successCount = 0
            var failCount = 0

            for (item in pendingItems) {
                try {
                    engine.installZip(
                        uri = item.uri,
                        fileName = item.fileName,
                        settings = settings
                    ) { status, detectedLabel, fileCount, detail ->
                        updateQueueItem(item.id) { current ->
                            current.copy(
                                status = status,
                                detectedStructure = detectedLabel ?: current.detectedStructure,
                                fileCount = if (fileCount > 0) fileCount else current.fileCount,
                                message = detail
                            )
                        }
                    }
                    successCount++
                } catch (e: Exception) {
                    failCount++
                    updateQueueItem(item.id) { current ->
                        current.copy(
                            status = QueueItemStatus.FAILED,
                            message = e.message ?: "Terjadi kesalahan saat memasang skin"
                        )
                    }
                }
            }

            val updatedHistory = repository.loadHistory()
            val backupSize = repository.calculateBackupSizeBytes()
            val summary = when {
                failCount == 0 -> "$successCount skin berhasil dipasang!"
                successCount == 0 -> "Gagal memasang $failCount skin."
                else -> "$successCount berhasil, $failCount gagal."
            }

            _uiState.update {
                it.copy(
                    isInstalling = false,
                    history = updatedHistory,
                    backupSizeBytes = backupSize,
                    snackbarMessage = summary
                )
            }
        }
    }

    fun restoreSkin(record: InstalledSkinRecord) {
        if (_uiState.value.isRestoring || _uiState.value.isInstalling) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isRestoring = true,
                    restoreProgressText = "Me-restore ${record.displayName}..."
                )
            }
            val result = engine.restoreSkin(record, _uiState.value.settings)
            val updatedHistory = repository.loadHistory()
            val backupSize = repository.calculateBackupSizeBytes()
            _uiState.update {
                it.copy(
                    isRestoring = false,
                    restoreProgressText = null,
                    history = updatedHistory,
                    backupSizeBytes = backupSize,
                    snackbarMessage = if (result.isSuccess) {
                        "Berhasil me-restore ${record.displayName}"
                    } else {
                        "Gagal restore: ${result.exceptionOrNull()?.message}"
                    }
                )
            }
        }
    }

    fun deleteSkinBackup(record: InstalledSkinRecord) {
        if (_uiState.value.isRestoring || _uiState.value.isInstalling) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isRestoring = true,
                    restoreProgressText = "Menghapus file backup ${record.displayName}..."
                )
            }
            val result = engine.deleteBackupOnly(record, _uiState.value.settings)
            val updatedHistory = repository.loadHistory()
            val backupSize = repository.calculateBackupSizeBytes()
            _uiState.update {
                it.copy(
                    isRestoring = false,
                    restoreProgressText = null,
                    history = updatedHistory,
                    backupSizeBytes = backupSize,
                    snackbarMessage = if (result.isSuccess) {
                        "File backup ${record.displayName} dihapus. Skin tetap terpasang."
                    } else {
                        "Gagal menghapus backup: ${result.exceptionOrNull()?.message}"
                    }
                )
            }
        }
    }

    fun deleteAllBackups() {
        if (_uiState.value.isRestoring || _uiState.value.isInstalling) return
        if (_uiState.value.history.none { it.hasBackup } && _uiState.value.backupSizeBytes <= 0L) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isRestoring = true,
                    restoreProgressText = "Menghapus semua file backup..."
                )
            }
            val result = engine.deleteAllBackupsOnly(_uiState.value.settings)
            val updatedHistory = repository.loadHistory()
            val backupSize = repository.calculateBackupSizeBytes()
            _uiState.update {
                it.copy(
                    isRestoring = false,
                    restoreProgressText = null,
                    history = updatedHistory,
                    backupSizeBytes = backupSize,
                    snackbarMessage = if (result.isSuccess) {
                        "Semua (${result.getOrDefault(0)}) file backup dihapus. Skin tetap terpasang."
                    } else {
                        "Gagal menghapus backup: ${result.exceptionOrNull()?.message}"
                    }
                )
            }
        }
    }

    fun restoreAllSkins() {
        if (_uiState.value.isRestoring || _uiState.value.isInstalling) return
        if (_uiState.value.history.isEmpty()) return

        viewModelScope.launch {
            _uiState.update {
                it.copy(isRestoring = true, restoreProgressText = "Menyiapkan restore semua skin...")
            }
            val result = engine.restoreAll(_uiState.value.settings) { current, total, name ->
                _uiState.update {
                    it.copy(restoreProgressText = "Me-restore ($current/$total): $name")
                }
            }
            val updatedHistory = repository.loadHistory()
            val backupSize = repository.calculateBackupSizeBytes()
            _uiState.update {
                it.copy(
                    isRestoring = false,
                    restoreProgressText = null,
                    history = updatedHistory,
                    backupSizeBytes = backupSize,
                    snackbarMessage = if (result.isSuccess) {
                        "Semua (${result.getOrDefault(0)}) skin berhasil di-restore ke file asli!"
                    } else {
                        "Gagal restore semua: ${result.exceptionOrNull()?.message}"
                    }
                )
            }
        }
    }

    fun updateTargetPath(newPath: String) {
        val cleaned = newPath.trim().trimEnd('/')
        if (cleaned.isEmpty()) return
        viewModelScope.launch {
            val updated = _uiState.value.settings.copy(targetAssetsPath = cleaned)
            repository.saveSettings(updated)
            _uiState.update { it.copy(settings = updated, snackbarMessage = "Path target diperbarui") }
            refreshRootStatus()
        }
    }

    fun toggleAutoBackup(enabled: Boolean) {
        viewModelScope.launch {
            val updated = _uiState.value.settings.copy(autoBackup = enabled)
            repository.saveSettings(updated)
            _uiState.update { it.copy(settings = updated) }
        }
    }

    fun toggleGlobalMountNamespace(enabled: Boolean) {
        viewModelScope.launch {
            val updated = _uiState.value.settings.copy(useGlobalMountNamespace = enabled)
            repository.saveSettings(updated)
            _uiState.update { it.copy(settings = updated) }
            refreshRootStatus()
        }
    }

    fun installApkWithRootFallback(apkFile: File, onFallbackIntent: (File) -> Unit) {
        val currentSettings = _uiState.value.settings
        val canSilentRoot = currentSettings.silentRootUpdateInstall &&
            _uiState.value.rootStatus?.isRooted == true

        if (!canSilentRoot) {
            onFallbackIntent(apkFile)
            return
        }

        viewModelScope.launch {
            showMessage("Memasang pembaruan via Root...")
            val result = RootShell.installApkSilent(
                apkFilePath = apkFile.absolutePath,
                useGlobalMountNamespace = currentSettings.useGlobalMountNamespace
            )
            if (result.isSuccess) {
                showMessage("Pembaruan berhasil dipasang via Root!")
            } else {
                showMessage("Install via Root gagal, membuka installer Android...")
                onFallbackIntent(apkFile)
            }
        }
    }

    fun toggleMirrorDownloads(enabled: Boolean) {
        viewModelScope.launch {
            val updated = _uiState.value.settings.copy(mirrorDownloadsToPublic = enabled)
            repository.saveSettings(updated)
            _uiState.update { it.copy(settings = updated) }
        }
    }

    fun toggleAutoQueueAfterDownload(enabled: Boolean) {
        viewModelScope.launch {
            val updated = _uiState.value.settings.copy(autoQueueAfterDownload = enabled)
            repository.saveSettings(updated)
            _uiState.update { it.copy(settings = updated) }
        }
    }

    fun toggleSilentRootUpdate(enabled: Boolean) {
        viewModelScope.launch {
            val updated = _uiState.value.settings.copy(silentRootUpdateInstall = enabled)
            repository.saveSettings(updated)
            _uiState.update { it.copy(settings = updated) }
        }
    }

    fun clearStagingCache() {
        viewModelScope.launch {
            repository.clearStagingCache()
            showMessage("Cache sementara dibersihkan.")
        }
    }

    fun consumeSnackbar() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }

    private fun showMessage(msg: String) {
        _uiState.update { it.copy(snackbarMessage = msg) }
    }

    private fun updateQueueItem(id: String, transform: (QueueItem) -> QueueItem) {
        _uiState.update { state ->
            state.copy(
                queue = state.queue.map { if (it.id == id) transform(it) else it }
            )
        }
    }

    private fun resolveFileName(uri: Uri): String {
        val resolver = getApplication<Application>().contentResolver
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) {
                    val name = cursor.getString(idx)
                    if (!name.isNullOrBlank()) return name
                }
            }
        }
        return uri.lastPathSegment?.substringAfterLast('/') ?: "skin_${System.currentTimeMillis()}.zip"
    }
}
