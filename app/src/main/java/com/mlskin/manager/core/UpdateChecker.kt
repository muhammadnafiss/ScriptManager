package com.mlskin.manager.core

import com.mlskin.manager.data.AppUpdateInfo
import com.mlskin.manager.data.GitHubReleaseDto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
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

    suspend fun checkLatestRelease(currentVersion: String): UpdateCheckResult =
        withContext(Dispatchers.IO) {
            // 1. Try GitHub web redirect first (no 60/hr IP rate-limit on mobile CGNAT!)
            val webLatest = fetchLatestViaWebRedirect(currentVersion)

            // 2. Try GitHub API for full details (APK size + markdown changelog)
            val apiResult = fetchLatestViaApi(currentVersion)

            if (apiResult != null) {
                if (apiResult.draft) {
                    return@withContext UpdateCheckResult.UpToDate(currentVersion)
                }
                val cleanVersion = normalizeVersion(apiResult.tagName)
                if (!isNewerVersion(cleanVersion, currentVersion)) {
                    return@withContext UpdateCheckResult.UpToDate(currentVersion)
                }
                val apkAsset = apiResult.assets.firstOrNull {
                    it.name.endsWith(".apk", ignoreCase = true)
                }
                return@withContext UpdateCheckResult.UpdateAvailable(
                    AppUpdateInfo(
                        versionName = cleanVersion,
                        releaseTitle = apiResult.name?.takeIf { it.isNotBlank() } ?: "v$cleanVersion",
                        changelog = apiResult.body?.trim().orEmpty(),
                        releaseUrl = apiResult.htmlUrl.ifBlank { RELEASES_PAGE_URL },
                        apkSizeBytes = apkAsset?.size ?: 0L
                    )
                )
            }

            // 3. Fallback when api.github.com is rate-limited (HTTP 403 on shared mobile IP)
            if (webLatest != null) {
                val (rawTag, releaseUrl) = webLatest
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
                        apkSizeBytes = 0L
                    )
                )
            }

            UpdateCheckResult.Error(
                "Tidak dapat memeriksa pembaruan. Pastikan koneksi internet aktif."
            )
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

    internal fun isNewerVersion(latest: String, current: String): Boolean {
        val latestParts = parseVersionParts(latest)
        val currentParts = parseVersionParts(current)
        val maxLen = maxOf(latestParts.size, currentParts.size)
        for (i in 0 until maxLen) {
            val l = latestParts.getOrElse(i) { 0 }
            val c = currentParts.getOrElse(i) { 0 }
            if (l != c) return l > c
        }
        return false
    }

    private fun parseVersionParts(version: String): List<Int> {
        val core = normalizeVersion(version).substringBefore('-')
        return core.split('.').map { part ->
            part.takeWhile { it.isDigit() }.toIntOrNull() ?: 0
        }
    }
}
