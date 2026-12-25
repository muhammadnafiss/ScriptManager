package com.mlskin.manager.core

import android.content.Context
import android.net.Uri
import com.mlskin.manager.data.AppSettings
import com.mlskin.manager.data.ExecutionBackend
import com.mlskin.manager.data.HeroIconRepository
import com.mlskin.manager.data.LocalSkinRecipe
import com.mlskin.manager.data.LocalSwapPair
import com.mlskin.manager.data.StorageRepository
import com.mlskin.manager.data.ZipInspectionReport
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest
import java.util.UUID

object LocalSkinGenerator {

    private data class ParsedVariantFile(
        val relativePath: String,
        val sizeBytes: Long,
        val folderPrefix: String,
        val heroKey: String,
        val slotNumber: Int,
        val slotRaw: String,
        val componentTail: String
    )

    // Common MLBB internal pinyin / numeric codenames -> Canonical Hero Name
    private val INTERNAL_HERO_ALIASES = mapOf(
        "guxin" to "Gusion",
        "ling" to "Ling",
        "fanny" to "Fanny",
        "saber" to "Saber",
        "alucard" to "Alucard",
        "miya" to "Miya",
        "balmond" to "Balmond",
        "nana" to "Nana",
        "tigreal" to "Tigreal",
        "alice" to "Alice",
        "karina" to "Karina",
        "akai" to "Akai",
        "franco" to "Franco",
        "bane" to "Bane",
        "bruno" to "Bruno",
        "clint" to "Clint",
        "rafaela" to "Rafaela",
        "eudora" to "Eudora",
        "zilong" to "Zilong",
        "layla" to "Layla",
        "minotaur" to "Minotaur",
        "lolita" to "Lolita",
        "hayabusa" to "Hayabusa",
        "freya" to "Freya",
        "gord" to "Gord",
        "natalia" to "Natalia",
        "kagura" to "Kagura",
        "chou" to "Chou",
        "sun" to "Sun",
        "alpha" to "Alpha",
        "ruby" to "Ruby",
        "moskov" to "Moskov",
        "johnson" to "Johnson",
        "cyclops" to "Cyclops",
        "estes" to "Estes",
        "hilda" to "Hilda",
        "aurora" to "Aurora",
        "lapulapu" to "Lapu-Lapu",
        "vexana" to "Vexana",
        "roger" to "Roger",
        "karrie" to "Karrie",
        "gatotkaca" to "Gatotkaca",
        "harley" to "Harley",
        "irithel" to "Irithel",
        "grock" to "Grock",
        "argus" to "Argus",
        "odette" to "Odette",
        "lancelot" to "Lancelot",
        "diggie" to "Diggie",
        "hylos" to "Hylos",
        "zhask" to "Zhask",
        "helcurt" to "Helcurt",
        "pharsa" to "Pharsa",
        "lesley" to "Lesley",
        "jawhead" to "Jawhead",
        "angela" to "Angela",
        "gusion" to "Gusion",
        "valir" to "Valir",
        "martis" to "Martis",
        "uranus" to "Uranus",
        "hanabi" to "Hanabi",
        "lunox" to "Lunox",
        "hanzo" to "Hanzo",
        "aldous" to "Aldous",
        "claude" to "Claude",
        "selena" to "Selena",
        "kimmy" to "Kimmy",
        "thamuz" to "Thamuz",
        "harith" to "Harith",
        "leomord" to "Leomord",
        "kadita" to "Kadita",
        "badang" to "Badang",
        "guinevere" to "Guinevere",
        "khufra" to "Khufra",
        "granger" to "Granger",
        "esmeralda" to "Esmeralda",
        "terizla" to "Terizla",
        "dyrroth" to "Dyrroth",
        "lylia" to "Lylia",
        "baxia" to "Baxia",
        "masha" to "Masha",
        "wanwan" to "Wanwan",
        "silvanna" to "Silvanna",
        "cecilion" to "Cecilion",
        "carmilla" to "Carmilla",
        "atlas" to "Atlas",
        "benedetta" to "Benedetta",
        "khaleed" to "Khaleed",
        "barats" to "Barats",
        "brody" to "Brody",
        "mathilda" to "Mathilda",
        "paquito" to "Paquito",
        "gloo" to "Gloo",
        "beatrix" to "Beatrix",
        "phoveus" to "Phoveus",
        "natan" to "Natan",
        "aulus" to "Aulus",
        "aamon" to "Aamon",
        "valentina" to "Valentina",
        "edith" to "Edith",
        "floryn" to "Floryn",
        "yin" to "Yin",
        "melissa" to "Melissa",
        "xavier" to "Xavier",
        "julian" to "Julian",
        "fredrinn" to "Fredrinn",
        "joy" to "Joy",
        "novaria" to "Novaria",
        "arlott" to "Arlott",
        "ixia" to "Ixia",
        "nolan" to "Nolan",
        "cici" to "Cici",
        "chip" to "Chip",
        "zhuxin" to "Zhuxin",
        "suyou" to "Suyou",
        "lukas" to "Lukas",
        "kalea" to "Kalea",
        "zetian" to "Zetian",
        "obsidia" to "Obsidia",
        "sora" to "Sora",
        "marcel" to "Marcel",
        "hirara" to "Hirara",
        "dori" to "Dori"
    )

    // Pattern 1: explicit `_skin01` / `skin01` marker
    private val SKIN_TOKEN_REGEX =
        Regex("""^([a-z0-9_]+?)[_-]?skin0*(\d{1,2})([_.-].+)$""", RegexOption.IGNORE_CASE)

    // Pattern 2: `hero10101_...` or `10101_...` (3-digit hero ID + 2-digit skin slot 01..25)
    private val HERO_NUMERIC_SLOT_REGEX =
        Regex("""^(hero[_-]?\d{3}|\d{3})(\d{2})([_.-].+)$""", RegexOption.IGNORE_CASE)

    // Pattern 3: `<alphastem>01_...` or `<alphastem>_01_...`
    private val ALPHA_STEM_SLOT_REGEX =
        Regex("""^([a-z]{3,20})[_-]?(\d{2})([_.-].+)$""", RegexOption.IGNORE_CASE)

    private suspend fun execPrivileged(
        context: Context,
        script: String,
        settings: AppSettings
    ): ShellResult {
        return when (settings.executionBackend) {
            ExecutionBackend.SHIZUKU -> ShizukuBackend.exec(context, script)
            ExecutionBackend.ROOT -> RootShell.exec(script, settings.useGlobalMountNamespace)
        }
    }

    /**
     * Pure parser that turns `relativePath|sizeBytes` lines from MLBB `Art/` and `Audio/`
     * into ready-to-apply [LocalSkinRecipe] variants (always skipping `UI/`).
     */
    internal fun groupScannedFilesIntoRecipes(
        fileLines: List<String>,
        resolveHeroName: (String) -> String?
    ): List<LocalSkinRecipe> {
        val parsed = ArrayList<ParsedVariantFile>(fileLines.size)

        for (raw in fileLines) {
            val line = raw.trim()
            if (line.isEmpty()) continue
            val pipeIdx = line.lastIndexOf('|')
            val relPath = (if (pipeIdx > 0) line.substring(0, pipeIdx) else line)
                .replace('\\', '/')
                .trimStart('/')
            if (relPath.lowercase().startsWith("ui/")) continue
            val sizeBytes = if (pipeIdx > 0) {
                line.substring(pipeIdx + 1).trim().toLongOrNull()?.coerceAtLeast(0L) ?: 0L
            } else {
                0L
            }

            val slashIdx = relPath.lastIndexOf('/')
            if (slashIdx <= 0 || slashIdx >= relPath.lastIndex) continue
            val folderPrefix = relPath.substring(0, slashIdx)
            val fileName = relPath.substring(slashIdx + 1)

            val item = parseSingleFileName(relPath, sizeBytes, folderPrefix, fileName) ?: continue
            parsed.add(item)
        }

        if (parsed.isEmpty()) return emptyList()

        val byHero = parsed.groupBy { it.heroKey.lowercase() }
        val recipes = mutableListOf<LocalSkinRecipe>()

        for ((heroKey, entries) in byHero) {
            val slots = entries.map { it.slotNumber }.distinct().sorted()
            if (slots.size < 2) continue

            // Prefer slot 1 (Default/Basic skin) as target slot
            val baseSlot = if (1 in slots) 1 else slots.first()
            val baseByComponent = entries
                .filter { it.slotNumber == baseSlot }
                .associateBy { "${it.folderPrefix.lowercase()}/${it.componentTail.lowercase()}" }

            if (baseByComponent.isEmpty()) continue

            val cleanedKey = heroKey.removePrefix("hero_").removePrefix("hero")
            val heroDisplay = INTERNAL_HERO_ALIASES[cleanedKey]
                ?: resolveHeroName(cleanedKey)
                ?: cleanedKey.replaceFirstChar { it.uppercase() }

            for (variantSlot in slots) {
                if (variantSlot == baseSlot) continue
                val variantFiles = entries.filter { it.slotNumber == variantSlot }
                val swaps = mutableListOf<LocalSwapPair>()

                for (vf in variantFiles) {
                    val compKey = "${vf.folderPrefix.lowercase()}/${vf.componentTail.lowercase()}"
                    val targetBaseFile = baseByComponent[compKey] ?: continue
                    if (!vf.relativePath.equals(targetBaseFile.relativePath, ignoreCase = true)) {
                        swaps.add(
                            LocalSwapPair(
                                sourceRelativePath = vf.relativePath,
                                targetRelativePath = targetBaseFile.relativePath,
                                sizeBytes = vf.sizeBytes
                            )
                        )
                    }
                }

                if (swaps.isNotEmpty()) {
                    val slotTag = variantSlot.toString().padStart(2, '0')
                    val baseTag = baseSlot.toString().padStart(2, '0')
                    recipes.add(
                        LocalSkinRecipe(
                            id = "scan_${heroKey}_${baseTag}_to_${slotTag}",
                            heroName = heroDisplay,
                            displayName = "$heroDisplay • Skin #$slotTag → Default (#$baseTag)",
                            swaps = swaps.sortedBy { it.targetRelativePath },
                            createdAtMillis = System.currentTimeMillis(),
                            originLabel = "Auto-Scan MLBB Lokal"
                        )
                    )
                }
            }
        }

        return recipes.sortedWith(
            compareBy<LocalSkinRecipe> { it.heroName.lowercase() }
                .thenByDescending { it.swaps.size }
        )
    }

    private fun parseSingleFileName(
        relPath: String,
        sizeBytes: Long,
        folderPrefix: String,
        fileName: String
    ): ParsedVariantFile? {
        SKIN_TOKEN_REGEX.matchEntire(fileName)?.let { m ->
            val slot = m.groupValues[2].toIntOrNull() ?: return null
            if (slot !in 1..30) return null
            return ParsedVariantFile(
                relativePath = relPath,
                sizeBytes = sizeBytes,
                folderPrefix = folderPrefix,
                heroKey = m.groupValues[1].trim('_', '-').lowercase(),
                slotNumber = slot,
                slotRaw = m.groupValues[2],
                componentTail = m.groupValues[3]
            )
        }

        HERO_NUMERIC_SLOT_REGEX.matchEntire(fileName)?.let { m ->
            val slot = m.groupValues[2].toIntOrNull() ?: return null
            if (slot !in 1..25) return null
            return ParsedVariantFile(
                relativePath = relPath,
                sizeBytes = sizeBytes,
                folderPrefix = folderPrefix,
                heroKey = m.groupValues[1].lowercase(),
                slotNumber = slot,
                slotRaw = m.groupValues[2],
                componentTail = m.groupValues[3]
            )
        }

        ALPHA_STEM_SLOT_REGEX.matchEntire(fileName)?.let { m ->
            val stem = m.groupValues[1].lowercase()
            if (stem in GENERIC_NON_HERO_STEMS) return null
            val slot = m.groupValues[2].toIntOrNull() ?: return null
            if (slot !in 1..25) return null
            return ParsedVariantFile(
                relativePath = relPath,
                sizeBytes = sizeBytes,
                folderPrefix = folderPrefix,
                heroKey = stem,
                slotNumber = slot,
                slotRaw = m.groupValues[2],
                componentTail = m.groupValues[3]
            )
        }

        return null
    }

    private val GENERIC_NON_HERO_STEMS = setOf(
        "common",
        "battle",
        "effect",
        "scene",
        "monster",
        "tower",
        "minion",
        "equip",
        "lobby",
        "login",
        "shader",
        "system",
        "ui",
        "sound",
        "music",
        "voice"
    )

    /**
     * Scans the user's installed MLBB `Art` and `Audio` directories on-device
     * to discover local skin swap variants without touching `UI/` atlases.
     */
    suspend fun scanDeviceMlbbVariants(
        context: Context,
        settings: AppSettings
    ): Result<List<LocalSkinRecipe>> = withContext(Dispatchers.IO) {
        runCatching {
            val targetBase = settings.targetAssetsPath.trimEnd('/')
            val quotedBase = RootShell.quote(targetBase)
            val script = """
                if [ ! -d $quotedBase ]; then
                  echo "__MISSING_TARGET__"
                  exit 1
                fi
                cd $quotedBase || exit 1
                for _d in Art Audio art audio; do
                  if [ -d "${'$'}_d" ]; then
                    if find "${'$'}_d" -maxdepth 0 -printf '' >/dev/null 2>&1; then
                      find "${'$'}_d" -type f -printf '%p|%s\n' 2>/dev/null
                    else
                      find "${'$'}_d" -type f 2>/dev/null | sed 's/${'$'}/|0/'
                    fi
                  fi
                done
                echo "__SCAN_DONE__"
            """.trimIndent()

            val res = execPrivileged(context, script, settings)
            if (!res.isSuccess || !res.stdout.contains("__SCAN_DONE__")) {
                val msg = if (res.stdout.contains("__MISSING_TARGET__")) {
                    "Folder assets MLBB tidak ditemukan di $targetBase"
                } else {
                    res.stderr.ifBlank { "Gagal memindai folder MLBB (pastikan Root/Shizuku aktif)." }
                }
                throw IllegalStateException(msg)
            }

            val lines = res.stdout.lineSequence()
                .filter { it.isNotBlank() && it.trim() != "__SCAN_DONE__" }
                .toList()

            groupScannedFilesIntoRecipes(lines) { key ->
                HeroIconRepository.matchHero(context, key)?.heroName
            }
        }
    }

    /**
     * Inspects a ZIP script by matching exact file sizes & MD5 hashes against the device's
     * local MLBB `Art/` and `Audio/` directories, converting pure renamed official assets into
     * a patch-safe 0-MB [LocalSkinRecipe] and flagging `UI/` or modified files.
     */
    suspend fun inspectAndConvertZip(
        context: Context,
        uri: Uri,
        fileName: String,
        repository: StorageRepository,
        settings: AppSettings
    ): Result<Pair<ZipInspectionReport, LocalSkinRecipe?>> = withContext(Dispatchers.IO) {
        val tempDir = File(repository.stagingRootDir, "inspect_${UUID.randomUUID()}").apply { mkdirs() }
        runCatching {
            try {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    ZipStructureAnalyzer.extractZip(stream, tempDir)
                } ?: throw IllegalStateException("Tidak dapat membuka file ZIP: $fileName")

                val analyzed = ZipStructureAnalyzer.analyzeExtractedDir(tempDir)
                var uiCount = 0
                data class ZipEntryHash(val relPath: String, val size: Long, val md5: String)

                val nonUiEntries = mutableListOf<ZipEntryHash>()
                for (ef in analyzed.files) {
                    val clean = ef.relativePath.trimStart('/')
                    if (clean.lowercase().startsWith("ui/")) {
                        uiCount++
                        continue
                    }
                    val len = ef.file.length()
                    if (len <= 0L) continue
                    nonUiEntries.add(
                        ZipEntryHash(
                            relPath = clean,
                            size = len,
                            md5 = computeMd5(ef.file)
                        )
                    )
                }

                val distinctSizes = nonUiEntries.map { it.size }.distinct()
                val localByMd5 = HashMap<String, MutableList<String>>()

                if (distinctSizes.isNotEmpty()) {
                    val targetBase = settings.targetAssetsPath.trimEnd('/')
                    val quotedBase = RootShell.quote(targetBase)

                    // Query in chunks of 50 sizes so find expression stays compact and fast
                    for (sizeChunk in distinctSizes.chunked(50)) {
                        val sizeExpr = sizeChunk.joinToString(" -o ") { "-size ${it}c" }
                        val script = """
                            cd $quotedBase || exit 1
                            for _d in Art Audio art audio; do
                              if [ -d "${'$'}_d" ]; then
                                find "${'$'}_d" -type f \( $sizeExpr \) -exec md5sum {} + 2>/dev/null
                              fi
                            done
                            echo "__HASH_DONE__"
                        """.trimIndent()

                        val res = execPrivileged(context, script, settings)
                        if (res.isSuccess && res.stdout.contains("__HASH_DONE__")) {
                            res.stdout.lineSequence().forEach { raw ->
                                val trimmed = raw.trim()
                                if (trimmed.isEmpty() || trimmed == "__HASH_DONE__") return@forEach
                                val spaceIdx = trimmed.indexOfFirst { it.isWhitespace() }
                                if (spaceIdx <= 0) return@forEach
                                val hash = trimmed.substring(0, spaceIdx).lowercase()
                                val path = trimmed.substring(spaceIdx).trim().trimStart('*').trimStart('.', '/')
                                if (hash.length == 32 && path.isNotEmpty()) {
                                    localByMd5.getOrPut(hash) { mutableListOf() }.add(path)
                                }
                            }
                        }
                    }
                }

                val matchedSwaps = mutableListOf<LocalSwapPair>()
                val unmatchedFiles = mutableListOf<String>()

                for (entry in nonUiEntries) {
                    val candidates = localByMd5[entry.md5].orEmpty()
                    // Prefer a distinct source path (the high-tier skin file renamed to default)
                    val bestSource = candidates.firstOrNull { !it.equals(entry.relPath, ignoreCase = true) }
                        ?: candidates.firstOrNull()
                    if (bestSource != null) {
                        matchedSwaps.add(
                            LocalSwapPair(
                                sourceRelativePath = bestSource,
                                targetRelativePath = entry.relPath,
                                sizeBytes = entry.size
                            )
                        )
                    } else {
                        unmatchedFiles.add(entry.relPath)
                    }
                }

                val cleanTitle = fileName
                    .removeSuffix(".zip")
                    .removeSuffix(".ZIP")
                    .replace('_', ' ')
                    .trim()
                    .ifBlank { "Resep Skin Lokal" }

                val heroName = HeroIconRepository.matchHero(context, cleanTitle)?.heroName
                    ?: matchedSwaps.firstNotNullOfOrNull {
                        HeroIconRepository.matchHero(context, it.sourceRelativePath)?.heroName
                    }
                    ?: "Custom"

                val report = ZipInspectionReport(
                    sourceFileName = fileName,
                    heroName = heroName,
                    totalZipFiles = analyzed.files.size,
                    matchedSwaps = matchedSwaps,
                    uiFilesCount = uiCount,
                    unmatchedFiles = unmatchedFiles
                )

                val recipe = if (matchedSwaps.isNotEmpty()) {
                    LocalSkinRecipe(
                        id = "zip_${UUID.randomUUID()}",
                        heroName = heroName,
                        displayName = cleanTitle,
                        swaps = matchedSwaps,
                        createdAtMillis = System.currentTimeMillis(),
                        originLabel = "Konversi ZIP Lokal (${matchedSwaps.size}/${nonUiEntries.size} cocok)",
                        skippedUiCount = uiCount,
                        unmatchedCustomCount = unmatchedFiles.size
                    )
                } else {
                    null
                }

                report to recipe
            } finally {
                tempDir.deleteRecursively()
            }
        }
    }

    private fun computeMd5(file: File): String {
        val md = MessageDigest.getInstance("MD5")
        file.inputStream().use { input ->
            val buf = ByteArray(16 * 1024)
            while (true) {
                val r = input.read(buf)
                if (r == -1) break
                md.update(buf, 0, r)
            }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }
}
