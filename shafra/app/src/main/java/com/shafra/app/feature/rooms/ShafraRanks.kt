package com.shafra.app.feature.rooms

import androidx.compose.ui.graphics.Color

data class ShafraRank(
    val title: String,
    val badge: String,
    val borderColor: Color
)

fun rankForWins(wins: Int): ShafraRank = when {
    wins >= 50 -> ShafraRank("ملك الشفرة", "👑", Color(0xFFF5B82E))
    wins >= 30 -> ShafraRank("عبقري", "🔮", Color(0xFF9D6BFF))
    wins >= 15 -> ShafraRank("فهيم", "⚡", Color(0xFF10B981))
    wins >= 5 -> ShafraRank("ذكي", "💎", Color(0xFF38BDF8))
    else -> ShafraRank("هاوي", "🌱", Color(0xFF9CA3AF))
}
