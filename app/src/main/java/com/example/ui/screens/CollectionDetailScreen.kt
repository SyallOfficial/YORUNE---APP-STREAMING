package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Leaderboard
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.CollectionType
import com.example.data.model.Song
import com.example.data.model.SortOption
import com.example.data.model.TopTrackEntry
import com.example.data.model.UploadedTrackEntry
import com.example.data.model.formatFileSize
import com.example.ui.components.SongCard
import com.example.ui.components.SoreviaBrandEmptyState
import com.example.ui.theme.LiquidGlassAmbientBackdrop
import com.example.ui.theme.SoreviaAccent
import com.example.ui.theme.SoreviaAccentTint
import com.example.ui.theme.SoreviaBlack
import com.example.ui.theme.SoreviaGlassBorder
import com.example.ui.theme.SoreviaSurfaceCard
import com.example.ui.theme.SoreviaTextMuted
import com.example.ui.theme.SoreviaTextPrimary
import com.example.ui.theme.SoreviaTextSecondary
import com.example.ui.theme.glassClickable
import com.example.ui.theme.liquidGlass
import com.example.ui.viewmodel.SoreviaUiState

@Composable
fun CollectionDetailScreen(
    collectionType: CollectionType,
    uiState: SoreviaUiState,
    sortSongs: (List<Song>, SortOption) -> List<Song>,
    onBack: () -> Unit,
    onSelectSort: (SortOption) -> Unit,
    onPlaySong: (Song, List<Song>) -> Unit,
    onShufflePlay: (List<Song>) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onAddToPlaylist: (Song) -> Unit,
    onAddToQueue: (Song) -> Unit,
    onPlayNext: (Song) -> Unit = {},
    onDownloadSong: (Song) -> Unit = {},
    onDeleteDownload: (String) -> Unit = {},
    onPickDeviceAudioFiles: () -> Unit = {},
    onPickDeviceAudioFolder: () -> Unit = {},
    onScanDeviceMediaStore: () -> Unit = {},
    onUploadAudioFiles: () -> Unit = {},
    onEditUploadedTrack: (UploadedTrackEntry) -> Unit = {},
    onDeleteUploadedTrack: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val hc = uiState.highContrastGlass
    val compact = uiState.compactLayout
    val sort = uiState.collectionSort
    var sortMenuExpanded by remember { mutableStateOf(false) }

    val downloadedIds = remember(uiState.downloadedTracks) {
        uiState.downloadedTracks.map { it.song.id }.toSet()
    }

    val sortedFavorites = remember(uiState.favoriteSongs, sort) {
        sortSongs(uiState.favoriteSongs, sort)
    }

    val sortedDownloads = remember(uiState.downloadedTracks, sort) {
        when (sort) {
            SortOption.RECENT -> uiState.downloadedTracks.sortedByDescending { it.downloadedAt }
            SortOption.TITLE_AZ -> uiState.downloadedTracks.sortedBy { it.song.title.lowercase() }
            SortOption.ARTIST_AZ -> uiState.downloadedTracks.sortedBy { it.song.artistName.lowercase() }
            SortOption.DURATION -> uiState.downloadedTracks.sortedByDescending { it.song.durationMs }
        }
    }
    val downloadSongs = remember(sortedDownloads) { sortedDownloads.map { it.song } }
    val totalDownloadBytes = remember(uiState.downloadedTracks) {
        uiState.downloadedTracks.sumOf { it.fileSizeBytes.coerceAtLeast(0L) }
    }

    val sortedDeviceSongs = remember(uiState.deviceLocalSongs, sort) {
        sortSongs(uiState.deviceLocalSongs, sort)
    }

    val sortedTop50: List<TopTrackEntry> = remember(uiState.top50Tracks, sort) {
        when (sort) {
            SortOption.RECENT -> uiState.top50Tracks.sortedBy { it.rank }
            SortOption.TITLE_AZ -> uiState.top50Tracks.sortedBy { it.song.title.lowercase() }
            SortOption.ARTIST_AZ -> uiState.top50Tracks.sortedBy { it.song.artistName.lowercase() }
            SortOption.DURATION -> uiState.top50Tracks.sortedByDescending { it.song.durationMs }
        }
    }
    val top50Songs = remember(sortedTop50) { sortedTop50.map { it.song } }

    val sortedUploads = remember(uiState.uploadedTracks, sort) {
        when (sort) {
            SortOption.RECENT -> uiState.uploadedTracks.sortedByDescending { it.importedAt }
            SortOption.TITLE_AZ -> uiState.uploadedTracks.sortedBy { it.song.title.lowercase() }
            SortOption.ARTIST_AZ -> uiState.uploadedTracks.sortedBy { it.song.artistName.lowercase() }
            SortOption.DURATION -> uiState.uploadedTracks.sortedByDescending { it.song.durationMs }
        }
    }
    val uploadedSongs = remember(sortedUploads) { sortedUploads.map { it.song } }
    val totalUploadBytes = remember(uiState.uploadedTracks) {
        uiState.uploadedTracks.sumOf { it.fileSizeBytes.coerceAtLeast(0L) }
    }

    val activeQueue: List<Song> = when (collectionType) {
        CollectionType.FAVORITES -> sortedFavorites
        CollectionType.DOWNLOADS -> downloadSongs
        CollectionType.DEVICE_LOCAL -> sortedDeviceSongs
        CollectionType.TOP_50 -> top50Songs
        CollectionType.UPLOADED -> uploadedSongs
    }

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
                        .liquidGlass(cornerRadius = 24.dp, highContrast = hc)
                        .testTag("collection_detail_back")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Kembali ke Library",
                        tint = SoreviaTextPrimary
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = collectionType.title,
                    style = MaterialTheme.typography.titleLarge,
                    color = SoreviaTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Box {
                    Row(
                        modifier = Modifier
                            .liquidGlass(cornerRadius = 12.dp, highContrast = hc)
                            .glassClickable { sortMenuExpanded = true }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                            .testTag("collection_sort_button"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Sort, null, tint = SoreviaTextPrimary, modifier = Modifier.size(16.dp))
                        Text(
                            text = if (collectionType == CollectionType.TOP_50 && sort == SortOption.RECENT) "Peringkat" else sort.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = SoreviaTextPrimary
                        )
                    }
                    DropdownMenu(
                        expanded = sortMenuExpanded,
                        onDismissRequest = { sortMenuExpanded = false },
                        containerColor = SoreviaSurfaceCard
                    ) {
                        SortOption.entries.forEach { option ->
                            val label = if (collectionType == CollectionType.TOP_50 && option == SortOption.RECENT) {
                                "Peringkat #1–#50"
                            } else {
                                option.label
                            }
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = label,
                                        color = if (sort == option) SoreviaAccent else SoreviaTextSecondary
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

            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 164.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item(key = "collection_hero") {
                    CollectionHeroCard(
                        collectionType = collectionType,
                        itemCount = activeQueue.size,
                        totalBytes = when (collectionType) {
                            CollectionType.DOWNLOADS -> totalDownloadBytes
                            CollectionType.UPLOADED -> totalUploadBytes
                            else -> 0L
                        },
                        isSignedIn = uiState.session.isSignedIn,
                        highContrast = hc,
                        onPlayAll = {
                            if (activeQueue.isNotEmpty()) onPlaySong(activeQueue.first(), activeQueue)
                        },
                        onShuffle = { onShufflePlay(activeQueue) },
                        onPickDeviceAudioFiles = onPickDeviceAudioFiles,
                        onPickDeviceAudioFolder = onPickDeviceAudioFolder,
                        onScanDeviceMediaStore = onScanDeviceMediaStore,
                        onUploadAudioFiles = onUploadAudioFiles
                    )
                }

                when (collectionType) {
                    CollectionType.FAVORITES -> {
                        if (sortedFavorites.isEmpty()) {
                            item(key = "empty_favorites") {
                                SoreviaBrandEmptyState(
                                    title = "Belum ada lagu favorit.",
                                    message = "Lagu yang kamu tandai sebagai favorit akan muncul di sini.",
                                    highContrast = hc
                                )
                            }
                        } else {
                            items(sortedFavorites, key = { "col_fav_${it.id}" }) { song ->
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
                    }

                    CollectionType.DOWNLOADS -> {
                        if (sortedDownloads.isEmpty()) {
                            item(key = "empty_downloads") {
                                SoreviaBrandEmptyState(
                                    title = "Belum ada lagu yang diunduh.",
                                    message = "Lagu yang kamu unduh akan muncul di sini.",
                                    highContrast = hc
                                )
                            }
                        } else {
                            items(sortedDownloads, key = { "col_dl_${it.song.id}" }) { dl ->
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    SongCard(
                                        song = dl.song,
                                        isCurrentSong = uiState.playerState.currentSong?.id == dl.song.id,
                                        isPlaying = uiState.playerState.isPlaying,
                                        highContrast = hc,
                                        compact = compact,
                                        isDownloaded = true,
                                        downloadProgress = uiState.downloadProgressMap[dl.song.id],
                                        onPlayClick = { onPlaySong(dl.song, downloadSongs) },
                                        onFavoriteClick = { onToggleFavorite(dl.song.id) },
                                        onAddToPlaylistClick = { onAddToPlaylist(dl.song) },
                                        onAddToQueueClick = { onAddToQueue(dl.song) },
                                        onPlayNextClick = { onPlayNext(dl.song) },
                                        onDeleteDownloadClick = { onDeleteDownload(dl.song.id) },
                                        extraActionLabel = "Hapus dari Unduhan",
                                        onExtraActionClick = { onDeleteDownload(dl.song.id) }
                                    )
                                    Text(
                                        text = "Offline • ${formatFileSize(dl.fileSizeBytes)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SoreviaTextMuted,
                                        modifier = Modifier.padding(start = 10.dp)
                                    )
                                }
                            }
                        }
                    }

                    CollectionType.DEVICE_LOCAL -> {
                        if (sortedDeviceSongs.isEmpty()) {
                            item(key = "empty_device_local") {
                                SoreviaBrandEmptyState(
                                    title = "Belum ada musik lokal.",
                                    message = "File audio yang tersedia di perangkatmu akan muncul di sini.",
                                    actionLabel = "Pilih File Audio",
                                    onActionClick = onPickDeviceAudioFiles,
                                    actionTestTag = "device_local_empty_pick_btn",
                                    highContrast = hc
                                )
                            }
                        } else {
                            items(sortedDeviceSongs, key = { "col_dev_${it.id}" }) { song ->
                                SongCard(
                                    song = song,
                                    isCurrentSong = uiState.playerState.currentSong?.id == song.id,
                                    isPlaying = uiState.playerState.isPlaying,
                                    highContrast = hc,
                                    compact = compact,
                                    onPlayClick = { onPlaySong(song, sortedDeviceSongs) },
                                    onFavoriteClick = { onToggleFavorite(song.id) },
                                    onAddToPlaylistClick = { onAddToPlaylist(song) },
                                    onAddToQueueClick = { onAddToQueue(song) },
                                    onPlayNextClick = { onPlayNext(song) }
                                )
                            }
                        }
                    }

                    CollectionType.TOP_50 -> {
                        if (sortedTop50.isEmpty()) {
                            item(key = "empty_top50") {
                                SoreviaBrandEmptyState(
                                    title = "Belum ada lagu teratas.",
                                    message = "Musik yang sering kamu dengarkan akan muncul di sini.",
                                    highContrast = hc
                                )
                            }
                        } else {
                            items(sortedTop50, key = { "col_top_${it.song.id}" }) { entry ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .width(46.dp)
                                            .liquidGlass(
                                                cornerRadius = 12.dp,
                                                strong = entry.rank <= 3,
                                                highContrast = hc
                                            )
                                            .padding(vertical = 8.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text(
                                            text = "#${entry.rank}",
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            color = if (entry.rank <= 3) SoreviaAccent else SoreviaTextPrimary
                                        )
                                        Text(
                                            text = "${entry.playCount}×",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = SoreviaTextSecondary
                                        )
                                    }
                                    Box(modifier = Modifier.weight(1f)) {
                                        SongCard(
                                            song = entry.song,
                                            isCurrentSong = uiState.playerState.currentSong?.id == entry.song.id,
                                            isPlaying = uiState.playerState.isPlaying,
                                            highContrast = hc,
                                            compact = compact,
                                            isDownloaded = downloadedIds.contains(entry.song.id),
                                            downloadProgress = uiState.downloadProgressMap[entry.song.id],
                                            onPlayClick = { onPlaySong(entry.song, top50Songs) },
                                            onFavoriteClick = { onToggleFavorite(entry.song.id) },
                                            onAddToPlaylistClick = { onAddToPlaylist(entry.song) },
                                            onAddToQueueClick = { onAddToQueue(entry.song) },
                                            onPlayNextClick = { onPlayNext(entry.song) },
                                            onDownloadClick = { onDownloadSong(entry.song) },
                                            onDeleteDownloadClick = { onDeleteDownload(entry.song.id) }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    CollectionType.UPLOADED -> {
                        if (sortedUploads.isEmpty()) {
                            item(key = "empty_uploaded") {
                                SoreviaBrandEmptyState(
                                    title = "Belum ada musik yang diunggah.",
                                    message = "File musik yang kamu tambahkan akan muncul di sini.",
                                    actionLabel = "Unggah Musik",
                                    onActionClick = onUploadAudioFiles,
                                    actionTestTag = "uploaded_empty_add_btn",
                                    highContrast = hc
                                )
                            }
                        } else {
                            items(sortedUploads, key = { "col_up_${it.song.id}" }) { entry ->
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    SongCard(
                                        song = entry.song,
                                        isCurrentSong = uiState.playerState.currentSong?.id == entry.song.id,
                                        isPlaying = uiState.playerState.isPlaying,
                                        highContrast = hc,
                                        compact = compact,
                                        onPlayClick = { onPlaySong(entry.song, uploadedSongs) },
                                        onFavoriteClick = { onToggleFavorite(entry.song.id) },
                                        onAddToPlaylistClick = { onAddToPlaylist(entry.song) },
                                        onAddToQueueClick = { onAddToQueue(entry.song) },
                                        onPlayNextClick = { onPlayNext(entry.song) },
                                        extraActionLabel = "Edit Metadata",
                                        onExtraActionClick = { onEditUploadedTrack(entry) }
                                    )
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 8.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Tersimpan Lokal • ${formatFileSize(entry.fileSizeBytes)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = SoreviaTextMuted
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Row(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .background(SoreviaAccentTint)
                                                    .glassClickable { onEditUploadedTrack(entry) }
                                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                                                    .testTag("upload_edit_${entry.song.id}"),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(Icons.Rounded.Edit, null, tint = SoreviaTextPrimary, modifier = Modifier.size(13.dp))
                                                Text("Edit", style = MaterialTheme.typography.labelSmall, color = SoreviaTextPrimary)
                                            }
                                            Row(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .background(SoreviaAccentTint)
                                                    .glassClickable { onDeleteUploadedTrack(entry.song.id) }
                                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                                                    .testTag("upload_delete_${entry.song.id}"),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(Icons.Rounded.DeleteOutline, null, tint = SoreviaTextSecondary, modifier = Modifier.size(13.dp))
                                                Text("Hapus", style = MaterialTheme.typography.labelSmall, color = SoreviaTextSecondary)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CollectionHeroCard(
    collectionType: CollectionType,
    itemCount: Int,
    totalBytes: Long,
    isSignedIn: Boolean,
    highContrast: Boolean,
    onPlayAll: () -> Unit,
    onShuffle: () -> Unit,
    onPickDeviceAudioFiles: () -> Unit,
    onPickDeviceAudioFolder: () -> Unit,
    onScanDeviceMediaStore: () -> Unit,
    onUploadAudioFiles: () -> Unit
) {
    val icon = when (collectionType) {
        CollectionType.FAVORITES -> Icons.Rounded.Favorite
        CollectionType.DOWNLOADS -> Icons.Rounded.DownloadDone
        CollectionType.DEVICE_LOCAL -> Icons.Rounded.FolderOpen
        CollectionType.TOP_50 -> Icons.Rounded.Leaderboard
        CollectionType.UPLOADED -> Icons.Rounded.AudioFile
    }
    val subtitleText = when (collectionType) {
        CollectionType.FAVORITES -> if (isSignedIn) "$itemCount lagu • Tersinkron ke akun" else "$itemCount lagu • Tersimpan lokal"
        CollectionType.DOWNLOADS -> if (totalBytes > 0L) "$itemCount lagu offline • ${formatFileSize(totalBytes)}" else "$itemCount lagu offline"
        CollectionType.DEVICE_LOCAL -> "$itemCount lagu • File asli perangkat tidak dimodifikasi"
        CollectionType.TOP_50 -> "$itemCount lagu • Dihitung otomatis dari riwayat putar nyata"
        CollectionType.UPLOADED -> if (totalBytes > 0L) "$itemCount lagu diunggah • ${formatFileSize(totalBytes)} • Lokal" else "$itemCount lagu diunggah • Simpan Lokal"
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlass(cornerRadius = 22.dp, strong = true, highContrast = highContrast)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .liquidGlass(cornerRadius = 14.dp, strong = true, highContrast = highContrast),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, null, tint = SoreviaAccent, modifier = Modifier.size(22.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = collectionType.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = SoreviaTextPrimary
                )
                Text(
                    text = subtitleText,
                    style = MaterialTheme.typography.bodySmall,
                    color = SoreviaTextSecondary
                )
            }
        }

        if (itemCount > 0) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onPlayAll,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SoreviaAccent,
                        contentColor = SoreviaBlack
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .testTag("collection_play_all_btn")
                ) {
                    Icon(Icons.Rounded.PlayArrow, null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Putar Semua")
                }
                OutlinedButton(
                    onClick = onShuffle,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, SoreviaGlassBorder),
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .testTag("collection_shuffle_btn")
                ) {
                    Icon(Icons.Rounded.Shuffle, null, tint = SoreviaTextPrimary, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Acak", color = SoreviaTextPrimary)
                }
            }
        }

        if (collectionType == CollectionType.DEVICE_LOCAL) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onPickDeviceAudioFiles,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, SoreviaGlassBorder),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp)
                        .testTag("device_pick_files_btn")
                ) {
                    Icon(Icons.Rounded.AudioFile, null, tint = SoreviaTextPrimary, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Pilih File", color = SoreviaTextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                OutlinedButton(
                    onClick = onPickDeviceAudioFolder,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, SoreviaGlassBorder),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp)
                        .testTag("device_pick_folder_btn")
                ) {
                    Icon(Icons.Rounded.CreateNewFolder, null, tint = SoreviaTextPrimary, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Folder", color = SoreviaTextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                OutlinedButton(
                    onClick = onScanDeviceMediaStore,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, SoreviaGlassBorder),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier
                        .height(40.dp)
                        .testTag("device_scan_btn")
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Pindai ulang", tint = SoreviaTextPrimary, modifier = Modifier.size(16.dp))
                }
            }
        } else if (collectionType == CollectionType.UPLOADED) {
            Button(
                onClick = onUploadAudioFiles,
                colors = ButtonDefaults.buttonColors(
                    containerColor = SoreviaAccent,
                    contentColor = SoreviaBlack
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(42.dp)
                    .testTag("collection_upload_audio_btn")
            ) {
                Icon(Icons.Rounded.Add, null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Unggah Musik dari Perangkat")
            }
        }
    }
}
