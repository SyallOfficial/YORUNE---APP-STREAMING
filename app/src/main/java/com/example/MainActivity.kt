package com.example

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.AppTab
import com.example.data.model.CollectionType
import com.example.data.model.PlaylistSortOption
import com.example.data.model.Song
import com.example.ui.components.AddSongToRoomModal
import com.example.ui.components.AddToPlaylistModal
import com.example.ui.components.AlbumDetailModal
import com.example.ui.components.ArtistDetailModal
import com.example.ui.components.BmkgCityPickerModal
import com.example.ui.components.BottomNavigation
import com.example.ui.components.CreatePlaylistModal
import com.example.ui.components.CreateRoomModal
import com.example.ui.components.DeletePlaylistConfirmModal
import com.example.ui.components.DiscoveryDetailModal
import com.example.ui.components.EditPlaylistModal
import com.example.ui.components.EditProfileModal
import com.example.ui.components.EditUploadedTrackModal
import com.example.ui.components.ExpandedPlayer
import com.example.ui.components.JoinRoomModal
import com.example.ui.components.LoadingState
import com.example.ui.components.MiniPlayer
import com.example.ui.components.PlaylistAddSongsModal
import com.example.ui.components.PlaylistDetailScreen
import com.example.ui.components.QueueBottomSheet
import com.example.ui.components.RoomCreatedModal
import com.example.ui.components.SoreviaNavRail
import com.example.ui.components.ToastNotification
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CollectionDetailScreen
import com.example.ui.screens.ExploreScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.ListenTogetherScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.theme.LiquidGlassAmbientBackdrop
import com.example.ui.theme.SoreviaBlack
import com.example.ui.theme.SoreviaTheme
import com.example.ui.viewmodel.SoreviaUiState
import com.example.ui.viewmodel.SoreviaViewModel
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {

    private val viewModel: SoreviaViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(SoreviaBlack.toArgb()),
            navigationBarStyle = SystemBarStyle.dark(SoreviaBlack.toArgb())
        )
        viewModel.handleDeepLink(intent?.data)

        setContent {
            SoreviaTheme {
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()
                SoreviaRootApp(
                    uiState = uiState,
                    viewModel = viewModel,
                    onOpenExternalBrowser = { uri ->
                        runCatching {
                            startActivity(Intent(Intent.ACTION_VIEW, uri))
                        }
                    }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        viewModel.handleDeepLink(intent.data)
    }

    override fun onStop() {
        super.onStop()
        viewModel.persistPlaybackProgress()
    }
}

@Composable
private fun SoreviaRootApp(
    uiState: SoreviaUiState,
    viewModel: SoreviaViewModel,
    onOpenExternalBrowser: (Uri) -> Unit
) {
    val context = LocalContext.current
    val hc = uiState.highContrastGlass

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.onLocationPermissionResult(granted)
    }

    val requestCoarseLocationForWeather: () -> Unit = {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            viewModel.onLocationPermissionResult(true)
        } else {
            locationPermissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
        }
    }

    val localAudioPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        viewModel.importLocalAudioUris(uris)
    }

    val deviceFolderPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { treeUri ->
        viewModel.importDeviceAudioFolder(treeUri)
    }

    val uploadAudioPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        viewModel.importUploadedAudioUris(uris)
    }

    val ensureNotificationPermissionThenPlay: (Song, List<Song>) -> Unit = { song, queue ->
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        viewModel.playSong(song, queue)
    }

    LaunchedEffect(uiState.toastMessage) {
        if (!uiState.toastMessage.isNullOrBlank()) {
            delay(2600L)
            viewModel.clearToast()
        }
    }

    val activeNotice = uiState.playerState.errorMessage ?: uiState.playerState.playbackNotice
    LaunchedEffect(activeNotice) {
        if (!activeNotice.isNullOrBlank()) {
            delay(3200L)
            viewModel.clearPlayerError()
        }
    }

    if (uiState.isBootstrapping) {
        Box(modifier = Modifier.fillMaxSize()) {
            LiquidGlassAmbientBackdrop()
            LoadingState(
                label = "Menyiapkan ruang musik...",
                modifier = Modifier.align(Alignment.Center)
            )
        }
        return
    }

    if (!uiState.session.hasActiveAccess || uiState.showAuthGate) {
        Box(modifier = Modifier.fillMaxSize()) {
            AuthScreen(
                authUiState = uiState.authUiState,
                isSupabaseConfigured = uiState.isSupabaseConfigured,
                canDismiss = uiState.session.hasActiveAccess,
                onDismiss = { viewModel.setShowAuthGate(false) },
                onSignIn = { email, pass -> viewModel.signInWithEmail(email, pass) },
                onSignUp = { name, email, pass -> viewModel.signUpWithEmail(name, email, pass) },
                onGoogleSignIn = { viewModel.launchGoogleOAuth(onOpenExternalBrowser) },
                onContinueLocalMode = { viewModel.enterLocalMode() }
            )
            ToastNotification(
                message = uiState.toastMessage,
                highContrast = hc,
                modifier = Modifier.align(Alignment.TopCenter)
            )
        }
        return
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWideScreen = maxWidth >= 600.dp

        LiquidGlassAmbientBackdrop()

        Row(modifier = Modifier.fillMaxSize()) {
            if (isWideScreen) {
                SoreviaNavRail(
                    currentTab = uiState.currentTab,
                    onSelectTab = { viewModel.selectTab(it) }
                )
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxSize(),
                contentAlignment = Alignment.TopCenter
            ) {
                Box(
                    modifier = Modifier
                        .widthIn(max = 860.dp)
                        .fillMaxSize()
                ) {
                    val openPlaylist = uiState.selectedPlaylist
                    val openCollection = uiState.activeCollectionDetail
                    val downloadedIds = uiState.downloadedTracks.map { it.song.id }.toSet()
                    if (openPlaylist != null) {
                        val songMap = uiState.allSongs.associateBy { it.id }
                        val rawPlSongs = openPlaylist.songIds.mapNotNull { songMap[it] }
                        val sortedPlSongs = when (uiState.playlistDetailSort) {
                            PlaylistSortOption.CUSTOM -> rawPlSongs
                            PlaylistSortOption.TITLE_AZ -> rawPlSongs.sortedBy { it.title.lowercase() }
                            PlaylistSortOption.ARTIST_AZ -> rawPlSongs.sortedBy { it.artistName.lowercase() }
                            PlaylistSortOption.DURATION -> rawPlSongs.sortedByDescending { it.durationMs }
                        }
                        PlaylistDetailScreen(
                            playlist = openPlaylist,
                            songs = sortedPlSongs,
                            sortOption = uiState.playlistDetailSort,
                            currentSongId = uiState.playerState.currentSong?.id,
                            isPlaying = uiState.playerState.isPlaying,
                            downloadedSongIds = downloadedIds,
                            downloadProgressMap = uiState.downloadProgressMap,
                            highContrast = hc,
                            onBack = { viewModel.openPlaylist(null) },
                            onPlayAll = {
                                if (sortedPlSongs.isNotEmpty()) {
                                    ensureNotificationPermissionThenPlay(sortedPlSongs.first(), sortedPlSongs)
                                }
                            },
                            onShuffleAll = { viewModel.playShuffled(sortedPlSongs) },
                            onPlaySong = { idx ->
                                sortedPlSongs.getOrNull(idx)?.let { track ->
                                    ensureNotificationPermissionThenPlay(track, sortedPlSongs)
                                }
                            },
                            onSelectSort = { viewModel.setPlaylistDetailSort(it) },
                            onAddSongsClick = { viewModel.openPlaylistAddSongsModal(openPlaylist) },
                            onMoveTrack = { from, to -> viewModel.movePlaylistTrack(openPlaylist.id, from, to) },
                            onToggleFavorite = { viewModel.toggleFavorite(it) },
                            onAddToPlaylist = { viewModel.setSongForPlaylistPicker(it) },
                            onAddToQueue = { viewModel.addToQueue(it) },
                            onPlayNext = { viewModel.playNext(it) },
                            onDownloadSong = { viewModel.downloadSongOffline(it) },
                            onDeleteDownload = { viewModel.deleteDownloadedSong(it) },
                            onRemoveFromPlaylist = { songId ->
                                viewModel.removeSongFromPlaylist(openPlaylist.id, songId)
                            },
                            onEditPlaylist = { viewModel.setEditingPlaylist(openPlaylist) },
                            onDeletePlaylist = { viewModel.requestDeletePlaylist(openPlaylist) }
                        )
                    } else if (openCollection != null) {
                        CollectionDetailScreen(
                            collectionType = openCollection,
                            uiState = uiState,
                            sortSongs = { list, sort -> viewModel.sortSongs(list, sort) },
                            onBack = { viewModel.openCollectionDetail(null) },
                            onSelectSort = { viewModel.setCollectionSort(it) },
                            onPlaySong = ensureNotificationPermissionThenPlay,
                            onShufflePlay = { viewModel.playShuffled(it) },
                            onToggleFavorite = { viewModel.toggleFavorite(it) },
                            onAddToPlaylist = { viewModel.setSongForPlaylistPicker(it) },
                            onAddToQueue = { viewModel.addToQueue(it) },
                            onPlayNext = { viewModel.playNext(it) },
                            onDownloadSong = { viewModel.downloadSongOffline(it) },
                            onDeleteDownload = { viewModel.deleteDownloadedSong(it) },
                            onPickDeviceAudioFiles = {
                                localAudioPickerLauncher.launch(arrayOf("audio/*"))
                            },
                            onPickDeviceAudioFolder = {
                                deviceFolderPickerLauncher.launch(null)
                            },
                            onScanDeviceMediaStore = { viewModel.scanDeviceMediaStoreAudio() },
                            onUploadAudioFiles = {
                                uploadAudioPickerLauncher.launch(arrayOf("audio/*"))
                            },
                            onEditUploadedTrack = { viewModel.setEditingUploadedTrack(it) },
                            onDeleteUploadedTrack = { viewModel.deleteUploadedTrack(it) }
                        )
                    } else {
                        AnimatedContent(
                            targetState = uiState.currentTab,
                            transitionSpec = { fadeIn() togetherWith fadeOut() },
                            label = "tab_transition"
                        ) { tab ->
                            when (tab) {
                                AppTab.HOME -> HomeScreen(
                                    uiState = uiState,
                                    onOpenExplore = { viewModel.openExploreFromHome() },
                                    onOpenExploreWithQuery = { q -> viewModel.openExploreFromHome(q) },
                                    onOpenArtist = { viewModel.openArtistDetail(it) },
                                    onOpenAlbum = { viewModel.openAlbumDetail(it) },
                                    onRefreshCatalog = { viewModel.refreshCatalog() },
                                    onImportLocalMusic = {
                                        localAudioPickerLauncher.launch(arrayOf("audio/*"))
                                    },
                                    onPlaySong = ensureNotificationPermissionThenPlay,
                                    onOpenPlaylist = { viewModel.openPlaylist(it) },
                                    onPlayPlaylist = { viewModel.playPlaylist(it, 0) },
                                    onCreatePlaylist = { viewModel.setShowCreatePlaylistDialog(true) },
                                    onToggleSaveAlbum = { viewModel.toggleSavedAlbum(it) },
                                    onToggleFollowArtist = { viewModel.toggleFollowedArtist(it) },
                                    onToggleFavorite = { viewModel.toggleFavorite(it) },
                                    onAddToPlaylist = { viewModel.setSongForPlaylistPicker(it) },
                                    onAddToQueue = { viewModel.addToQueue(it) },
                                    onPlayNext = { viewModel.playNext(it) },
                                    onRequestWeatherLocation = requestCoarseLocationForWeather,
                                    onOpenBmkgCityPicker = { viewModel.setShowBmkgCityPicker(true) },
                                    onRetryHomeSection = { key -> viewModel.retryHomeSection(key) },
                                    onRefreshStreakSync = { viewModel.syncDailyStreakNow() },
                                    onOpenMixDetail = { mix -> viewModel.openMixDetail(mix) },
                                    onOpenMoodDetail = { mood -> viewModel.openMoodDetail(mood) },
                                    onOpenGenreDetail = { genre -> viewModel.openGenreDetail(genre) },
                                    onOpenVideoExternal = { url -> onOpenExternalBrowser(Uri.parse(url)) },
                                    onDownloadSong = { viewModel.downloadSongOffline(it) },
                                    onDeleteDownload = { viewModel.deleteDownloadedSong(it) }
                                )

                                AppTab.EXPLORE -> ExploreScreen(
                                    uiState = uiState,
                                    onSearchQueryChange = { viewModel.setSearchQuery(it) },
                                    onSubmitSearch = { viewModel.submitSearchQuery(it) },
                                    onDismissSuggestions = { viewModel.dismissSuggestions() },
                                    onRemoveHistoryItem = { viewModel.removeSearchHistoryItem(it) },
                                    onClearHistory = { viewModel.clearSearchHistory() },
                                    onSelectCategory = { viewModel.setSelectedCategory(it) },
                                    onSelectFilter = { viewModel.setExploreFilter(it) },
                                    onRefreshCatalog = { viewModel.refreshCatalog() },
                                    onRetrySection = { key -> viewModel.retryHomeSection(key) },
                                    onOpenArtist = { viewModel.openArtistDetail(it) },
                                    onOpenAlbum = { viewModel.openAlbumDetail(it) },
                                    onOpenMoodDetail = { mood -> viewModel.openMoodDetail(mood) },
                                    onOpenGenreDetail = { genre -> viewModel.openGenreDetail(genre) },
                                    onPlaySong = ensureNotificationPermissionThenPlay,
                                    onToggleSaveAlbum = { viewModel.toggleSavedAlbum(it) },
                                    onToggleFollowArtist = { viewModel.toggleFollowedArtist(it) },
                                    onToggleFavorite = { viewModel.toggleFavorite(it) },
                                    onAddToPlaylist = { viewModel.setSongForPlaylistPicker(it) },
                                    onAddToQueue = { viewModel.addToQueue(it) },
                                    onPlayNext = { viewModel.playNext(it) },
                                    onDownloadSong = { viewModel.downloadSongOffline(it) },
                                    onDeleteDownload = { viewModel.deleteDownloadedSong(it) }
                                )

                                AppTab.LIBRARY -> LibraryScreen(
                                    uiState = uiState,
                                    onSelectSort = { viewModel.setLibrarySort(it) },
                                    onCreatePlaylist = { viewModel.setShowCreatePlaylistDialog(true) },
                                    onEditPlaylist = { viewModel.setEditingPlaylist(it) },
                                    onOpenPlaylist = { viewModel.openPlaylist(it) },
                                    onOpenCollection = { viewModel.openCollectionDetail(it) },
                                    onOpenAlbum = { viewModel.openAlbumDetail(it) },
                                    onOpenArtist = { viewModel.openArtistDetail(it) },
                                    onPlaySong = ensureNotificationPermissionThenPlay,
                                    onShufflePlay = { viewModel.playShuffled(it) },
                                    onToggleSaveAlbum = { viewModel.toggleSavedAlbum(it) },
                                    onToggleFollowArtist = { viewModel.toggleFollowedArtist(it) },
                                    onToggleFavorite = { viewModel.toggleFavorite(it) },
                                    onAddToPlaylist = { viewModel.setSongForPlaylistPicker(it) },
                                    onAddToQueue = { viewModel.addToQueue(it) },
                                    onPlayNext = { viewModel.playNext(it) },
                                    onDownloadSong = { viewModel.downloadSongOffline(it) },
                                    onDeleteDownload = { viewModel.deleteDownloadedSong(it) },
                                    sortSongs = { list, sort -> viewModel.sortSongs(list, sort) }
                                )

                                AppTab.LISTEN_TOGETHER -> ListenTogetherScreen(
                                    uiState = uiState,
                                    onOpenAuthGate = { viewModel.setShowAuthGate(true) },
                                    onOpenCreateRoom = { viewModel.openCreateRoomModal() },
                                    onOpenJoinRoom = { viewModel.openJoinRoomModal() },
                                    onSelectRoomTabSection = { viewModel.selectRoomTabSection(it) },
                                    onCopyRoomCode = { code ->
                                        viewModel.notifyToast("Kode room $code disalin.")
                                    },
                                    onLeaveOrCloseRoom = { viewModel.leaveOrCloseListeningRoom() },
                                    onHostCloseRoom = { viewModel.hostCloseListeningRoom() },
                                    onExitAfterRoomEnded = { viewModel.exitAfterRoomEnded() },
                                    onPlayPause = { viewModel.togglePlayPause() },
                                    onNext = { viewModel.skipNext() },
                                    onPrevious = { viewModel.skipPrevious() },
                                    onSeek = { viewModel.seekTo(it) },
                                    onListenerSeekBlocked = {
                                        viewModel.notifyToast("Hanya Host yang dapat mengontrol pemutaran room.")
                                    },
                                    onOpenAddSongModal = { viewModel.openAddSongToRoomModal() },
                                    onHostPlayTrack = { track ->
                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                            ContextCompat.checkSelfPermission(
                                                context,
                                                Manifest.permission.POST_NOTIFICATIONS
                                            ) != PackageManager.PERMISSION_GRANTED
                                        ) {
                                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                        }
                                        viewModel.hostPlayRoomTrack(track)
                                    },
                                    onHostMoveQueueItem = { from, to -> viewModel.hostMoveRoomQueueItem(from, to) },
                                    onHostRemoveQueueItem = { itemId -> viewModel.hostRemoveRoomQueueItem(itemId) },
                                    onHostKickMember = { userId -> viewModel.hostKickRoomMember(userId) },
                                    onSendChatMessage = { msg, onAccepted ->
                                        viewModel.sendRoomChatMessage(msg, onAccepted)
                                    },
                                    onLoadOlderChatMessages = { viewModel.loadOlderRoomChatMessages() },
                                    onRetryChatMessages = { viewModel.retryLoadRoomMessages() },
                                    onClearChatError = { viewModel.clearRoomChatError() },
                                    onRetryLyrics = { viewModel.retryLyrics() }
                                )

                                AppTab.PROFILE -> ProfileScreen(
                                    uiState = uiState,
                                    onEditProfileName = { viewModel.setShowEditProfileDialog(true) },
                                    onSelectQuality = { viewModel.setStreamingQuality(it) },
                                    onToggleAutoPlayNext = { viewModel.setAutoPlayNext(it) },
                                    onToggleHighContrastGlass = { viewModel.setHighContrastGlass(it) },
                                    onToggleCompactLayout = { viewModel.setCompactLayout(it) },
                                    onOpenAuthScreen = { viewModel.setShowAuthGate(true) },
                                    onSignOut = { viewModel.signOut() }
                                )
                            }
                        }
                    }

                    // Artist & Album Detail Overlays (layered cleanly beneath MiniPlayer / ExpandedPlayer)
                    uiState.artistDetailModal?.let { artistModal ->
                        ArtistDetailModal(
                            state = artistModal,
                            currentSongId = uiState.playerState.currentSong?.id,
                            isPlaying = uiState.playerState.isPlaying,
                            followedArtists = uiState.artists.filter { it.isFollowed }.map { it.name }.toSet(),
                            savedAlbums = uiState.albums.filter { it.isSaved }.map { it.title }.toSet(),
                            highContrast = hc,
                            compact = uiState.compactLayout,
                            onDismiss = { viewModel.closeArtistDetail() },
                            onRetry = { viewModel.openArtistDetail(artistModal.artist) },
                            onToggleFollow = { viewModel.toggleFollowedArtist(it) },
                            onToggleSaveAlbum = { viewModel.toggleSavedAlbum(it) },
                            onPlaySong = ensureNotificationPermissionThenPlay,
                            onOpenAlbum = { viewModel.openAlbumDetail(it) },
                            onToggleFavorite = { viewModel.toggleFavorite(it) },
                            onAddToPlaylist = { viewModel.setSongForPlaylistPicker(it) },
                            onAddToQueue = { viewModel.addToQueue(it) },
                            onPlayNext = { viewModel.playNext(it) }
                        )
                    }

                    uiState.albumDetailModal?.let { albumModal ->
                        AlbumDetailModal(
                            state = albumModal,
                            currentSongId = uiState.playerState.currentSong?.id,
                            isPlaying = uiState.playerState.isPlaying,
                            savedAlbums = uiState.albums.filter { it.isSaved }.map { it.title }.toSet(),
                            highContrast = hc,
                            compact = uiState.compactLayout,
                            onDismiss = { viewModel.closeAlbumDetail() },
                            onRetry = { viewModel.openAlbumDetail(albumModal.album) },
                            onToggleSaveAlbum = { viewModel.toggleSavedAlbum(it) },
                            onPlaySong = ensureNotificationPermissionThenPlay,
                            onToggleFavorite = { viewModel.toggleFavorite(it) },
                            onAddToPlaylist = { viewModel.setSongForPlaylistPicker(it) },
                            onAddToQueue = { viewModel.addToQueue(it) },
                            onPlayNext = { viewModel.playNext(it) }
                        )
                    }

                    uiState.discoveryDetailModal?.let { discoveryModal ->
                        DiscoveryDetailModal(
                            state = discoveryModal,
                            currentSongId = uiState.playerState.currentSong?.id,
                            isPlaying = uiState.playerState.isPlaying,
                            highContrast = hc,
                            compact = uiState.compactLayout,
                            onDismiss = { viewModel.closeDiscoveryDetail() },
                            onRetry = { viewModel.retryDiscoveryDetail() },
                            onLoadMore = { viewModel.loadMoreDiscoveryCategory() },
                            onPlaySong = ensureNotificationPermissionThenPlay,
                            onShufflePlay = { songs -> viewModel.playShuffled(songs) },
                            onToggleFavorite = { viewModel.toggleFavorite(it) },
                            onAddToPlaylist = { viewModel.setSongForPlaylistPicker(it) },
                            onAddToQueue = { viewModel.addToQueue(it) },
                            onPlayNext = { viewModel.playNext(it) }
                        )
                    }

                    // Floating MiniPlayer + Floating Liquid Glass Bottom Navigation
                    val hideBottomNav = uiState.selectedPlaylist != null ||
                        uiState.activeCollectionDetail != null ||
                        uiState.artistDetailModal != null ||
                        uiState.albumDetailModal != null ||
                        uiState.discoveryDetailModal != null
                    val hideMiniPlayerInRoom = uiState.currentTab == AppTab.LISTEN_TOGETHER &&
                        uiState.listenTogether.isInRoom
                    if (!uiState.isPlayerExpanded) {
                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                        ) {
                            if (!hideMiniPlayerInRoom) {
                                MiniPlayer(
                                    playerState = uiState.playerState,
                                    onExpandClick = { viewModel.setPlayerExpanded(true) },
                                    onPlayPauseClick = { viewModel.togglePlayPause() },
                                    onNextClick = { viewModel.skipNext() },
                                    highContrast = hc
                                )
                            }
                            if (!isWideScreen && !hideBottomNav) {
                                BottomNavigation(
                                    currentTab = uiState.currentTab,
                                    onSelectTab = { viewModel.selectTab(it) },
                                    highContrast = hc
                                )
                            }
                        }
                    }
                }
            }
        }

        // Expanded Full-Screen Liquid Glass Music Player
        AnimatedVisibility(
            visible = uiState.isPlayerExpanded && uiState.playerState.currentSong != null,
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut()
        ) {
            ExpandedPlayer(
                playerState = uiState.playerState,
                lyricsState = uiState.lyricsState,
                onCollapse = { viewModel.setPlayerExpanded(false) },
                onPlayPause = { viewModel.togglePlayPause() },
                onNext = { viewModel.skipNext() },
                onPrevious = { viewModel.skipPrevious() },
                onSeek = { viewModel.seekTo(it) },
                onToggleShuffle = { viewModel.toggleShuffle() },
                onCycleRepeat = { viewModel.cycleRepeatMode() },
                onVolumeChange = { viewModel.setVolume(it) },
                onToggleMute = { viewModel.toggleMute() },
                onStopPlayback = { viewModel.stopPlayback() },
                onToggleFavorite = { viewModel.toggleFavorite(it) },
                onOpenQueue = { viewModel.setShowQueueSheet(true) },
                onAddToPlaylist = { viewModel.setSongForPlaylistPicker(it) },
                onRetryLyrics = { viewModel.retryLyrics() },
                highContrast = hc
            )
        }

        // Global Floating Liquid Glass Toast Notification
        ToastNotification(
            message = uiState.toastMessage
                ?: uiState.playerState.errorMessage
                ?: uiState.playerState.playbackNotice,
            highContrast = hc,
            modifier = Modifier.align(Alignment.TopCenter)
        )
    }

    // Liquid Glass Modals & Sheets
    if (uiState.showCreatePlaylistDialog) {
        CreatePlaylistModal(
            highContrast = hc,
            onDismiss = { viewModel.setShowCreatePlaylistDialog(false) },
            onCreate = { name, desc, coverUrl, coverUri, isPublic ->
                viewModel.createPlaylist(name, desc, coverUrl, coverUri, isPublic)
            }
        )
    }

    uiState.editingPlaylist?.let { playlist ->
        EditPlaylistModal(
            playlist = playlist,
            highContrast = hc,
            onDismiss = { viewModel.setEditingPlaylist(null) },
            onSave = { newName, newDesc, coverUrl, coverUri, isPublic ->
                viewModel.updatePlaylist(playlist, newName, newDesc, coverUrl, coverUri, isPublic)
            }
        )
    }

    uiState.playlistToDeleteConfirm?.let { playlist ->
        DeletePlaylistConfirmModal(
            playlist = playlist,
            highContrast = hc,
            onDismiss = { viewModel.requestDeletePlaylist(null) },
            onConfirm = { viewModel.confirmDeletePlaylist() }
        )
    }

    uiState.playlistForAddSongs?.let { playlist ->
        PlaylistAddSongsModal(
            playlist = playlist,
            catalogSongs = uiState.allSongs,
            searchQuery = uiState.addSongsSearchQuery,
            searchResults = uiState.addSongsSearchResults,
            isSearching = uiState.isSearchingAddSongs,
            highContrast = hc,
            onSearchQueryChange = { viewModel.setAddSongsSearchQuery(it) },
            onDismiss = { viewModel.openPlaylistAddSongsModal(null) },
            onAddSongs = { picked -> viewModel.addSongsToPlaylistBatch(playlist.id, picked) }
        )
    }

    uiState.editingUploadedTrack?.let { uploadedEntry ->
        EditUploadedTrackModal(
            entry = uploadedEntry,
            highContrast = hc,
            onDismiss = { viewModel.setEditingUploadedTrack(null) },
            onSave = { title, artist, album ->
                viewModel.updateUploadedTrackMetadata(uploadedEntry.song.id, title, artist, album)
            }
        )
    }

    if (uiState.showEditProfileDialog) {
        EditProfileModal(
            currentName = uiState.session.fullName,
            highContrast = hc,
            onDismiss = { viewModel.setShowEditProfileDialog(false) },
            onSave = { newName -> viewModel.updateProfileName(newName) }
        )
    }

    uiState.songForPlaylistPicker?.let { song ->
        AddToPlaylistModal(
            song = song,
            playlists = uiState.playlists,
            highContrast = hc,
            onDismiss = { viewModel.setSongForPlaylistPicker(null) },
            onSelectPlaylist = { pl -> viewModel.addSongToPlaylist(pl.id, song) },
            onCreateNewPlaylist = {
                viewModel.setSongForPlaylistPicker(null)
                viewModel.setShowCreatePlaylistDialog(true)
            }
        )
    }

    if (uiState.showQueueSheet) {
        QueueBottomSheet(
            queue = uiState.playerState.queue,
            currentIndex = uiState.playerState.currentIndex,
            highContrast = hc,
            onDismiss = { viewModel.setShowQueueSheet(false) },
            onSelectIndex = { idx ->
                viewModel.jumpToQueueIndex(idx)
                viewModel.setShowQueueSheet(false)
            },
            onRemoveIndex = { idx -> viewModel.removeFromQueue(idx) },
            onMoveItem = { from, to -> viewModel.moveQueueItem(from, to) },
            onClearUpcoming = { viewModel.clearUpcomingQueue() }
        )
    }

    if (uiState.showBmkgCityPickerModal) {
        BmkgCityPickerModal(
            selectedAdm4 = uiState.weatherSection.selectedRegion?.adm4,
            highContrast = hc,
            onSelectRegion = { region -> viewModel.selectBmkgCity(region) },
            onUseDeviceLocation = {
                viewModel.setShowBmkgCityPicker(false)
                requestCoarseLocationForWeather()
            },
            onDismiss = { viewModel.setShowBmkgCityPicker(false) }
        )
    }

    if (uiState.listenTogether.showCreateRoomModal) {
        CreateRoomModal(
            isCreating = uiState.listenTogether.isCreatingRoom,
            errorMessage = uiState.listenTogether.formError,
            highContrast = hc,
            onDismiss = { viewModel.dismissCreateRoomModal() },
            onCreateRoom = { roomName -> viewModel.createListeningRoom(roomName) }
        )
    }

    uiState.listenTogether.pendingCreatedRoom?.let { createdRoom ->
        RoomCreatedModal(
            room = createdRoom,
            highContrast = hc,
            onCopyCode = { code -> viewModel.notifyToast("Kode room $code disalin.") },
            onStartListening = { viewModel.dismissPendingCreatedRoomPrompt() }
        )
    }

    if (uiState.listenTogether.showJoinRoomModal) {
        JoinRoomModal(
            isJoining = uiState.listenTogether.isJoiningRoom,
            errorMessage = uiState.listenTogether.formError,
            highContrast = hc,
            onDismiss = { viewModel.dismissJoinRoomModal() },
            onJoinRoom = { code -> viewModel.joinListeningRoom(code) }
        )
    }

    if (uiState.listenTogether.showAddSongModal) {
        AddSongToRoomModal(
            catalogSongs = uiState.allSongs,
            searchQuery = uiState.listenTogether.addSongQuery,
            searchResults = uiState.listenTogether.addSongResults,
            isSearching = uiState.listenTogether.isSearchingAddSong,
            highContrast = hc,
            onSearchQueryChange = { viewModel.setAddSongToRoomSearchQuery(it) },
            onDismiss = { viewModel.closeAddSongToRoomModal() },
            onPlayNow = { song ->
                viewModel.hostPlayRoomTrack(song)
                viewModel.closeAddSongToRoomModal()
            },
            onAddToQueue = { song -> viewModel.hostAddSongToRoomQueue(song) }
        )
    }
}
