package com.shafra.app.feature.dailyriddle.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.shafra.app.core.theme.ShafraColors
import com.shafra.app.feature.dailyriddle.domain.AttemptStatus
import com.shafra.app.feature.dailyriddle.domain.RiddleAttemptEngine

@Composable
fun AttemptDots(
    usedAttempts: Int,
    status: AttemptStatus,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        for (i in 0 until RiddleAttemptEngine.MAX_ATTEMPTS) {
            val isSolvedDot = status == AttemptStatus.SOLVED && i == usedAttempts - 1
            val isWrongDot = i < usedAttempts && !isSolvedDot

            val targetColor = when {
                isSolvedDot -> ShafraColors.GoldLight
                isWrongDot -> ShafraColors.Error
                else -> ShafraColors.SurfaceElevated
            }
            val borderColor = when {
                isSolvedDot -> ShafraColors.GoldLight
                isWrongDot -> ShafraColors.Error
                else -> ShafraColors.BorderViolet
            }
            val targetSize by animateDpAsState(
                targetValue = if (isSolvedDot) 20.dp else 16.dp,
                label = "dot_size_$i"
            )
            val color by animateColorAsState(targetValue = targetColor, label = "dot_color_$i")

            Box(
                modifier = Modifier
                    .size(targetSize)
                    .clip(CircleShape)
                    .background(color)
                    .border(1.5.dp, borderColor, CircleShape)
            )
        }
    }
}
