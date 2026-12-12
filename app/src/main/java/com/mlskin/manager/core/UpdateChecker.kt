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
    const val GITHUB_REPO = "MLSkinManager"
    const val LATEST_RELEASE_API_URL =
        "https://api.github.com/repos/$GITHUB_OWNER/$GITHUB_REPO/releases/latest"
    const val RELEASES_PAGE_URL =
        "https://github.com/$GITHUB_OWNER/$GITHUB_REPO/releases"

    private val json = Json {
        ignoreUnknownKeys = true
    }

    suspend fun checkLatestRelease(currentVersion: String): UpdateCheckResult =
        withContext(Dispatchers.IO) {
            var connection: HttpURLConnection? = null
            try {
                connection = (URL(LATEST_RELEASE_API_URL).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 8_000
                    readTimeout = 8_000
                    setRequestProperty("Accept", "application/vnd.github+json")
                    setRequestProperty("User-Agent", "MLSkinManager-Android/$currentVersion")
                }

                val responseCode = connection.responseCode
                if (responseCode == HttpURLConnection.HTTP_NOT_FOUND) {
                    return@withContext UpdateCheckResult.Error(
                        "Belum ada release publik di GitHub (pastikan repo Public & sudah ada Release)."
                    )
                }
                if (responseCode !in 200..299) {
                    return@withContext UpdateCheckResult.Error(
                        "Gagal memeriksa update (HTTP $responseCode)."
                    )
                }

                val responseBody = connection.inputStream.bufferedReader().use { it.readText() }
                val release = json.decodeFromString<GitHubReleaseDto>(responseBody)

                if (release.draft) {
                    return@withContext UpdateCheckResult.UpToDate(currentVersion)
                }

                val cleanVersion = normalizeVersion(release.tagName)
                if (!isNewerVersion(cleanVersion, currentVersion)) {
                    return@withContext UpdateCheckResult.UpToDate(currentVersion)
                }

                val apkAsset = release.assets.firstOrNull {
                    it.name.endsWith(".apk", ignoreCase = true)
                }

                val info = AppUpdateInfo(
                    versionName = cleanVersion,
                    releaseTitle = release.name?.takeIf { it.isNotBlank() } ?: "v$cleanVersion",
                    changelog = release.body?.trim().orEmpty(),
                    releaseUrl = release.htmlUrl.ifBlank { RELEASES_PAGE_URL },
                    apkSizeBytes = apkAsset?.size ?: 0L
                )
                UpdateCheckResult.UpdateAvailable(info)
            } catch (e: Exception) {
                UpdateCheckResult.Error(
                    e.message ?: "Tidak dapat terhubung ke GitHub."
                )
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
