package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.data.domain.RoomCodeValidator
import com.example.data.model.ListeningRoom
import com.example.data.model.Song
import com.example.data.model.formatDuration
import com.example.ui.theme.SoreviaAccent
import com.example.ui.theme.SoreviaBlack
import com.example.ui.theme.SoreviaGlassBorder
import com.example.ui.theme.SoreviaTextMuted
import com.example.ui.theme.SoreviaTextPrimary
import com.example.ui.theme.SoreviaTextSecondary
import com.example.ui.theme.liquidGlass

@Composable
fun CreateRoomModal(
    isCreating: Boolean,
    errorMessage: String?,
    highContrast: Boolean,
    onDismiss: () -> Unit,
    onCreateRoom: (String) -> Unit
) {
    var roomName by rememberSaveable { mutableStateOf("") }
    var localValidationError by remember { mutableStateOf<String?>(null) }

    val submit = {
        val trimmed = roomName.trim()
        if (trimmed.isEmpty()) {
            localValidationError = "Masukkan nama room terlebih dahulu."
        } else if (trimmed.length > 80) {
            localValidationError = "Nama room maksimal 80 karakter."
        } else if (!isCreating) {
            localValidationError = null
            onCreateRoom(trimmed)
        }
    }

    Dialog(onDismissRequest = { if (!isCreating) onDismiss() }) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .liquidGlass(cornerRadius = 24.dp, strong = true, highContrast = highContrast)
                .padding(20.dp)
                .testTag("create_room_modal"),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Buat Room Dengar Bersama",
                style = MaterialTheme.typography.titleLarge,
                color = SoreviaTextPrimary
            )
            Text(
                text = "Room bersifat privat dan hanya dapat dimasuki oleh anggota yang memiliki kode unik 6 karakter.",
                style = MaterialTheme.typography.bodySmall,
                color = SoreviaTextSecondary
            )

            OutlinedTextField(
                value = roomName,
                onValueChange = { incoming ->
                    roomName = incoming.take(80)
                    localValidationError = null
                },
                label = { Text("Nama Room") },
                placeholder = { Text("Mis. Malam Akustik", color = SoreviaTextMuted) },
                singleLine = true,
                enabled = !isCreating,
                colors = roomModalFieldColors(),
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Words,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(onDone = { submit() }),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("create_room_name_input")
            )

            val displayedError = localValidationError ?: errorMessage
            if (!displayedError.isNullOrBlank()) {
                Text(
                    text = displayedError,
                    style = MaterialTheme.typography.bodySmall,
                    color = SoreviaAccent,
                    modifier = Modifier.testTag("create_room_error")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = onDismiss,
                    enabled = !isCreating
                ) {
                    Text("Batal", color = SoreviaTextSecondary)
                }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = submit,
                    enabled = roomName.trim().isNotEmpty() && !isCreating,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SoreviaAccent,
                        contentColor = SoreviaBlack
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("create_room_submit_btn")
                ) {
                    if (isCreating) {
                        CircularProgressIndicator(
                            color = SoreviaBlack,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Membuat...")
                    } else {
                        Text("Buat Room")
                    }
                }
            }
        }
    }
}

@Composable
fun RoomCreatedModal(
    room: ListeningRoom,
    highContrast: Boolean,
    onCopyCode: (String) -> Unit,
    onStartListening: () -> Unit
) {
    val clipboardManager = LocalClipboardManager.current

    Dialog(onDismissRequest = onStartListening) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .liquidGlass(cornerRadius = 24.dp, strong = true, highContrast = highContrast)
                .padding(20.dp)
                .testTag("room_created_modal"),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Room Berhasil Dibuat",
                style = MaterialTheme.typography.titleLarge,
                color = SoreviaTextPrimary,
                textAlign = TextAlign.Center
            )
            Text(
                text = "Bagikan kode privat di bawah ini kepada teman agar mereka dapat bergabung ke \"${room.roomName}\".",
                style = MaterialTheme.typography.bodySmall,
                color = SoreviaTextSecondary,
                textAlign = TextAlign.Center
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.White.copy(alpha = 0.08f))
                    .border(1.dp, SoreviaGlassBorder, RoundedCornerShape(16.dp))
                    .padding(vertical = 14.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = room.roomCode,
                    style = MaterialTheme.typography.headlineMedium.copy(
                        letterSpacing = 6.sp,
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = SoreviaAccent,
                    modifier = Modifier.testTag("created_room_code_text")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        clipboardManager.setText(AnnotatedString(room.roomCode))
                        onCopyCode(room.roomCode)
                    },
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, SoreviaGlassBorder),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("created_room_copy_btn")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ContentCopy,
                        contentDescription = null,
                        tint = SoreviaTextPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Salin Kode", color = SoreviaTextPrimary)
                }

                Button(
                    onClick = onStartListening,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SoreviaAccent,
                        contentColor = SoreviaBlack
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1.2f)
                        .testTag("created_room_start_btn")
                ) {
                    Text("Mulai Mendengarkan", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
fun JoinRoomModal(
    isJoining: Boolean,
    errorMessage: String?,
    highContrast: Boolean,
    onDismiss: () -> Unit,
    onJoinRoom: (String) -> Unit
) {
    var code by rememberSaveable { mutableStateOf("") }
    var localError by remember { mutableStateOf<String?>(null) }

    val submit = {
        val normalized = RoomCodeValidator.normalizeStrict(code)
        if (!RoomCodeValidator.isValid(normalized)) {
            localError = "Kode room harus terdiri dari 6 karakter (huruf A–Z atau angka 0–9)."
        } else if (!isJoining) {
            localError = null
            onJoinRoom(normalized)
        }
    }

    Dialog(onDismissRequest = { if (!isJoining) onDismiss() }) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .liquidGlass(cornerRadius = 24.dp, strong = true, highContrast = highContrast)
                .padding(20.dp)
                .testTag("join_room_modal"),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Gabung Room",
                style = MaterialTheme.typography.titleLarge,
                color = SoreviaTextPrimary
            )
            Text(
                text = "Masukkan kode akses 6 karakter yang dibagikan oleh Host.",
                style = MaterialTheme.typography.bodySmall,
                color = SoreviaTextSecondary
            )

            OutlinedTextField(
                value = code,
                onValueChange = { incoming ->
                    code = RoomCodeValidator.normalizeInput(incoming)
                    localError = null
                },
                label = { Text("Kode Room (6 Karakter)") },
                placeholder = { Text("A7K9P2", color = SoreviaTextMuted) },
                singleLine = true,
                enabled = !isJoining,
                trailingIcon = {
                    if (code.isNotEmpty() && !isJoining) {
                        IconButton(onClick = { code = "" }) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Bersihkan kode",
                                tint = SoreviaTextSecondary
                            )
                        }
                    }
                },
                colors = roomModalFieldColors(),
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Characters,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(onDone = { submit() }),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("join_room_code_input")
            )

            val displayedError = localError ?: errorMessage
            if (!displayedError.isNullOrBlank()) {
                Text(
                    text = displayedError,
                    style = MaterialTheme.typography.bodySmall,
                    color = SoreviaAccent,
                    modifier = Modifier.testTag("join_room_error")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = onDismiss,
                    enabled = !isJoining
                ) {
                    Text("Batal", color = SoreviaTextSecondary)
                }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = submit,
                    enabled = RoomCodeValidator.isValid(code) && !isJoining,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SoreviaAccent,
                        contentColor = SoreviaBlack
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("join_room_submit_btn")
                ) {
                    if (isJoining) {
                        CircularProgressIndicator(
                            color = SoreviaBlack,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Bergabung...")
                    } else {
                        Text("Gabung Room")
                    }
                }
            }
        }
    }
}

@Composable
fun AddSongToRoomModal(
    catalogSongs: List<Song>,
    searchQuery: String,
    searchResults: List<Song>,
    isSearching: Boolean,
    highContrast: Boolean,
    onSearchQueryChange: (String) -> Unit,
    onDismiss: () -> Unit,
    onPlayNow: (Song) -> Unit,
    onAddToQueue: (Song) -> Unit
) {
    val candidates = remember(catalogSongs, searchQuery, searchResults) {
        val cleaned = searchQuery.trim().lowercase()
        val remoteCatalog = catalogSongs.filter { !it.isLocal }
        val localMatches = if (cleaned.isBlank()) {
            remoteCatalog
        } else {
            remoteCatalog.filter {
                it.title.lowercase().contains(cleaned) ||
                    it.artistName.lowercase().contains(cleaned) ||
                    it.albumTitle.lowercase().contains(cleaned)
            }
        }
        (searchResults.filter { !it.isLocal } + localMatches)
            .distinctBy { it.id }
            .take(50)
    }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 580.dp)
                .liquidGlass(cornerRadius = 24.dp, strong = true, highContrast = highContrast)
                .padding(18.dp)
                .testTag("room_add_song_modal"),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Pilih Lagu untuk Room",
                    style = MaterialTheme.typography.titleMedium,
                    color = SoreviaTextPrimary
                )
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Tutup",
                        tint = SoreviaTextSecondary
                    )
                }
            }

            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchQueryChange,
                placeholder = { Text("Cari lagu atau artis...", color = SoreviaTextMuted) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = SoreviaTextSecondary) },
                trailingIcon = {
                    if (isSearching) {
                        CircularProgressIndicator(
                            color = SoreviaAccent,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp)
                        )
                    } else if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchQueryChange("") }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Bersihkan", tint = SoreviaTextSecondary)
                        }
                    }
                },
                singleLine = true,
                colors = roomModalFieldColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("room_add_song_search_input")
            )

            if (candidates.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .padding(vertical = 24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (isSearching) "Mencari lagu..." else "Belum ada lagu online yang cocok.",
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
                    items(candidates, key = { "room_pick_${it.id}" }) { song ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .liquidGlass(cornerRadius = 14.dp, highContrast = highContrast)
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SongArtwork(
                                coverUrl = song.coverUrl,
                                title = song.title,
                                accentHex = song.accentHex,
                                modifier = Modifier.size(40.dp),
                                cornerRadius = 10.dp
                            )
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
                            IconButton(
                                onClick = { onPlayNow(song) },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("room_add_song_play_${song.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = "Putar sekarang",
                                    tint = SoreviaAccent,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            IconButton(
                                onClick = { onAddToQueue(song) },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("room_add_song_queue_${song.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.PlaylistAdd,
                                    contentDescription = "Tambah ke antrean room",
                                    tint = SoreviaTextPrimary,
                                    modifier = Modifier.size(20.dp)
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
private fun roomModalFieldColors() = OutlinedTextFieldDefaults.colors(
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
