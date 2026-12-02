package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.gestures.detectVerticalDragGestures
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.data.model.DownloadProgressState
import com.example.data.model.Playlist
import com.example.data.model.PlaylistSortOption
import com.example.data.model.Song
import com.example.data.model.formatTotalDuration
import com.example.ui.theme.LiquidGlassAmbientBackdrop
import com.example.ui.theme.SoreviaAccent
import com.example.ui.theme.SoreviaBlack
import com.example.ui.theme.SoreviaGlassBorder
import com.example.ui.theme.SoreviaSurfaceCard
import com.example.ui.theme.SoreviaTextMuted
import com.example.ui.theme.SoreviaTextPrimary
import com.example.ui.theme.SoreviaTextSecondary
import com.example.ui.theme.glassClickable
import com.example.ui.theme.liquidGlass

@Composable
fun PlaylistDetailScreen(
    playlist: Playlist,
    songs: List<Song>,
    sortOption: PlaylistSortOption = PlaylistSortOption.CUSTOM,
    currentSongId: String?,
    isPlaying: Boolean,
    downloadedSongIds: Set<String> = emptySet(),
    downloadProgressMap: Map<String, DownloadProgressState> = emptyMap(),
    highContrast: Boolean,
    onBack: () -> Unit,
    onPlayAll: () -> Unit,
    onShuffleAll: () -> Unit = {},
    onPlaySong: (Int) -> Unit,
    onSelectSort: (PlaylistSortOption) -> Unit = {},
    onAddSongsClick: () -> Unit = {},
    onMoveTrack: (Int, Int) -> Unit = { _, _ -> },
    onToggleFavorite: (String) -> Unit,
    onAddToPlaylist: (Song) -> Unit,
    onAddToQueue: (Song) -> Unit,
    onPlayNext: (Song) -> Unit = {},
    onDownloadSong: ((Song) -> Unit)? = null,
    onDeleteDownload: ((String) -> Unit)? = null,
    onRemoveFromPlaylist: (String) -> Unit,
    onEditPlaylist: () -> Unit,
    onDeletePlaylist: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    var sortMenuExpanded by remember { mutableStateOf(false) }
    val totalDurationMs = remember(songs) { songs.sumOf { it.durationMs.coerceAtLeast(0L) } }
    val resolvedCover = playlist.coverUrl?.takeIf { it.isNotBlank() } ?: songs.firstOrNull()?.coverUrl
    val canReorder = !playlist.isEditorial && sortOption == PlaylistSortOption.CUSTOM

    Box(modifier = modifier.fillMaxSize()) {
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
                    onClick = onBack,
                    modifier = Modifier
                        .size(48.dp)
                        .liquidGlass(cornerRadius = 24.dp, highContrast = highContrast)
                        .testTag("playlist_detail_back")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Kembali",
                        tint = SoreviaTextPrimary
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = playlist.name,
                    style = MaterialTheme.typography.titleLarge,
                    color = SoreviaTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (!playlist.isEditorial) {
                    IconButton(
                        onClick = onEditPlaylist,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("playlist_detail_edit")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = "Ubah playlist",
                            tint = SoreviaTextPrimary
                        )
                    }
                    IconButton(
                        onClick = onDeletePlaylist,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("delete_playlist_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Hapus playlist",
                            tint = SoreviaTextSecondary
                        )
                    }
                }
            }

            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 164.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item(key = "playlist_hero") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .liquidGlass(cornerRadius = 22.dp, strong = true, highContrast = highContrast)
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            if (!resolvedCover.isNullOrBlank()) {
                                SongArtwork(
                                    coverUrl = resolvedCover,
                                    title = playlist.name,
                                    modifier = Modifier.size(72.dp),
                                    cornerRadius = 16.dp
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(72.dp)
                                        .liquidGlass(cornerRadius = 16.dp, strong = true, highContrast = highContrast),
                                    contentAlignment = Alignment.Center
                                ) {
                                    SoreviaLogoMark(size = 36.dp)
                                }
                            }

                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(
                                    text = when {
                                        playlist.isEditorial -> "PLAYLIST PUBLIK SOREVIA"
                                        playlist.isPublic -> "PLAYLIST PUBLIK"
                                        else -> "PLAYLIST PRIBADI"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SoreviaTextSecondary
                                )
                                Text(
                                    text = playlist.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = SoreviaTextPrimary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (totalDurationMs > 0L) {
                                        "${songs.size} lagu • ${formatTotalDuration(totalDurationMs)}"
                                    } else {
                                        "${songs.size} lagu"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SoreviaTextSecondary
                                )
                            }
                        }

                        if (playlist.description.isNotBlank()) {
                            Text(
                                text = playlist.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = SoreviaTextSecondary
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = onPlayAll,
                                enabled = songs.isNotEmpty(),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = SoreviaAccent,
                                    contentColor = SoreviaBlack
                                ),
                                shape = RoundedCornerShape(14.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(46.dp)
                                    .testTag("playlist_play_all_button")
                            ) {
                                Icon(Icons.Rounded.PlayArrow, null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Putar", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            OutlinedButton(
                                onClick = onShuffleAll,
                                enabled = songs.isNotEmpty(),
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, SoreviaGlassBorder),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(46.dp)
                                    .testTag("playlist_shuffle_button")
                            ) {
                                Icon(Icons.Rounded.Shuffle, null, tint = SoreviaTextPrimary, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Acak", color = SoreviaTextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            if (!playlist.isEditorial) {
                                OutlinedButton(
                                    onClick = onAddSongsClick,
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.dp, SoreviaGlassBorder),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(46.dp)
                                        .testTag("playlist_add_songs_button")
                                ) {
                                    Icon(Icons.Rounded.Add, null, tint = SoreviaAccent, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Tambah Lagu", color = SoreviaTextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }

                if (songs.isNotEmpty()) {
                    item(key = "playlist_sort_bar") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp, bottom = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Daftar Lagu (${songs.size})",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = SoreviaTextPrimary
                                )
                                if (canReorder && songs.size > 1) {
                                    Text(
                                        text = "Geser pegangan atau ketuk panah untuk atur urutan",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SoreviaTextMuted
                                    )
                                }
                            }
                            Box {
                                Row(
                                    modifier = Modifier
                                        .liquidGlass(cornerRadius = 12.dp, highContrast = highContrast)
                                        .glassClickable { sortMenuExpanded = true }
                                        .padding(horizontal = 12.dp, vertical = 8.dp)
                                        .testTag("playlist_sort_button"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(Icons.AutoMirrored.Rounded.Sort, null, tint = SoreviaTextPrimary, modifier = Modifier.size(16.dp))
                                    Text(sortOption.label, style = MaterialTheme.typography.labelSmall, color = SoreviaTextPrimary)
                                }
                                DropdownMenu(
                                    expanded = sortMenuExpanded,
                                    onDismissRequest = { sortMenuExpanded = false },
                                    containerColor = SoreviaSurfaceCard
                                ) {
                                    PlaylistSortOption.entries.forEach { option ->
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    text = option.label,
                                                    color = if (sortOption == option) SoreviaAccent else SoreviaTextSecondary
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
                    }

                    itemsIndexed(songs, key = { _, song -> song.id }) { idx, song ->
                        val latestIdx by rememberUpdatedState(idx)
                        val latestCount by rememberUpdatedState(songs.size)
                        var dragOffsetY by remember(song.id) { mutableFloatStateOf(0f) }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .zIndex(if (dragOffsetY != 0f) 1f else 0f)
                                .graphicsLayer { translationY = dragOffsetY },
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (canReorder && songs.size > 1) {
                                CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides 32.dp) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(width = 22.dp, height = 56.dp)
                                                .pointerInput(song.id) {
                                                    detectVerticalDragGestures(
                                                        onDragEnd = { dragOffsetY = 0f },
                                                        onDragCancel = { dragOffsetY = 0f },
                                                        onVerticalDrag = { _, dragAmount ->
                                                            dragOffsetY += dragAmount
                                                            val threshold = 76f
                                                            val cur = latestIdx
                                                            if (dragOffsetY > threshold && cur < latestCount - 1) {
                                                                onMoveTrack(cur, cur + 1)
                                                                dragOffsetY -= threshold
                                                            } else if (dragOffsetY < -threshold && cur > 0) {
                                                                onMoveTrack(cur, cur - 1)
                                                                dragOffsetY += threshold
                                                            }
                                                        }
                                                    )
                                                },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.DragHandle,
                                                contentDescription = "Geser urutan lagu",
                                                tint = SoreviaTextSecondary,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            IconButton(
                                                onClick = { onMoveTrack(idx, idx - 1) },
                                                enabled = idx > 0,
                                                modifier = Modifier
                                                    .size(32.dp)
                                                    .testTag("playlist_move_up_${song.id}")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.KeyboardArrowUp,
                                                    contentDescription = "Naikkan urutan",
                                                    tint = if (idx > 0) SoreviaTextPrimary else SoreviaTextMuted.copy(alpha = 0.35f),
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                            IconButton(
                                                onClick = { onMoveTrack(idx, idx + 1) },
                                                enabled = idx < songs.lastIndex,
                                                modifier = Modifier
                                                    .size(32.dp)
                                                    .testTag("playlist_move_down_${song.id}")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.KeyboardArrowDown,
                                                    contentDescription = "Turunkan urutan",
                                                    tint = if (idx < songs.lastIndex) SoreviaTextPrimary else SoreviaTextMuted.copy(alpha = 0.35f),
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            Box(modifier = Modifier.weight(1f)) {
                                SongCard(
                                    song = song,
                                    isCurrentSong = song.id == currentSongId,
                                    isPlaying = isPlaying,
                                    highContrast = highContrast,
                                    isDownloaded = downloadedSongIds.contains(song.id),
                                    downloadProgress = downloadProgressMap[song.id],
                                    onPlayClick = { onPlaySong(idx) },
                                    onFavoriteClick = { onToggleFavorite(song.id) },
                                    onAddToPlaylistClick = { onAddToPlaylist(song) },
                                    onAddToQueueClick = { onAddToQueue(song) },
                                    onPlayNextClick = { onPlayNext(song) },
                                    onDownloadClick = onDownloadSong?.let { cb -> { cb(song) } },
                                    onDeleteDownloadClick = onDeleteDownload?.let { cb -> { cb(song.id) } },
                                    extraActionLabel = if (!playlist.isEditorial) "Hapus dari Playlist" else null,
                                    onExtraActionClick = if (!playlist.isEditorial) {
                                        { onRemoveFromPlaylist(song.id) }
                                    } else null
                                )
                            }
                        }
                    }
                } else {
                    item(key = "playlist_empty") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 12.dp)
                        ) {
                            SoreviaBrandEmptyState(
                                title = "Playlist masih kosong.",
                                message = "Tambahkan lagu dari koleksimu atau pencarian musik untuk mulai mendengarkan.",
                                actionLabel = if (!playlist.isEditorial) "Tambah Lagu" else null,
                                onActionClick = if (!playlist.isEditorial) onAddSongsClick else null,
                                actionTestTag = "playlist_empty_add_songs_button",
                                highContrast = highContrast
                            )
                        }
                    }
                }
            }
        }
    }
}
