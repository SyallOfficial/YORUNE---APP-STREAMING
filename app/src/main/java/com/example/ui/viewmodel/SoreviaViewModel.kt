package com.example.ui.viewmodel

import android.app.Application
import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.Uri
import android.util.Patterns
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.SoreviaDatabase
import com.example.data.local.UserPreferencesRepository
import com.example.data.model.Album
import com.example.data.model.AlbumDetail
import com.example.data.model.AppTab
import com.example.data.model.Artist
import com.example.data.model.ArtistDetail
import com.example.data.model.AuthUiState
import com.example.data.model.ExploreFilter
import com.example.data.model.LibraryFilter
import com.example.data.model.LyricsState
import com.example.data.model.MusicSourceType
import com.example.data.model.PlayerState
import com.example.data.model.Playlist
import com.example.data.model.RepeatMode
import com.example.data.model.Song
import com.example.data.model.SortOption
import com.example.data.model.StreamingQuality
import com.example.data.model.UserSession
import com.example.data.remote.AuthResult
import com.example.data.remote.SoreviaMusicApiService
import com.example.data.remote.SupabaseAuthService
import com.example.data.remote.SupabaseConfig
import com.example.data.remote.SupabaseDatabaseService
import com.example.data.repository.SoreviaRepository
import com.example.data.source.CatalogMetadataExtractor
import com.example.data.source.LocalMusicScanner
import com.example.data.source.SupabaseCatalogAdapter
import com.example.player.SoreviaPlayerController
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Calendar

private val DEFAULT_TRENDING_SEARCHES = listOf(
    "Trending 2026",
    "Lagu Indonesia Populer",
    "Top Hits 2026",
    "Chill Lofi",
    "Indie Indonesia",
    "Nostalgia 2000an"
)

data class ArtistDetailUiState(
    val isLoading: Boolean = false,
    val artist: Artist,
    val detail: ArtistDetail? = null,
    val errorMessage: String? = null
)

data class AlbumDetailUiState(
    val isLoading: Boolean = false,
    val album: Album,
    val detail: AlbumDetail? = null,
    val errorMessage: String? = null
)

data class SoreviaUiState(
    val isBootstrapping: Boolean = true,
    val isRefreshingCatalog: Boolean = false,
    val session: UserSession = UserSession(),
    val isOnline: Boolean = true,
    val isSupabaseConfigured: Boolean = SupabaseConfig.isConfigured,
    val currentTab: AppTab = AppTab.HOME,
    val greeting: String = "Selamat mendengarkan",
    val allSongs: List<Song> = emptyList(),
    val localSongs: List<Song> = emptyList(),
    val favoriteSongs: List<Song> = emptyList(),
    val recentlyPlayed: List<Song> = emptyList(),
    val continueListening: Song? = null,
    val madeForYou: List<Song> = emptyList(),
    val recommendedSongs: List<Song> = emptyList(),
    val newReleases: List<Song> = emptyList(),
    val playlists: List<Playlist> = emptyList(),
    val popularPlaylists: List<Playlist> = emptyList(),
    val userPlaylists: List<Playlist> = emptyList(),
    val artists: List<Artist> = emptyList(),
    val followedArtists: List<Artist> = emptyList(),
    val albums: List<Album> = emptyList(),
    val savedAlbums: List<Album> = emptyList(),
    val searchQuery: String = "",
    val remoteSearchQuery: String = "",
    val isSearchingRemote: Boolean = false,
    val searchError: String? = null,
    val searchSuggestions: List<String> = emptyList(),
    val remoteSearchSongs: List<Song> = emptyList(),
    val remoteSearchArtists: List<Artist> = emptyList(),
    val remoteSearchAlbums: List<Album> = emptyList(),
    val searchHistory: List<String> = emptyList(),
    val trendingSearches: List<String> = DEFAULT_TRENDING_SEARCHES,
    val selectedCategory: String = "Semua",
    val exploreFilter: ExploreFilter = ExploreFilter.ALL,
    val libraryFilter: LibraryFilter = LibraryFilter.ALL,
    val librarySort: SortOption = SortOption.RECENT,
    val favoritesSort: SortOption = SortOption.RECENT,
    val streamingQuality: StreamingQuality = StreamingQuality.HIGH,
    val autoPlayNext: Boolean = true,
    val highContrastGlass: Boolean = false,
    val compactLayout: Boolean = false,
    val playerState: PlayerState = PlayerState(),
    val lyricsState: LyricsState = LyricsState(),
    val artistDetailModal: ArtistDetailUiState? = null,
    val albumDetailModal: AlbumDetailUiState? = null,
    val authUiState: AuthUiState = AuthUiState(),
    val isPlayerExpanded: Boolean = false,
    val selectedPlaylist: Playlist? = null,
    val editingPlaylist: Playlist? = null,
    val songForPlaylistPicker: Song? = null,
    val showCreatePlaylistDialog: Boolean = false,
    val showEditProfileDialog: Boolean = false,
    val showQueueSheet: Boolean = false,
    val showAuthGate: Boolean = false,
    val toastMessage: String? = null
)

class SoreviaViewModel(application: Application) : AndroidViewModel(application) {

    private val database = SoreviaDatabase.getInstance(application)
    private val prefs = UserPreferencesRepository(application)
    private val authService = SupabaseAuthService()
    private val dbService = SupabaseDatabaseService()
    private val supabaseAdapter = SupabaseCatalogAdapter(dbService)
    private val localScanner = LocalMusicScanner(application)
    private val musicApiService = SoreviaMusicApiService()

    private val repository = SoreviaRepository(
        dao = database.soreviaDao(),
        prefs = prefs,
        authService = authService,
        dbService = dbService,
        supabaseAdapter = supabaseAdapter,
        localScanner = localScanner,
        musicApiService = musicApiService
    )

    private val _localUi = MutableStateFlow(LocalUiControls())
    private val _isOnline = MutableStateFlow(checkCurrentConnectivity(application))
    private var networkCallback: ConnectivityManager.NetworkCallback? = null
    private var suggestJob: Job? = null
    private var searchJob: Job? = null
    private var lyricsJob: Job? = null
    private var artistDetailJob: Job? = null
    private var albumDetailJob: Job? = null

    private val playerController = SoreviaPlayerController(
        context = application,
        isNetworkAvailable = { _isOnline.value },
        onTrackStarted = { song, pos ->
            viewModelScope.launch {
                repository.recordListeningHistory(song, pos)
                repository.saveLastPlayed(song.id, pos)
            }
            loadLyricsForSong(song)
        },
        resolveAudioStreamUrl = { song ->
            repository.resolveAudioStreamUrl(song)
        },
        onStreamFailure = { song ->
            repository.invalidateAudioStreamCache(song)
        }
    )

    private val userLibraryPrefsFlow: Flow<UserLibraryPrefs> = combine(
        repository.searchHistoryFlow,
        repository.savedAlbumsFlow,
        repository.followedArtistsFlow,
        repository.highContrastGlassFlow,
        repository.compactLayoutFlow
    ) { history, savedAlbums, followedArtists, highContrast, compact ->
        UserLibraryPrefs(history, savedAlbums, followedArtists, highContrast, compact)
    }

    private val playerAndConfigFlow: Flow<PlayerAndConfig> = combine(
        repository.streamingQualityFlow,
        repository.autoPlayNextFlow,
        playerController.playerState,
        _isOnline
    ) { quality, autoPlay, player, online ->
        PlayerAndConfig(quality, autoPlay, player, online)
    }

    private val catalogMetaFlow: Flow<Pair<List<Artist>, List<Album>>> = combine(
        repository.remoteArtistsFlow,
        repository.remoteAlbumsFlow
    ) { artists, albums -> artists to albums }

    val uiState: StateFlow<SoreviaUiState> = combine(
        repository.sessionFlow,
        repository.songsFlow,
        repository.playlistsFlow,
        repository.historyFlow,
        userLibraryPrefsFlow,
        playerAndConfigFlow,
        catalogMetaFlow,
        _localUi
    ) { values ->
        val session = values[0] as UserSession
        @Suppress("UNCHECKED_CAST")
        val allSongs = values[1] as List<Song>
        @Suppress("UNCHECKED_CAST")
        val playlists = values[2] as List<Playlist>
        @Suppress("UNCHECKED_CAST")
        val history = values[3] as List<com.example.data.model.ListeningHistoryEntry>
        val libPrefs = values[4] as UserLibraryPrefs
        val config = values[5] as PlayerAndConfig
        @Suppress("UNCHECKED_CAST")
        val remoteMeta = values[6] as Pair<List<Artist>, List<Album>>
        val local = values[7] as LocalUiControls

        val songMap = allSongs.associateBy { it.id }
        val favoriteIdSet = allSongs.asSequence().filter { it.isFavorite }.map { it.id }.toSet()

        val recentSongs = history.mapNotNull { songMap[it.songId] }
        val localSongs = allSongs.filter { it.sourceType == MusicSourceType.LOCAL }
        val favoriteSongs = sortSongs(allSongs.filter { it.isFavorite }, local.favoritesSort)
        val newReleases = allSongs.filter { it.isNewRelease }.ifEmpty { allSongs.take(8) }
        val recommended = allSongs.filter { it.isPopular || !it.isLocal }.ifEmpty { allSongs }
        val madeForYou = (recentSongs + recommended).distinctBy { it.id }.take(10)
        val popularPlaylists = playlists.filter { it.isEditorial }
        val userPlaylists = playlists.filter { !it.isEditorial }
        val artists = CatalogMetadataExtractor.mergeArtists(
            songs = allSongs,
            remoteArtists = remoteMeta.first,
            followedNames = libPrefs.followedArtists
        )
        val albums = CatalogMetadataExtractor.mergeAlbums(
            songs = allSongs,
            remoteAlbums = remoteMeta.second,
            remoteArtists = remoteMeta.first,
            savedTitles = libPrefs.savedAlbums
        )
        val followedArtists = artists.filter { it.isFollowed }
        val savedAlbums = albums.filter { it.isSaved }
        val dynamicTrending = computeTrendingSearches(allSongs)

        val livePlayerCurrent = config.playerState.currentSong?.let { cur ->
            cur.copy(isFavorite = favoriteIdSet.contains(cur.id))
        }
        val livePlayerQueue = config.playerState.queue.map { qSong ->
            qSong.copy(isFavorite = favoriteIdSet.contains(qSong.id))
        }
        val livePlayerState = config.playerState.copy(
            currentSong = livePlayerCurrent,
            queue = livePlayerQueue
        )

        val liveRemoteSearchSongs = local.remoteSearchSongs.map { s ->
            s.copy(isFavorite = favoriteIdSet.contains(s.id))
        }
        val liveRemoteSearchArtists = local.remoteSearchArtists.map { a ->
            a.copy(isFollowed = libPrefs.followedArtists.contains(a.name))
        }
        val liveRemoteSearchAlbums = local.remoteSearchAlbums.map { alb ->
            alb.copy(isSaved = libPrefs.savedAlbums.contains(alb.title))
        }

        val liveArtistModal = local.artistDetailModal?.let { modal ->
            modal.copy(
                artist = modal.artist.copy(isFollowed = libPrefs.followedArtists.contains(modal.artist.name)),
                detail = modal.detail?.copy(
                    artist = modal.detail.artist.copy(isFollowed = libPrefs.followedArtists.contains(modal.detail.artist.name)),
                    topSongs = modal.detail.topSongs.map { it.copy(isFavorite = favoriteIdSet.contains(it.id)) },
                    topAlbums = modal.detail.topAlbums.map { it.copy(isSaved = libPrefs.savedAlbums.contains(it.title)) }
                )
            )
        }
        val liveAlbumModal = local.albumDetailModal?.let { modal ->
            modal.copy(
                album = modal.album.copy(isSaved = libPrefs.savedAlbums.contains(modal.album.title)),
                detail = modal.detail?.copy(
                    album = modal.detail.album.copy(isSaved = libPrefs.savedAlbums.contains(modal.detail.album.title)),
                    songs = modal.detail.songs.map { it.copy(isFavorite = favoriteIdSet.contains(it.id)) }
                )
            )
        }

        val updatedSelectedPlaylist = local.selectedPlaylistId?.let { id ->
            playlists.firstOrNull { it.id == id }
        }

        SoreviaUiState(
            isBootstrapping = local.isBootstrapping,
            isRefreshingCatalog = local.isRefreshingCatalog,
            session = session,
            isOnline = config.isOnline,
            isSupabaseConfigured = SupabaseConfig.isConfigured,
            currentTab = local.currentTab,
            greeting = computeTimeGreeting(),
            allSongs = allSongs,
            localSongs = localSongs,
            favoriteSongs = favoriteSongs,
            recentlyPlayed = recentSongs,
            continueListening = recentSongs.firstOrNull() ?: allSongs.firstOrNull(),
            madeForYou = madeForYou,
            recommendedSongs = recommended,
            newReleases = newReleases,
            playlists = playlists,
            popularPlaylists = popularPlaylists,
            userPlaylists = userPlaylists,
            artists = artists,
            followedArtists = followedArtists,
            albums = albums,
            savedAlbums = savedAlbums,
            searchQuery = local.searchQuery,
            remoteSearchQuery = local.remoteSearchQuery,
            isSearchingRemote = local.isSearchingRemote,
            searchError = local.searchError,
            searchSuggestions = local.searchSuggestions,
            remoteSearchSongs = liveRemoteSearchSongs,
            remoteSearchArtists = liveRemoteSearchArtists,
            remoteSearchAlbums = liveRemoteSearchAlbums,
            searchHistory = libPrefs.searchHistory,
            trendingSearches = dynamicTrending,
            selectedCategory = local.selectedCategory,
            exploreFilter = local.exploreFilter,
            libraryFilter = local.libraryFilter,
            librarySort = local.librarySort,
            favoritesSort = local.favoritesSort,
            streamingQuality = config.quality,
            autoPlayNext = config.autoPlayNext,
            highContrastGlass = libPrefs.highContrastGlass,
            compactLayout = libPrefs.compactLayout,
            playerState = livePlayerState,
            lyricsState = local.lyricsState,
            artistDetailModal = liveArtistModal,
            albumDetailModal = liveAlbumModal,
            authUiState = local.authUiState,
            isPlayerExpanded = local.isPlayerExpanded,
            selectedPlaylist = updatedSelectedPlaylist,
            editingPlaylist = local.editingPlaylist,
            songForPlaylistPicker = local.songForPlaylistPicker,
            showCreatePlaylistDialog = local.showCreatePlaylistDialog,
            showEditProfileDialog = local.showEditProfileDialog,
            showQueueSheet = local.showQueueSheet,
            showAuthGate = local.showAuthGate,
            toastMessage = local.toastMessage
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SoreviaUiState()
    )

    init {
        registerNetworkMonitor(application)
        viewModelScope.launch {
            repository.initializeLocalState()
            val shuffle = repository.shuffleFlow.first()
            val repeat = repository.repeatModeFlow.first()
            val volume = repository.volumeFlow.first()
            playerController.setShuffleEnabled(shuffle)
            playerController.setRepeatMode(repeat)
            playerController.setVolume(volume)

            val (lastSongId, lastPosMs) = repository.lastPlayedFlow.first()
            if (!lastSongId.isNullOrBlank()) {
                val allSongs = repository.songsFlow.first()
                allSongs.firstOrNull { it.id == lastSongId }?.let { song ->
                    playerController.restoreLastTrack(song, lastPosMs)
                    loadLyricsForSong(song)
                }
            }
            _localUi.update { it.copy(isBootstrapping = false) }

            if (_isOnline.value) {
                _localUi.update { it.copy(isRefreshingCatalog = true) }
                repository.initializeCatalog()
                _localUi.update { it.copy(isRefreshingCatalog = false) }
            }
        }
    }

    fun refreshCatalog(silent: Boolean = false) {
        if (!_isOnline.value) {
            if (!silent) showToast("Tidak ada koneksi internet untuk memuat katalog.")
            return
        }
        viewModelScope.launch {
            _localUi.update { it.copy(isRefreshingCatalog = true) }
            val loaded = repository.refreshCatalog()
            _localUi.update { it.copy(isRefreshingCatalog = false) }
            if (!silent) {
                showToast(
                    if (loaded) "Katalog musik berhasil diperbarui."
                    else "Gagal memuat katalog dari API musik. Coba lagi sebentar."
                )
            }
        }
    }

    fun selectTab(tab: AppTab) {
        _localUi.update { it.copy(currentTab = tab, selectedPlaylistId = null) }
    }

    fun openExploreFromHome(initialQuery: String? = null) {
        _localUi.update { it.copy(currentTab = AppTab.EXPLORE, selectedPlaylistId = null) }
        if (!initialQuery.isNullOrBlank()) {
            setSearchQuery(initialQuery)
            submitSearchQuery(initialQuery)
        }
    }

    fun setSearchQuery(query: String) {
        _localUi.update { state ->
            if (query.trim().isEmpty()) {
                suggestJob?.cancel()
                searchJob?.cancel()
                state.copy(
                    searchQuery = query,
                    remoteSearchQuery = "",
                    isSearchingRemote = false,
                    searchError = null,
                    searchSuggestions = emptyList(),
                    remoteSearchSongs = emptyList(),
                    remoteSearchArtists = emptyList(),
                    remoteSearchAlbums = emptyList()
                )
            } else {
                state.copy(searchQuery = query)
            }
        }

        val cleaned = query.trim()
        if (cleaned.length < 2 || !_isOnline.value) {
            suggestJob?.cancel()
            _localUi.update { it.copy(searchSuggestions = emptyList()) }
            return
        }

        suggestJob?.cancel()
        suggestJob = viewModelScope.launch {
            delay(300L)
            repository.fetchSearchSuggestions(cleaned).onSuccess { items ->
                if (_localUi.value.searchQuery.trim() == cleaned) {
                    _localUi.update { it.copy(searchSuggestions = items) }
                }
            }
        }
    }

    fun submitSearchQuery(query: String = uiState.value.searchQuery) {
        val cleaned = query.trim()
        if (cleaned.length < 2) return
        suggestJob?.cancel()
        _localUi.update {
            it.copy(
                searchQuery = cleaned,
                remoteSearchQuery = cleaned,
                searchSuggestions = emptyList(),
                searchError = null
            )
        }
        viewModelScope.launch { repository.addSearchHistory(cleaned) }

        if (!_isOnline.value) {
            _localUi.update {
                it.copy(
                    isSearchingRemote = false,
                    searchError = "Mode offline aktif. Menampilkan hasil dari koleksi tersimpan."
                )
            }
            return
        }

        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            _localUi.update { it.copy(isSearchingRemote = true, searchError = null) }
            val result = repository.searchMusic(cleaned, type = "all")
            if (_localUi.value.remoteSearchQuery != cleaned) return@launch
            result.onSuccess { res ->
                _localUi.update {
                    it.copy(
                        isSearchingRemote = false,
                        searchError = null,
                        remoteSearchSongs = res.songs,
                        remoteSearchArtists = res.artists,
                        remoteSearchAlbums = res.albums
                    )
                }
            }.onFailure { err ->
                _localUi.update {
                    it.copy(
                        isSearchingRemote = false,
                        searchError = err.message ?: "Gagal menghubungi layanan musik."
                    )
                }
            }
        }
    }

    fun dismissSuggestions() {
        _localUi.update { it.copy(searchSuggestions = emptyList()) }
    }

    fun openArtistDetail(artist: Artist) {
        val stateSnapshot = uiState.value
        val localArtistSongs = stateSnapshot.allSongs.filter {
            it.artistName.equals(artist.name, ignoreCase = true) ||
                (!it.artistId.isNullOrBlank() && it.artistId == artist.id)
        }
        val localArtistAlbums = stateSnapshot.albums.filter {
            it.artistName.equals(artist.name, ignoreCase = true) ||
                it.artistId == artist.id
        }
        val fallbackDetail = ArtistDetail(
            artist = artist,
            topSongs = localArtistSongs,
            topAlbums = localArtistAlbums
        )

        val hasRemoteArtistId = artist.id.isNotBlank() &&
            !artist.id.startsWith("art_") &&
            _isOnline.value

        artistDetailJob?.cancel()
        _localUi.update {
            it.copy(
                artistDetailModal = ArtistDetailUiState(
                    isLoading = hasRemoteArtistId,
                    artist = artist,
                    detail = if (hasRemoteArtistId) null else fallbackDetail
                )
            )
        }

        if (!hasRemoteArtistId) return

        artistDetailJob = viewModelScope.launch {
            repository.fetchArtistDetail(
                artistId = artist.id,
                fallbackName = artist.name,
                fallbackCoverUrl = artist.imageUrl
            ).onSuccess { detail ->
                _localUi.update { cur ->
                    if (cur.artistDetailModal?.artist?.id != artist.id) return@update cur
                    val resolvedSongs = detail.topSongs.ifEmpty { localArtistSongs }
                    val resolvedAlbums = detail.topAlbums.ifEmpty { localArtistAlbums }
                    cur.copy(
                        artistDetailModal = ArtistDetailUiState(
                            isLoading = false,
                            artist = detail.artist,
                            detail = detail.copy(
                                topSongs = resolvedSongs,
                                topAlbums = resolvedAlbums
                            )
                        )
                    )
                }
            }.onFailure { err ->
                _localUi.update { cur ->
                    if (cur.artistDetailModal?.artist?.id != artist.id) return@update cur
                    cur.copy(
                        artistDetailModal = ArtistDetailUiState(
                            isLoading = false,
                            artist = artist,
                            detail = if (localArtistSongs.isNotEmpty() || localArtistAlbums.isNotEmpty()) fallbackDetail else null,
                            errorMessage = if (localArtistSongs.isEmpty()) {
                                err.message ?: "Gagal memuat detail artis."
                            } else null
                        )
                    )
                }
            }
        }
    }

    fun closeArtistDetail() {
        artistDetailJob?.cancel()
        _localUi.update { it.copy(artistDetailModal = null) }
    }

    fun openAlbumDetail(album: Album) {
        val stateSnapshot = uiState.value
        val localAlbumSongs = stateSnapshot.allSongs.filter {
            (!it.albumId.isNullOrBlank() && it.albumId == album.id) ||
                it.albumTitle.equals(album.title, ignoreCase = true)
        }
        val fallbackDetail = AlbumDetail(
            album = album,
            description = "${album.artistName} • ${album.releaseYear}",
            songs = localAlbumSongs
        )

        val hasRemoteAlbumId = album.id.isNotBlank() &&
            !album.id.startsWith("alb_") &&
            _isOnline.value

        albumDetailJob?.cancel()
        _localUi.update {
            it.copy(
                albumDetailModal = AlbumDetailUiState(
                    isLoading = hasRemoteAlbumId,
                    album = album,
                    detail = if (hasRemoteAlbumId) null else fallbackDetail
                )
            )
        }

        if (!hasRemoteAlbumId) return

        albumDetailJob = viewModelScope.launch {
            repository.fetchAlbumDetail(
                albumId = album.id,
                fallbackTitle = album.title,
                fallbackArtist = album.artistName,
                fallbackCoverUrl = album.coverUrl
            ).onSuccess { detail ->
                _localUi.update { cur ->
                    if (cur.albumDetailModal?.album?.id != album.id) return@update cur
                    val resolvedSongs = detail.songs.ifEmpty { localAlbumSongs }
                    cur.copy(
                        albumDetailModal = AlbumDetailUiState(
                            isLoading = false,
                            album = detail.album,
                            detail = detail.copy(songs = resolvedSongs)
                        )
                    )
                }
            }.onFailure { err ->
                _localUi.update { cur ->
                    if (cur.albumDetailModal?.album?.id != album.id) return@update cur
                    cur.copy(
                        albumDetailModal = AlbumDetailUiState(
                            isLoading = false,
                            album = album,
                            detail = if (localAlbumSongs.isNotEmpty()) fallbackDetail else null,
                            errorMessage = if (localAlbumSongs.isEmpty()) {
                                err.message ?: "Gagal memuat daftar lagu album."
                            } else null
                        )
                    )
                }
            }
        }
    }

    fun closeAlbumDetail() {
        albumDetailJob?.cancel()
        _localUi.update { it.copy(albumDetailModal = null) }
    }

    fun retryLyrics() {
        val current = playerController.playerState.value.currentSong ?: return
        loadLyricsForSong(current, forceRefresh = true)
    }

    private fun loadLyricsForSong(song: Song, forceRefresh: Boolean = false) {
        val vid = song.resolvedVideoId
        if (vid.isNullOrBlank() || song.isLocal) {
            lyricsJob?.cancel()
            _localUi.update {
                it.copy(
                    lyricsState = LyricsState(
                        videoId = song.id,
                        isLoading = false,
                        type = "none",
                        lines = emptyList(),
                        errorMessage = null,
                        isOfflineError = false
                    )
                )
            }
            return
        }

        val currentLyrics = _localUi.value.lyricsState
        if (!forceRefresh &&
            currentLyrics.videoId == vid &&
            !currentLyrics.isLoading &&
            currentLyrics.errorMessage == null &&
            currentLyrics.lines.isNotEmpty()
        ) {
            return
        }

        lyricsJob?.cancel()

        if (!_isOnline.value) {
            _localUi.update {
                it.copy(
                    lyricsState = LyricsState(
                        videoId = vid,
                        isLoading = false,
                        type = "error",
                        lines = emptyList(),
                        errorMessage = "Koneksi internet terputus. Tidak dapat memuat lirik.",
                        isOfflineError = true
                    )
                )
            }
            return
        }

        lyricsJob = viewModelScope.launch {
            _localUi.update {
                it.copy(
                    lyricsState = LyricsState(
                        videoId = vid,
                        isLoading = true,
                        type = "none",
                        lines = emptyList(),
                        errorMessage = null,
                        isOfflineError = false
                    )
                )
            }
            repository.fetchLyrics(song)
                .onSuccess { lyrics ->
                    if (playerController.playerState.value.currentSong?.id == song.id) {
                        _localUi.update {
                            it.copy(
                                lyricsState = lyrics.copy(
                                    videoId = vid,
                                    isLoading = false,
                                    errorMessage = null,
                                    isOfflineError = false
                                )
                            )
                        }
                    }
                }
                .onFailure { err ->
                    if (playerController.playerState.value.currentSong?.id == song.id) {
                        val offlineNow = !_isOnline.value
                        _localUi.update {
                            it.copy(
                                lyricsState = LyricsState(
                                    videoId = vid,
                                    isLoading = false,
                                    type = "error",
                                    lines = emptyList(),
                                    errorMessage = if (offlineNow) {
                                        "Koneksi internet terputus. Tidak dapat memuat lirik."
                                    } else {
                                        err.message ?: "Gagal memuat lirik dari server musik."
                                    },
                                    isOfflineError = offlineNow
                                )
                            )
                        }
                    }
                }
        }
    }

    fun removeSearchHistoryItem(query: String) {
        viewModelScope.launch { repository.removeSearchHistory(query) }
    }

    fun clearSearchHistory() {
        viewModelScope.launch {
            repository.clearSearchHistory()
            showToast("Riwayat pencarian dibersihkan.")
        }
    }

    fun setSelectedCategory(category: String) {
        _localUi.update { it.copy(selectedCategory = category) }
    }

    fun setExploreFilter(filter: ExploreFilter) {
        _localUi.update { it.copy(exploreFilter = filter) }
    }

    fun setLibraryFilter(filter: LibraryFilter) {
        _localUi.update { it.copy(libraryFilter = filter) }
    }

    fun setLibrarySort(sort: SortOption) {
        _localUi.update { it.copy(librarySort = sort) }
    }

    fun setFavoritesSort(sort: SortOption) {
        _localUi.update { it.copy(favoritesSort = sort) }
    }

    fun openPlaylist(playlist: Playlist?) {
        _localUi.update { it.copy(selectedPlaylistId = playlist?.id) }
    }

    fun setEditingPlaylist(playlist: Playlist?) {
        _localUi.update { it.copy(editingPlaylist = playlist) }
    }

    fun setPlayerExpanded(expanded: Boolean) {
        _localUi.update { it.copy(isPlayerExpanded = expanded) }
    }

    fun setShowQueueSheet(show: Boolean) {
        _localUi.update { it.copy(showQueueSheet = show) }
    }

    fun setShowCreatePlaylistDialog(show: Boolean) {
        _localUi.update { it.copy(showCreatePlaylistDialog = show) }
    }

    fun setShowEditProfileDialog(show: Boolean) {
        _localUi.update { it.copy(showEditProfileDialog = show) }
    }

    fun setSongForPlaylistPicker(song: Song?) {
        _localUi.update { it.copy(songForPlaylistPicker = song) }
    }

    fun setShowAuthGate(show: Boolean) {
        _localUi.update { it.copy(showAuthGate = show, authUiState = AuthUiState()) }
    }

    fun clearToast() {
        _localUi.update { it.copy(toastMessage = null) }
    }

    fun clearPlayerError() {
        playerController.clearError()
    }

    fun playSong(song: Song, contextQueue: List<Song> = uiState.value.allSongs) {
        val queue = if (contextQueue.any { it.id == song.id }) contextQueue else listOf(song)
        val index = queue.indexOfFirst { it.id == song.id }.coerceAtLeast(0)
        viewModelScope.launch { repository.cacheSongs(queue.take(30)) }
        playerController.playQueue(queue, index)
    }

    fun playShuffled(songs: List<Song>) {
        if (songs.isEmpty()) {
            showToast("Belum ada lagu untuk diputar.")
            return
        }
        val shuffled = songs.shuffled()
        playerController.setShuffleEnabled(true)
        viewModelScope.launch { repository.setShuffle(true) }
        playerController.playQueue(shuffled, 0)
        showToast("Memutar ${shuffled.size} lagu secara acak.")
    }

    fun playPlaylist(playlist: Playlist, startIndex: Int = 0) {
        val map = uiState.value.allSongs.associateBy { it.id }
        val songs = playlist.songIds.mapNotNull { map[it] }
        if (songs.isEmpty()) {
            showToast("Playlist ini belum memiliki lagu.")
            return
        }
        playerController.playQueue(songs, startIndex)
    }

    fun togglePlayPause() {
        val state = playerController.playerState.value
        if (state.isPlaying && state.currentSong != null) {
            viewModelScope.launch {
                repository.saveLastPlayed(state.currentSong.id, state.positionMs)
            }
        }
        playerController.togglePlayPause()
    }

    fun stopPlayback() {
        lyricsJob?.cancel()
        playerController.stopPlayback()
        viewModelScope.launch { repository.saveLastPlayed(null, 0L) }
        _localUi.update {
            it.copy(
                isPlayerExpanded = false,
                showQueueSheet = false,
                lyricsState = LyricsState()
            )
        }
    }

    fun persistPlaybackProgress() {
        val state = playerController.playerState.value
        val song = state.currentSong ?: return
        viewModelScope.launch {
            repository.saveLastPlayed(song.id, state.positionMs)
        }
    }

    fun skipNext() = playerController.skipNext()
    fun skipPrevious() = playerController.skipPrevious()
    fun seekTo(positionMs: Long) {
        playerController.seekTo(positionMs)
        val song = playerController.playerState.value.currentSong ?: return
        viewModelScope.launch { repository.saveLastPlayed(song.id, positionMs) }
    }

    fun jumpToQueueIndex(index: Int) = playerController.jumpToQueueIndex(index)

    fun playNext(song: Song) {
        viewModelScope.launch { repository.cacheSongs(listOf(song)) }
        if (playerController.playNext(song)) {
            showToast("Diputar berikutnya: ${song.title}")
        }
    }

    fun addToQueue(song: Song) {
        viewModelScope.launch { repository.cacheSongs(listOf(song)) }
        val added = playerController.addToQueue(song)
        showToast(if (added) "Ditambahkan ke antrean: ${song.title}" else "\"${song.title}\" sudah ada di antrean.")
    }

    fun removeFromQueue(index: Int) {
        playerController.removeFromQueue(index)
        showToast("Lagu dihapus dari antrean.")
    }

    fun moveQueueItem(fromIndex: Int, toIndex: Int) {
        playerController.moveQueueItem(fromIndex, toIndex)
    }

    fun clearUpcomingQueue() {
        playerController.clearUpcomingQueue()
        showToast("Antrean berikutnya dibersihkan.")
    }

    fun toggleShuffle() {
        val next = !playerController.playerState.value.shuffleEnabled
        playerController.setShuffleEnabled(next)
        viewModelScope.launch { repository.setShuffle(next) }
    }

    fun cycleRepeatMode() {
        val next = when (playerController.playerState.value.repeatMode) {
            RepeatMode.OFF -> RepeatMode.ALL
            RepeatMode.ALL -> RepeatMode.ONE
            RepeatMode.ONE -> RepeatMode.OFF
        }
        playerController.setRepeatMode(next)
        viewModelScope.launch { repository.setRepeatMode(next) }
    }

    fun setVolume(volume: Float) {
        playerController.setVolume(volume)
        viewModelScope.launch { repository.setVolume(volume) }
    }

    fun toggleMute() {
        playerController.toggleMute()
    }

    fun toggleFavorite(songId: String) {
        val state = uiState.value
        val candidate = state.allSongs.firstOrNull { it.id == songId }
            ?: state.remoteSearchSongs.firstOrNull { it.id == songId }
            ?: state.artistDetailModal?.detail?.topSongs?.firstOrNull { it.id == songId }
            ?: state.albumDetailModal?.detail?.songs?.firstOrNull { it.id == songId }
            ?: state.playerState.queue.firstOrNull { it.id == songId }
            ?: state.playerState.currentSong?.takeIf { it.id == songId }
        viewModelScope.launch {
            val isFav = repository.toggleFavorite(songId, candidate)
            showToast(if (isFav) "Ditambahkan ke Favorit" else "Dihapus dari Favorit")
        }
    }

    fun toggleSavedAlbum(albumTitle: String) {
        viewModelScope.launch {
            val saved = repository.toggleSavedAlbum(albumTitle)
            showToast(if (saved) "Album \"$albumTitle\" disimpan ke Koleksi." else "Album dihapus dari Koleksi.")
        }
    }

    fun toggleFollowedArtist(artistName: String) {
        viewModelScope.launch {
            val followed = repository.toggleFollowedArtist(artistName)
            showToast(if (followed) "Mengikuti $artistName" else "Berhenti mengikuti $artistName")
        }
    }

    fun createPlaylist(name: String, description: String) {
        if (name.isBlank()) {
            showToast("Nama playlist tidak boleh kosong.")
            return
        }
        viewModelScope.launch {
            repository.createPlaylist(name, description)
            _localUi.update { it.copy(showCreatePlaylistDialog = false) }
            showToast("Playlist \"$name\" dibuat.")
        }
    }

    fun renamePlaylist(playlist: Playlist, newName: String, newDescription: String) {
        if (newName.isBlank()) {
            showToast("Nama playlist tidak boleh kosong.")
            return
        }
        viewModelScope.launch {
            repository.renamePlaylist(playlist, newName, newDescription)
            _localUi.update { it.copy(editingPlaylist = null) }
            showToast("Playlist diperbarui menjadi \"$newName\".")
        }
    }

    fun deletePlaylist(playlistId: String) {
        viewModelScope.launch {
            repository.deletePlaylist(playlistId)
            if (_localUi.value.selectedPlaylistId == playlistId) {
                _localUi.update { it.copy(selectedPlaylistId = null) }
            }
            showToast("Playlist dihapus.")
        }
    }

    fun addSongToPlaylist(playlistId: String, song: Song) {
        viewModelScope.launch {
            repository.addSongToPlaylist(playlistId, song)
            _localUi.update { it.copy(songForPlaylistPicker = null) }
            showToast("\"${song.title}\" ditambahkan ke playlist.")
        }
    }

    fun removeSongFromPlaylist(playlistId: String, songId: String) {
        viewModelScope.launch {
            repository.removeSongFromPlaylist(playlistId, songId)
            showToast("Lagu dihapus dari playlist.")
        }
    }

    fun importLocalAudioUris(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val imported = repository.importLocalAudioFiles(uris)
            if (imported.isNotEmpty()) {
                showToast("${imported.size} berkas musik lokal berhasil ditambahkan.")
            } else {
                showToast("Tidak ada berkas audio valid yang dapat dibaca.")
            }
        }
    }

    fun updateProfileName(newName: String) {
        if (newName.trim().length < 2) {
            showToast("Nama pengguna minimal 2 karakter.")
            return
        }
        viewModelScope.launch {
            repository.updateProfileName(newName)
            _localUi.update { it.copy(showEditProfileDialog = false) }
            showToast("Nama profil diperbarui.")
        }
    }

    fun setStreamingQuality(quality: StreamingQuality) {
        viewModelScope.launch {
            repository.setStreamingQuality(quality)
            showToast("Kualitas audio diatur ke ${quality.label}.")
        }
    }

    fun setAutoPlayNext(enabled: Boolean) {
        viewModelScope.launch { repository.setAutoPlayNext(enabled) }
    }

    fun setHighContrastGlass(enabled: Boolean) {
        viewModelScope.launch {
            repository.setHighContrastGlass(enabled)
            showToast(if (enabled) "Kontras Liquid Glass ditingkatkan." else "Mode Liquid Glass standar aktif.")
        }
    }

    fun setCompactLayout(enabled: Boolean) {
        viewModelScope.launch { repository.setCompactLayout(enabled) }
    }

    fun signInWithEmail(email: String, password: String) {
        if (!Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches()) {
            updateAuthError("Format email tidak valid.")
            return
        }
        if (password.length < 6) {
            updateAuthError("Kata sandi minimal 6 karakter.")
            return
        }
        viewModelScope.launch {
            _localUi.update { it.copy(authUiState = AuthUiState(isLoading = true)) }
            when (val result = repository.signInWithEmail(email, password)) {
                is AuthResult.Success -> {
                    _localUi.update {
                        it.copy(
                            authUiState = AuthUiState(isLoading = false),
                            showAuthGate = false
                        )
                    }
                    showToast("Selamat datang kembali, ${result.session.fullName}.")
                }
                is AuthResult.PendingEmailVerification -> {
                    _localUi.update {
                        it.copy(authUiState = AuthUiState(isLoading = false, infoMessage = result.message))
                    }
                }
                is AuthResult.Failure -> {
                    _localUi.update {
                        it.copy(authUiState = AuthUiState(isLoading = false, errorMessage = result.message))
                    }
                }
            }
        }
    }

    fun signUpWithEmail(fullName: String, email: String, password: String) {
        if (fullName.trim().length < 2) {
            updateAuthError("Masukkan nama lengkap minimal 2 karakter.")
            return
        }
        if (!Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches()) {
            updateAuthError("Format email tidak valid.")
            return
        }
        if (password.length < 6) {
            updateAuthError("Kata sandi minimal 6 karakter.")
            return
        }
        viewModelScope.launch {
            _localUi.update { it.copy(authUiState = AuthUiState(isLoading = true)) }
            when (val result = repository.signUpWithEmail(fullName, email, password)) {
                is AuthResult.Success -> {
                    _localUi.update {
                        it.copy(
                            authUiState = AuthUiState(isLoading = false),
                            showAuthGate = false
                        )
                    }
                    showToast("Akun berhasil dibuat. Selamat datang di SOREVIA!")
                }
                is AuthResult.PendingEmailVerification -> {
                    _localUi.update {
                        it.copy(authUiState = AuthUiState(isLoading = false, infoMessage = result.message))
                    }
                }
                is AuthResult.Failure -> {
                    _localUi.update {
                        it.copy(authUiState = AuthUiState(isLoading = false, errorMessage = result.message))
                    }
                }
            }
        }
    }

    fun launchGoogleOAuth(onLaunchBrowser: (Uri) -> Unit) {
        viewModelScope.launch {
            if (!SupabaseConfig.isConfigured) {
                updateAuthError(
                    "Google OAuth memerlukan SUPABASE_URL dan SUPABASE_ANON_KEY di panel Secrets. Anda tetap bisa memakai Mode Lokal."
                )
                return@launch
            }
            val url = repository.prepareGoogleOAuthUri()
            if (url == null) {
                updateAuthError("Gagal menyiapkan URL login Google.")
            } else {
                onLaunchBrowser(url)
            }
        }
    }

    fun handleDeepLink(uri: Uri?) {
        if (uri == null) return
        if (uri.scheme == "sorevia" && uri.host == "auth") {
            viewModelScope.launch {
                _localUi.update { it.copy(authUiState = AuthUiState(isLoading = true)) }
                when (val result = repository.handleOAuthCallback(uri)) {
                    is AuthResult.Success -> {
                        _localUi.update {
                            it.copy(
                                authUiState = AuthUiState(isLoading = false),
                                showAuthGate = false
                            )
                        }
                        showToast("Masuk dengan Google berhasil.")
                    }
                    is AuthResult.PendingEmailVerification -> {
                        _localUi.update {
                            it.copy(authUiState = AuthUiState(isLoading = false, infoMessage = result.message))
                        }
                    }
                    is AuthResult.Failure -> {
                        _localUi.update {
                            it.copy(authUiState = AuthUiState(isLoading = false, errorMessage = result.message))
                        }
                    }
                }
            }
        }
    }

    fun enterLocalMode() {
        viewModelScope.launch {
            repository.enterLocalMode()
            _localUi.update { it.copy(showAuthGate = false, authUiState = AuthUiState()) }
            showToast("Mode Lokal aktif. Katalog API & audio perangkat siap diputar.")
        }
    }

    fun signOut() {
        viewModelScope.launch {
            repository.signOut()
            _localUi.update { it.copy(currentTab = AppTab.HOME, showAuthGate = true) }
            showToast("Anda telah keluar dari akun.")
        }
    }

    fun sortSongs(songs: List<Song>, sort: SortOption): List<Song> = when (sort) {
        SortOption.RECENT -> songs
        SortOption.TITLE_AZ -> songs.sortedBy { it.title.lowercase() }
        SortOption.ARTIST_AZ -> songs.sortedBy { it.artistName.lowercase() }
        SortOption.DURATION -> songs.sortedByDescending { it.durationMs }
    }

    private fun computeTrendingSearches(songs: List<Song>): List<String> {
        if (songs.isEmpty()) return DEFAULT_TRENDING_SEARCHES
        val dynamic = (
            DEFAULT_TRENDING_SEARCHES.take(3) +
                songs.map { it.artistName } +
                songs.take(3).map { it.genre }
            )
            .map { it.trim() }
            .filter { it.length >= 2 }
            .distinct()
            .take(6)
        return dynamic.ifEmpty { DEFAULT_TRENDING_SEARCHES }
    }

    private fun updateAuthError(message: String) {
        _localUi.update { it.copy(authUiState = AuthUiState(isLoading = false, errorMessage = message)) }
    }

    private fun showToast(message: String) {
        _localUi.update { it.copy(toastMessage = message) }
    }

    private fun computeTimeGreeting(): String {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        return when (hour) {
            in 4..10 -> "Selamat pagi"
            in 11..14 -> "Selamat siang"
            in 15..18 -> "Selamat sore"
            else -> "Selamat malam"
        }
    }

    private fun checkCurrentConnectivity(context: Context): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return true
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    private fun registerNetworkMonitor(context: Context) {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
        val cb = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                val wasOffline = !_isOnline.value
                _isOnline.value = true
                if (wasOffline && uiState.value.allSongs.none { !it.isLocal }) {
                    refreshCatalog(silent = true)
                }
                val activeSong = playerController.playerState.value.currentSong
                if (wasOffline && activeSong != null && _localUi.value.lyricsState.isOfflineError) {
                    loadLyricsForSong(activeSong, forceRefresh = true)
                }
            }

            override fun onLost(network: Network) {
                _isOnline.value = checkCurrentConnectivity(context)
            }
        }
        networkCallback = cb
        runCatching { cm.registerDefaultNetworkCallback(cb) }
    }

    override fun onCleared() {
        val cm = getApplication<Application>().getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        networkCallback?.let { runCatching { cm?.unregisterNetworkCallback(it) } }
        suggestJob?.cancel()
        searchJob?.cancel()
        lyricsJob?.cancel()
        artistDetailJob?.cancel()
        albumDetailJob?.cancel()
        playerController.release()
        super.onCleared()
    }
}

private data class UserLibraryPrefs(
    val searchHistory: List<String>,
    val savedAlbums: Set<String>,
    val followedArtists: Set<String>,
    val highContrastGlass: Boolean,
    val compactLayout: Boolean
)

private data class PlayerAndConfig(
    val quality: StreamingQuality,
    val autoPlayNext: Boolean,
    val playerState: PlayerState,
    val isOnline: Boolean
)

private data class LocalUiControls(
    val isBootstrapping: Boolean = true,
    val isRefreshingCatalog: Boolean = false,
    val currentTab: AppTab = AppTab.HOME,
    val searchQuery: String = "",
    val remoteSearchQuery: String = "",
    val isSearchingRemote: Boolean = false,
    val searchError: String? = null,
    val searchSuggestions: List<String> = emptyList(),
    val remoteSearchSongs: List<Song> = emptyList(),
    val remoteSearchArtists: List<Artist> = emptyList(),
    val remoteSearchAlbums: List<Album> = emptyList(),
    val selectedCategory: String = "Semua",
    val exploreFilter: ExploreFilter = ExploreFilter.ALL,
    val libraryFilter: LibraryFilter = LibraryFilter.ALL,
    val librarySort: SortOption = SortOption.RECENT,
    val favoritesSort: SortOption = SortOption.RECENT,
    val selectedPlaylistId: String? = null,
    val editingPlaylist: Playlist? = null,
    val songForPlaylistPicker: Song? = null,
    val showCreatePlaylistDialog: Boolean = false,
    val showEditProfileDialog: Boolean = false,
    val showQueueSheet: Boolean = false,
    val isPlayerExpanded: Boolean = false,
    val lyricsState: LyricsState = LyricsState(),
    val artistDetailModal: ArtistDetailUiState? = null,
    val albumDetailModal: AlbumDetailUiState? = null,
    val showAuthGate: Boolean = false,
    val authUiState: AuthUiState = AuthUiState(),
    val toastMessage: String? = null
)
