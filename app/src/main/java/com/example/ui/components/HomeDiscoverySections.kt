package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WbSunny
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.GenreCategory
import com.example.data.model.GreetingInfo
import com.example.data.model.ListeningStreakState
import com.example.data.model.LivePerformanceItem
import com.example.data.model.MoodCategory
import com.example.data.model.MusicVideoItem
import com.example.data.model.Song
import com.example.data.model.SongMix
import com.example.data.model.WeatherMoodBucket
import com.example.data.model.WeatherSectionState
import com.example.data.model.formatDuration
import com.example.ui.theme.SoreviaAccent
import com.example.ui.theme.SoreviaAccentTint
import com.example.ui.theme.SoreviaBlack
import com.example.ui.theme.SoreviaGlassBorder
import com.example.ui.theme.SoreviaGlassStrong
import com.example.ui.theme.SoreviaTextMuted
import com.example.ui.theme.SoreviaTextPrimary
import com.example.ui.theme.SoreviaTextSecondary
import com.example.ui.theme.glassClickable
import com.example.ui.theme.liquidGlass

@Composable
fun HomeGreetingSection(
    greetingInfo: GreetingInfo,
    isRefreshing: Boolean,
    highContrast: Boolean,
    onRefreshClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .testTag("home_greeting_header"),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SoreviaLogoMark(size = 34.dp)
            Spacer(modifier = Modifier.width(12.dp))
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (greetingInfo.dateLabel.isNotBlank()) {
                        Text(
                            text = greetingInfo.dateLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = SoreviaTextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("home_greeting_date")
                        )
                    }
                    if (greetingInfo.wibTimeLabel.isNotBlank()) {
                        Text(
                            text = "• ${greetingInfo.wibTimeLabel}",
                            style = MaterialTheme.typography.labelSmall,
                            color = SoreviaTextMuted,
                            maxLines = 1,
                            modifier = Modifier.testTag("home_greeting_wib_time")
                        )
                    }
                }
                Text(
                    text = greetingInfo.displayGreeting,
                    style = MaterialTheme.typography.titleLarge,
                    color = SoreviaTextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("home_greeting_text")
                )
            }
        }
        Spacer(modifier = Modifier.width(10.dp))
        IconButton(
            onClick = onRefreshClick,
            enabled = !isRefreshing,
            modifier = Modifier
                .size(48.dp)
                .liquidGlass(cornerRadius = 24.dp, highContrast = highContrast)
                .testTag("home_refresh_catalog_btn")
        ) {
            if (isRefreshing) {
                CircularProgressIndicator(
                    color = SoreviaAccent,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(18.dp)
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = "Perbarui beranda dan katalog musik",
                    tint = SoreviaTextPrimary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
fun HomeSectionHeader(
    title: String,
    subtitle: String? = null,
    badge: String? = null,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = SoreviaTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!badge.isNullOrBlank()) {
                    Text(
                        text = badge,
                        style = MaterialTheme.typography.labelSmall,
                        color = SoreviaTextPrimary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(SoreviaAccentTint)
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
            if (actionLabel != null && onActionClick != null) {
                TextButton(
                    onClick = onActionClick,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Text(
                        text = actionLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = SoreviaTextSecondary
                    )
                }
            }
        }
        if (!subtitle.isNullOrBlank()) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = SoreviaTextSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun BmkgWeatherMusicCard(
    state: WeatherSectionState,
    currentSongId: String?,
    isPlaying: Boolean,
    highContrast: Boolean,
    onRequestLocation: () -> Unit,
    onOpenCityPicker: () -> Unit,
    onRetry: () -> Unit,
    onPlaySong: (Song, List<Song>) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .liquidGlass(cornerRadius = 22.dp, strong = true, highContrast = highContrast)
            .padding(16.dp)
            .testTag("home_weather_card"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        val forecast = state.forecast
        val weatherIcon = when (forecast?.moodBucket) {
            WeatherMoodBucket.RAINY -> Icons.Rounded.WaterDrop
            WeatherMoodBucket.CLEAR_BRIGHT -> Icons.Rounded.WbSunny
            WeatherMoodBucket.NIGHT_CHILL -> Icons.Rounded.NightsStay
            WeatherMoodBucket.CLOUDY_COOL, null -> Icons.Rounded.Cloud
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .liquidGlass(cornerRadius = 15.dp, strong = true, highContrast = highContrast),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = weatherIcon,
                        contentDescription = forecast?.conditionDesc ?: "Cuaca BMKG",
                        tint = SoreviaAccent,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = forecast?.region?.cityName ?: state.selectedRegion?.cityName ?: "Wilayah Indonesia",
                            style = MaterialTheme.typography.titleMedium,
                            color = SoreviaTextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Sumber: BMKG",
                            style = MaterialTheme.typography.labelSmall,
                            color = SoreviaTextPrimary,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(SoreviaAccentTint)
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                .testTag("bmkg_attribution_badge")
                        )
                    }
                    val subtitleLine = when {
                        forecast != null ->
                            "${forecast.conditionDesc} • ${forecast.temperatureCelsius}°C • ${forecast.updatedAtLabel}"
                        state.isLoading ->
                            "Mengambil prakiraan cuaca resmi BMKG..."
                        else ->
                            "Status prakiraan cuaca BMKG"
                    }
                    Text(
                        text = subtitleLine,
                        style = MaterialTheme.typography.bodySmall,
                        color = SoreviaTextSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    val wibUpdated = forecast?.fetchedAtWibLabel?.ifBlank { state.lastUpdatedWibLabel }.orEmpty()
                    if (forecast != null && wibUpdated.isNotBlank()) {
                        Text(
                            text = "Diperbarui $wibUpdated",
                            style = MaterialTheme.typography.labelSmall,
                            color = SoreviaTextMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("bmkg_wib_updated_label")
                        )
                    }
                }
            }
            if (forecast != null) {
                Text(
                    text = "${forecast.temperatureCelsius}°",
                    style = MaterialTheme.typography.headlineMedium,
                    color = SoreviaAccent
                )
            }
        }

        if (forecast != null) {
            Text(
                text = forecast.atmosphericPrompt,
                style = MaterialTheme.typography.bodyMedium,
                color = SoreviaTextPrimary
            )
            if (state.isShowingLastKnown && !state.errorMessage.isNullOrBlank()) {
                Text(
                    text = state.errorMessage,
                    style = MaterialTheme.typography.labelSmall,
                    color = SoreviaTextMuted
                )
            }
        } else if (!state.isLoading) {
            Text(
                text = state.errorMessage ?: "Informasi cuaca sementara tidak tersedia.",
                style = MaterialTheme.typography.bodySmall,
                color = SoreviaTextSecondary,
                modifier = Modifier.testTag("bmkg_unavailable_text")
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(
                onClick = onRequestLocation,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .testTag("weather_use_location_btn")
            ) {
                Icon(Icons.Rounded.LocationOn, null, tint = SoreviaTextPrimary, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (forecast?.usedDeviceLocation == true) "Lokasi Aktif" else "Lokasi Saya",
                    color = SoreviaTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            OutlinedButton(
                onClick = onOpenCityPicker,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .testTag("weather_pick_city_btn")
            ) {
                Text(
                    text = "Pilih Kota",
                    color = SoreviaTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(
                onClick = onRetry,
                enabled = !state.isLoading,
                modifier = Modifier
                    .size(48.dp)
                    .liquidGlass(cornerRadius = 12.dp, highContrast = highContrast)
                    .testTag("weather_retry_btn")
            ) {
                if (state.isLoading) {
                    CircularProgressIndicator(
                        color = SoreviaAccent,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(16.dp)
                    )
                } else {
                    Icon(Icons.Rounded.Refresh, "Muat ulang cuaca BMKG", tint = SoreviaTextPrimary)
                }
            }
        }

        if (state.isLoading && state.songs.isEmpty()) {
            HomeSectionSkeletonRow(highContrast = highContrast, compactCards = true)
        } else if (state.songs.isNotEmpty()) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(state.songs, key = { "wx_${it.id}" }) { song ->
                    CompactHorizontalSongTile(
                        song = song,
                        tag = forecast?.moodBucket?.badge ?: "CUACA",
                        isCurrentSong = currentSongId == song.id,
                        isPlaying = isPlaying,
                        highContrast = highContrast,
                        onClick = { onPlaySong(song, state.songs) }
                    )
                }
            }
        }
    }
}

@Composable
fun ListeningStreakCard(
    streak: ListeningStreakState,
    highContrast: Boolean,
    onRefreshSync: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .liquidGlass(cornerRadius = 22.dp, strong = true, highContrast = highContrast)
            .padding(16.dp)
            .testTag("home_streak_card"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(if (streak.currentStreak > 0) SoreviaAccent else SoreviaGlassStrong),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.LocalFireDepartment,
                        contentDescription = "Ikon streak mendengarkan",
                        tint = if (streak.currentStreak > 0) SoreviaBlack else SoreviaTextPrimary,
                        modifier = Modifier.size(26.dp)
                    )
                }
                Column {
                    Text(
                        text = "${streak.currentStreak} Hari Streak",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = SoreviaTextPrimary,
                        modifier = Modifier.testTag("streak_count_text")
                    )
                    Text(
                        text = streak.statusBadge,
                        style = MaterialTheme.typography.bodySmall,
                        color = SoreviaTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "Rekor ${streak.longestStreak} hari",
                    style = MaterialTheme.typography.labelMedium,
                    color = SoreviaTextPrimary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(SoreviaAccentTint)
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                        .testTag("streak_longest_text")
                )
            }
        }

        // 7-day calendar row
        if (streak.recentSevenDays.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                streak.recentSevenDays.forEach { day ->
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = day.dayShortLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (day.isToday) SoreviaTextPrimary else SoreviaTextSecondary
                        )
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(
                                    when {
                                        day.isActive -> SoreviaAccent
                                        else -> SoreviaGlassStrong
                                    }
                                )
                                .border(
                                    width = if (day.isToday) 1.5.dp else 0.5.dp,
                                    color = if (day.isToday) SoreviaAccent else SoreviaGlassBorder,
                                    shape = CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (day.isActive) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = "Aktif ${day.isoDate}",
                                    tint = SoreviaBlack,
                                    modifier = Modifier.size(16.dp)
                                )
                            } else {
                                Text(
                                    text = day.dayOfMonth,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SoreviaTextSecondary
                                )
                            }
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = streak.ruleHint,
                style = MaterialTheme.typography.bodySmall,
                color = SoreviaTextMuted,
                modifier = Modifier.weight(1f)
            )
            if (streak.isSyncing) {
                CircularProgressIndicator(
                    color = SoreviaAccent,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(18.dp)
                )
            } else {
                IconButton(
                    onClick = onRefreshSync,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Sinkronkan streak harian",
                        tint = SoreviaTextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun CompactHorizontalSongTile(
    song: Song,
    tag: String? = null,
    isCurrentSong: Boolean,
    isPlaying: Boolean,
    highContrast: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .width(228.dp)
            .liquidGlass(cornerRadius = 16.dp, strong = isCurrentSong, highContrast = highContrast)
            .glassClickable(onClick = onClick)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        SongArtwork(
            coverUrl = song.coverUrl,
            title = song.title,
            modifier = Modifier.size(48.dp),
            cornerRadius = 10.dp,
            isPlaying = isCurrentSong && isPlaying
        )
        Column(modifier = Modifier.weight(1f)) {
            if (!tag.isNullOrBlank()) {
                Text(
                    text = tag,
                    style = MaterialTheme.typography.labelSmall,
                    color = SoreviaTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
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
    }
}

@Composable
fun SongMixCard(
    mix: SongMix,
    highContrast: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .width(162.dp)
            .liquidGlass(cornerRadius = 20.dp, highContrast = highContrast)
            .glassClickable(onClick = onClick)
            .padding(10.dp)
            .testTag("mix_card_${mix.id}")
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            SongArtwork(
                coverUrl = mix.coverUrl,
                title = mix.title,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(136.dp),
                cornerRadius = 14.dp
            )
            Text(
                text = mix.badge,
                style = MaterialTheme.typography.labelSmall,
                color = SoreviaTextPrimary,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(8.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(SoreviaBlack.copy(alpha = 0.78f))
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = mix.title,
            style = MaterialTheme.typography.titleSmall,
            color = SoreviaTextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = "${mix.songs.size} lagu • ${mix.subtitle}",
            style = MaterialTheme.typography.bodySmall,
            color = SoreviaTextSecondary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun MusicVideoCard(
    item: MusicVideoItem,
    isCurrentSong: Boolean,
    isPlaying: Boolean,
    highContrast: Boolean,
    onPlayAudio: () -> Unit,
    onOpenWatchUrl: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .width(244.dp)
            .liquidGlass(cornerRadius = 20.dp, strong = isCurrentSong, highContrast = highContrast)
            .glassClickable(onClick = onPlayAudio)
            .padding(10.dp)
            .testTag("mv_card_${item.id}")
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            SongArtwork(
                coverUrl = item.thumbnailUrl,
                title = item.title,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(136.dp),
                cornerRadius = 14.dp,
                isPlaying = isCurrentSong && isPlaying
            )
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(8.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(SoreviaBlack.copy(alpha = 0.8f))
                    .padding(horizontal = 6.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(Icons.Rounded.Videocam, null, tint = SoreviaAccent, modifier = Modifier.size(12.dp))
                Text(
                    text = "MV",
                    style = MaterialTheme.typography.labelSmall,
                    color = SoreviaAccent
                )
            }
            if (item.durationMs > 0L) {
                Text(
                    text = formatDuration(item.durationMs),
                    style = MaterialTheme.typography.labelSmall,
                    color = SoreviaAccent,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(8.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(SoreviaBlack.copy(alpha = 0.82f))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = item.title,
            style = MaterialTheme.typography.titleSmall,
            color = SoreviaTextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = item.artistName,
            style = MaterialTheme.typography.bodySmall,
            color = SoreviaTextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Button(
                onClick = onPlayAudio,
                colors = ButtonDefaults.buttonColors(
                    containerColor = SoreviaAccent,
                    contentColor = SoreviaBlack
                ),
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
            ) {
                Icon(Icons.Rounded.PlayArrow, null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Putar", style = MaterialTheme.typography.labelSmall)
            }
            IconButton(
                onClick = onOpenWatchUrl,
                modifier = Modifier
                    .size(48.dp)
                    .liquidGlass(cornerRadius = 10.dp, highContrast = highContrast)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                    contentDescription = "Tonton video ${item.title}",
                    tint = SoreviaTextPrimary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
fun LivePerformanceCard(
    item: LivePerformanceItem,
    isCurrentSong: Boolean,
    isPlaying: Boolean,
    highContrast: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .width(158.dp)
            .liquidGlass(cornerRadius = 20.dp, strong = isCurrentSong, highContrast = highContrast)
            .glassClickable(onClick = onClick)
            .padding(10.dp)
            .testTag("live_card_${item.id}")
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            SongArtwork(
                coverUrl = item.coverUrl,
                title = item.title,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(136.dp),
                cornerRadius = 14.dp,
                isPlaying = isCurrentSong && isPlaying
            )
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(8.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(SoreviaBlack.copy(alpha = 0.82f))
                    .padding(horizontal = 6.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(Icons.Rounded.Mic, null, tint = SoreviaAccent, modifier = Modifier.size(12.dp))
                Text(
                    text = item.performanceTag,
                    style = MaterialTheme.typography.labelSmall,
                    color = SoreviaAccent
                )
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = item.title,
            style = MaterialTheme.typography.titleSmall,
            color = SoreviaTextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = item.artistName,
            style = MaterialTheme.typography.bodySmall,
            color = SoreviaTextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun MoodCategoryCard(
    mood: MoodCategory,
    highContrast: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .width(148.dp)
            .liquidGlass(cornerRadius = 18.dp, highContrast = highContrast)
            .glassClickable(onClick = onClick)
            .padding(12.dp)
            .testTag("mood_card_${mood.id}"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .liquidGlass(cornerRadius = 10.dp, strong = true, highContrast = highContrast),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.AutoAwesome, null, tint = SoreviaAccent, modifier = Modifier.size(18.dp))
            }
            Text(
                text = mood.emblemTag,
                style = MaterialTheme.typography.labelSmall,
                color = SoreviaTextSecondary
            )
        }
        Text(
            text = mood.name,
            style = MaterialTheme.typography.titleSmall,
            color = SoreviaTextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = mood.description,
            style = MaterialTheme.typography.bodySmall,
            color = SoreviaTextSecondary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun GenreCategoryCard(
    genre: GenreCategory,
    highContrast: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .width(156.dp)
            .liquidGlass(cornerRadius = 18.dp, highContrast = highContrast)
            .glassClickable(onClick = onClick)
            .padding(12.dp)
            .testTag("genre_card_${genre.id}"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .liquidGlass(cornerRadius = 10.dp, strong = true, highContrast = highContrast),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.GraphicEq, null, tint = SoreviaAccent, modifier = Modifier.size(18.dp))
            }
            Text(
                text = genre.emblemTag,
                style = MaterialTheme.typography.labelSmall,
                color = SoreviaTextSecondary
            )
        }
        Text(
            text = genre.name,
            style = MaterialTheme.typography.titleSmall,
            color = SoreviaTextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = genre.description,
            style = MaterialTheme.typography.bodySmall,
            color = SoreviaTextSecondary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun TaggedFeaturedSongCard(
    song: Song,
    badge: String,
    isCurrentSong: Boolean,
    isPlaying: Boolean,
    highContrast: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .width(158.dp)
            .liquidGlass(cornerRadius = 20.dp, strong = isCurrentSong, highContrast = highContrast)
            .glassClickable(onClick = onClick)
            .padding(10.dp)
            .testTag("tagged_music_card_${song.id}")
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            SongArtwork(
                coverUrl = song.coverUrl,
                title = song.title,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(136.dp),
                cornerRadius = 14.dp,
                isPlaying = isCurrentSong && isPlaying
            )
            Text(
                text = badge,
                style = MaterialTheme.typography.labelSmall,
                color = SoreviaAccent,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(8.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(SoreviaBlack.copy(alpha = 0.82f))
                    .padding(horizontal = 6.dp, vertical = 2.dp)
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
        Text(
            text = song.artistName,
            style = MaterialTheme.typography.bodySmall,
            color = SoreviaTextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun HomeSectionSkeletonRow(
    highContrast: Boolean,
    compactCards: Boolean = false
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = if (compactCards) 0.dp else 20.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(3) {
            Column(
                modifier = Modifier
                    .width(if (compactCards) 200.dp else 156.dp)
                    .liquidGlass(cornerRadius = 18.dp, highContrast = highContrast)
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(if (compactCards) 56.dp else 120.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.White.copy(alpha = 0.08f))
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.7f)
                        .height(12.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color.White.copy(alpha = 0.1f))
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.45f)
                        .height(10.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(Color.White.copy(alpha = 0.06f))
                )
            }
        }
    }
}

@Composable
fun HomeSectionErrorCard(
    message: String,
    highContrast: Boolean,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .liquidGlass(cornerRadius = 18.dp, highContrast = highContrast)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(Icons.Rounded.MusicNote, null, tint = SoreviaTextSecondary, modifier = Modifier.size(20.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = SoreviaTextSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        TextButton(
            onClick = onRetry,
            modifier = Modifier.minimumInteractiveComponentSize()
        ) {
            Text("Coba Lagi", color = SoreviaAccent)
        }
    }
}
