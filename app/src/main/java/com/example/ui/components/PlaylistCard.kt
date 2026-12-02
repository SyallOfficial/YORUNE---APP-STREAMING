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
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.Playlist
import com.example.ui.theme.SoreviaAccent
import com.example.ui.theme.SoreviaAccentTint
import com.example.ui.theme.SoreviaBlack
import com.example.ui.theme.SoreviaTextPrimary
import com.example.ui.theme.SoreviaTextSecondary
import com.example.ui.theme.glassClickable
import com.example.ui.theme.liquidGlass

@Composable
fun PlaylistCard(
    playlist: Playlist,
    onClick: () -> Unit,
    onPlayClick: () -> Unit,
    highContrast: Boolean = false,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .width(176.dp)
            .liquidGlass(cornerRadius = 20.dp, highContrast = highContrast)
            .glassClickable(onClick = onClick)
            .padding(12.dp)
            .testTag("playlist_card_${playlist.id}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            SoreviaLogoMark(size = 26.dp)
            Text(
                text = if (playlist.isEditorial) "PUBLIK" else "${playlist.songIds.size} LAGU",
                style = MaterialTheme.typography.labelSmall,
                color = SoreviaTextPrimary,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(SoreviaAccentTint)
                    .padding(horizontal = 7.dp, vertical = 3.dp)
            )
        }
        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = playlist.name,
            style = MaterialTheme.typography.titleMedium,
            color = SoreviaTextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = playlist.description.ifBlank { "${playlist.songIds.size} lagu tersimpan" },
            style = MaterialTheme.typography.bodySmall,
            color = SoreviaTextSecondary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(SoreviaAccent)
                    .glassClickable(onClick = onPlayClick),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = "Putar ${playlist.name}",
                    tint = SoreviaBlack,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
fun PlaylistRowCard(
    playlist: Playlist,
    onClick: () -> Unit,
    onEditClick: (() -> Unit)? = null,
    subtitleOverride: String? = null,
    highContrast: Boolean = false,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .liquidGlass(cornerRadius = 18.dp, highContrast = highContrast)
            .glassClickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp)
            .testTag("library_playlist_${playlist.id}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (!playlist.coverUrl.isNullOrBlank()) {
            SongArtwork(
                coverUrl = playlist.coverUrl,
                title = playlist.name,
                modifier = Modifier.size(50.dp),
                cornerRadius = 12.dp
            )
        } else {
            Box(
                modifier = Modifier
                    .size(50.dp)
                    .liquidGlass(cornerRadius = 12.dp, strong = true, highContrast = highContrast),
                contentAlignment = Alignment.Center
            ) {
                if (playlist.isEditorial) {
                    SoreviaLogoMark(size = 24.dp)
                } else {
                    Icon(Icons.AutoMirrored.Rounded.QueueMusic, null, tint = SoreviaTextPrimary)
                }
            }
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = playlist.name,
                style = MaterialTheme.typography.titleSmall,
                color = SoreviaTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val baseMeta = subtitleOverride ?: buildString {
                append("${playlist.songIds.size} lagu")
                append(
                    when {
                        playlist.isEditorial -> " • Publik"
                        playlist.isPublic -> " • Publik"
                        else -> " • Pribadi"
                    }
                )
            }
            Text(
                text = baseMeta,
                style = MaterialTheme.typography.bodySmall,
                color = SoreviaTextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (onEditClick != null && !playlist.isEditorial) {
            IconButton(
                onClick = onEditClick,
                modifier = Modifier
                    .size(44.dp)
                    .testTag("edit_playlist_${playlist.id}")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Edit,
                    contentDescription = "Ubah playlist",
                    tint = SoreviaTextSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
