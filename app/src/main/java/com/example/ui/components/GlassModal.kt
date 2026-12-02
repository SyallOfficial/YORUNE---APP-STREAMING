package com.example.ui.components

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.data.model.Playlist
import com.example.data.model.Song
import com.example.data.model.UploadedTrackEntry
import com.example.data.model.formatDuration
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

@Composable
fun GlassModal(
    title: String,
    onDismiss: () -> Unit,
    highContrast: Boolean = false,
    confirmLabel: String,
    confirmEnabled: Boolean = true,
    confirmTestTag: String? = null,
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
                    shape = RoundedCornerShape(12.dp),
                    modifier = if (confirmTestTag != null) {
                        Modifier.testTag(confirmTestTag)
                    } else {
                        Modifier
                    }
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
    onCreate: (name: String, description: String, coverUrl: String?, coverImageUri: Uri?, isPublic: Boolean) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var coverUrl by remember { mutableStateOf("") }
    var pickedCoverUri by remember { mutableStateOf<Uri?>(null) }
    var isPublic by remember { mutableStateOf(false) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) pickedCoverUri = uri
    }

    GlassModal(
        title = "Buat Playlist Baru",
        onDismiss = onDismiss,
        highContrast = highContrast,
        confirmLabel = "Buat",
        confirmEnabled = name.isNotBlank(),
        confirmTestTag = "create_playlist_confirm_button",
        onConfirm = {
            onCreate(
                name.trim(),
                description.trim(),
                coverUrl.trim().takeIf { it.isNotBlank() },
                pickedCoverUri,
                isPublic
            )
        }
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
            PlaylistCoverPickerRow(
                previewModel = pickedCoverUri?.toString() ?: coverUrl.takeIf { it.isNotBlank() },
                coverUrl = coverUrl,
                onCoverUrlChange = { coverUrl = it },
                onPickCover = {
                    photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                onClearCover = {
                    pickedCoverUri = null
                    coverUrl = ""
                },
                urlInputTag = "playlist_cover_input",
                highContrast = highContrast
            )
            PlaylistVisibilityRow(
                isPublic = isPublic,
                onToggle = { isPublic = it },
                switchTestTag = "playlist_visibility_switch",
                highContrast = highContrast
            )
        }
    }
}

@Composable
fun EditPlaylistModal(
    playlist: Playlist,
    highContrast: Boolean,
    onDismiss: () -> Unit,
    onSave: (name: String, description: String, coverUrl: String?, coverImageUri: Uri?, isPublic: Boolean) -> Unit
) {
    var name by remember(playlist.id) { mutableStateOf(playlist.name) }
    var description by remember(playlist.id) { mutableStateOf(playlist.description) }
    var coverUrl by remember(playlist.id) { mutableStateOf(playlist.coverUrl.orEmpty()) }
    var pickedCoverUri by remember(playlist.id) { mutableStateOf<Uri?>(null) }
    var isPublic by remember(playlist.id) { mutableStateOf(playlist.isPublic) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) pickedCoverUri = uri
    }

    GlassModal(
        title = "Edit Playlist",
        onDismiss = onDismiss,
        highContrast = highContrast,
        confirmLabel = "Simpan",
        confirmEnabled = name.isNotBlank(),
        confirmTestTag = "edit_playlist_confirm_button",
        onConfirm = {
            onSave(
                name.trim(),
                description.trim(),
                coverUrl.trim().takeIf { it.isNotBlank() },
                pickedCoverUri,
                isPublic
            )
        }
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
                label = { Text("Deskripsi (opsional)") },
                maxLines = 2,
                colors = glassFieldColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("edit_playlist_desc_input")
            )
            PlaylistCoverPickerRow(
                previewModel = pickedCoverUri?.toString() ?: coverUrl.takeIf { it.isNotBlank() },
                coverUrl = coverUrl,
                onCoverUrlChange = { coverUrl = it },
                onPickCover = {
                    photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                onClearCover = {
                    pickedCoverUri = null
                    coverUrl = ""
                },
                urlInputTag = "edit_playlist_cover_input",
                highContrast = highContrast
            )
            PlaylistVisibilityRow(
                isPublic = isPublic,
                onToggle = { isPublic = it },
                switchTestTag = "edit_playlist_visibility_switch",
                highContrast = highContrast
            )
        }
    }
}

@Composable
fun DeletePlaylistConfirmModal(
    playlist: Playlist,
    highContrast: Boolean,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    GlassModal(
        title = "Hapus Playlist?",
        onDismiss = onDismiss,
        highContrast = highContrast,
        confirmLabel = "Hapus Playlist",
        confirmTestTag = "confirm_delete_playlist_button",
        onConfirm = onConfirm
    ) {
        Text(
            text = "Playlist \"${playlist.name}\" akan dihapus. Lagu di favorit, unduhan, dan koleksimu tetap aman dan tidak ikut terhapus.",
            style = MaterialTheme.typography.bodyMedium,
            color = SoreviaTextSecondary
        )
    }
}

@Composable
fun PlaylistAddSongsModal(
    playlist: Playlist,
    catalogSongs: List<Song>,
    searchQuery: String,
    searchResults: List<Song>,
    isSearching: Boolean,
    highContrast: Boolean,
    onSearchQueryChange: (String) -> Unit,
    onDismiss: () -> Unit,
    onAddSongs: (List<Song>) -> Unit
) {
    val selectedSongs = remember(playlist.id) { mutableStateListOf<Song>() }
    val selectedIds = selectedSongs.map { it.id }.toSet()
    val existingIds = remember(playlist.songIds) { playlist.songIds.toSet() }

    val candidateSongs = remember(catalogSongs, searchQuery, searchResults) {
        val cleaned = searchQuery.trim().lowercase()
        val localMatches = if (cleaned.isBlank()) {
            catalogSongs
        } else {
            catalogSongs.filter {
                it.title.lowercase().contains(cleaned) ||
                    it.artistName.lowercase().contains(cleaned) ||
                    it.albumTitle.lowercase().contains(cleaned)
            }
        }
        (searchResults + localMatches).distinctBy { it.id }.take(60)
    }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 580.dp)
                .liquidGlass(cornerRadius = 24.dp, strong = true, highContrast = highContrast)
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Tambah Lagu ke ${playlist.name}",
                style = MaterialTheme.typography.titleMedium,
                color = SoreviaTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchQueryChange,
                placeholder = { Text("Cari lagu lokal atau online...", color = SoreviaTextMuted) },
                leadingIcon = { Icon(Icons.Rounded.Search, null, tint = SoreviaTextSecondary) },
                trailingIcon = {
                    if (isSearching) {
                        CircularProgressIndicator(
                            color = SoreviaAccent,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp)
                        )
                    } else if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchQueryChange("") }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Bersihkan pencarian", tint = SoreviaTextSecondary)
                        }
                    }
                },
                singleLine = true,
                colors = glassFieldColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("playlist_add_songs_search_input")
            )

            if (candidateSongs.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .padding(vertical = 20.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (isSearching) "Mencari lagu..." else "Belum ada lagu yang cocok.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SoreviaTextSecondary
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(candidateSongs, key = { "pick_${it.id}" }) { song ->
                        val alreadyInPlaylist = existingIds.contains(song.id)
                        val isChecked = alreadyInPlaylist || selectedIds.contains(song.id)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .liquidGlass(cornerRadius = 14.dp, strong = selectedIds.contains(song.id), highContrast = highContrast)
                                .glassClickable(enabled = !alreadyInPlaylist) {
                                    if (selectedIds.contains(song.id)) {
                                        selectedSongs.removeAll { it.id == song.id }
                                    } else {
                                        selectedSongs.add(song)
                                    }
                                }
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                                .testTag("add_song_option_${song.id}"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            SongArtwork(
                                coverUrl = song.coverUrl,
                                title = song.title,
                                accentHex = song.accentHex,
                                modifier = Modifier.size(40.dp),
                                cornerRadius = 10.dp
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
                                    text = "${song.artistName} • ${formatDuration(song.durationMs)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SoreviaTextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (alreadyInPlaylist) {
                                Text(
                                    text = "Sudah ada",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SoreviaTextMuted,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(SoreviaAccentTint)
                                        .padding(horizontal = 6.dp, vertical = 3.dp)
                                )
                            } else {
                                Checkbox(
                                    checked = isChecked,
                                    onCheckedChange = { checked ->
                                        if (checked) {
                                            if (!selectedIds.contains(song.id)) selectedSongs.add(song)
                                        } else {
                                            selectedSongs.removeAll { it.id == song.id }
                                        }
                                    },
                                    colors = CheckboxDefaults.colors(
                                        checkedColor = SoreviaAccent,
                                        checkmarkColor = SoreviaBlack,
                                        uncheckedColor = SoreviaTextSecondary
                                    )
                                )
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onDismiss) {
                    Text("Batal", color = SoreviaTextSecondary)
                }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = { onAddSongs(selectedSongs.toList()) },
                    enabled = selectedSongs.isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SoreviaAccent,
                        contentColor = SoreviaBlack
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("confirm_add_songs_button")
                ) {
                    Icon(Icons.Rounded.Check, null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Tambahkan (${selectedSongs.size})")
                }
            }
        }
    }
}

@Composable
fun EditUploadedTrackModal(
    entry: UploadedTrackEntry,
    highContrast: Boolean,
    onDismiss: () -> Unit,
    onSave: (title: String, artistName: String, albumTitle: String) -> Unit
) {
    var title by remember(entry.song.id) { mutableStateOf(entry.song.title) }
    var artist by remember(entry.song.id) { mutableStateOf(entry.song.artistName) }
    var album by remember(entry.song.id) { mutableStateOf(entry.song.albumTitle) }

    GlassModal(
        title = "Edit Metadata Lagu",
        onDismiss = onDismiss,
        highContrast = highContrast,
        confirmLabel = "Simpan",
        confirmEnabled = title.isNotBlank(),
        confirmTestTag = "upload_edit_save_button",
        onConfirm = {
            onSave(
                title.trim(),
                artist.trim().ifBlank { "Artis Tidak Diketahui" },
                album.trim().ifBlank { "Diunggah ke Sorevia" }
            )
        }
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Judul lagu") },
                singleLine = true,
                colors = glassFieldColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("upload_edit_title_input")
            )
            OutlinedTextField(
                value = artist,
                onValueChange = { artist = it },
                label = { Text("Artis") },
                singleLine = true,
                colors = glassFieldColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("upload_edit_artist_input")
            )
            OutlinedTextField(
                value = album,
                onValueChange = { album = it },
                label = { Text("Album") },
                singleLine = true,
                colors = glassFieldColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("upload_edit_album_input")
            )
        }
    }
}

@Composable
private fun PlaylistCoverPickerRow(
    previewModel: String?,
    coverUrl: String,
    onCoverUrlChange: (String) -> Unit,
    onPickCover: () -> Unit,
    onClearCover: () -> Unit,
    urlInputTag: String,
    highContrast: Boolean
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (!previewModel.isNullOrBlank()) {
                SongArtwork(
                    coverUrl = previewModel,
                    title = "Cover playlist",
                    modifier = Modifier.size(52.dp),
                    cornerRadius = 12.dp
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .liquidGlass(cornerRadius = 12.dp, strong = true, highContrast = highContrast),
                    contentAlignment = Alignment.Center
                ) {
                    SoreviaLogoMark(size = 24.dp)
                }
            }
            OutlinedButton(
                onClick = onPickCover,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, SoreviaGlassBorder),
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Rounded.AddPhotoAlternate, null, tint = SoreviaTextPrimary, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Pilih Cover", color = SoreviaTextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (!previewModel.isNullOrBlank()) {
                IconButton(onClick = onClearCover, modifier = Modifier.size(40.dp)) {
                    Icon(Icons.Rounded.Close, contentDescription = "Hapus cover", tint = SoreviaTextSecondary)
                }
            }
        }
        OutlinedTextField(
            value = coverUrl,
            onValueChange = onCoverUrlChange,
            label = { Text("URL cover (opsional)") },
            singleLine = true,
            colors = glassFieldColors(),
            modifier = Modifier
                .fillMaxWidth()
                .testTag(urlInputTag)
        )
    }
}

@Composable
private fun PlaylistVisibilityRow(
    isPublic: Boolean,
    onToggle: (Boolean) -> Unit,
    switchTestTag: String,
    highContrast: Boolean
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlass(cornerRadius = 14.dp, highContrast = highContrast)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = if (isPublic) "Visibilitas: Publik" else "Visibilitas: Pribadi",
                style = MaterialTheme.typography.titleSmall,
                color = SoreviaTextPrimary
            )
            Text(
                text = if (isPublic) "Playlist ditandai publik di profilmu" else "Hanya tersimpan untukmu",
                style = MaterialTheme.typography.bodySmall,
                color = SoreviaTextSecondary
            )
        }
        Switch(
            checked = isPublic,
            onCheckedChange = onToggle,
            colors = SwitchDefaults.colors(
                checkedThumbColor = SoreviaBlack,
                checkedTrackColor = SoreviaAccent,
                uncheckedThumbColor = SoreviaTextPrimary,
                uncheckedTrackColor = SoreviaAccentTint
            ),
            modifier = Modifier.testTag(switchTestTag)
        )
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
                LazyColumn(
                    modifier = Modifier.heightIn(max = 280.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(editablePlaylists, key = { it.id }) { pl ->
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
