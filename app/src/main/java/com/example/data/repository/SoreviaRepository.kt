package com.example.data.repository

import android.net.Uri
import com.example.data.domain.TopTracksCalculator
import com.example.data.local.DownloadedSongEntity
import com.example.data.local.FavoriteEntity
import com.example.data.local.ListeningHistoryEntity
import com.example.data.local.PlaylistEntity
import com.example.data.local.PlaylistSongCrossRef
import com.example.data.local.SongEntity
import com.example.data.local.SoreviaDao
import com.example.data.local.TrackPlayStatEntity
import com.example.data.local.UploadedSongEntity
import com.example.data.local.UserPreferencesRepository
import com.example.data.domain.SearchHistorySanitizer
import com.example.data.domain.StreakCalculator
import com.example.data.model.Album
import com.example.data.model.AlbumDetail
import com.example.data.model.Artist
import com.example.data.model.ArtistDetail
import com.example.data.model.BmkgRegion
import com.example.data.model.DownloadProgressState
import com.example.data.model.DownloadStatus
import com.example.data.model.DownloadedTrackInfo
import com.example.data.model.ListeningHistoryEntry
import com.example.data.model.LyricsState
import com.example.data.model.MusicSourceType
import com.example.data.model.Playlist
import com.example.data.model.RepeatMode
import com.example.data.model.Song
import com.example.data.model.StreamingQuality
import com.example.data.model.TopTrackEntry
import com.example.data.model.UploadedTrackEntry
import com.example.data.model.UserSession
import com.example.data.model.WeatherForecastInfo
import com.example.data.remote.AuthResult
import com.example.data.remote.BmkgWeatherService
import com.example.data.remote.MusicSearchResult
import com.example.data.remote.SoreviaMusicApiService
import com.example.data.remote.SupabaseAuthService
import com.example.data.remote.SupabaseConfig
import com.example.data.remote.SupabaseDatabaseService
import com.example.data.source.LocalMusicScanner
import com.example.data.source.SoreviaDownloadManager
import com.example.data.source.SoreviaUploadManager
import com.example.data.source.SupabaseCatalogAdapter
import com.example.data.source.UploadImportResult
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
import java.io.File
import java.util.UUID

class SoreviaRepository(
    private val dao: SoreviaDao,
    private val prefs: UserPreferencesRepository,
    private val authService: SupabaseAuthService,
    private val dbService: SupabaseDatabaseService,
    private val supabaseAdapter: SupabaseCatalogAdapter,
    private val localScanner: LocalMusicScanner,
    private val downloadManager: SoreviaDownloadManager? = null,
    private val uploadManager: SoreviaUploadManager? = null,
    private val musicApiService: SoreviaMusicApiService = SoreviaMusicApiService(),
    private val bmkgWeatherService: BmkgWeatherService = BmkgWeatherService()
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
    val bmkgPreferenceFlow: Flow<UserPreferencesRepository.StoredBmkgPreference> = prefs.bmkgPreferenceFlow
    val streakSnapshotFlow: Flow<UserPreferencesRepository.StoredStreakSnapshot> = prefs.streakSnapshotFlow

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

    val downloadProgressFlow: StateFlow<Map<String, DownloadProgressState>> =
        downloadManager?.progressMap ?: MutableStateFlow<Map<String, DownloadProgressState>>(emptyMap()).asStateFlow()

    val downloadedTracksFlow: Flow<List<DownloadedTrackInfo>> = combine(
        dao.observeDownloadedSongs(),
        songsFlow
    ) { entities, allSongs ->
        val songMap = allSongs.associateBy { it.id }
        entities.mapNotNull { entity ->
            val baseSong = songMap[entity.songId] ?: return@mapNotNull null
            val verifiedFile = downloadManager?.hasVerifiedOfflineFile(entity.localFilePath)
                ?: File(entity.localFilePath).let { it.exists() && it.length() > 1024L }
            if (!verifiedFile) return@mapNotNull null
            val resolvedCover = entity.localCoverPath?.takeIf { File(it).exists() }
                ?.let { Uri.fromFile(File(it)).toString() }
                ?: baseSong.coverUrl
            DownloadedTrackInfo(
                song = baseSong.copy(coverUrl = resolvedCover),
                localFilePath = entity.localFilePath,
                localCoverPath = entity.localCoverPath,
                fileSizeBytes = entity.fileSizeBytes,
                downloadedAt = entity.downloadedAt,
                status = runCatching { DownloadStatus.valueOf(entity.status) }.getOrDefault(DownloadStatus.COMPLETED)
            )
        }
    }

    val uploadedTracksFlow: Flow<List<UploadedTrackEntry>> = combine(
        dao.observeUploadedSongs(),
        songsFlow
    ) { uploadedEntities, allSongs ->
        val songMap = allSongs.associateBy { it.id }
        uploadedEntities.mapNotNull { entity ->
            val song = songMap[entity.songId] ?: return@mapNotNull null
            UploadedTrackEntry(
                song = song,
                localFilePath = entity.localFilePath,
                fileSizeBytes = entity.fileSizeBytes,
                mimeType = entity.mimeType,
                importedAt = entity.importedAt
            )
        }
    }

    val deviceLocalSongsFlow: Flow<List<Song>> = combine(
        songsFlow,
        dao.observeUploadedSongs()
    ) { allSongs, uploadedEntities ->
        val uploadedIds = uploadedEntities.asSequence().map { it.songId }.toSet()
        allSongs.filter { song ->
            song.sourceType == MusicSourceType.LOCAL && !uploadedIds.contains(song.id)
        }
    }

    val top50TracksFlow: Flow<List<TopTrackEntry>> = combine(
        dao.observeTopTrackStats(),
        songsFlow
    ) { stats, allSongs ->
        val songMap = allSongs.associateBy { it.id }
        TopTracksCalculator.computeTop50(stats = stats, songMap = songMap)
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

    suspend fun importDeviceAudioFolder(treeUri: Uri): List<Song> {
        val imported = localScanner.importAudioFolderTree(treeUri)
        if (imported.isNotEmpty()) {
            dao.upsertSongs(imported.map { it.toEntity() })
        }
        return imported
    }

    suspend fun scanDeviceMediaStoreAudio(): List<Song> {
        val scanned = localScanner.scanAccessibleMediaStoreAudio()
        if (scanned.isNotEmpty()) {
            dao.upsertSongs(scanned.map { it.toEntity() })
        }
        return scanned
    }

    suspend fun importUploadedAudioFiles(uris: List<Uri>): UploadImportResult {
        val mgr = uploadManager ?: return UploadImportResult(emptyList(), uris.size, listOf("Upload manager tidak tersedia."))
        val result = mgr.importUploadedAudioUris(uris)
        if (result.imported.isNotEmpty()) {
            dao.upsertSongs(result.imported.map { it.first.toEntity() })
            result.imported.forEach { (_, entity) ->
                dao.upsertUploadedSong(entity)
            }
        }
        return result
    }

    suspend fun updateUploadedTrackMetadata(
        songId: String,
        title: String,
        artistName: String,
        albumTitle: String
    ) {
        dao.updateSongMetadata(
            songId = songId,
            title = title.trim(),
            artistName = artistName.trim().ifBlank { "Unggahan Pribadi" },
            albumTitle = albumTitle.trim().ifBlank { "Koleksi Diunggah" }
        )
    }

    suspend fun deleteUploadedTrack(songId: String) {
        val existing = dao.getUploadedSong(songId)
        dao.deleteUploadedSong(songId)
        dao.deleteSong(songId)
        uploadManager?.deleteUploadedFiles(songId, existing?.localFilePath)
    }

    suspend fun downloadSongOffline(song: Song): Result<DownloadedTrackInfo> {
        val mgr = downloadManager ?: return Result.failure(IllegalStateException("Pengelola unduhan tidak tersedia."))
        dao.upsertSong(song.toEntity())
        val existing = dao.getDownloadedSong(song.id)
        if (existing != null && mgr.hasVerifiedOfflineFile(existing.localFilePath)) {
            return Result.success(
                DownloadedTrackInfo(
                    song = song,
                    localFilePath = existing.localFilePath,
                    localCoverPath = existing.localCoverPath,
                    fileSizeBytes = existing.fileSizeBytes,
                    downloadedAt = existing.downloadedAt,
                    status = DownloadStatus.COMPLETED
                )
            )
        }
        val res = mgr.downloadSong(song) { target -> resolveAudioStreamUrl(target) }
        return res.map { entity ->
            dao.upsertDownloadedSong(entity)
            DownloadedTrackInfo(
                song = song,
                localFilePath = entity.localFilePath,
                localCoverPath = entity.localCoverPath,
                fileSizeBytes = entity.fileSizeBytes,
                downloadedAt = entity.downloadedAt,
                status = DownloadStatus.COMPLETED
            )
        }
    }

    suspend fun deleteDownloadedSong(songId: String) {
        val existing = dao.getDownloadedSong(songId)
        dao.deleteDownloadedSong(songId)
        downloadManager?.deleteDownloadedFiles(existing?.localFilePath, existing?.localCoverPath)
        downloadManager?.clearProgress(songId)
    }

    suspend fun resolveOfflineAudioPathIfAvailable(songId: String): String? {
        val existing = dao.getDownloadedSong(songId) ?: return null
        return downloadManager?.resolvePlayableOfflineUri(existing.localFilePath)
            ?: File(existing.localFilePath).takeIf { it.exists() && it.length() > 1024L }
                ?.let { Uri.fromFile(it).toString() }
    }

    suspend fun savePlaylistCoverImage(playlistId: String, imageUri: Uri): String? {
        return uploadManager?.savePlaylistCoverImage(playlistId, imageUri)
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

    suspend fun createPlaylist(
        name: String,
        description: String,
        coverUrl: String? = null,
        isPublic: Boolean = false
    ): Playlist {
        val id = UUID.randomUUID().toString()
        val cleanedCover = coverUrl?.trim()?.takeIf { it.isNotBlank() }
        val playlist = Playlist(
            id = id,
            name = name.trim(),
            description = description.trim(),
            coverUrl = cleanedCover,
            isPublic = isPublic,
            isEditorial = false
        )
        dao.upsertPlaylist(
            PlaylistEntity(
                id = playlist.id,
                name = playlist.name,
                description = playlist.description,
                coverUrl = playlist.coverUrl,
                isPublic = playlist.isPublic,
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

    suspend fun updatePlaylist(
        playlist: Playlist,
        newName: String,
        newDescription: String,
        newCoverUrl: String? = playlist.coverUrl,
        newIsPublic: Boolean = playlist.isPublic
    ) {
        val cleanedCover = newCoverUrl?.trim()?.takeIf { it.isNotBlank() }
        val updated = playlist.copy(
            name = newName.trim(),
            description = newDescription.trim(),
            coverUrl = cleanedCover,
            isPublic = newIsPublic,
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

    suspend fun renamePlaylist(playlist: Playlist, newName: String, newDescription: String) {
        updatePlaylist(playlist, newName, newDescription, playlist.coverUrl, playlist.isPublic)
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
        addSongsToPlaylist(playlistId, listOf(song))
    }

    suspend fun addSongsToPlaylist(playlistId: String, songs: List<Song>): Int {
        if (songs.isEmpty()) return 0
        dao.upsertSongs(songs.map { it.toEntity() })
        val existingIds = dao.getPlaylistSongIds(playlistId).toMutableSet()
        var nextPos = existingIds.size
        var addedCount = 0
        val session = prefs.userSessionFlow.first()
        val addedPairs = mutableListOf<Pair<String, Int>>()

        songs.forEach { song ->
            if (existingIds.add(song.id)) {
                dao.addSongToPlaylist(
                    PlaylistSongCrossRef(
                        playlistId = playlistId,
                        songId = song.id,
                        position = nextPos
                    )
                )
                addedPairs.add(song.id to nextPos)
                nextPos++
                addedCount++
            }
        }
        if (addedPairs.isNotEmpty() && session.isSignedIn) {
            repoScope.launch {
                addedPairs.forEach { (sid, pos) ->
                    dbService.addSongToPlaylistRemote(playlistId, sid, pos, session.accessToken)
                }
            }
        }
        return addedCount
    }

    suspend fun reorderPlaylistTrack(playlistId: String, fromIndex: Int, toIndex: Int) {
        val currentIds = dao.getPlaylistSongIds(playlistId).toMutableList()
        if (fromIndex !in currentIds.indices || toIndex !in currentIds.indices || fromIndex == toIndex) return
        val moved = currentIds.removeAt(fromIndex)
        currentIds.add(toIndex, moved)
        currentIds.forEachIndexed { idx, sid ->
            dao.updatePlaylistSongPosition(playlistId, sid, idx)
        }
        val session = prefs.userSessionFlow.first()
        if (session.isSignedIn) {
            repoScope.launch {
                dbService.reorderPlaylistSongsRemote(playlistId, currentIds, session.accessToken)
            }
        }
    }

    suspend fun removeSongFromPlaylist(playlistId: String, songId: String) {
        dao.removeSongFromPlaylist(playlistId, songId)
        val remainingIds = dao.getPlaylistSongIds(playlistId)
        remainingIds.forEachIndexed { idx, sid ->
            dao.updatePlaylistSongPosition(playlistId, sid, idx)
        }
        val session = prefs.userSessionFlow.first()
        if (session.isSignedIn) {
            repoScope.launch {
                dbService.removeSongFromPlaylistRemote(playlistId, songId, session.accessToken)
                if (remainingIds.isNotEmpty()) {
                    dbService.reorderPlaylistSongsRemote(playlistId, remainingIds, session.accessToken)
                }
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

    suspend fun recordQualifiedTrackPlay(song: Song) {
        dao.upsertSong(song.toEntity())
        val existing = dao.getTrackPlayStat(song.id)
        val nextCount = (existing?.playCount ?: 0) + 1
        val now = System.currentTimeMillis()
        dao.upsertTrackPlayStat(
            TrackPlayStatEntity(
                songId = song.id,
                playCount = nextCount,
                lastPlayedAt = now
            )
        )
        val session = prefs.userSessionFlow.first()
        if (session.isSignedIn && SupabaseConfig.isConfigured) {
            repoScope.launch {
                dbService.upsertTrackPlayStatRemote(
                    userId = session.userId,
                    song = song,
                    playCount = nextCount,
                    accessToken = session.accessToken
                )
            }
        }
    }

    suspend fun addSearchHistory(query: String) {
        val cleaned = SearchHistorySanitizer.sanitize(query) ?: return
        prefs.addSearchHistory(cleaned)
        val session = prefs.userSessionFlow.first()
        if (session.isSignedIn && SupabaseConfig.isConfigured) {
            repoScope.launch {
                dbService.upsertSearchHistoryRemote(
                    userId = session.userId,
                    query = cleaned,
                    accessToken = session.accessToken
                )
            }
        }
    }

    suspend fun removeSearchHistory(query: String) {
        prefs.removeSearchHistory(query)
        val session = prefs.userSessionFlow.first()
        if (session.isSignedIn && SupabaseConfig.isConfigured) {
            repoScope.launch {
                dbService.deleteSearchHistoryItemRemote(
                    userId = session.userId,
                    query = query,
                    accessToken = session.accessToken
                )
            }
        }
    }

    suspend fun clearSearchHistory() {
        prefs.clearSearchHistory()
        val session = prefs.userSessionFlow.first()
        if (session.isSignedIn && SupabaseConfig.isConfigured) {
            repoScope.launch {
                dbService.clearSearchHistoryRemote(
                    userId = session.userId,
                    accessToken = session.accessToken
                )
            }
        }
    }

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

    suspend fun saveBmkgCityPreference(region: BmkgRegion, useGps: Boolean) {
        prefs.saveBmkgCityPreference(region.adm4, region.cityName, useGps)
    }

    suspend fun setBmkgUseGps(useGps: Boolean) = prefs.setBmkgUseGps(useGps)

    suspend fun fetchBmkgWeatherForecast(
        region: BmkgRegion,
        usedDeviceLocation: Boolean,
        forceRefresh: Boolean = false
    ): Result<WeatherForecastInfo> {
        return bmkgWeatherService.fetchForecast(
            region = region,
            usedDeviceLocation = usedDeviceLocation,
            forceRefresh = forceRefresh
        )
    }

    suspend fun fetchDiscoverySongs(
        queries: List<String>,
        defaultGenre: String,
        markPopular: Boolean = false,
        markNewRelease: Boolean = false
    ): Result<List<Song>> {
        if (queries.isEmpty()) return Result.success(emptyList())
        val collected = LinkedHashMap<String, Song>()
        var lastError: Throwable? = null
        var anySuccess = false

        for (q in queries) {
            val res = musicApiService.search(
                query = q,
                type = "songs",
                markPopular = markPopular,
                markNewRelease = markNewRelease,
                defaultGenre = defaultGenre
            )
            res.onSuccess { parsed ->
                anySuccess = true
                parsed.songs.forEach { song ->
                    if (!collected.containsKey(song.id)) {
                        collected[song.id] = song
                    }
                }
            }.onFailure { err ->
                lastError = err
            }
        }

        val list = collected.values.toList()
        if (list.isNotEmpty()) {
            dao.upsertSongs(list.map { it.toEntity() })
            return Result.success(list)
        }
        return if (anySuccess) {
            Result.success(emptyList())
        } else {
            Result.failure(lastError ?: IllegalStateException("Gagal memuat data musik $defaultGenre"))
        }
    }

    suspend fun fetchCategorySongsPage(
        categoryName: String,
        queries: List<String>,
        existingSongIds: Set<String> = emptySet(),
        startQueryIndex: Int = 0,
        targetNewCount: Int = 30,
        maxQueriesPerCall: Int = 4
    ): SoreviaMusicApiService.PaginatedCategoryResult {
        val result = musicApiService.fetchCategorySongsPage(
            categoryName = categoryName,
            queries = queries,
            existingSongIds = existingSongIds,
            startQueryIndex = startQueryIndex,
            targetNewCount = targetNewCount,
            maxQueriesPerCall = maxQueriesPerCall
        )
        if (result.songs.isNotEmpty()) {
            dao.upsertSongs(result.songs.map { it.toEntity() })
        }
        return result
    }

    data class StreakSyncOutcome(
        val currentStreak: Int,
        val longestStreak: Int,
        val lastLoginDate: String?,
        val activityDates: Set<String>,
        val loggedInToday: Boolean,
        val isCloudSynced: Boolean,
        val errorMessage: String? = null
    )

    suspend fun syncDailyLoginStreak(
        session: UserSession,
        todayIso: String = StreakCalculator.todayIso()
    ): StreakSyncOutcome {
        val ownerKey = when {
            session.isSignedIn -> session.userId
            session.isLocalMode -> "local_mode"
            else -> ""
        }
        if (ownerKey.isBlank()) {
            return StreakSyncOutcome(
                currentStreak = 0,
                longestStreak = 0,
                lastLoginDate = null,
                activityDates = emptySet(),
                loggedInToday = false,
                isCloudSynced = false
            )
        }

        if (session.isSignedIn && SupabaseConfig.isConfigured) {
            val remoteRes = dbService.recordDailyLoginStreakRemote(
                accessToken = session.accessToken,
                localDateIso = todayIso
            )
            if (remoteRes.isSuccess) {
                val remote = remoteRes.getOrThrow()
                val snapshot = UserPreferencesRepository.StoredStreakSnapshot(
                    ownerKey = ownerKey,
                    currentStreak = remote.currentStreak,
                    longestStreak = remote.longestStreak,
                    lastLoginDate = remote.lastLoginDate ?: todayIso,
                    activityDates = (remote.recentActivityDates + (remote.lastLoginDate ?: todayIso))
                        .filter { it.isNotBlank() }
                        .toSet()
                )
                prefs.saveStreakSnapshot(snapshot)
                return StreakSyncOutcome(
                    currentStreak = snapshot.currentStreak,
                    longestStreak = snapshot.longestStreak,
                    lastLoginDate = snapshot.lastLoginDate,
                    activityDates = snapshot.activityDates,
                    loggedInToday = true,
                    isCloudSynced = true
                )
            } else {
                val prev = prefs.streakSnapshotFlow.first()
                val localCalc = StreakCalculator.recordDailyLogin(prev, ownerKey, todayIso)
                prefs.saveStreakSnapshot(
                    UserPreferencesRepository.StoredStreakSnapshot(
                        ownerKey = ownerKey,
                        currentStreak = localCalc.currentStreak,
                        longestStreak = localCalc.longestStreak,
                        lastLoginDate = localCalc.lastLoginDate,
                        activityDates = localCalc.activityDates
                    )
                )
                return StreakSyncOutcome(
                    currentStreak = localCalc.currentStreak,
                    longestStreak = localCalc.longestStreak,
                    lastLoginDate = localCalc.lastLoginDate,
                    activityDates = localCalc.activityDates,
                    loggedInToday = true,
                    isCloudSynced = false,
                    errorMessage = remoteRes.exceptionOrNull()?.message
                )
            }
        }

        val prev = prefs.streakSnapshotFlow.first()
        val localCalc = StreakCalculator.recordDailyLogin(prev, ownerKey, todayIso)
        prefs.saveStreakSnapshot(
            UserPreferencesRepository.StoredStreakSnapshot(
                ownerKey = ownerKey,
                currentStreak = localCalc.currentStreak,
                longestStreak = localCalc.longestStreak,
                lastLoginDate = localCalc.lastLoginDate,
                activityDates = localCalc.activityDates
            )
        )
        return StreakSyncOutcome(
            currentStreak = localCalc.currentStreak,
            longestStreak = localCalc.longestStreak,
            lastLoginDate = localCalc.lastLoginDate,
            activityDates = localCalc.activityDates,
            loggedInToday = true,
            isCloudSynced = false
        )
    }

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

        val remoteSearchRes = dbService.fetchSearchHistoryRemote(session.userId, session.accessToken)
        remoteSearchRes.onSuccess { remoteHistory ->
            val localHistory = prefs.searchHistoryFlow.first()
            val merged = SearchHistorySanitizer.mergeOrderedHistory(
                primary = remoteHistory,
                secondary = localHistory,
                maxItems = UserPreferencesRepository.MAX_SEARCH_HISTORY_ITEMS
            )
            prefs.replaceSearchHistory(merged)
        }

        val remoteTopStats = dbService.fetchUserTrackStatsRemote(session.userId, session.accessToken)
        if (remoteTopStats.isNotEmpty()) {
            val existingById = dao.getAllTrackPlayStats().associateBy { it.songId }
            val songsToCache = remoteTopStats.map { it.song }.filter { it.title.isNotBlank() }
            if (songsToCache.isNotEmpty()) {
                dao.upsertSongs(songsToCache.map { it.toEntity() })
            }
            val mergedStats = remoteTopStats.map { remote ->
                val localCount = existingById[remote.song.id]?.playCount ?: 0
                val localLast = existingById[remote.song.id]?.lastPlayedAt ?: 0L
                TrackPlayStatEntity(
                    songId = remote.song.id,
                    playCount = maxOf(remote.playCount, localCount),
                    lastPlayedAt = maxOf(remote.lastPlayedAtMs, localLast)
                )
            }
            dao.upsertTrackPlayStats(mergedStats)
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
