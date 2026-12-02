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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.data.model.BmkgRegion
import com.example.data.model.DiscoveryDetailKind
import com.example.data.model.DiscoveryDetailModalState
import com.example.data.model.Song
import com.example.data.remote.BmkgWeatherService
import com.example.ui.theme.LiquidGlassAmbientBackdrop
import com.example.ui.theme.SoreviaAccent
import com.example.ui.theme.SoreviaAccentTint
import com.example.ui.theme.SoreviaBlack
import com.example.ui.theme.SoreviaTextPrimary
import com.example.ui.theme.SoreviaTextSecondary
import com.example.ui.theme.glassClickable
import com.example.ui.theme.liquidGlass

@Composable
fun BmkgCityPickerModal(
    selectedAdm4: String?,
    highContrast: Boolean,
    onSelectRegion: (BmkgRegion) -> Unit,
    onUseDeviceLocation: () -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .liquidGlass(cornerRadius = 24.dp, strong = true, highContrast = highContrast)
                .padding(18.dp)
                .testTag("bmkg_city_picker_modal"),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Pilih Wilayah Cuaca (BMKG)",
                style = MaterialTheme.typography.titleLarge,
                color = SoreviaTextPrimary
            )
            Text(
                text = "Data prakiraan cuaca resmi diambil langsung dari API BMKG (api.bmkg.go.id).",
                style = MaterialTheme.typography.bodySmall,
                color = SoreviaTextSecondary
            )
            OutlinedButton(
                onClick = onUseDeviceLocation,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
            ) {
                Icon(Icons.Rounded.LocationOn, null, tint = SoreviaAccent, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Gunakan Lokasi Perangkat", color = SoreviaTextPrimary)
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(320.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(BmkgWeatherService.VERIFIED_REGIONS, key = { it.adm4 }) { region ->
                    val isSelected = region.adm4 == selectedAdm4
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .liquidGlass(cornerRadius = 14.dp, strong = isSelected, highContrast = highContrast)
                            .glassClickable { onSelectRegion(region) }
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                            .testTag("bmkg_city_${region.adm4}"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = region.cityName,
                                style = MaterialTheme.typography.titleSmall,
                                color = SoreviaTextPrimary
                            )
                            Text(
                                text = "${region.districtLabel}, ${region.province}",
                                style = MaterialTheme.typography.bodySmall,
                                color = SoreviaTextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (isSelected) {
                            Icon(Icons.Rounded.Check, "Dipilih", tint = SoreviaAccent)
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Text("Tutup", color = SoreviaTextSecondary)
                }
            }
        }
    }
}

@Composable
fun DiscoveryDetailModal(
    state: DiscoveryDetailModalState,
    currentSongId: String?,
    isPlaying: Boolean,
    highContrast: Boolean,
    compact: Boolean,
    onDismiss: () -> Unit,
    onRetry: () -> Unit,
    onLoadMore: () -> Unit,
    onPlaySong: (Song, List<Song>) -> Unit,
    onShufflePlay: (List<Song>) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onAddToPlaylist: (Song) -> Unit,
    onAddToQueue: (Song) -> Unit,
    onPlayNext: (Song) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onDismiss)

    val kindLabel = when (state.kind) {
        DiscoveryDetailKind.MIX -> "SONG MIX"
        DiscoveryDetailKind.MOOD -> "SUASANA / MOOD"
        DiscoveryDetailKind.GENRE -> "GENRE MUSIK"
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("discovery_detail_modal")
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
                        .testTag("discovery_detail_back")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Kembali",
                        tint = SoreviaTextPrimary
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = state.title,
                    style = MaterialTheme.typography.titleLarge,
                    color = SoreviaTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("discovery_detail_list"),
                contentPadding = PaddingValues(top = 8.dp, bottom = 164.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                            .liquidGlass(cornerRadius = 22.dp, strong = true, highContrast = highContrast)
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = kindLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = SoreviaTextPrimary,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(SoreviaAccentTint)
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                            Text(
                                text = "${state.songs.size} lagu tersedia",
                                style = MaterialTheme.typography.labelSmall,
                                color = SoreviaTextSecondary,
                                modifier = Modifier.testTag("discovery_detail_song_count")
                            )
                        }
                        Text(
                            text = state.title,
                            style = MaterialTheme.typography.headlineMedium,
                            color = SoreviaTextPrimary
                        )
                        Text(
                            text = state.subtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = SoreviaTextSecondary
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = {
                                    state.songs.firstOrNull()?.let { first ->
                                        onPlaySong(first, state.songs)
                                    }
                                },
                                enabled = state.songs.isNotEmpty(),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = SoreviaAccent,
                                    contentColor = SoreviaBlack
                                ),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                            ) {
                                Icon(Icons.Rounded.PlayArrow, null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Putar Semua")
                            }
                            OutlinedButton(
                                onClick = { onShufflePlay(state.songs) },
                                enabled = state.songs.isNotEmpty(),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                            ) {
                                Icon(Icons.Rounded.Shuffle, null, tint = SoreviaTextPrimary, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Acak", color = SoreviaTextPrimary)
                            }
                        }
                    }
                }

                if (state.isLoading) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(36.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CircularProgressIndicator(color = SoreviaAccent)
                                Text(
                                    text = "Mengambil daftar lagu dari API musik...",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SoreviaTextSecondary
                                )
                            }
                        }
                    }
                } else if (!state.errorMessage.isNullOrBlank() && state.songs.isEmpty()) {
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp)
                                .liquidGlass(cornerRadius = 18.dp, highContrast = highContrast)
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = state.errorMessage,
                                style = MaterialTheme.typography.bodyMedium,
                                color = SoreviaTextSecondary
                            )
                            Button(
                                onClick = onRetry,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = SoreviaAccent,
                                    contentColor = SoreviaBlack
                                )
                            ) {
                                Icon(Icons.Rounded.Refresh, null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Coba Lagi")
                            }
                        }
                    }
                } else {
                    items(state.songs, key = { "detail_${it.id}" }) { song ->
                        Box(modifier = Modifier.padding(horizontal = 20.dp)) {
                            SongCard(
                                song = song,
                                isCurrentSong = song.id == currentSongId,
                                isPlaying = isPlaying,
                                highContrast = highContrast,
                                compact = compact,
                                onPlayClick = { onPlaySong(song, state.songs) },
                                onFavoriteClick = { onToggleFavorite(song.id) },
                                onAddToPlaylistClick = { onAddToPlaylist(song) },
                                onAddToQueueClick = { onAddToQueue(song) },
                                onPlayNextClick = { onPlayNext(song) }
                            )
                        }
                    }

                    if (state.canLoadMore) {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp, vertical = 6.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                OutlinedButton(
                                    onClick = onLoadMore,
                                    enabled = !state.isLoadingMore,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .minimumInteractiveComponentSize()
                                        .testTag("discovery_load_more_btn")
                                ) {
                                    if (state.isLoadingMore) {
                                        CircularProgressIndicator(
                                            color = SoreviaAccent,
                                            strokeWidth = 2.dp,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("Memuat lebih banyak...", color = SoreviaTextPrimary)
                                    } else {
                                        Text("Muat Lebih Banyak Lagu", color = SoreviaTextPrimary)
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
