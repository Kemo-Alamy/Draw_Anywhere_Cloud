package com.shafra.app.feature.dailyriddle.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shafra.app.core.theme.ShafraColors
import kotlinx.coroutines.launch

@Composable
fun CountdownBanner(
    countdownText: String,
    currentStreak: Int,
    riddleIndex: Int,
    onFlameClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    val flameScale = remember { Animatable(1f) }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = ShafraColors.Surface,
        border = BorderStroke(1.dp, ShafraColors.BorderViolet)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.Schedule,
                    contentDescription = null,
                    tint = ShafraColors.VioletSoft
                )
                Spacer(Modifier.width(8.dp))
                Column {
                    Text(
                        text = "اللغز #$riddleIndex",
                        color = ShafraColors.IvoryText,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "باقي على الفجر: $countdownText",
                        color = ShafraColors.SecondaryText,
                        fontSize = 12.sp
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = ShafraColors.SurfaceElevated,
                border = BorderStroke(1.dp, ShafraColors.GoldLight.copy(alpha = if (currentStreak > 0) 0.85f else 0.45f)),
                modifier = Modifier
                    .graphicsLayer {
                        scaleX = flameScale.value
                        scaleY = flameScale.value
                    }
                    .clickable {
                        scope.launch {
                            flameScale.animateTo(1.22f, animationSpec = spring(stiffness = Spring.StiffnessHigh))
                            flameScale.animateTo(1f, animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy))
                        }
                        onFlameClick()
                    }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.LocalFireDepartment,
                        contentDescription = "السلسلة مولعة نار",
                        tint = ShafraColors.GoldLight
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "$currentStreak",
                        color = ShafraColors.GoldLight,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 14.sp
                    )
                }
            }
        }
    }
}
