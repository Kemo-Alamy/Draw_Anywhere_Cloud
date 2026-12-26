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
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Send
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

private const val SURVIVAL_PREFS = "shafra_survival_prefs"
private const val SURVIVAL_BEST_KEY = "best_streak"
private const val MAX_HEARTS = 3
private const val HINT_COST = 20

private fun survivalDiffLabel(diff: Int): String = when (diff) {
    2 -> "متوسط"
    3 -> "فوق المتوسط"
    4 -> "صعب"
    5 -> "صعب نار 🔥"
    else -> "عشوائي"
}

@Composable
fun SurvivalModeSection(
    allRiddles: List<Riddle>,
    onPlayCorrect: () -> Unit,
    onPlayWrong: () -> Unit,
    onPlayHint: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences(SURVIVAL_PREFS, Context.MODE_PRIVATE) }

    var selectedDiff by remember { mutableIntStateOf(0) }
    var bestStreak by remember { mutableIntStateOf(prefs.getInt(SURVIVAL_BEST_KEY, 0)) }
    var hearts by remember { mutableIntStateOf(MAX_HEARTS) }
    var streak by remember { mutableIntStateOf(0) }
    var totalSolved by remember { mutableIntStateOf(0) }
    var points by remember { mutableIntStateOf(0) }
    var gameOver by remember { mutableStateOf(false) }
    var isSolvedFlash by remember { mutableStateOf(false) }
    var hintRevealed by remember { mutableStateOf(false) }
    var guessInput by remember { mutableStateOf("") }
    var feedbackMsg by remember { mutableStateOf<String?>(null) }
    var feedbackOk by remember { mutableStateOf<Boolean?>(null) }
    var shakeTick by remember { mutableIntStateOf(0) }

    val usedIndices = remember { mutableStateListOf<Int>() }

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

    fun restartRun(diff: Int = selectedDiff) {
        selectedDiff = diff
        usedIndices.clear()
        hearts = MAX_HEARTS
        streak = 0
        totalSolved = 0
        points = 0
        gameOver = false
        isSolvedFlash = false
        hintRevealed = false
        guessInput = ""
        feedbackMsg = null
        feedbackOk = null
        currentRiddle = pickNext(diff)
    }

    LaunchedEffect(isSolvedFlash, totalSolved) {
        if (isSolvedFlash && !gameOver) {
            delay(1100L)
            currentRiddle = pickNext(selectedDiff)
            isSolvedFlash = false
            hintRevealed = false
            feedbackMsg = null
            feedbackOk = null
            guessInput = ""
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
            feedbackMsg = "اكتب إجابتك الأول!"
            feedbackOk = false
        } else if (riddle != null && !isSolvedFlash && !gameOver) {
            val ok = ArabicNormalizer.isMatch(cleaned, riddle.acceptedAnswers)
            if (ok) {
                onPlayCorrect()
                streak += 1
                totalSolved += 1
                points += 10
                if (streak > bestStreak) {
                    bestStreak = streak
                    prefs.edit().putInt(SURVIVAL_BEST_KEY, bestStreak).apply()
                }
                val bonusHeart = if (streak % 5 == 0 && hearts < MAX_HEARTS) {
                    hearts += 1
                    " • +1 قلب ❤️"
                } else ""
                feedbackOk = true
                feedbackMsg = "🎉 صح! +10 ن • سلسلة $streak$bonusHeart"
                isSolvedFlash = true
                guessInput = ""
            } else {
                onPlayWrong()
                hearts -= 1
                streak = 0
                shakeTick += 1
                guessInput = ""
                if (hearts <= 0) {
                    hearts = 0
                    gameOver = true
                    feedbackOk = false
                    feedbackMsg = "💔 خلصت القلوب! الإجابة كانت: ${riddle.canonicalAnswer}"
                } else {
                    feedbackOk = false
                    feedbackMsg = "❌ غلط! خسرت قلب — فاضلك $hearts قلوب"
                }
            }
        }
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
            border = BorderStroke(1.dp, Color(0xFFF43F5E).copy(alpha = 0.6f)),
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
                        Text("البقاء للأقوى (أوفلاين)", color = ShafraColors.IvoryText, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
                        Text("أعلى سلسلة: $bestStreak • لا يظهر في شاشة التقدم", color = ShafraColors.SecondaryText, fontSize = 10.sp)
                    }
                }
                Text(
                    text = "❤️".repeat(hearts) + "🖤".repeat((MAX_HEARTS - hearts).coerceAtLeast(0)),
                    fontSize = 16.sp,
                    modifier = Modifier.padding(end = 6.dp)
                )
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
                    modifier = Modifier.clickable { restartRun(diff) }
                ) {
                    Text(
                        text = survivalDiffLabel(diff),
                        color = if (active) ShafraColors.Background else ShafraColors.IvoryText,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                    )
                }
            }
        }

        // Live stats pill
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Surface(shape = RoundedCornerShape(12.dp), color = ShafraColors.SurfaceElevated, modifier = Modifier.weight(1f)) {
                Text("🔥 السلسلة: $streak", color = ShafraColors.GoldLight, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(vertical = 8.dp))
            }
            Surface(shape = RoundedCornerShape(12.dp), color = ShafraColors.SurfaceElevated, modifier = Modifier.weight(1f)) {
                Text("⭐ نقاطك: $points ن", color = ShafraColors.VioletSoft, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(vertical = 8.dp))
            }
            Surface(shape = RoundedCornerShape(12.dp), color = ShafraColors.SurfaceElevated, modifier = Modifier.weight(1f)) {
                Text("🏆 المحلول: $totalSolved", color = ShafraColors.IvoryText, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(vertical = 8.dp))
            }
        }

        if (gameOver) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = ShafraColors.Surface,
                border = BorderStroke(1.8.dp, Color(0xFFF43F5E)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("💔 انتهت المحاولة!", color = Color(0xFFF43F5E), fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
                    if (!feedbackMsg.isNullOrBlank()) {
                        Text(feedbackMsg.orEmpty(), color = ShafraColors.IvoryText, fontSize = 14.sp, textAlign = TextAlign.Center)
                    }
                    Text("حليت $totalSolved لغز • أعلى سلسلة: $bestStreak 🔥", color = ShafraColors.GoldLight, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(4.dp))

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color.Transparent,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(ShafraColors.GoldGradient)
                            .clickable { restartRun() }
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                            Icon(Icons.Filled.Refresh, contentDescription = null, tint = ShafraColors.Background)
                            Spacer(Modifier.width(6.dp))
                            Text("العب تاني", color = ShafraColors.Background, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                        }
                    }
                }
            }
        } else {
            val riddle = currentRiddle
            Surface(
                modifier = Modifier.fillMaxWidth().graphicsLayer { translationX = shakeOffset.value },
                shape = RoundedCornerShape(24.dp),
                color = ShafraColors.Surface,
                border = BorderStroke(
                    1.8.dp,
                    when {
                        feedbackOk == true -> ShafraColors.Success
                        feedbackOk == false -> ShafraColors.Error
                        else -> Color(0xFFF43F5E).copy(alpha = 0.7f)
                    }
                )
            ) {
                Column(modifier = Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = survivalDiffLabel(riddle?.difficulty ?: 3),
                            color = ShafraColors.GoldLight,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                        if (!isSolvedFlash && !hintRevealed && !riddle?.hint.isNullOrBlank()) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (points >= HINT_COST) ShafraColors.GoldLight.copy(alpha = 0.2f) else ShafraColors.SurfaceElevated,
                                border = BorderStroke(1.dp, if (points >= HINT_COST) ShafraColors.GoldLight else ShafraColors.BorderViolet),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        if (points >= HINT_COST) {
                                            onPlayHint()
                                            points -= HINT_COST
                                            hintRevealed = true
                                        } else {
                                            feedbackOk = false
                                            feedbackMsg = "محتاج 20 نقطة عشان تفتح التلميح (معاك $points ن)"
                                        }
                                    }
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)) {
                                    Icon(Icons.Filled.Lightbulb, contentDescription = null, tint = ShafraColors.GoldLight, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("تلميح (20 ن)", color = if (points >= HINT_COST) ShafraColors.GoldLight else ShafraColors.SecondaryText, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = riddle?.question ?: "جاري التحميل...",
                        color = ShafraColors.IvoryText,
                        fontSize = 20.sp,
                        lineHeight = 30.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )

                    if (hintRevealed && !riddle?.hint.isNullOrBlank()) {
                        Spacer(Modifier.height(12.dp))
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = ShafraColors.GoldLight.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, ShafraColors.GoldLight.copy(alpha = 0.6f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "💡 ${riddle?.hint}",
                                color = ShafraColors.GoldLight,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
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

                    Spacer(Modifier.height(16.dp))
                    if (!isSolvedFlash) {
                        OutlinedTextField(
                            value = guessInput,
                            onValueChange = { guessInput = it },
                            placeholder = { Text("اكتب إجابتك هنا...", color = ShafraColors.SecondaryText) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = { submitGuess() }),
                            shape = RoundedCornerShape(14.dp),
                            colors = fieldColors,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(10.dp))
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Color.Transparent,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(ShafraColors.GoldGradient)
                                .clickable { submitGuess() }
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                                Icon(Icons.Filled.Send, contentDescription = null, tint = ShafraColors.Background, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("إرسال الإجابة", color = ShafraColors.Background, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                            }
                        }
                    }
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(12.dp),
            color = ShafraColors.SurfaceElevated.copy(alpha = 0.7f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "كل 5 ألغاز صح ورا بعض بترجّعلك قلب ❤️ (الحد الأقصى 3 قلوب) • التلميح بـ 20 نقطة من نقاطك في الجولة.",
                color = ShafraColors.SecondaryText,
                fontSize = 11.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(10.dp)
            )
        }
        Spacer(Modifier.height(80.dp))
    }
}
