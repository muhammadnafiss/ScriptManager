package com.mlskin.manager.data

import kotlinx.serialization.Serializable

@Serializable
data class SFileSource(
    val id: String,
    val name: String,
    val baseUrl: String,
    val totalFiles: Int = 0,
    val totalPages: Int = 0,
    val indexedPages: Int = 0,
    val lastSyncedAt: Long = 0L,
    val isDefault: Boolean = false
)

@Serializable
data class SFileItem(
    val id: String,
    val title: String,
    val url: String,
    val size: String,
    val iconType: String = "zip",
    val page: Int = 1,
    val orderIndex: Int = 0,
    val sourceId: String = "",
    val sourceName: String = "",
    val uploadDate: String? = null,
    val uploadTimestamp: Long = 0L
)

enum class SortOption(val label: String) {
    NEWEST("Terbaru"),
    OLDEST("Terlama"),
    NAME_ASC("Abjad A-Z"),
    NAME_DESC("Abjad Z-A")
}

@Serializable
data class SFileSourceCache(
    val sourceId: String,
    val sourceName: String = "",
    val totalFiles: Int = 0,
    val totalPages: Int = 0,
    val indexedPages: Int = 0,
    val lastSyncedAt: Long = 0L,
    val items: List<SFileItem> = emptyList()
)

data class ParsedUserPage(
    val sourceName: String?,
    val currentPage: Int,
    val totalPages: Int,
    val totalFiles: Int,
    val items: List<SFileItem>
)

data class SFileDetail(
    val id: String,
    val title: String,
    val fileName: String,
    val url: String,
    val size: String,
    val mimeType: String,
    val uploader: String,
    val uploadDate: String,
    val downloads: String,
    val sha256: String?,
    val archiveSummary: String?,
    val archiveEntries: List<String>,
    val downloadPageUrl: String?
)

data class DownloadedScript(
    val name: String,
    val sizeBytes: Long,
    val lastModified: Long,
    val filePath: String
)

data class ActiveDownload(
    val downloadId: Long,
    val fileName: String,
    val bytesDownloaded: Long = 0L,
    val totalBytes: Long = -1L,
    val speedBytesPerSec: Long = 0L,
    val statusText: String = "Menghubungkan..."
) {
    val progressFraction: Float?
        get() = if (totalBytes > 0L) (bytesDownloaded.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else null
}

data class SyncProgress(
    val completedPages: Int,
    val totalPages: Int,
    val indexedFiles: Int,
    val message: String
)
