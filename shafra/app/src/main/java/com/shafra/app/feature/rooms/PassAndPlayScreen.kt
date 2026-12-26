package com.shafra.app.feature.rooms

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.WifiOff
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shafra.app.core.text.ArabicNormalizer
import kotlinx.coroutines.delay
import com.shafra.app.core.theme.ShafraColors
import com.shafra.app.feature.dailyriddle.domain.Riddle

private data class LocalPlayer(
    val id: Int,
    val name: String,
    val emoji: String,
    val color: Color,
    val score: Int = 0,
    val wins: Int = 0
)

private val LOCAL_AVATARS = listOf(
    "🦁" to Color(0xFFF5B82E),
    "🔥" to Color(0xFFF43F5E),
    "👑" to Color(0xFF9B4DFF),
    "🚀" to Color(0xFF22D3EE)
)

private fun localDiffLabel(difficulty: Int): String = when (difficulty) {
    2 -> "متوسط"
    3 -> "فوق المتوسط"
    4 -> "صعب"
    5 -> "صعب نار 🔥"
    else -> "عشوائي"
}

@Composable
fun PassAndPlaySection(
    allRiddles: List<Riddle>,
    onPlayCorrect: () -> Unit,
    onPlayWrong: () -> Unit,
    onPlayHint: () -> Unit,
    onSwitchToOnline: () -> Unit,
    modifier: Modifier = Modifier
) {
    var inGame by remember { mutableStateOf(false) }
    var selectedDiff by remember { mutableIntStateOf(0) }
    var roundLimit by remember { mutableIntStateOf(0) }
    var isFinished by remember { mutableStateOf(false) }
    val setupNames = remember { mutableStateListOf("لاعب 1", "لاعب 2") }
    var activePlayers by remember { mutableStateOf<List<LocalPlayer>>(emptyList()) }
    val usedIndices = remember { mutableStateListOf<Int>() }
    var currentRiddle by remember { mutableStateOf<Riddle?>(null) }
    var currentTurn by remember { mutableIntStateOf(0) }
    var roundNumber by remember { mutableIntStateOf(1) }
    var isSolved by remember { mutableStateOf(false) }
    var winnerName by remember { mutableStateOf("") }
    var lastGuessMsg by remember { mutableStateOf<String?>(null) }
    var lastGuessCorrect by remember { mutableStateOf<Boolean?>(null) }
    var hintRevealed by remember { mutableStateOf(false) }
    var hintOwner by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var guessInput by remember { mutableStateOf("") }
    var shakeTick by remember { mutableIntStateOf(0) }

    fun pickNextRiddle(diff: Int): Riddle? {
        if (allRiddles.isEmpty()) return null
        val chosenDiff = if (diff in 2..5) diff else listOf(2, 3, 4, 5).random()
        val pool = allRiddles.filter { it.difficulty == chosenDiff }.ifEmpty { allRiddles }
        val unused = pool.filter { it.index !in usedIndices }
        val picked = if (unused.isNotEmpty()) unused.random() else pool.random()
        usedIndices.add(picked.index)
        return picked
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

    if (!inGame) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .statusBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Mode Switcher Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.WifiOff, contentDescription = null, tint = ShafraColors.GoldLight, modifier = Modifier.size(26.dp))
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text("لعب على نفس الجهاز", color = ShafraColors.IvoryText, fontSize = 19.sp, fontWeight = FontWeight.ExtraBold)
                        Text("أوفلاين 100% • من 2 إلى 4 لاعبين بدون نت", color = ShafraColors.SecondaryText, fontSize = 11.sp)
                    }
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = ShafraColors.SurfaceElevated,
                    border = BorderStroke(1.dp, ShafraColors.VioletGlow.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSwitchToOnline() }
                ) {
                    Text(
                        text = "غرف أونلاين",
                        color = ShafraColors.VioletSoft,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                    )
                }
            }

            // Players Setup Card
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = ShafraColors.Surface,
                border = BorderStroke(1.4.dp, ShafraColors.GoldLight.copy(alpha = 0.65f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("أسماء اللاعبين (${setupNames.size}/4)", color = ShafraColors.GoldLight, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                        if (setupNames.size < 4) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = ShafraColors.VioletGlow.copy(alpha = 0.25f),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { setupNames.add("لاعب ${setupNames.size + 1}") }
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                ) {
                                    Icon(Icons.Filled.Add, contentDescription = null, tint = ShafraColors.IvoryText, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("إضافة لاعب", color = ShafraColors.IvoryText, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    setupNames.forEachIndexed { idx, nameValue ->
                        val (emoji, accent) = LOCAL_AVATARS[idx % LOCAL_AVATARS.size]
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(accent.copy(alpha = 0.22f))
                                    .border(1.5.dp, accent, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(emoji, fontSize = 20.sp)
                            }
                            OutlinedTextField(
                                value = nameValue,
                                onValueChange = { setupNames[idx] = it },
                                placeholder = { Text("اسم اللاعب ${idx + 1}", fontSize = 13.sp, color = ShafraColors.SecondaryText) },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                colors = fieldColors,
                                modifier = Modifier.weight(1f)
                            )
                            if (setupNames.size > 2) {
                                IconButton(onClick = { setupNames.removeAt(idx) }, modifier = Modifier.size(34.dp)) {
                                    Icon(Icons.Filled.Close, contentDescription = "حذف", tint = ShafraColors.Error, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(4.dp))
                    Text("مستوى الصعوبة:", color = ShafraColors.IvoryText, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(0 to "عشوائي", 2 to "متوسط", 3 to "فوق المتوسط", 4 to "صعب", 5 to "صعب نار 🔥").forEach { (diff, label) ->
                            val active = selectedDiff == diff
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (active) ShafraColors.GoldLight else ShafraColors.SurfaceElevated,
                                border = BorderStroke(1.dp, if (active) ShafraColors.GoldLight else ShafraColors.BorderViolet),
                                modifier = Modifier.clickable { selectedDiff = diff }
                            ) {
                                Text(
                                    text = label,
                                    color = if (active) ShafraColors.Background else ShafraColors.IvoryText,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(4.dp))
                    Text("نوع الجلسة:", color = ShafraColors.IvoryText, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(0 to "مفتوح", 5 to "بطولة 5 جولات", 10 to "بطولة 10 جولات").forEach { (r, label) ->
                            val active = roundLimit == r
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (active) ShafraColors.VioletGlow else ShafraColors.SurfaceElevated,
                                border = BorderStroke(1.dp, if (active) ShafraColors.GoldLight else ShafraColors.BorderViolet),
                                modifier = Modifier.weight(1f).clickable { roundLimit = r }
                            ) {
                                Text(
                                    text = label,
                                    color = if (active) ShafraColors.IvoryText else ShafraColors.SecondaryText,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 7.dp)
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(6.dp))
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color.Transparent,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(ShafraColors.GoldGradient)
                            .clickable {
                                val cleanedPlayers = setupNames.mapIndexed { i, raw ->
                                    val (emoji, accent) = LOCAL_AVATARS[i % LOCAL_AVATARS.size]
                                    LocalPlayer(
                                        id = i,
                                        name = raw.trim().ifBlank { "لاعب ${i + 1}" },
                                        emoji = emoji,
                                        color = accent,
                                        score = 0
                                    )
                                }
                                activePlayers = cleanedPlayers
                                usedIndices.clear()
                                currentRiddle = pickNextRiddle(selectedDiff)
                                currentTurn = 0
                                roundNumber = 1
                                isSolved = false
                                isFinished = false
                                winnerName = ""
                                lastGuessMsg = null
                                lastGuessCorrect = null
                                hintRevealed = false
                                hintOwner = ""
                                errorMsg = null
                                guessInput = ""
                                inGame = true
                            }
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = ShafraColors.Background)
                            Spacer(Modifier.width(6.dp))
                            Text("ابدأ التحدي على نفس الجهاز!", color = ShafraColors.Background, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                        }
                    }
                }
            }

            Spacer(Modifier.height(92.dp))
        }
    } else {
        val activePlayer = activePlayers.getOrNull(currentTurn.coerceIn(0, (activePlayers.size - 1).coerceAtLeast(0)))
        val riddle = currentRiddle

        LaunchedEffect(isSolved, roundNumber) {
            if (isSolved && !isFinished) {
                delay(1300L)
                if (roundLimit > 0 && roundNumber >= roundLimit) {
                    isFinished = true
                } else {
                    currentRiddle = pickNextRiddle(selectedDiff)
                    roundNumber += 1
                    isSolved = false
                    winnerName = ""
                    lastGuessMsg = null
                    lastGuessCorrect = null
                    hintRevealed = false
                    hintOwner = ""
                    errorMsg = null
                    guessInput = ""
                    if (activePlayers.isNotEmpty()) {
                        currentTurn = (currentTurn + 1) % activePlayers.size
                    }
                }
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

        val infinite = rememberInfiniteTransition(label = "pp_anim")
        val arrowBounce by infinite.animateFloat(
            initialValue = -5f, targetValue = 5f,
            animationSpec = infiniteRepeatable(tween(520, easing = FastOutSlowInEasing), RepeatMode.Reverse),
            label = "pp_arrow"
        )

        val submitGuess = {
            val cleaned = guessInput.trim()
            if (cleaned.isEmpty()) {
                errorMsg = "اكتب إجابتك الأول!"
            } else if (riddle != null && activePlayer != null && !isSolved) {
                errorMsg = null
                val ok = ArabicNormalizer.isMatch(cleaned, riddle.acceptedAnswers)
                if (ok) {
                    onPlayCorrect()
                    activePlayers = activePlayers.map { p ->
                        if (p.id == activePlayer.id) p.copy(score = p.score + 10, wins = p.wins + 1) else p
                    }
                    isSolved = true
                    winnerName = activePlayer.name
                    lastGuessCorrect = true
                    lastGuessMsg = "🎉 ${activePlayer.name} كسب +10 نقاط! الإجابة: ${riddle.canonicalAnswer}"
                    guessInput = ""
                } else {
                    onPlayWrong()
                    val nextTurn = (currentTurn + 1) % activePlayers.size
                    val nextName = activePlayers[nextTurn].name
                    lastGuessCorrect = false
                    lastGuessMsg = "❌ ${activePlayer.name} جرّب \"$cleaned\" — مرّر التليفون لـ $nextName!"
                    currentTurn = nextTurn
                    guessInput = ""
                    shakeTick += 1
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
            // Top bar
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = ShafraColors.Surface,
                border = BorderStroke(1.dp, ShafraColors.GoldLight.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { inGame = false }, modifier = Modifier.size(34.dp)) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع", tint = ShafraColors.GoldLight)
                        }
                        Text(
                            text = "نفس الجهاز (أوفلاين) • جولة $roundNumber${if (roundLimit > 0) "/$roundLimit" else ""}",
                            color = ShafraColors.IvoryText,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 14.sp
                        )
                    }
                    Text(
                        text = localDiffLabel(riddle?.difficulty ?: selectedDiff),
                        color = ShafraColors.VioletSoft,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(end = 8.dp)
                    )
                }
            }

            // Players Row with Animated Turn Arrow + Emoji Avatar + Name + Live Score
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.Bottom
            ) {
                val maxWins = activePlayers.maxOfOrNull { it.wins } ?: 0
                activePlayers.forEachIndexed { idx, p ->
                    val isTurn = !isSolved && idx == currentTurn
                    val isWin = isSolved && p.name == winnerName
                    val isKing = maxWins > 0 && p.wins == maxWins
                    val rk = rankForWins(p.wins)
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                        if (isTurn) {
                            Icon(Icons.Filled.ArrowDownward, contentDescription = null, tint = ShafraColors.GoldLight, modifier = Modifier.size(22.dp).offset(y = arrowBounce.dp))
                        } else if (isWin) {
                            Icon(Icons.Filled.EmojiEvents, contentDescription = null, tint = ShafraColors.GoldLight, modifier = Modifier.size(22.dp))
                        } else {
                            Spacer(Modifier.height(22.dp))
                        }

                        Box(
                            modifier = Modifier
                                .size(58.dp)
                                .scale(if (isTurn || isWin) 1.08f else 0.92f)
                                .clip(CircleShape)
                                .background(p.color.copy(alpha = 0.25f))
                                .border(if (isTurn || isWin) 3.dp else 2.dp, if (isTurn || isWin) ShafraColors.GoldLight else rk.borderColor, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(p.emoji, fontSize = 26.sp)
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = (if (isKing) "👑 " else "") + p.name,
                            color = if (isTurn || isWin || isKing) ShafraColors.GoldLight else ShafraColors.IvoryText,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${rk.badge} ${rk.title}",
                            color = rk.borderColor,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "🏆 ${p.wins} • ⭐ ${p.score} ن",
                            color = ShafraColors.GoldLight,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }

            // Riddle Card
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer { translationX = shakeOffset.value },
                shape = RoundedCornerShape(24.dp),
                color = ShafraColors.Surface,
                border = BorderStroke(
                    1.8.dp,
                    when {
                        isSolved -> ShafraColors.GoldLight
                        lastGuessCorrect == false -> ShafraColors.Error
                        else -> ShafraColors.VioletGlow
                    }
                )
            ) {
                Column(modifier = Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (isSolved) "انتهت الجولة!" else "دور: ${activePlayer?.name.orEmpty()} ${activePlayer?.emoji.orEmpty()}",
                            color = ShafraColors.GoldLight,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        if (!isSolved && !hintRevealed && activePlayer != null && !riddle?.hint.isNullOrBlank()) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (activePlayer.score >= 20) ShafraColors.GoldLight.copy(alpha = 0.2f) else ShafraColors.SurfaceElevated,
                                border = BorderStroke(1.dp, if (activePlayer.score >= 20) ShafraColors.GoldLight else ShafraColors.BorderViolet),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        if (activePlayer.score >= 20) {
                                            onPlayHint()
                                            activePlayers = activePlayers.map { pl ->
                                                if (pl.id == activePlayer.id) pl.copy(score = pl.score - 20) else pl
                                            }
                                            hintRevealed = true
                                            hintOwner = activePlayer.name
                                            errorMsg = null
                                        } else {
                                            errorMsg = "${activePlayer.name} محتاج 20 نقطة عشان يفتح التلميح (معاه ${activePlayer.score} ن)."
                                        }
                                    }
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)) {
                                    Icon(Icons.Filled.Lightbulb, contentDescription = null, tint = ShafraColors.GoldLight, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("تلميح (20 ن)", color = if (activePlayer.score >= 20) ShafraColors.GoldLight else ShafraColors.SecondaryText, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = riddle?.question.orEmpty(),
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
                                text = "💡 تلميح ($hintOwner): ${riddle?.hint}",
                                color = ShafraColors.GoldLight,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }

                    if (!lastGuessMsg.isNullOrBlank()) {
                        Spacer(Modifier.height(12.dp))
                        AnimatedVisibility(visible = true, enter = fadeIn() + scaleIn()) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (lastGuessCorrect == true) ShafraColors.Success.copy(alpha = 0.2f) else ShafraColors.Error.copy(alpha = 0.16f),
                                border = BorderStroke(1.dp, if (lastGuessCorrect == true) ShafraColors.Success else ShafraColors.Error),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = lastGuessMsg.orEmpty(),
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

                    if (isFinished) {
                        val standings = activePlayers.sortedWith(
                            compareByDescending<LocalPlayer> { it.wins }.thenByDescending { it.score }
                        )
                        val champ = standings.firstOrNull()
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("👑 تتويج البطل!", color = ShafraColors.GoldLight, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
                            if (champ != null) {
                                Text("الفائز: ${champ.emoji} ${champ.name} (${champ.wins} 🏆)", color = ShafraColors.IvoryText, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                            }
                            standings.forEachIndexed { i, p ->
                                val rk = rankForWins(p.wins)
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (i == 0) ShafraColors.GoldLight.copy(alpha = 0.2f) else ShafraColors.SurfaceElevated,
                                    border = BorderStroke(1.dp, if (i == 0) ShafraColors.GoldLight else ShafraColors.BorderViolet),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("${if (i == 0) "👑" else "#${i + 1}"} ${p.emoji} ${p.name} (${rk.title})", color = ShafraColors.IvoryText, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                        Text("🏆 ${p.wins} • ⭐ ${p.score} ن", color = ShafraColors.GoldLight, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                            Spacer(Modifier.height(4.dp))
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = Color.Transparent,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(ShafraColors.GoldGradient)
                                    .clickable {
                                        activePlayers = activePlayers.map { it.copy(score = 0, wins = 0) }
                                        usedIndices.clear()
                                        currentRiddle = pickNextRiddle(selectedDiff)
                                        currentTurn = 0
                                        roundNumber = 1
                                        isSolved = false
                                        isFinished = false
                                        winnerName = ""
                                        lastGuessMsg = null
                                        lastGuessCorrect = null
                                        hintRevealed = false
                                        hintOwner = ""
                                        errorMsg = null
                                        guessInput = ""
                                    }
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                                    Icon(Icons.Filled.Refresh, contentDescription = null, tint = ShafraColors.Background)
                                    Spacer(Modifier.width(6.dp))
                                    Text("إعادة الماتش بنفس الأسماء", color = ShafraColors.Background, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
                                }
                            }
                            Text(
                                text = "تعديل اللاعبين",
                                color = ShafraColors.SecondaryText,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.clickable { inGame = false; isFinished = false }.padding(6.dp)
                            )
                        }
                    } else if (isSolved) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = ShafraColors.GoldLight.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, ShafraColors.GoldLight.copy(alpha = 0.5f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                                Text("جاري الانتقال للغز الجديد...", color = ShafraColors.GoldLight, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
                            }
                        }
                    } else {
                        OutlinedTextField(
                            value = guessInput,
                            onValueChange = { guessInput = it; errorMsg = null },
                            placeholder = { Text("اكتب إجابة ${activePlayer?.name.orEmpty()}...", color = ShafraColors.SecondaryText) },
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
                                .height(50.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(ShafraColors.GoldGradient)
                                .clickable { submitGuess() }
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                                Icon(Icons.Filled.Send, contentDescription = null, tint = ShafraColors.Background)
                                Spacer(Modifier.width(8.dp))
                                Text("إرسال الإجابة", color = ShafraColors.Background, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
                            }
                        }
                    }

                    if (!errorMsg.isNullOrBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Text(errorMsg.orEmpty(), color = ShafraColors.Error, fontSize = 12.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                    }
                }
            }

            Spacer(Modifier.height(92.dp))
        }
    }
}
