package com.shafra.app.feature.dailyriddle.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shafra.app.core.theme.ShafraColors
import com.shafra.app.feature.dailyriddle.domain.Riddle

@Composable
fun YesterdayRevealCard(
    riddle: Riddle,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = ShafraColors.Surface.copy(alpha = 0.85f),
        border = BorderStroke(1.dp, ShafraColors.BorderViolet)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "حل لغز إمبارح (#${riddle.index})",
                color = ShafraColors.VioletSoft,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = riddle.question,
                color = ShafraColors.SecondaryText,
                fontSize = 14.sp,
                lineHeight = 20.sp
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "الإجابة: ${riddle.canonicalAnswer}",
                color = ShafraColors.GoldLight,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
