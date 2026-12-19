package com.mlskin.manager.core

import java.io.BufferedInputStream
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.util.ArrayDeque
import java.util.zip.ZipInputStream

data class AnalyzedZip(
    val contentRoot: File,
    val detectedLabel: String,
    val files: List<ExtractedFile>
) {
    val totalBytes: Long get() = files.sumOf { it.file.length() }
}

data class ExtractedFile(
    val relativePath: String,
    val file: File
)

object ZipStructureAnalyzer {

    private val KNOWN_MLBB_ASSET_FOLDERS = setOf(
        "art",
        "audio",
        "ui",
        "document",
        "scenes",
        "any",
        "com",
        "version",
        "video",
        "font",
        "shader",
        "localization",
        "lua",
        "android",
        "assetbundle"
    )

    private val IGNORED_NAMES = setOf("__macosx", ".ds_store", "thumbs.db")

    /**
     * Quickly reads normalized relative MLBB asset paths from a ZIP stream
     * without extracting any file contents to disk (used for conflict detection).
     */
    fun listRelativePathsFromZip(inputStream: InputStream): Set<String> {
        val rawPaths = mutableListOf<String>()
        ZipInputStream(BufferedInputStream(inputStream)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                val normalized = entry.name.replace('\\', '/').trimStart('/')
                if (!entry.isDirectory && normalized.isNotEmpty() && !isIgnoredPath(normalized)) {
                    rawPaths.add(normalized)
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
        if (rawPaths.isEmpty()) return emptySet()

        // 1. Prefer content inside a folder literally named "assets"
        val assetsPrefix = rawPaths.firstNotNullOfOrNull { path ->
            val segments = path.split('/')
            val idx = segments.indexOfFirst { it.equals("assets", ignoreCase = true) }
            if (idx >= 0 && idx < segments.lastIndex) {
                segments.subList(0, idx + 1).joinToString("/") + "/"
            } else null
        }
        if (assetsPrefix != null) {
            return rawPaths
                .filter { it.startsWith(assetsPrefix, ignoreCase = true) }
                .map { it.substring(assetsPrefix.length).lowercase() }
                .filter { it.isNotEmpty() }
                .toSet()
        }

        // 2. Otherwise strip wrapper prefix before the first known MLBB asset folder
        val mlbbPrefix = rawPaths.firstNotNullOfOrNull { path ->
            val segments = path.split('/')
            val idx = segments.indexOfFirst { it.lowercase() in KNOWN_MLBB_ASSET_FOLDERS }
            if (idx > 0 && idx < segments.lastIndex) {
                segments.subList(0, idx).joinToString("/") + "/"
            } else null
        }
        return if (mlbbPrefix != null) {
            rawPaths
                .filter { it.startsWith(mlbbPrefix, ignoreCase = true) }
                .map { it.substring(mlbbPrefix.length).lowercase() }
                .filter { it.isNotEmpty() }
                .toSet()
        } else {
            rawPaths.map { it.lowercase() }.toSet()
        }
    }

    /**
     * Extracts a ZIP stream into [destDir] safely (protects against Zip-Slip)
     * and skips macOS/Windows junk files.
     */
    fun extractZip(inputStream: InputStream, destDir: File) {
        destDir.mkdirs()
        val canonicalDest = destDir.canonicalPath + File.separator

        ZipInputStream(BufferedInputStream(inputStream)).use { zis ->
            var entry = zis.nextEntry
            val buffer = ByteArray(16 * 1024)

            while (entry != null) {
                val normalizedName = entry.name.replace('\\', '/').trimStart('/')
                if (normalizedName.isNotEmpty() && !isIgnoredPath(normalizedName)) {
                    val outFile = File(destDir, normalizedName)
                    val canonicalOut = outFile.canonicalPath
                    if (!canonicalOut.startsWith(canonicalDest)) {
                        throw SecurityException("ZIP entry di luar folder target: ${entry.name}")
                    }

                    if (entry.isDirectory) {
                        outFile.mkdirs()
                    } else {
                        outFile.parentFile?.mkdirs()
                        FileOutputStream(outFile).use { fos ->
                            var read: Int
                            while (zis.read(buffer).also { read = it } != -1) {
                                fos.write(buffer, 0, read)
                            }
                        }
                    }
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
    }

    /**
     * Smart-detects where the actual MLBB `assets/` content starts inside the extracted ZIP.
     *
     * Handles common YouTube skin script packaging formats:
     * 1. `.../assets/Art/android/...` -> detects `assets/`
     * 2. `Skin_Gusion_KOF/Art/android/...` -> detects `Skin_Gusion_KOF/`
     * 3. `Art/android/...` directly at root -> detects root
     * 4. Arbitrary single wrapper folder -> unwraps to the folder containing files
     */
    fun analyzeExtractedDir(extractedRoot: File): AnalyzedZip {
        val detected = findBestAssetsRoot(extractedRoot)
        val contentRoot = detected.first
        val label = detected.second

        val extractedFiles = mutableListOf<ExtractedFile>()
        contentRoot.walkTopDown()
            .filter { it.isFile && !isIgnoredPath(it.name) }
            .forEach { file ->
                val relPath = file.relativeTo(contentRoot).path.replace('\\', '/')
                extractedFiles.add(ExtractedFile(relativePath = relPath, file = file))
            }

        if (extractedFiles.isEmpty()) {
            throw IllegalStateException("File ZIP tidak berisi file yang bisa dipasang.")
        }

        return AnalyzedZip(
            contentRoot = contentRoot,
            detectedLabel = label,
            files = extractedFiles.sortedBy { it.relativePath }
        )
    }

    private fun findBestAssetsRoot(root: File): Pair<File, String> {
        // Priority 1: Look for a folder literally named "assets" (BFS so shallowest wins)
        val queue = ArrayDeque<File>()
        queue.add(root)
        while (queue.isNotEmpty()) {
            val dir = queue.removeFirst()
            val children = dir.listFiles()?.filterNot { isIgnoredPath(it.name) }.orEmpty()
            val dirs = children.filter { it.isDirectory }

            val assetsDir = dirs.firstOrNull { it.name.equals("assets", ignoreCase = true) }
            if (assetsDir != null && hasAnyFiles(assetsDir)) {
                val rel = assetsDir.relativeTo(root).path.replace('\\', '/')
                return assetsDir to "Folder '$rel/' terdeteksi otomatis"
            }
            dirs.forEach { queue.add(it) }
        }

        // Priority 2: Look for the shallowest folder containing known MLBB asset subfolders
        queue.clear()
        queue.add(root)
        while (queue.isNotEmpty()) {
            val dir = queue.removeFirst()
            val children = dir.listFiles()?.filterNot { isIgnoredPath(it.name) }.orEmpty()
            val dirs = children.filter { it.isDirectory }
            val matchedFolders = dirs.filter { it.name.lowercase() in KNOWN_MLBB_ASSET_FOLDERS }

            if (matchedFolders.isNotEmpty()) {
                val names = matchedFolders.map { it.name }.sorted().joinToString(", ")
                return dir to "Terdeteksi: $names"
            }
            dirs.forEach { queue.add(it) }
        }

        // Priority 3: Unwrap single nested wrapper directories
        var current = root
        while (true) {
            val children = current.listFiles()?.filterNot { isIgnoredPath(it.name) }.orEmpty()
            if (children.size == 1 && children[0].isDirectory) {
                current = children[0]
            } else {
                break
            }
        }
        val rel = if (current == root) "root ZIP" else current.relativeTo(root).path.replace('\\', '/')
        return current to "Langsung dari $rel"
    }

    private fun hasAnyFiles(dir: File): Boolean {
        return dir.walkTopDown().any { it.isFile && !isIgnoredPath(it.name) }
    }

    private fun isIgnoredPath(path: String): Boolean {
        return path.split('/').any { segment ->
            segment.lowercase() in IGNORED_NAMES
        }
    }
}
