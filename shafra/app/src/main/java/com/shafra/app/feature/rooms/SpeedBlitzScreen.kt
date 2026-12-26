package com.shafra.app.feature.rooms

import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shafra.app.core.text.ArabicNormalizer
import com.shafra.app.core.theme.ShafraColors
import com.shafra.app.feature.dailyriddle.domain.Riddle
import kotlinx.coroutines.delay

private enum class BlitzPhase { READY, PLAYING, FINISHED }

private fun blitzDiffBadge(difficulty: Int): Pair<String, Color> = when (difficulty) {
    2 -> "متوسط" to Color(0xFF22D3EE)
    3 -> "فوق المتوسط" to Color(0xFFA78BFA)
    4 -> "صعب" to Color(0xFFF5B82E)
    5 -> "صعب نار 🔥" to Color(0xFFF43F5E)
    else -> "عشوائي" to ShafraColors.GoldLight
}

@Composable
fun SpeedBlitzSection(
    allRiddles: List<Riddle>,
    onPlayCorrect: () -> Unit,
    onPlayWrong: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("shafra_blitz_prefs", Context.MODE_PRIVATE) }

    var phase by remember { mutableStateOf(BlitzPhase.READY) }
    var bestScore by remember { mutableIntStateOf(prefs.getInt("best_score", 0)) }
    var bestSolved by remember { mutableIntStateOf(prefs.getInt("best_solved", 0)) }
    var isNewRecord by remember { mutableStateOf(false) }

    var secondsLeft by remember { mutableIntStateOf(60) }
    var score by remember { mutableIntStateOf(0) }
    var solvedCount by remember { mutableIntStateOf(0) }
    var skippedCount by remember { mutableIntStateOf(0) }
    var inputText by remember { mutableStateOf("") }
    var feedbackText by remember { mutableStateOf<String?>(null) }
    var feedbackPositive by remember { mutableStateOf(true) }
    var shakeTick by remember { mutableIntStateOf(0) }

    val usedIndices = remember { mutableStateListOf<Int>() }
    var lastDifficulty by remember { mutableIntStateOf(-1) }
    var currentRiddle by remember { mutableStateOf<Riddle?>(null) }

    // Truly random across mixed difficulties (never two consecutive riddles from the same tier if possible)
    fun pickMixedRandomRiddle(): Riddle? {
        if (allRiddles.isEmpty()) return null
        val availableTiers = listOf(2, 3, 4, 5).filter { tier ->
            allRiddles.any { it.difficulty == tier }
        }
        val preferredTiers = availableTiers.filter { it != lastDifficulty }.ifEmpty { availableTiers }
        val chosenTier = preferredTiers.random()
        val tierPool = allRiddles.filter { it.difficulty == chosenTier }
        val unused = tierPool.filter { it.index !in usedIndices }
        val picked = if (unused.isNotEmpty()) unused.random() else tierPool.random()
        lastDifficulty = picked.difficulty
        usedIndices.add(picked.index)
        return picked
    }

    fun finishRound() {
        phase = BlitzPhase.FINISHED
        if (score > bestScore) {
            bestScore = score
            bestSolved = solvedCount
            isNewRecord = true
            prefs.edit()
                .putInt("best_score", bestScore)
                .putInt("best_solved", bestSolved)
                .apply()
        } else {
            isNewRecord = false
        }
    }

    fun startRound() {
        usedIndices.clear()
        lastDifficulty = -1
        secondsLeft = 60
        score = 0
        solvedCount = 0
        skippedCount = 0
        inputText = ""
        feedbackText = null
        isNewRecord = false
        currentRiddle = pickMixedRandomRiddle()
        phase = BlitzPhase.PLAYING
    }

    LaunchedEffect(phase) {
        if (phase == BlitzPhase.PLAYING) {
            while (secondsLeft > 0 && phase == BlitzPhase.PLAYING) {
                delay(1_000L)
                secondsLeft = (secondsLeft - 1).coerceAtLeast(0)
            }
            if (secondsLeft <= 0 && phase == BlitzPhase.PLAYING) {
                finishRound()
            }
        }
    }

    val shakeOffset = remember { Animatable(0f) }
    LaunchedEffect(shakeTick) {
        if (shakeTick > 0) {
            listOf(-18f, 18f, -12f, 12f, -6f, 6f, 0f).forEach { shakeOffset.animateTo(it, tween(40)) }
        }
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = ShafraColors.GoldLight,
        unfocusedBorderColor = ShafraColors.BorderViolet,
        focusedContainerColor = ShafraColors.SurfaceElevated,
        unfocusedContainerColor = ShafraColors.SurfaceElevated,
        focusedTextColor = ShafraColors.IvoryText,
        unfocusedTextColor = ShafraColors.IvoryText,
        cursorColor = ShafraColors.GoldLight
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع", tint = ShafraColors.GoldLight)
                }
                Icon(Icons.Filled.Bolt, contentDescription = null, tint = ShafraColors.GoldLight, modifier = Modifier.size(26.dp))
                Spacer(Modifier.width(4.dp))
                Text("تحدّي الـ 60 ثانية", color = ShafraColors.IvoryText, fontSize = 19.sp, fontWeight = FontWeight.ExtraBold)
            }
            Text("أفضل سكور: $bestScore", color = ShafraColors.GoldLight, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }

        when (phase) {
            BlitzPhase.READY -> {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = ShafraColors.Surface,
                    border = BorderStroke(1.5.dp, ShafraColors.GoldLight.copy(alpha = 0.7f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("⚡", fontSize = 54.sp)
                        Text(
                            text = "Speed Blitz — عشوائي ضد الوقت!",
                            color = ShafraColors.GoldLight,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.ExtraBold,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "• ألغاز عشوائية مشكلة (مرة متوسط، مرة صعب، مرة صعب نار 🔥)\n• 60 ثانية تحل فيها أكبر عدد ممكن\n• كل حل صح يزودلك +5 ثواني ونقاط حسب الصعوبة\n• التخطي يخصم 3 ثواني بس\n• شغّال أوفلاين 100% من غير نت!",
                            color = ShafraColors.IvoryText,
                            fontSize = 14.sp,
                            lineHeight = 24.sp,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(6.dp))
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = Color.Transparent,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(ShafraColors.GoldGradient)
                                .clickable { startRound() }
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                                Icon(Icons.Filled.Bolt, contentDescription = null, tint = ShafraColors.Background)
                                Spacer(Modifier.width(6.dp))
                                Text("ابدأ التحدّي الآن!", color = ShafraColors.Background, fontWeight = FontWeight.ExtraBold, fontSize = 17.sp)
                            }
                        }
                    }
                }
            }

            BlitzPhase.PLAYING -> {
                val riddle = currentRiddle
                val (badgeLabel, badgeColor) = blitzDiffBadge(riddle?.difficulty ?: 3)
                val timeColor = when {
                    secondsLeft <= 10 -> ShafraColors.Error
                    secondsLeft <= 25 -> Color(0xFFFB923C)
                    else -> ShafraColors.GoldLight
                }
                val barProgress = (secondsLeft / 60f).coerceIn(0f, 1f)

                // Timer + Score Bar
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = ShafraColors.Surface,
                    border = BorderStroke(1.2.dp, timeColor.copy(alpha = 0.7f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.Timer, contentDescription = null, tint = timeColor)
                                Spacer(Modifier.width(6.dp))
                                Text("$secondsLeft ثانية", color = timeColor, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
                            }
                            Text(
                                text = "⭐ $score ن  •  ✅ $solvedCount",
                                color = ShafraColors.GoldLight,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                        LinearProgressIndicator(
                            progress = { barProgress },
                            color = timeColor,
                            trackColor = ShafraColors.SurfaceElevated,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp))
                        )
                    }
                }

                // Riddle Card
                val submitBlitzGuess = {
                    val cleaned = inputText.trim()
                    if (cleaned.isNotEmpty() && riddle != null) {
                        val ok = ArabicNormalizer.isMatch(cleaned, riddle.acceptedAnswers)
                        if (ok) {
                            onPlayCorrect()
                            val bonusPts = when (riddle.difficulty) {
                                5 -> 20
                                4 -> 15
                                3 -> 12
                                else -> 10
                            }
                            score += bonusPts
                            solvedCount += 1
                            secondsLeft = (secondsLeft + 5).coerceAtMost(99)
                            feedbackPositive = true
                            feedbackText = "✅ صح! +$bonusPts نقطة و +5 ثواني"
                            inputText = ""
                            currentRiddle = pickMixedRandomRiddle()
                        } else {
                            onPlayWrong()
                            feedbackPositive = false
                            feedbackText = "❌ غلط! جرّب تاني أو تخطّاه"
                            inputText = ""
                            shakeTick += 1
                        }
                    }
                }

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer { translationX = shakeOffset.value },
                    shape = RoundedCornerShape(24.dp),
                    color = ShafraColors.Surface,
                    border = BorderStroke(1.5.dp, badgeColor.copy(alpha = 0.7f))
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = badgeColor.copy(alpha = 0.18f),
                            border = BorderStroke(1.dp, badgeColor)
                        ) {
                            Text(
                                text = "لغز #${riddle?.index ?: 0} • $badgeLabel",
                                color = badgeColor,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                            )
                        }
                        Spacer(Modifier.height(14.dp))
                        Text(
                            text = riddle?.question.orEmpty(),
                            color = ShafraColors.IvoryText,
                            fontSize = 19.sp,
                            lineHeight = 29.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )

                        AnimatedVisibility(visible = !feedbackText.isNullOrBlank(), enter = fadeIn() + scaleIn()) {
                            Text(
                                text = feedbackText.orEmpty(),
                                color = if (feedbackPositive) ShafraColors.Success else ShafraColors.Error,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(top = 10.dp)
                            )
                        }

                        Spacer(Modifier.height(16.dp))
                        OutlinedTextField(
                            value = inputText,
                            onValueChange = { inputText = it },
                            placeholder = { Text("بسرعة! اكتب الإجابة...", color = ShafraColors.SecondaryText) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = { submitBlitzGuess() }),
                            shape = RoundedCornerShape(14.dp),
                            colors = fieldColors,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = Color.Transparent,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(ShafraColors.GoldGradient)
                                    .clickable { submitBlitzGuess() }
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                                    Icon(Icons.Filled.Send, contentDescription = null, tint = ShafraColors.Background, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("إرسال", color = ShafraColors.Background, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = ShafraColors.SurfaceElevated,
                                border = BorderStroke(1.dp, ShafraColors.BorderViolet),
                                modifier = Modifier
                                    .height(50.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable {
                                        skippedCount += 1
                                        secondsLeft = (secondsLeft - 3).coerceAtLeast(0)
                                        feedbackPositive = false
                                        feedbackText = "⏭️ تم التخطي (-3 ث) • الإجابة كانت: ${riddle?.canonicalAnswer.orEmpty()}"
                                        inputText = ""
                                        if (secondsLeft <= 0) finishRound() else currentRiddle = pickMixedRandomRiddle()
                                    }
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 14.dp)
                                ) {
                                    Icon(Icons.Filled.SkipNext, contentDescription = null, tint = ShafraColors.VioletSoft)
                                    Spacer(Modifier.width(2.dp))
                                    Text("تخطي", color = ShafraColors.VioletSoft, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                }
                            }
                        }
                    }
                }
            }

            BlitzPhase.FINISHED -> {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = ShafraColors.Surface,
                    border = BorderStroke(1.8.dp, ShafraColors.GoldLight),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Filled.EmojiEvents, contentDescription = null, tint = ShafraColors.GoldLight, modifier = Modifier.size(56.dp))
                        Text(
                            text = if (isNewRecord) "🎉 رقم قياسي جديد!" else "انتهى الوقت!",
                            color = ShafraColors.GoldLight,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = "النقاط: $score  •  ألغاز محلولة: $solvedCount  •  تخطي: $skippedCount",
                            color = ShafraColors.IvoryText,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "أعلى سكور ليك: $bestScore نقطة ($bestSolved لغز)",
                            color = ShafraColors.VioletSoft,
                            fontSize = 13.sp
                        )
                        Spacer(Modifier.height(8.dp))
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Color.Transparent,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(ShafraColors.GoldGradient)
                                .clickable { startRound() }
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                                Icon(Icons.Filled.Refresh, contentDescription = null, tint = ShafraColors.Background)
                                Spacer(Modifier.width(6.dp))
                                Text("العب جولة تانية!", color = ShafraColors.Background, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(92.dp))
    }
}
