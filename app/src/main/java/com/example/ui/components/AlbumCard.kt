package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.Album
import com.example.ui.theme.SoreviaTextMuted
import com.example.ui.theme.SoreviaTextPrimary
import com.example.ui.theme.SoreviaTextSecondary
import com.example.ui.theme.glassClickable
import com.example.ui.theme.liquidGlass

@Composable
fun AlbumCard(
    album: Album,
    onPlayClick: () -> Unit,
    onToggleSave: () -> Unit,
    highContrast: Boolean = false,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .width(162.dp)
            .liquidGlass(cornerRadius = 20.dp, highContrast = highContrast)
            .glassClickable(onClick = onPlayClick)
            .padding(10.dp)
            .testTag("album_card_${album.id}")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(136.dp)
                .liquidGlass(cornerRadius = 14.dp, strong = true, highContrast = highContrast),
            contentAlignment = Alignment.Center
        ) {
            if (!album.coverUrl.isNullOrBlank()) {
                SongArtwork(
                    coverUrl = album.coverUrl,
                    title = album.title,
                    modifier = Modifier.fillMaxSize(),
                    cornerRadius = 14.dp
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.Album,
                    contentDescription = album.title,
                    tint = SoreviaTextPrimary,
                    modifier = Modifier.size(40.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = album.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = SoreviaTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${album.artistName} • ${album.releaseYear}",
                    style = MaterialTheme.typography.bodySmall,
                    color = SoreviaTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(
                onClick = onToggleSave,
                modifier = Modifier
                    .size(44.dp)
                    .testTag("save_album_${album.id}")
            ) {
                Icon(
                    imageVector = if (album.isSaved) Icons.Rounded.Bookmark else Icons.Outlined.BookmarkBorder,
                    contentDescription = if (album.isSaved) "Hapus album tersimpan" else "Simpan album",
                    tint = if (album.isSaved) SoreviaTextPrimary else SoreviaTextMuted,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
