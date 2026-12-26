package com.shafra.app.core.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp

object ShafraColors {
    val Background = Color(0xFF0B0617)
    val Surface = Color(0xFF180F30)
    val SurfaceElevated = Color(0xFF231545)
    val BorderViolet = Color(0xFF3D246E)
    val VioletGlow = Color(0xFF9B4DFF)
    val VioletSoft = Color(0xFFC291FF)
    val GoldLight = Color(0xFFF5B82E)
    val GoldDeep = Color(0xFFD97A12)
    val IvoryText = Color(0xFFF2EFF8)
    val SecondaryText = Color(0xFFB7A9D6)
    val Success = Color(0xFF34D399)
    val Error = Color(0xFFF43F5E)

    val GoldGradient = Brush.horizontalGradient(listOf(GoldLight, GoldDeep))
    val VioletGradient = Brush.verticalGradient(listOf(Color(0xFF1A0E38), Background))
}

private val ShafraDarkScheme = darkColorScheme(
    primary = ShafraColors.GoldLight,
    onPrimary = ShafraColors.Background,
    secondary = ShafraColors.VioletGlow,
    onSecondary = ShafraColors.IvoryText,
    background = ShafraColors.Background,
    onBackground = ShafraColors.IvoryText,
    surface = ShafraColors.Surface,
    onSurface = ShafraColors.IvoryText,
    surfaceVariant = ShafraColors.SurfaceElevated,
    onSurfaceVariant = ShafraColors.SecondaryText,
    outline = ShafraColors.BorderViolet,
    error = ShafraColors.Error
)

private val ShafraTypography = Typography(
    headlineLarge = TextStyle(
        fontSize = 30.sp,
        fontWeight = FontWeight.ExtraBold,
        lineHeight = 38.sp,
        color = ShafraColors.IvoryText
    ),
    headlineMedium = TextStyle(
        fontSize = 22.sp,
        fontWeight = FontWeight.Bold,
        lineHeight = 32.sp,
        color = ShafraColors.IvoryText
    ),
    bodyLarge = TextStyle(
        fontSize = 18.sp,
        fontWeight = FontWeight.Medium,
        lineHeight = 29.sp,
        color = ShafraColors.IvoryText
    ),
    bodyMedium = TextStyle(
        fontSize = 15.sp,
        fontWeight = FontWeight.Normal,
        lineHeight = 22.sp,
        color = ShafraColors.SecondaryText
    ),
    labelLarge = TextStyle(
        fontSize = 16.sp,
        fontWeight = FontWeight.Bold,
        color = ShafraColors.Background
    )
)

@Composable
fun ShafraTheme(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        MaterialTheme(
            colorScheme = ShafraDarkScheme,
            typography = ShafraTypography,
            content = content
        )
    }
}
