package com.example.ui.theme

import android.os.Build
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Pure Black & White Liquid Glass surface modifier:
 * - Layered translucent dark glass fill (top specular reflection -> deep dark glass bottom)
 * - Crisp translucent white rim border
 * - Top highlight & inner bottom depth shadow for genuine optical glass depth
 */
fun Modifier.liquidGlass(
    cornerRadius: Dp = 20.dp,
    strong: Boolean = false,
    highContrast: Boolean = false
): Modifier {
    val shape: Shape = RoundedCornerShape(cornerRadius)
    val topAlpha = when {
        highContrast -> 0.19f
        strong -> 0.14f
        else -> 0.10f
    }
    val midAlpha = when {
        highContrast -> 0.11f
        strong -> 0.08f
        else -> 0.055f
    }
    val bottomAlpha = when {
        highContrast -> 0.07f
        strong -> 0.045f
        else -> 0.03f
    }
    val borderAlpha = if (highContrast) 0.28f else if (strong) 0.20f else 0.16f

    return this
        .clip(shape)
        .background(
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = topAlpha),
                    Color.White.copy(alpha = midAlpha),
                    Color.White.copy(alpha = bottomAlpha)
                )
            )
        )
        .background(
            color = SoreviaBlack.copy(alpha = if (strong) 0.56f else 0.42f)
        )
        .drawWithContent {
            drawContent()
            val radiusPx = cornerRadius.toPx()
            // Top subtle specular reflection line
            drawLine(
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        Color.Transparent,
                        Color.White.copy(alpha = if (strong) 0.34f else 0.24f),
                        Color.Transparent
                    )
                ),
                start = Offset(radiusPx * 0.6f, 1f),
                end = Offset(size.width - radiusPx * 0.6f, 1f),
                strokeWidth = 1.5f
            )
            // Subtle inner dark edge at bottom for glass depth
            drawRoundRect(
                color = Color.Black.copy(alpha = 0.35f),
                cornerRadius = CornerRadius(radiusPx, radiusPx),
                style = Stroke(width = 2f)
            )
        }
        .border(
            width = 1.dp,
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = borderAlpha + 0.08f),
                    Color.White.copy(alpha = borderAlpha * 0.55f)
                )
            ),
            shape = shape
        )
}

/**
 * Subtle tactile spring scale on press for interactive glass cards & buttons.
 */
fun Modifier.glassClickable(
    enabled: Boolean = true,
    onClick: () -> Unit
): Modifier = composed {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.97f else 1f,
        animationSpec = spring(stiffness = 550f, dampingRatio = 0.72f),
        label = "glass_press_scale"
    )
    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .clickable(
            interactionSource = interactionSource,
            indication = androidx.compose.material3.ripple(color = Color.White.copy(alpha = 0.22f)),
            enabled = enabled,
            onClick = onClick
        )
}

/**
 * Atmospheric monochrome light diffusion layer behind the UI so translucent glass cards
 * refract genuine tonal depth across #050505 pure black.
 */
@Composable
fun LiquidGlassAmbientBackdrop(modifier: Modifier = Modifier) {
    val blurModifier = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        Modifier.blur(56.dp)
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(SoreviaBlack)
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .then(blurModifier)
        ) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.11f),
                        Color.Transparent
                    ),
                    center = Offset(size.width * 0.15f, size.height * 0.10f),
                    radius = size.width * 0.65f
                ),
                radius = size.width * 0.65f,
                center = Offset(size.width * 0.15f, size.height * 0.10f)
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.07f),
                        Color.Transparent
                    ),
                    center = Offset(size.width * 0.88f, size.height * 0.42f),
                    radius = size.width * 0.55f
                ),
                radius = size.width * 0.55f,
                center = Offset(size.width * 0.88f, size.height * 0.42f)
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.08f),
                        Color.Transparent
                    ),
                    center = Offset(size.width * 0.30f, size.height * 0.86f),
                    radius = size.width * 0.60f
                ),
                radius = size.width * 0.60f,
                center = Offset(size.width * 0.30f, size.height * 0.86f)
            )
        }
    }
}
