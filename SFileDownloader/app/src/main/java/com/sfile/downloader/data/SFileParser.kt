package com.sfile.downloader.data

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

object SFileParser {

    private val json = Json { ignoreUnknownKeys = true }

    private val h1TitleRegex = Regex("""<h1[^>]*>(.*?)</h1>""", RegexOption.DOT_MATCHES_ALL)
    private val totalFilesRegex = Regex("""Total:\s*([\d.,]+)\s*files?""", RegexOption.IGNORE_CASE)
    private val paginationRegex = Regex(
        """Page\s*<span[^>]*>\s*([\d.,]+)\s*</span>\s*of\s*<span[^>]*>\s*([\d.,]+)\s*</span>""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )

    // Matches each item card on sfile.co/user/<id>/files
    private val itemBlockRegex = Regex(
        """smallicon/([a-zA-Z0-9_-]+)\.svg.*?<div[^>]*class="[^"]*min-w-0\s+flex-1[^"]*"[^>]*>\s*<a\s+href="(https?://sfile\.(?:co|mobi)/([A-Za-z0-9_-]+))"[^>]*>(.*?)</a>\s*<p[^>]*>(.*?)</p>""",
        setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE)
    )

    // Fallback if icon structure changes
    private val fallbackItemRegex = Regex(
        """<div[^>]*class="[^"]*min-w-0\s+flex-1[^"]*"[^>]*>\s*<a\s+href="(https?://sfile\.(?:co|mobi)/([A-Za-z0-9_-]+))"[^>]*>(.*?)</a>\s*<p[^>]*>(.*?)</p>""",
        setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE)
    )

    private val ldJsonRegex = Regex(
        """<script\s+type="application/ld\+json"\s*>(.*?)</script>""",
        setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE)
    )
    private val downloadUrlRegex = Regex("""data-dw-url="([^"]+)"""")
    private val downloadsCountRegex = Regex(
        """(?:Diunduh|Downloads?):\s*<span[^>]*>([\d.,]+)</span>""",
        RegexOption.IGNORE_CASE
    )
    private val archiveSummaryRegex = Regex(
        """(?:Isi arsip|Archive contents):\s*<span[^>]*>([^<]+)</span>\s*,?\s*([^<\n]*)""",
        RegexOption.IGNORE_CASE
    )
    private val archiveEntryRegex = Regex("""<li\s+class="break-all"[^>]*>(.*?)</li>""", RegexOption.DOT_MATCHES_ALL)
    private val sha256Regex = Regex("""SHA-256:\s*<span[^>]*>([a-fA-F0-9]{64})</span>""")

    fun normalizeUserFilesUrl(rawInput: String): Pair<String, String>? {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return null

        // Direct user ID (digits or alphanumeric)
        if (Regex("""^[A-Za-z0-9_-]{4,64}$""").matches(trimmed)) {
            return trimmed to "https://sfile.co/user/$trimmed/files"
        }

        val urlMatch = Regex(
            """https?://(?:www\.)?sfile\.(?:co|mobi)/user/([A-Za-z0-9_-]+)(?:/files)?""",
            RegexOption.IGNORE_CASE
        ).find(trimmed)

        if (urlMatch != null) {
            val userId = urlMatch.groupValues[1]
            return userId to "https://sfile.co/user/$userId/files"
        }

        return null
    }

    fun parseUserFilesPage(
        html: String,
        requestedPage: Int,
        sourceId: String = "",
        fallbackSourceName: String = ""
    ): ParsedUserPage {
        val sourceName = h1TitleRegex.find(html)?.groupValues?.get(1)?.let { cleanText(it) }
        val resolvedSourceName = sourceName?.takeIf { it.isNotBlank() } ?: fallbackSourceName

        val totalFiles = totalFilesRegex.find(html)?.groupValues?.get(1)
            ?.replace(".", "")
            ?.replace(",", "")
            ?.toIntOrNull() ?: 0

        val pageMatch = paginationRegex.find(html)
        val currentPage = pageMatch?.groupValues?.get(1)
            ?.replace(".", "")?.replace(",", "")?.toIntOrNull() ?: requestedPage
        val totalPages = pageMatch?.groupValues?.get(2)
            ?.replace(".", "")?.replace(",", "")?.toIntOrNull()
            ?: if (totalFiles > 0) ((totalFiles + 24) / 25) else 1

        val items = mutableListOf<SFileItem>()
        val seenIds = HashSet<String>()
        var posInPage = 0

        for (match in itemBlockRegex.findAll(html)) {
            val iconType = match.groupValues[1].lowercase()
            val url = match.groupValues[2].trim()
            val id = match.groupValues[3].trim()
            val title = cleanText(match.groupValues[4])
            val size = cleanText(match.groupValues[5])
            if (id.isNotEmpty() && title.isNotEmpty() && seenIds.add(id)) {
                items.add(
                    SFileItem(
                        id = id,
                        title = title,
                        url = url,
                        size = size,
                        iconType = iconType,
                        page = currentPage,
                        orderIndex = ((currentPage - 1) * 25) + posInPage,
                        sourceId = sourceId,
                        sourceName = resolvedSourceName
                    )
                )
                posInPage++
            }
        }

        if (items.isEmpty()) {
            for (match in fallbackItemRegex.findAll(html)) {
                val url = match.groupValues[1].trim()
                val id = match.groupValues[2].trim()
                val title = cleanText(match.groupValues[3])
                val size = cleanText(match.groupValues[4])
                if (id.isNotEmpty() && title.isNotEmpty() && seenIds.add(id)) {
                    items.add(
                        SFileItem(
                            id = id,
                            title = title,
                            url = url,
                            size = size,
                            iconType = inferIconType(title),
                            page = currentPage,
                            orderIndex = ((currentPage - 1) * 25) + posInPage,
                            sourceId = sourceId,
                            sourceName = resolvedSourceName
                        )
                    )
                    posInPage++
                }
            }
        }

        return ParsedUserPage(
            sourceName = sourceName,
            currentPage = currentPage,
            totalPages = maxOf(1, totalPages),
            totalFiles = maxOf(totalFiles, items.size),
            items = items
        )
    }

    fun parseUploadDateOnly(html: String): Pair<String, Long>? {
        val ldRaw = ldJsonRegex.find(html)?.groupValues?.get(1)?.trim()
        if (!ldRaw.isNullOrEmpty()) {
            val iso = runCatching {
                val parsed = json.parseToJsonElement(ldRaw)
                val mediaObj: JsonObject? = when (parsed) {
                    is JsonArray -> parsed.firstOrNull {
                        it.jsonObject["@type"]?.jsonPrimitive?.contentOrNull == "MediaObject"
                    }?.jsonObject
                    is JsonObject -> parsed
                    else -> null
                }
                mediaObj?.get("uploadDate")?.jsonPrimitive?.contentOrNull
            }.getOrNull()
            if (!iso.isNullOrBlank()) {
                val datePart = iso.substringBefore("T")
                val ts = parseIsoTimestamp(iso)
                return datePart to ts
            }
        }
        return null
    }

    fun parseIsoTimestamp(iso: String): Long {
        val dateOnly = iso.substringBefore("T").trim()
        val fullFormats = listOf(
            "yyyy-MM-dd'T'HH:mm:ssXXX",
            "yyyy-MM-dd'T'HH:mm:ss",
            "yyyy-MM-dd"
        )
        for (pattern in fullFormats) {
            val parsed = runCatching {
                SimpleDateFormat(pattern, Locale.US).apply {
                    timeZone = TimeZone.getTimeZone("UTC")
                }.parse(if (pattern == "yyyy-MM-dd") dateOnly else iso)?.time
            }.getOrNull()
            if (parsed != null && parsed > 0L) return parsed
        }
        return 0L
    }

    fun parseFileDetailPage(html: String, item: SFileItem): SFileDetail {
        var fileName = item.title
        var size = item.size
        var mimeType = "application/zip"
        var uploader = "-"
        var uploadDate = "-"
        var sha256: String? = null

        val ldRaw = ldJsonRegex.find(html)?.groupValues?.get(1)?.trim()
        if (!ldRaw.isNullOrEmpty()) {
            runCatching {
                val parsed = json.parseToJsonElement(ldRaw)
                val mediaObj: JsonObject? = when (parsed) {
                    is JsonArray -> parsed.firstOrNull {
                        it.jsonObject["@type"]?.jsonPrimitive?.contentOrNull == "MediaObject"
                    }?.jsonObject
                    is JsonObject -> parsed
                    else -> null
                }
                if (mediaObj != null) {
                    mediaObj["name"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }?.let { fileName = it }
                    mediaObj["contentSize"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }?.let { size = it }
                    mediaObj["encodingFormat"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }?.let { mimeType = it }
                    mediaObj["sha256"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }?.let { sha256 = it }
                    mediaObj["uploadDate"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }?.let {
                        uploadDate = it.substringBefore("T")
                    }
                    mediaObj["author"]?.jsonObject?.get("name")?.jsonPrimitive?.contentOrNull
                        ?.takeIf { it.isNotBlank() }?.let { uploader = it }
                }
            }
        }

        if (sha256 == null) {
            sha256 = sha256Regex.find(html)?.groupValues?.get(1)
        }

        val downloads = downloadsCountRegex.find(html)?.groupValues?.get(1) ?: "0"
        val archiveMatch = archiveSummaryRegex.find(html)
        val archiveSummary = archiveMatch?.let {
            val part1 = cleanText(it.groupValues[1])
            val part2 = cleanText(it.groupValues[2])
            if (part2.isNotEmpty()) "$part1, $part2" else part1
        }
        val archiveEntries = archiveEntryRegex.findAll(html)
            .map { cleanText(it.groupValues[1]) }
            .filter { it.isNotEmpty() }
            .toList()

        val downloadPageUrl = downloadUrlRegex.find(html)?.groupValues?.get(1)?.let { cleanText(it) }

        return SFileDetail(
            id = item.id,
            title = item.title,
            fileName = fileName,
            url = item.url,
            size = size,
            mimeType = mimeType,
            uploader = uploader,
            uploadDate = uploadDate,
            downloads = downloads,
            sha256 = sha256,
            archiveSummary = archiveSummary,
            archiveEntries = archiveEntries,
            downloadPageUrl = downloadPageUrl
        )
    }

    private fun inferIconType(title: String): String {
        val lower = title.lowercase()
        return when {
            lower.endsWith(".apk") -> "apk"
            lower.endsWith(".rar") -> "rar"
            lower.endsWith(".7z") -> "7z"
            else -> "zip"
        }
    }

    fun cleanText(raw: String): String {
        return raw
            .replace(Regex("<[^>]+>"), "")
            .replace("&amp;", "&")
            .replace("&#039;", "'")
            .replace("&#39;", "'")
            .replace("&apos;", "'")
            .replace("&quot;", "\"")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&nbsp;", " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }
}
