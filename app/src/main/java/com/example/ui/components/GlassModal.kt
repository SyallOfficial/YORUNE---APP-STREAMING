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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.data.model.Playlist
import com.example.data.model.Song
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
fun GlassModal(
    title: String,
    onDismiss: () -> Unit,
    highContrast: Boolean = false,
    confirmLabel: String,
    confirmEnabled: Boolean = true,
    onConfirm: () -> Unit,
    secondaryActionLabel: String? = null,
    onSecondaryAction: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .liquidGlass(cornerRadius = 24.dp, strong = true, highContrast = highContrast)
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = SoreviaTextPrimary
            )
            content()
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (secondaryActionLabel != null && onSecondaryAction != null) {
                    TextButton(onClick = onSecondaryAction) {
                        Text(secondaryActionLabel, color = SoreviaTextSecondary)
                    }
                } else {
                    TextButton(onClick = onDismiss) {
                        Text("Batal", color = SoreviaTextSecondary)
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = onConfirm,
                    enabled = confirmEnabled,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SoreviaAccent,
                        contentColor = SoreviaBlack
                    ),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(confirmLabel)
                }
            }
        }
    }
}

@Composable
fun CreatePlaylistModal(
    highContrast: Boolean,
    onDismiss: () -> Unit,
    onCreate: (String, String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }

    GlassModal(
        title = "Buat Playlist Baru",
        onDismiss = onDismiss,
        highContrast = highContrast,
        confirmLabel = "Buat",
        confirmEnabled = name.isNotBlank(),
        onConfirm = { onCreate(name, description) }
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Nama playlist") },
                singleLine = true,
                colors = glassFieldColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("playlist_name_input")
            )
            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text("Deskripsi (opsional)") },
                maxLines = 2,
                colors = glassFieldColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("playlist_desc_input")
            )
        }
    }
}

@Composable
fun EditPlaylistModal(
    playlist: Playlist,
    highContrast: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit
) {
    var name by remember(playlist.id) { mutableStateOf(playlist.name) }
    var description by remember(playlist.id) { mutableStateOf(playlist.description) }

    GlassModal(
        title = "Edit Playlist",
        onDismiss = onDismiss,
        highContrast = highContrast,
        confirmLabel = "Simpan",
        confirmEnabled = name.isNotBlank(),
        onConfirm = { onSave(name, description) }
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Nama playlist") },
                singleLine = true,
                colors = glassFieldColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("edit_playlist_name_input")
            )
            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text("Deskripsi") },
                maxLines = 2,
                colors = glassFieldColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("edit_playlist_desc_input")
            )
        }
    }
}

@Composable
fun EditProfileModal(
    currentName: String,
    highContrast: Boolean,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    var name by remember(currentName) { mutableStateOf(currentName) }
    GlassModal(
        title = "Ubah Nama Profil",
        onDismiss = onDismiss,
        highContrast = highContrast,
        confirmLabel = "Simpan",
        confirmEnabled = name.trim().length >= 2,
        onConfirm = { onSave(name) }
    ) {
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("Nama tampilan") },
            singleLine = true,
            colors = glassFieldColors(),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("edit_profile_name_input")
        )
    }
}

@Composable
fun AddToPlaylistModal(
    song: Song,
    playlists: List<Playlist>,
    highContrast: Boolean,
    onDismiss: () -> Unit,
    onSelectPlaylist: (Playlist) -> Unit,
    onCreateNewPlaylist: () -> Unit
) {
    val editablePlaylists = playlists.filter { !it.isEditorial }
    GlassModal(
        title = "Simpan ke Playlist",
        onDismiss = onDismiss,
        highContrast = highContrast,
        confirmLabel = "Playlist Baru",
        onConfirm = onCreateNewPlaylist,
        secondaryActionLabel = "Tutup",
        onSecondaryAction = onDismiss
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = song.title,
                style = MaterialTheme.typography.bodyMedium,
                color = SoreviaTextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (editablePlaylists.isEmpty()) {
                Text(
                    text = "Belum ada playlist pribadi. Tekan 'Playlist Baru' untuk membuatnya.",
                    style = MaterialTheme.typography.bodySmall,
                    color = SoreviaTextSecondary
                )
            } else {
                editablePlaylists.forEach { pl ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .liquidGlass(cornerRadius = 14.dp, highContrast = highContrast)
                            .glassClickable { onSelectPlaylist(pl) }
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, null, tint = SoreviaAccent)
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(pl.name, style = MaterialTheme.typography.titleSmall, color = SoreviaTextPrimary)
                            Text(
                                "${pl.songIds.size} lagu",
                                style = MaterialTheme.typography.bodySmall,
                                color = SoreviaTextSecondary
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QueueBottomSheet(
    queue: List<Song>,
    currentIndex: Int,
    highContrast: Boolean,
    onDismiss: () -> Unit,
    onSelectIndex: (Int) -> Unit,
    onRemoveIndex: (Int) -> Unit,
    onMoveItem: (Int, Int) -> Unit,
    onClearUpcoming: () -> Unit
) {
    val activeSong = queue.getOrNull(currentIndex)
    val upcomingIndices = if (currentIndex in queue.indices && currentIndex + 1 <= queue.lastIndex) {
        ((currentIndex + 1)..queue.lastIndex).toList()
    } else emptyList()
    val previousIndices = if (currentIndex > 0 && currentIndex in queue.indices) {
        (0 until currentIndex).toList()
    } else emptyList()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = SoreviaSurfaceCard
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Antrean Pemutaran (${queue.size})",
                    style = MaterialTheme.typography.titleLarge,
                    color = SoreviaTextPrimary
                )
                if (upcomingIndices.isNotEmpty()) {
                    TextButton(
                        onClick = onClearUpcoming,
                        modifier = Modifier.testTag("queue_clear_upcoming_button")
                    ) {
                        Text("Bersihkan", color = SoreviaTextSecondary)
                    }
                }
            }
            Spacer(modifier = Modifier.height(10.dp))

            if (queue.isEmpty()) {
                Box(modifier = Modifier.padding(bottom = 28.dp)) {
                    EmptyState(
                        title = "Antrean kosong",
                        message = "Putar lagu atau pilih 'Tambah ke Antrean' untuk memulai.",
                        highContrast = highContrast
                    )
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 28.dp)
                ) {
                    if (activeSong != null) {
                        item(key = "header_active") {
                            Text(
                                text = "SEDANG DIPUTAR",
                                style = MaterialTheme.typography.labelSmall,
                                color = SoreviaTextSecondary,
                                modifier = Modifier.padding(top = 4.dp, bottom = 2.dp)
                            )
                        }
                        item(key = "active_${activeSong.id}_$currentIndex") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .liquidGlass(cornerRadius = 14.dp, strong = true, highContrast = highContrast)
                                    .glassClickable { onSelectIndex(currentIndex) }
                                    .padding(10.dp)
                                    .testTag("queue_active_item"),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                SongArtwork(
                                    coverUrl = activeSong.coverUrl,
                                    title = activeSong.title,
                                    accentHex = activeSong.accentHex,
                                    modifier = Modifier.size(46.dp),
                                    cornerRadius = 10.dp,
                                    isPlaying = true
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = activeSong.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = SoreviaAccent,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = activeSong.artistName,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = SoreviaTextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    item(key = "header_upcoming") {
                        Text(
                            text = "ANTREAN BERIKUTNYA (${upcomingIndices.size})",
                            style = MaterialTheme.typography.labelSmall,
                            color = SoreviaTextSecondary,
                            modifier = Modifier.padding(top = 8.dp, bottom = 2.dp)
                        )
                    }

                    if (upcomingIndices.isEmpty()) {
                        item(key = "upcoming_empty") {
                            Text(
                                text = "Belum ada lagu berikutnya. Gunakan menu titik tiga untuk 'Putar Berikutnya' atau 'Tambah ke Antrean'.",
                                style = MaterialTheme.typography.bodySmall,
                                color = SoreviaTextMuted,
                                modifier = Modifier.padding(vertical = 6.dp)
                            )
                        }
                    } else {
                        items(upcomingIndices, key = { idx -> "up_${queue[idx].id}_$idx" }) { idx ->
                            val song = queue[idx]
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .liquidGlass(cornerRadius = 14.dp, strong = false, highContrast = highContrast)
                                    .glassClickable { onSelectIndex(idx) }
                                    .padding(start = 10.dp, end = 4.dp, top = 8.dp, bottom = 8.dp)
                                    .testTag("queue_upcoming_item_${song.id}"),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                SongArtwork(
                                    coverUrl = song.coverUrl,
                                    title = song.title,
                                    accentHex = song.accentHex,
                                    modifier = Modifier.size(42.dp),
                                    cornerRadius = 10.dp,
                                    isPlaying = false
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = song.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = SoreviaTextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = song.artistName,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = SoreviaTextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(
                                    onClick = { onMoveItem(idx, idx - 1) },
                                    enabled = idx > currentIndex + 1,
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.KeyboardArrowUp,
                                        contentDescription = "Naikkan di antrean",
                                        tint = if (idx > currentIndex + 1) SoreviaTextPrimary else SoreviaTextMuted.copy(alpha = 0.35f),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { onMoveItem(idx, idx + 1) },
                                    enabled = idx < queue.lastIndex,
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.KeyboardArrowDown,
                                        contentDescription = "Turunkan di antrean",
                                        tint = if (idx < queue.lastIndex) SoreviaTextPrimary else SoreviaTextMuted.copy(alpha = 0.35f),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { onRemoveIndex(idx) },
                                    modifier = Modifier
                                        .size(36.dp)
                                        .testTag("queue_remove_${song.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Hapus dari antrean",
                                        tint = SoreviaTextSecondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }

                    if (previousIndices.isNotEmpty()) {
                        item(key = "header_prev") {
                            Text(
                                text = "SEBELUMNYA DI ANTREAN (${previousIndices.size})",
                                style = MaterialTheme.typography.labelSmall,
                                color = SoreviaTextMuted,
                                modifier = Modifier.padding(top = 8.dp, bottom = 2.dp)
                            )
                        }
                        items(previousIndices, key = { idx -> "prev_${queue[idx].id}_$idx" }) { idx ->
                            val song = queue[idx]
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .liquidGlass(cornerRadius = 14.dp, strong = false, highContrast = highContrast)
                                    .glassClickable { onSelectIndex(idx) }
                                    .padding(start = 10.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                SongArtwork(
                                    coverUrl = song.coverUrl,
                                    title = song.title,
                                    accentHex = song.accentHex,
                                    modifier = Modifier.size(40.dp),
                                    cornerRadius = 9.dp,
                                    isPlaying = false
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = song.title,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = SoreviaTextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = song.artistName,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = SoreviaTextMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(
                                    onClick = { onRemoveIndex(idx) },
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Hapus dari antrean",
                                        tint = SoreviaTextMuted,
                                        modifier = Modifier.size(16.dp)
                                    )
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
fun PlaylistDetailScreen(
    playlist: Playlist,
    songs: List<Song>,
    currentSongId: String?,
    isPlaying: Boolean,
    highContrast: Boolean,
    onBack: () -> Unit,
    onPlayAll: () -> Unit,
    onPlaySong: (Int) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onAddToPlaylist: (Song) -> Unit,
    onAddToQueue: (Song) -> Unit,
    onPlayNext: (Song) -> Unit = {},
    onRemoveFromPlaylist: (String) -> Unit,
    onEditPlaylist: () -> Unit,
    onDeletePlaylist: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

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
                            contentDescription = "Ubah nama playlist",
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

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .liquidGlass(cornerRadius = 20.dp, strong = true, highContrast = highContrast)
                    .padding(16.dp)
            ) {
                Text(
                    text = if (playlist.isEditorial) "PLAYLIST PUBLIK SOREVIA" else "PLAYLIST PRIBADI",
                    style = MaterialTheme.typography.labelSmall,
                    color = SoreviaTextSecondary
                )
                Spacer(modifier = Modifier.height(4.dp))
                if (playlist.description.isNotBlank()) {
                    Text(
                        text = playlist.description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = SoreviaTextSecondary
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                }
                Button(
                    onClick = onPlayAll,
                    enabled = songs.isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SoreviaAccent,
                        contentColor = SoreviaBlack
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.testTag("playlist_play_all_button")
                ) {
                    Icon(Icons.Rounded.PlayArrow, null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Putar Semua (${songs.size})")
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            if (songs.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    EmptyState(
                        title = "Playlist masih kosong",
                        message = "Tambahkan lagu melalui menu titik tiga pada lagu mana pun."
                    )
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 156.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(songs, key = { it.id }) { song ->
                        val idx = songs.indexOf(song)
                        SongCard(
                            song = song,
                            isCurrentSong = song.id == currentSongId,
                            isPlaying = isPlaying,
                            highContrast = highContrast,
                            onPlayClick = { onPlaySong(idx) },
                            onFavoriteClick = { onToggleFavorite(song.id) },
                            onAddToPlaylistClick = { onAddToPlaylist(song) },
                            onAddToQueueClick = { onAddToQueue(song) },
                            onPlayNextClick = { onPlayNext(song) },
                            extraActionLabel = if (!playlist.isEditorial) "Hapus dari Playlist" else null,
                            onExtraActionClick = if (!playlist.isEditorial) {
                                { onRemoveFromPlaylist(song.id) }
                            } else null
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun glassFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = SoreviaAccent,
    unfocusedBorderColor = SoreviaGlassBorder,
    focusedLabelColor = SoreviaTextPrimary,
    unfocusedLabelColor = SoreviaTextSecondary,
    focusedTextColor = SoreviaTextPrimary,
    unfocusedTextColor = SoreviaTextPrimary,
    cursorColor = SoreviaAccent,
    focusedContainerColor = Color.White.copy(alpha = 0.04f),
    unfocusedContainerColor = Color.White.copy(alpha = 0.03f)
)
