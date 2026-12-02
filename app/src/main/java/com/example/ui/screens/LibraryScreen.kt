package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Leaderboard
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.Album
import com.example.data.model.Artist
import com.example.data.model.CollectionType
import com.example.data.model.Playlist
import com.example.data.model.Song
import com.example.data.model.SortOption
import com.example.data.model.formatFileSize
import com.example.ui.components.AlbumCard
import com.example.ui.components.ArtistCard
import com.example.ui.components.Header
import com.example.ui.components.PlaylistRowCard
import com.example.ui.components.SongCard
import com.example.ui.components.SoreviaBrandEmptyState
import com.example.ui.theme.SoreviaAccent
import com.example.ui.theme.SoreviaAccentTint
import com.example.ui.theme.SoreviaBlack
import com.example.ui.theme.SoreviaGlassBorder
import com.example.ui.theme.SoreviaSurfaceCard
import com.example.ui.theme.SoreviaTextPrimary
import com.example.ui.theme.SoreviaTextSecondary
import com.example.ui.theme.glassClickable
import com.example.ui.theme.liquidGlass
import com.example.ui.viewmodel.SoreviaUiState

@Composable
fun LibraryScreen(
    uiState: SoreviaUiState,
    onSelectSort: (SortOption) -> Unit,
    onCreatePlaylist: () -> Unit,
    onEditPlaylist: (Playlist) -> Unit,
    onOpenPlaylist: (Playlist) -> Unit,
    onOpenCollection: (CollectionType) -> Unit,
    onOpenAlbum: (Album) -> Unit = {},
    onOpenArtist: (Artist) -> Unit = {},
    onPlaySong: (Song, List<Song>) -> Unit,
    onShufflePlay: (List<Song>) -> Unit,
    onToggleSaveAlbum: (String) -> Unit,
    onToggleFollowArtist: (String) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onAddToPlaylist: (Song) -> Unit,
    onAddToQueue: (Song) -> Unit,
    onPlayNext: (Song) -> Unit = {},
    onDownloadSong: (Song) -> Unit = {},
    onDeleteDownload: (String) -> Unit = {},
    sortSongs: (List<Song>, SortOption) -> List<Song>,
    modifier: Modifier = Modifier
) {
    val hc = uiState.highContrastGlass
    val compact = uiState.compactLayout
    var sortMenuExpanded by remember { mutableStateOf(false) }

    val downloadedIds = remember(uiState.downloadedTracks) {
        uiState.downloadedTracks.map { it.song.id }.toSet()
    }
    val totalDownloadBytes = remember(uiState.downloadedTracks) {
        uiState.downloadedTracks.sumOf { it.fileSizeBytes.coerceAtLeast(0L) }
    }
    val totalUploadBytes = remember(uiState.uploadedTracks) {
        uiState.uploadedTracks.sumOf { it.fileSizeBytes.coerceAtLeast(0L) }
    }

    val sortedPlaylists = remember(uiState.userPlaylists, uiState.librarySort) {
        when (uiState.librarySort) {
            SortOption.RECENT -> uiState.userPlaylists.sortedByDescending { it.updatedAt }
            SortOption.TITLE_AZ -> uiState.userPlaylists.sortedBy { it.name.lowercase() }
            SortOption.ARTIST_AZ -> uiState.userPlaylists.sortedBy { it.name.lowercase() }
            SortOption.DURATION -> uiState.userPlaylists.sortedByDescending { it.songIds.size }
        }
    }

    val sortedFavorites = remember(uiState.favoriteSongs, uiState.librarySort) {
        sortSongs(uiState.favoriteSongs, uiState.librarySort)
    }
    val previewFavorites = remember(sortedFavorites) { sortedFavorites.take(4) }

    val totalCollectionItems = uiState.downloadedTracks.size +
        uiState.deviceLocalSongs.size +
        uiState.uploadedTracks.size

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .testTag("library_lazy_column"),
        contentPadding = PaddingValues(top = 14.dp, bottom = 164.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. Header Library
        item(key = "lib_header") {
            Header(
                title = "Library",
                subtitle = "${uiState.userPlaylists.size} Playlist • ${uiState.favoriteSongs.size} Favorit • $totalCollectionItems Audio",
                showBrandMark = false,
                trailingContent = {
                    Box {
                        Row(
                            modifier = Modifier
                                .liquidGlass(cornerRadius = 12.dp, highContrast = hc)
                                .glassClickable { sortMenuExpanded = true }
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                                .testTag("library_sort_button"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Sort, null, tint = SoreviaTextPrimary, modifier = Modifier.size(16.dp))
                            Text(uiState.librarySort.label, style = MaterialTheme.typography.labelSmall, color = SoreviaTextPrimary)
                        }
                        DropdownMenu(
                            expanded = sortMenuExpanded,
                            onDismissRequest = { sortMenuExpanded = false },
                            containerColor = SoreviaSurfaceCard
                        ) {
                            SortOption.entries.forEach { option ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = option.label,
                                            color = if (uiState.librarySort == option) SoreviaAccent else SoreviaTextSecondary
                                        )
                                    },
                                    onClick = {
                                        sortMenuExpanded = false
                                        onSelectSort(option)
                                    }
                                )
                            }
                        }
                    }
                }
            )
        }

        // 2. Playlist Section
        item(key = "lib_playlist_header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SectionTitle("Playlist (${sortedPlaylists.size})")
                Button(
                    onClick = onCreatePlaylist,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SoreviaAccent,
                        contentColor = SoreviaBlack
                    ),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier
                        .height(38.dp)
                        .testTag("library_create_playlist_btn")
                ) {
                    Icon(Icons.Rounded.Add, null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Buat Playlist", style = MaterialTheme.typography.labelMedium)
                }
            }
        }

        if (sortedPlaylists.isEmpty()) {
            item(key = "lib_playlist_empty") {
                Box(modifier = Modifier.padding(horizontal = 20.dp)) {
                    SoreviaBrandEmptyState(
                        title = "Belum ada playlist.",
                        message = "Mulai buat playlist pertamamu dan kumpulkan lagu favorit di sini.",
                        actionLabel = "Buat Playlist",
                        onActionClick = onCreatePlaylist,
                        actionTestTag = "library_empty_create_playlist_btn",
                        highContrast = hc
                    )
                }
            }
        } else {
            items(sortedPlaylists, key = { "user_pl_${it.id}" }) { pl ->
                PlaylistRowCard(
                    playlist = pl,
                    highContrast = hc,
                    onClick = { onOpenPlaylist(pl) },
                    onEditClick = { onEditPlaylist(pl) },
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
            }
        }

        if (uiState.popularPlaylists.isNotEmpty()) {
            item(key = "lib_editorial_playlists") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionTitle(
                        title = "Kurasi Publik SOREVIA",
                        modifier = Modifier.padding(horizontal = 20.dp)
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(uiState.popularPlaylists, key = { "pub_pl_${it.id}" }) { pl ->
                            Row(
                                modifier = Modifier
                                    .liquidGlass(cornerRadius = 16.dp, highContrast = hc)
                                    .glassClickable { onOpenPlaylist(pl) }
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = pl.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = SoreviaTextPrimary
                                )
                                Text(
                                    text = "${pl.songIds.size}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SoreviaTextSecondary,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(SoreviaAccentTint)
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // 3. Favorites Section (Migrated from bottom nav into Library)
        item(key = "lib_favorites_header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SectionTitle("Favorites (${sortedFavorites.size})")
                TextButton(
                    onClick = { onOpenCollection(CollectionType.FAVORITES) },
                    modifier = Modifier.testTag("library_open_favorites_btn")
                ) {
                    Text("Lihat Semua", color = SoreviaAccent, style = MaterialTheme.typography.labelMedium)
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        tint = SoreviaAccent,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        if (sortedFavorites.isEmpty()) {
            item(key = "lib_favorites_empty") {
                Box(modifier = Modifier.padding(horizontal = 20.dp)) {
                    SoreviaBrandEmptyState(
                        title = "Belum ada lagu favorit.",
                        message = "Lagu yang kamu tandai sebagai favorit akan muncul di sini.",
                        highContrast = hc
                    )
                }
            }
        } else {
            item(key = "lib_favorites_controls") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .liquidGlass(cornerRadius = 18.dp, strong = true, highContrast = hc)
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .liquidGlass(cornerRadius = 12.dp, strong = true, highContrast = hc),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Favorite, null, tint = SoreviaAccent, modifier = Modifier.size(20.dp))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${sortedFavorites.size} Lagu Favorit",
                            style = MaterialTheme.typography.titleSmall,
                            color = SoreviaTextPrimary
                        )
                        Text(
                            text = if (uiState.session.isSignedIn) "Tersinkron ke akun" else "Tersimpan lokal",
                            style = MaterialTheme.typography.bodySmall,
                            color = SoreviaTextSecondary
                        )
                    }
                    Button(
                        onClick = { onPlaySong(sortedFavorites.first(), sortedFavorites) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SoreviaAccent,
                            contentColor = SoreviaBlack
                        ),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier
                            .height(38.dp)
                            .testTag("library_favorites_play_btn")
                    ) {
                        Icon(Icons.Rounded.PlayArrow, null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(3.dp))
                        Text("Putar", style = MaterialTheme.typography.labelMedium)
                    }
                    OutlinedButton(
                        onClick = { onShufflePlay(sortedFavorites) },
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, SoreviaGlassBorder),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier
                            .height(38.dp)
                            .testTag("library_favorites_shuffle_btn")
                    ) {
                        Icon(Icons.Rounded.Shuffle, null, tint = SoreviaTextPrimary, modifier = Modifier.size(16.dp))
                    }
                }
            }

            items(previewFavorites, key = { "lib_fav_${it.id}" }) { song ->
                Box(modifier = Modifier.padding(horizontal = 20.dp)) {
                    SongCard(
                        song = song,
                        isCurrentSong = uiState.playerState.currentSong?.id == song.id,
                        isPlaying = uiState.playerState.isPlaying,
                        highContrast = hc,
                        compact = compact,
                        isDownloaded = downloadedIds.contains(song.id),
                        downloadProgress = uiState.downloadProgressMap[song.id],
                        onPlayClick = { onPlaySong(song, sortedFavorites) },
                        onFavoriteClick = { onToggleFavorite(song.id) },
                        onAddToPlaylistClick = { onAddToPlaylist(song) },
                        onAddToQueueClick = { onAddToQueue(song) },
                        onPlayNextClick = { onPlayNext(song) },
                        onDownloadClick = { onDownloadSong(song) },
                        onDeleteDownloadClick = { onDeleteDownload(song.id) }
                    )
                }
            }

            if (sortedFavorites.size > previewFavorites.size) {
                item(key = "lib_favorites_see_all") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                            .liquidGlass(cornerRadius = 14.dp, highContrast = hc)
                            .glassClickable { onOpenCollection(CollectionType.FAVORITES) }
                            .padding(horizontal = 14.dp, vertical = 12.dp)
                            .testTag("library_favorites_see_all_pill"),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Lihat semua ${sortedFavorites.size} lagu favorit",
                            style = MaterialTheme.typography.titleSmall,
                            color = SoreviaTextPrimary
                        )
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = SoreviaTextSecondary)
                    }
                }
            }
        }

        // 4. Koleksi Section (4 Core Collection Modules)
        item(key = "lib_koleksi_header") {
            SectionTitle("Koleksi", modifier = Modifier.padding(horizontal = 20.dp))
        }

        item(key = "lib_koleksi_downloads") {
            CollectionHubCard(
                icon = Icons.Rounded.DownloadDone,
                title = CollectionType.DOWNLOADS.title,
                description = CollectionType.DOWNLOADS.shortDescription,
                countText = if (totalDownloadBytes > 0L) {
                    "${uiState.downloadedTracks.size} lagu • ${formatFileSize(totalDownloadBytes)}"
                } else {
                    "${uiState.downloadedTracks.size} lagu"
                },
                highContrast = hc,
                testTag = "collection_card_downloads",
                onClick = { onOpenCollection(CollectionType.DOWNLOADS) },
                modifier = Modifier.padding(horizontal = 20.dp)
            )
        }

        item(key = "lib_koleksi_device_local") {
            CollectionHubCard(
                icon = Icons.Rounded.FolderOpen,
                title = CollectionType.DEVICE_LOCAL.title,
                description = CollectionType.DEVICE_LOCAL.shortDescription,
                countText = "${uiState.deviceLocalSongs.size} lagu",
                highContrast = hc,
                testTag = "collection_card_device_local",
                onClick = { onOpenCollection(CollectionType.DEVICE_LOCAL) },
                modifier = Modifier.padding(horizontal = 20.dp)
            )
        }

        item(key = "lib_koleksi_top50") {
            CollectionHubCard(
                icon = Icons.Rounded.Leaderboard,
                title = CollectionType.TOP_50.title,
                description = CollectionType.TOP_50.shortDescription,
                countText = "${uiState.top50Tracks.size} lagu",
                highContrast = hc,
                testTag = "collection_card_top_50",
                onClick = { onOpenCollection(CollectionType.TOP_50) },
                modifier = Modifier.padding(horizontal = 20.dp)
            )
        }

        item(key = "lib_koleksi_uploaded") {
            CollectionHubCard(
                icon = Icons.Rounded.AudioFile,
                title = CollectionType.UPLOADED.title,
                description = CollectionType.UPLOADED.shortDescription,
                countText = if (totalUploadBytes > 0L) {
                    "${uiState.uploadedTracks.size} lagu • ${formatFileSize(totalUploadBytes)}"
                } else {
                    "${uiState.uploadedTracks.size} lagu"
                },
                highContrast = hc,
                testTag = "collection_card_uploaded",
                onClick = { onOpenCollection(CollectionType.UPLOADED) },
                modifier = Modifier.padding(horizontal = 20.dp)
            )
        }

        // Secondary compact shelves for saved albums & followed artists (only shown if populated)
        if (uiState.savedAlbums.isNotEmpty()) {
            item(key = "lib_saved_albums") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionTitle(
                        title = "Album Tersimpan (${uiState.savedAlbums.size})",
                        modifier = Modifier.padding(horizontal = 20.dp)
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(uiState.savedAlbums, key = { "saved_alb_${it.id}" }) { album ->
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

        if (uiState.followedArtists.isNotEmpty()) {
            item(key = "lib_followed_artists") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionTitle(
                        title = "Artis Diikuti (${uiState.followedArtists.size})",
                        modifier = Modifier.padding(horizontal = 20.dp)
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(uiState.followedArtists, key = { "fol_art_${it.id}" }) { artist ->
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
}

@Composable
private fun CollectionHubCard(
    icon: ImageVector,
    title: String,
    description: String,
    countText: String,
    highContrast: Boolean,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .liquidGlass(cornerRadius = 18.dp, highContrast = highContrast)
            .glassClickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 14.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(46.dp)
                .liquidGlass(cornerRadius = 14.dp, strong = true, highContrast = highContrast),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = SoreviaAccent,
                modifier = Modifier.size(22.dp)
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = SoreviaTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = SoreviaTextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = countText,
            style = MaterialTheme.typography.labelSmall,
            color = SoreviaTextPrimary,
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(SoreviaAccentTint)
                .padding(horizontal = 8.dp, vertical = 4.dp)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = "Buka $title",
            tint = SoreviaTextSecondary,
            modifier = Modifier.size(20.dp)
        )
    }
}
