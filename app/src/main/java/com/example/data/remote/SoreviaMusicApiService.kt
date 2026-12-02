package com.example.data.remote

import com.example.data.model.Album
import com.example.data.model.AlbumDetail
import com.example.data.model.Artist
import com.example.data.model.ArtistDetail
import com.example.data.model.LyricLine
import com.example.data.model.LyricsState
import com.example.data.model.MusicSourceType
import com.example.data.model.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.URI
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import kotlin.math.abs

data class MusicSearchResult(
    val query: String,
    val songs: List<Song> = emptyList(),
    val artists: List<Artist> = emptyList(),
    val albums: List<Album> = emptyList()
)

private data class CachedStreamUrl(
    val url: String,
    val expiresAtMs: Long
)

private data class CachedLyrics(
    val state: LyricsState,
    val expiresAtMs: Long
)

/**
 * Integration with Malz Official Custom Music API (https://malz-official.com/music/api.php?endpoint=...)
 * and verified audio proxy fallback (/music/audio?id=VIDEO_ID):
 *  - GET  endpoint=search&query=...&type={all|songs|artists}
 *  - GET  endpoint=suggest&query=...
 *  - GET  endpoint=artist&id=...
 *  - GET  endpoint=album&id=...
 *  - POST endpoint=ytplay  {"query": "https://youtube.com/watch?v=..."} -> result.download.audio
 *  - GET  endpoint=lyrics&id=...&title=...&artist=...
 */
class SoreviaMusicApiService(
    private val baseUrlProvider: () -> String = { SoreviaApiConfig.baseUrl },
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .build()
) {
    private val streamCache = ConcurrentHashMap<String, CachedStreamUrl>()
    private val lyricsCache = ConcurrentHashMap<String, CachedLyrics>()

    suspend fun search(
        query: String,
        type: String = "all",
        markPopular: Boolean = false,
        markNewRelease: Boolean = false,
        defaultGenre: String = "Musik Online"
    ): Result<MusicSearchResult> = withContext(Dispatchers.IO) {
        val cleaned = query.trim()
        if (cleaned.isEmpty()) {
            return@withContext Result.success(MusicSearchResult(query = ""))
        }
        val url = SoreviaApiConfig.buildEndpointUrl(
            action = "search",
            params = mapOf(
                "query" to cleaned,
                "type" to type.ifBlank { "all" }
            ),
            base = baseUrlProvider()
        )
        executeGetJson(url).mapCatching { json ->
            parseSearchResponse(
                rawJson = json,
                fallbackQuery = cleaned,
                markPopular = markPopular,
                markNewRelease = markNewRelease,
                defaultGenre = defaultGenre
            )
        }
    }

    suspend fun suggest(query: String): Result<List<String>> = withContext(Dispatchers.IO) {
        val cleaned = query.trim()
        if (cleaned.length < 2) return@withContext Result.success(emptyList())
        val url = SoreviaApiConfig.buildEndpointUrl(
            action = "suggest",
            params = mapOf("query" to cleaned),
            base = baseUrlProvider()
        )
        executeGetRaw(url).mapCatching { raw ->
            parseSuggestResponse(raw)
        }
    }

    data class PaginatedCategoryResult(
        val songs: List<Song>,
        val nextQueryIndex: Int,
        val hasMoreQueries: Boolean,
        val errorMessage: String? = null
    )

    suspend fun fetchCategorySongsPage(
        categoryName: String,
        queries: List<String>,
        existingSongIds: Set<String> = emptySet(),
        startQueryIndex: Int = 0,
        targetNewCount: Int = 30,
        maxQueriesPerCall: Int = 4
    ): PaginatedCategoryResult = withContext(Dispatchers.IO) {
        if (queries.isEmpty() || startQueryIndex >= queries.size) {
            return@withContext PaginatedCategoryResult(
                songs = emptyList(),
                nextQueryIndex = queries.size,
                hasMoreQueries = false
            )
        }

        val collected = LinkedHashMap<String, Song>()
        val seenIds = existingSongIds.toMutableSet()
        var idx = startQueryIndex.coerceAtLeast(0)
        var queriesExecuted = 0
        var lastError: String? = null
        var hadAnySuccess = false

        while (idx < queries.size && queriesExecuted < maxQueriesPerCall && collected.size < targetNewCount) {
            val q = queries[idx]
            val result = search(
                query = q,
                type = "songs",
                markPopular = false,
                markNewRelease = false,
                defaultGenre = categoryName
            )
            idx++
            queriesExecuted++

            result.onSuccess { res ->
                hadAnySuccess = true
                res.songs.forEach { song ->
                    if (seenIds.add(song.id)) {
                        collected[song.id] = song.copy(genre = categoryName)
                    }
                }
            }.onFailure { err ->
                lastError = err.message ?: "Gagal memuat lagu $categoryName"
            }
        }

        PaginatedCategoryResult(
            songs = collected.values.toList(),
            nextQueryIndex = idx,
            hasMoreQueries = idx < queries.size,
            errorMessage = if (!hadAnySuccess && collected.isEmpty()) lastError else null
        )
    }

    suspend fun fetchArtistDetail(
        artistId: String,
        fallbackName: String = "",
        fallbackCoverUrl: String? = null
    ): Result<ArtistDetail> = withContext(Dispatchers.IO) {
        val cleanedId = artistId.trim()
        if (cleanedId.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("ID artis tidak valid"))
        }
        val url = SoreviaApiConfig.buildEndpointUrl(
            action = "artist",
            params = mapOf("id" to cleanedId),
            base = baseUrlProvider()
        )
        executeGetJson(url).mapCatching { json ->
            parseArtistDetailResponse(
                rawJson = json,
                fallbackArtistId = cleanedId,
                fallbackName = fallbackName,
                fallbackCoverUrl = fallbackCoverUrl
            )
        }
    }

    suspend fun fetchAlbumDetail(
        albumId: String,
        fallbackTitle: String = "",
        fallbackArtist: String = "",
        fallbackCoverUrl: String? = null
    ): Result<AlbumDetail> = withContext(Dispatchers.IO) {
        val cleanedId = albumId.trim()
        if (cleanedId.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("ID album tidak valid"))
        }
        val url = SoreviaApiConfig.buildEndpointUrl(
            action = "album",
            params = mapOf("id" to cleanedId),
            base = baseUrlProvider()
        )
        executeGetJson(url).mapCatching { json ->
            parseAlbumDetailResponse(
                rawJson = json,
                fallbackAlbumId = cleanedId,
                fallbackTitle = fallbackTitle,
                fallbackArtist = fallbackArtist,
                fallbackCoverUrl = fallbackCoverUrl
            )
        }
    }

    suspend fun resolveAudioStream(song: Song): Result<String> = withContext(Dispatchers.IO) {
        if (!song.needsStreamResolution) {
            return@withContext Result.success(song.audioUrl)
        }
        val vid = song.resolvedVideoId
            ?: return@withContext Result.failure(IllegalStateException("Video ID lagu tidak tersedia"))

        val cached = streamCache[vid]
        val now = System.currentTimeMillis()
        if (cached != null && cached.expiresAtMs > now) {
            return@withContext Result.success(cached.url)
        }
        streamCache.remove(vid)

        val base = baseUrlProvider()
        val watchTarget = song.watchUrl?.takeIf { it.isNotBlank() }
            ?: "https://youtube.com/watch?v=$vid"

        val endpointUrl = SoreviaApiConfig.buildEndpointUrl(
            action = "ytplay",
            base = base
        )
        val payload = JSONObject().put("query", watchTarget).toString()

        val ytplayResult = executePostJson(endpointUrl, payload).mapCatching { json ->
            val resolved = extractAudioUrl(json)
            if (resolved.isNullOrBlank()) {
                throw IOException("URL streaming audio untuk \"${song.title}\" tidak ditemukan dari API")
            }
            streamCache[vid] = CachedStreamUrl(
                url = resolved,
                expiresAtMs = System.currentTimeMillis() + STREAM_CACHE_TTL_MS
            )
            resolved
        }

        if (ytplayResult.isSuccess) {
            return@withContext ytplayResult
        }

        // Verified fallback: https://malz-official.com/music/audio?id=VIDEO_ID (returns HTTP 206 audio/mp4)
        val fallbackAudioUrl = SoreviaApiConfig.buildAudioFallbackUrl(
            videoId = vid,
            base = base
        )
        Result.success(fallbackAudioUrl)
    }

    fun invalidateStreamCache(videoIdOrSong: Song) {
        val vid = videoIdOrSong.resolvedVideoId ?: return
        streamCache.remove(vid)
    }

    suspend fun fetchLyrics(song: Song): Result<LyricsState> = withContext(Dispatchers.IO) {
        val vid = song.resolvedVideoId ?: song.id
        if (vid.isBlank()) {
            return@withContext Result.success(LyricsState(videoId = null, type = "none"))
        }
        val now = System.currentTimeMillis()
        lyricsCache[vid]?.takeIf { it.expiresAtMs > now }?.let {
            return@withContext Result.success(it.state)
        }

        val url = SoreviaApiConfig.buildEndpointUrl(
            action = "lyrics",
            params = buildMap {
                put("id", vid)
                if (song.title.isNotBlank()) put("title", song.title)
                if (song.artistName.isNotBlank()) put("artist", song.artistName)
            },
            base = baseUrlProvider()
        )

        executeGetJson(url).mapCatching { json ->
            val state = parseLyricsResponse(json, fallbackVideoId = vid)
            lyricsCache[vid] = CachedLyrics(
                state = state,
                expiresAtMs = System.currentTimeMillis() + LYRICS_CACHE_TTL_MS
            )
            state
        }
    }

    private fun executeGetJson(url: String): Result<JSONObject> = executeGetRaw(url).mapCatching { raw ->
        JSONObject(raw)
    }

    private fun executeGetRaw(url: String): Result<String> {
        return runCatching {
            val request = Request.Builder()
                .url(url)
                .header("Accept", "application/json")
                .header("User-Agent", "SOREVIA-Android/1.0")
                .get()
                .build()
            client.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    throw IOException("Server API mengembalikan HTTP ${response.code}")
                }
                if (body.isBlank()) {
                    throw IOException("Respons kosong dari server musik")
                }
                body
            }
        }
    }

    private fun executePostJson(url: String, jsonBody: String): Result<JSONObject> {
        return runCatching {
            val body = jsonBody.toRequestBody(JSON_MEDIA_TYPE)
            val request = Request.Builder()
                .url(url)
                .header("Accept", "application/json")
                .header("Content-Type", "application/json")
                .header("User-Agent", "SOREVIA-Android/1.0")
                .post(body)
                .build()
            client.newCall(request).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    throw IOException("Gagal memuat stream audio (HTTP ${response.code})")
                }
                if (raw.isBlank()) {
                    throw IOException("Respons stream audio kosong")
                }
                JSONObject(raw)
            }
        }
    }

    companion object {
        private const val STREAM_CACHE_TTL_MS = 15 * 60 * 1000L
        private const val LYRICS_CACHE_TTL_MS = 30 * 60 * 1000L
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

        private val AUDIO_HOST_WHITELIST = listOf(
            "malz-official.com",
            "savetube.vip",
            "googlevideo.com",
            "youtube.com",
            "ytimg.com",
            "googleusercontent.com",
            "ggpht.com"
        )

        fun cleanArtistName(raw: String?): String {
            if (raw.isNullOrBlank()) return "Artis Sorevia"
            val cleaned = raw
                .replace(Regex("\\s*-\\s*Topic$", RegexOption.IGNORE_CASE), "")
                .trim()
            return cleaned.ifBlank { "Artis Sorevia" }
        }

        fun upgradeYtThumb(url: String?, videoId: String? = null): String? {
            if (url.isNullOrBlank()) {
                return videoId?.takeIf { it.isNotBlank() }?.let {
                    "https://i.ytimg.com/vi_webp/$it/hqdefault.webp"
                }
            }
            var result = url.trim()
            if (result.contains("i.ytimg.com/vi/")) {
                result = result
                    .replace("i.ytimg.com/vi/", "i.ytimg.com/vi_webp/")
                    .replace(
                        Regex("(hqdefault|mqdefault|sddefault|default|maxresdefault)\\.(jpg|jpeg|png)", RegexOption.IGNORE_CASE),
                        "hqdefault.webp"
                    )
            }
            return result
        }

        fun pickBestThumbnail(obj: JSONObject, fallbackVideoId: String? = null): String? {
            data class Candidate(val url: String, val w: Int, val h: Int)
            val candidates = mutableListOf<Candidate>()

            val thumbs = obj.optJSONArray("thumbnails")
            if (thumbs != null) {
                for (i in 0 until thumbs.length()) {
                    when (val item = thumbs.opt(i)) {
                        is String -> {
                            if (item.isNotBlank()) candidates.add(Candidate(item, 0, 0))
                        }
                        is JSONObject -> {
                            val u = item.optString("url").trim()
                            val w = item.optInt("width", 0)
                            val h = item.optInt("height", 0)
                            if (u.isNotBlank()) candidates.add(Candidate(u, w, h))
                        }
                    }
                }
            }

            obj.optString("thumbnail").trim().takeIf { it.isNotBlank() }?.let {
                candidates.add(Candidate(it, 0, 0))
            }
            obj.optString("cover").trim().takeIf { it.isNotBlank() }?.let {
                candidates.add(Candidate(it, 0, 0))
            }
            obj.optString("coverUrl").trim().takeIf { it.isNotBlank() }?.let {
                candidates.add(Candidate(it, 0, 0))
            }

            if (candidates.isEmpty()) {
                return upgradeYtThumb(null, fallbackVideoId)
            }

            var bestUrl: String? = null
            var bestScore = Double.NEGATIVE_INFINITY

            candidates.forEach { candidate ->
                val url = candidate.url
                if (!url.startsWith("http://", ignoreCase = true) &&
                    !url.startsWith("https://", ignoreCase = true)
                ) {
                    return@forEach
                }
                var score = 0.0
                if (candidate.w > 0 && candidate.h > 0) {
                    val ratio = candidate.w.toDouble() / candidate.h.toDouble()
                    val squareDiff = abs(ratio - 1.0)
                    score -= squareDiff * 100.0
                    score += minOf(candidate.w, 1000).toDouble() / 10.0
                } else {
                    score -= 5.0
                }
                val lower = url.lowercase()
                if (lower.contains("=w544-h544") || lower.contains("=w800-h800")) score += 50.0
                if (lower.contains("=w576-h576")) score += 30.0
                if (lower.contains("=w226-h226")) score += 20.0
                if (lower.contains("hqdefault")) score -= 10.0
                if (lower.contains("maxresdefault")) score += 30.0
                if (lower.contains("sddefault")) score -= 5.0

                if (score > bestScore) {
                    bestScore = score
                    bestUrl = url
                }
            }

            return upgradeYtThumb(bestUrl, fallbackVideoId)
        }

        fun parseDurationToMs(raw: String?): Long {
            if (raw.isNullOrBlank()) return 0L
            val text = raw.trim()
            if (text.contains(':')) {
                val parts = text.split(':').mapNotNull { it.trim().toLongOrNull() }
                return when (parts.size) {
                    2 -> ((parts[0] * 60L) + parts[1]) * 1000L
                    3 -> ((parts[0] * 3600L) + (parts[1] * 60L) + parts[2]) * 1000L
                    else -> 0L
                }
            }
            if (text.contains('.')) {
                val segs = text.split('.')
                if (segs.size == 2) {
                    val mins = segs[0].trim().toLongOrNull()
                    val secsStr = segs[1].trim()
                    val secs = secsStr.toLongOrNull()
                    if (mins != null && secs != null && secsStr.length <= 2 && secs in 0L..59L) {
                        val normalizedSecs = if (secsStr.length == 1) secs * 10L else secs
                        return ((mins * 60L) + normalizedSecs) * 1000L
                    }
                }
            }
            val numericSeconds = text.toLongOrNull()
            return if (numericSeconds != null && numericSeconds > 0L) numericSeconds * 1000L else 0L
        }

        fun parseSearchResponse(
            rawJson: JSONObject,
            fallbackQuery: String = "",
            markPopular: Boolean = false,
            markNewRelease: Boolean = false,
            defaultGenre: String = "Musik Online"
        ): MusicSearchResult {
            var root: Any? = rawJson.opt("result") ?: rawJson.opt("data") ?: rawJson
            if (root is JSONArray) {
                val songs = parseSongArray(
                    array = root,
                    markPopular = markPopular,
                    markNewRelease = markNewRelease,
                    defaultGenre = defaultGenre
                )
                return MusicSearchResult(query = fallbackQuery, songs = songs)
            }
            var obj = root as? JSONObject ?: rawJson
            obj.optJSONObject("result")?.let { obj = it }

            var songsArr = obj.optJSONArray("songs") ?: obj.optJSONArray("tracks")
            if (songsArr == null) {
                songsArr = obj.optJSONArray("items")
            }
            var artistsArr = obj.optJSONArray("artists")
            var albumsArr = obj.optJSONArray("albums")
            val playlistsArr = obj.optJSONArray("playlists")

            obj.optJSONObject("data")?.let { dataObj ->
                if (songsArr == null) songsArr = dataObj.optJSONArray("songs") ?: dataObj.optJSONArray("tracks")
                if (artistsArr == null) artistsArr = dataObj.optJSONArray("artists")
                if (albumsArr == null) albumsArr = dataObj.optJSONArray("albums")
            }

            val parsedSongs = parseSongArray(
                array = songsArr,
                markPopular = markPopular,
                markNewRelease = markNewRelease,
                defaultGenre = defaultGenre
            )
            val parsedArtists = parseArtistArray(artistsArr)
            val parsedAlbums = (parseAlbumArray(albumsArr) + parseAlbumArray(playlistsArr))
                .distinctBy { it.id }

            val queryText = obj.optString("query").ifBlank { fallbackQuery }
            return MusicSearchResult(
                query = queryText,
                songs = parsedSongs,
                artists = parsedArtists,
                albums = parsedAlbums
            )
        }

        fun parseSuggestResponse(raw: String): List<String> {
            val trimmed = raw.trim()
            if (trimmed.isBlank()) return emptyList()

            val array: JSONArray? = when {
                trimmed.startsWith("[") -> runCatching { JSONArray(trimmed) }.getOrNull()
                trimmed.startsWith("{") -> {
                    val obj = runCatching { JSONObject(trimmed) }.getOrNull() ?: return emptyList()
                    obj.optJSONArray("result")
                        ?: obj.optJSONObject("result")?.optJSONArray("suggestions")
                        ?: obj.optJSONArray("suggestions")
                }
                else -> null
            }

            if (array == null) return emptyList()
            val out = mutableListOf<String>()
            for (i in 0 until array.length()) {
                val text = when (val item = array.opt(i)) {
                    is String -> item.trim()
                    is JSONObject -> (item.optString("title")
                        .ifBlank { item.optString("query") }
                        .ifBlank { item.optString("name") }).trim()
                    else -> ""
                }
                if (text.isNotBlank() && !out.contains(text)) {
                    out.add(text)
                }
            }
            return out.take(8)
        }

        fun parseArtistDetailResponse(
            rawJson: JSONObject,
            fallbackArtistId: String = "",
            fallbackName: String = "",
            fallbackCoverUrl: String? = null
        ): ArtistDetail {
            val result = rawJson.optJSONObject("result") ?: rawJson
            val artistId = result.optString("artistId")
                .ifBlank { result.optString("id") }
                .ifBlank { fallbackArtistId }
            val name = cleanArtistName(
                result.optString("name").ifBlank { fallbackName }
            )
            val cover = pickBestThumbnail(result) ?: fallbackCoverUrl

            val rawTopSongs = result.optJSONArray("topSongs") ?: result.optJSONArray("songs")
            val topSongs = parseSongArray(
                array = rawTopSongs,
                defaultArtistName = name,
                defaultArtistId = artistId,
                markPopular = true,
                defaultGenre = "Artis"
            )

            val topAlbums = (
                parseAlbumArray(result.optJSONArray("topAlbums"), fallbackArtist = name, fallbackArtistId = artistId) +
                    parseAlbumArray(result.optJSONArray("topSingles"), fallbackArtist = name, fallbackArtistId = artistId)
                ).distinctBy { it.id }

            val similarArtists = parseArtistArray(result.optJSONArray("similarArtists"))

            val artist = Artist(
                id = artistId,
                name = name,
                bio = "${topSongs.size} lagu populer • ${topAlbums.size} album/single",
                imageUrl = cover,
                genre = "Artis Sorevia"
            )
            return ArtistDetail(
                artist = artist,
                topSongs = topSongs,
                topAlbums = topAlbums,
                similarArtists = similarArtists
            )
        }

        fun parseAlbumDetailResponse(
            rawJson: JSONObject,
            fallbackAlbumId: String = "",
            fallbackTitle: String = "",
            fallbackArtist: String = "",
            fallbackCoverUrl: String? = null
        ): AlbumDetail {
            val result = rawJson.optJSONObject("result") ?: rawJson
            val albumId = result.optString("id")
                .ifBlank { result.optString("browseId") }
                .ifBlank { fallbackAlbumId }
            val title = result.optString("title")
                .ifBlank { result.optString("name") }
                .ifBlank { fallbackTitle.ifBlank { "Album" } }
            val description = result.optString("description").trim()
            val cover = pickBestThumbnail(result) ?: fallbackCoverUrl
            val metaArtist = result.optString("artist")
                .ifBlank {
                    description.substringAfter("•", "")
                        .substringBefore("•")
                        .trim()
                }
                .ifBlank { fallbackArtist }
                .takeIf { it.isNotBlank() && !it.equals("Unknown Artist", ignoreCase = true) }

            val songs = parseSongArray(
                array = result.optJSONArray("songs") ?: result.optJSONArray("tracks"),
                defaultArtistName = metaArtist,
                defaultAlbumTitle = title,
                defaultAlbumId = albumId,
                fallbackCover = cover,
                defaultGenre = "Album"
            )

            val artistName = metaArtist
                ?: songs.firstOrNull()?.artistName?.takeIf {
                    it.isNotBlank() && !it.equals("Unknown Artist", ignoreCase = true)
                }
                ?: cleanArtistName(fallbackArtist)

            val album = Album(
                id = albumId,
                title = title,
                artistId = songs.firstOrNull()?.artistId.orEmpty(),
                artistName = artistName,
                coverUrl = cover ?: songs.firstOrNull()?.coverUrl,
                releaseYear = extractYear(description) ?: 2026
            )
            return AlbumDetail(
                album = album,
                description = description,
                songs = songs
            )
        }

        fun extractAudioUrl(rawJson: JSONObject): String? {
            val resultObj = rawJson.optJSONObject("result")
            val dataObj = rawJson.optJSONObject("data")
            val resultDownloadObj = resultObj?.optJSONObject("download")
            val resultDownloadsObj = resultObj?.optJSONObject("downloads")
            val dataDownloadObj = dataObj?.optJSONObject("download")
            val formatsArr = resultObj?.optJSONArray("formats")

            val firstFormat = when (val first = formatsArr?.opt(0)) {
                is String -> first
                is JSONObject -> first.optString("url").ifBlank { first.optString("audio") }
                else -> null
            }

            val candidates = listOfNotNull(
                resultDownloadObj?.optString("audio"),
                resultDownloadObj?.optString("url"),
                resultDownloadsObj?.optString("audio"),
                dataDownloadObj?.optString("audio"),
                resultObj?.optString("audio"),
                resultObj?.optString("url"),
                resultObj?.opt("download") as? String,
                firstFormat,
                dataObj?.optString("audio"),
                dataObj?.optString("url"),
                rawJson.optString("audio"),
                rawJson.optString("url"),
                rawJson.optString("download"),
                resultObj?.optString("link"),
                rawJson.optString("link")
            )
                .map { it.trim() }
                .filter { it.startsWith("http://", ignoreCase = true) || it.startsWith("https://", ignoreCase = true) }

            val directResultDownload = resultDownloadObj?.optString("audio")
                ?.trim()
                ?.takeIf { it.startsWith("http://", ignoreCase = true) || it.startsWith("https://", ignoreCase = true) }
            if (directResultDownload != null) {
                return directResultDownload
            }

            val whitelisted = candidates.firstOrNull { isAllowedAudioHost(it) }
            return whitelisted ?: candidates.firstOrNull()
        }

        fun isAllowedAudioHost(url: String): Boolean {
            return runCatching {
                val host = URI(url).host?.lowercase().orEmpty()
                AUDIO_HOST_WHITELIST.any { allowed ->
                    host == allowed || host.endsWith(".$allowed")
                }
            }.getOrDefault(false)
        }

        fun parseLyricsResponse(rawJson: JSONObject, fallbackVideoId: String): LyricsState {
            val result = rawJson.optJSONObject("result") ?: rawJson
            val videoId = result.optString("videoId").ifBlank { fallbackVideoId }
            val rawLyricsAny = result.opt("lyrics")

            if (rawLyricsAny is String) {
                val parsedTextLines = parsePlainOrLrcText(rawLyricsAny)
                val hasLrcTimestamps = parsedTextLines.any { it.timeSec > 0.0 }
                return LyricsState(
                    videoId = videoId,
                    isLoading = false,
                    type = when {
                        parsedTextLines.isEmpty() -> "none"
                        hasLrcTimestamps -> "synced"
                        else -> "plain"
                    },
                    lines = if (hasLrcTimestamps) parsedTextLines.sortedBy { it.timeSec } else parsedTextLines
                )
            }

            val lyricsObj = rawLyricsAny as? JSONObject
                ?: return LyricsState(videoId = videoId, type = "none", lines = emptyList())

            val rawType = lyricsObj.optString("type").trim().ifBlank { "none" }
            val linesArr = lyricsObj.optJSONArray("lines")
            if (linesArr == null) {
                val textFallback = lyricsObj.optString("text")
                    .ifBlank { lyricsObj.optString("lyrics") }
                val parsedFallback = parsePlainOrLrcText(textFallback)
                val hasTimestamps = parsedFallback.any { it.timeSec > 0.0 }
                return LyricsState(
                    videoId = videoId,
                    isLoading = false,
                    type = when {
                        parsedFallback.isEmpty() -> "none"
                        hasTimestamps -> "synced"
                        rawType != "none" -> rawType
                        else -> "plain"
                    },
                    lines = if (hasTimestamps) parsedFallback.sortedBy { it.timeSec } else parsedFallback
                )
            }

            val lines = mutableListOf<LyricLine>()
            for (i in 0 until linesArr.length()) {
                when (val item = linesArr.opt(i)) {
                    is JSONObject -> {
                        val text = item.optString("text")
                            .ifBlank { item.optString("words") }
                            .ifBlank { item.optString("line") }
                            .trim()
                        if (text.isBlank()) continue
                        val rawTime = when {
                            item.has("time") -> item.optDouble("time", 0.0)
                            item.has("seconds") -> item.optDouble("seconds", 0.0)
                            item.has("start") -> item.optDouble("start", 0.0)
                            item.has("startTimeMs") -> item.optDouble("startTimeMs", 0.0) / 1000.0
                            else -> 0.0
                        }.takeIf { !it.isNaN() && it >= 0.0 } ?: 0.0
                        val translation = item.optString("translation").trim().takeIf { it.isNotBlank() }
                        lines.add(LyricLine(timeSec = rawTime, text = text, translation = translation))
                    }
                    is String -> {
                        lines.addAll(parsePlainOrLrcText(item))
                    }
                }
            }

            val hasTimestamps = rawType.equals("synced", ignoreCase = true) || lines.any { it.timeSec > 0.0 }
            val orderedLines = if (hasTimestamps) lines.sortedBy { it.timeSec } else lines
            val resolvedType = when {
                orderedLines.isEmpty() -> "none"
                hasTimestamps -> "synced"
                rawType != "none" -> rawType
                else -> "plain"
            }

            return LyricsState(
                videoId = videoId,
                isLoading = false,
                type = resolvedType,
                lines = orderedLines
            )
        }

        private fun parsePlainOrLrcText(rawText: String?): List<LyricLine> {
            if (rawText.isNullOrBlank()) return emptyList()
            val lrcRegex = Regex("^\\[(\\d{1,2}):(\\d{2})(?:[.:](\\d{1,3}))?]\\s*(.*)$")
            val out = mutableListOf<LyricLine>()
            rawText.lines().forEach { rawLine ->
                val trimmed = rawLine.trim()
                if (trimmed.isBlank()) return@forEach
                val match = lrcRegex.find(trimmed)
                if (match != null) {
                    val mins = match.groupValues[1].toDoubleOrNull() ?: 0.0
                    val secs = match.groupValues[2].toDoubleOrNull() ?: 0.0
                    val fracStr = match.groupValues[3]
                    val fracSec = when (fracStr.length) {
                        1 -> (fracStr.toDoubleOrNull() ?: 0.0) / 10.0
                        2 -> (fracStr.toDoubleOrNull() ?: 0.0) / 100.0
                        3 -> (fracStr.toDoubleOrNull() ?: 0.0) / 1000.0
                        else -> 0.0
                    }
                    val lyricText = match.groupValues[4].trim()
                    if (lyricText.isNotBlank()) {
                        out.add(LyricLine(timeSec = mins * 60.0 + secs + fracSec, text = lyricText))
                    }
                } else {
                    out.add(LyricLine(timeSec = 0.0, text = trimmed))
                }
            }
            return out
        }

        private fun parseSongArray(
            array: JSONArray?,
            defaultArtistName: String? = null,
            defaultArtistId: String? = null,
            defaultAlbumTitle: String? = null,
            defaultAlbumId: String? = null,
            fallbackCover: String? = null,
            markPopular: Boolean = false,
            markNewRelease: Boolean = false,
            defaultGenre: String = "Musik Online"
        ): List<Song> {
            if (array == null) return emptyList()
            val out = mutableListOf<Song>()
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val vid = obj.optString("videoId")
                    .ifBlank { obj.optString("id") }
                    .trim()
                if (vid.isBlank()) continue

                val title = obj.optString("title")
                    .ifBlank { obj.optString("name") }
                    .trim()
                    .ifBlank { "Lagu Tanpa Judul" }

                val rawArtist = obj.optString("artist").trim()
                val resolvedArtist = rawArtist
                    .takeIf { it.isNotBlank() && !it.equals("Unknown Artist", ignoreCase = true) }
                    ?: defaultArtistName.orEmpty()
                val artist = cleanArtistName(resolvedArtist)
                val artistId = obj.optString("artistId").trim().ifBlank { defaultArtistId.orEmpty() }
                    .takeIf { it.isNotBlank() }

                val album = obj.optString("album").trim()
                    .ifBlank { defaultAlbumTitle ?: "Single" }
                val albumId = obj.optString("albumId").trim().ifBlank { defaultAlbumId.orEmpty() }
                    .takeIf { it.isNotBlank() }

                val cover = pickBestThumbnail(obj, fallbackVideoId = vid) ?: fallbackCover
                val durationMs = parseDurationToMs(obj.optString("duration"))
                val rawUrl = obj.optString("url").trim()
                val watchUrl = rawUrl.takeIf { it.startsWith("http://") || it.startsWith("https://") }
                    ?: "https://music.youtube.com/watch?v=$vid"

                out.add(
                    Song(
                        id = vid,
                        title = title,
                        artistName = artist,
                        albumTitle = album,
                        artistId = artistId,
                        albumId = albumId,
                        genre = defaultGenre,
                        mood = if (markPopular) "Populer" else "Fokus",
                        durationMs = durationMs,
                        coverUrl = cover,
                        audioUrl = watchUrl,
                        videoId = vid,
                        watchUrl = watchUrl,
                        sourceType = MusicSourceType.STREAMING,
                        releaseYear = 2026,
                        isPopular = markPopular,
                        isNewRelease = markNewRelease
                    )
                )
            }
            return out
        }

        private fun parseArtistArray(array: JSONArray?): List<Artist> {
            if (array == null) return emptyList()
            val out = mutableListOf<Artist>()
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val id = obj.optString("artistId")
                    .ifBlank { obj.optString("browseId") }
                    .ifBlank { obj.optString("id") }
                    .trim()
                val name = cleanArtistName(
                    obj.optString("name").ifBlank { obj.optString("title") }
                )
                if (id.isBlank() && name.isBlank()) continue
                val subtitle = obj.optString("subtitle")
                    .ifBlank { obj.optString("artist") }
                    .trim()
                    .ifBlank { "Artis Sorevia" }
                val cover = pickBestThumbnail(obj)
                out.add(
                    Artist(
                        id = id.ifBlank { "art_${name.lowercase().replace(' ', '_')}" },
                        name = name,
                        bio = subtitle,
                        imageUrl = cover,
                        genre = subtitle
                    )
                )
            }
            return out
        }

        private fun parseAlbumArray(
            array: JSONArray?,
            fallbackArtist: String = "",
            fallbackArtistId: String = ""
        ): List<Album> {
            if (array == null) return emptyList()
            val out = mutableListOf<Album>()
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val id = obj.optString("id")
                    .ifBlank { obj.optString("browseId") }
                    .ifBlank { obj.optString("albumId") }
                    .trim()
                val title = obj.optString("title")
                    .ifBlank { obj.optString("name") }
                    .trim()
                if (id.isBlank() || title.isBlank()) continue

                val rawArtist = obj.optString("artist")
                    .ifBlank { obj.optString("subtitle") }
                    .ifBlank { fallbackArtist }
                    .trim()
                val year = extractYear(obj.optString("year"))
                    ?: extractYear(rawArtist)
                    ?: 2026
                val artistLabel = if (rawArtist.matches(Regex("^\\d{4}$")) && fallbackArtist.isNotBlank()) {
                    fallbackArtist
                } else {
                    rawArtist.ifBlank { "Artis Sorevia" }
                }
                val cover = pickBestThumbnail(obj)
                out.add(
                    Album(
                        id = id,
                        title = title,
                        artistId = obj.optString("artistId").ifBlank { fallbackArtistId },
                        artistName = artistLabel,
                        coverUrl = cover,
                        releaseYear = year
                    )
                )
            }
            return out
        }

        private fun extractYear(text: String?): Int? {
            if (text.isNullOrBlank()) return null
            val match = Regex("(19|20)\\d{2}").find(text) ?: return null
            return match.value.toIntOrNull()
        }
    }
}
