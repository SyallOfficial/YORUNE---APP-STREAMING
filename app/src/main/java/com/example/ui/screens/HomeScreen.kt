package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import com.example.data.model.Playlist
import com.example.data.model.Song
import com.example.ui.components.AlbumCard
import com.example.ui.components.EmptyState
import com.example.ui.components.FeaturedSongCard
import com.example.ui.components.Header
import com.example.ui.components.PlaylistCard
import com.example.ui.components.SearchBar
import com.example.ui.components.SongArtwork
import com.example.ui.components.SongCard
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
    onOpenAlbum: (Album) -> Unit = {},
    onRefreshCatalog: () -> Unit = {},
    onImportLocalMusic: () -> Unit = {},
    onPlaySong: (Song, List<Song>) -> Unit,
    onOpenPlaylist: (Playlist) -> Unit,
    onPlayPlaylist: (Playlist) -> Unit,
    onCreatePlaylist: () -> Unit,
    onToggleSaveAlbum: (String) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onAddToPlaylist: (Song) -> Unit,
    onAddToQueue: (Song) -> Unit,
    onPlayNext: (Song) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val hc = uiState.highContrastGlass
    val compact = uiState.compactLayout

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(top = 14.dp, bottom = 164.dp),
        verticalArrangement = Arrangement.spacedBy(22.dp)
    ) {
        // Brand Header + Time Greeting
        item {
            Header(
                title = "SOREVIA",
                subtitle = "${uiState.greeting}, ${uiState.session.fullName}",
                showBrandMark = true,
                trailingContent = {
                    IconButton(
                        onClick = onRefreshCatalog,
                        enabled = !uiState.isRefreshingCatalog,
                        modifier = Modifier
                            .size(44.dp)
                            .liquidGlass(cornerRadius = 22.dp, highContrast = hc)
                            .testTag("home_refresh_catalog_btn")
                    ) {
                        if (uiState.isRefreshingCatalog) {
                            CircularProgressIndicator(
                                color = SoreviaAccent,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp)
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Perbarui katalog musik",
                                tint = SoreviaTextPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            )
        }

        // Liquid Glass Search Bar
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(modifier = Modifier.padding(horizontal = 20.dp)) {
                    SearchBar(
                        query = "",
                        onQueryChange = {},
                        placeholder = "Cari lagu, artis, atau album...",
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
            }
        }

        if (!uiState.isOnline) {
            item {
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
        }

        if (uiState.allSongs.isEmpty()) {
            if (uiState.isRefreshingCatalog) {
                item {
                    HomeCatalogSkeleton(highContrast = hc)
                }
            } else {
                item {
                    Box(modifier = Modifier.padding(horizontal = 20.dp)) {
                        EmptyState(
                            title = "Katalog musik belum tersedia",
                            message = if (uiState.isOnline) {
                                "Ketuk Muat Ulang untuk memuat katalog musik online atau impor audio perangkat."
                            } else {
                                "Anda sedang offline. Muat ulang saat terhubung internet atau impor musik lokal."
                            },
                            icon = Icons.Rounded.LibraryMusic,
                            actionLabel = if (uiState.isOnline) "Muat Ulang Katalog" else "Impor Audio Lokal",
                            onActionClick = if (uiState.isOnline) onRefreshCatalog else onImportLocalMusic,
                            highContrast = hc
                        )
                    }
                }
            }
        }

        // Continue Listening Hero Glass Card
        uiState.continueListening?.let { heroSong ->
            item {
                Column(modifier = Modifier.padding(horizontal = 20.dp)) {
                    SectionTitle(title = "Lanjutkan Mendengarkan")
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .liquidGlass(cornerRadius = 22.dp, strong = true, highContrast = hc)
                            .glassClickable { onPlaySong(heroSong, uiState.allSongs) }
                            .padding(14.dp)
                            .testTag("home_continue_listening_card"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SongArtwork(
                            coverUrl = heroSong.coverUrl,
                            title = heroSong.title,
                            accentHex = heroSong.accentHex,
                            modifier = Modifier.size(64.dp),
                            cornerRadius = 14.dp,
                            isPlaying = uiState.playerState.currentSong?.id == heroSong.id && uiState.playerState.isPlaying
                        )
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = heroSong.sourceBadge,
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
                                text = "${heroSong.artistName} • ${heroSong.genre}",
                                style = MaterialTheme.typography.bodySmall,
                                color = SoreviaTextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(CircleShape)
                                .background(SoreviaAccent),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = "Putar ${heroSong.title}",
                                tint = SoreviaBlack,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }
                }
            }
        }

        // Recently Played
        if (uiState.recentlyPlayed.isNotEmpty()) {
            item {
                Column {
                    SectionTitle(
                        title = "Recently Played",
                        modifier = Modifier.padding(horizontal = 20.dp)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(uiState.recentlyPlayed, key = { "recent_${it.id}" }) { song ->
                            FeaturedSongCard(
                                song = song,
                                isCurrentSong = uiState.playerState.currentSong?.id == song.id,
                                isPlaying = uiState.playerState.isPlaying,
                                highContrast = hc,
                                onClick = { onPlaySong(song, uiState.recentlyPlayed) }
                            )
                        }
                    }
                }
            }
        }

        // Made For You
        if (uiState.madeForYou.isNotEmpty()) {
            item {
                Column {
                    SectionTitle(
                        title = "Made For You",
                        modifier = Modifier.padding(horizontal = 20.dp)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(uiState.madeForYou, key = { "mfy_${it.id}" }) { song ->
                            FeaturedSongCard(
                                song = song,
                                isCurrentSong = uiState.playerState.currentSong?.id == song.id,
                                isPlaying = uiState.playerState.isPlaying,
                                highContrast = hc,
                                onClick = { onPlaySong(song, uiState.madeForYou) }
                            )
                        }
                    }
                }
            }
        }

        // Popular Albums
        if (uiState.albums.isNotEmpty()) {
            item {
                Column {
                    SectionTitle(
                        title = "Popular Albums",
                        modifier = Modifier.padding(horizontal = 20.dp)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(uiState.albums, key = { "home_alb_${it.id}" }) { album ->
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

        // Recommended Songs
        if (uiState.recommendedSongs.isNotEmpty()) {
            item {
                SectionTitle(
                    title = "Recommended Songs",
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
            }
            items(uiState.recommendedSongs.take(4), key = { "rec_${it.id}" }) { song ->
                Box(modifier = Modifier.padding(horizontal = 20.dp)) {
                    SongCard(
                        song = song,
                        isCurrentSong = uiState.playerState.currentSong?.id == song.id,
                        isPlaying = uiState.playerState.isPlaying,
                        highContrast = hc,
                        compact = compact,
                        onPlayClick = { onPlaySong(song, uiState.recommendedSongs) },
                        onFavoriteClick = { onToggleFavorite(song.id) },
                        onAddToPlaylistClick = { onAddToPlaylist(song) },
                        onAddToQueueClick = { onAddToQueue(song) },
                        onPlayNextClick = { onPlayNext(song) }
                    )
                }
            }
        }

        // New Releases
        if (uiState.newReleases.isNotEmpty()) {
            item {
                Column {
                    SectionTitle(
                        title = "New Releases",
                        modifier = Modifier.padding(horizontal = 20.dp)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(uiState.newReleases, key = { "new_${it.id}" }) { song ->
                            FeaturedSongCard(
                                song = song,
                                isCurrentSong = uiState.playerState.currentSong?.id == song.id,
                                isPlaying = uiState.playerState.isPlaying,
                                highContrast = hc,
                                onClick = { onPlaySong(song, uiState.newReleases) }
                            )
                        }
                    }
                }
            }
        }

        // Playlist Pilihan Pengguna & Playlist Publik
        item {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SectionTitle(title = "Playlist Pilihan")
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .liquidGlass(cornerRadius = 12.dp, highContrast = hc)
                            .glassClickable(onClick = onCreatePlaylist)
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Rounded.Add, null, tint = SoreviaTextPrimary, modifier = Modifier.size(16.dp))
                        Text("Buat", style = MaterialTheme.typography.labelSmall, color = SoreviaTextPrimary)
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                val displayedPlaylists = if (uiState.userPlaylists.isNotEmpty()) {
                    uiState.userPlaylists + uiState.popularPlaylists
                } else {
                    uiState.popularPlaylists
                }
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(displayedPlaylists, key = { it.id }) { pl ->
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

@Composable
private fun HomeCatalogSkeleton(highContrast: Boolean) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .testTag("home_catalog_skeleton"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        repeat(3) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlass(cornerRadius = 18.dp, highContrast = highContrast)
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(54.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.White.copy(alpha = 0.08f))
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.68f)
                            .height(14.dp)
                            .clip(RoundedCornerShape(7.dp))
                            .background(Color.White.copy(alpha = 0.10f))
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.45f)
                            .height(11.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color.White.copy(alpha = 0.06f))
                    )
                }
            }
        }
    }
}
