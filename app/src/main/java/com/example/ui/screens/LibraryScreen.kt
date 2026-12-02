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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.Album
import com.example.data.model.Artist
import com.example.data.model.LibraryFilter
import com.example.data.model.Playlist
import com.example.data.model.Song
import com.example.data.model.SortOption
import com.example.ui.components.AlbumCard
import com.example.ui.components.ArtistCard
import com.example.ui.components.EmptyState
import com.example.ui.components.Header
import com.example.ui.components.PlaylistRowCard
import com.example.ui.components.SongCard
import com.example.ui.theme.SoreviaAccent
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
    onSelectFilter: (LibraryFilter) -> Unit,
    onSelectSort: (SortOption) -> Unit,
    onImportLocalMusic: () -> Unit,
    onCreatePlaylist: () -> Unit,
    onEditPlaylist: (Playlist) -> Unit,
    onOpenPlaylist: (Playlist) -> Unit,
    onOpenAlbum: (Album) -> Unit = {},
    onOpenArtist: (Artist) -> Unit = {},
    onPlaySong: (Song, List<Song>) -> Unit,
    onToggleSaveAlbum: (String) -> Unit,
    onToggleFollowArtist: (String) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onAddToPlaylist: (Song) -> Unit,
    onAddToQueue: (Song) -> Unit,
    onPlayNext: (Song) -> Unit = {},
    sortSongs: (List<Song>, SortOption) -> List<Song>,
    modifier: Modifier = Modifier
) {
    val hc = uiState.highContrastGlass
    val compact = uiState.compactLayout
    var sortMenuExpanded by remember { mutableStateOf(false) }

    val sortedPlaylists = remember(uiState.userPlaylists, uiState.librarySort) {
        when (uiState.librarySort) {
            SortOption.RECENT -> uiState.userPlaylists
            SortOption.TITLE_AZ -> uiState.userPlaylists.sortedBy { it.name.lowercase() }
            SortOption.ARTIST_AZ -> uiState.userPlaylists.sortedBy { it.name.lowercase() }
            SortOption.DURATION -> uiState.userPlaylists.sortedByDescending { it.songIds.size }
        }
    }
    val sortedLocal = remember(uiState.localSongs, uiState.librarySort) {
        sortSongs(uiState.localSongs, uiState.librarySort)
    }
    val sortedLiked = remember(uiState.favoriteSongs, uiState.librarySort) {
        sortSongs(uiState.favoriteSongs, uiState.librarySort)
    }
    val sortedRecent = remember(uiState.recentlyPlayed, uiState.librarySort) {
        sortSongs(uiState.recentlyPlayed, uiState.librarySort)
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(top = 14.dp, bottom = 164.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Header(
                title = "Library",
                subtitle = "${uiState.userPlaylists.size} Playlist • ${uiState.favoriteSongs.size} Favorit • ${uiState.localSongs.size} Lokal",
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

        // Primary Actions
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onCreatePlaylist,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SoreviaAccent,
                        contentColor = SoreviaBlack
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("library_create_playlist_btn")
                ) {
                    Icon(Icons.Rounded.Add, null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Playlist Baru", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                OutlinedButton(
                    onClick = onImportLocalMusic,
                    shape = RoundedCornerShape(14.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, SoreviaGlassBorder),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("library_import_local_btn")
                ) {
                    Icon(Icons.Rounded.FolderOpen, null, tint = SoreviaTextPrimary, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Musik Lokal", color = SoreviaTextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }

        // Filter Chips
        item {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(LibraryFilter.entries) { filter ->
                    val selected = uiState.libraryFilter == filter
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(13.dp))
                            .then(
                                if (selected) Modifier.background(SoreviaAccent)
                                else Modifier.liquidGlass(cornerRadius = 13.dp, highContrast = hc)
                            )
                            .glassClickable { onSelectFilter(filter) }
                            .padding(horizontal = 14.dp, vertical = 9.dp)
                            .testTag("library_tab_${filter.name.lowercase()}")
                    ) {
                        Text(
                            text = filter.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) SoreviaBlack else SoreviaTextSecondary
                        )
                    }
                }
            }
        }

        val showAll = uiState.libraryFilter == LibraryFilter.ALL

        // My Playlists
        if (showAll || uiState.libraryFilter == LibraryFilter.PLAYLISTS) {
            item {
                SectionTitle("My Playlists (${sortedPlaylists.size})", modifier = Modifier.padding(horizontal = 20.dp))
            }
            if (sortedPlaylists.isEmpty()) {
                item {
                    Box(modifier = Modifier.padding(horizontal = 20.dp)) {
                        EmptyState(
                            title = "Belum ada playlist pribadi",
                            message = "Buat playlist pertama Anda untuk mengelompokkan lagu.",
                            actionLabel = "Buat Playlist",
                            onActionClick = onCreatePlaylist,
                            highContrast = hc
                        )
                    }
                }
            } else {
                items(sortedPlaylists, key = { it.id }) { pl ->
                    PlaylistRowCard(
                        playlist = pl,
                        highContrast = hc,
                        onClick = { onOpenPlaylist(pl) },
                        onEditClick = { onEditPlaylist(pl) },
                        modifier = Modifier.padding(horizontal = 20.dp)
                    )
                }
            }

            if (uiState.libraryFilter == LibraryFilter.PLAYLISTS && uiState.popularPlaylists.isNotEmpty()) {
                item {
                    SectionTitle("Playlist Publik Sorevia", modifier = Modifier.padding(horizontal = 20.dp))
                }
                items(uiState.popularPlaylists, key = { it.id }) { pl ->
                    PlaylistRowCard(
                        playlist = pl,
                        highContrast = hc,
                        onClick = { onOpenPlaylist(pl) },
                        modifier = Modifier.padding(horizontal = 20.dp)
                    )
                }
            }
        }

        // Liked Songs
        if (showAll || uiState.libraryFilter == LibraryFilter.LIKED) {
            if (!showAll || sortedLiked.isNotEmpty()) {
                item {
                    SectionTitle("Liked Songs (${sortedLiked.size})", modifier = Modifier.padding(horizontal = 20.dp))
                }
                if (sortedLiked.isEmpty()) {
                    item {
                        Box(modifier = Modifier.padding(horizontal = 20.dp)) {
                            EmptyState(
                                title = "Belum ada lagu disukai",
                                message = "Ketuk ikon hati pada lagu mana pun untuk menyimpannya.",
                                highContrast = hc
                            )
                        }
                    }
                } else {
                    items(sortedLiked, key = { "lib_liked_${it.id}" }) { song ->
                        Box(modifier = Modifier.padding(horizontal = 20.dp)) {
                            SongCard(
                                song = song,
                                isCurrentSong = uiState.playerState.currentSong?.id == song.id,
                                isPlaying = uiState.playerState.isPlaying,
                                highContrast = hc,
                                compact = compact,
                                onPlayClick = { onPlaySong(song, sortedLiked) },
                                onFavoriteClick = { onToggleFavorite(song.id) },
                                onAddToPlaylistClick = { onAddToPlaylist(song) },
                                onAddToQueueClick = { onAddToQueue(song) },
                                onPlayNextClick = { onPlayNext(song) }
                            )
                        }
                    }
                }
            }
        }

        // Saved Albums
        if (showAll || uiState.libraryFilter == LibraryFilter.ALBUMS) {
            val albumsToShow = if (uiState.libraryFilter == LibraryFilter.ALBUMS) uiState.savedAlbums else uiState.savedAlbums
            if (!showAll || albumsToShow.isNotEmpty()) {
                item {
                    SectionTitle("Saved Albums (${albumsToShow.size})", modifier = Modifier.padding(horizontal = 20.dp))
                }
                if (albumsToShow.isEmpty()) {
                    item {
                        Box(modifier = Modifier.padding(horizontal = 20.dp)) {
                            EmptyState(
                                title = "Belum ada album tersimpan",
                                message = "Ketuk ikon bookmark pada album di Beranda atau Explore.",
                                icon = Icons.Rounded.Album,
                                highContrast = hc
                            )
                        }
                    }
                } else {
                    item {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(albumsToShow, key = { "saved_alb_${it.id}" }) { album ->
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

        // Followed Artists
        if (showAll || uiState.libraryFilter == LibraryFilter.ARTISTS) {
            val followed = uiState.followedArtists
            if (!showAll || followed.isNotEmpty()) {
                item {
                    SectionTitle("Followed Artists (${followed.size})", modifier = Modifier.padding(horizontal = 20.dp))
                }
                if (followed.isEmpty()) {
                    item {
                        Box(modifier = Modifier.padding(horizontal = 20.dp)) {
                            EmptyState(
                                title = "Belum ada artis diikuti",
                                message = "Ketuk tombol 'Ikuti' pada kartu artis di halaman Explore.",
                                icon = Icons.Rounded.Person,
                                highContrast = hc
                            )
                        }
                    }
                } else {
                    item {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(followed, key = { "fol_art_${it.id}" }) { artist ->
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

        // Local Music
        if (showAll || uiState.libraryFilter == LibraryFilter.LOCAL) {
            item {
                SectionTitle("Local Music (${sortedLocal.size})", modifier = Modifier.padding(horizontal = 20.dp))
            }
            if (sortedLocal.isEmpty()) {
                item {
                    Box(modifier = Modifier.padding(horizontal = 20.dp)) {
                        EmptyState(
                            title = "Belum ada file musik lokal",
                            message = "Pilih MP3, WAV, M4A, AAC, atau FLAC langsung dari penyimpanan perangkat.",
                            icon = Icons.Rounded.AudioFile,
                            actionLabel = "Impor Audio Lokal",
                            onActionClick = onImportLocalMusic,
                            highContrast = hc
                        )
                    }
                }
            } else {
                items(sortedLocal, key = { "loc_${it.id}" }) { song ->
                    Box(modifier = Modifier.padding(horizontal = 20.dp)) {
                        SongCard(
                            song = song,
                            isCurrentSong = uiState.playerState.currentSong?.id == song.id,
                            isPlaying = uiState.playerState.isPlaying,
                            highContrast = hc,
                            compact = compact,
                            onPlayClick = { onPlaySong(song, sortedLocal) },
                            onFavoriteClick = { onToggleFavorite(song.id) },
                            onAddToPlaylistClick = { onAddToPlaylist(song) },
                            onAddToQueueClick = { onAddToQueue(song) },
                            onPlayNextClick = { onPlayNext(song) }
                        )
                    }
                }
            }
        }

        // Recently Played
        if (showAll || uiState.libraryFilter == LibraryFilter.HISTORY) {
            if (!showAll || sortedRecent.isNotEmpty()) {
                item {
                    SectionTitle("Recently Played (${sortedRecent.size})", modifier = Modifier.padding(horizontal = 20.dp))
                }
                if (sortedRecent.isEmpty()) {
                    item {
                        Box(modifier = Modifier.padding(horizontal = 20.dp)) {
                            EmptyState(
                                title = "Riwayat pemutaran masih kosong",
                                message = "Putar lagu pertama Anda untuk mencatat riwayat di sini.",
                                highContrast = hc
                            )
                        }
                    }
                } else {
                    items(sortedRecent, key = { "hist_${it.id}" }) { song ->
                        Box(modifier = Modifier.padding(horizontal = 20.dp)) {
                            SongCard(
                                song = song,
                                isCurrentSong = uiState.playerState.currentSong?.id == song.id,
                                isPlaying = uiState.playerState.isPlaying,
                                highContrast = hc,
                                compact = compact,
                                onPlayClick = { onPlaySong(song, sortedRecent) },
                                onFavoriteClick = { onToggleFavorite(song.id) },
                                onAddToPlaylistClick = { onAddToPlaylist(song) },
                                onAddToQueueClick = { onAddToQueue(song) },
                                onPlayNextClick = { onPlayNext(song) }
                            )
                        }
                    }
                }
            }
        }
    }
}
