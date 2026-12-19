package com.mlskin.manager.data

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.BufferedReader
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.util.zip.GZIPInputStream

class SFileRepository(private val context: Context) {

    companion object {
        const val ALL_SOURCES_ID = "__ALL__"
        const val DEFAULT_RYUU_ID = "6926871705141054"
        const val DEFAULT_RYUU_URL = "https://sfile.co/user/6926871705141054/files"
        const val DEFAULT_JULIUS_ID = "7850401769749814"
        const val DEFAULT_JULIUS_URL = "https://sfile.co/user/7850401769749814/files"
        const val DOWNLOAD_SUBDIR = "SFileScripts"
        const val USER_AGENT =
            "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"

        fun defaultSources(): List<SFileSource> = listOf(
            SFileSource(
                id = DEFAULT_RYUU_ID,
                name = "Ryuu's Files",
                baseUrl = DEFAULT_RYUU_URL,
                totalFiles = 5281,
                totalPages = 212,
                indexedPages = 212,
                isDefault = true
            ),
            SFileSource(
                id = DEFAULT_JULIUS_ID,
                name = "Julius's Files",
                baseUrl = DEFAULT_JULIUS_URL,
                totalFiles = 2956,
                totalPages = 119,
                indexedPages = 119,
                isDefault = true
            )
        )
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

    private val bookmarksFile: File
        get() = File(cacheDir, "bookmarks.json")

    suspend fun loadBookmarks(): Set<String> = withContext(Dispatchers.IO) {
        if (!bookmarksFile.exists()) return@withContext emptySet()
        runCatching {
            json.decodeFromString<Set<String>>(bookmarksFile.readText())
        }.getOrDefault(emptySet())
    }

    suspend fun saveBookmarks(ids: Set<String>) = withContext(Dispatchers.IO) {
        runCatching {
            bookmarksFile.writeText(json.encodeToString(ids))
        }
    }

    private fun sourceCacheFile(sourceId: String): File =
        File(cacheDir, "cache_${sourceId.replace(Regex("[^A-Za-z0-9_-]"), "_")}.json")

    suspend fun loadSources(): List<SFileSource> = withContext(Dispatchers.IO) {
        val defaults = defaultSources()
        if (!sourcesFile.exists()) {
            saveSources(defaults)
            return@withContext defaults
        }
        val existing = runCatching {
            json.decodeFromString<List<SFileSource>>(sourcesFile.readText())
        }.getOrElse { defaults }

        // Ensure all built-in default sources (Ryuu & Julius) are present even for upgraded installs
        val existingIds = existing.map { it.id }.toHashSet()
        val missingDefaults = defaults.filter { it.id !in existingIds }
        if (missingDefaults.isNotEmpty()) {
            val merged = existing + missingDefaults
            saveSources(merged)
            return@withContext merged
        }
        existing
    }

    suspend fun saveSources(sources: List<SFileSource>) = withContext(Dispatchers.IO) {
        sourcesFile.writeText(json.encodeToString(sources))
    }

    suspend fun loadSourceCache(sourceId: String): SFileSourceCache? = withContext(Dispatchers.IO) {
        val file = sourceCacheFile(sourceId)
        if (file.exists()) {
            val local = runCatching {
                json.decodeFromString<SFileSourceCache>(file.readText())
            }.getOrNull()
            if (local != null && local.items.isNotEmpty()) return@withContext local
        }

        // Seed instantaneously from bundled APK preloaded catalog (gzipped preferred, plain JSON fallback)
        val safeId = sourceId.replace(Regex("[^A-Za-z0-9_-]"), "_")
        val preloaded = runCatching {
            GZIPInputStream(context.assets.open("preloaded_catalog/cache_$safeId.json.gz"))
                .bufferedReader()
                .use { reader ->
                    json.decodeFromString<SFileSourceCache>(reader.readText().trimStart('\uFEFF'))
                }
        }.getOrNull() ?: runCatching {
            context.assets.open("preloaded_catalog/cache_$safeId.json").bufferedReader().use { reader ->
                json.decodeFromString<SFileSourceCache>(reader.readText().trimStart('\uFEFF'))
            }
        }.getOrNull()

        if (preloaded != null && preloaded.items.isNotEmpty()) {
            runCatching { saveSourceCache(preloaded) }
            return@withContext preloaded
        }
        null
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

    private fun appScriptsDir(): File {
        val base = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir
        return File(base, DOWNLOAD_SUBDIR).apply { mkdirs() }
    }

    /**
     * Fast direct streaming download using HttpURLConnection (64 KB buffer) with manual redirect
     * handling so cookies & referer are preserved across sfile.co -> downloadXXXX.sfile.co hops.
     * Starts immediately with real-time progress + speed callbacks and no Android DownloadManager lag.
     */
    suspend fun downloadFileDirect(
        url: String,
        fileName: String,
        userAgent: String,
        referer: String,
        cookies: String?,
        mirrorToPublic: Boolean = false,
        onProgress: (bytesDownloaded: Long, totalBytes: Long, speedBytesPerSec: Long, status: String) -> Unit
    ): File = withContext(Dispatchers.IO) {
        onProgress(0L, -1L, 0L, "Menghubungkan ke server...")

        val cookieMap = LinkedHashMap<String, String>()
        cookies.orEmpty().split(";").forEach { part ->
            val trimmed = part.trim()
            val eq = trimmed.indexOf('=')
            if (eq > 0) cookieMap[trimmed.substring(0, eq).trim()] = trimmed
        }

        var conn: HttpURLConnection? = null
        var lastError: Exception? = null

        for (attempt in 1..3) {
            currentCoroutineContext().ensureActive()
            if (attempt > 1) {
                onProgress(0L, -1L, 0L, "Mencoba ulang koneksi ($attempt/3)...")
                kotlinx.coroutines.delay(500L)
            }
            try {
                var currentUrl = url
                var currentReferer = referer
                var redirects = 0
                var connected: HttpURLConnection? = null

                while (redirects < 8) {
                    currentCoroutineContext().ensureActive()
                    val cookieHeader = cookieMap.values.joinToString("; ")
                    val nextConn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                        requestMethod = "GET"
                        connectTimeout = 10_000
                        readTimeout = 25_000
                        instanceFollowRedirects = false
                        useCaches = false
                        setRequestProperty("User-Agent", userAgent)
                        setRequestProperty("Referer", currentReferer)
                        setRequestProperty("Accept", "*/*")
                        setRequestProperty("Accept-Encoding", "identity")
                        setRequestProperty("Connection", "close")
                        if (cookieHeader.isNotBlank()) {
                            setRequestProperty("Cookie", cookieHeader)
                        }
                    }

                    val code = nextConn.responseCode
                    // Capture any Set-Cookie headers across redirects
                    nextConn.headerFields["Set-Cookie"]?.forEach { setCookie ->
                        val pair = setCookie.substringBefore(';').trim()
                        val eq = pair.indexOf('=')
                        if (eq > 0) cookieMap[pair.substring(0, eq).trim()] = pair
                    }

                    if (code in listOf(301, 302, 303, 307, 308)) {
                        val location = nextConn.getHeaderField("Location")
                        nextConn.disconnect()
                        if (location.isNullOrBlank()) {
                            throw IllegalStateException("Redirect tanpa URL tujuan (HTTP $code)")
                        }
                        currentReferer = currentUrl
                        currentUrl = URL(URL(currentUrl), location).toString()
                        redirects++
                        onProgress(0L, -1L, 0L, "Mengalihkan ke server file...")
                        continue
                    }
                    if (code !in 200..299) {
                        nextConn.disconnect()
                        throw IllegalStateException("Server menolak unduhan (HTTP $code)")
                    }
                    val contentType = nextConn.contentType.orEmpty().lowercase()
                    if (contentType.contains("text/html")) {
                        nextConn.disconnect()
                        throw IllegalStateException("Link unduhan kedaluwarsa, silakan coba unduh lagi")
                    }
                    connected = nextConn
                    break
                }

                if (connected != null) {
                    conn = connected
                    break
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                lastError = e
                if (e is IllegalStateException) throw e
            }
        }

        val activeConn = conn ?: throw (lastError ?: IllegalStateException("Gagal terhubung ke server SFile"))
        val targetDir = appScriptsDir()
        val tempFile = File(targetDir, "$fileName.part")
        val finalFile = File(targetDir, fileName)

        try {
            val totalBytes = activeConn.contentLengthLong
            val buffer = ByteArray(64 * 1024)
            var downloaded = 0L
            var reportedFirstChunk = false
            var lastReportTime = System.currentTimeMillis()
            var lastReportBytes = 0L

            onProgress(0L, totalBytes, 0L, "Mengunduh...")

            BufferedInputStream(activeConn.inputStream, 64 * 1024).use { input ->
                BufferedOutputStream(FileOutputStream(tempFile), 64 * 1024).use { output ->
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val read = input.read(buffer)
                        if (read == -1) break
                        output.write(buffer, 0, read)
                        downloaded += read

                        val now = System.currentTimeMillis()
                        val elapsed = now - lastReportTime
                        if (!reportedFirstChunk || elapsed >= 200L) {
                            reportedFirstChunk = true
                            val deltaBytes = downloaded - lastReportBytes
                            val speed = if (elapsed >= 50L) (deltaBytes * 1000L) / elapsed else 0L
                            onProgress(downloaded, totalBytes, speed, "Mengunduh...")
                            lastReportTime = now
                            lastReportBytes = downloaded
                        }
                    }
                    output.flush()
                }
            }

            if (downloaded <= 0L) {
                tempFile.delete()
                throw IllegalStateException("File unduhan kosong (0 byte)")
            }

            if (finalFile.exists()) finalFile.delete()
            if (!tempFile.renameTo(finalFile)) {
                tempFile.copyTo(finalFile, overwrite = true)
                tempFile.delete()
            }

            onProgress(downloaded, if (totalBytes > 0L) totalBytes else downloaded, 0L, "Menyimpan...")

            // Optionally mirror a copy to public Download/SFileScripts/ so it's visible in File Manager
            if (mirrorToPublic) {
                runCatching { exportToPublicDownloads(finalFile, fileName) }
            }

            finalFile
        } catch (e: Exception) {
            tempFile.delete()
            throw e
        } finally {
            activeConn.disconnect()
        }
    }

    private fun exportToPublicDownloads(sourceFile: File, fileName: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                put(MediaStore.Downloads.MIME_TYPE, "application/zip")
                put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/$DOWNLOAD_SUBDIR")
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return
            resolver.openOutputStream(uri)?.use { out ->
                FileInputStream(sourceFile).use { input ->
                    input.copyTo(out, 64 * 1024)
                }
            }
            values.clear()
            values.put(MediaStore.Downloads.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
        } else {
            val publicDir = File(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                DOWNLOAD_SUBDIR
            ).apply { mkdirs() }
            val dest = File(publicDir, fileName)
            if (dest.absolutePath != sourceFile.absolutePath) {
                sourceFile.copyTo(dest, overwrite = true)
            }
        }
    }

    suspend fun listDownloadedScripts(): List<DownloadedScript> = withContext(Dispatchers.IO) {
        val byKey = LinkedHashMap<String, DownloadedScript>()

        fun dedupeKey(fileName: String, sizeBytes: Long): String {
            // Normalize legacy filenames that had &k=... or extra .zip appended by MediaStore
            val base = fileName
                .lowercase()
                .substringBefore('&')
                .substringBefore('?')
                .removeSuffix(".zip")
                .trim()
            return "$base|$sizeBytes"
        }

        // 1. Primary app external Download/SFileScripts (always readable on Android 8-15)
        appScriptsDir().listFiles()
            ?.filter { it.isFile && !it.name.endsWith(".part") && it.length() > 0L }
            ?.sortedByDescending { it.lastModified() }
            ?.forEach {
                val key = dedupeKey(it.name, it.length())
                byKey.putIfAbsent(
                    key,
                    DownloadedScript(
                        name = it.name.substringBefore('&').substringBefore('?'),
                        sizeBytes = it.length(),
                        lastModified = it.lastModified(),
                        filePath = it.absolutePath
                    )
                )
            }

        // 2. Legacy public Download/SFileScripts (if accessible)
        val publicDir = File(
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
            DOWNLOAD_SUBDIR
        )
        if (publicDir.exists() && publicDir.isDirectory) {
            publicDir.listFiles()
                ?.filter { it.isFile && !it.name.endsWith(".part") && it.length() > 0L }
                ?.sortedByDescending { it.lastModified() }
                ?.forEach {
                    val key = dedupeKey(it.name, it.length())
                    byKey.putIfAbsent(
                        key,
                        DownloadedScript(
                            name = it.name.substringBefore('&').substringBefore('?'),
                            sizeBytes = it.length(),
                            lastModified = it.lastModified(),
                            filePath = it.absolutePath
                        )
                    )
                }
        }

        byKey.values.sortedByDescending { it.lastModified }
    }

    suspend fun deleteDownloadedScript(filePath: String): Boolean = withContext(Dispatchers.IO) {
        val file = File(filePath)
        val deletedPrimary = if (file.exists()) file.delete() else false
        // Also remove matching file in public Download/SFileScripts/ if present
        val publicFile = File(
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
            "$DOWNLOAD_SUBDIR/${file.name}"
        )
        val deletedPublic = if (publicFile.exists() && publicFile.absolutePath != file.absolutePath) {
            publicFile.delete()
        } else false
        deletedPrimary || deletedPublic
    }

    suspend fun deleteAllDownloadedScripts(): Int = withContext(Dispatchers.IO) {
        var count = 0
        appScriptsDir().listFiles()
            ?.filter { it.isFile }
            ?.forEach { if (it.delete()) count++ }
        val publicDir = File(
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
            DOWNLOAD_SUBDIR
        )
        if (publicDir.exists() && publicDir.isDirectory) {
            publicDir.listFiles()
                ?.filter { it.isFile }
                ?.forEach { if (it.delete()) count++ }
        }
        count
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
