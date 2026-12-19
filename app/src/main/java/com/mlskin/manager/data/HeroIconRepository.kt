package com.mlskin.manager.data

import android.content.Context
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

data class HeroIconMatch(
    val heroName: String,
    val iconUrl: String
)

object HeroIconRepository {

    private val json = Json { ignoreUnknownKeys = true }

    @Volatile
    private var heroLookupIndex: HeroLookupIndex? = null

    private val memoryCache = LruCache<String, ImageBitmap>(160)
    private val titleMatchCache = LruCache<String, HeroIconMatch>(4000)
    private val noMatchSentinel = HeroIconMatch("", "")

    private class HeroLookupIndex(
        val singleWordMap: Map<String, HeroIconMatch>,
        val multiWordEntries: List<Pair<Regex, HeroIconMatch>>
    )

    private val aliases: Map<String, String> = mapOf(
        "yuzhong" to "Yu Zhong",
        "yu zhong" to "Yu Zhong",
        "yz" to "Yu Zhong",
        "yisunshin" to "Yi Sun-shin",
        "yi sun shin" to "Yi Sun-shin",
        "yss" to "Yi Sun-shin",
        "xborg" to "X.Borg",
        "x borg" to "X.Borg",
        "change" to "Chang'e",
        "chang e" to "Chang'e",
        "popol" to "Popol and Kupa",
        "kupa" to "Popol and Kupa",
        "lapulapu" to "Lapu-Lapu",
        "lapu" to "Lapu-Lapu",
        "luoyi" to "Luo Yi",
        "luo yi" to "Luo Yi",
        "lance" to "Lancelot",
        "haya" to "Hayabusa",
        "gus" to "Gusion",
        "gatot" to "Gatotkaca",
        "bene" to "Benedetta",
        "fred" to "Fredrinn",
        "guin" to "Guinevere",
        "alu" to "Alucard",
        "khufra" to "Khufra",
        "kufra" to "Khufra",
        "fanny" to "Fanny",
        "kagura" to "Kagura",
        "kadita" to "Kadita",
        "phoveus" to "Phoveus",
        "natan" to "Natan",
        "aamon" to "Aamon",
        "valentina" to "Valentina",
        "edith" to "Edith",
        "yin" to "Yin",
        "melissa" to "Melissa",
        "xavier" to "Xavier",
        "julian" to "Julian",
        "joy" to "Joy",
        "arlott" to "Arlott",
        "novaria" to "Novaria",
        "ixia" to "Ixia",
        "nolan" to "Nolan",
        "cici" to "Cici",
        "chip" to "Chip",
        "zhuxin" to "Zhuxin",
        "suyou" to "Suyou",
        "lukas" to "Lukas",
        "kalea" to "Kalea",
        "zetian" to "Zetian",
        "obsidia" to "Obsidia"
    )

    private fun ensureLoaded(context: Context): HeroLookupIndex {
        heroLookupIndex?.let { return it }
        synchronized(this) {
            heroLookupIndex?.let { return it }
            val rawMap: Map<String, String> = runCatching {
                context.assets.open("hero_icons.json").bufferedReader().use { reader ->
                    json.decodeFromString<Map<String, String>>(reader.readText().trimStart('\uFEFF'))
                }
            }.getOrDefault(emptyMap())

            val canonicalByLower = rawMap.entries.associate { (k, v) -> k.lowercase() to HeroIconMatch(k, v) }
            val patterns = mutableListOf<Pair<String, HeroIconMatch>>()

            rawMap.forEach { (heroName, url) ->
                val match = HeroIconMatch(heroName, url)
                patterns.add(heroName.lowercase() to match)
                // Also allow punctuation-stripped variant (e.g. "chang'e" -> "change")
                val stripped = heroName.lowercase().replace(Regex("[^a-z0-9 ]"), "")
                if (stripped != heroName.lowercase() && stripped.length >= 3) {
                    patterns.add(stripped to match)
                }
            }

            aliases.forEach { (alias, targetName) ->
                val target = canonicalByLower[targetName.lowercase()]
                if (target != null) {
                    patterns.add(alias.lowercase() to target)
                }
            }

            val singleWordMap = HashMap<String, HeroIconMatch>()
            val multiWordList = mutableListOf<Pair<Regex, HeroIconMatch>>()

            // Sort longest pattern first so multi-word names and longer tokens win
            patterns
                .distinctBy { it.first }
                .sortedByDescending { it.first.length }
                .forEach { (token, match) ->
                    val isSimpleSingleWord = token.none { !it.isLetterOrDigit() }
                    if (isSimpleSingleWord) {
                        singleWordMap.putIfAbsent(token, match)
                    } else {
                        val escaped = Regex.escape(token)
                        val regex = Regex("""(?<![a-z0-9])$escaped(?![a-z0-9])""")
                        multiWordList.add(regex to match)
                    }
                }

            val index = HeroLookupIndex(
                singleWordMap = singleWordMap,
                multiWordEntries = multiWordList
            )
            heroLookupIndex = index
            return index
        }
    }

    fun matchHero(context: Context, title: String): HeroIconMatch? {
        val cached = titleMatchCache.get(title)
        if (cached != null) {
            return if (cached.heroName.isEmpty()) null else cached
        }

        val normalized = title.lowercase()
            .replace(NORMALIZE_SEPARATORS_REGEX, " ")
            .replace(COLLAPSE_SPACES_REGEX, " ")
            .trim()

        val index = ensureLoaded(context)

        // 1. Check multi-word / punctuated hero names first (longest-first semantics)
        for ((regex, match) in index.multiWordEntries) {
            if (regex.containsMatchIn(normalized)) {
                titleMatchCache.put(title, match)
                return match
            }
        }

        // 2. O(tokens) HashMap lookup for single-word hero names & aliases
        for (token in normalized.split(' ')) {
            val match = index.singleWordMap[token]
            if (match != null) {
                titleMatchCache.put(title, match)
                return match
            }
        }

        titleMatchCache.put(title, noMatchSentinel)
        return null
    }

    private val NORMALIZE_SEPARATORS_REGEX = Regex("[_\\-/.,()\\[\\]]+")
    private val COLLAPSE_SPACES_REGEX = Regex("\\s+")

    fun getCachedBitmap(heroName: String): ImageBitmap? = memoryCache.get(heroName)

    suspend fun loadHeroIcon(context: Context, match: HeroIconMatch): ImageBitmap? {
        memoryCache.get(match.heroName)?.let { return it }

        return withContext(Dispatchers.IO) {
            val baseName = match.heroName.lowercase().replace(Regex("[^a-z0-9]"), "_")
            val webpFileName = "$baseName.webp"
            val pngFileName = "$baseName.png"

            // 1. Try bundled APK asset first (WebP preferred, PNG fallback)
            var bytes: ByteArray? = runCatching {
                context.assets.open("hero_icons/$webpFileName").use { it.readBytes() }
            }.getOrNull()
            if (bytes == null || bytes.size <= 100) {
                bytes = runCatching {
                    context.assets.open("hero_icons/$pngFileName").use { it.readBytes() }
                }.getOrNull()
            }

            // 2. Fall back to local cache / network for any unbundled future heroes
            if (bytes == null || bytes.size <= 100) {
                val cacheDir = File(context.cacheDir, "hero_icons").apply { mkdirs() }
                val diskFile = File(cacheDir, pngFileName)
                bytes = if (diskFile.exists() && diskFile.length() > 100L) {
                    runCatching { diskFile.readBytes() }.getOrNull()
                } else {
                    downloadBytes(match.iconUrl)?.also { downloaded ->
                        runCatching { diskFile.writeBytes(downloaded) }
                    }
                }
            }

            if (bytes == null || bytes.isEmpty()) return@withContext null

            val bitmap = runCatching {
                val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, boundsOpts)
                var sampleSize = 1
                val maxDim = maxOf(boundsOpts.outWidth, boundsOpts.outHeight)
                while (maxDim / sampleSize > 160) {
                    sampleSize *= 2
                }
                val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts)?.asImageBitmap()
            }.getOrNull()

            if (bitmap != null) {
                memoryCache.put(match.heroName, bitmap)
            }
            bitmap
        }
    }

    private fun downloadBytes(urlString: String): ByteArray? {
        return runCatching {
            val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 10_000
                readTimeout = 12_000
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", SFileRepository.USER_AGENT)
            }
            try {
                if (conn.responseCode in 200..299) {
                    conn.inputStream.use { it.readBytes() }
                } else null
            } finally {
                conn.disconnect()
            }
        }.getOrNull()
    }
}
