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
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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

private const val FIRST_LETTER_PREFS = "shafra_first_letter_prefs"
private const val FIRST_LETTER_BEST_KEY = "best_score"

private fun firstLetterTimeForDiff(diff: Int): Int = when (diff) {
    2, 3 -> 30
    4 -> 45
    5 -> 60
    else -> 30
}

private fun baseRewardForDiff(diff: Int): Int = when (diff) {
    2 -> 15
    3 -> 20
    4 -> 25
    5 -> 35
    else -> 20
}

private fun flDiffLabel(diff: Int): String = when (diff) {
    2 -> "متوسط (30ث)"
    3 -> "فوق المتوسط (30ث)"
    4 -> "صعب (45ث)"
    5 -> "صعب نار 🔥 (60ث)"
    else -> "عشوائي"
}

@Composable
fun FirstLetterSection(
    allRiddles: List<Riddle>,
    onPlayCorrect: () -> Unit,
    onPlayWrong: () -> Unit,
    onPlayHint: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences(FIRST_LETTER_PREFS, Context.MODE_PRIVATE) }

    var selectedDiff by remember { mutableIntStateOf(0) }
    var bestScore by remember { mutableIntStateOf(prefs.getInt(FIRST_LETTER_BEST_KEY, 0)) }
    var score by remember { mutableIntStateOf(0) }
    var solvedCount by remember { mutableIntStateOf(0) }
    var guessInput by remember { mutableStateOf("") }
    var feedbackMsg by remember { mutableStateOf<String?>(null) }
    var feedbackOk by remember { mutableStateOf<Boolean?>(null) }
    var roundOver by remember { mutableStateOf(false) }
    var roundId by remember { mutableIntStateOf(1) }
    var shakeTick by remember { mutableIntStateOf(0) }

    val usedIndices = remember { mutableStateListOf<Int>() }
    val revealedPositions = remember { mutableStateListOf<Int>() }

    fun pickNext(diffFilter: Int): Riddle? {
        if (allRiddles.isEmpty()) return null
        val pool = if (diffFilter in 2..5) allRiddles.filter { it.difficulty == diffFilter } else allRiddles
        if (pool.isEmpty()) return allRiddles.random()
        val unused = pool.filter { it.index !in usedIndices }
        val chosen = if (unused.isNotEmpty()) unused.random() else {
            usedIndices.clear()
            pool.random()
        }
        usedIndices.add(chosen.index)
        return chosen
    }

    var currentRiddle by remember { mutableStateOf(pickNext(selectedDiff)) }
    val riddleDiff = currentRiddle?.difficulty ?: 3
    val roundTotalSeconds = firstLetterTimeForDiff(riddleDiff)
    var timeLeft by remember { mutableIntStateOf(roundTotalSeconds) }

    fun moveNextRound(diffOverride: Int = selectedDiff) {
        val next = pickNext(diffOverride)
        currentRiddle = next
        revealedPositions.clear()
        guessInput = ""
        feedbackMsg = null
        feedbackOk = null
        roundOver = false
        timeLeft = firstLetterTimeForDiff(next?.difficulty ?: 3)
        roundId += 1
    }

    // Countdown timer
    LaunchedEffect(roundId, roundOver) {
        if (roundOver) {
            delay(1300L)
            moveNextRound()
            return@LaunchedEffect
        }
        while (timeLeft > 0 && !roundOver) {
            delay(1000L)
            timeLeft -= 1
        }
        if (timeLeft <= 0 && !roundOver) {
            onPlayWrong()
            roundOver = true
            feedbackOk = false
            feedbackMsg = "⏰ خلص الوقت! الإجابة كانت: ${currentRiddle?.canonicalAnswer.orEmpty()}"
        }
    }

    val shakeOffset = remember { Animatable(0f) }
    LaunchedEffect(shakeTick) {
        if (shakeTick > 0) {
            listOf(-18f, 18f, -12f, 12f, -6f, 6f, 0f).forEach { target ->
                shakeOffset.animateTo(target, animationSpec = tween(40))
            }
        }
    }

    val canonical = currentRiddle?.canonicalAnswer.orEmpty()
    val revealableIndices = remember(canonical) {
        canonical.mapIndexedNotNull { idx, c -> if (!c.isWhitespace()) idx else null }
    }
    val maskedAnswer = remember(canonical, revealedPositions.size) {
        buildString {
            canonical.forEachIndexed { idx, ch ->
                when {
                    ch.isWhitespace() -> append("   ")
                    idx in revealedPositions -> { append(ch); append(" ") }
                    else -> append("_ ")
                }
            }
        }.trim()
    }
    val currentReward = (baseRewardForDiff(riddleDiff) - (revealedPositions.size * 3)).coerceAtLeast(2)

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = ShafraColors.GoldLight,
        unfocusedBorderColor = ShafraColors.BorderViolet,
        focusedContainerColor = ShafraColors.SurfaceElevated,
        unfocusedContainerColor = ShafraColors.SurfaceElevated,
        focusedTextColor = ShafraColors.IvoryText,
        unfocusedTextColor = ShafraColors.IvoryText,
        cursorColor = ShafraColors.GoldLight
    )

    val submitGuess = {
        val cleaned = guessInput.trim()
        val riddle = currentRiddle
        if (cleaned.isEmpty()) {
            feedbackOk = false
            feedbackMsg = "اكتب إجابتك الأول!"
        } else if (riddle != null && !roundOver) {
            if (ArabicNormalizer.isMatch(cleaned, riddle.acceptedAnswers)) {
                onPlayCorrect()
                score += currentReward
                solvedCount += 1
                if (score > bestScore) {
                    bestScore = score
                    prefs.edit().putInt(FIRST_LETTER_BEST_KEY, bestScore).apply()
                }
                feedbackOk = true
                feedbackMsg = "🎉 صح! +$currentReward نقطة — الإجابة: ${riddle.canonicalAnswer}"
                roundOver = true
                guessInput = ""
            } else {
                onPlayWrong()
                shakeTick += 1
                feedbackOk = false
                feedbackMsg = "❌ مش صح، جرّب تاني أو اكشف حرف!"
                guessInput = ""
            }
        }
    }

    val timerColor = when {
        timeLeft <= 7 -> ShafraColors.Error
        timeLeft <= 15 -> ShafraColors.GoldLight
        else -> ShafraColors.Success
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header bar
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = ShafraColors.Surface,
            border = BorderStroke(1.dp, ShafraColors.VioletGlow.copy(alpha = 0.7f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع", tint = ShafraColors.GoldLight)
                    }
                    Column {
                        Text("تحدي الحرف الأول", color = ShafraColors.IvoryText, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
                        Text("أوفلاين وأونلاين • أعلى سكور: $bestScore", color = ShafraColors.SecondaryText, fontSize = 10.sp)
                    }
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = timerColor.copy(alpha = 0.18f),
                    border = BorderStroke(1.2.dp, timerColor),
                    modifier = Modifier.padding(end = 6.dp)
                ) {
                    Text(
                        text = "⏱ $timeLeft ث",
                        color = timerColor,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
        }

        // Difficulty selector
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(0, 2, 3, 4, 5).forEach { diff ->
                val active = selectedDiff == diff
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (active) ShafraColors.GoldLight else ShafraColors.SurfaceElevated,
                    border = BorderStroke(1.dp, if (active) ShafraColors.GoldLight else ShafraColors.BorderViolet),
                    modifier = Modifier.clickable {
                        selectedDiff = diff
                        moveNextRound(diff)
                    }
                ) {
                    Text(
                        text = flDiffLabel(diff),
                        color = if (active) ShafraColors.Background else ShafraColors.IvoryText,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                    )
                }
            }
        }

        // Stats row
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Surface(shape = RoundedCornerShape(12.dp), color = ShafraColors.SurfaceElevated, modifier = Modifier.weight(1f)) {
                Text("⭐ السكور: $score", color = ShafraColors.GoldLight, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(vertical = 8.dp))
            }
            Surface(shape = RoundedCornerShape(12.dp), color = ShafraColors.SurfaceElevated, modifier = Modifier.weight(1f)) {
                Text("🎯 الجائزة: +$currentReward", color = ShafraColors.VioletSoft, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(vertical = 8.dp))
            }
            Surface(shape = RoundedCornerShape(12.dp), color = ShafraColors.SurfaceElevated, modifier = Modifier.weight(1f)) {
                Text("🏆 المحلول: $solvedCount", color = ShafraColors.IvoryText, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(vertical = 8.dp))
            }
        }

        // Riddle & masked answer card
        Surface(
            modifier = Modifier.fillMaxWidth().graphicsLayer { translationX = shakeOffset.value },
            shape = RoundedCornerShape(24.dp),
            color = ShafraColors.Surface,
            border = BorderStroke(
                1.8.dp,
                when {
                    feedbackOk == true -> ShafraColors.Success
                    feedbackOk == false -> ShafraColors.Error
                    else -> ShafraColors.VioletGlow
                }
            )
        ) {
            Column(modifier = Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = flDiffLabel(riddleDiff),
                    color = ShafraColors.GoldLight,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    text = currentRiddle?.question ?: "جاري التحميل...",
                    color = ShafraColors.IvoryText,
                    fontSize = 19.sp,
                    lineHeight = 29.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(16.dp))

                // Masked letters display
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = ShafraColors.SurfaceElevated,
                    border = BorderStroke(1.2.dp, ShafraColors.GoldLight.copy(alpha = 0.55f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (roundOver) canonical else maskedAnswer,
                        color = ShafraColors.GoldLight,
                        fontSize = 22.sp,
                        letterSpacing = 2.sp,
                        fontWeight = FontWeight.ExtraBold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp)
                    )
                }

                if (!feedbackMsg.isNullOrBlank()) {
                    Spacer(Modifier.height(12.dp))
                    AnimatedVisibility(visible = true, enter = fadeIn() + scaleIn()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (feedbackOk == true) ShafraColors.Success.copy(alpha = 0.2f) else ShafraColors.Error.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, if (feedbackOk == true) ShafraColors.Success else ShafraColors.Error),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = feedbackMsg.orEmpty(),
                                color = ShafraColors.IvoryText,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))
                if (!roundOver) {
                    val hiddenLeft = revealableIndices.filter { it !in revealedPositions }
                    OutlinedTextField(
                        value = guessInput,
                        onValueChange = { guessInput = it },
                        placeholder = { Text("اكتب الإجابة كاملة...", color = ShafraColors.SecondaryText) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { submitGuess() }),
                        shape = RoundedCornerShape(14.dp),
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = ShafraColors.SurfaceElevated,
                            border = BorderStroke(1.2.dp, if (hiddenLeft.size > 1) ShafraColors.GoldLight else ShafraColors.BorderViolet),
                            modifier = Modifier
                                .weight(0.95f)
                                .height(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable(enabled = hiddenLeft.size > 1) {
                                    onPlayHint()
                                    val pick = hiddenLeft.random()
                                    revealedPositions.add(pick)
                                }
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                                Icon(Icons.Filled.Visibility, contentDescription = null, tint = ShafraColors.GoldLight, modifier = Modifier.size(17.dp))
                                Spacer(Modifier.width(5.dp))
                                Text("اكشف حرف (-3)", color = ShafraColors.GoldLight, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Color.Transparent,
                            modifier = Modifier
                                .weight(1.2f)
                                .height(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(ShafraColors.GoldGradient)
                                .clickable { submitGuess() }
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                                Icon(Icons.Filled.Send, contentDescription = null, tint = ShafraColors.Background, modifier = Modifier.size(17.dp))
                                Spacer(Modifier.width(5.dp))
                                Text("إرسال", color = ShafraColors.Background, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
                            }
                        }
                    }
                } else {
                    Text(
                        text = "جاري الانتقال للغز الجديد...",
                        color = ShafraColors.GoldLight,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 13.sp
                    )
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(12.dp),
            color = ShafraColors.SurfaceElevated.copy(alpha = 0.7f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "الزمن: 30ث للمتوسط وفوق المتوسط • 45ث للصعب • 60ث للصعب نار — مش بيظهر في شاشة التقدم.",
                color = ShafraColors.SecondaryText,
                fontSize = 11.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(10.dp)
            )
        }
        Spacer(Modifier.height(80.dp))
    }
}
