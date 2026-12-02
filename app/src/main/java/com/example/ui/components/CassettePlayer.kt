package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.data.model.PlayerState
import com.example.data.model.Song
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
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun CassettePlayer(
    track: Song?,
    playerState: PlayerState,
    isHost: Boolean,
    isRoomActive: Boolean,
    highContrast: Boolean,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeek: (Long) -> Unit,
    onPickSongClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activeSong = playerState.currentSong ?: track
    val isPlaying = playerState.isPlaying && isRoomActive
    val isBuffering = playerState.isBuffering && isRoomActive
    val durationMs = (playerState.durationMs.takeIf { it > 0L } ?: activeSong?.durationMs ?: 0L).coerceAtLeast(1L)

    var isDraggingSeek by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }
    val currentFraction = if (isDraggingSeek) {
        dragFraction
    } else {
        (playerState.positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    }
    val displayPosMs = if (isDraggingSeek) {
        (dragFraction * durationMs).toLong()
    } else {
        playerState.positionMs
    }

    // Continuous smooth rotation ONLY while playing; preserves exact stopping angle when paused
    var reelAngleDeg by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(isPlaying) {
        if (!isPlaying) return@LaunchedEffect
        var lastNanos = 0L
        while (true) {
            withFrameNanos { frameNanos ->
                if (lastNanos != 0L) {
                    val dtSec = ((frameNanos - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.1f)
                    // 72 deg/sec smooth analog reel spin
                    reelAngleDeg = (reelAngleDeg + dtSec * 72f) % 360f
                }
                lastNanos = frameNanos
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .liquidGlass(cornerRadius = 26.dp, strong = true, highContrast = highContrast)
            .padding(16.dp)
            .testTag("cassette_player_card"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Cassette top deck header: Deck label + live monochrome spectrum bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "SOREVIA DECK C-90",
                    style = MaterialTheme.typography.labelSmall.copy(
                        letterSpacing = 1.4.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = SoreviaTextSecondary
                )
                if (isPlaying) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(SoreviaAccent.copy(alpha = 0.14f))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "PLAY",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                            color = SoreviaAccent
                        )
                    }
                }
            }

            CassetteAudioVisualizer(isPlaying = isPlaying)
        }

        // Physical Cassette Shell with Embedded Album Art Label + Dual Spinning Reels
        CassetteShellDeck(
            song = activeSong,
            isPlaying = isPlaying,
            reelAngleProvider = { reelAngleDeg },
            highContrast = highContrast
        )

        // Track Title & Artist Metadata
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = activeSong?.title ?: "Belum ada lagu diputar",
                    style = MaterialTheme.typography.titleLarge,
                    color = SoreviaTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("cassette_track_title")
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = if (activeSong != null) {
                        "${activeSong.artistName} • ${activeSong.albumTitle}"
                    } else if (isHost) {
                        "Pilih lagu dari antrean atau pencarian untuk mulai"
                    } else {
                        "Menunggu Host memutar lagu..."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = SoreviaTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("cassette_track_artist")
                )
            }

            if (isHost && isRoomActive) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .liquidGlass(cornerRadius = 12.dp, highContrast = highContrast)
                        .glassClickable(onClick = onPickSongClick)
                        .padding(horizontal = 10.dp, vertical = 7.dp)
                        .testTag("cassette_pick_song_btn"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "Tambah lagu ke room",
                        tint = SoreviaAccent,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Lagu",
                        style = MaterialTheme.typography.labelSmall,
                        color = SoreviaTextPrimary
                    )
                }
            }
        }

        // Synced Progress Bar
        Column(modifier = Modifier.fillMaxWidth()) {
            if (isHost && isRoomActive && activeSong != null) {
                Slider(
                    value = currentFraction,
                    onValueChange = { frac ->
                        isDraggingSeek = true
                        dragFraction = frac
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
                        .testTag("cassette_host_seek_slider")
                )
            } else {
                LinearProgressIndicator(
                    progress = { if (activeSong != null) currentFraction else 0f },
                    color = SoreviaAccent,
                    trackColor = SoreviaAccentTint,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .testTag("cassette_listener_progress")
                )
                Spacer(modifier = Modifier.height(6.dp))
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = formatDuration(displayPosMs),
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = SoreviaTextSecondary
                )
                Text(
                    text = formatDuration(if (activeSong != null) durationMs else 0L),
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = SoreviaTextSecondary
                )
            }
        }

        // Host Playback Controls vs Listener Sync Indicator
        if (isHost) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("cassette_host_controls"),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onPrevious,
                    enabled = isRoomActive,
                    modifier = Modifier
                        .size(48.dp)
                        .liquidGlass(cornerRadius = 24.dp, highContrast = highContrast)
                        .testTag("cassette_prev_btn")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipPrevious,
                        contentDescription = "Lagu sebelumnya",
                        tint = if (isRoomActive) SoreviaTextPrimary else SoreviaTextMuted,
                        modifier = Modifier.size(24.dp)
                    )
                }

                Spacer(modifier = Modifier.width(18.dp))

                IconButton(
                    onClick = onPlayPause,
                    enabled = isRoomActive,
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(if (isRoomActive) SoreviaAccent else SoreviaTextMuted.copy(alpha = 0.35f))
                        .testTag("cassette_play_pause_btn")
                ) {
                    if (isBuffering && !isPlaying) {
                        CircularProgressIndicator(
                            color = SoreviaBlack,
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.size(22.dp)
                        )
                    } else {
                        Icon(
                            imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (isPlaying) "Jeda" else "Putar",
                            tint = SoreviaBlack,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(18.dp))

                IconButton(
                    onClick = onNext,
                    enabled = isRoomActive,
                    modifier = Modifier
                        .size(48.dp)
                        .liquidGlass(cornerRadius = 24.dp, highContrast = highContrast)
                        .testTag("cassette_next_btn")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipNext,
                        contentDescription = "Lagu berikutnya",
                        tint = if (isRoomActive) SoreviaTextPrimary else SoreviaTextMuted,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlass(cornerRadius = 14.dp, highContrast = highContrast)
                    .padding(horizontal = 12.dp, vertical = 9.dp)
                    .testTag("cassette_listener_sync_banner"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                if (isBuffering) {
                    CircularProgressIndicator(
                        color = SoreviaAccent,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Menyelaraskan audio dengan Host...",
                        style = MaterialTheme.typography.labelSmall,
                        color = SoreviaTextPrimary
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Headphones,
                        contentDescription = null,
                        tint = SoreviaAccent,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Pemutaran disinkronkan otomatis oleh Host",
                        style = MaterialTheme.typography.labelSmall,
                        color = SoreviaTextSecondary
                    )
                }
            }
        }
    }
}

@Composable
private fun CassetteShellDeck(
    song: Song?,
    isPlaying: Boolean,
    reelAngleProvider: () -> Float,
    highContrast: Boolean
) {
    val context = LocalContext.current

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(1.68f)
            .clip(RoundedCornerShape(18.dp))
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF181818),
                        Color(0xFF0E0E0E),
                        Color(0xFF090909)
                    )
                )
            )
            .border(
                width = 1.2.dp,
                color = Color.White.copy(alpha = if (highContrast) 0.34f else 0.22f),
                shape = RoundedCornerShape(18.dp)
            )
            .testTag("cassette_shell_deck")
    ) {
        // Inner Cassette Label with Integrated Album Artwork Window
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp, vertical = 14.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0xFF131313))
                .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(12.dp))
        ) {
            // Album cover rendered directly inside the cassette label surface
            AnimatedContent(
                targetState = song?.id.orEmpty() to song?.coverUrl.orEmpty(),
                transitionSpec = { fadeIn(tween(320)) togetherWith fadeOut(tween(240)) },
                label = "cassette_label_art"
            ) { (_, coverUrl) ->
                if (coverUrl.isNotBlank()) {
                    AsyncImage(
                        model = ImageRequest.Builder(context)
                            .data(coverUrl)
                            .crossfade(true)
                            .build(),
                        contentDescription = "Sampul kaset ${song?.title.orEmpty()}",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(Color(0xFF202020), SoreviaSurfaceCard, SoreviaBlack)
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MusicNote,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.22f),
                            modifier = Modifier.size(44.dp)
                        )
                    }
                }
            }

            // Frosted dark scrim over label art so reels & label etched lines remain legible
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                SoreviaBlack.copy(alpha = 0.42f),
                                SoreviaBlack.copy(alpha = 0.58f),
                                SoreviaBlack.copy(alpha = 0.72f)
                            )
                        )
                    )
            )

            // Side A indicator inside the label
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(horizontal = 10.dp, vertical = 7.dp)
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color.White.copy(alpha = 0.90f))
                        .padding(horizontal = 6.dp, vertical = 1.dp)
                ) {
                    Text(
                        text = "SIDE A",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp
                        ),
                        color = SoreviaBlack
                    )
                }
                Text(
                    text = if (isPlaying) "HI-BIAS 70µs" else "STANDBY",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 9.sp,
                        letterSpacing = 0.8.sp
                    ),
                    color = Color.White.copy(alpha = 0.78f)
                )
            }
        }

        // Foreground Canvas: Corner screws, Center tape window, Magnetic Tape ribbon & Spinning Reels
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .testTag(if (isPlaying) "cassette_reels_spinning" else "cassette_reels_stopped")
        ) {
            val w = size.width
            val h = size.height

            // 4 Monochrome Corner Screws
            val screwOffset = 10.dp.toPx()
            val screwPositions = listOf(
                Offset(screwOffset, screwOffset),
                Offset(w - screwOffset, screwOffset),
                Offset(screwOffset, h - screwOffset),
                Offset(w - screwOffset, h - screwOffset)
            )
            screwPositions.forEach { pos ->
                drawCircle(color = Color.White.copy(alpha = 0.25f), radius = 3.2.dp.toPx(), center = pos)
                drawCircle(color = SoreviaBlack.copy(alpha = 0.85f), radius = 2.0.dp.toPx(), center = pos)
            }

            // Center translucent dark bridge housing the 2 tape reels
            val bridgeW = w * 0.64f
            val bridgeH = h * 0.36f
            val bridgeLeft = (w - bridgeW) / 2f
            val bridgeTop = (h - bridgeH) / 2f + 2.dp.toPx()

            drawRoundRect(
                color = SoreviaBlack.copy(alpha = 0.86f),
                topLeft = Offset(bridgeLeft, bridgeTop),
                size = Size(bridgeW, bridgeH),
                cornerRadius = CornerRadius(bridgeH / 2f, bridgeH / 2f)
            )
            drawRoundRect(
                color = Color.White.copy(alpha = 0.30f),
                topLeft = Offset(bridgeLeft, bridgeTop),
                size = Size(bridgeW, bridgeH),
                cornerRadius = CornerRadius(bridgeH / 2f, bridgeH / 2f),
                style = Stroke(width = 1.2.dp.toPx())
            )

            // Magnetic tape window slit between the two spools
            val leftCenter = Offset(bridgeLeft + bridgeH * 0.56f, bridgeTop + bridgeH / 2f)
            val rightCenter = Offset(bridgeLeft + bridgeW - bridgeH * 0.56f, bridgeTop + bridgeH / 2f)
            val windowW = (rightCenter.x - leftCenter.x) * 0.52f
            val windowH = bridgeH * 0.44f
            val windowLeft = (w - windowW) / 2f
            val windowTop = leftCenter.y - windowH / 2f

            drawRoundRect(
                color = Color(0xFF040404),
                topLeft = Offset(windowLeft, windowTop),
                size = Size(windowW, windowH),
                cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
            )
            drawRoundRect(
                color = Color.White.copy(alpha = 0.20f),
                topLeft = Offset(windowLeft, windowTop),
                size = Size(windowW, windowH),
                cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                style = Stroke(width = 0.8.dp.toPx())
            )

            // Magnetic tape ribbon lines running between supply & take-up reels
            drawLine(
                color = Color.White.copy(alpha = 0.24f),
                start = Offset(leftCenter.x + bridgeH * 0.2f, windowTop + 3.dp.toPx()),
                end = Offset(rightCenter.x - bridgeH * 0.2f, windowTop + 3.dp.toPx()),
                strokeWidth = 1.2.dp.toPx()
            )
            drawLine(
                color = Color.White.copy(alpha = 0.14f),
                start = Offset(leftCenter.x + bridgeH * 0.2f, windowTop + windowH - 3.dp.toPx()),
                end = Offset(rightCenter.x - bridgeH * 0.2f, windowTop + windowH - 3.dp.toPx()),
                strokeWidth = 1.0.dp.toPx()
            )

            // Draw both rotating spools
            val outerRadius = bridgeH * 0.40f
            val angle = reelAngleProvider()
            drawCassetteReel(center = leftCenter, outerRadius = outerRadius, angleDeg = angle)
            drawCassetteReel(center = rightCenter, outerRadius = outerRadius, angleDeg = angle)

            // Bottom trapezoid cassette head bay silhouette
            val bayTopW = w * 0.52f
            val bayH = h * 0.14f
            val bayLeft = (w - bayTopW) / 2f
            val bayTop = h - bayH
            drawRoundRect(
                color = Color(0xFF060606),
                topLeft = Offset(bayLeft, bayTop),
                size = Size(bayTopW, bayH + 4.dp.toPx()),
                cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
            )
            drawRoundRect(
                color = Color.White.copy(alpha = 0.22f),
                topLeft = Offset(bayLeft, bayTop),
                size = Size(bayTopW, bayH + 4.dp.toPx()),
                cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
                style = Stroke(width = 1.dp.toPx())
            )
            // Guide holes inside head bay
            drawCircle(
                color = Color.White.copy(alpha = 0.28f),
                radius = 2.6.dp.toPx(),
                center = Offset(bayLeft + bayTopW * 0.22f, bayTop + bayH * 0.55f)
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.28f),
                radius = 2.6.dp.toPx(),
                center = Offset(bayLeft + bayTopW * 0.78f, bayTop + bayH * 0.55f)
            )
        }
    }
}

private fun DrawScope.drawCassetteReel(
    center: Offset,
    outerRadius: Float,
    angleDeg: Float
) {
    // Wound magnetic tape ring
    drawCircle(
        color = Color(0xFF1F1F1F),
        radius = outerRadius,
        center = center
    )
    drawCircle(
        color = Color.White.copy(alpha = 0.30f),
        radius = outerRadius,
        center = center,
        style = Stroke(width = 1.dp.toPx())
    )

    val hubRadius = outerRadius * 0.60f
    drawCircle(
        color = Color(0xFF0A0A0A),
        radius = hubRadius,
        center = center
    )
    drawCircle(
        color = Color.White.copy(alpha = 0.85f),
        radius = hubRadius,
        center = center,
        style = Stroke(width = 1.2.dp.toPx())
    )

    // 6-tooth rotating gear + 3 inner cassette spokes
    rotate(degrees = angleDeg, pivot = center) {
        val toothCount = 6
        for (i in 0 until toothCount) {
            val rad = Math.toRadians((i * (360.0 / toothCount)))
            val inner = hubRadius * 0.48f
            val outer = hubRadius * 0.92f
            val p1 = Offset(
                center.x + (cos(rad) * inner).toFloat(),
                center.y + (sin(rad) * inner).toFloat()
            )
            val p2 = Offset(
                center.x + (cos(rad) * outer).toFloat(),
                center.y + (sin(rad) * outer).toFloat()
            )
            drawLine(
                color = Color.White.copy(alpha = if (i % 2 == 0) 0.95f else 0.45f),
                start = p1,
                end = p2,
                strokeWidth = if (i % 2 == 0) 2.2.dp.toPx() else 1.4.dp.toPx()
            )
        }
        drawCircle(
            color = Color.White.copy(alpha = 0.92f),
            radius = hubRadius * 0.28f,
            center = center
        )
    }
}

@Composable
private fun CassetteAudioVisualizer(isPlaying: Boolean) {
    val transition = rememberInfiniteTransition(label = "cassette_vis")
    val b1 by transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(tween(380, easing = LinearEasing), RepeatMode.Reverse),
        label = "cv1"
    )
    val b2 by transition.animateFloat(
        initialValue = 0.90f,
        targetValue = 0.30f,
        animationSpec = infiniteRepeatable(tween(300, easing = LinearEasing), RepeatMode.Reverse),
        label = "cv2"
    )
    val b3 by transition.animateFloat(
        initialValue = 0.40f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(tween(440, easing = LinearEasing), RepeatMode.Reverse),
        label = "cv3"
    )
    val b4 by transition.animateFloat(
        initialValue = 0.80f,
        targetValue = 0.25f,
        animationSpec = infiniteRepeatable(tween(340, easing = LinearEasing), RepeatMode.Reverse),
        label = "cv4"
    )

    val levels = if (isPlaying) listOf(b1, b2, b3, b4) else listOf(0.22f, 0.22f, 0.22f, 0.22f)
    Row(
        modifier = Modifier.height(14.dp),
        horizontalArrangement = Arrangement.spacedBy(2.5.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        levels.forEach { frac ->
            Box(
                modifier = Modifier
                    .width(2.5.dp)
                    .height((14f * frac).dp)
                    .clip(RoundedCornerShape(1.5.dp))
                    .background(if (isPlaying) SoreviaAccent else SoreviaTextMuted)
            )
        }
    }
}
