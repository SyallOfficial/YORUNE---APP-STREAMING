package com.example.data.remote

import com.example.data.model.Album
import com.example.data.model.Artist
import com.example.data.model.MusicSourceType
import com.example.data.model.Playlist
import com.example.data.model.Song
import com.example.data.model.StreamingQuality
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.concurrent.TimeUnit
import com.example.data.domain.SearchHistorySanitizer

class SupabaseDatabaseService(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()
) {
    private val jsonType = "application/json; charset=utf-8".toMediaType()

    suspend fun fetchCatalogSongs(accessToken: String?): List<Song> = withContext(Dispatchers.IO) {
        if (!SupabaseConfig.isConfigured) return@withContext emptyList()
        val url = "${SupabaseConfig.baseUrl}/rest/v1/songs?select=*&is_public=eq.true&order=created_at.desc&limit=100"
        val request = baseRequest(url, accessToken).get().build()
        runCatching {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@withContext emptyList()
                parseCatalogSongsJson(response.body?.string().orEmpty())
            }
        }.getOrElse { emptyList() }
    }

    suspend fun fetchCatalogArtists(accessToken: String?): List<Artist> = withContext(Dispatchers.IO) {
        if (!SupabaseConfig.isConfigured) return@withContext emptyList()
        val url = "${SupabaseConfig.baseUrl}/rest/v1/artists?select=*&order=name.asc&limit=100"
        val request = baseRequest(url, accessToken).get().build()
        runCatching {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@withContext emptyList()
                parseCatalogArtistsJson(response.body?.string().orEmpty())
            }
        }.getOrElse { emptyList() }
    }

    suspend fun fetchCatalogAlbums(accessToken: String?): List<Album> = withContext(Dispatchers.IO) {
        if (!SupabaseConfig.isConfigured) return@withContext emptyList()
        val url = "${SupabaseConfig.baseUrl}/rest/v1/albums?select=*&order=created_at.desc&limit=100"
        val request = baseRequest(url, accessToken).get().build()
        runCatching {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@withContext emptyList()
                parseCatalogAlbumsJson(response.body?.string().orEmpty())
            }
        }.getOrElse { emptyList() }
    }

    suspend fun fetchPublicPlaylists(
        accessToken: String?,
        excludeUserId: String? = null
    ): List<Playlist> = withContext(Dispatchers.IO) {
        if (!SupabaseConfig.isConfigured) return@withContext emptyList()
        val url = "${SupabaseConfig.baseUrl}/rest/v1/playlists?select=id,user_id,name,description,cover_url,is_public,playlist_songs(song_id,position)&is_public=eq.true&order=updated_at.desc&limit=50"
        val request = baseRequest(url, accessToken).get().build()
        runCatching {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@withContext emptyList()
                parsePlaylistsJson(
                    raw = response.body?.string().orEmpty(),
                    markEditorial = true,
                    excludeUserId = excludeUserId
                )
            }
        }.getOrElse { emptyList() }
    }

    suspend fun fetchUserFavorites(userId: String, accessToken: String): Set<String> = withContext(Dispatchers.IO) {
        if (!SupabaseConfig.isConfigured || accessToken.isBlank()) return@withContext emptySet()
        val url = "${SupabaseConfig.baseUrl}/rest/v1/favorites?select=song_id&user_id=eq.$userId"
        val request = baseRequest(url, accessToken).get().build()
        runCatching {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@withContext emptySet()
                val arr = JSONArray(response.body?.string().orEmpty())
                buildSet {
                    for (i in 0 until arr.length()) {
                        val id = arr.getJSONObject(i).optCleanString("song_id")
                        if (id.isNotBlank()) add(id)
                    }
                }
            }
        }.getOrElse { emptySet() }
    }

    suspend fun setFavoriteRemote(
        userId: String,
        songId: String,
        isFavorite: Boolean,
        accessToken: String
    ) = withContext(Dispatchers.IO) {
        if (!SupabaseConfig.isConfigured || accessToken.isBlank()) return@withContext
        if (isFavorite) {
            val payload = JSONObject().apply {
                put("user_id", userId)
                put("song_id", songId)
            }.toString()
            val req = baseRequest("${SupabaseConfig.baseUrl}/rest/v1/favorites", accessToken)
                .addHeader("Prefer", "resolution=merge-duplicates")
                .post(payload.toRequestBody(jsonType))
                .build()
            runCatching { client.newCall(req).execute().close() }
        } else {
            val req = baseRequest(
                "${SupabaseConfig.baseUrl}/rest/v1/favorites?user_id=eq.$userId&song_id=eq.$songId",
                accessToken
            ).delete().build()
            runCatching { client.newCall(req).execute().close() }
        }
    }

    suspend fun fetchUserPlaylists(userId: String, accessToken: String): List<Playlist> = withContext(Dispatchers.IO) {
        if (!SupabaseConfig.isConfigured || accessToken.isBlank()) return@withContext emptyList()
        val url = "${SupabaseConfig.baseUrl}/rest/v1/playlists?select=id,user_id,name,description,cover_url,is_public,playlist_songs(song_id,position)&user_id=eq.$userId&order=updated_at.desc"
        val request = baseRequest(url, accessToken).get().build()
        runCatching {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@withContext emptyList()
                parsePlaylistsJson(
                    raw = response.body?.string().orEmpty(),
                    markEditorial = false,
                    excludeUserId = null
                )
            }
        }.getOrElse { emptyList() }
    }

    suspend fun upsertPlaylistRemote(
        playlist: Playlist,
        userId: String,
        accessToken: String
    ) = withContext(Dispatchers.IO) {
        if (!SupabaseConfig.isConfigured || accessToken.isBlank()) return@withContext
        val payload = JSONObject().apply {
            put("id", playlist.id)
            put("user_id", userId)
            put("name", playlist.name)
            put("description", playlist.description)
            val safeCover = playlist.coverUrl?.takeIf {
                it.startsWith("https://") || it.startsWith("http://")
            }.orEmpty()
            put("cover_url", safeCover)
            put("is_public", playlist.isPublic)
        }.toString()
        val req = baseRequest("${SupabaseConfig.baseUrl}/rest/v1/playlists", accessToken)
            .addHeader("Prefer", "resolution=merge-duplicates")
            .post(payload.toRequestBody(jsonType))
            .build()
        runCatching { client.newCall(req).execute().close() }
    }

    suspend fun addSongToPlaylistRemote(
        playlistId: String,
        songId: String,
        position: Int,
        accessToken: String
    ) = withContext(Dispatchers.IO) {
        if (!SupabaseConfig.isConfigured || accessToken.isBlank()) return@withContext
        val payload = JSONObject().apply {
            put("playlist_id", playlistId)
            put("song_id", songId)
            put("position", position)
        }.toString()
        val req = baseRequest("${SupabaseConfig.baseUrl}/rest/v1/playlist_songs?on_conflict=playlist_id,song_id", accessToken)
            .addHeader("Prefer", "resolution=merge-duplicates")
            .post(payload.toRequestBody(jsonType))
            .build()
        runCatching { client.newCall(req).execute().close() }
    }

    suspend fun reorderPlaylistSongsRemote(
        playlistId: String,
        orderedSongIds: List<String>,
        accessToken: String
    ) = withContext(Dispatchers.IO) {
        if (!SupabaseConfig.isConfigured || accessToken.isBlank() || orderedSongIds.isEmpty()) return@withContext
        orderedSongIds.forEachIndexed { idx, songId ->
            val payload = JSONObject().apply {
                put("position", idx)
            }.toString()
            val encodedSid = URLEncoder.encode(songId, StandardCharsets.UTF_8.name())
            val req = baseRequest(
                "${SupabaseConfig.baseUrl}/rest/v1/playlist_songs?playlist_id=eq.$playlistId&song_id=eq.$encodedSid",
                accessToken
            )
                .patch(payload.toRequestBody(jsonType))
                .build()
            runCatching { client.newCall(req).execute().close() }
        }
    }

    suspend fun removeSongFromPlaylistRemote(
        playlistId: String,
        songId: String,
        accessToken: String
    ) = withContext(Dispatchers.IO) {
        if (!SupabaseConfig.isConfigured || accessToken.isBlank()) return@withContext
        val req = baseRequest(
            "${SupabaseConfig.baseUrl}/rest/v1/playlist_songs?playlist_id=eq.$playlistId&song_id=eq.$songId",
            accessToken
        ).delete().build()
        runCatching { client.newCall(req).execute().close() }
    }

    suspend fun deletePlaylistRemote(playlistId: String, accessToken: String) = withContext(Dispatchers.IO) {
        if (!SupabaseConfig.isConfigured || accessToken.isBlank()) return@withContext
        val req = baseRequest("${SupabaseConfig.baseUrl}/rest/v1/playlists?id=eq.$playlistId", accessToken)
            .delete()
            .build()
        runCatching { client.newCall(req).execute().close() }
    }

    suspend fun syncProfileQuality(
        userId: String,
        fullName: String,
        quality: StreamingQuality,
        accessToken: String
    ) = withContext(Dispatchers.IO) {
        if (!SupabaseConfig.isConfigured || accessToken.isBlank()) return@withContext
        val payload = JSONObject().apply {
            put("id", userId)
            put("full_name", fullName)
            put("streaming_quality", quality.name.lowercase())
        }.toString()
        val req = baseRequest("${SupabaseConfig.baseUrl}/rest/v1/profiles", accessToken)
            .addHeader("Prefer", "resolution=merge-duplicates")
            .post(payload.toRequestBody(jsonType))
            .build()
        runCatching { client.newCall(req).execute().close() }
    }

    suspend fun recordListeningHistoryRemote(
        userId: String,
        songId: String,
        accessToken: String
    ) = withContext(Dispatchers.IO) {
        if (!SupabaseConfig.isConfigured || accessToken.isBlank()) return@withContext
        val payload = JSONObject().apply {
            put("user_id", userId)
            put("song_id", songId)
        }.toString()
        val req = baseRequest("${SupabaseConfig.baseUrl}/rest/v1/listening_history", accessToken)
            .post(payload.toRequestBody(jsonType))
            .build()
        runCatching { client.newCall(req).execute().close() }
    }

    data class RemoteStreakRow(
        val currentStreak: Int,
        val longestStreak: Int,
        val lastLoginDate: String?,
        val recentActivityDates: Set<String>,
        val loggedInToday: Boolean,
        val streakReset: Boolean
    )

    suspend fun recordDailyLoginStreakRemote(
        accessToken: String,
        localDateIso: String
    ): Result<RemoteStreakRow> = withContext(Dispatchers.IO) {
        if (!SupabaseConfig.isConfigured || accessToken.isBlank()) {
            return@withContext Result.failure(IllegalStateException("Supabase belum terhubung"))
        }
        val payload = JSONObject().apply {
            put("p_local_date", localDateIso)
        }.toString()
        val req = baseRequest(
            "${SupabaseConfig.baseUrl}/rest/v1/rpc/record_daily_login_streak",
            accessToken
        ).post(payload.toRequestBody(jsonType)).build()
        runCatching {
            client.newCall(req).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    throw IllegalStateException("Gagal sinkronisasi streak (HTTP ${response.code})")
                }
                parseStreakRpcResponse(raw)
                    ?: throw IllegalStateException("Format respons streak tidak valid")
            }
        }
    }

    suspend fun fetchUserStreakRemote(
        userId: String,
        accessToken: String
    ): RemoteStreakRow? = withContext(Dispatchers.IO) {
        if (!SupabaseConfig.isConfigured || accessToken.isBlank() || userId.isBlank()) return@withContext null
        val url = "${SupabaseConfig.baseUrl}/rest/v1/user_streaks?select=current_streak,longest_streak,last_login_date,recent_activity_dates&user_id=eq.$userId&limit=1"
        val req = baseRequest(url, accessToken).get().build()
        runCatching {
            client.newCall(req).execute().use { response ->
                if (!response.isSuccessful) return@withContext null
                parseStreakRpcResponse(response.body?.string().orEmpty())
            }
        }.getOrNull()
    }

    suspend fun fetchSearchHistoryRemote(
        userId: String,
        accessToken: String
    ): Result<List<String>> = withContext(Dispatchers.IO) {
        if (!SupabaseConfig.isConfigured || accessToken.isBlank() || userId.isBlank()) {
            return@withContext Result.failure(IllegalStateException("Supabase belum terhubung"))
        }
        val url = "${SupabaseConfig.baseUrl}/rest/v1/search_history?select=query,updated_at&user_id=eq.$userId&order=updated_at.desc&limit=20"
        val req = baseRequest(url, accessToken).get().build()
        runCatching {
            client.newCall(req).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    throw IllegalStateException("Gagal mengambil riwayat pencarian (HTTP ${response.code})")
                }
                parseSearchHistoryJson(raw)
            }
        }
    }

    suspend fun upsertSearchHistoryRemote(
        userId: String,
        query: String,
        accessToken: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        if (!SupabaseConfig.isConfigured || accessToken.isBlank() || userId.isBlank()) {
            return@withContext Result.failure(IllegalStateException("Supabase belum terhubung"))
        }
        val cleaned = SearchHistorySanitizer.sanitize(query)
            ?: return@withContext Result.failure(IllegalArgumentException("Kata kunci tidak valid"))
        val normalized = SearchHistorySanitizer.normalizeKey(cleaned)
            ?: return@withContext Result.failure(IllegalArgumentException("Kata kunci tidak valid"))

        val payload = JSONObject().apply {
            put("user_id", userId)
            put("query", cleaned)
            put("normalized_query", normalized)
        }.toString()

        val req = baseRequest(
            "${SupabaseConfig.baseUrl}/rest/v1/search_history?on_conflict=user_id,normalized_query",
            accessToken
        )
            .addHeader("Prefer", "resolution=merge-duplicates")
            .post(payload.toRequestBody(jsonType))
            .build()

        runCatching {
            client.newCall(req).execute().use { response ->
                if (!response.isSuccessful) {
                    throw IllegalStateException("Gagal menyimpan riwayat pencarian (HTTP ${response.code})")
                }
            }
        }
    }

    suspend fun deleteSearchHistoryItemRemote(
        userId: String,
        query: String,
        accessToken: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        if (!SupabaseConfig.isConfigured || accessToken.isBlank() || userId.isBlank()) {
            return@withContext Result.failure(IllegalStateException("Supabase belum terhubung"))
        }
        val normalized = SearchHistorySanitizer.normalizeKey(query) ?: query.trim().lowercase()
        val encoded = URLEncoder.encode(normalized, StandardCharsets.UTF_8.name())
        val req = baseRequest(
            "${SupabaseConfig.baseUrl}/rest/v1/search_history?user_id=eq.$userId&normalized_query=eq.$encoded",
            accessToken
        ).delete().build()

        runCatching {
            client.newCall(req).execute().use { response ->
                if (!response.isSuccessful) {
                    throw IllegalStateException("Gagal menghapus riwayat pencarian (HTTP ${response.code})")
                }
            }
        }
    }

    suspend fun clearSearchHistoryRemote(
        userId: String,
        accessToken: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        if (!SupabaseConfig.isConfigured || accessToken.isBlank() || userId.isBlank()) {
            return@withContext Result.failure(IllegalStateException("Supabase belum terhubung"))
        }
        val req = baseRequest(
            "${SupabaseConfig.baseUrl}/rest/v1/search_history?user_id=eq.$userId",
            accessToken
        ).delete().build()

        runCatching {
            client.newCall(req).execute().use { response ->
                if (!response.isSuccessful) {
                    throw IllegalStateException("Gagal mengosongkan riwayat pencarian (HTTP ${response.code})")
                }
            }
        }
    }

    data class RemoteTrackPlayStat(
        val song: Song,
        val playCount: Int,
        val lastPlayedAtMs: Long
    )

    suspend fun fetchUserTrackStatsRemote(
        userId: String,
        accessToken: String
    ): List<RemoteTrackPlayStat> = withContext(Dispatchers.IO) {
        if (!SupabaseConfig.isConfigured || accessToken.isBlank() || userId.isBlank()) return@withContext emptyList()
        val url = "${SupabaseConfig.baseUrl}/rest/v1/user_track_stats?select=song_id,title,artist_name,album_title,cover_url,audio_url,duration_ms,play_count,last_played_at&user_id=eq.$userId&order=play_count.desc&limit=50"
        val req = baseRequest(url, accessToken).get().build()
        runCatching {
            client.newCall(req).execute().use { response ->
                if (!response.isSuccessful) return@withContext emptyList()
                val raw = response.body?.string().orEmpty()
                if (raw.isBlank()) return@withContext emptyList()
                val arr = JSONArray(raw)
                buildList {
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val sid = obj.optCleanString("song_id")
                        val count = obj.optInt("play_count", 0)
                        if (sid.isBlank() || count <= 0) continue
                        val title = obj.optCleanString("title", "Lagu")
                        val artist = obj.optCleanString("artist_name", "Artis")
                        val album = obj.optCleanString("album_title", "Single")
                        val cover = obj.optCleanString("cover_url").ifBlank { null }
                        val audio = obj.optCleanString("audio_url")
                        val duration = obj.optLong("duration_ms", 0L).coerceAtLeast(0L)
                        add(
                            RemoteTrackPlayStat(
                                song = Song(
                                    id = sid,
                                    title = title,
                                    artistName = artist,
                                    albumTitle = album,
                                    durationMs = duration,
                                    coverUrl = cover,
                                    audioUrl = audio,
                                    sourceType = MusicSourceType.STREAMING
                                ),
                                playCount = count,
                                lastPlayedAtMs = System.currentTimeMillis()
                            )
                        )
                    }
                }
            }
        }.getOrElse { emptyList() }
    }

    suspend fun upsertTrackPlayStatRemote(
        userId: String,
        song: Song,
        playCount: Int,
        accessToken: String
    ) = withContext(Dispatchers.IO) {
        if (!SupabaseConfig.isConfigured || accessToken.isBlank() || userId.isBlank() || playCount <= 0) return@withContext
        val safeCover = song.coverUrl?.takeIf { it.startsWith("http://") || it.startsWith("https://") }.orEmpty()
        val safeAudio = song.audioUrl.takeIf { it.startsWith("http://") || it.startsWith("https://") }.orEmpty()
        val payload = JSONObject().apply {
            put("user_id", userId)
            put("song_id", song.id)
            put("title", song.title)
            put("artist_name", song.artistName)
            put("album_title", song.albumTitle)
            put("cover_url", safeCover)
            put("audio_url", safeAudio)
            put("duration_ms", song.durationMs)
            put("play_count", playCount)
        }.toString()
        val req = baseRequest(
            "${SupabaseConfig.baseUrl}/rest/v1/user_track_stats?on_conflict=user_id,song_id",
            accessToken
        )
            .addHeader("Prefer", "resolution=merge-duplicates")
            .post(payload.toRequestBody(jsonType))
            .build()
        runCatching { client.newCall(req).execute().close() }
    }

    private fun baseRequest(url: String, accessToken: String?): Request.Builder {
        val builder = Request.Builder()
            .url(url)
            .addHeader("apikey", SupabaseConfig.anonKey)
            .addHeader("Content-Type", "application/json")
        val bearer = accessToken?.takeIf { it.isNotBlank() } ?: SupabaseConfig.anonKey
        return builder.addHeader("Authorization", "Bearer $bearer")
    }

    companion object {
        fun parseCatalogSongsJson(raw: String): List<Song> {
            if (raw.isBlank()) return emptyList()
            val arr = JSONArray(raw)
            return buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    if (!obj.optBoolean("is_public", true)) continue
                    val id = obj.optCleanString("id")
                    val audioUrl = obj.optCleanString("audio_url")
                    if (id.isBlank() || audioUrl.isBlank()) continue
                    val category = obj.optCleanString("category")
                    val isPopular = if (obj.has("is_popular")) {
                        obj.optBoolean("is_popular", false)
                    } else {
                        category.equals("Popular", ignoreCase = true) ||
                            category.equals("Recommended", ignoreCase = true)
                    }
                    val isNewRelease = if (obj.has("is_new_release")) {
                        obj.optBoolean("is_new_release", false)
                    } else {
                        category.equals("New Release", ignoreCase = true) ||
                            category.equals("Terbaru", ignoreCase = true)
                    }
                    add(
                        Song(
                            id = id,
                            title = obj.optCleanString("title", "Tanpa Judul"),
                            artistName = obj.optCleanString("artist_name", "Artis Sorevia"),
                            albumTitle = obj.optCleanString("album_title", "Single"),
                            artistId = obj.optCleanString("artist_id").ifBlank { null },
                            albumId = obj.optCleanString("album_id").ifBlank { null },
                            genre = obj.optCleanString("genre", "Electronic"),
                            mood = obj.optCleanString("mood", "Chill"),
                            durationMs = obj.optLong("duration_ms", 0L).coerceAtLeast(0L),
                            coverUrl = obj.optCleanString("cover_url").ifBlank { null },
                            audioUrl = audioUrl,
                            sourceType = MusicSourceType.STREAMING,
                            accentHex = 0xFFFFFFFF,
                            releaseYear = obj.optInt("release_year", 2026),
                            isPopular = isPopular,
                            isNewRelease = isNewRelease
                        )
                    )
                }
            }
        }

        fun parseCatalogArtistsJson(raw: String): List<Artist> {
            if (raw.isBlank()) return emptyList()
            val arr = JSONArray(raw)
            return buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val id = obj.optCleanString("id")
                    val name = obj.optCleanString("name")
                    if (id.isBlank() || name.isBlank()) continue
                    add(
                        Artist(
                            id = id,
                            name = name,
                            bio = obj.optCleanString("bio"),
                            imageUrl = obj.optCleanString("avatar_url").ifBlank { null },
                            genre = obj.optCleanString("genre", "Musik")
                        )
                    )
                }
            }
        }

        fun parseCatalogAlbumsJson(raw: String): List<Album> {
            if (raw.isBlank()) return emptyList()
            val arr = JSONArray(raw)
            return buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val id = obj.optCleanString("id")
                    val title = obj.optCleanString("title")
                    if (id.isBlank() || title.isBlank()) continue
                    add(
                        Album(
                            id = id,
                            title = title,
                            artistId = obj.optCleanString("artist_id"),
                            artistName = obj.optCleanString("artist_name"),
                            coverUrl = obj.optCleanString("cover_url").ifBlank { null },
                            releaseYear = obj.optInt("release_year", 2026)
                        )
                    )
                }
            }
        }

        fun parsePlaylistsJson(
            raw: String,
            markEditorial: Boolean,
            excludeUserId: String?
        ): List<Playlist> {
            if (raw.isBlank()) return emptyList()
            val arr = JSONArray(raw)
            return buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val ownerId = obj.optCleanString("user_id")
                    if (!excludeUserId.isNullOrBlank() && ownerId == excludeUserId) continue
                    val id = obj.optCleanString("id")
                    if (id.isBlank()) continue
                    val relArr = obj.optJSONArray("playlist_songs") ?: JSONArray()
                    val pairs = mutableListOf<Pair<Int, String>>()
                    for (j in 0 until relArr.length()) {
                        val rel = relArr.getJSONObject(j)
                        val sid = rel.optCleanString("song_id")
                        if (sid.isNotBlank()) pairs.add(rel.optInt("position", j) to sid)
                    }
                    add(
                        Playlist(
                            id = id,
                            name = obj.optCleanString("name", "Playlist"),
                            description = obj.optCleanString("description"),
                            coverUrl = obj.optCleanString("cover_url").ifBlank { null },
                            isPublic = obj.optBoolean("is_public", false),
                            isEditorial = markEditorial,
                            songIds = pairs.sortedBy { it.first }.map { it.second }
                        )
                    )
                }
            }
        }

        fun parseStreakRpcResponse(raw: String): RemoteStreakRow? {
            val trimmed = raw.trim()
            if (trimmed.isBlank()) return null
            val obj: JSONObject = when {
                trimmed.startsWith("[") -> {
                    val arr = JSONArray(trimmed)
                    if (arr.length() == 0) return null
                    arr.getJSONObject(0)
                }
                trimmed.startsWith("{") -> JSONObject(trimmed)
                else -> return null
            }
            val datesArr = obj.optJSONArray("recent_activity_dates") ?: JSONArray()
            val dates = buildSet {
                for (i in 0 until datesArr.length()) {
                    val d = datesArr.optString(i).trim()
                    if (d.isNotBlank() && !d.equals("null", ignoreCase = true)) {
                        add(d.take(10))
                    }
                }
            }
            val lastDate = obj.optCleanString("last_login_date").take(10).ifBlank { null }
            return RemoteStreakRow(
                currentStreak = obj.optInt("current_streak", 0).coerceAtLeast(0),
                longestStreak = obj.optInt("longest_streak", 0).coerceAtLeast(0),
                lastLoginDate = lastDate,
                recentActivityDates = dates,
                loggedInToday = obj.optBoolean("logged_in_today", false),
                streakReset = obj.optBoolean("streak_reset", false)
            )
        }

        fun parseSearchHistoryJson(raw: String): List<String> {
            val trimmed = raw.trim()
            if (trimmed.isBlank()) return emptyList()
            val arr = JSONArray(trimmed)
            val parsed = buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val q = obj.optCleanString("query")
                    if (q.isNotBlank()) add(q)
                }
            }
            return SearchHistorySanitizer.mergeOrderedHistory(primary = parsed)
        }
    }
}

private fun JSONObject.optCleanString(key: String, fallback: String = ""): String {
    if (isNull(key)) return fallback
    val value = optString(key, fallback)
    return if (value.equals("null", ignoreCase = true)) fallback else value.trim()
}
