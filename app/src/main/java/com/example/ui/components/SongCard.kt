package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import com.example.data.model.DownloadProgressState
import com.example.data.model.DownloadStatus
import com.example.data.model.MusicSourceType
import com.example.data.model.Song
import com.example.data.model.formatDuration
import com.example.ui.theme.SoreviaAccent
import com.example.ui.theme.SoreviaAccentTint
import com.example.ui.theme.SoreviaBlack
import com.example.ui.theme.SoreviaSurfaceCard
import com.example.ui.theme.SoreviaTextMuted
import com.example.ui.theme.SoreviaTextPrimary
import com.example.ui.theme.SoreviaTextSecondary
import com.example.ui.theme.glassClickable
import com.example.ui.theme.liquidGlass

@Composable
fun SongCard(
    song: Song,
    isCurrentSong: Boolean,
    isPlaying: Boolean,
    onPlayClick: () -> Unit,
    onFavoriteClick: () -> Unit,
    onAddToPlaylistClick: () -> Unit,
    onAddToQueueClick: () -> Unit,
    onPlayNextClick: () -> Unit = {},
    highContrast: Boolean = false,
    compact: Boolean = false,
    isDownloaded: Boolean = false,
    downloadProgress: DownloadProgressState? = null,
    onDownloadClick: (() -> Unit)? = null,
    onDeleteDownloadClick: (() -> Unit)? = null,
    extraActionLabel: String? = null,
    onExtraActionClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val isDownloading = downloadProgress?.status == DownloadStatus.DOWNLOADING

    Row(
        modifier = modifier
            .fillMaxWidth()
            .liquidGlass(
                cornerRadius = 18.dp,
                strong = isCurrentSong,
                highContrast = highContrast
            )
            .glassClickable(onClick = onPlayClick)
            .padding(horizontal = 12.dp, vertical = if (compact) 8.dp else 11.dp)
            .testTag("song_row_${song.id}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SongArtwork(
            coverUrl = song.coverUrl,
            title = song.title,
            accentHex = song.accentHex,
            modifier = Modifier.size(if (compact) 46.dp else 54.dp),
            cornerRadius = 12.dp,
            isPlaying = isCurrentSong && isPlaying
        )

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = song.title,
                style = MaterialTheme.typography.titleSmall,
                color = SoreviaTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(3.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = song.sourceBadge,
                    style = MaterialTheme.typography.labelSmall,
                    color = SoreviaTextPrimary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(5.dp))
                        .background(SoreviaAccentTint)
                        .padding(horizontal = 5.dp, vertical = 1.dp)
                )
                if (isDownloaded) {
                    Text(
                        text = "OFFLINE",
                        style = MaterialTheme.typography.labelSmall,
                        color = SoreviaBlack,
                        modifier = Modifier
                            .clip(RoundedCornerShape(5.dp))
                            .background(SoreviaAccent)
                            .padding(horizontal = 5.dp, vertical = 1.dp)
                    )
                }
                val subText = if (isDownloading && downloadProgress != null) {
                    val pct = (downloadProgress.progress * 100f).toInt().coerceIn(0, 100)
                    "Mengunduh $pct% • ${song.artistName}"
                } else {
                    "${song.artistName} • ${formatDuration(song.durationMs)}"
                }
                Text(
                    text = subText,
                    style = MaterialTheme.typography.bodySmall,
                    color = SoreviaTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        if (isDownloading && downloadProgress != null) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .padding(6.dp),
                contentAlignment = Alignment.Center
            ) {
                if (downloadProgress.progress > 0f) {
                    CircularProgressIndicator(
                        progress = { downloadProgress.progress.coerceIn(0.05f, 1f) },
                        color = SoreviaAccent,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(18.dp)
                    )
                } else {
                    CircularProgressIndicator(
                        color = SoreviaAccent,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        } else if (isDownloaded) {
            Icon(
                imageVector = Icons.Rounded.CheckCircle,
                contentDescription = "Tersimpan offline",
                tint = SoreviaAccent,
                modifier = Modifier
                    .padding(end = 2.dp)
                    .size(16.dp)
            )
        }

        IconButton(
            onClick = onFavoriteClick,
            modifier = Modifier
                .size(48.dp)
                .testTag("fav_button_${song.id}")
        ) {
            Icon(
                imageVector = if (song.isFavorite) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
                contentDescription = if (song.isFavorite) "Hapus dari favorit" else "Tambah ke favorit",
                tint = if (song.isFavorite) SoreviaAccent else SoreviaTextMuted,
                modifier = Modifier.size(20.dp)
            )
        }

        Box {
            IconButton(
                onClick = { menuExpanded = true },
                modifier = Modifier
                    .size(48.dp)
                    .testTag("more_song_${song.id}")
            ) {
                Icon(
                    imageVector = Icons.Rounded.MoreVert,
                    contentDescription = "Menu lagu",
                    tint = SoreviaTextSecondary,
                    modifier = Modifier.size(20.dp)
                )
            }
            DropdownMenu(
                expanded = menuExpanded,
                onDismissRequest = { menuExpanded = false },
                containerColor = SoreviaSurfaceCard
            ) {
                DropdownMenuItem(
                    text = { Text("Putar Sekarang", color = SoreviaTextPrimary) },
                    leadingIcon = { Icon(Icons.Rounded.PlayArrow, null, tint = SoreviaAccent) },
                    onClick = {
                        menuExpanded = false
                        onPlayClick()
                    }
                )
                DropdownMenuItem(
                    text = { Text("Putar Berikutnya", color = SoreviaTextPrimary) },
                    leadingIcon = { Icon(Icons.Rounded.SkipNext, null, tint = SoreviaTextPrimary) },
                    onClick = {
                        menuExpanded = false
                        onPlayNextClick()
                    }
                )
                DropdownMenuItem(
                    text = { Text("Tambah ke Playlist", color = SoreviaTextPrimary) },
                    leadingIcon = { Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, null, tint = SoreviaTextSecondary) },
                    onClick = {
                        menuExpanded = false
                        onAddToPlaylistClick()
                    }
                )
                DropdownMenuItem(
                    text = { Text("Tambah ke Antrean", color = SoreviaTextPrimary) },
                    leadingIcon = { Icon(Icons.AutoMirrored.Rounded.QueueMusic, null, tint = SoreviaTextSecondary) },
                    onClick = {
                        menuExpanded = false
                        onAddToQueueClick()
                    }
                )
                if (song.sourceType == MusicSourceType.STREAMING) {
                    if (isDownloaded && onDeleteDownloadClick != null) {
                        DropdownMenuItem(
                            text = { Text("Hapus Unduhan", color = SoreviaTextPrimary) },
                            leadingIcon = { Icon(Icons.Rounded.DeleteOutline, null, tint = SoreviaTextSecondary) },
                            onClick = {
                                menuExpanded = false
                                onDeleteDownloadClick()
                            }
                        )
                    } else if (onDownloadClick != null) {
                        DropdownMenuItem(
                            text = {
                                Text(
                                    if (isDownloading) "Sedang Mengunduh..." else "Unduh Offline",
                                    color = SoreviaTextPrimary
                                )
                            },
                            leadingIcon = { Icon(Icons.Rounded.Download, null, tint = SoreviaAccent) },
                            enabled = !isDownloading,
                            onClick = {
                                menuExpanded = false
                                onDownloadClick()
                            }
                        )
                    }
                }
                if (extraActionLabel != null && onExtraActionClick != null) {
                    DropdownMenuItem(
                        text = { Text(extraActionLabel, color = SoreviaTextPrimary) },
                        onClick = {
                            menuExpanded = false
                            onExtraActionClick()
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun FeaturedSongCard(
    song: Song,
    isCurrentSong: Boolean,
    isPlaying: Boolean,
    onClick: () -> Unit,
    highContrast: Boolean = false,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .width(158.dp)
            .liquidGlass(cornerRadius = 20.dp, strong = isCurrentSong, highContrast = highContrast)
            .glassClickable(onClick = onClick)
            .padding(10.dp)
            .testTag("music_card_${song.id}")
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            SongArtwork(
                coverUrl = song.coverUrl,
                title = song.title,
                accentHex = song.accentHex,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(136.dp),
                cornerRadius = 14.dp,
                isPlaying = isCurrentSong && isPlaying
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(8.dp)
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(SoreviaAccent),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = "Putar ${song.title}",
                    tint = SoreviaBlack,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = song.title,
            style = MaterialTheme.typography.titleSmall,
            color = SoreviaTextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = song.artistName,
            style = MaterialTheme.typography.bodySmall,
            color = SoreviaTextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
