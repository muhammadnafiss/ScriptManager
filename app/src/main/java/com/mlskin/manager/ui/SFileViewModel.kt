package com.mlskin.manager.ui

import android.app.Application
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
import java.util.concurrent.atomic.AtomicLong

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
    // Bookmarks / Favorites
    val bookmarkedIds: Set<String> = emptySet(),
    val favoritesOnly: Boolean = false,
    // Precomputed off main thread (Dispatchers.Default)
    val displayedItems: List<SFileItem> = emptyList(),
    // Downloaded scripts
    val activeDownloads: List<ActiveDownload> = emptyList(),
    val downloadedScripts: List<DownloadedScript> = emptyList()
) {
    val isAllSourcesMode: Boolean
        get() = selectedSourceFilter == SFileRepository.ALL_SOURCES_ID

    val activeSource: SFileSource?
        get() = if (isAllSourcesMode) null else sources.firstOrNull { it.id == selectedSourceFilter }
}

class SFileViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = SFileRepository(application.applicationContext)

    private val _uiState = MutableStateFlow(SFileUiState())
    val uiState: StateFlow<SFileUiState> = _uiState.asStateFlow()

    private var syncJob: Job? = null
    private var dateEnrichJob: Job? = null
    private var filterJob: Job? = null
    private val downloadIdGen = AtomicLong(1L)
    private val activeDownloadJobs = LinkedHashMap<Long, Job>()

    private val cachesBySource = LinkedHashMap<String, SFileSourceCache>()
    private val attemptedDateIds = HashSet<String>()

    init {
        viewModelScope.launch {
            val sources = repository.loadSources()
            val loadedCaches = repository.loadAllSourceCaches(sources)
            val savedBookmarks = repository.loadBookmarks()
            cachesBySource.clear()
            cachesBySource.putAll(loadedCaches)

            _uiState.update {
                it.copy(
                    sources = sources,
                    selectedSourceFilter = SFileRepository.ALL_SOURCES_ID,
                    bookmarkedIds = savedBookmarks
                )
            }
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
        scheduleRecomputeDisplayed(debounceMs = 0L, triggerDateEnrich = false)
    }

    private fun scheduleRecomputeDisplayed(
        debounceMs: Long = 0L,
        triggerDateEnrich: Boolean = true
    ) {
        filterJob?.cancel()
        filterJob = viewModelScope.launch {
            if (debounceMs > 0L) {
                delay(debounceMs)
            }
            val snapshot = _uiState.value
            val computed = withContext(Dispatchers.Default) {
                computeDisplayedItems(
                    mergedItems = snapshot.mergedItems,
                    selectedSourceFilter = snapshot.selectedSourceFilter,
                    selectedTag = snapshot.selectedTag,
                    searchQuery = snapshot.searchQuery,
                    sortOption = snapshot.sortOption,
                    bookmarkedIds = snapshot.bookmarkedIds,
                    favoritesOnly = snapshot.favoritesOnly
                )
            }
            _uiState.update { it.copy(displayedItems = computed) }
            if (triggerDateEnrich) {
                scheduleDateEnrichment()
            }
        }
    }

    private fun computeDisplayedItems(
        mergedItems: List<SFileItem>,
        selectedSourceFilter: String,
        selectedTag: String?,
        searchQuery: String,
        sortOption: SortOption,
        bookmarkedIds: Set<String>,
        favoritesOnly: Boolean
    ): List<SFileItem> {
        val baseItems = if (favoritesOnly) {
            mergedItems.filter { "${it.sourceId}:${it.id}" in bookmarkedIds }
        } else {
            mergedItems
        }
        val sourceScoped = if (selectedSourceFilter == SFileRepository.ALL_SOURCES_ID) {
            baseItems
        } else {
            baseItems.filter { it.sourceId == selectedSourceFilter }
        }

        val queryTokens = buildList {
            if (!selectedTag.isNullOrBlank()) add(selectedTag.lowercase())
            searchQuery.trim().lowercase()
                .split(WHITESPACE_REGEX)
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

    companion object {
        private val WHITESPACE_REGEX = Regex("\\s+")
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
        scheduleRecomputeDisplayed(debounceMs = 0L, triggerDateEnrich = true)
    }

    fun selectSortOption(option: SortOption) {
        _uiState.update { it.copy(sortOption = option) }
        scheduleRecomputeDisplayed(debounceMs = 0L, triggerDateEnrich = true)
    }

    fun onSearchQueryChange(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
        scheduleRecomputeDisplayed(debounceMs = 180L, triggerDateEnrich = true)
    }

    fun onQuickTagSelect(tag: String?) {
        _uiState.update { current ->
            current.copy(selectedTag = if (current.selectedTag == tag) null else tag)
        }
        scheduleRecomputeDisplayed(debounceMs = 0L, triggerDateEnrich = true)
    }

    fun toggleFavoritesOnly() {
        _uiState.update { current ->
            current.copy(favoritesOnly = !current.favoritesOnly)
        }
        scheduleRecomputeDisplayed(debounceMs = 0L, triggerDateEnrich = true)
    }

    fun toggleBookmark(item: SFileItem) {
        val key = "${item.sourceId}:${item.id}"
        val updated = _uiState.value.bookmarkedIds.toMutableSet()
        val added = if (key in updated) {
            updated.remove(key)
            false
        } else {
            updated.add(key)
            true
        }
        _uiState.update {
            it.copy(
                bookmarkedIds = updated,
                statusBanner = if (added) "Ditambahkan ke Favorit: ${item.title}" else "Dihapus dari Favorit"
            )
        }
        viewModelScope.launch {
            repository.saveBookmarks(updated)
        }
        if (_uiState.value.favoritesOnly) {
            scheduleRecomputeDisplayed(debounceMs = 0L, triggerDateEnrich = false)
        }
    }

    fun enrichVisibleDatesNow() {
        scheduleDateEnrichment(forceLimit = 30)
    }

    /**
     * Lazily fetches exact upload dates from sfile.co/<id> for up to [forceLimit] currently visible
     * items that don't yet have an uploadDate, and persists them into the local JSON cache.
     */
    private fun scheduleDateEnrichment(forceLimit: Int = 12) {
        dateEnrichJob?.cancel()
        // Never compete with active downloads or WebView download flow for bandwidth
        val st = _uiState.value
        if (st.downloadWebViewItem != null || st.activeDownloads.isNotEmpty()) return

        dateEnrichJob = viewModelScope.launch {
            delay(500L)
            val current = _uiState.value
            if (current.downloadWebViewItem != null || current.activeDownloads.isNotEmpty()) return@launch

            val candidates = current.displayedItems
                .take(forceLimit)
                .filter { it.uploadDate.isNullOrBlank() && it.id !in attemptedDateIds }

            if (candidates.isEmpty()) return@launch

            _uiState.update { it.copy(isEnrichingDates = true) }
            val updatedBySource = HashMap<String, MutableMap<String, Pair<String, Long>>>()

            try {
                for (chunk in candidates.chunked(3)) {
                    if (!isActive) break
                    val nowState = _uiState.value
                    if (nowState.downloadWebViewItem != null || nowState.activeDownloads.isNotEmpty()) break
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
        // Cancel background date enrichment so 100% of bandwidth goes to WebView & download
        dateEnrichJob?.cancel()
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

    fun startDirectDownload(
        url: String,
        fileName: String,
        userAgent: String,
        referer: String,
        cookies: String?,
        mirrorToPublic: Boolean = false,
        onCompleted: ((DownloadedScript) -> Unit)? = null
    ) {
        val downloadId = downloadIdGen.getAndIncrement()
        val initialEntry = ActiveDownload(
            downloadId = downloadId,
            fileName = fileName,
            statusText = "Menghubungkan..."
        )
        _uiState.update {
            it.copy(
                downloadWebViewItem = null,
                activeTab = CatalogSubTab.DOWNLOADS,
                activeDownloads = listOf(initialEntry) + it.activeDownloads,
                statusBanner = "Mengunduh $fileName...",
                errorMessage = null
            )
        }

        val job = viewModelScope.launch {
            try {
                val downloadedFile = repository.downloadFileDirect(
                    url = url,
                    fileName = fileName,
                    userAgent = userAgent,
                    referer = referer,
                    cookies = cookies,
                    mirrorToPublic = mirrorToPublic
                ) { downloaded, total, speed, status ->
                    _uiState.update { state ->
                        state.copy(
                            activeDownloads = state.activeDownloads.map { entry ->
                                if (entry.downloadId == downloadId) {
                                    entry.copy(
                                        bytesDownloaded = downloaded,
                                        totalBytes = total,
                                        speedBytesPerSec = speed,
                                        statusText = status
                                    )
                                } else entry
                            }
                        )
                    }
                }

                activeDownloadJobs.remove(downloadId)
                _uiState.update { state ->
                    state.copy(
                        activeDownloads = state.activeDownloads.filterNot { it.downloadId == downloadId },
                        statusBanner = "Unduhan selesai: $fileName — siap dipasang!"
                    )
                }
                refreshDownloads()
                onCompleted?.invoke(
                    DownloadedScript(
                        name = fileName,
                        sizeBytes = downloadedFile.length(),
                        lastModified = downloadedFile.lastModified(),
                        filePath = downloadedFile.absolutePath
                    )
                )
            } catch (_: CancellationException) {
                activeDownloadJobs.remove(downloadId)
                _uiState.update { state ->
                    state.copy(
                        activeDownloads = state.activeDownloads.filterNot { it.downloadId == downloadId },
                        statusBanner = "Unduhan dibatalkan: $fileName"
                    )
                }
            } catch (e: Exception) {
                activeDownloadJobs.remove(downloadId)
                _uiState.update { state ->
                    state.copy(
                        activeDownloads = state.activeDownloads.filterNot { it.downloadId == downloadId },
                        errorMessage = "Gagal mengunduh $fileName: ${e.message ?: "Koneksi terputus"}"
                    )
                }
            }
        }
        activeDownloadJobs[downloadId] = job
    }

    fun cancelDownload(downloadId: Long) {
        activeDownloadJobs.remove(downloadId)?.cancel()
        _uiState.update { state ->
            state.copy(activeDownloads = state.activeDownloads.filterNot { it.downloadId == downloadId })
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

    fun deleteDownloadedScript(script: DownloadedScript) {
        viewModelScope.launch {
            val removed = repository.deleteDownloadedScript(script.filePath)
            val files = repository.listDownloadedScripts()
            _uiState.update {
                it.copy(
                    downloadedScripts = files,
                    statusBanner = if (removed) "Dihapus: ${script.name}" else null,
                    errorMessage = if (!removed) "Gagal menghapus ${script.name}" else null
                )
            }
        }
    }

    fun deleteAllDownloadedScripts() {
        viewModelScope.launch {
            val removed = repository.deleteAllDownloadedScripts()
            val files = repository.listDownloadedScripts()
            _uiState.update {
                it.copy(
                    downloadedScripts = files,
                    statusBanner = "Semua file unduhan dibersihkan ($removed file)."
                )
            }
        }
    }
}
