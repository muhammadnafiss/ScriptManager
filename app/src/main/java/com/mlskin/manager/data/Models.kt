package com.mlskin.manager.data

import android.net.Uri
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
enum class ExecutionBackend(val label: String) {
    ROOT("Root (su)"),
    SHIZUKU("Shizuku (Non-Root)")
}

@Serializable
data class AppSettings(
    val targetAssetsPath: String = DEFAULT_MLBB_ASSETS_PATH,
    val autoBackup: Boolean = true,
    val useGlobalMountNamespace: Boolean = true,
    val mirrorDownloadsToPublic: Boolean = false,
    val autoQueueAfterDownload: Boolean = false,
    val silentRootUpdateInstall: Boolean = true,
    val executionBackend: ExecutionBackend = ExecutionBackend.ROOT
) {
    fun resolveMlbbPackageName(): String {
        val marker = "/Android/data/"
        val idx = targetAssetsPath.indexOf(marker)
        if (idx >= 0) {
            val after = targetAssetsPath.substring(idx + marker.length)
            val pkg = after.substringBefore('/').trim()
            if (pkg.isNotBlank() && '.' in pkg) return pkg
        }
        return "com.mobile.legends"
    }

    companion object {
        const val DEFAULT_MLBB_ASSETS_PATH =
            "/storage/emulated/0/Android/data/com.mobile.legends/files/dragon2017/assets"

        val PRESET_PATHS = listOf(
            "MLBB Global (Original)" to "/storage/emulated/0/Android/data/com.mobile.legends/files/dragon2017/assets",
            "MLBB Global (/data/media/0)" to "/data/media/0/Android/data/com.mobile.legends/files/dragon2017/assets",
            "MLBB VNG (Vietnam)" to "/storage/emulated/0/Android/data/com.vng.mlbbvn/files/dragon2017/assets",
            "MLBB US (Moba Legends 5v5)" to "/storage/emulated/0/Android/data/com.mobilelegends.hwag/files/dragon2017/assets"
        )
    }
}

@Serializable
data class InstalledFileEntry(
    val relativePath: String,
    val existedBefore: Boolean,
    val backupRelativePath: String? = null,
    val sizeBytes: Long = 0L,
    val originalSizeBytes: Long? = null
)

@Serializable
data class InstalledSkinRecord(
    val id: String,
    val displayName: String,
    val sourceFileName: String,
    val installedAtMillis: Long,
    val targetBasePath: String,
    val detectedRootLabel: String,
    val hasBackup: Boolean,
    val totalFiles: Int,
    val totalBytes: Long,
    val files: List<InstalledFileEntry>
)

enum class QueueItemStatus {
    PENDING,
    EXTRACTING,
    BACKING_UP,
    INSTALLING,
    SUCCESS,
    FAILED
}

data class QueueItem(
    val id: String,
    val uri: Uri,
    val fileName: String,
    val status: QueueItemStatus = QueueItemStatus.PENDING,
    val detectedStructure: String? = null,
    val fileCount: Int = 0,
    val message: String? = null,
    val conflictingSkins: List<String> = emptyList()
)

data class RootCheckResult(
    val isRooted: Boolean,
    val suVersion: String = "",
    val targetExists: Boolean = false,
    val errorMessage: String? = null
)

@Serializable
data class GitHubAssetDto(
    val name: String = "",
    val size: Long = 0L,
    @SerialName("browser_download_url")
    val browserDownloadUrl: String = ""
)

@Serializable
data class GitHubReleaseDto(
    @SerialName("tag_name")
    val tagName: String = "",
    val name: String? = null,
    val body: String? = null,
    @SerialName("html_url")
    val htmlUrl: String = "",
    val draft: Boolean = false,
    val prerelease: Boolean = false,
    val assets: List<GitHubAssetDto> = emptyList()
)

data class AppUpdateInfo(
    val versionName: String,
    val releaseTitle: String,
    val changelog: String,
    val releaseUrl: String,
    val apkSizeBytes: Long,
    val apkDownloadUrl: String = ""
)
