package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.LyricsState
import com.example.data.model.PlayerState
import com.example.data.model.RepeatMode
import com.example.data.model.Song
import com.example.data.model.formatDuration
import com.example.ui.theme.LiquidGlassAmbientBackdrop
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

@Composable
fun ExpandedPlayer(
    playerState: PlayerState,
    lyricsState: LyricsState = LyricsState(),
    onCollapse: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeek: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onVolumeChange: (Float) -> Unit,
    onToggleMute: () -> Unit,
    onStopPlayback: () -> Unit,
    onToggleFavorite: (String) -> Unit,
    onOpenQueue: () -> Unit,
    onAddToPlaylist: (Song) -> Unit,
    onRetryLyrics: () -> Unit = {},
    highContrast: Boolean = false,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onCollapse)
    val song = playerState.currentSong ?: return
    var showLyrics by remember { mutableStateOf(false) }

    val durationMs = playerState.durationMs.coerceAtLeast(1L)
    var isDraggingSeek by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }
    val currentFraction = if (isDraggingSeek) {
        dragFraction
    } else {
        (playerState.positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    }
    val displayPositionMs = if (isDraggingSeek) {
        (dragFraction * durationMs).toLong()
    } else {
        playerState.positionMs
    }

    Box(modifier = modifier.fillMaxSize()) {
        LiquidGlassAmbientBackdrop()

        Column(
            modifier = Modifier
                .widthIn(max = 560.dp)
                .align(Alignment.TopCenter)
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onCollapse,
                    modifier = Modifier
                        .size(48.dp)
                        .liquidGlass(cornerRadius = 24.dp, highContrast = highContrast)
                        .testTag("full_player_collapse")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = "Tutup pemutar",
                        tint = SoreviaTextPrimary,
                        modifier = Modifier.size(26.dp)
                    )
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "SEDANG DIPUTAR",
                        style = MaterialTheme.typography.labelSmall,
                        color = SoreviaTextPrimary
                    )
                    Text(
                        text = song.sourceBadge,
                        style = MaterialTheme.typography.bodySmall,
                        color = SoreviaTextSecondary
                    )
                }

                IconButton(
                    onClick = onOpenQueue,
                    modifier = Modifier
                        .size(48.dp)
                        .liquidGlass(cornerRadius = 24.dp, highContrast = highContrast)
                        .testTag("full_player_queue_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
                        contentDescription = "Buka antrean",
                        tint = SoreviaTextPrimary
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Switcher: Sampul vs Lirik
            Row(
                modifier = Modifier
                    .liquidGlass(cornerRadius = 14.dp, highContrast = highContrast)
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .then(if (!showLyrics) Modifier.background(SoreviaAccent) else Modifier)
                        .glassClickable { showLyrics = false }
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                        .testTag("full_player_tab_cover")
                ) {
                    Text(
                        text = "Sampul",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (!showLyrics) SoreviaBlack else SoreviaTextSecondary
                    )
                }
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .then(if (showLyrics) Modifier.background(SoreviaAccent) else Modifier)
                        .glassClickable { showLyrics = true }
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                        .testTag("full_player_tab_lyrics"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lyrics,
                        contentDescription = null,
                        tint = if (showLyrics) SoreviaBlack else SoreviaTextSecondary,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "Lirik",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (showLyrics) SoreviaBlack else SoreviaTextSecondary
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Glass Frame around Large Artwork or Lyrics stage
            val stageModifier = if (showLyrics) {
                Modifier
                    .fillMaxWidth()
                    .widthIn(max = 420.dp)
                    .heightIn(min = 320.dp, max = 380.dp)
                    .height(360.dp)
            } else {
                Modifier
                    .fillMaxWidth()
                    .widthIn(max = 340.dp)
                    .aspectRatio(1f)
            }

            Box(
                modifier = stageModifier
                    .liquidGlass(cornerRadius = 30.dp, strong = true, highContrast = highContrast)
                    .padding(10.dp)
            ) {
                AnimatedContent(
                    targetState = showLyrics,
                    transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(180)) },
                    label = "player_stage_mode"
                ) { isLyricsTab ->
                    if (!isLyricsTab) {
                        AnimatedContent(
                            targetState = song,
                            transitionSpec = {
                                (fadeIn(tween(280)) + scaleIn(initialScale = 0.94f, animationSpec = tween(280))) togetherWith
                                    (fadeOut(tween(200)) + scaleOut(targetScale = 0.96f, animationSpec = tween(200)))
                            },
                            contentKey = { it.id },
                            label = "expanded_artwork_transition"
                        ) { activeSong ->
                            SongArtwork(
                                coverUrl = activeSong.coverUrl,
                                title = activeSong.title,
                                accentHex = activeSong.accentHex,
                                modifier = Modifier.fillMaxSize(),
                                cornerRadius = 22.dp,
                                isPlaying = playerState.isPlaying
                            )
                        }
                    } else {
                        ExpandedLyricsPanel(
                            lyricsState = lyricsState,
                            positionMs = playerState.positionMs,
                            isPlaying = playerState.isPlaying,
                            highContrast = highContrast,
                            onSeekToSec = { sec -> onSeek((sec * 1000.0).toLong().coerceAtLeast(0L)) },
                            onRetryLyrics = onRetryLyrics
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = song.title,
                        style = MaterialTheme.typography.headlineMedium,
                        color = SoreviaTextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "${song.artistName} • ${song.albumTitle}",
                        style = MaterialTheme.typography.bodyLarge,
                        color = SoreviaTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                IconButton(
                    onClick = { onAddToPlaylist(song) },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("full_player_add_playlist")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.PlaylistAdd,
                        contentDescription = "Tambah ke playlist",
                        tint = SoreviaTextSecondary
                    )
                }

                IconButton(
                    onClick = { onToggleFavorite(song.id) },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("full_player_favorite")
                ) {
                    Icon(
                        imageVector = if (song.isFavorite) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
                        contentDescription = "Favorit",
                        tint = if (song.isFavorite) SoreviaAccent else SoreviaTextSecondary
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Slider(
                value = currentFraction,
                onValueChange = { fraction ->
                    isDraggingSeek = true
                    dragFraction = fraction
                },
                onValueChangeFinished = {
                    isDraggingSeek = false
                    onSeek((dragFraction * durationMs).toLong())
                },
                colors = SliderDefaults.colors(
                    thumbColor = SoreviaAccent,
                    activeTrackColor = SoreviaAccent,
                    inactiveTrackColor = SoreviaAccentTint
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("full_player_seek_slider")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = formatDuration(displayPositionMs),
                    style = MaterialTheme.typography.labelMedium,
                    color = SoreviaTextSecondary
                )
                Text(
                    text = formatDuration(playerState.durationMs),
                    style = MaterialTheme.typography.labelMedium,
                    color = SoreviaTextSecondary
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Liquid Glass Controls Panel
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlass(cornerRadius = 26.dp, strong = true, highContrast = highContrast)
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onToggleShuffle,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("full_player_shuffle")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Shuffle,
                        contentDescription = "Acak",
                        tint = if (playerState.shuffleEnabled) SoreviaAccent else SoreviaTextMuted
                    )
                }

                IconButton(
                    onClick = onPrevious,
                    modifier = Modifier
                        .size(52.dp)
                        .liquidGlass(cornerRadius = 26.dp, highContrast = highContrast)
                        .testTag("full_player_prev")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipPrevious,
                        contentDescription = "Sebelumnya",
                        tint = SoreviaTextPrimary,
                        modifier = Modifier.size(28.dp)
                    )
                }

                IconButton(
                    onClick = onPlayPause,
                    modifier = Modifier
                        .size(68.dp)
                        .clip(CircleShape)
                        .background(SoreviaAccent)
                        .testTag("full_player_play_pause")
                ) {
                    if (playerState.isBuffering && !playerState.isPlaying) {
                        CircularProgressIndicator(
                            color = SoreviaBlack,
                            strokeWidth = 3.dp,
                            modifier = Modifier.size(26.dp)
                        )
                    } else {
                        Icon(
                            imageVector = if (playerState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (playerState.isPlaying) "Jeda" else "Putar",
                            tint = SoreviaBlack,
                            modifier = Modifier.size(34.dp)
                        )
                    }
                }

                IconButton(
                    onClick = onNext,
                    modifier = Modifier
                        .size(52.dp)
                        .liquidGlass(cornerRadius = 26.dp, highContrast = highContrast)
                        .testTag("full_player_next")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipNext,
                        contentDescription = "Berikutnya",
                        tint = SoreviaTextPrimary,
                        modifier = Modifier.size(28.dp)
                    )
                }

                IconButton(
                    onClick = onCycleRepeat,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("full_player_repeat")
                ) {
                    Icon(
                        imageVector = if (playerState.repeatMode == RepeatMode.ONE) {
                            Icons.Rounded.RepeatOne
                        } else {
                            Icons.Rounded.Repeat
                        },
                        contentDescription = "Ulangi",
                        tint = if (playerState.repeatMode != RepeatMode.OFF) SoreviaAccent else SoreviaTextMuted
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Playback Mode Status Pills + Stop Action
            val repeatLabel = when (playerState.repeatMode) {
                RepeatMode.OFF -> "Ulangi: Mati"
                RepeatMode.ALL -> "Ulangi: Semua"
                RepeatMode.ONE -> "Ulangi: Satu"
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .liquidGlass(
                            cornerRadius = 14.dp,
                            strong = playerState.shuffleEnabled,
                            highContrast = highContrast
                        )
                        .glassClickable(onClick = onToggleShuffle)
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                        .testTag("full_player_shuffle_badge"),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (playerState.shuffleEnabled) "Acak: Aktif" else "Acak: Mati",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (playerState.shuffleEnabled) SoreviaAccent else SoreviaTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .liquidGlass(
                            cornerRadius = 14.dp,
                            strong = playerState.repeatMode != RepeatMode.OFF,
                            highContrast = highContrast
                        )
                        .glassClickable(onClick = onCycleRepeat)
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                        .testTag("full_player_repeat_badge"),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = repeatLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (playerState.repeatMode != RepeatMode.OFF) SoreviaAccent else SoreviaTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(
                    modifier = Modifier
                        .liquidGlass(cornerRadius = 14.dp, highContrast = highContrast)
                        .glassClickable(onClick = onStopPlayback)
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                        .testTag("full_player_stop"),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Stop,
                        contentDescription = "Hentikan pemutaran",
                        tint = SoreviaTextPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Stop",
                        style = MaterialTheme.typography.labelSmall,
                        color = SoreviaTextPrimary
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Volume & Mute Control Glass Bar
            val effectivelyMuted = playerState.isMuted || playerState.volume <= 0.001f
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlass(cornerRadius = 18.dp, highContrast = highContrast)
                    .padding(start = 6.dp, end = 14.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onToggleMute,
                    modifier = Modifier
                        .size(44.dp)
                        .testTag("full_player_mute_button")
                ) {
                    Icon(
                        imageVector = if (effectivelyMuted) {
                            Icons.AutoMirrored.Rounded.VolumeOff
                        } else {
                            Icons.AutoMirrored.Rounded.VolumeUp
                        },
                        contentDescription = if (effectivelyMuted) "Bunyikan audio" else "Bisukan audio",
                        tint = if (effectivelyMuted) SoreviaTextMuted else SoreviaAccent,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Slider(
                    value = if (playerState.isMuted) 0f else playerState.volume,
                    onValueChange = onVolumeChange,
                    colors = SliderDefaults.colors(
                        thumbColor = SoreviaAccent,
                        activeTrackColor = SoreviaAccent,
                        inactiveTrackColor = SoreviaAccentTint
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("full_player_volume_slider")
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (effectivelyMuted) "Bisukan" else "${(playerState.volume * 100).toInt()}%",
                    style = MaterialTheme.typography.labelSmall,
                    color = SoreviaTextSecondary
                )
            }

            val feedbackMessage = playerState.errorMessage ?: playerState.playbackNotice
            if (!feedbackMessage.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = feedbackMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = SoreviaTextPrimary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(SoreviaAccentTint)
                        .padding(12.dp)
                )
            }
        }
    }
}

@Composable
internal fun ExpandedLyricsPanel(
    lyricsState: LyricsState,
    positionMs: Long,
    isPlaying: Boolean = false,
    highContrast: Boolean = false,
    onSeekToSec: (Double) -> Unit,
    onRetryLyrics: () -> Unit = {}
) {
    val positionSec = positionMs / 1000.0
    val hasTimestamps = lyricsState.isSynced
    val activeIndex = remember(hasTimestamps, lyricsState.lines, positionMs) {
        if (hasTimestamps && lyricsState.lines.isNotEmpty()) {
            lyricsState.lines.indexOfLast { it.timeSec <= positionSec + 0.16 }
        } else {
            -1
        }
    }

    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    var autoScrollEnabled by remember(lyricsState.videoId) { mutableStateOf(true) }
    var programmaticScrolling by remember { mutableStateOf(false) }

    // Reset scroll position when song/lyrics source changes or jump straight to active verse
    LaunchedEffect(lyricsState.videoId, lyricsState.lines.size) {
        autoScrollEnabled = true
        if (lyricsState.lines.isNotEmpty()) {
            val initialTarget = if (hasTimestamps && activeIndex > 0) (activeIndex - 1).coerceAtLeast(0) else 0
            programmaticScrolling = true
            try {
                listState.scrollToItem(initialTarget)
            } finally {
                programmaticScrolling = false
            }
        }
    }

    // Pause auto-scroll when user manually scrolls, auto-resume after cooldown
    LaunchedEffect(listState, hasTimestamps, lyricsState.videoId) {
        if (!hasTimestamps) return@LaunchedEffect
        snapshotFlow { listState.isScrollInProgress }
            .distinctUntilChanged()
            .collect { scrolling ->
                if (scrolling && !programmaticScrolling) {
                    autoScrollEnabled = false
                } else if (!scrolling && !autoScrollEnabled) {
                    delay(3500L)
                    if (!listState.isScrollInProgress) {
                        autoScrollEnabled = true
                    }
                }
            }
    }

    // Smooth auto-follow active line when autoScrollEnabled
    LaunchedEffect(activeIndex, autoScrollEnabled, hasTimestamps) {
        if (autoScrollEnabled && hasTimestamps && activeIndex in lyricsState.lines.indices) {
            val targetIndex = (activeIndex - 1).coerceAtLeast(0)
            programmaticScrolling = true
            try {
                listState.animateScrollToItem(targetIndex)
            } finally {
                programmaticScrolling = false
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(22.dp))
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = if (highContrast) 0.10f else 0.06f),
                        SoreviaBlack.copy(alpha = 0.72f),
                        Color.White.copy(alpha = 0.03f)
                    )
                )
            )
            .border(1.dp, SoreviaGlassBorder.copy(alpha = 0.55f), RoundedCornerShape(22.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp)
            .testTag("full_player_lyrics_panel")
    ) {
        // Stage header bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val statusLabel = when {
                lyricsState.isLoading -> "MEMUAT LIRIK"
                lyricsState.isOfflineError -> "OFFLINE"
                !lyricsState.errorMessage.isNullOrBlank() -> "GANGGUAN"
                hasTimestamps -> "LIRIK TERSINKRON"
                lyricsState.lines.isNotEmpty() -> "LIRIK LAGU"
                else -> "LIRIK"
            }

            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color.White.copy(alpha = 0.09f))
                    .border(0.75.dp, SoreviaGlassBorder.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 9.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                if (hasTimestamps && isPlaying) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(SoreviaAccent)
                    )
                }
                Text(
                    text = statusLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = SoreviaTextPrimary
                )
            }

            if (hasTimestamps) {
                AnimatedVisibility(
                    visible = !autoScrollEnabled,
                    enter = fadeIn(tween(180)),
                    exit = fadeOut(tween(180))
                ) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(SoreviaAccent)
                            .glassClickable {
                                autoScrollEnabled = true
                                if (activeIndex in lyricsState.lines.indices) {
                                    coroutineScope.launch {
                                        programmaticScrolling = true
                                        try {
                                            listState.animateScrollToItem((activeIndex - 1).coerceAtLeast(0))
                                        } finally {
                                            programmaticScrolling = false
                                        }
                                    }
                                }
                            }
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                            .testTag("lyrics_auto_sync_chip"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Sinkron Otomatis",
                            style = MaterialTheme.typography.labelSmall,
                            color = SoreviaBlack,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                if (autoScrollEnabled) {
                    Text(
                        text = "Ketuk baris untuk lompat",
                        style = MaterialTheme.typography.labelSmall,
                        color = SoreviaTextMuted
                    )
                }
            }
        }

        // Main Stage Body
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            when {
                lyricsState.isLoading -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("lyrics_loading_state"),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(
                            color = SoreviaAccent,
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.size(28.dp)
                        )
                        Text(
                            text = "Memuat lirik lagu...",
                            style = MaterialTheme.typography.bodySmall,
                            color = SoreviaTextSecondary
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp, vertical = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            listOf(0.78f, 0.92f, 0.64f).forEach { fraction ->
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(fraction)
                                        .height(14.dp)
                                        .clip(RoundedCornerShape(7.dp))
                                        .background(Color.White.copy(alpha = 0.07f))
                                )
                            }
                        }
                    }
                }

                !lyricsState.errorMessage.isNullOrBlank() -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp)
                            .testTag("lyrics_error_state"),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(50.dp)
                                .liquidGlass(cornerRadius = 16.dp, strong = true, highContrast = highContrast),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (lyricsState.isOfflineError) Icons.Rounded.CloudOff else Icons.Rounded.ErrorOutline,
                                contentDescription = null,
                                tint = SoreviaTextPrimary,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Text(
                            text = if (lyricsState.isOfflineError) "Lirik Offline" else "Gagal Memuat Lirik",
                            style = MaterialTheme.typography.titleSmall,
                            color = SoreviaTextPrimary,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = lyricsState.errorMessage.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = SoreviaTextSecondary,
                            textAlign = TextAlign.Center
                        )
                        Button(
                            onClick = onRetryLyrics,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = SoreviaAccent,
                                contentColor = SoreviaBlack
                            ),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                            modifier = Modifier.testTag("lyrics_retry_button")
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Coba Lagi", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }

                lyricsState.lines.isEmpty() -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp)
                            .testTag("lyrics_empty_state"),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(50.dp)
                                .liquidGlass(cornerRadius = 16.dp, highContrast = highContrast),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Lyrics,
                                contentDescription = null,
                                tint = SoreviaTextMuted,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                        Text(
                            text = "Lirik tidak tersedia",
                            style = MaterialTheme.typography.titleSmall,
                            color = SoreviaTextPrimary
                        )
                        Text(
                            text = "Lirik untuk lagu ini belum tersedia.",
                            style = MaterialTheme.typography.bodySmall,
                            color = SoreviaTextSecondary,
                            textAlign = TextAlign.Center
                        )
                        Row(
                            modifier = Modifier
                                .padding(top = 4.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .liquidGlass(cornerRadius = 12.dp, highContrast = highContrast)
                                .glassClickable(onClick = onRetryLyrics)
                                .padding(horizontal = 14.dp, vertical = 8.dp)
                                .testTag("lyrics_refresh_button"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = null,
                                tint = SoreviaTextPrimary,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = "Muat Ulang",
                                style = MaterialTheme.typography.labelMedium,
                                color = SoreviaTextPrimary
                            )
                        }
                    }
                }

                else -> {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("lyrics_lines_list"),
                        contentPadding = PaddingValues(top = 12.dp, bottom = 56.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        itemsIndexed(
                            items = lyricsState.lines,
                            key = { idx, line -> "${lyricsState.videoId}_${idx}_${line.timeSec}" }
                        ) { idx, line ->
                            val isActive = hasTimestamps && idx == activeIndex
                            val isPast = hasTimestamps && activeIndex >= 0 && idx < activeIndex

                            val targetAlpha = when {
                                !hasTimestamps -> 0.92f
                                isActive -> 1f
                                isPast -> 0.36f
                                else -> 0.66f
                            }
                            val animatedAlpha by animateFloatAsState(
                                targetValue = targetAlpha,
                                animationSpec = tween(220),
                                label = "lyric_line_alpha"
                            )
                            val targetColor = when {
                                !hasTimestamps -> SoreviaTextPrimary
                                isActive -> SoreviaAccent
                                else -> SoreviaTextSecondary
                            }
                            val animatedColor by animateColorAsState(
                                targetValue = targetColor,
                                animationSpec = tween(220),
                                label = "lyric_line_color"
                            )

                            val baseMod = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .then(
                                    if (isActive) {
                                        Modifier
                                            .background(Color.White.copy(alpha = 0.12f))
                                            .border(
                                                width = 1.dp,
                                                color = Color.White.copy(alpha = 0.24f),
                                                shape = RoundedCornerShape(14.dp)
                                            )
                                    } else {
                                        Modifier
                                    }
                                )
                                .let { mod ->
                                    if (hasTimestamps && line.timeSec >= 0.0) {
                                        mod.glassClickable {
                                            autoScrollEnabled = true
                                            onSeekToSec(line.timeSec)
                                        }
                                    } else {
                                        mod
                                    }
                                }
                                .padding(horizontal = 12.dp, vertical = if (isActive) 10.dp else 7.dp)
                                .alpha(animatedAlpha)
                                .testTag("lyric_line_$idx")

                            Column(modifier = baseMod) {
                                if (hasTimestamps) {
                                    Text(
                                        text = formatDuration((line.timeSec * 1000.0).toLong()),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isActive) SoreviaAccent.copy(alpha = 0.85f) else SoreviaTextMuted,
                                        modifier = Modifier.padding(bottom = 2.dp)
                                    )
                                }
                                Text(
                                    text = line.text,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontSize = if (isActive) 17.sp else if (!hasTimestamps) 15.5.sp else 15.sp,
                                        lineHeight = if (isActive) 24.sp else 22.sp,
                                        fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = animatedColor
                                )
                                if (!line.translation.isNullOrBlank()) {
                                    Spacer(modifier = Modifier.height(3.dp))
                                    Text(
                                        text = line.translation,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (isActive) SoreviaTextSecondary else SoreviaTextMuted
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

