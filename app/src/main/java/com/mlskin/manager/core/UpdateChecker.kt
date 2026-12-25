package com.mlskin.manager.core

import com.mlskin.manager.data.AppUpdateInfo
import com.mlskin.manager.data.GitHubReleaseDto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

sealed interface UpdateCheckResult {
    data class UpdateAvailable(val info: AppUpdateInfo) : UpdateCheckResult
    data class UpToDate(val currentVersion: String) : UpdateCheckResult
    data class Error(val message: String) : UpdateCheckResult
}

object UpdateChecker {

    const val GITHUB_OWNER = "muhammadnafiss"
    const val GITHUB_REPO = "ScriptManager"
    const val LATEST_RELEASE_API_URL =
        "https://api.github.com/repos/$GITHUB_OWNER/$GITHUB_REPO/releases/latest"
    const val LATEST_RELEASE_WEB_URL =
        "https://github.com/$GITHUB_OWNER/$GITHUB_REPO/releases/latest"
    const val RELEASES_ATOM_URL =
        "https://github.com/$GITHUB_OWNER/$GITHUB_REPO/releases.atom"
    const val RELEASES_PAGE_URL =
        "https://github.com/$GITHUB_OWNER/$GITHUB_REPO/releases"

    private val json = Json {
        ignoreUnknownKeys = true
    }

    fun buildDirectApkUrl(rawTag: String): String {
        val tag = rawTag.trim().let { if (it.startsWith("v", ignoreCase = true)) it else "v$it" }
        return "https://github.com/$GITHUB_OWNER/$GITHUB_REPO/releases/download/$tag/ScriptManager-$tag.apk"
    }

    suspend fun checkLatestRelease(currentVersion: String): UpdateCheckResult =
        withContext(Dispatchers.IO) {
            // 1. Try GitHub web redirect first (no 60/hr IP rate-limit on mobile CGNAT!)
            val webLatest = fetchLatestViaWebRedirect(currentVersion)

            // 2. Try GitHub API for full details (APK size + markdown changelog + exact asset URL)
            val apiResult = fetchLatestViaApi(currentVersion)

            if (apiResult != null) {
                if (apiResult.draft || apiResult.prerelease || isPrereleaseTag(apiResult.tagName)) {
                    return@withContext UpdateCheckResult.UpToDate(currentVersion)
                }
                val cleanVersion = normalizeVersion(apiResult.tagName)
                if (!isNewerVersion(cleanVersion, currentVersion)) {
                    return@withContext UpdateCheckResult.UpToDate(currentVersion)
                }
                val apkAsset = apiResult.assets.firstOrNull {
                    it.name.endsWith(".apk", ignoreCase = true)
                }
                val directUrl = apkAsset?.browserDownloadUrl?.takeIf { it.isNotBlank() }
                    ?: buildDirectApkUrl(apiResult.tagName)
                return@withContext UpdateCheckResult.UpdateAvailable(
                    AppUpdateInfo(
                        versionName = cleanVersion,
                        releaseTitle = apiResult.name?.takeIf { it.isNotBlank() } ?: "v$cleanVersion",
                        changelog = apiResult.body?.trim().orEmpty(),
                        releaseUrl = apiResult.htmlUrl.ifBlank { RELEASES_PAGE_URL },
                        apkSizeBytes = apkAsset?.size ?: 0L,
                        apkDownloadUrl = directUrl
                    )
                )
            }

            // 3. Fallback when api.github.com is rate-limited (HTTP 403 on shared mobile IP)
            if (webLatest != null) {
                val (rawTag, releaseUrl) = webLatest
                if (isPrereleaseTag(rawTag)) {
                    return@withContext UpdateCheckResult.UpToDate(currentVersion)
                }
                val cleanVersion = normalizeVersion(rawTag)
                if (!isNewerVersion(cleanVersion, currentVersion)) {
                    return@withContext UpdateCheckResult.UpToDate(currentVersion)
                }
                val atomChangelog = fetchChangelogFromAtom(currentVersion).orEmpty()
                return@withContext UpdateCheckResult.UpdateAvailable(
                    AppUpdateInfo(
                        versionName = cleanVersion,
                        releaseTitle = "v$cleanVersion",
                        changelog = atomChangelog,
                        releaseUrl = releaseUrl,
                        apkSizeBytes = 0L,
                        apkDownloadUrl = buildDirectApkUrl(rawTag)
                    )
                )
            }

            UpdateCheckResult.Error(
                "Tidak dapat memeriksa pembaruan. Pastikan koneksi internet aktif."
            )
        }

    /**
     * Downloads the APK directly from GitHub Releases (following cross-host redirects to
     * objects.githubusercontent.com) into [destFile], reporting byte progress.
     */
    suspend fun downloadApk(
        downloadUrl: String,
        destFile: File,
        currentVersion: String,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        val tempFile = File(destFile.parentFile, "${destFile.name}.part")
        var connection: HttpURLConnection? = null
        try {
            destFile.parentFile?.mkdirs()
            if (tempFile.exists()) tempFile.delete()

            var currentUrl = downloadUrl
            var redirectCount = 0
            while (true) {
                currentCoroutineContext().ensureActive()
                val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    instanceFollowRedirects = false
                    connectTimeout = 15_000
                    readTimeout = 30_000
                    setRequestProperty("User-Agent", "ScriptManager-Android/$currentVersion")
                    setRequestProperty("Accept", "application/octet-stream, application/vnd.android.package-archive, */*")
                }
                val code = conn.responseCode
                if (code in 300..399 && redirectCount < 6) {
                    val location = conn.getHeaderField("Location")
                    conn.disconnect()
                    if (location.isNullOrBlank()) {
                        throw IllegalStateException("Redirect URL kosong (HTTP $code)")
                    }
                    currentUrl = if (location.startsWith("http")) {
                        location
                    } else {
                        URL(URL(currentUrl), location).toString()
                    }
                    redirectCount++
                } else {
                    connection = conn
                    break
                }
            }

            val conn = connection ?: throw IllegalStateException("Gagal membuka koneksi unduhan.")
            val responseCode = conn.responseCode
            if (responseCode !in 200..299) {
                throw IllegalStateException("Server mengembalikan HTTP $responseCode")
            }

            val totalBytes = conn.contentLengthLong.coerceAtLeast(0L)
            var downloadedBytes = 0L
            var lastEmitTime = 0L

            conn.inputStream.use { input ->
                FileOutputStream(tempFile).use { output ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val read = input.read(buffer)
                        if (read == -1) break
                        output.write(buffer, 0, read)
                        downloadedBytes += read

                        val now = System.currentTimeMillis()
                        if (now - lastEmitTime >= 100L) {
                            lastEmitTime = now
                            onProgress(downloadedBytes, totalBytes)
                        }
                    }
                    output.flush()
                }
            }

            onProgress(downloadedBytes, if (totalBytes > 0L) totalBytes else downloadedBytes)

            if (totalBytes > 0L && downloadedBytes != totalBytes) {
                throw IllegalStateException("Unduhan tidak lengkap ($downloadedBytes / $totalBytes byte).")
            }

            if (downloadedBytes < 100_000L) {
                throw IllegalStateException("File APK tidak valid atau terlalu kecil.")
            }

            if (!isValidApkHeader(tempFile)) {
                throw IllegalStateException("File unduhan bukan APK yang valid (header ZIP rusak).")
            }

            if (destFile.exists()) destFile.delete()
            if (!tempFile.renameTo(destFile)) {
                tempFile.copyTo(destFile, overwrite = true)
                tempFile.delete()
            }

            Result.success(destFile)
        } catch (e: Exception) {
            tempFile.delete()
            Result.failure(e)
        } finally {
            connection?.disconnect()
        }
    }

    private fun isValidApkHeader(file: File): Boolean {
        return runCatching {
            if (file.length() < 4L) return@runCatching false
            val header = ByteArray(4)
            file.inputStream().use { input ->
                if (input.read(header) != 4) return@runCatching false
            }
            // APK is a ZIP archive: local file header (PK\x03\x04) or empty archive (PK\x05\x06)
            header[0] == 0x50.toByte() &&
                header[1] == 0x4B.toByte() &&
                ((header[2] == 0x03.toByte() && header[3] == 0x04.toByte()) ||
                    (header[2] == 0x05.toByte() && header[3] == 0x06.toByte()))
        }.getOrDefault(false)
    }

    /**
     * Resolves `github.com/<owner>/<repo>/releases/latest` 302 redirect to `/releases/tag/<tag>`.
     * Does not count against GitHub's 60 req/hr unauthenticated REST API rate limit.
     */
    private fun fetchLatestViaWebRedirect(currentVersion: String): Pair<String, String>? {
        var connection: HttpURLConnection? = null
        return try {
            connection = (URL(LATEST_RELEASE_WEB_URL).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                instanceFollowRedirects = false
                connectTimeout = 8_000
                readTimeout = 8_000
                setRequestProperty("User-Agent", "ScriptManager-Android/$currentVersion")
            }
            val code = connection.responseCode
            val location = connection.getHeaderField("Location")
            if (code in 300..399 && !location.isNullOrBlank() && location.contains("/releases/tag/")) {
                val tag = location.substringAfter("/releases/tag/").substringBefore('?').trim('/')
                if (tag.isNotBlank()) {
                    val fullUrl = if (location.startsWith("http")) {
                        location
                    } else {
                        "https://github.com$location"
                    }
                    tag to fullUrl
                } else {
                    null
                }
            } else {
                null
            }
        } catch (_: Exception) {
            null
        } finally {
            connection?.disconnect()
        }
    }

    private fun fetchLatestViaApi(currentVersion: String): GitHubReleaseDto? {
        var connection: HttpURLConnection? = null
        return try {
            connection = (URL(LATEST_RELEASE_API_URL).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 6_000
                readTimeout = 6_000
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "ScriptManager-Android/$currentVersion")
            }
            if (connection.responseCode !in 200..299) return null
            val body = connection.inputStream.bufferedReader().use { it.readText() }
            json.decodeFromString<GitHubReleaseDto>(body)
        } catch (_: Exception) {
            null
        } finally {
            connection?.disconnect()
        }
    }

    /**
     * Extracts plain-text changelog of the latest release from GitHub's public Atom feed
     * (not subject to REST API rate limits).
     */
    private fun fetchChangelogFromAtom(currentVersion: String): String? {
        var connection: HttpURLConnection? = null
        return try {
            connection = (URL(RELEASES_ATOM_URL).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 6_000
                readTimeout = 6_000
                setRequestProperty("User-Agent", "ScriptManager-Android/$currentVersion")
            }
            if (connection.responseCode !in 200..299) return null
            val xml = connection.inputStream.bufferedReader().use { it.readText() }
            val firstEntry = xml.substringAfter("<entry>", "").substringBefore("</entry>", "")
            if (firstEntry.isBlank()) return null
            val rawContent = Regex("<content[^>]*>(.*?)</content>", RegexOption.DOT_MATCHES_ALL)
                .find(firstEntry)
                ?.groupValues
                ?.getOrNull(1)
                ?: return null

            val decoded = rawContent
                .replace("&amp;", "&")
                .replace("&lt;", "<")
                .replace("&gt;", ">")
                .replace("&quot;", "\"")
                .replace("&#39;", "'")
                .replace("&amp;", "&")
                .replace(Regex("<li>\\s*"), "• ")
                .replace(Regex("</(li|p|h[1-6]|div)>"), "\n")
                .replace(Regex("<br\\s*/?>"), "\n")
                .replace(Regex("<[^>]+>"), "")
                .lines()
                .map { it.trim() }
                .filter { it.isNotBlank() }
                .joinToString("\n")

            decoded.takeIf { it.isNotBlank() }
        } catch (_: Exception) {
            null
        } finally {
            connection?.disconnect()
        }
    }

    internal fun normalizeVersion(raw: String): String {
        return raw.trim().removePrefix("v").removePrefix("V")
    }

    internal fun isPrereleaseTag(raw: String): Boolean {
        val normalized = normalizeVersion(raw).lowercase()
        return '-' in normalized && (
            "beta" in normalized ||
                "alpha" in normalized ||
                "rc" in normalized ||
                "dev" in normalized ||
                "pre" in normalized
            )
    }

    internal fun isNewerVersion(latest: String, current: String): Boolean {
        val latestClean = normalizeVersion(latest)
        val currentClean = normalizeVersion(current)
        val latestParts = parseVersionParts(latestClean)
        val currentParts = parseVersionParts(currentClean)
        val maxLen = maxOf(latestParts.size, currentParts.size)
        for (i in 0 until maxLen) {
            val l = latestParts.getOrElse(i) { 0 }
            val c = currentParts.getOrElse(i) { 0 }
            if (l != c) return l > c
        }
        // Same numeric core (e.g. 2.2.0 vs 2.2.0-beta.1): stable release is newer than pre-release
        val latestIsPre = '-' in latestClean
        val currentIsPre = '-' in currentClean
        return !latestIsPre && currentIsPre
    }

    private fun parseVersionParts(version: String): List<Int> {
        val core = normalizeVersion(version).substringBefore('-')
        return core.split('.').map { part ->
            part.takeWhile { it.isDigit() }.toIntOrNull() ?: 0
        }
    }
}
