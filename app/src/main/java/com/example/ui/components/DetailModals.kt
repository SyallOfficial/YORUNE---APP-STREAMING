package com.example.ui.components

import androidx.activity.compose.BackHandler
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.model.Album
import com.example.data.model.Song
import com.example.ui.screens.SectionTitle
import com.example.ui.theme.LiquidGlassAmbientBackdrop
import com.example.ui.theme.SoreviaAccent
import com.example.ui.theme.SoreviaBlack
import com.example.ui.theme.SoreviaGlassBorder
import com.example.ui.theme.SoreviaGlassStrong
import com.example.ui.theme.SoreviaTextPrimary
import com.example.ui.theme.SoreviaTextSecondary
import com.example.ui.theme.liquidGlass
import com.example.ui.viewmodel.AlbumDetailUiState
import com.example.ui.viewmodel.ArtistDetailUiState

@Composable
fun ArtistDetailModal(
    state: ArtistDetailUiState,
    currentSongId: String?,
    isPlaying: Boolean,
    followedArtists: Set<String>,
    savedAlbums: Set<String>,
    highContrast: Boolean,
    compact: Boolean,
    onDismiss: () -> Unit,
    onRetry: () -> Unit,
    onToggleFollow: (String) -> Unit,
    onToggleSaveAlbum: (String) -> Unit,
    onPlaySong: (Song, List<Song>) -> Unit,
    onOpenAlbum: (Album) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onAddToPlaylist: (Song) -> Unit,
    onAddToQueue: (Song) -> Unit,
    onPlayNext: (Song) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onDismiss)

    val artist = state.detail?.artist ?: state.artist
    val isFollowed = artist.isFollowed || followedArtists.contains(artist.name)
    val songs = state.detail?.topSongs.orEmpty()
    val albums = state.detail?.topAlbums.orEmpty().map { alb ->
        alb.copy(isSaved = alb.isSaved || savedAlbums.contains(alb.title))
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("artist_detail_modal")
    ) {
        LiquidGlassAmbientBackdrop()
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(48.dp)
                        .liquidGlass(cornerRadius = 24.dp, highContrast = highContrast)
                        .testTag("artist_detail_back")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Kembali",
                        tint = SoreviaTextPrimary
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = artist.name,
                    style = MaterialTheme.typography.titleLarge,
                    color = SoreviaTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = 8.dp, bottom = 164.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                            .liquidGlass(cornerRadius = 22.dp, strong = true, highContrast = highContrast)
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(76.dp)
                                .clip(CircleShape)
                                .liquidGlass(cornerRadius = 38.dp, strong = true, highContrast = highContrast),
                            contentAlignment = Alignment.Center
                        ) {
                            if (!artist.imageUrl.isNullOrBlank()) {
                                AsyncImage(
                                    model = artist.imageUrl,
                                    contentDescription = artist.name,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(CircleShape)
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Person,
                                    contentDescription = artist.name,
                                    tint = SoreviaTextPrimary,
                                    modifier = Modifier.size(34.dp)
                                )
                            }
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "ARTIS",
                                style = MaterialTheme.typography.labelSmall,
                                color = SoreviaTextSecondary
                            )
                            Text(
                                text = artist.name,
                                style = MaterialTheme.typography.titleLarge,
                                color = SoreviaTextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = artist.bio.ifBlank { artist.genre },
                                style = MaterialTheme.typography.bodySmall,
                                color = SoreviaTextSecondary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { songs.firstOrNull()?.let { onPlaySong(it, songs) } },
                                    enabled = songs.isNotEmpty(),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = SoreviaAccent,
                                        contentColor = SoreviaBlack
                                    ),
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                    modifier = Modifier.testTag("artist_detail_play_all")
                                ) {
                                    Icon(Icons.Rounded.PlayArrow, null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Putar", style = MaterialTheme.typography.labelMedium)
                                }
                                OutlinedButton(
                                    onClick = { onToggleFollow(artist.name) },
                                    shape = RoundedCornerShape(12.dp),
                                    border = androidx.compose.foundation.BorderStroke(1.dp, SoreviaGlassBorder),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                    modifier = Modifier.testTag("artist_detail_follow_btn")
                                ) {
                                    Text(
                                        text = if (isFollowed) "Diikuti" else "Ikuti",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (isFollowed) SoreviaAccent else SoreviaTextPrimary
                                    )
                                }
                            }
                        }
                    }
                }

                if (state.isLoading) {
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 36.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(color = SoreviaAccent, strokeWidth = 2.5.dp)
                            Text(
                                text = "Memuat lagu & album artis...",
                                style = MaterialTheme.typography.bodySmall,
                                color = SoreviaTextSecondary
                            )
                        }
                    }
                } else if (!state.errorMessage.isNullOrBlank() && songs.isEmpty() && albums.isEmpty()) {
                    item {
                        Box(modifier = Modifier.padding(horizontal = 20.dp)) {
                            EmptyState(
                                title = "Gagal memuat detail artis",
                                message = state.errorMessage,
                                icon = Icons.Rounded.ErrorOutline,
                                actionLabel = "Coba Lagi",
                                onActionClick = onRetry,
                                highContrast = highContrast
                            )
                        }
                    }
                } else {
                    if (albums.isNotEmpty()) {
                        item {
                            Column {
                                SectionTitle("Album & Single (${albums.size})", modifier = Modifier.padding(horizontal = 20.dp))
                                Spacer(modifier = Modifier.height(10.dp))
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 20.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    items(albums, key = { "art_alb_${it.id}" }) { album ->
                                        AlbumCard(
                                            album = album,
                                            highContrast = highContrast,
                                            onPlayClick = { onOpenAlbum(album) },
                                            onToggleSave = { onToggleSaveAlbum(album.title) }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (songs.isNotEmpty()) {
                        item {
                            SectionTitle("Lagu Populer (${songs.size})", modifier = Modifier.padding(horizontal = 20.dp))
                        }
                        items(songs, key = { "art_song_${it.id}" }) { song ->
                            Box(modifier = Modifier.padding(horizontal = 20.dp)) {
                                SongCard(
                                    song = song,
                                    isCurrentSong = song.id == currentSongId,
                                    isPlaying = isPlaying,
                                    highContrast = highContrast,
                                    compact = compact,
                                    onPlayClick = { onPlaySong(song, songs) },
                                    onFavoriteClick = { onToggleFavorite(song.id) },
                                    onAddToPlaylistClick = { onAddToPlaylist(song) },
                                    onAddToQueueClick = { onAddToQueue(song) },
                                    onPlayNextClick = { onPlayNext(song) }
                                )
                            }
                        }
                    } else {
                        item {
                            Box(modifier = Modifier.padding(horizontal = 20.dp)) {
                                EmptyState(
                                    title = "Belum ada daftar lagu",
                                    message = "Artis ini belum memiliki daftar lagu yang dapat dimuat.",
                                    highContrast = highContrast
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AlbumDetailModal(
    state: AlbumDetailUiState,
    currentSongId: String?,
    isPlaying: Boolean,
    savedAlbums: Set<String>,
    highContrast: Boolean,
    compact: Boolean,
    onDismiss: () -> Unit,
    onRetry: () -> Unit,
    onToggleSaveAlbum: (String) -> Unit,
    onPlaySong: (Song, List<Song>) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onAddToPlaylist: (Song) -> Unit,
    onAddToQueue: (Song) -> Unit,
    onPlayNext: (Song) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onDismiss)

    val album = state.detail?.album ?: state.album
    val isSaved = album.isSaved || savedAlbums.contains(album.title)
    val songs = state.detail?.songs.orEmpty()
    val subtitle = state.detail?.description?.takeIf { it.isNotBlank() }
        ?: "${album.artistName} • ${album.releaseYear}"

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("album_detail_modal")
    ) {
        LiquidGlassAmbientBackdrop()
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(48.dp)
                        .liquidGlass(cornerRadius = 24.dp, highContrast = highContrast)
                        .testTag("album_detail_back")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Kembali",
                        tint = SoreviaTextPrimary
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = album.title,
                    style = MaterialTheme.typography.titleLarge,
                    color = SoreviaTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = onRetry,
                    modifier = Modifier.size(44.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Muat ulang album",
                        tint = SoreviaTextSecondary
                    )
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = 8.dp, bottom = 164.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                            .liquidGlass(cornerRadius = 22.dp, strong = true, highContrast = highContrast)
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        SongArtwork(
                            coverUrl = album.coverUrl,
                            title = album.title,
                            modifier = Modifier.size(86.dp),
                            cornerRadius = 16.dp
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "ALBUM",
                                style = MaterialTheme.typography.labelSmall,
                                color = SoreviaTextSecondary
                            )
                            Text(
                                text = album.title,
                                style = MaterialTheme.typography.titleLarge,
                                color = SoreviaTextPrimary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = SoreviaTextSecondary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Button(
                                    onClick = { songs.firstOrNull()?.let { onPlaySong(it, songs) } },
                                    enabled = songs.isNotEmpty(),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = SoreviaAccent,
                                        contentColor = SoreviaBlack
                                    ),
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                    modifier = Modifier.testTag("album_detail_play_all")
                                ) {
                                    Icon(Icons.Rounded.PlayArrow, null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Putar Semua", style = MaterialTheme.typography.labelMedium)
                                }
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(SoreviaGlassStrong)
                                        .testTag("album_detail_save_btn"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    IconButton(onClick = { onToggleSaveAlbum(album.title) }) {
                                        Icon(
                                            imageVector = if (isSaved) Icons.Rounded.Bookmark else Icons.Outlined.BookmarkBorder,
                                            contentDescription = if (isSaved) "Hapus dari koleksi" else "Simpan album",
                                            tint = if (isSaved) SoreviaAccent else SoreviaTextPrimary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (state.isLoading) {
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 36.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(color = SoreviaAccent, strokeWidth = 2.5.dp)
                            Text(
                                text = "Memuat daftar lagu album...",
                                style = MaterialTheme.typography.bodySmall,
                                color = SoreviaTextSecondary
                            )
                        }
                    }
                } else if (!state.errorMessage.isNullOrBlank() && songs.isEmpty()) {
                    item {
                        Box(modifier = Modifier.padding(horizontal = 20.dp)) {
                            EmptyState(
                                title = "Gagal memuat album",
                                message = state.errorMessage,
                                icon = Icons.Rounded.ErrorOutline,
                                actionLabel = "Coba Lagi",
                                onActionClick = onRetry,
                                highContrast = highContrast
                            )
                        }
                    }
                } else if (songs.isEmpty()) {
                    item {
                        Box(modifier = Modifier.padding(horizontal = 20.dp)) {
                            EmptyState(
                                title = "Daftar lagu kosong",
                                message = "Album ini belum memiliki lagu yang tersedia untuk diputar.",
                                highContrast = highContrast
                            )
                        }
                    }
                } else {
                    item {
                        SectionTitle("Daftar Lagu (${songs.size})", modifier = Modifier.padding(horizontal = 20.dp))
                    }
                    items(songs, key = { "alb_song_${it.id}" }) { song ->
                        Box(modifier = Modifier.padding(horizontal = 20.dp)) {
                            SongCard(
                                song = song,
                                isCurrentSong = song.id == currentSongId,
                                isPlaying = isPlaying,
                                highContrast = highContrast,
                                compact = compact,
                                onPlayClick = { onPlaySong(song, songs) },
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
