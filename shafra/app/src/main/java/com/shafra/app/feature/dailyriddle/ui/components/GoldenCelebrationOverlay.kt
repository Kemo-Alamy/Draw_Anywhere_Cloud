package com.shafra.app.feature.dailyriddle.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import com.shafra.app.core.theme.ShafraColors
import kotlin.math.cos
import kotlin.math.sin

private data class Spark(val angle: Float, val distanceFactor: Float, val size: Float, val gold: Boolean)

@Composable
fun GoldenCelebrationOverlay(
    trigger: Boolean,
    modifier: Modifier = Modifier
) {
    if (!trigger) return

    val progress = remember { Animatable(0f) }
    val sparks = remember {
        List(28) { i ->
            Spark(
                angle = (i * (360f / 28f)) * (Math.PI.toFloat() / 180f),
                distanceFactor = 0.25f + (i % 4) * 0.14f,
                size = 5f + (i % 3) * 3f,
                gold = i % 2 == 0
            )
        }
    }

    LaunchedEffect(trigger) {
        progress.snapTo(0f)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 1200, easing = FastOutSlowInEasing)
        )
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        val p = progress.value
        val alpha = (1f - p).coerceIn(0f, 1f)
        val cx = size.width / 2f
        val cy = size.height * 0.42f
        val maxRadius = size.minDimension * 0.65f

        for (s in sparks) {
            val dist = maxRadius * s.distanceFactor * p
            val x = cx + cos(s.angle) * dist
            val y = cy + sin(s.angle) * dist
            val color = if (s.gold) ShafraColors.GoldLight else ShafraColors.VioletSoft
            drawCircle(
                color = color.copy(alpha = alpha),
                radius = s.size * (1f - p * 0.35f),
                center = Offset(x, y)
            )
        }
    }
}
