package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.Album
import com.example.data.model.Artist
import com.example.data.model.GenreCategory
import com.example.data.model.MoodCategory
import com.example.data.model.Playlist
import com.example.data.model.Song
import com.example.data.model.SongMix
import com.example.ui.components.AlbumCard
import com.example.ui.components.ArtistCard
import com.example.ui.components.BmkgWeatherMusicCard
import com.example.ui.components.CompactHorizontalSongTile
import com.example.ui.components.EmptyState
import com.example.ui.components.FeaturedSongCard
import com.example.ui.components.GenreCategoryCard
import com.example.ui.components.HomeGreetingSection
import com.example.ui.components.HomeSectionErrorCard
import com.example.ui.components.HomeSectionHeader
import com.example.ui.components.HomeSectionSkeletonRow
import com.example.ui.components.ListeningStreakCard
import com.example.ui.components.LivePerformanceCard
import com.example.ui.components.MoodCategoryCard
import com.example.ui.components.MusicVideoCard
import com.example.ui.components.PlaylistCard
import com.example.ui.components.SearchBar
import com.example.ui.components.SongArtwork
import com.example.ui.components.SongCard
import com.example.ui.components.SongMixCard
import com.example.ui.components.TaggedFeaturedSongCard
import com.example.ui.theme.SoreviaAccent
import com.example.ui.theme.SoreviaBlack
import com.example.ui.theme.SoreviaTextPrimary
import com.example.ui.theme.SoreviaTextSecondary
import com.example.ui.theme.glassClickable
import com.example.ui.theme.liquidGlass
import com.example.ui.viewmodel.SoreviaUiState

@Composable
fun HomeScreen(
    uiState: SoreviaUiState,
    onOpenExplore: () -> Unit,
    onOpenExploreWithQuery: (String) -> Unit = {},
    onOpenArtist: (Artist) -> Unit = {},
    onOpenAlbum: (Album) -> Unit = {},
    onRefreshCatalog: () -> Unit = {},
    onImportLocalMusic: () -> Unit = {},
    onPlaySong: (Song, List<Song>) -> Unit,
    onOpenPlaylist: (Playlist) -> Unit,
    onPlayPlaylist: (Playlist) -> Unit,
    onCreatePlaylist: () -> Unit,
    onToggleSaveAlbum: (String) -> Unit,
    onToggleFollowArtist: (String) -> Unit = {},
    onToggleFavorite: (String) -> Unit,
    onAddToPlaylist: (Song) -> Unit,
    onAddToQueue: (Song) -> Unit,
    onPlayNext: (Song) -> Unit = {},
    onRequestWeatherLocation: () -> Unit = {},
    onOpenBmkgCityPicker: () -> Unit = {},
    onRetryHomeSection: (String) -> Unit = {},
    onRefreshStreakSync: () -> Unit = {},
    onOpenMixDetail: (SongMix) -> Unit = {},
    onOpenMoodDetail: (MoodCategory) -> Unit = {},
    onOpenGenreDetail: (GenreCategory) -> Unit = {},
    onOpenVideoExternal: (String) -> Unit = {},
    onDownloadSong: (Song) -> Unit = {},
    onDeleteDownload: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val hc = uiState.highContrastGlass
    val compact = uiState.compactLayout
    val currentSongId = uiState.playerState.currentSong?.id
    val isPlaying = uiState.playerState.isPlaying

    val navBottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .testTag("home_screen_lazy_list"),
        contentPadding = PaddingValues(top = 14.dp, bottom = 188.dp + navBottomInset),
        verticalArrangement = Arrangement.spacedBy(28.dp)
    ) {
        // =========================================================================
        // 1. GREETING PERSONALIZED (Waktu lokal + nama user + tanggal minimalis)
        // =========================================================================
        item(key = "sec_1_greeting") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                HomeGreetingSection(
                    greetingInfo = uiState.greetingInfo,
                    isRefreshing = uiState.isRefreshingCatalog,
                    highContrast = hc,
                    onRefreshClick = onRefreshCatalog
                )

                Box(modifier = Modifier.padding(horizontal = 20.dp)) {
                    SearchBar(
                        query = "",
                        onQueryChange = {},
                        placeholder = "Cari lagu, artis, album...",
                        highContrast = hc,
                        readOnlyAction = onOpenExplore,
                        modifier = Modifier.testTag("home_search_bar")
                    )
                }

                if (uiState.trendingSearches.isNotEmpty()) {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(uiState.trendingSearches, key = { "home_trend_$it" }) { topic ->
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .liquidGlass(cornerRadius = 12.dp, highContrast = hc)
                                    .glassClickable { onOpenExploreWithQuery(topic) }
                                    .padding(horizontal = 12.dp, vertical = 7.dp)
                            ) {
                                Text(
                                    text = topic,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SoreviaTextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                if (!uiState.isOnline) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                            .liquidGlass(cornerRadius = 16.dp, highContrast = hc)
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Rounded.CloudOff, null, tint = SoreviaAccent, modifier = Modifier.size(20.dp))
                        Text(
                            text = "Mode offline aktif. Musik lokal & lagu tersimpan tetap dapat diputar.",
                            style = MaterialTheme.typography.bodySmall,
                            color = SoreviaTextSecondary
                        )
                    }
                }

                uiState.continueListening?.let { heroSong ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                            .liquidGlass(cornerRadius = 20.dp, strong = true, highContrast = hc)
                            .glassClickable { onPlaySong(heroSong, uiState.allSongs) }
                            .padding(12.dp)
                            .testTag("home_continue_listening_card"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SongArtwork(
                            coverUrl = heroSong.coverUrl,
                            title = heroSong.title,
                            accentHex = heroSong.accentHex,
                            modifier = Modifier.size(56.dp),
                            cornerRadius = 12.dp,
                            isPlaying = currentSongId == heroSong.id && isPlaying
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "LANJUTKAN MENDENGARKAN",
                                style = MaterialTheme.typography.labelSmall,
                                color = SoreviaTextSecondary
                            )
                            Text(
                                text = heroSong.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = SoreviaTextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = heroSong.artistName,
                                style = MaterialTheme.typography.bodySmall,
                                color = SoreviaTextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(SoreviaAccent),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = "Putar ${heroSong.title}",
                                tint = SoreviaBlack,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                }
            }
        }

        // =========================================================================
        // 2. WEATHER-BASED MUSIC (BMKG)
        // =========================================================================
        item(key = "sec_2_weather") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                HomeSectionHeader(
                    title = "Cuaca & Musik Hari Ini",
                    subtitle = "Rekomendasi lagu mengikuti kondisi cuaca BMKG di wilayahmu"
                )
                BmkgWeatherMusicCard(
                    state = uiState.weatherSection,
                    currentSongId = currentSongId,
                    isPlaying = isPlaying,
                    highContrast = hc,
                    onRequestLocation = onRequestWeatherLocation,
                    onOpenCityPicker = onOpenBmkgCityPicker,
                    onRetry = { onRetryHomeSection("weather") },
                    onPlaySong = onPlaySong
                )
            }
        }

        // =========================================================================
        // 3. LISTENING STREAK
        // =========================================================================
        item(key = "sec_3_streak") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                HomeSectionHeader(
                    title = "Listening Streak",
                    subtitle = "Konsistensi mendengarkan musik harianmu"
                )
                ListeningStreakCard(
                    streak = uiState.streakState,
                    highContrast = hc,
                    onRefreshSync = onRefreshStreakSync
                )
            }
        }

        // =========================================================================
        // 4. ARTISTS FOR YOU
        // =========================================================================
        item(key = "sec_4_artists") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                HomeSectionHeader(
                    title = "Artists For You",
                    subtitle = if (uiState.artistsForYou.isNotEmpty()) {
                        "Prioritas artis dari pencarian, favorit, dan sesi mendengarkan"
                    } else null
                )
                when {
                    uiState.isRefreshingCatalog && uiState.artistsForYou.isEmpty() -> {
                        HomeSectionSkeletonRow(highContrast = hc)
                    }
                    uiState.artistsForYou.isEmpty() -> {
                        HomeSectionErrorCard(
                            message = "Belum ada data artis tersedia. Muat ulang saat terhubung internet.",
                            highContrast = hc,
                            onRetry = onRefreshCatalog
                        )
                    }
                    else -> {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(uiState.artistsForYou, key = { "home_art_${it.id}" }) { artist ->
                                ArtistCard(
                                    artist = artist,
                                    highContrast = hc,
                                    onPlayClick = { onOpenArtist(artist) },
                                    onToggleFollow = { onToggleFollowArtist(artist.name) }
                                )
                            }
                        }
                    }
                }
            }
        }

        // =========================================================================
        // 5. ALBUM RECOMMENDATIONS
        // =========================================================================
        item(key = "sec_5_albums") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                HomeSectionHeader(
                    title = "Album Recommendations",
                    subtitle = "Rekomendasi album dan rilis pilihan untuk dijelajahi"
                )
                when {
                    uiState.isRefreshingCatalog && uiState.albums.isEmpty() -> {
                        HomeSectionSkeletonRow(highContrast = hc)
                    }
                    uiState.albums.isEmpty() -> {
                        HomeSectionErrorCard(
                            message = "Rekomendasi album belum tersedia.",
                            highContrast = hc,
                            onRetry = onRefreshCatalog
                        )
                    }
                    else -> {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(uiState.albums.take(12), key = { "home_alb_${it.id}" }) { album ->
                                AlbumCard(
                                    album = album,
                                    highContrast = hc,
                                    onPlayClick = { onOpenAlbum(album) },
                                    onToggleSave = { onToggleSaveAlbum(album.title) }
                                )
                            }
                        }
                    }
                }
            }
        }

        // =========================================================================
        // 6. ANDALANMU
        // =========================================================================
        item(key = "sec_6_andalanmu") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                HomeSectionHeader(
                    title = uiState.andalanmuTitle,
                    subtitle = uiState.andalanmuSubtitle,
                    badge = if (uiState.andalanmuIsPersonalized) "PERSONAL" else "POPULER"
                )
                when {
                    uiState.isRefreshingCatalog && uiState.andalanmuSongs.isEmpty() -> {
                        HomeSectionSkeletonRow(highContrast = hc)
                    }
                    uiState.andalanmuSongs.isEmpty() -> {
                        Box(modifier = Modifier.padding(horizontal = 20.dp)) {
                            EmptyState(
                                title = "Belum ada lagu andalan",
                                message = "Muat katalog musik online atau impor audio lokal untuk mulai memutar.",
                                icon = Icons.Rounded.LibraryMusic,
                                actionLabel = if (uiState.isOnline) "Muat Katalog" else "Impor Audio Lokal",
                                onActionClick = if (uiState.isOnline) onRefreshCatalog else onImportLocalMusic,
                                highContrast = hc
                            )
                        }
                    }
                    else -> {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(uiState.andalanmuSongs, key = { "andalan_${it.id}" }) { song ->
                                FeaturedSongCard(
                                    song = song,
                                    isCurrentSong = currentSongId == song.id,
                                    isPlaying = isPlaying,
                                    highContrast = hc,
                                    onClick = { onPlaySong(song, uiState.andalanmuSongs) }
                                )
                            }
                        }
                    }
                }
            }
        }

        // =========================================================================
        // 7. LISTENERS ("PARA PENDENGAR")
        // =========================================================================
        item(key = "sec_7_listeners") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                HomeSectionHeader(
                    title = "Para Pendengar",
                    subtitle = uiState.listenersSubtitle
                )
                when {
                    uiState.isRefreshingCatalog && uiState.listenersSongs.isEmpty() -> {
                        HomeSectionSkeletonRow(highContrast = hc, compactCards = true)
                    }
                    uiState.listenersSongs.isEmpty() -> {
                        HomeSectionErrorCard(
                            message = "Belum ada pilihan lagu untuk sesi mendengarkan.",
                            highContrast = hc,
                            onRetry = onRefreshCatalog
                        )
                    }
                    else -> {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(uiState.listenersSongs, key = { "listeners_${it.id}" }) { song ->
                                CompactHorizontalSongTile(
                                    song = song,
                                    tag = song.genre,
                                    isCurrentSong = currentSongId == song.id,
                                    isPlaying = isPlaying,
                                    highContrast = hc,
                                    onClick = { onPlaySong(song, uiState.listenersSongs) }
                                )
                            }
                        }
                    }
                }
            }
        }

        // =========================================================================
        // 8. SONG MIXES
        // =========================================================================
        item(key = "sec_8_song_mixes") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                HomeSectionHeader(
                    title = "Song Mixes",
                    subtitle = "Mix kurasi genre, artis, favorit, dan playlist pilihan",
                    actionLabel = "Buat Playlist",
                    onActionClick = onCreatePlaylist
                )
                if (uiState.songMixes.isEmpty() && uiState.popularPlaylists.isEmpty() && uiState.userPlaylists.isEmpty()) {
                    if (uiState.isRefreshingCatalog) {
                        HomeSectionSkeletonRow(highContrast = hc)
                    } else {
                        HomeSectionErrorCard(
                            message = "Song Mix akan terbentuk otomatis setelah katalog termuat.",
                            highContrast = hc,
                            onRetry = onRefreshCatalog
                        )
                    }
                } else {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(uiState.songMixes, key = { it.id }) { mix ->
                            SongMixCard(
                                mix = mix,
                                highContrast = hc,
                                onClick = { onOpenMixDetail(mix) }
                            )
                        }
                        val extraPlaylists = (uiState.userPlaylists + uiState.popularPlaylists)
                            .distinctBy { it.id }
                            .take(4)
                        items(extraPlaylists, key = { "home_pl_${it.id}" }) { pl ->
                            PlaylistCard(
                                playlist = pl,
                                highContrast = hc,
                                onClick = { onOpenPlaylist(pl) },
                                onPlayClick = { onPlayPlaylist(pl) }
                            )
                        }
                    }
                }
            }
        }

        // =========================================================================
        // 9. TRENDING SONGS FOR YOU
        // =========================================================================
        item(key = "sec_9_trending") {
            val sec = uiState.trendingSection
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                HomeSectionHeader(
                    title = "Trending Songs For You",
                    subtitle = "Lagu populer yang sedang hangat didengarkan",
                    badge = "TRENDING"
                )
                when {
                    sec.isLoading && sec.items.isEmpty() -> HomeSectionSkeletonRow(highContrast = hc)
                    !sec.errorMessage.isNullOrBlank() && sec.items.isEmpty() -> HomeSectionErrorCard(
                        message = sec.errorMessage,
                        highContrast = hc,
                        onRetry = { onRetryHomeSection("trending") }
                    )
                    sec.items.isEmpty() -> HomeSectionErrorCard(
                        message = sec.emptyMessage ?: "Belum ada lagu trending tersedia.",
                        highContrast = hc,
                        onRetry = { onRetryHomeSection("trending") }
                    )
                    else -> {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(sec.items, key = { "trend_${it.id}" }) { song ->
                                TaggedFeaturedSongCard(
                                    song = song,
                                    badge = "Populer",
                                    isCurrentSong = currentSongId == song.id,
                                    isPlaying = isPlaying,
                                    highContrast = hc,
                                    onClick = { onPlaySong(song, sec.items) }
                                )
                            }
                        }
                    }
                }
            }
        }

        // =========================================================================
        // 10. COVERS & REMIXES
        // =========================================================================
        item(key = "sec_10_covers_remixes") {
            val sec = uiState.coversRemixesSection
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                HomeSectionHeader(
                    title = "Covers & Remixes",
                    subtitle = "Versi cover, remix, dan olahan alternatif terverifikasi"
                )
                when {
                    sec.isLoading && sec.items.isEmpty() -> HomeSectionSkeletonRow(highContrast = hc)
                    !sec.errorMessage.isNullOrBlank() && sec.items.isEmpty() -> HomeSectionErrorCard(
                        message = sec.errorMessage,
                        highContrast = hc,
                        onRetry = { onRetryHomeSection("covers_remixes") }
                    )
                    sec.items.isEmpty() -> HomeSectionErrorCard(
                        message = sec.emptyMessage ?: "Belum ada trek cover atau remix ditemukan.",
                        highContrast = hc,
                        onRetry = { onRetryHomeSection("covers_remixes") }
                    )
                    else -> {
                        val songsQueue = sec.items.map { it.song }
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(sec.items, key = { "cov_${it.song.id}" }) { entry ->
                                TaggedFeaturedSongCard(
                                    song = entry.song,
                                    badge = entry.tag,
                                    isCurrentSong = currentSongId == entry.song.id,
                                    isPlaying = isPlaying,
                                    highContrast = hc,
                                    onClick = { onPlaySong(entry.song, songsQueue) }
                                )
                            }
                        }
                    }
                }
            }
        }

        // =========================================================================
        // 11. FAVORITE SELAMANYA
        // =========================================================================
        item(key = "sec_11_favorites_forever") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                HomeSectionHeader(
                    title = "Favorite Selamanya",
                    subtitle = "Lagu favorit tersinkron akun untuk selalu diputar ulang",
                    badge = if (uiState.favoriteSongs.isNotEmpty()) "${uiState.favoriteSongs.size}" else null
                )
                if (uiState.favoriteSongs.isEmpty()) {
                    Box(modifier = Modifier.padding(horizontal = 20.dp)) {
                        EmptyState(
                            title = "Belum ada lagu di Favorite Selamanya",
                            message = "Tekan ikon hati pada lagu mana pun untuk menyimpannya lintas perangkat.",
                            icon = Icons.Rounded.FavoriteBorder,
                            actionLabel = "Jelajahi Lagu",
                            onActionClick = onOpenExplore,
                            highContrast = hc
                        )
                    }
                } else {
                    Column(
                        modifier = Modifier.padding(horizontal = 20.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        uiState.favoriteSongs.take(5).forEach { song ->
                            SongCard(
                                song = song,
                                isCurrentSong = currentSongId == song.id,
                                isPlaying = isPlaying,
                                highContrast = hc,
                                compact = compact,
                                isDownloaded = uiState.downloadedTracks.any { it.song.id == song.id },
                                downloadProgress = uiState.downloadProgressMap[song.id],
                                onPlayClick = { onPlaySong(song, uiState.favoriteSongs) },
                                onFavoriteClick = { onToggleFavorite(song.id) },
                                onAddToPlaylistClick = { onAddToPlaylist(song) },
                                onAddToQueueClick = { onAddToQueue(song) },
                                onPlayNextClick = { onPlayNext(song) },
                                onDownloadClick = { onDownloadSong(song) },
                                onDeleteDownloadClick = { onDeleteDownload(song.id) }
                            )
                        }
                    }
                }
            }
        }

        // =========================================================================
        // 12. INDONESIA HITS
        // =========================================================================
        item(key = "sec_12_indonesia_hits") {
            val sec = uiState.indonesiaHitsSection
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                HomeSectionHeader(
                    title = "Indonesia Hits",
                    subtitle = "Lagu populer pilihan dari musisi Indonesia",
                    badge = "ID HITS"
                )
                when {
                    sec.isLoading && sec.items.isEmpty() -> HomeSectionSkeletonRow(highContrast = hc)
                    !sec.errorMessage.isNullOrBlank() && sec.items.isEmpty() -> HomeSectionErrorCard(
                        message = sec.errorMessage,
                        highContrast = hc,
                        onRetry = { onRetryHomeSection("indonesia_hits") }
                    )
                    sec.items.isEmpty() -> HomeSectionErrorCard(
                        message = sec.emptyMessage ?: "Belum ada daftar Indonesia Hits.",
                        highContrast = hc,
                        onRetry = { onRetryHomeSection("indonesia_hits") }
                    )
                    else -> {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(sec.items, key = { "idhits_${it.id}" }) { song ->
                                TaggedFeaturedSongCard(
                                    song = song,
                                    badge = "Hits ID",
                                    isCurrentSong = currentSongId == song.id,
                                    isPlaying = isPlaying,
                                    highContrast = hc,
                                    onClick = { onPlaySong(song, sec.items) }
                                )
                            }
                        }
                    }
                }
            }
        }

        // =========================================================================
        // 13. NEW RELEASES
        // =========================================================================
        item(key = "sec_13_new_releases") {
            val sec = uiState.newReleasesSection
            val fallbackNew = sec.items.ifEmpty { uiState.newReleases }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                HomeSectionHeader(
                    title = "New Releases",
                    subtitle = "Lagu dan karya terbaru yang baru dirilis"
                )
                when {
                    sec.isLoading && fallbackNew.isEmpty() -> HomeSectionSkeletonRow(highContrast = hc)
                    !sec.errorMessage.isNullOrBlank() && fallbackNew.isEmpty() -> HomeSectionErrorCard(
                        message = sec.errorMessage,
                        highContrast = hc,
                        onRetry = { onRetryHomeSection("new_releases") }
                    )
                    fallbackNew.isEmpty() -> HomeSectionErrorCard(
                        message = sec.emptyMessage ?: "Belum ada rilis baru ditemukan.",
                        highContrast = hc,
                        onRetry = { onRetryHomeSection("new_releases") }
                    )
                    else -> {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(fallbackNew, key = { "newrel_${it.id}" }) { song ->
                                TaggedFeaturedSongCard(
                                    song = song,
                                    badge = "Rilis ${song.releaseYear}",
                                    isCurrentSong = currentSongId == song.id,
                                    isPlaying = isPlaying,
                                    highContrast = hc,
                                    onClick = { onPlaySong(song, fallbackNew) }
                                )
                            }
                        }
                    }
                }
            }
        }

        // =========================================================================
        // 14. MUSIC VIDEO FOR YOU
        // =========================================================================
        item(key = "sec_14_music_videos") {
            val sec = uiState.musicVideosSection
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                HomeSectionHeader(
                    title = "Music Video For You",
                    subtitle = "Putar audio langsung di SOREVIA atau buka video resminya"
                )
                when {
                    sec.isLoading && sec.items.isEmpty() -> HomeSectionSkeletonRow(highContrast = hc)
                    !sec.errorMessage.isNullOrBlank() && sec.items.isEmpty() -> HomeSectionErrorCard(
                        message = sec.errorMessage,
                        highContrast = hc,
                        onRetry = { onRetryHomeSection("music_videos") }
                    )
                    sec.items.isEmpty() -> HomeSectionErrorCard(
                        message = sec.emptyMessage ?: "Belum ada music video tersedia.",
                        highContrast = hc,
                        onRetry = { onRetryHomeSection("music_videos") }
                    )
                    else -> {
                        val mvQueue = sec.items.map { it.song }
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(sec.items, key = { "mv_${it.id}" }) { item ->
                                MusicVideoCard(
                                    item = item,
                                    isCurrentSong = currentSongId == item.song.id,
                                    isPlaying = isPlaying,
                                    highContrast = hc,
                                    onPlayAudio = { onPlaySong(item.song, mvQueue) },
                                    onOpenWatchUrl = { onOpenVideoExternal(item.watchUrl) }
                                )
                            }
                        }
                    }
                }
            }
        }

        // =========================================================================
        // 15. LIVE PERFORMANCES
        // =========================================================================
        item(key = "sec_15_live_performances") {
            val sec = uiState.livePerformancesSection
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                HomeSectionHeader(
                    title = "Live Performances",
                    subtitle = "Penampilan panggung, konser live, dan sesi akustik studio"
                )
                when {
                    sec.isLoading && sec.items.isEmpty() -> HomeSectionSkeletonRow(highContrast = hc)
                    !sec.errorMessage.isNullOrBlank() && sec.items.isEmpty() -> HomeSectionErrorCard(
                        message = sec.errorMessage,
                        highContrast = hc,
                        onRetry = { onRetryHomeSection("live_performances") }
                    )
                    sec.items.isEmpty() -> HomeSectionErrorCard(
                        message = sec.emptyMessage ?: "Belum ada rekaman live performance terverifikasi.",
                        highContrast = hc,
                        onRetry = { onRetryHomeSection("live_performances") }
                    )
                    else -> {
                        val liveQueue = sec.items.map { it.song }
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(sec.items, key = { "live_${it.id}" }) { item ->
                                LivePerformanceCard(
                                    item = item,
                                    isCurrentSong = currentSongId == item.song.id,
                                    isPlaying = isPlaying,
                                    highContrast = hc,
                                    onClick = { onPlaySong(item.song, liveQueue) }
                                )
                            }
                        }
                    }
                }
            }
        }

        // =========================================================================
        // 16. SUASANA & GENRE (Moods + Genres with dedicated detail & 30+ lazy loading)
        // =========================================================================
        item(key = "sec_16_moods_and_genres") {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                HomeSectionHeader(
                    title = "Suasana & Mood",
                    subtitle = "Pilih atmosfer musik sesuai perasaanmu (${uiState.moodCategories.size} suasana)"
                )
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.testTag("home_moods_row")
                ) {
                    items(uiState.moodCategories, key = { "mood_${it.id}" }) { mood ->
                        MoodCategoryCard(
                            mood = mood,
                            highContrast = hc,
                            onClick = { onOpenMoodDetail(mood) }
                        )
                    }
                }

                HomeSectionHeader(
                    title = "Jelajahi Genre Musik",
                    subtitle = "Ketuk genre untuk melihat daftar lagu terkurasi (${uiState.genreCategories.size} genre)"
                )
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.testTag("home_genres_row")
                ) {
                    items(uiState.genreCategories, key = { "genre_${it.id}" }) { genre ->
                        GenreCategoryCard(
                            genre = genre,
                            highContrast = hc,
                            onClick = { onOpenGenreDetail(genre) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SectionTitle(
    title: String,
    modifier: Modifier = Modifier
) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleLarge,
        color = SoreviaTextPrimary,
        modifier = modifier
    )
}
