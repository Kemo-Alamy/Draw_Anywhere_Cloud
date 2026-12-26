package com.shafra.app.feature.dailyriddle.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.shafra.app.core.theme.ShafraColors
import kotlin.math.sin

private data class StarSpec(
    val xFraction: Float,
    val yFraction: Float,
    val radius: Float,
    val phase: Float,
    val isGold: Boolean
)

@Composable
fun CosmicBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val stars = remember {
        List(42) { idx ->
            val seed = idx * 37
            StarSpec(
                xFraction = ((seed * 17) % 100) / 100f,
                yFraction = ((seed * 29 + 13) % 100) / 100f,
                radius = 1.4f + (idx % 3) * 1.1f,
                phase = idx * 0.6f,
                isGold = idx % 7 == 0
            )
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "cosmic_stars")
    val pulse by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 6.28318f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 7000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "star_pulse"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ShafraColors.Background)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            // Soft cosmic violet radial glow near top center (echoing the app icon moon)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        ShafraColors.VioletGlow.copy(alpha = 0.24f),
                        Color.Transparent
                    ),
                    center = Offset(size.width * 0.5f, size.height * 0.18f),
                    radius = size.minDimension * 0.72f
                ),
                radius = size.minDimension * 0.72f,
                center = Offset(size.width * 0.5f, size.height * 0.18f)
            )

            // Warm subtle dawn amber glow at bottom
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        ShafraColors.GoldLight.copy(alpha = 0.08f),
                        Color.Transparent
                    ),
                    center = Offset(size.width * 0.5f, size.height * 0.92f),
                    radius = size.minDimension * 0.55f
                ),
                radius = size.minDimension * 0.55f,
                center = Offset(size.width * 0.5f, size.height * 0.92f)
            )

            // Twinkling stars
            for (star in stars) {
                val alpha = (0.28f + 0.55f * ((sin(pulse + star.phase) + 1f) / 2f)).coerceIn(0.1f, 0.9f)
                val color = if (star.isGold) ShafraColors.GoldLight else ShafraColors.VioletSoft
                drawCircle(
                    color = color.copy(alpha = alpha),
                    radius = star.radius,
                    center = Offset(star.xFraction * size.width, star.yFraction * size.height)
                )
            }
        }
        content()
    }
}
