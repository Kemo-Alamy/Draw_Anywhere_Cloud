package com.shafra.app.feature.dailyriddle.ui

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shafra.app.core.theme.ShafraColors
import com.shafra.app.feature.dailyriddle.ui.components.CosmicBackground
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private data class WheelTier(
    val difficulty: Int,
    val label: String,
    val sliceLine1: String,
    val sliceLine2: String,
    val emoji: String,
    val primaryColor: Color,
    val accentColor: Color,
    val resultHeadline: String,
    val resultSubtitle: String
)

private val WHEEL_TIERS = listOf(
    WheelTier(
        difficulty = 2,
        label = "متوسط",
        sliceLine1 = "متوسط",
        sliceLine2 = "😎",
        emoji = "😎",
        primaryColor = Color(0xFF0E7490),
        accentColor = Color(0xFF22D3EE),
        resultHeadline = "جالك متوسط!",
        resultSubtitle = "لغز رايق ولطيف يسخّن دماغك"
    ),
    WheelTier(
        difficulty = 3,
        label = "فوق المتوسط",
        sliceLine1 = "فوق",
        sliceLine2 = "المتوسط",
        emoji = "🧠",
        primaryColor = Color(0xFF6D28D9),
        accentColor = Color(0xFFC084FC),
        resultHeadline = "جالك فوق المتوسط!",
        resultSubtitle = "محتاج شوية تركيز وتفكير ذكي"
    ),
    WheelTier(
        difficulty = 4,
        label = "صعب",
        sliceLine1 = "صعب",
        sliceLine2 = "⚡",
        emoji = "⚡",
        primaryColor = Color(0xFFC2410C),
        accentColor = Color(0xFFFB923C),
        resultHeadline = "جالك صعب!",
        resultSubtitle = "استعد يا بطل.. لغز النهارده محتاج دقة"
    ),
    WheelTier(
        difficulty = 5,
        label = "صعب نار 🔥",
        sliceLine1 = "صعب نار",
        sliceLine2 = "🔥",
        emoji = "🔥",
        primaryColor = Color(0xFF991B1B),
        accentColor = Color(0xFFF87171),
        resultHeadline = "جالك صعب نار! 🔥",
        resultSubtitle = "أعلى تحدي في Shafra.. قدّها يا أسطورة!"
    )
)

@Composable
fun DifficultyWheelScreen(
    onDifficultyLocked: (Int) -> Unit,
    usedCount: Int = 0,
    totalCount: Int = 4000,
    onTickSound: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val rotation = remember { Animatable(0f) }
    var isSpinning by remember { mutableStateOf(false) }
    var selectedTier by remember { mutableStateOf<WheelTier?>(null) }

    val infinite = rememberInfiniteTransition(label = "wheel_glow")
    val haloAlpha by infinite.animateFloat(
        initialValue = 0.28f,
        targetValue = 0.62f,
        animationSpec = infiniteRepeatable(
            animation = tween(1800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "halo_alpha"
    )
    val bulbPhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(900),
            repeatMode = RepeatMode.Reverse
        ),
        label = "bulb_phase"
    )

    CosmicBackground(modifier = modifier) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 460.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = "عجلة الشفرة",
                    color = ShafraColors.IvoryText,
                    fontSize = 30.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "لف العجلة عشان تعرف مستوى تحدي النهارده",
                    color = ShafraColors.SecondaryText,
                    fontSize = 14.sp,
                    textAlign = TextAlign.Center
                )

                if (totalCount > 0) {
                    Spacer(Modifier.height(10.dp))
                    Surface(
                        shape = RoundedCornerShape(99.dp),
                        color = ShafraColors.SurfaceElevated.copy(alpha = 0.85f),
                        border = BorderStroke(1.dp, ShafraColors.GoldLight.copy(alpha = 0.35f))
                    ) {
                        Text(
                            text = "بدون تكرار • متبقّي ${(totalCount - usedCount).coerceAtLeast(0)} من $totalCount لغز",
                            color = ShafraColors.GoldLight,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp)
                        )
                    }
                }

                Spacer(Modifier.height(26.dp))

                // Wheel container with outer glow, metallic rim, labeled slices, bulbs, center hub & pointer
                Box(
                    modifier = Modifier.size(318.dp),
                    contentAlignment = Alignment.Center
                ) {
                    // Ambient radial glow behind wheel
                    Canvas(modifier = Modifier.size(318.dp)) {
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    (selectedTier?.accentColor ?: ShafraColors.GoldLight)
                                        .copy(alpha = haloAlpha),
                                    Color.Transparent
                                )
                            ),
                            radius = size.minDimension / 2f
                        )
                    }

                    // Rotating wheel
                    Canvas(
                        modifier = Modifier
                            .size(286.dp)
                            .graphicsLayer { rotationZ = rotation.value }
                    ) {
                        val diameter = size.minDimension
                        val radius = diameter / 2f
                        val center = Offset(radius, radius)
                        val innerPadding = 16.dp.toPx()
                        val wheelRectSize = Size(diameter - innerPadding * 2f, diameter - innerPadding * 2f)
                        val wheelTopLeft = Offset(innerPadding, innerPadding)
                        val wheelRadius = (diameter - innerPadding * 2f) / 2f
                        val sweep = 360f / WHEEL_TIERS.size

                        // Outer dark bezel backing
                        drawCircle(
                            color = Color(0xFF120C22),
                            radius = radius
                        )

                        // Metallic gold rim ring
                        drawCircle(
                            brush = Brush.sweepGradient(
                                listOf(
                                    Color(0xFFFDE68A),
                                    Color(0xFFD97706),
                                    Color(0xFFFEF08A),
                                    Color(0xFFB45309),
                                    Color(0xFFFDE68A)
                                )
                            ),
                            radius = radius - 4.dp.toPx(),
                            style = Stroke(width = 10.dp.toPx())
                        )

                        // Slices
                        WHEEL_TIERS.forEachIndexed { i, tier ->
                            val startAngle = -90f + i * sweep
                            drawArc(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        tier.accentColor.copy(alpha = 0.92f),
                                        tier.primaryColor,
                                        tier.primaryColor.copy(alpha = 0.96f)
                                    ),
                                    center = center,
                                    radius = wheelRadius
                                ),
                                startAngle = startAngle,
                                sweepAngle = sweep,
                                useCenter = true,
                                topLeft = wheelTopLeft,
                                size = wheelRectSize
                            )

                            // Crisp divider stroke
                            drawArc(
                                color = Color(0xFFFFF3C4).copy(alpha = 0.85f),
                                startAngle = startAngle,
                                sweepAngle = sweep,
                                useCenter = true,
                                topLeft = wheelTopLeft,
                                size = wheelRectSize,
                                style = Stroke(width = 2.6.dp.toPx())
                            )

                            // Arabic text directly inside the slice
                            val midAngleDeg = startAngle + sweep / 2f
                            val midAngleRad = midAngleDeg * (PI / 180.0)
                            val textRadius = wheelRadius * 0.61f
                            val tx = center.x + (textRadius * cos(midAngleRad)).toFloat()
                            val ty = center.y + (textRadius * sin(midAngleRad)).toFloat()

                            drawIntoCanvas { canvas ->
                                val native = canvas.nativeCanvas
                                native.save()
                                native.translate(tx, ty)
                                // Keep text tangent-friendly and readable
                                native.rotate(midAngleDeg + 90f)

                                val line1Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                                    color = android.graphics.Color.WHITE
                                    textSize = 19.sp.toPx()
                                    textAlign = Paint.Align.CENTER
                                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                                    setShadowLayer(8f, 0f, 3f, Color(0xAA000000).toArgb())
                                }
                                val line2Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                                    color = Color(0xFFFFF7D6).toArgb()
                                    textSize = if (tier.sliceLine2.length > 2) 15.sp.toPx() else 20.sp.toPx()
                                    textAlign = Paint.Align.CENTER
                                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                                    setShadowLayer(8f, 0f, 3f, Color(0xAA000000).toArgb())
                                }

                                native.drawText(tier.sliceLine1, 0f, -6f, line1Paint)
                                native.drawText(tier.sliceLine2, 0f, 22.dp.toPx(), line2Paint)
                                native.restore()
                            }
                        }

                        // Twinkling rim bulbs (16 around the bezel)
                        val bulbCount = 16
                        val bulbRingRadius = radius - 6.dp.toPx()
                        for (b in 0 until bulbCount) {
                            val angleRad = (b * (360f / bulbCount)) * (PI / 180.0)
                            val bx = center.x + (bulbRingRadius * cos(angleRad)).toFloat()
                            val by = center.y + (bulbRingRadius * sin(angleRad)).toFloat()
                            val isLit = if (isSpinning) (b % 2 == 0) == (bulbPhase > 0.5f) else (b % 2 == 0)
                            drawCircle(
                                color = if (isLit) Color(0xFFFFFBEB) else Color(0xFF92400E),
                                radius = if (isLit) 3.8.dp.toPx() else 2.6.dp.toPx(),
                                center = Offset(bx, by)
                            )
                        }

                        // Subtle inner shadow ring
                        drawCircle(
                            color = Color(0xFF1A1033),
                            radius = 36.dp.toPx()
                        )
                        drawCircle(
                            brush = Brush.linearGradient(
                                listOf(Color(0xFFFEF08A), Color(0xFFD97706))
                            ),
                            radius = 36.dp.toPx(),
                            style = Stroke(width = 4.5.dp.toPx())
                        )
                    }

                    // Center hub badge ("Shafra")
                    Surface(
                        shape = CircleShape,
                        color = Color(0xFF1B1233),
                        border = BorderStroke(2.dp, ShafraColors.GoldLight),
                        modifier = Modifier
                            .size(62.dp)
                            .clickable(enabled = !isSpinning && selectedTier == null) {
                                isSpinning = true
                                val chosenIndex = Random.nextInt(WHEEL_TIERS.size)
                                val sweep = 360f / WHEEL_TIERS.size
                                val targetAngleInCircle = 360f - (chosenIndex * sweep + sweep / 2f)
                                val jitter = Random.nextFloat() * 34f - 17f
                                val currentMod = rotation.value % 360f
                                val totalRotation =
                                    rotation.value - currentMod + 360f * 7 + targetAngleInCircle + jitter
                                scope.launch {
                                    rotation.animateTo(
                                        targetValue = totalRotation,
                                        animationSpec = tween(
                                            durationMillis = 3600,
                                            easing = CubicBezierEasing(0.14f, 1f, 0.25f, 1f)
                                        )
                                    )
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    selectedTier = WHEEL_TIERS[chosenIndex]
                                    isSpinning = false
                                }
                            }
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AutoAwesome,
                                contentDescription = null,
                                tint = ShafraColors.GoldLight,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "لفّ",
                                color = ShafraColors.IvoryText,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }

                    // Crisp pointer marker at top center
                    Canvas(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .offset(y = 2.dp)
                            .size(width = 36.dp, height = 38.dp)
                    ) {
                        val shadowPath = Path().apply {
                            moveTo(size.width / 2f, size.height)
                            lineTo(2f, 4f)
                            lineTo(size.width - 2f, 4f)
                            close()
                        }
                        drawPath(shadowPath, color = Color(0x88000000))

                        val pointerPath = Path().apply {
                            moveTo(size.width / 2f, size.height - 3f)
                            lineTo(4f, 2f)
                            lineTo(size.width - 4f, 2f)
                            close()
                        }
                        drawPath(
                            pointerPath,
                            brush = Brush.verticalGradient(
                                listOf(Color(0xFFFEF08A), Color(0xFFF59E0B))
                            )
                        )
                        drawPath(
                            pointerPath,
                            color = Color(0xFF451A03),
                            style = Stroke(width = 2.5f)
                        )
                    }
                }

                Spacer(Modifier.height(26.dp))

                // Main spin CTA button (before landing)
                AnimatedVisibility(visible = selectedTier == null) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = Color.Transparent,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(58.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(ShafraColors.GoldGradient)
                            .clickable(enabled = !isSpinning) {
                                isSpinning = true
                                val chosenIndex = Random.nextInt(WHEEL_TIERS.size)
                                val sweep = 360f / WHEEL_TIERS.size
                                val targetAngleInCircle = 360f - (chosenIndex * sweep + sweep / 2f)
                                val jitter = Random.nextFloat() * 34f - 17f
                                val currentMod = rotation.value % 360f
                                val totalRotation =
                                    rotation.value - currentMod + 360f * 7 + targetAngleInCircle + jitter
                                scope.launch {
                                    rotation.animateTo(
                                        targetValue = totalRotation,
                                        animationSpec = tween(
                                            durationMillis = 3600,
                                            easing = CubicBezierEasing(0.14f, 1f, 0.25f, 1f)
                                        )
                                    )
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    selectedTier = WHEEL_TIERS[chosenIndex]
                                    isSpinning = false
                                }
                            }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = if (isSpinning) "العجلة بتلف..." else "لف العجلة 🎲",
                                color = ShafraColors.Background,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 18.sp
                            )
                        }
                    }
                }
            }

            // Gorgeous result popup card: "جالك صعب!" / "جالك صعب نار! 🔥" etc.
            AnimatedVisibility(
                visible = selectedTier != null,
                enter = fadeIn(tween(240)) + scaleIn(
                    initialScale = 0.78f,
                    animationSpec = spring(dampingRatio = 0.65f, stiffness = 360f)
                ),
                exit = fadeOut(tween(180)),
                modifier = Modifier.fillMaxSize()
            ) {
                selectedTier?.let { tier ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color(0xAA0A0614)),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 380.dp)
                                .padding(horizontal = 12.dp),
                            shape = RoundedCornerShape(30.dp),
                            color = ShafraColors.Surface,
                            border = BorderStroke(
                                2.2.dp,
                                Brush.linearGradient(
                                    listOf(tier.accentColor, ShafraColors.GoldLight, tier.primaryColor)
                                )
                            )
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 24.dp, vertical = 28.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(86.dp)
                                        .clip(CircleShape)
                                        .background(
                                            Brush.radialGradient(
                                                listOf(
                                                    tier.accentColor.copy(alpha = 0.45f),
                                                    tier.primaryColor.copy(alpha = 0.25f)
                                                )
                                            )
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(text = tier.emoji, fontSize = 42.sp)
                                }

                                Spacer(Modifier.height(16.dp))

                                Surface(
                                    shape = RoundedCornerShape(99.dp),
                                    color = tier.primaryColor.copy(alpha = 0.3f),
                                    border = BorderStroke(1.dp, tier.accentColor)
                                ) {
                                    Text(
                                        text = "مستوى لغز النهارده",
                                        color = tier.accentColor,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp)
                                    )
                                }

                                Spacer(Modifier.height(12.dp))

                                Text(
                                    text = tier.resultHeadline,
                                    color = ShafraColors.IvoryText,
                                    fontSize = 28.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    textAlign = TextAlign.Center
                                )

                                Spacer(Modifier.height(8.dp))

                                Text(
                                    text = tier.resultSubtitle,
                                    color = ShafraColors.SecondaryText,
                                    fontSize = 15.sp,
                                    textAlign = TextAlign.Center,
                                    lineHeight = 22.sp
                                )

                                Spacer(Modifier.height(24.dp))

                                Surface(
                                    shape = RoundedCornerShape(18.dp),
                                    color = Color.Transparent,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(56.dp)
                                        .clip(RoundedCornerShape(18.dp))
                                        .background(ShafraColors.GoldGradient)
                                        .clickable { onDifficultyLocked(tier.difficulty) }
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center
                                    ) {
                                        Text(
                                            text = "ابدأ لغز النهارده",
                                            color = ShafraColors.Background,
                                            fontSize = 18.sp,
                                            fontWeight = FontWeight.ExtraBold
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(text = "🚀", fontSize = 18.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
