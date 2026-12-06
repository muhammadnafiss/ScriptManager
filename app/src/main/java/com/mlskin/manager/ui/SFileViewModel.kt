package com.mlskin.manager.ui

import android.app.Application
import android.app.DownloadManager
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.mlskin.manager.data.ActiveDownload
import com.mlskin.manager.data.DownloadedScript
import com.mlskin.manager.data.SFileDetail
import com.mlskin.manager.data.SFileItem
import com.mlskin.manager.data.SFileParser
import com.mlskin.manager.data.SFileRepository
import com.mlskin.manager.data.SFileSource
import com.mlskin.manager.data.SFileSourceCache
import com.mlskin.manager.data.SortOption
import com.mlskin.manager.data.SyncProgress
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class CatalogSubTab {
    BROWSE,
    SOURCES,
    DOWNLOADS
}

data class SFileUiState(
    val activeTab: CatalogSubTab = CatalogSubTab.BROWSE,
    val sources: List<SFileSource> = emptyList(),
    // ALL_SOURCES_ID = merged table across all sources, or a specific sourceId
    val selectedSourceFilter: String = SFileRepository.ALL_SOURCES_ID,
    val mergedItems: List<SFileItem> = emptyList(),
    val sortOption: SortOption = SortOption.NEWEST,
    val currentPage: Int = 1,
    val totalPages: Int = 1,
    val totalFilesRemote: Int = 0,
    val indexedPages: Int = 0,
    val searchQuery: String = "",
    val selectedTag: String? = null,
    val isLoadingPage: Boolean = false,
    val isSyncing: Boolean = false,
    val isEnrichingDates: Boolean = false,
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
    val isAllSourcesMode: Boolean
        get() = selectedSourceFilter == SFileRepository.ALL_SOURCES_ID

    val activeSource: SFileSource?
        get() = if (isAllSourcesMode) null else sources.firstOrNull { it.id == selectedSourceFilter }

    val displayedItems: List<SFileItem>
        get() {
            val sourceScoped = if (isAllSourcesMode) {
                mergedItems
            } else {
                mergedItems.filter { it.sourceId == selectedSourceFilter }
            }

            val queryTokens = buildList {
                if (!selectedTag.isNullOrBlank()) add(selectedTag.lowercase())
                searchQuery.trim().lowercase()
                    .split(Regex("\\s+"))
                    .filter { it.isNotBlank() }
                    .forEach { add(it) }
            }

            val filtered = if (queryTokens.isEmpty()) {
                sourceScoped
            } else {
                sourceScoped.filter { item ->
                    val haystack = "${item.title} ${item.size} ${item.sourceName} ${item.uploadDate.orEmpty()}".lowercase()
                    queryTokens.all { token -> haystack.contains(token) }
                }
            }

            return when (sortOption) {
                SortOption.NEWEST -> filtered.sortedWith(
                    compareByDescending<SFileItem> { it.uploadTimestamp > 0L }
                        .thenByDescending { it.uploadTimestamp }
                        .thenBy { it.orderIndex }
                )
                SortOption.OLDEST -> filtered.sortedWith(
                    compareBy<SFileItem> { it.uploadTimestamp > 0L }
                        .thenByDescending { if (it.uploadTimestamp == 0L) it.orderIndex else 0 }
                        .thenBy { it.uploadTimestamp }
                )
                SortOption.NAME_ASC -> filtered.sortedBy { it.title.lowercase() }
                SortOption.NAME_DESC -> filtered.sortedByDescending { it.title.lowercase() }
            }
        }
}

class SFileViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = SFileRepository(application.applicationContext)

    private val _uiState = MutableStateFlow(SFileUiState())
    val uiState: StateFlow<SFileUiState> = _uiState.asStateFlow()

    private var syncJob: Job? = null
    private var downloadPollJob: Job? = null
    private var dateEnrichJob: Job? = null

    private val cachesBySource = LinkedHashMap<String, SFileSourceCache>()
    private val attemptedDateIds = HashSet<String>()

    init {
        viewModelScope.launch {
            val sources = repository.loadSources()
            val loadedCaches = repository.loadAllSourceCaches(sources)
            cachesBySource.clear()
            cachesBySource.putAll(loadedCaches)

            _uiState.update { it.copy(sources = sources, selectedSourceFilter = SFileRepository.ALL_SOURCES_ID) }
            rebuildMergedState()
            refreshDownloads()

            // Auto-load page 1 for any source that has no cached files yet
            val uncachedSources = sources.filter { (cachesBySource[it.id]?.items?.isEmpty() != false) }
            if (uncachedSources.isNotEmpty()) {
                fetchInitialPageForSources(uncachedSources)
            } else {
                scheduleDateEnrichment()
            }
        }
    }

    private suspend fun fetchInitialPageForSources(targets: List<SFileSource>) {
        _uiState.update { it.copy(isLoadingPage = true, errorMessage = null) }
        for (source in targets) {
            runCatching {
                repository.fetchUserPage(source.baseUrl, 1, source.id, source.name)
            }.onSuccess { parsed ->
                val resolvedName = parsed.sourceName?.takeIf { it.isNotBlank() } ?: source.name
                val newCache = SFileSourceCache(
                    sourceId = source.id,
                    sourceName = resolvedName,
                    totalFiles = parsed.totalFiles,
                    totalPages = parsed.totalPages,
                    indexedPages = 1,
                    lastSyncedAt = System.currentTimeMillis(),
                    items = parsed.items
                )
                cachesBySource[source.id] = newCache
                repository.saveSourceCache(newCache)
                updateSourceMeta(
                    sourceId = source.id,
                    name = resolvedName,
                    totalFiles = parsed.totalFiles,
                    totalPages = parsed.totalPages,
                    indexedPages = 1,
                    lastSyncedAt = newCache.lastSyncedAt
                )
            }.onFailure { err ->
                _uiState.update {
                    it.copy(errorMessage = "Gagal memuat ${source.name}: ${err.message ?: "Periksa koneksi internet"}")
                }
            }
        }
        _uiState.update { it.copy(isLoadingPage = false) }
        rebuildMergedState()
        scheduleDateEnrichment()
    }

    private fun rebuildMergedState() {
        val currentSources = _uiState.value.sources
        val filterId = _uiState.value.selectedSourceFilter

        val combined = mutableListOf<SFileItem>()
        val seenIds = HashSet<String>()
        for (src in currentSources) {
            val cache = cachesBySource[src.id] ?: continue
            for (item in cache.items) {
                val key = "${src.id}:${item.id}"
                if (seenIds.add(key)) {
                    combined.add(
                        item.copy(
                            sourceId = src.id,
                            sourceName = item.sourceName.ifBlank { cache.sourceName.ifBlank { src.name } }
                        )
                    )
                }
            }
        }

        val scopedSources = if (filterId == SFileRepository.ALL_SOURCES_ID) {
            currentSources
        } else {
            currentSources.filter { it.id == filterId }
        }

        val totalFilesRemote = scopedSources.sumOf { src ->
            maxOf(src.totalFiles, cachesBySource[src.id]?.items?.size ?: 0)
        }
        val totalPages = maxOf(1, scopedSources.sumOf { maxOf(1, it.totalPages) })
        val indexedPages = scopedSources.sumOf { src ->
            cachesBySource[src.id]?.indexedPages ?: src.indexedPages
        }

        _uiState.update {
            it.copy(
                mergedItems = combined,
                totalFilesRemote = totalFilesRemote,
                totalPages = totalPages,
                indexedPages = indexedPages
            )
        }
    }

    fun selectTab(tab: CatalogSubTab) {
        _uiState.update { it.copy(activeTab = tab) }
        if (tab == CatalogSubTab.DOWNLOADS) {
            refreshDownloads()
        }
    }

    fun selectSourceFilter(filterId: String) {
        _uiState.update {
            it.copy(
                selectedSourceFilter = filterId,
                activeTab = CatalogSubTab.BROWSE,
                currentPage = 1,
                errorMessage = null
            )
        }
        rebuildMergedState()
        scheduleDateEnrichment()
    }

    fun selectSortOption(option: SortOption) {
        _uiState.update { it.copy(sortOption = option) }
        scheduleDateEnrichment()
    }

    fun onSearchQueryChange(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
        scheduleDateEnrichment()
    }

    fun onQuickTagSelect(tag: String?) {
        _uiState.update { current ->
            current.copy(selectedTag = if (current.selectedTag == tag) null else tag)
        }
        scheduleDateEnrichment()
    }

    fun enrichVisibleDatesNow() {
        scheduleDateEnrichment(forceLimit = 30)
    }

    /**
     * Lazily fetches exact upload dates from sfile.co/<id> for up to [forceLimit] currently visible
     * items that don't yet have an uploadDate, and persists them into the local JSON cache.
     */
    private fun scheduleDateEnrichment(forceLimit: Int = 20) {
        dateEnrichJob?.cancel()
        dateEnrichJob = viewModelScope.launch {
            delay(350L)
            val candidates = _uiState.value.displayedItems
                .take(forceLimit)
                .filter { it.uploadDate.isNullOrBlank() && it.id !in attemptedDateIds }

            if (candidates.isEmpty()) return@launch

            _uiState.update { it.copy(isEnrichingDates = true) }
            val updatedBySource = HashMap<String, MutableMap<String, Pair<String, Long>>>()

            try {
                for (chunk in candidates.chunked(4)) {
                    if (!isActive) break
                    val fetched = coroutineScope {
                        chunk.map { item ->
                            attemptedDateIds.add(item.id)
                            async(Dispatchers.IO) {
                                val res = repository.fetchUploadDate(item)
                                item to res
                            }
                        }.awaitAll()
                    }

                    var changedInChunk = false
                    for ((item, datePair) in fetched) {
                        if (datePair != null) {
                            changedInChunk = true
                            updatedBySource
                                .getOrPut(item.sourceId) { HashMap() }[item.id] = datePair
                        }
                    }

                    if (changedInChunk) {
                        applyEnrichedDates(updatedBySource, persist = false)
                    }
                }
                if (updatedBySource.isNotEmpty()) {
                    applyEnrichedDates(updatedBySource, persist = true)
                }
            } finally {
                _uiState.update { it.copy(isEnrichingDates = false) }
            }
        }
    }

    private suspend fun applyEnrichedDates(
        updatesBySource: Map<String, Map<String, Pair<String, Long>>>,
        persist: Boolean
    ) {
        for ((srcId, itemDates) in updatesBySource) {
            val existing = cachesBySource[srcId] ?: continue
            val newItems = existing.items.map { item ->
                val pair = itemDates[item.id]
                if (pair != null) {
                    item.copy(uploadDate = pair.first, uploadTimestamp = pair.second)
                } else item
            }
            val updatedCache = existing.copy(items = newItems)
            cachesBySource[srcId] = updatedCache
            if (persist) {
                repository.saveSourceCache(updatedCache)
            }
        }
        rebuildMergedState()
    }

    fun loadPage(page: Int) {
        val source = _uiState.value.activeSource ?: _uiState.value.sources.firstOrNull() ?: return
        val targetPage = page.coerceAtLeast(1)
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingPage = true, errorMessage = null) }
            runCatching {
                repository.fetchUserPage(source.baseUrl, targetPage, source.id, source.name)
            }.onSuccess { parsed ->
                val resolvedName = parsed.sourceName?.takeIf { it.isNotBlank() } ?: source.name
                val existing = cachesBySource[source.id]
                val existingById = existing?.items?.associateBy { it.id }.orEmpty()
                val map = LinkedHashMap<String, SFileItem>()
                existing?.items?.forEach { map[it.id] = it }
                parsed.items.forEach { item ->
                    val prev = existingById[item.id]
                    val enriched = if (prev?.uploadDate != null) {
                        item.copy(uploadDate = prev.uploadDate, uploadTimestamp = prev.uploadTimestamp)
                    } else item
                    map[item.id] = enriched
                }
                val newCache = SFileSourceCache(
                    sourceId = source.id,
                    sourceName = resolvedName,
                    totalFiles = maxOf(parsed.totalFiles, map.size),
                    totalPages = parsed.totalPages,
                    indexedPages = maxOf(existing?.indexedPages ?: 0, targetPage),
                    lastSyncedAt = System.currentTimeMillis(),
                    items = map.values.toList()
                )
                cachesBySource[source.id] = newCache
                repository.saveSourceCache(newCache)
                updateSourceMeta(
                    sourceId = source.id,
                    name = resolvedName,
                    totalFiles = parsed.totalFiles,
                    totalPages = parsed.totalPages,
                    indexedPages = newCache.indexedPages,
                    lastSyncedAt = newCache.lastSyncedAt
                )
                _uiState.update { it.copy(isLoadingPage = false, currentPage = parsed.currentPage) }
                rebuildMergedState()
                scheduleDateEnrichment()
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
        if (_uiState.value.isSyncing) return
        val targets = if (_uiState.value.isAllSourcesMode) {
            _uiState.value.sources
        } else {
            listOfNotNull(_uiState.value.activeSource)
        }
        if (targets.isEmpty()) return

        syncJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isSyncing = true,
                    errorMessage = null,
                    statusBanner = null,
                    syncProgress = SyncProgress(0, 1, it.mergedItems.size, "Memeriksa update terbaru...")
                )
            }
            try {
                for (source in targets) {
                    val updated = repository.syncLatestUpdates(
                        source = source,
                        existingCache = cachesBySource[source.id]
                    ) { progress ->
                        _uiState.update { it.copy(syncProgress = progress) }
                    }
                    cachesBySource[source.id] = updated
                    updateSourceMeta(
                        sourceId = source.id,
                        name = updated.sourceName.takeIf { it.isNotBlank() },
                        totalFiles = updated.totalFiles,
                        totalPages = updated.totalPages,
                        indexedPages = updated.indexedPages,
                        lastSyncedAt = updated.lastSyncedAt
                    )
                    rebuildMergedState()
                }
                _uiState.update {
                    it.copy(
                        isSyncing = false,
                        syncProgress = null,
                        statusBanner = "Update selesai! Total ${_uiState.value.mergedItems.size} file tersimpan."
                    )
                }
                scheduleDateEnrichment()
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
        if (_uiState.value.isSyncing) return
        val targets = if (_uiState.value.isAllSourcesMode) {
            _uiState.value.sources
        } else {
            listOfNotNull(_uiState.value.activeSource)
        }
        if (targets.isEmpty()) return

        syncJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isSyncing = true,
                    errorMessage = null,
                    statusBanner = null,
                    syncProgress = SyncProgress(0, maxOf(1, it.totalPages), it.mergedItems.size, "Memulai sinkronisasi penuh...")
                )
            }
            try {
                for (source in targets) {
                    val updated = repository.syncAllPages(
                        source = source,
                        existingCache = cachesBySource[source.id]
                    ) { progress ->
                        _uiState.update { it.copy(syncProgress = progress) }
                    }
                    cachesBySource[source.id] = updated
                    updateSourceMeta(
                        sourceId = source.id,
                        name = updated.sourceName.takeIf { it.isNotBlank() },
                        totalFiles = updated.totalFiles,
                        totalPages = updated.totalPages,
                        indexedPages = updated.indexedPages,
                        lastSyncedAt = updated.lastSyncedAt
                    )
                    rebuildMergedState()
                }
                _uiState.update {
                    it.copy(
                        isSyncing = false,
                        syncProgress = null,
                        statusBanner = "Sinkronisasi selesai! ${_uiState.value.mergedItems.size} file siap dicari instan."
                    )
                }
                scheduleDateEnrichment()
            } catch (_: CancellationException) {
                val reloaded = repository.loadAllSourceCaches(_uiState.value.sources)
                cachesBySource.clear()
                cachesBySource.putAll(reloaded)
                rebuildMergedState()
                _uiState.update {
                    it.copy(
                        isSyncing = false,
                        syncProgress = null,
                        statusBanner = "Sinkronisasi dihentikan. ${_uiState.value.mergedItems.size} file sudah tersimpan."
                    )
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
                if (detail.uploadDate != "-" && detail.uploadDate.isNotBlank()) {
                    val ts = SFileParser.parseIsoTimestamp(detail.uploadDate)
                    if (ts > 0L) {
                        applyEnrichedDates(
                            mapOf(item.sourceId to mapOf(item.id to (detail.uploadDate to ts))),
                            persist = true
                        )
                    }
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
                    selectedSourceFilter = SFileRepository.ALL_SOURCES_ID,
                    activeTab = CatalogSubTab.BROWSE,
                    statusBanner = "Sumber baru ditambahkan & digabung ke tabel: ${newSource.name}"
                )
            }
            fetchInitialPageForSources(listOf(newSource))
        }
        return null
    }

    fun deleteSource(sourceId: String) {
        val target = _uiState.value.sources.firstOrNull { it.id == sourceId } ?: return
        if (target.isDefault) return

        viewModelScope.launch {
            repository.deleteSourceCache(sourceId)
            cachesBySource.remove(sourceId)
            val remaining = _uiState.value.sources.filterNot { it.id == sourceId }
            repository.saveSources(remaining)
            val nextFilter = if (_uiState.value.selectedSourceFilter == sourceId) {
                SFileRepository.ALL_SOURCES_ID
            } else {
                _uiState.value.selectedSourceFilter
            }
            _uiState.update {
                it.copy(
                    sources = remaining,
                    selectedSourceFilter = nextFilter,
                    statusBanner = "Sumber ${target.name} dihapus."
                )
            }
            rebuildMergedState()
        }
    }

    fun refreshDownloads() {
        viewModelScope.launch {
            val files = repository.listDownloadedScripts()
            _uiState.update { it.copy(downloadedScripts = files) }
        }
    }
}
