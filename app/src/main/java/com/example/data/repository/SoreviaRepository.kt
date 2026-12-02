package com.example.data.repository

import android.net.Uri
import com.example.data.local.FavoriteEntity
import com.example.data.local.ListeningHistoryEntity
import com.example.data.local.PlaylistEntity
import com.example.data.local.PlaylistSongCrossRef
import com.example.data.local.SongEntity
import com.example.data.local.SoreviaDao
import com.example.data.local.UserPreferencesRepository
import com.example.data.model.Album
import com.example.data.model.AlbumDetail
import com.example.data.model.Artist
import com.example.data.model.ArtistDetail
import com.example.data.model.ListeningHistoryEntry
import com.example.data.model.LyricsState
import com.example.data.model.MusicSourceType
import com.example.data.model.Playlist
import com.example.data.model.RepeatMode
import com.example.data.model.Song
import com.example.data.model.StreamingQuality
import com.example.data.model.UserSession
import com.example.data.remote.AuthResult
import com.example.data.remote.MusicSearchResult
import com.example.data.remote.SoreviaMusicApiService
import com.example.data.remote.SupabaseAuthService
import com.example.data.remote.SupabaseConfig
import com.example.data.remote.SupabaseDatabaseService
import com.example.data.source.LocalMusicScanner
import com.example.data.source.SupabaseCatalogAdapter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.UUID

class SoreviaRepository(
    private val dao: SoreviaDao,
    private val prefs: UserPreferencesRepository,
    private val authService: SupabaseAuthService,
    private val dbService: SupabaseDatabaseService,
    private val supabaseAdapter: SupabaseCatalogAdapter,
    private val localScanner: LocalMusicScanner,
    private val musicApiService: SoreviaMusicApiService = SoreviaMusicApiService()
) {
    private val repoScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _remoteArtists = MutableStateFlow<List<Artist>>(emptyList())
    val remoteArtistsFlow: StateFlow<List<Artist>> = _remoteArtists.asStateFlow()

    private val _remoteAlbums = MutableStateFlow<List<Album>>(emptyList())
    val remoteAlbumsFlow: StateFlow<List<Album>> = _remoteAlbums.asStateFlow()

    val sessionFlow: Flow<UserSession> = prefs.userSessionFlow
    val streamingQualityFlow: Flow<StreamingQuality> = prefs.streamingQualityFlow
    val shuffleFlow: Flow<Boolean> = prefs.shuffleFlow
    val repeatModeFlow: Flow<RepeatMode> = prefs.repeatModeFlow
    val volumeFlow: Flow<Float> = prefs.volumeFlow
    val autoPlayNextFlow: Flow<Boolean> = prefs.autoPlayNextFlow
    val searchHistoryFlow: Flow<List<String>> = prefs.searchHistoryFlow
    val savedAlbumsFlow: Flow<Set<String>> = prefs.savedAlbumsFlow
    val followedArtistsFlow: Flow<Set<String>> = prefs.followedArtistsFlow
    val highContrastGlassFlow: Flow<Boolean> = prefs.highContrastGlassFlow
    val compactLayoutFlow: Flow<Boolean> = prefs.compactLayoutFlow
    val lastPlayedFlow: Flow<Pair<String?, Long>> = prefs.lastPlayedFlow

    val songsFlow: Flow<List<Song>> = combine(
        dao.observeAllSongs(),
        dao.observeFavoriteSongIds()
    ) { entities, favoriteIds ->
        val favSet = favoriteIds.toSet()
        entities
            .filterNot { it.sourceType.equals("BUNDLED", ignoreCase = true) }
            .map { entity -> entity.toDomain(isFavorite = favSet.contains(entity.id)) }
    }

    val playlistsFlow: Flow<List<Playlist>> = combine(
        dao.observePlaylists(),
        dao.observePlaylistSongRefs()
    ) { playlists, refs ->
        val grouped = refs.groupBy { it.playlistId }
        playlists.map { pl ->
            Playlist(
                id = pl.id,
                name = pl.name,
                description = pl.description,
                coverUrl = pl.coverUrl,
                isPublic = pl.isPublic,
                isEditorial = pl.isEditorial,
                songIds = grouped[pl.id].orEmpty().sortedBy { it.position }.map { it.songId },
                updatedAt = pl.updatedAt
            )
        }
    }

    val historyFlow: Flow<List<ListeningHistoryEntry>> = dao.observeListeningHistory().combine(songsFlow) { history, _ ->
        history.map {
            ListeningHistoryEntry(
                songId = it.songId,
                playedAt = it.playedAt,
                lastPositionMs = it.lastPositionMs
            )
        }
    }

    suspend fun initializeLocalState() {
        // Purge any legacy bundled demo tracks/playlists cached on upgrade
        dao.deleteLegacyBundledSongs()
        dao.deleteLegacyDemoPlaylists()
    }

    suspend fun initializeCatalog(): Boolean {
        initializeLocalState()

        var session = prefs.userSessionFlow.first()
        if (SupabaseConfig.isConfigured && session.isSignedIn && session.refreshToken.isNotBlank()) {
            val refreshed = authService.refreshSession(session.refreshToken)
            if (refreshed is AuthResult.Success) {
                prefs.saveSession(refreshed.session)
                session = refreshed.session
            }
        }

        val fetched = fetchRemoteCatalog(session)
        if (SupabaseConfig.isConfigured && session.isSignedIn) {
            syncUserCloudData(session)
        }
        return fetched
    }

    suspend fun refreshCatalog(): Boolean {
        val session = prefs.userSessionFlow.first()
        val fetchedAny = fetchRemoteCatalog(session)
        if (SupabaseConfig.isConfigured && session.isSignedIn) {
            syncUserCloudData(session)
        }
        return fetchedAny
    }

    private suspend fun fetchRemoteCatalog(session: UserSession): Boolean = coroutineScope {
        val homeQueries = listOf(
            HomeFeedQuery("Trending 2026", "Pop & Hits", popular = true, newRelease = true),
            HomeFeedQuery("Lagu Indonesia Populer 2026", "Pop Indonesia", popular = true, newRelease = false),
            HomeFeedQuery("Top Hits 2026", "Global Hits", popular = true, newRelease = true),
            HomeFeedQuery("Chill Lofi Indonesia", "Lo-Fi", popular = false, newRelease = false)
        )

        val apiResults = homeQueries.map { spec ->
            async {
                musicApiService.search(
                    query = spec.query,
                    type = "all",
                    markPopular = spec.popular,
                    markNewRelease = spec.newRelease,
                    defaultGenre = spec.genre
                ).getOrNull()
            }
        }.awaitAll().filterNotNull()

        val apiSongs = apiResults.flatMap { it.songs }.distinctBy { it.id }
        val apiArtists = apiResults.flatMap { it.artists }.distinctBy { it.id }
        val apiAlbums = apiResults.flatMap { it.albums }.distinctBy { it.id }

        if (apiSongs.isNotEmpty()) {
            dao.upsertSongs(apiSongs.map { it.toEntity() })
        }

        var supaSongsEmpty = true
        var supaPlaylistsEmpty = true
        val mergedArtists = mutableListOf<Artist>()
        val mergedAlbums = mutableListOf<Album>()
        mergedArtists.addAll(apiArtists)
        mergedAlbums.addAll(apiAlbums)

        if (SupabaseConfig.isConfigured) {
            val token = session.accessToken.takeIf { it.isNotBlank() }
            val remoteSongs = supabaseAdapter.fetchSongs(token)
            if (remoteSongs.isNotEmpty()) {
                supaSongsEmpty = false
                dao.upsertSongs(remoteSongs.map { it.toEntity() })
            }

            val artists = supabaseAdapter.fetchArtists(token)
            if (artists.isNotEmpty()) {
                mergedArtists.addAll(artists)
            }

            val albums = supabaseAdapter.fetchAlbums(token)
            if (albums.isNotEmpty()) {
                mergedAlbums.addAll(albums)
            }

            val publicPlaylists = supabaseAdapter.fetchPublicPlaylists(
                accessToken = token,
                excludeUserId = session.userId.takeIf { it.isNotBlank() }
            )
            if (publicPlaylists.isNotEmpty()) {
                supaPlaylistsEmpty = false
            }
            publicPlaylists.forEach { pl ->
                dao.upsertPlaylist(
                    PlaylistEntity(
                        id = pl.id,
                        name = pl.name,
                        description = pl.description,
                        coverUrl = pl.coverUrl,
                        isPublic = true,
                        isEditorial = true,
                        updatedAt = pl.updatedAt
                    )
                )
                pl.songIds.forEachIndexed { idx, sid ->
                    dao.addSongToPlaylist(PlaylistSongCrossRef(pl.id, sid, idx))
                }
            }
        }

        if (mergedArtists.isNotEmpty()) {
            _remoteArtists.value = mergedArtists.distinctBy { it.id }
        }
        if (mergedAlbums.isNotEmpty()) {
            _remoteAlbums.value = mergedAlbums.distinctBy { it.id }
        }

        apiSongs.isNotEmpty() || !supaSongsEmpty || !supaPlaylistsEmpty
    }

    suspend fun searchMusic(query: String, type: String = "all"): Result<MusicSearchResult> {
        val result = musicApiService.search(query = query, type = type)
        result.getOrNull()?.let { parsed ->
            if (parsed.songs.isNotEmpty()) {
                dao.upsertSongs(parsed.songs.map { it.toEntity() })
            }
        }
        return result
    }

    suspend fun fetchSearchSuggestions(query: String): Result<List<String>> {
        return musicApiService.suggest(query)
    }

    suspend fun fetchArtistDetail(
        artistId: String,
        fallbackName: String = "",
        fallbackCoverUrl: String? = null
    ): Result<ArtistDetail> {
        val result = musicApiService.fetchArtistDetail(
            artistId = artistId,
            fallbackName = fallbackName,
            fallbackCoverUrl = fallbackCoverUrl
        )
        result.getOrNull()?.let { detail ->
            if (detail.topSongs.isNotEmpty()) {
                dao.upsertSongs(detail.topSongs.map { it.toEntity() })
            }
        }
        return result
    }

    suspend fun fetchAlbumDetail(
        albumId: String,
        fallbackTitle: String = "",
        fallbackArtist: String = "",
        fallbackCoverUrl: String? = null
    ): Result<AlbumDetail> {
        val result = musicApiService.fetchAlbumDetail(
            albumId = albumId,
            fallbackTitle = fallbackTitle,
            fallbackArtist = fallbackArtist,
            fallbackCoverUrl = fallbackCoverUrl
        )
        result.getOrNull()?.let { detail ->
            if (detail.songs.isNotEmpty()) {
                dao.upsertSongs(detail.songs.map { it.toEntity() })
            }
        }
        return result
    }

    suspend fun resolveAudioStreamUrl(song: Song): Result<String> {
        return musicApiService.resolveAudioStream(song)
    }

    fun invalidateAudioStreamCache(song: Song) {
        musicApiService.invalidateStreamCache(song)
    }

    suspend fun fetchLyrics(song: Song): Result<LyricsState> {
        return musicApiService.fetchLyrics(song)
    }

    suspend fun cacheSongs(songs: List<Song>) {
        if (songs.isNotEmpty()) {
            dao.upsertSongs(songs.map { it.toEntity() })
        }
    }

    suspend fun signInWithEmail(email: String, password: String): AuthResult {
        val result = authService.signInWithEmail(email, password)
        if (result is AuthResult.Success) {
            prefs.saveSession(result.session)
            syncUserCloudData(result.session)
        }
        return result
    }

    suspend fun signUpWithEmail(fullName: String, email: String, password: String): AuthResult {
        val result = authService.signUpWithEmail(fullName, email, password)
        if (result is AuthResult.Success) {
            prefs.saveSession(result.session)
            syncUserCloudData(result.session)
        }
        return result
    }

    suspend fun prepareGoogleOAuthUri(): Uri? {
        if (!SupabaseConfig.isConfigured) return null
        val verifier = authService.generateCodeVerifier()
        prefs.saveOAuthCodeVerifier(verifier)
        return authService.buildGoogleOAuthUrl(verifier)
    }

    suspend fun handleOAuthCallback(uri: Uri): AuthResult {
        val verifier = prefs.consumeOAuthCodeVerifier()
        val result = authService.handleOAuthCallback(uri, verifier)
        if (result is AuthResult.Success) {
            prefs.saveSession(result.session)
            syncUserCloudData(result.session)
        }
        return result
    }

    suspend fun enterLocalMode() {
        prefs.saveSession(
            UserSession(
                userId = "",
                email = "",
                fullName = "Pendengar Sorevia",
                isLocalMode = true
            )
        )
    }

    suspend fun signOut() {
        val session = prefs.userSessionFlow.first()
        if (session.accessToken.isNotBlank()) {
            authService.signOut(session.accessToken)
        }
        prefs.clearSession()
    }

    suspend fun updateProfileName(newName: String) {
        val cleaned = newName.trim()
        if (cleaned.length < 2) return
        prefs.updateFullName(cleaned)
        val session = prefs.userSessionFlow.first()
        val quality = prefs.streamingQualityFlow.first()
        if (session.isSignedIn) {
            repoScope.launch {
                dbService.syncProfileQuality(session.userId, cleaned, quality, session.accessToken)
            }
        }
    }

    suspend fun importLocalAudioFiles(uris: List<Uri>): List<Song> {
        val imported = localScanner.importAudioUris(uris)
        if (imported.isNotEmpty()) {
            dao.upsertSongs(imported.map { it.toEntity() })
        }
        return imported
    }

    suspend fun toggleFavorite(songId: String, song: Song? = null): Boolean {
        if (song != null) {
            dao.upsertSong(song.toEntity())
        }
        val currentFavs = dao.observeFavoriteSongIds().first().toSet()
        val nextFav = !currentFavs.contains(songId)
        if (nextFav) {
            dao.addFavorite(FavoriteEntity(songId = songId))
        } else {
            dao.removeFavorite(songId)
        }
        val session = prefs.userSessionFlow.first()
        if (session.isSignedIn) {
            repoScope.launch {
                dbService.setFavoriteRemote(session.userId, songId, nextFav, session.accessToken)
            }
        }
        return nextFav
    }

    suspend fun createPlaylist(name: String, description: String): Playlist {
        val playlist = Playlist(
            id = UUID.randomUUID().toString(),
            name = name.trim(),
            description = description.trim(),
            isPublic = false,
            isEditorial = false
        )
        dao.upsertPlaylist(
            PlaylistEntity(
                id = playlist.id,
                name = playlist.name,
                description = playlist.description,
                coverUrl = null,
                isPublic = false,
                isEditorial = false
            )
        )
        val session = prefs.userSessionFlow.first()
        if (session.isSignedIn) {
            repoScope.launch {
                dbService.upsertPlaylistRemote(playlist, session.userId, session.accessToken)
            }
        }
        return playlist
    }

    suspend fun renamePlaylist(playlist: Playlist, newName: String, newDescription: String) {
        val updated = playlist.copy(
            name = newName.trim(),
            description = newDescription.trim(),
            updatedAt = System.currentTimeMillis()
        )
        dao.upsertPlaylist(
            PlaylistEntity(
                id = updated.id,
                name = updated.name,
                description = updated.description,
                coverUrl = updated.coverUrl,
                isPublic = updated.isPublic,
                isEditorial = updated.isEditorial,
                updatedAt = updated.updatedAt
            )
        )
        val session = prefs.userSessionFlow.first()
        if (session.isSignedIn && !updated.isEditorial) {
            repoScope.launch {
                dbService.upsertPlaylistRemote(updated, session.userId, session.accessToken)
            }
        }
    }

    suspend fun deletePlaylist(playlistId: String) {
        dao.deletePlaylist(playlistId)
        val session = prefs.userSessionFlow.first()
        if (session.isSignedIn) {
            repoScope.launch {
                dbService.deletePlaylistRemote(playlistId, session.accessToken)
            }
        }
    }

    suspend fun addSongToPlaylist(playlistId: String, song: Song) {
        dao.upsertSong(song.toEntity())
        val count = dao.countSongsInPlaylist(playlistId)
        dao.addSongToPlaylist(
            PlaylistSongCrossRef(
                playlistId = playlistId,
                songId = song.id,
                position = count
            )
        )
        val session = prefs.userSessionFlow.first()
        if (session.isSignedIn) {
            repoScope.launch {
                dbService.addSongToPlaylistRemote(playlistId, song.id, count, session.accessToken)
            }
        }
    }

    suspend fun removeSongFromPlaylist(playlistId: String, songId: String) {
        dao.removeSongFromPlaylist(playlistId, songId)
        val session = prefs.userSessionFlow.first()
        if (session.isSignedIn) {
            repoScope.launch {
                dbService.removeSongFromPlaylistRemote(playlistId, songId, session.accessToken)
            }
        }
    }

    suspend fun recordListeningHistory(song: Song, positionMs: Long) {
        dao.upsertSong(song.toEntity())
        dao.upsertHistory(
            ListeningHistoryEntity(
                songId = song.id,
                playedAt = System.currentTimeMillis(),
                lastPositionMs = positionMs
            )
        )
        val session = prefs.userSessionFlow.first()
        if (session.isSignedIn && song.sourceType == MusicSourceType.STREAMING) {
            repoScope.launch {
                dbService.recordListeningHistoryRemote(
                    userId = session.userId,
                    songId = song.id,
                    accessToken = session.accessToken
                )
            }
        }
    }

    suspend fun addSearchHistory(query: String) = prefs.addSearchHistory(query)
    suspend fun removeSearchHistory(query: String) = prefs.removeSearchHistory(query)
    suspend fun clearSearchHistory() = prefs.clearSearchHistory()

    suspend fun toggleSavedAlbum(albumTitle: String): Boolean = prefs.toggleSavedAlbum(albumTitle)
    suspend fun toggleFollowedArtist(artistName: String): Boolean = prefs.toggleFollowedArtist(artistName)

    suspend fun setStreamingQuality(quality: StreamingQuality) {
        prefs.setStreamingQuality(quality)
        val session = prefs.userSessionFlow.first()
        if (session.isSignedIn) {
            repoScope.launch {
                dbService.syncProfileQuality(session.userId, session.fullName, quality, session.accessToken)
            }
        }
    }

    suspend fun setShuffle(enabled: Boolean) = prefs.setShuffle(enabled)
    suspend fun setRepeatMode(mode: RepeatMode) = prefs.setRepeatMode(mode)
    suspend fun setVolume(volume: Float) = prefs.setVolume(volume)
    suspend fun setAutoPlayNext(enabled: Boolean) = prefs.setAutoPlayNext(enabled)
    suspend fun setHighContrastGlass(enabled: Boolean) = prefs.setHighContrastGlass(enabled)
    suspend fun setCompactLayout(enabled: Boolean) = prefs.setCompactLayout(enabled)
    suspend fun saveLastPlayed(songId: String?, positionMs: Long) = prefs.saveLastPlayed(songId, positionMs)

    private suspend fun syncUserCloudData(session: UserSession) {
        if (!SupabaseConfig.isConfigured || !session.isSignedIn) return
        val remoteSongs = supabaseAdapter.fetchSongs(session.accessToken)
        if (remoteSongs.isNotEmpty()) {
            dao.upsertSongs(remoteSongs.map { it.toEntity() })
        }
        val remoteFavs = dbService.fetchUserFavorites(session.userId, session.accessToken)
        remoteFavs.forEach { songId ->
            dao.addFavorite(FavoriteEntity(songId = songId))
        }
        val remotePlaylists = dbService.fetchUserPlaylists(session.userId, session.accessToken)
        remotePlaylists.forEach { pl ->
            dao.upsertPlaylist(
                PlaylistEntity(
                    id = pl.id,
                    name = pl.name,
                    description = pl.description,
                    coverUrl = pl.coverUrl,
                    isPublic = pl.isPublic,
                    isEditorial = false,
                    updatedAt = pl.updatedAt
                )
            )
            pl.songIds.forEachIndexed { idx, sid ->
                dao.addSongToPlaylist(PlaylistSongCrossRef(pl.id, sid, idx))
            }
        }
    }
}

private data class HomeFeedQuery(
    val query: String,
    val genre: String,
    val popular: Boolean,
    val newRelease: Boolean
)

private fun SongEntity.toDomain(isFavorite: Boolean): Song {
    val src = runCatching { MusicSourceType.valueOf(sourceType) }.getOrDefault(MusicSourceType.STREAMING)
    return Song(
        id = id,
        title = title,
        artistName = artistName,
        albumTitle = albumTitle,
        artistId = artistId,
        albumId = albumId,
        genre = genre,
        mood = mood,
        durationMs = durationMs,
        coverUrl = coverUrl,
        audioUrl = audioUrl,
        videoId = videoId,
        watchUrl = watchUrl,
        sourceType = src,
        accentHex = accentHex,
        releaseYear = releaseYear,
        isPopular = isPopular,
        isNewRelease = isNewRelease,
        isFavorite = isFavorite
    )
}

private fun Song.toEntity(): SongEntity {
    return SongEntity(
        id = id,
        title = title,
        artistName = artistName,
        albumTitle = albumTitle,
        artistId = artistId,
        albumId = albumId,
        genre = genre,
        mood = mood,
        durationMs = durationMs,
        coverUrl = coverUrl,
        audioUrl = audioUrl,
        videoId = videoId,
        watchUrl = watchUrl,
        sourceType = sourceType.name,
        accentHex = accentHex,
        releaseYear = releaseYear,
        isPopular = isPopular,
        isNewRelease = isNewRelease
    )
}
