package com.sfile.downloader.data

import android.content.Context
import android.os.Environment
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.util.zip.GZIPInputStream

class SFileRepository(private val context: Context) {

    companion object {
        const val ALL_SOURCES_ID = "__ALL__"
        const val DEFAULT_RYUU_ID = "6926871705141054"
        const val DEFAULT_RYUU_URL = "https://sfile.co/user/6926871705141054/files"
        const val DOWNLOAD_SUBDIR = "SFileScripts"
        const val USER_AGENT =
            "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
    }

    private val json = Json {
        ignoreUnknownKeys = true
        prettyPrint = false
        encodeDefaults = true
    }

    private val cacheDir: File
        get() = File(context.filesDir, "sfile_cache").apply { mkdirs() }

    private val sourcesFile: File
        get() = File(cacheDir, "sources.json")

    private fun sourceCacheFile(sourceId: String): File =
        File(cacheDir, "cache_${sourceId.replace(Regex("[^A-Za-z0-9_-]"), "_")}.json")

    suspend fun loadSources(): List<SFileSource> = withContext(Dispatchers.IO) {
        if (!sourcesFile.exists()) {
            val initial = listOf(
                SFileSource(
                    id = DEFAULT_RYUU_ID,
                    name = "Ryuu's Files (ML Scripts)",
                    baseUrl = DEFAULT_RYUU_URL,
                    isDefault = true
                )
            )
            saveSources(initial)
            return@withContext initial
        }
        runCatching {
            json.decodeFromString<List<SFileSource>>(sourcesFile.readText())
        }.getOrElse {
            listOf(
                SFileSource(
                    id = DEFAULT_RYUU_ID,
                    name = "Ryuu's Files (ML Scripts)",
                    baseUrl = DEFAULT_RYUU_URL,
                    isDefault = true
                )
            )
        }
    }

    suspend fun saveSources(sources: List<SFileSource>) = withContext(Dispatchers.IO) {
        sourcesFile.writeText(json.encodeToString(sources))
    }

    suspend fun loadSourceCache(sourceId: String): SFileSourceCache? = withContext(Dispatchers.IO) {
        val file = sourceCacheFile(sourceId)
        if (!file.exists()) return@withContext null
        runCatching {
            json.decodeFromString<SFileSourceCache>(file.readText())
        }.getOrNull()
    }

    suspend fun loadAllSourceCaches(sources: List<SFileSource>): Map<String, SFileSourceCache> =
        withContext(Dispatchers.IO) {
            val result = LinkedHashMap<String, SFileSourceCache>()
            for (source in sources) {
                val cached = loadSourceCache(source.id)
                if (cached != null) {
                    val normalizedItems = cached.items.mapIndexed { idx, item ->
                        item.copy(
                            sourceId = item.sourceId.ifBlank { source.id },
                            sourceName = item.sourceName.ifBlank { cached.sourceName.ifBlank { source.name } },
                            orderIndex = if (item.orderIndex == 0 && idx > 0) idx else item.orderIndex
                        )
                    }
                    result[source.id] = cached.copy(items = normalizedItems)
                }
            }
            result
        }

    suspend fun saveSourceCache(cache: SFileSourceCache) = withContext(Dispatchers.IO) {
        sourceCacheFile(cache.sourceId).writeText(json.encodeToString(cache))
    }

    suspend fun deleteSourceCache(sourceId: String) = withContext(Dispatchers.IO) {
        sourceCacheFile(sourceId).delete()
    }

    suspend fun fetchUserPage(
        baseUrl: String,
        page: Int = 1,
        sourceId: String = "",
        sourceName: String = ""
    ): ParsedUserPage =
        withContext(Dispatchers.IO) {
            val url = if (page <= 1) baseUrl else "$baseUrl?page=$page"
            val html = httpGet(url)
            SFileParser.parseUserFilesPage(html, page, sourceId, sourceName)
        }

    suspend fun fetchFileDetail(item: SFileItem): SFileDetail = withContext(Dispatchers.IO) {
        val html = httpGet(item.url)
        SFileParser.parseFileDetailPage(html, item)
    }

    suspend fun fetchUploadDate(item: SFileItem): Pair<String, Long>? = withContext(Dispatchers.IO) {
        runCatching {
            val html = httpGet(item.url)
            SFileParser.parseUploadDateOnly(html)
        }.getOrNull()
    }

    /**
     * Quick incremental sync: fetches pages starting from page 1 until all items on a page
     * are already present in the local cache.
     */
    suspend fun syncLatestUpdates(
        source: SFileSource,
        existingCache: SFileSourceCache?,
        onProgress: (SyncProgress) -> Unit
    ): SFileSourceCache = withContext(Dispatchers.IO) {
        val existingItems = existingCache?.items.orEmpty()
        val existingIds = existingItems.map { it.id }.toHashSet()
        val newlyDiscovered = mutableListOf<SFileItem>()

        onProgress(SyncProgress(0, 1, existingItems.size, "Memeriksa file terbaru (${source.name})..."))
        val firstPage = fetchUserPage(source.baseUrl, 1, source.id, source.name)
        val totalPages = firstPage.totalPages
        val totalFiles = firstPage.totalFiles
        val resolvedName = firstPage.sourceName?.takeIf { it.isNotBlank() } ?: source.name

        var page = 1
        var currentParsed = firstPage

        while (true) {
            currentCoroutineContext().ensureActive()
            val newOnPage = currentParsed.items.filter { it.id !in existingIds }
            newlyDiscovered.addAll(newOnPage)

            onProgress(
                SyncProgress(
                    completedPages = page,
                    totalPages = totalPages,
                    indexedFiles = existingItems.size + newlyDiscovered.size,
                    message = "${resolvedName}: update hal. $page (+${newlyDiscovered.size} file baru)"
                )
            )

            // Stop early if every item on this page was already cached, or we reached the end
            if (existingIds.isNotEmpty() && newOnPage.size < currentParsed.items.size) {
                break
            }
            if (page >= totalPages || page >= 15) {
                // Quick update caps at 15 pages; user can run full sync for all pages
                break
            }
            page++
            currentParsed = fetchUserPage(source.baseUrl, page, source.id, resolvedName)
        }

        val merged = mergeItems(newlyDiscovered, existingItems)
        val indexedPages = maxOf(existingCache?.indexedPages ?: 0, page)

        val updatedCache = SFileSourceCache(
            sourceId = source.id,
            sourceName = resolvedName,
            totalFiles = maxOf(totalFiles, merged.size),
            totalPages = totalPages,
            indexedPages = minOf(indexedPages, totalPages),
            lastSyncedAt = System.currentTimeMillis(),
            items = merged
        )
        saveSourceCache(updatedCache)
        updatedCache
    }

    /**
     * Full index sync across all pages (e.g. 212 pages / 5,278 files) using bounded concurrency.
     * Saves progress periodically so partial syncs are preserved even if stopped.
     */
    suspend fun syncAllPages(
        source: SFileSource,
        existingCache: SFileSourceCache?,
        batchSize: Int = 5,
        onProgress: (SyncProgress) -> Unit
    ): SFileSourceCache = withContext(Dispatchers.IO) {
        onProgress(SyncProgress(0, 1, existingCache?.items?.size ?: 0, "Mengambil info ${source.name}..."))
        val firstPage = fetchUserPage(source.baseUrl, 1, source.id, source.name)
        val totalPages = firstPage.totalPages
        val totalFiles = firstPage.totalFiles
        val resolvedName = firstPage.sourceName?.takeIf { it.isNotBlank() } ?: source.name

        val existingById = existingCache?.items?.associateBy { it.id }.orEmpty()
        val itemMap = LinkedHashMap<String, SFileItem>()
        firstPage.items.forEach { item ->
            val prev = existingById[item.id]
            itemMap[item.id] = if (prev?.uploadDate != null) {
                item.copy(uploadDate = prev.uploadDate, uploadTimestamp = prev.uploadTimestamp)
            } else item
        }

        var completedPages = 1
        onProgress(
            SyncProgress(
                completedPages = completedPages,
                totalPages = totalPages,
                indexedFiles = itemMap.size,
                message = "$resolvedName: hal. 1 / $totalPages (${itemMap.size} file)"
            )
        )

        val remainingPages = (2..totalPages).toList()
        var pagesSinceSave = 0

        for (chunk in remainingPages.chunked(batchSize)) {
            currentCoroutineContext().ensureActive()

            val results = coroutineScope {
                chunk.map { pageNum ->
                    async(Dispatchers.IO) {
                        runCatching { fetchUserPage(source.baseUrl, pageNum, source.id, resolvedName) }.getOrNull()
                    }
                }.awaitAll()
            }

            results.forEach { parsed ->
                if (parsed != null) {
                    parsed.items.forEach { item ->
                        val prev = existingById[item.id]
                        val enriched = if (prev?.uploadDate != null) {
                            item.copy(uploadDate = prev.uploadDate, uploadTimestamp = prev.uploadTimestamp)
                        } else item
                        itemMap.putIfAbsent(item.id, enriched)
                    }
                }
            }

            completedPages += chunk.size
            pagesSinceSave += chunk.size

            onProgress(
                SyncProgress(
                    completedPages = completedPages,
                    totalPages = totalPages,
                    indexedFiles = itemMap.size,
                    message = "$resolvedName: hal. $completedPages / $totalPages (${itemMap.size} file)"
                )
            )

            // Persist checkpoint every 25 pages
            if (pagesSinceSave >= 25) {
                pagesSinceSave = 0
                val checkpointItems = mergeItems(itemMap.values.toList(), existingCache?.items.orEmpty())
                saveSourceCache(
                    SFileSourceCache(
                        sourceId = source.id,
                        sourceName = resolvedName,
                        totalFiles = maxOf(totalFiles, checkpointItems.size),
                        totalPages = totalPages,
                        indexedPages = completedPages,
                        lastSyncedAt = System.currentTimeMillis(),
                        items = checkpointItems
                    )
                )
            }
        }

        val finalItems = itemMap.values.toList()
        val finalCache = SFileSourceCache(
            sourceId = source.id,
            sourceName = resolvedName,
            totalFiles = maxOf(totalFiles, finalItems.size),
            totalPages = totalPages,
            indexedPages = totalPages,
            lastSyncedAt = System.currentTimeMillis(),
            items = finalItems
        )
        saveSourceCache(finalCache)
        finalCache
    }

    suspend fun listDownloadedScripts(): List<DownloadedScript> = withContext(Dispatchers.IO) {
        val downloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        val scriptDir = File(downloadsDir, DOWNLOAD_SUBDIR)
        if (!scriptDir.exists() || !scriptDir.isDirectory) return@withContext emptyList()

        scriptDir.listFiles()
            ?.filter { it.isFile && it.length() > 0L }
            ?.sortedByDescending { it.lastModified() }
            ?.map {
                DownloadedScript(
                    name = it.name,
                    sizeBytes = it.length(),
                    lastModified = it.lastModified(),
                    filePath = it.absolutePath
                )
            }
            .orEmpty()
    }

    private fun mergeItems(newer: List<SFileItem>, older: List<SFileItem>): List<SFileItem> {
        val olderById = older.associateBy { it.id }
        val map = LinkedHashMap<String, SFileItem>(newer.size + older.size)
        newer.forEach { item ->
            val prev = olderById[item.id]
            map[item.id] = if (item.uploadDate == null && prev?.uploadDate != null) {
                item.copy(uploadDate = prev.uploadDate, uploadTimestamp = prev.uploadTimestamp)
            } else item
        }
        older.forEach { map.putIfAbsent(it.id, it) }
        return map.values.toList()
    }

    private fun httpGet(urlString: String): String {
        val connection = (URL(urlString).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 15_000
            readTimeout = 20_000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", USER_AGENT)
            setRequestProperty("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
            setRequestProperty("Accept-Language", "id-ID,id;q=0.9,en-US;q=0.8,en;q=0.7")
            setRequestProperty("Accept-Encoding", "gzip")
        }

        try {
            val code = connection.responseCode
            if (code !in 200..299) {
                throw IllegalStateException("Server mengembalikan HTTP $code")
            }
            val rawStream = connection.inputStream
            val stream = if ("gzip".equals(connection.contentEncoding, ignoreCase = true)) {
                GZIPInputStream(rawStream)
            } else {
                rawStream
            }
            return BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }
}
