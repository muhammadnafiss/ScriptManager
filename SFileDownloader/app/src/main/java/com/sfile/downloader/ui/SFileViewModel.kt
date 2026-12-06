package com.sfile.downloader.ui

import android.app.Application
import android.app.DownloadManager
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.sfile.downloader.data.ActiveDownload
import com.sfile.downloader.data.DownloadedScript
import com.sfile.downloader.data.SFileDetail
import com.sfile.downloader.data.SFileItem
import com.sfile.downloader.data.SFileParser
import com.sfile.downloader.data.SFileRepository
import com.sfile.downloader.data.SFileSource
import com.sfile.downloader.data.SFileSourceCache
import com.sfile.downloader.data.SyncProgress
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class MainTab {
    BROWSE,
    SOURCES,
    DOWNLOADS
}

data class SFileUiState(
    val activeTab: MainTab = MainTab.BROWSE,
    val sources: List<SFileSource> = emptyList(),
    val activeSourceId: String = SFileRepository.DEFAULT_RYUU_ID,
    val allIndexedItems: List<SFileItem> = emptyList(),
    val pageItems: List<SFileItem> = emptyList(),
    val currentPage: Int = 1,
    val totalPages: Int = 1,
    val totalFilesRemote: Int = 0,
    val indexedPages: Int = 0,
    val lastSyncedAt: Long = 0L,
    val searchQuery: String = "",
    val selectedTag: String? = null,
    val isLoadingPage: Boolean = false,
    val isSyncing: Boolean = false,
    val syncProgress: SyncProgress? = null,
    val errorMessage: String? = null,
    val statusBanner: String? = null,
    // Detail modal
    val detailItem: SFileItem? = null,
    val detailData: SFileDetail? = null,
    val isLoadingDetail: Boolean = false,
    val detailError: String? = null,
    // WebView download modal
    val downloadWebViewItem: SFileItem? = null,
    // Downloaded scripts
    val activeDownloads: List<ActiveDownload> = emptyList(),
    val downloadedScripts: List<DownloadedScript> = emptyList()
) {
    val activeSource: SFileSource?
        get() = sources.firstOrNull { it.id == activeSourceId } ?: sources.firstOrNull()

    val isUsingIndexedPool: Boolean
        get() = allIndexedItems.size > pageItems.size || searchQuery.isNotBlank() || selectedTag != null

    val displayedItems: List<SFileItem>
        get() {
            val baseList = if (isUsingIndexedPool && allIndexedItems.isNotEmpty()) {
                allIndexedItems
            } else {
                pageItems
            }
            val queryTokens = buildList {
                if (!selectedTag.isNullOrBlank()) add(selectedTag.lowercase())
                searchQuery.trim().lowercase()
                    .split(Regex("\\s+"))
                    .filter { it.isNotBlank() }
                    .forEach { add(it) }
            }
            if (queryTokens.isEmpty()) return baseList
            return baseList.filter { item ->
                val haystack = "${item.title} ${item.size} ${item.iconType}".lowercase()
                queryTokens.all { token -> haystack.contains(token) }
            }
        }
}

class SFileViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = SFileRepository(application.applicationContext)

    private val _uiState = MutableStateFlow(SFileUiState())
    val uiState: StateFlow<SFileUiState> = _uiState.asStateFlow()

    private var syncJob: Job? = null
    private var downloadPollJob: Job? = null
    private var activeCache: SFileSourceCache? = null

    init {
        viewModelScope.launch {
            val sources = repository.loadSources()
            val defaultId = sources.firstOrNull()?.id ?: SFileRepository.DEFAULT_RYUU_ID
            _uiState.update { it.copy(sources = sources, activeSourceId = defaultId) }
            loadActiveSource(defaultId)
            refreshDownloads()
        }
    }

    fun selectTab(tab: MainTab) {
        _uiState.update { it.copy(activeTab = tab) }
        if (tab == MainTab.DOWNLOADS) {
            refreshDownloads()
        }
    }

    fun selectSource(sourceId: String) {
        if (sourceId == _uiState.value.activeSourceId) {
            _uiState.update { it.copy(activeTab = MainTab.BROWSE) }
            return
        }
        stopSync()
        _uiState.update {
            it.copy(
                activeSourceId = sourceId,
                activeTab = MainTab.BROWSE,
                searchQuery = "",
                selectedTag = null,
                currentPage = 1,
                errorMessage = null
            )
        }
        viewModelScope.launch {
            loadActiveSource(sourceId)
        }
    }

    private suspend fun loadActiveSource(sourceId: String) {
        val source = _uiState.value.sources.firstOrNull { it.id == sourceId } ?: return
        val cached = repository.loadSourceCache(sourceId)
        activeCache = cached

        if (cached != null && cached.items.isNotEmpty()) {
            _uiState.update {
                it.copy(
                    allIndexedItems = cached.items,
                    pageItems = cached.items.take(25),
                    currentPage = 1,
                    totalPages = maxOf(1, cached.totalPages),
                    totalFilesRemote = maxOf(cached.totalFiles, cached.items.size),
                    indexedPages = cached.indexedPages,
                    lastSyncedAt = cached.lastSyncedAt,
                    errorMessage = null
                )
            }
        } else {
            _uiState.update {
                it.copy(
                    allIndexedItems = emptyList(),
                    pageItems = emptyList(),
                    currentPage = 1,
                    totalPages = maxOf(1, source.totalPages),
                    totalFilesRemote = source.totalFiles,
                    indexedPages = 0,
                    lastSyncedAt = 0L
                )
            }
            loadPage(1)
        }
    }

    fun loadPage(page: Int) {
        val source = _uiState.value.activeSource ?: return
        val targetPage = page.coerceAtLeast(1)
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingPage = true, errorMessage = null) }
            runCatching {
                repository.fetchUserPage(source.baseUrl, targetPage)
            }.onSuccess { parsed ->
                val resolvedName = parsed.sourceName?.takeIf { it.isNotBlank() } ?: source.name
                updateSourceMeta(
                    sourceId = source.id,
                    name = resolvedName,
                    totalFiles = parsed.totalFiles,
                    totalPages = parsed.totalPages
                )
                val mergedItems = if (_uiState.value.allIndexedItems.isEmpty()) {
                    parsed.items
                } else {
                    val map = LinkedHashMap<String, SFileItem>()
                    _uiState.value.allIndexedItems.forEach { map[it.id] = it }
                    parsed.items.forEach { map.putIfAbsent(it.id, it) }
                    map.values.toList()
                }
                _uiState.update {
                    it.copy(
                        isLoadingPage = false,
                        pageItems = parsed.items,
                        allIndexedItems = mergedItems,
                        currentPage = parsed.currentPage,
                        totalPages = parsed.totalPages,
                        totalFilesRemote = parsed.totalFiles,
                        errorMessage = null
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isLoadingPage = false,
                        errorMessage = "Gagal memuat halaman $targetPage: ${err.message ?: "Periksa koneksi internet"}"
                    )
                }
            }
        }
    }

    fun startQuickUpdate() {
        val source = _uiState.value.activeSource ?: return
        if (_uiState.value.isSyncing) return

        syncJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isSyncing = true,
                    errorMessage = null,
                    statusBanner = null,
                    syncProgress = SyncProgress(0, 1, it.allIndexedItems.size, "Memeriksa update terbaru...")
                )
            }
            try {
                val updated = repository.syncLatestUpdates(
                    source = source,
                    existingCache = activeCache
                ) { progress ->
                    _uiState.update { it.copy(syncProgress = progress) }
                }
                applySyncedCache(source.id, updated, "Update selesai: ${updated.items.size} file tersimpan di indeks.")
            } catch (_: CancellationException) {
                _uiState.update {
                    it.copy(isSyncing = false, syncProgress = null, statusBanner = "Update dihentikan.")
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isSyncing = false,
                        syncProgress = null,
                        errorMessage = "Gagal update: ${e.message ?: "Koneksi bermasalah"}"
                    )
                }
            }
        }
    }

    fun startFullSync() {
        val source = _uiState.value.activeSource ?: return
        if (_uiState.value.isSyncing) return

        syncJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isSyncing = true,
                    errorMessage = null,
                    statusBanner = null,
                    syncProgress = SyncProgress(0, maxOf(1, it.totalPages), it.allIndexedItems.size, "Memulai sinkronisasi penuh...")
                )
            }
            try {
                val updated = repository.syncAllPages(
                    source = source,
                    existingCache = activeCache
                ) { progress ->
                    _uiState.update { it.copy(syncProgress = progress) }
                }
                applySyncedCache(
                    source.id,
                    updated,
                    "Sinkronisasi penuh selesai! ${updated.items.size} file siap dicari instan."
                )
            } catch (_: CancellationException) {
                val partial = repository.loadSourceCache(source.id)
                if (partial != null) {
                    applySyncedCache(
                        source.id,
                        partial,
                        "Sinkronisasi dihentikan. ${partial.items.size} file sudah tersimpan."
                    )
                } else {
                    _uiState.update {
                        it.copy(isSyncing = false, syncProgress = null, statusBanner = "Sinkronisasi dihentikan.")
                    }
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isSyncing = false,
                        syncProgress = null,
                        errorMessage = "Sinkronisasi terhenti: ${e.message ?: "Koneksi bermasalah"}"
                    )
                }
            }
        }
    }

    fun stopSync() {
        syncJob?.cancel()
        syncJob = null
    }

    private suspend fun applySyncedCache(sourceId: String, cache: SFileSourceCache, banner: String) {
        activeCache = cache
        updateSourceMeta(
            sourceId = sourceId,
            name = cache.sourceName.takeIf { it.isNotBlank() },
            totalFiles = cache.totalFiles,
            totalPages = cache.totalPages,
            indexedPages = cache.indexedPages,
            lastSyncedAt = cache.lastSyncedAt
        )
        _uiState.update {
            it.copy(
                isSyncing = false,
                syncProgress = null,
                allIndexedItems = cache.items,
                pageItems = cache.items.take(25),
                totalFilesRemote = cache.totalFiles,
                totalPages = cache.totalPages,
                indexedPages = cache.indexedPages,
                lastSyncedAt = cache.lastSyncedAt,
                statusBanner = banner,
                errorMessage = null
            )
        }
    }

    private suspend fun updateSourceMeta(
        sourceId: String,
        name: String? = null,
        totalFiles: Int? = null,
        totalPages: Int? = null,
        indexedPages: Int? = null,
        lastSyncedAt: Long? = null
    ) {
        val updatedList = _uiState.value.sources.map { src ->
            if (src.id == sourceId) {
                src.copy(
                    name = name ?: src.name,
                    totalFiles = totalFiles ?: src.totalFiles,
                    totalPages = totalPages ?: src.totalPages,
                    indexedPages = indexedPages ?: src.indexedPages,
                    lastSyncedAt = lastSyncedAt ?: src.lastSyncedAt
                )
            } else src
        }
        repository.saveSources(updatedList)
        _uiState.update { it.copy(sources = updatedList) }
    }

    fun onSearchQueryChange(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun onQuickTagSelect(tag: String?) {
        _uiState.update { current ->
            current.copy(selectedTag = if (current.selectedTag == tag) null else tag)
        }
    }

    fun clearBanner() {
        _uiState.update { it.copy(statusBanner = null, errorMessage = null) }
    }

    fun openFileDetail(item: SFileItem) {
        _uiState.update {
            it.copy(
                detailItem = item,
                detailData = null,
                isLoadingDetail = true,
                detailError = null
            )
        }
        viewModelScope.launch {
            runCatching {
                repository.fetchFileDetail(item)
            }.onSuccess { detail ->
                _uiState.update {
                    it.copy(detailData = detail, isLoadingDetail = false, detailError = null)
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isLoadingDetail = false,
                        detailError = "Gagal memuat detail: ${err.message ?: "Periksa koneksi"}"
                    )
                }
            }
        }
    }

    fun dismissFileDetail() {
        _uiState.update {
            it.copy(detailItem = null, detailData = null, isLoadingDetail = false, detailError = null)
        }
    }

    fun openInAppDownloader(item: SFileItem) {
        _uiState.update {
            it.copy(
                detailItem = null,
                detailData = null,
                downloadWebViewItem = item
            )
        }
    }

    fun dismissInAppDownloader() {
        _uiState.update { it.copy(downloadWebViewItem = null) }
    }

    fun onDownloadQueued(downloadId: Long, fileName: String) {
        val newActive = ActiveDownload(
            downloadId = downloadId,
            fileName = fileName,
            statusText = "Memulai unduhan..."
        )
        _uiState.update {
            it.copy(
                downloadWebViewItem = null,
                activeDownloads = listOf(newActive) + it.activeDownloads.filterNot { d -> d.downloadId == downloadId },
                statusBanner = "Download dimulai: $fileName (cek tab Unduhan untuk progress)"
            )
        }
        startDownloadPolling()
    }

    private fun startDownloadPolling() {
        if (downloadPollJob?.isActive == true) return
        downloadPollJob = viewModelScope.launch {
            val dm = getApplication<Application>().getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
            while (isActive) {
                val tracked = _uiState.value.activeDownloads
                if (tracked.isEmpty()) break

                var anyCompleted = false
                val stillActive = mutableListOf<ActiveDownload>()

                withContext(Dispatchers.IO) {
                    for (entry in tracked) {
                        val query = DownloadManager.Query().setFilterById(entry.downloadId)
                        val cursor = dm.query(query)
                        if (cursor == null || !cursor.moveToFirst()) {
                            cursor?.close()
                            continue
                        }
                        cursor.use { c ->
                            val statusIdx = c.getColumnIndex(DownloadManager.COLUMN_STATUS)
                            val bytesIdx = c.getColumnIndex(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR)
                            val totalIdx = c.getColumnIndex(DownloadManager.COLUMN_TOTAL_SIZE_BYTES)
                            val status = if (statusIdx >= 0) c.getInt(statusIdx) else DownloadManager.STATUS_RUNNING
                            val downloaded = if (bytesIdx >= 0) c.getLong(bytesIdx) else 0L
                            val total = if (totalIdx >= 0) c.getLong(totalIdx) else -1L

                            when (status) {
                                DownloadManager.STATUS_SUCCESSFUL -> {
                                    anyCompleted = true
                                }
                                DownloadManager.STATUS_FAILED -> {
                                    // Drop failed entry from active list
                                }
                                else -> {
                                    val label = when (status) {
                                        DownloadManager.STATUS_PENDING -> "Menunggu..."
                                        DownloadManager.STATUS_PAUSED -> "Dijeda"
                                        else -> "Mengunduh..."
                                    }
                                    stillActive.add(
                                        entry.copy(
                                            bytesDownloaded = downloaded,
                                            totalBytes = total,
                                            statusText = label
                                        )
                                    )
                                }
                            }
                        }
                    }
                }

                _uiState.update { current ->
                    current.copy(
                        activeDownloads = stillActive,
                        statusBanner = if (anyCompleted && stillActive.isEmpty()) {
                            "Unduhan selesai! Tersimpan di Download/${SFileRepository.DOWNLOAD_SUBDIR}/"
                        } else {
                            current.statusBanner
                        }
                    )
                }

                if (anyCompleted) {
                    refreshDownloads()
                }
                if (stillActive.isEmpty()) break
                delay(1000L)
            }
        }
    }

    fun addSource(rawUrl: String, customName: String): String? {
        val normalized = SFileParser.normalizeUserFilesUrl(rawUrl)
            ?: return "Format link tidak valid. Contoh: https://sfile.co/user/6926871705141054/files"

        val (userId, baseUrl) = normalized
        if (_uiState.value.sources.any { it.id == userId }) {
            return "Sumber SFile ini sudah ada di daftar."
        }

        val newSource = SFileSource(
            id = userId,
            name = customName.trim().ifEmpty { "SFile User $userId" },
            baseUrl = baseUrl,
            isDefault = false
        )
        viewModelScope.launch {
            val updated = _uiState.value.sources + newSource
            repository.saveSources(updated)
            _uiState.update {
                it.copy(
                    sources = updated,
                    activeSourceId = userId,
                    activeTab = MainTab.BROWSE,
                    statusBanner = "Sumber baru ditambahkan: ${newSource.name}"
                )
            }
            loadActiveSource(userId)
        }
        return null
    }

    fun deleteSource(sourceId: String) {
        val target = _uiState.value.sources.firstOrNull { it.id == sourceId } ?: return
        if (target.isDefault) return

        viewModelScope.launch {
            repository.deleteSourceCache(sourceId)
            val remaining = _uiState.value.sources.filterNot { it.id == sourceId }
            repository.saveSources(remaining)
            val nextActive = if (_uiState.value.activeSourceId == sourceId) {
                remaining.firstOrNull()?.id ?: SFileRepository.DEFAULT_RYUU_ID
            } else {
                _uiState.value.activeSourceId
            }
            _uiState.update {
                it.copy(
                    sources = remaining,
                    activeSourceId = nextActive,
                    statusBanner = "Sumber ${target.name} dihapus."
                )
            }
            if (_uiState.value.activeSourceId == nextActive) {
                loadActiveSource(nextActive)
            }
        }
    }

    fun refreshDownloads() {
        viewModelScope.launch {
            val files = repository.listDownloadedScripts()
            _uiState.update { it.copy(downloadedScripts = files) }
        }
    }
}
