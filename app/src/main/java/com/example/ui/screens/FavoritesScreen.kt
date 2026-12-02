package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.Song
import com.example.data.model.SortOption
import com.example.ui.components.EmptyState
import com.example.ui.components.Header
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
fun FavoritesScreen(
    uiState: SoreviaUiState,
    onPlaySong: (Song, List<Song>) -> Unit,
    onShufflePlay: (List<Song>) -> Unit,
    onSelectSort: (SortOption) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onAddToPlaylist: (Song) -> Unit,
    onAddToQueue: (Song) -> Unit,
    onPlayNext: (Song) -> Unit = {},
    onOpenExplore: () -> Unit,
    modifier: Modifier = Modifier
) {
    val favorites = uiState.favoriteSongs
    val hc = uiState.highContrastGlass
    val compact = uiState.compactLayout
    var sortMenuExpanded by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(top = 14.dp, bottom = 164.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Header(
                title = "Favorites",
                subtitle = if (uiState.session.isSignedIn) "Tersinkron ke akun Supabase" else "Tersimpan di perangkat",
                showBrandMark = false,
                trailingContent = {
                    Box {
                        Row(
                            modifier = Modifier
                                .liquidGlass(cornerRadius = 12.dp, highContrast = hc)
                                .glassClickable { sortMenuExpanded = true }
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                                .testTag("favorites_sort_button"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Sort, null, tint = SoreviaTextPrimary, modifier = Modifier.size(16.dp))
                            Text(uiState.favoritesSort.label, style = MaterialTheme.typography.labelSmall, color = SoreviaTextPrimary)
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
                                            color = if (uiState.favoritesSort == option) SoreviaAccent else SoreviaTextSecondary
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

        // Glass Summary & Play All / Shuffle Actions
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .liquidGlass(cornerRadius = 22.dp, strong = true, highContrast = hc)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .liquidGlass(cornerRadius = 14.dp, strong = true, highContrast = hc),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Favorite, null, tint = SoreviaAccent)
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "${favorites.size} Lagu Favorit",
                            style = MaterialTheme.typography.titleMedium,
                            color = SoreviaTextPrimary
                        )
                        Text(
                            text = "Putar berurutan atau acak kapan saja",
                            style = MaterialTheme.typography.bodySmall,
                            color = SoreviaTextSecondary
                        )
                    }
                }

                if (favorites.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { onPlaySong(favorites.first(), favorites) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = SoreviaAccent,
                                contentColor = SoreviaBlack
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                                .testTag("favorites_play_all")
                        ) {
                            Icon(Icons.Rounded.PlayArrow, null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Putar Semua")
                        }
                        OutlinedButton(
                            onClick = { onShufflePlay(favorites) },
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, SoreviaGlassBorder),
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                                .testTag("favorites_shuffle_btn")
                        ) {
                            Icon(Icons.Rounded.Shuffle, null, tint = SoreviaTextPrimary, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Acak", color = SoreviaTextPrimary)
                        }
                    }
                }
            }
        }

        if (favorites.isEmpty()) {
            item {
                Box(modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)) {
                    EmptyState(
                        title = "Belum ada lagu favorit",
                        message = "Simpan lagu yang Anda sukai dengan menekan ikon hati. Daftar favorit akan tersimpan otomatis.",
                        icon = Icons.Rounded.Favorite,
                        actionLabel = "Jelajahi Katalog",
                        onActionClick = onOpenExplore,
                        highContrast = hc
                    )
                }
            }
        } else {
            items(favorites, key = { "fav_${it.id}" }) { song ->
                Box(modifier = Modifier.padding(horizontal = 20.dp)) {
                    SongCard(
                        song = song,
                        isCurrentSong = uiState.playerState.currentSong?.id == song.id,
                        isPlaying = uiState.playerState.isPlaying,
                        highContrast = hc,
                        compact = compact,
                        onPlayClick = { onPlaySong(song, favorites) },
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
