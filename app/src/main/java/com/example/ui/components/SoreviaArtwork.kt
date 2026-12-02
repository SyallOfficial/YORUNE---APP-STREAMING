package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.ui.theme.SoreviaAccent
import com.example.ui.theme.SoreviaBlack
import com.example.ui.theme.SoreviaGlassBorder
import com.example.ui.theme.SoreviaSecondaryBg
import com.example.ui.theme.SoreviaSurfaceCard
import kotlin.math.abs

@Composable
fun SoreviaLogoMark(
    modifier: Modifier = Modifier,
    size: Dp = 36.dp,
    accent: Color = SoreviaAccent
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val barWidth = w * 0.12f
        val gap = w * 0.08f
        val startX = (w - (barWidth * 4 + gap * 3)) / 2f
        val heights = listOf(0.38f, 0.72f, 0.92f, 0.54f)
        heights.forEachIndexed { idx, ratio ->
            val bh = h * ratio
            val x = startX + idx * (barWidth + gap)
            val y = (h - bh) / 2f
            drawRoundRect(
                color = accent,
                topLeft = Offset(x, y),
                size = Size(barWidth, bh),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
            )
        }
    }
}

@Composable
fun SongArtwork(
    coverUrl: String?,
    title: String,
    accentHex: Long = 0xFFFFFFFF,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 14.dp,
    isPlaying: Boolean = false
) {
    val shape = RoundedCornerShape(cornerRadius)

    Box(
        modifier = modifier
            .clip(shape)
            .background(SoreviaSurfaceCard)
            .border(1.dp, SoreviaGlassBorder, shape),
        contentAlignment = Alignment.Center
    ) {
        if (!coverUrl.isNullOrBlank()) {
            val context = LocalContext.current
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(coverUrl)
                    .crossfade(true)
                    .build(),
                contentDescription = "Sampul $title",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            val seed = abs(title.hashCode())
            val topColor = if (seed % 2 == 0) Color(0xFF1F1F1F) else Color(0xFF161616)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.linearGradient(
                            colors = listOf(topColor, SoreviaSecondaryBg, SoreviaBlack)
                        )
                    )
            )
            Canvas(modifier = Modifier.fillMaxSize()) {
                val r = this.size.minDimension
                drawCircle(
                    color = Color.White.copy(alpha = 0.14f),
                    radius = r * 0.36f,
                    center = Offset(this.size.width * 0.74f, this.size.height * 0.26f)
                )
                drawCircle(
                    color = Color.White.copy(alpha = 0.08f),
                    radius = r * 0.24f,
                    center = Offset(this.size.width * 0.24f, this.size.height * 0.76f)
                )
            }
            Icon(
                imageVector = if (isPlaying) Icons.Rounded.GraphicEq else Icons.Rounded.MusicNote,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.92f),
                modifier = Modifier.size(28.dp)
            )
        }

        if (isPlaying) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(6.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(SoreviaBlack.copy(alpha = 0.85f))
                    .border(0.5.dp, SoreviaGlassBorder, RoundedCornerShape(6.dp))
                    .padding(horizontal = 5.dp, vertical = 3.dp)
            ) {
                EqualizerPulseIndicator(color = SoreviaAccent)
            }
        }
    }
}

@Composable
fun EqualizerPulseIndicator(
    color: Color = SoreviaAccent,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "eq_pulse")
    val bar1 by transition.animateFloat(
        initialValue = 0.3f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(420, easing = LinearEasing), RepeatMode.Reverse),
        label = "b1"
    )
    val bar2 by transition.animateFloat(
        initialValue = 1f,
        targetValue = 0.35f,
        animationSpec = infiniteRepeatable(tween(340, easing = LinearEasing), RepeatMode.Reverse),
        label = "b2"
    )
    val bar3 by transition.animateFloat(
        initialValue = 0.45f,
        targetValue = 0.9f,
        animationSpec = infiniteRepeatable(tween(500, easing = LinearEasing), RepeatMode.Reverse),
        label = "b3"
    )

    Row(
        modifier = modifier.height(12.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        listOf(bar1, bar2, bar3).forEach { fraction ->
            Box(
                modifier = Modifier
                    .width(2.5.dp)
                    .height((12 * fraction).dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(color)
            )
        }
    }
}
