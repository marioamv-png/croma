package com.croma.tv.data

import android.content.Context
import android.net.Uri
import com.croma.tv.model.OnlineSubtitleLanguage
import com.croma.tv.model.OnlineSubtitleResult
import com.croma.tv.model.OnlineSubtitleSearchResponse
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.ByteArrayInputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.zip.GZIPInputStream

data class ParsedVideoQuery(
    val cleanTitle: String,
    val year: Int? = null,
    val season: Int? = null,
    val episode: Int? = null,
    val imdbIdOverride: String? = null
) {
    val isSeries: Boolean get() = season != null && episode != null
}

class OnlineSubtitleRepository(private val context: Context) {

    private val json = Json { ignoreUnknownKeys = true }

    private val cacheDir: File by lazy {
        File(context.cacheDir, "croma_subtitles").apply { mkdirs() }
    }

    companion object {
        private val IMDB_REGEX = Regex("""\b(tt\d{6,9})\b""", RegexOption.IGNORE_CASE)
        private val SE_REGEX = Regex("""(?i)\bS(\d{1,2})\s*E(\d{1,3})\b|\b(\d{1,2})x(\d{1,3})\b""")
        private val YEAR_REGEX = Regex("""\b((?:19|20)\d{2})\b""")
        private val JUNK_TAGS_REGEX = Regex(
            """(?i)\b(2160p|1080p|720p|480p|4k|uhd|hdr10?|dv|dolby|vision|bluray|bdrip|brrip|web-?dl|webrip|hdtv|dvdrip|remux|x264|x265|h\.?264|h\.?265|hevc|av1|xvid|divx|aac|ac3|eac3|dts|dts-hd|truehd|atmos|flac|10bit|8bit|dual|latino|castellano|espa[ñn]ol|sub|subs|multi|proper|repack|extended|unrated|directors\.?cut|yify|yts|rarbg|sparks|esir|wiki)\b.*"""
        )

        fun parseVideoQuery(rawTitle: String): ParsedVideoQuery {
            val trimmed = rawTitle.trim()
            val imdb = IMDB_REGEX.find(trimmed)?.groupValues?.get(1)?.lowercase()
            if (imdb != null) {
                return ParsedVideoQuery(cleanTitle = imdb, imdbIdOverride = imdb)
            }

            var work = trimmed
                .substringBeforeLast('.')
                .replace('.', ' ')
                .replace('_', ' ')
                .replace(Regex("""\[[^\]]*]"""), " ")
                .replace(Regex("""\((?!(?:19|20)\d{2}\))[^)]*\)"""), " ")

            var season: Int? = null
            var episode: Int? = null
            val seMatch = SE_REGEX.find(work)
            if (seMatch != null) {
                season = (seMatch.groupValues[1].ifEmpty { seMatch.groupValues[3] }).toIntOrNull()
                episode = (seMatch.groupValues[2].ifEmpty { seMatch.groupValues[4] }).toIntOrNull()
                work = work.substring(0, seMatch.range.first)
            }

            var year: Int? = null
            val yearMatch = YEAR_REGEX.find(work)
            if (yearMatch != null) {
                year = yearMatch.groupValues[1].toIntOrNull()
                work = work.replace(yearMatch.value, " ")
            }

            work = work
                .replace(JUNK_TAGS_REGEX, " ")
                .replace(Regex("""[()\-]+"""), " ")
                .replace(Regex("""\s+"""), " ")
                .trim()

            return ParsedVideoQuery(
                cleanTitle = work.ifBlank { trimmed.substringBeforeLast('.') },
                year = year,
                season = season,
                episode = episode
            )
        }

        fun normalizeLanguageCode(raw: String): String {
            return when (raw.lowercase().trim()) {
                "es", "spa", "spn", "es-es", "es-la", "es-419", "spl" -> "spa"
                "en", "eng", "en-us", "en-gb" -> "eng"
                "pt", "por", "pob", "pt-br", "pt-pt" -> "por"
                "fr", "fre", "fra" -> "fre"
                "it", "ita" -> "ita"
                "de", "ger", "deu" -> "ger"
                else -> raw.lowercase().take(3)
            }
        }

        fun friendlyLanguageLabel(raw: String): String {
            return when (normalizeLanguageCode(raw)) {
                "spa" -> "Español"
                "eng" -> "Inglés"
                "por" -> "Portugués"
                "fre" -> "Francés"
                "ita" -> "Italiano"
                "ger" -> "Alemán"
                else -> raw.uppercase()
            }
        }
    }

    suspend fun searchOnlineSubtitles(
        query: String,
        languageFilter: OnlineSubtitleLanguage,
        season: Int? = null,
        episode: Int? = null
    ): Result<OnlineSubtitleSearchResponse> = withContext(Dispatchers.IO) {
        runCatching {
            val parsed = parseVideoQuery(query)
            val effectiveSeason = season ?: parsed.season
            val effectiveEpisode = episode ?: parsed.episode
            val isSeries = effectiveSeason != null && effectiveEpisode != null && effectiveSeason > 0 && effectiveEpisode > 0

            val resolved = if (parsed.imdbIdOverride != null) {
                ResolvedMeta(
                    imdbId = parsed.imdbIdOverride,
                    name = parsed.imdbIdOverride,
                    year = "",
                    type = if (isSeries) "series" else "movie"
                )
            } else {
                resolveImdbMeta(
                    title = parsed.cleanTitle,
                    year = parsed.year,
                    preferSeries = isSeries
                ) ?: error("No se encontró ninguna película o serie para «${parsed.cleanTitle}». Prueba acortar el título.")
            }

            val subsUrl = if (isSeries || resolved.type == "series") {
                val s = (effectiveSeason ?: 1).coerceAtLeast(1)
                val e = (effectiveEpisode ?: 1).coerceAtLeast(1)
                "https://opensubtitles-v3.strem.io/subtitles/series/${resolved.imdbId}:$s:$e.json"
            } else {
                "https://opensubtitles-v3.strem.io/subtitles/movie/${resolved.imdbId}.json"
            }

            val rawJson = httpGetString(subsUrl)
            val root = json.parseToJsonElement(rawJson).jsonObject
            val arr = root["subtitles"]?.jsonArray.orEmpty()

            val allResults = arr.mapNotNull { elem ->
                val obj = elem.jsonObject
                val id = obj["id"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
                val url = obj["url"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
                val rawLang = obj["lang"]?.jsonPrimitive?.contentOrNull ?: "und"
                val normLang = normalizeLanguageCode(rawLang)
                val fileName = obj["subtitleFileName"]?.jsonPrimitive?.contentOrNull
                    ?.takeIf { it.isNotBlank() }
                    ?: obj["movieReleaseName"]?.jsonPrimitive?.contentOrNull
                    ?.takeIf { it.isNotBlank() }
                    ?: "${resolved.name} (${friendlyLanguageLabel(normLang)}).srt"
                val release = obj["movieReleaseName"]?.jsonPrimitive?.contentOrNull
                    ?.takeIf { it.isNotBlank() }
                    ?: obj["releaseFormat"]?.jsonPrimitive?.contentOrNull
                    ?: "OpenSubtitles"

                OnlineSubtitleResult(
                    id = id,
                    fileName = fileName,
                    releaseInfo = release,
                    languageCode = normLang,
                    languageLabel = friendlyLanguageLabel(normLang),
                    downloadUrl = url,
                    provider = "OpenSubtitles"
                )
            }

            val filtered = when (languageFilter) {
                OnlineSubtitleLanguage.ALL -> allResults.sortedWith(
                    compareBy<OnlineSubtitleResult> {
                        when (it.languageCode) {
                            "spa" -> 0
                            "eng" -> 1
                            "por" -> 2
                            else -> 3
                        }
                    }
                )
                OnlineSubtitleLanguage.SPANISH -> allResults.filter { it.languageCode == "spa" }
                OnlineSubtitleLanguage.ENGLISH -> allResults.filter { it.languageCode == "eng" }
                OnlineSubtitleLanguage.PORTUGUESE -> allResults.filter { it.languageCode == "por" }
            }.take(35)

            val displayTitle = buildString {
                append(resolved.name)
                if (resolved.year.isNotBlank()) append(" (${resolved.year})")
                if (isSeries) append(" · T${effectiveSeason}E${effectiveEpisode}")
            }

            OnlineSubtitleSearchResponse(
                matchedTitle = displayTitle,
                imdbId = resolved.imdbId,
                results = filtered
            )
        }
    }

    suspend fun downloadSubtitleToCache(item: OnlineSubtitleResult): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val rawBytes = httpGetBytes(item.downloadUrl)
            if (rawBytes.isEmpty()) error("El archivo de subtítulo está vacío.")

            // Transparently handle gzip-compressed responses if returned
            val bytes = if (rawBytes.size >= 2 &&
                rawBytes[0] == 0x1f.toByte() &&
                rawBytes[1] == 0x8b.toByte()
            ) {
                GZIPInputStream(ByteArrayInputStream(rawBytes)).use { it.readBytes() }
            } else {
                rawBytes
            }

            val ext = item.fileName.substringAfterLast('.', "srt").lowercase()
                .takeIf { it in setOf("srt", "vtt", "ass", "ssa") } ?: "srt"
            val safeName = item.fileName
                .substringBeforeLast('.')
                .replace(Regex("""[^a-zA-Z0-9._-]"""), "_")
                .take(64)
                .ifBlank { "subtitle_${item.id}" }

            val outFile = File(cacheDir, "${safeName}_${item.languageCode}_${item.id}.$ext")
            outFile.writeBytes(bytes)
            Uri.fromFile(outFile).toString()
        }
    }

    private data class ResolvedMeta(
        val imdbId: String,
        val name: String,
        val year: String,
        val type: String
    )

    private fun resolveImdbMeta(title: String, year: Int?, preferSeries: Boolean): ResolvedMeta? {
        val encoded = URLEncoder.encode(title, "UTF-8").replace("+", "%20")
        val primaryType = if (preferSeries) "series" else "movie"
        val secondaryType = if (preferSeries) "movie" else "series"

        queryCinemeta(primaryType, encoded, year)?.let { return it }
        queryCinemeta(secondaryType, encoded, year)?.let { return it }
        return null
    }

    private fun queryCinemeta(type: String, encodedQuery: String, year: Int?): ResolvedMeta? {
        val url = "https://v3-cinemeta.strem.io/catalog/$type/top/search=$encodedQuery.json"
        val body = runCatching { httpGetString(url) }.getOrNull() ?: return null
        val metas = runCatching {
            json.parseToJsonElement(body).jsonObject["metas"]?.jsonArray
        }.getOrNull().orEmpty()
        if (metas.isEmpty()) return null

        val parsed = metas.mapNotNull { el ->
            val obj = el.jsonObject
            val imdb = obj["imdb_id"]?.jsonPrimitive?.contentOrNull
                ?: obj["id"]?.jsonPrimitive?.contentOrNull
                ?: return@mapNotNull null
            if (!imdb.startsWith("tt")) return@mapNotNull null
            ResolvedMeta(
                imdbId = imdb,
                name = obj["name"]?.jsonPrimitive?.contentOrNull ?: imdb,
                year = obj["releaseInfo"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                type = obj["type"]?.jsonPrimitive?.contentOrNull ?: type
            )
        }
        if (parsed.isEmpty()) return null
        if (year != null) {
            parsed.firstOrNull { it.year.contains(year.toString()) }?.let { return it }
        }
        return parsed.first()
    }

    private fun httpGetString(urlString: String): String {
        return httpGetBytes(urlString).toString(Charsets.UTF_8)
    }

    private fun httpGetBytes(urlString: String): ByteArray {
        val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 9_000
            readTimeout = 10_000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "CromaTV/2.0 (Android TV)")
            setRequestProperty("Accept", "application/json, text/plain, */*")
        }
        try {
            val code = conn.responseCode
            if (code !in 200..299) {
                error("Error HTTP $code al consultar subtítulos")
            }
            return conn.inputStream.use { it.readBytes() }
        } finally {
            conn.disconnect()
        }
    }
}
