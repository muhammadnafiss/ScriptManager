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
enum class AcquisitionMode(val label: String) {
    CLOUD_SFILE("Cloud SFile"),
    LOCAL_GENERATOR("Buat Otomatis")
}

@Serializable
data class AppSettings(
    val targetAssetsPath: String = DEFAULT_MLBB_ASSETS_PATH,
    val autoBackup: Boolean = true,
    val skipUiFolder: Boolean = true,
    val useGlobalMountNamespace: Boolean = true,
    val mirrorDownloadsToPublic: Boolean = false,
    val autoQueueAfterDownload: Boolean = false,
    val silentRootUpdateInstall: Boolean = true,
    val executionBackend: ExecutionBackend = ExecutionBackend.ROOT,
    val preferredAcquisitionMode: AcquisitionMode = AcquisitionMode.CLOUD_SFILE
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
    val files: List<InstalledFileEntry>,
    val isLocalRecipe: Boolean = false,
    val skippedUiFiles: Int = 0
)

@Serializable
data class AssetLayerSummary(
    val artCount: Int = 0,
    val audioCount: Int = 0,
    val uiCount: Int = 0,
    val otherCount: Int = 0
) {
    val totalCount: Int get() = artCount + audioCount + uiCount + otherCount

    companion object {
        fun fromPaths(paths: Iterable<String>): AssetLayerSummary {
            var art = 0
            var audio = 0
            var ui = 0
            var other = 0
            for (raw in paths) {
                val clean = raw.trimStart('/').lowercase()
                when {
                    clean.startsWith("art/") -> art++
                    clean.startsWith("audio/") -> audio++
                    clean.startsWith("ui/") -> ui++
                    else -> other++
                }
            }
            return AssetLayerSummary(art, audio, ui, other)
        }
    }
}

@Serializable
data class LocalSwapPair(
    val sourceRelativePath: String,
    val targetRelativePath: String,
    val sizeBytes: Long = 0L
)

@Serializable
data class LocalSkinRecipe(
    val id: String,
    val heroName: String,
    val displayName: String,
    val swaps: List<LocalSwapPair>,
    val createdAtMillis: Long,
    val originLabel: String,
    val skippedUiCount: Int = 0,
    val unmatchedCustomCount: Int = 0
) {
    val totalBytes: Long get() = swaps.sumOf { it.sizeBytes }
    val layerSummary: AssetLayerSummary
        get() = AssetLayerSummary.fromPaths(swaps.map { it.targetRelativePath })
}

data class ZipInspectionReport(
    val sourceFileName: String,
    val heroName: String,
    val totalZipFiles: Int,
    val matchedSwaps: List<LocalSwapPair>,
    val uiFilesCount: Int,
    val unmatchedFiles: List<String>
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
    val conflictingSkins: List<String> = emptyList(),
    val layerSummary: AssetLayerSummary? = null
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
