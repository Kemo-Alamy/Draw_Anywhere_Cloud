package com.shafra.app.feature.rooms

import kotlinx.coroutines.delay

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.shafra.app.R
import com.shafra.app.core.media.AvatarImageHelper
import com.shafra.app.core.theme.ShafraColors
import com.shafra.app.feature.admin.DEFAULT_UPDATE_URL
import com.shafra.app.feature.dailyriddle.domain.Riddle
import com.shafra.app.feature.dailyriddle.domain.UserProfile
import com.shafra.app.feature.dailyriddle.ui.components.CosmicBackground

private fun diffLabel(difficulty: Int): String = when (difficulty) {
    2 -> "متوسط"
    3 -> "فوق المتوسط"
    4 -> "صعب"
    5 -> "صعب نار 🔥"
    else -> "عشوائي"
}

private fun modeLabel(mode: String): String = when (mode) {
    "survival" -> "❤️ البقاء للأقوى"
    "first_letter" -> "🔤 تحدي الحرف الأول"
    else -> "🎯 غرفة تحدي"
}

private enum class ChallengeHubScreen {
    HUB,
    ROOMS_LOBBY,
    PASS_AND_PLAY,
    SPEED_BLITZ,
    SURVIVAL_SOLO,
    FIRST_LETTER_SOLO
}
@Composable
fun RoomsScreen(
    user: UserProfile,
    publicRooms: List<ChallengeRoom>,
    activeRoom: ChallengeRoom?,
    activeRoomRiddle: Riddle?,
    roomInput: String,
    roomError: String?,
    isBusy: Boolean,
    isRecordingVoice: Boolean,
    speakerEnabled: Boolean,
    activeSpeakerUid: String?,
    activeSpeakerName: String?,
    onCreateRoom: (roomName: String, password: String, difficulty: Int, targetRounds: Int, mode: String) -> Unit,
    onJoinRoom: (code: String, password: String) -> Unit,
    onRoomInputChanged: (String) -> Unit,
    onSubmitRoomGuess: () -> Unit,
    onUnlockRoomHint: () -> Unit,
    onNextRound: () -> Unit,
    onRematchRoom: () -> Unit = {},
    onRevealRoomLetter: () -> Unit = {},
    onExpireFirstLetterRound: () -> Unit = {},
    onDeleteRoom: () -> Unit,
    onLeaveRoom: () -> Unit,
    onToggleMic: () -> Unit,
    onToggleSpeaker: () -> Unit,
    localRiddles: List<Riddle> = emptyList(),
    onPlayCorrect: () -> Unit = {},
    onPlayWrong: () -> Unit = {},
    onPlayHint: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var currentScreen by remember { mutableStateOf(ChallengeHubScreen.HUB) }
    var selectedRoomMode by remember { mutableStateOf("classic") }
    var modeChoiceTarget by remember { mutableStateOf<String?>(null) }

    if (modeChoiceTarget != null) {
        val targetMode = modeChoiceTarget!!
        val targetTitle = if (targetMode == "survival") "❤️ البقاء للأقوى" else "🔤 تحدي الحرف الأول"
        val targetDesc = if (targetMode == "survival") {
            "عايز تلعب فردي أوفلاين (3 قلوب) ولا تفتح/تدخل غرفة جماعية مع صحابك (2–4 لاعبين)؟"
        } else {
            "عايز تلعب فردي أوفلاين ولا تفتح/تدخل غرفة جماعية مع صحابك (2–4 لاعبين)؟"
        }
        AlertDialog(
            onDismissRequest = { modeChoiceTarget = null },
            containerColor = ShafraColors.Surface,
            title = { Text(targetTitle, color = ShafraColors.GoldLight, fontWeight = FontWeight.ExtraBold) },
            text = { Text(targetDesc, color = ShafraColors.IvoryText, fontSize = 14.sp) },
            confirmButton = {
                TextButton(
                    onClick = {
                        modeChoiceTarget = null
                        selectedRoomMode = targetMode
                        currentScreen = ChallengeHubScreen.ROOMS_LOBBY
                    }
                ) {
                    Text("👥 جماعي (2–4 لاعبين)", color = ShafraColors.GoldLight, fontWeight = FontWeight.ExtraBold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        modeChoiceTarget = null
                        currentScreen = if (targetMode == "survival") {
                            ChallengeHubScreen.SURVIVAL_SOLO
                        } else {
                            ChallengeHubScreen.FIRST_LETTER_SOLO
                        }
                    }
                ) {
                    Text("🧍 فردي (أوفلاين)", color = ShafraColors.VioletSoft, fontWeight = FontWeight.ExtraBold)
                }
            }
        )
    }

    CosmicBackground(modifier = modifier) {
        if (activeRoom == null && currentScreen == ChallengeHubScreen.SURVIVAL_SOLO) {
            SurvivalModeSection(
                allRiddles = localRiddles,
                onPlayCorrect = onPlayCorrect,
                onPlayWrong = onPlayWrong,
                onPlayHint = onPlayHint,
                onBack = { currentScreen = ChallengeHubScreen.HUB }
            )
        } else if (activeRoom == null && currentScreen == ChallengeHubScreen.FIRST_LETTER_SOLO) {
            FirstLetterSection(
                allRiddles = localRiddles,
                onPlayCorrect = onPlayCorrect,
                onPlayWrong = onPlayWrong,
                onPlayHint = onPlayHint,
                onBack = { currentScreen = ChallengeHubScreen.HUB }
            )
        } else if (activeRoom == null && currentScreen == ChallengeHubScreen.SPEED_BLITZ) {
            SpeedBlitzSection(
                allRiddles = localRiddles,
                onPlayCorrect = onPlayCorrect,
                onPlayWrong = onPlayWrong,
                onBack = { currentScreen = ChallengeHubScreen.HUB }
            )
        } else if (activeRoom == null && currentScreen == ChallengeHubScreen.PASS_AND_PLAY) {
            PassAndPlaySection(
                allRiddles = localRiddles,
                onPlayCorrect = onPlayCorrect,
                onPlayWrong = onPlayWrong,
                onPlayHint = onPlayHint,
                onSwitchToOnline = { currentScreen = ChallengeHubScreen.HUB }
            )
        } else if (activeRoom == null && currentScreen == ChallengeHubScreen.ROOMS_LOBBY) {
            RoomsLobbyView(
                publicRooms = publicRooms,
                initialMode = selectedRoomMode,
                roomError = roomError,
                isBusy = isBusy,
                onBack = { currentScreen = ChallengeHubScreen.HUB },
                onCreateRoom = onCreateRoom,
                onJoinRoom = onJoinRoom
            )
        } else if (activeRoom == null) {
            ChallengesSectionsHub(
                openRoomsCount = publicRooms.size,
                onOpenRooms = {
                    selectedRoomMode = "classic"
                    currentScreen = ChallengeHubScreen.ROOMS_LOBBY
                },
                onOpenSurvival = { modeChoiceTarget = "survival" },
                onOpenFirstLetter = { modeChoiceTarget = "first_letter" },
                onOpenPassAndPlay = { currentScreen = ChallengeHubScreen.PASS_AND_PLAY },
                onOpenSpeedBlitz = { currentScreen = ChallengeHubScreen.SPEED_BLITZ }
            )
        } else {
            ActiveChallengeRoomView(
                user = user,
                room = activeRoom,
                riddle = activeRoomRiddle,
                inputText = roomInput,
                roomError = roomError,
                isBusy = isBusy,
                isRecordingVoice = isRecordingVoice,
                speakerEnabled = speakerEnabled,
                activeSpeakerUid = activeSpeakerUid,
                activeSpeakerName = activeSpeakerName,
                onInputChanged = onRoomInputChanged,
                onSubmitGuess = onSubmitRoomGuess,
                onUnlockHint = onUnlockRoomHint,
                onNextRound = onNextRound,
                onRematchRoom = onRematchRoom,
                onRevealRoomLetter = onRevealRoomLetter,
                onExpireFirstLetterRound = onExpireFirstLetterRound,
                onDeleteRoom = onDeleteRoom,
                onLeaveRoom = onLeaveRoom,
                onToggleMic = onToggleMic,
                onToggleSpeaker = onToggleSpeaker
            )
        }
    }
}

@Composable
private fun ChallengesSectionsHub(
    openRoomsCount: Int,
    onOpenRooms: () -> Unit,
    onOpenSurvival: () -> Unit,
    onOpenFirstLetter: () -> Unit,
    onOpenPassAndPlay: () -> Unit,
    onOpenSpeedBlitz: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("مركز التحديات", color = ShafraColors.IvoryText, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
            Text("اختار طريقة اللعب — كل قسم مفصول ومنظم بعيد عن شاشة التقدم", color = ShafraColors.SecondaryText, fontSize = 12.sp)
        }

        // Group 1: Online Rooms & Tournaments
        SectionGroupLabel("🌐 أونلاين مع صحابك")
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = ShafraColors.Surface,
            border = BorderStroke(1.6.dp, ShafraColors.GoldLight.copy(alpha = 0.8f)),
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .clickable(onClick = onOpenRooms)
        ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("🎯 غرف التحدي والبطولات", color = ShafraColors.GoldLight, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold)
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = ShafraColors.GoldLight.copy(alpha = 0.18f),
                        border = BorderStroke(1.dp, ShafraColors.GoldLight.copy(alpha = 0.6f))
                    ) {
                        Text(
                            text = "$openRoomsCount متاحة",
                            color = ShafraColors.GoldLight,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
                Text(
                    text = "اعمل غرفة باسم وباسورد أو مفتوحة لأي حد • ابحث بالكود أو الاسم • بطولة 5 أو 10 جولات",
                    color = ShafraColors.IvoryText.copy(alpha = 0.85f),
                    fontSize = 12.sp,
                    lineHeight = 18.sp
                )
            }
        }

        // Group 2: Hybrid Modes (Solo Offline OR Multiplayer 2-4)
        SectionGroupLabel("🔥 تحديات فردي أو جماعي (2–4 لاعبين)")
        ChallengeSectionCard(
            title = "❤️ البقاء للأقوى (Survival)",
            subtitle = "3 قلوب — كل غلطة تنقّص قلب وكل 5 صح يرجّع قلب • تلميح بـ 20 نقطة",
            leftPill = "🧍 فردي أوفلاين",
            rightPill = "👥 جماعي 2–4",
            accent = Color(0xFFF43F5E),
            onClick = onOpenSurvival
        )
        ChallengeSectionCard(
            title = "🔤 تحدي الحرف الأول",
            subtitle = "30ث متوسط وفوق المتوسط • 45ث صعب • 60ث صعب نار • إجابة متغطية بحروف",
            leftPill = "🧍 فردي أوفلاين",
            rightPill = "👥 جماعي 2–4",
            accent = Color(0xFF38BDF8),
            onClick = onOpenFirstLetter
        )

        // Group 3: Pure Offline Modes
        SectionGroupLabel("📴 أوفلاين بدون نت")
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            CompactOfflineCard(
                emoji = "🎮",
                title = "نفس الجهاز",
                subtitle = "2–4 صحاب + بطولات 5 و10 جولات",
                accent = ShafraColors.VioletGlow,
                modifier = Modifier.weight(1f),
                onClick = onOpenPassAndPlay
            )
            CompactOfflineCard(
                emoji = "⚡",
                title = "ضد الوقت",
                subtitle = "60 ثانية عشوائي لكل المستويات",
                accent = Color(0xFF10B981),
                modifier = Modifier.weight(1f),
                onClick = onOpenSpeedBlitz
            )
        }

        Spacer(Modifier.height(84.dp))
    }
}

@Composable
private fun SectionGroupLabel(text: String) {
    Text(
        text = text,
        color = ShafraColors.VioletSoft,
        fontSize = 13.sp,
        fontWeight = FontWeight.ExtraBold,
        modifier = Modifier.padding(top = 4.dp)
    )
}

@Composable
private fun ChallengeSectionCard(
    title: String,
    subtitle: String,
    leftPill: String,
    rightPill: String,
    accent: Color,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = ShafraColors.Surface,
        border = BorderStroke(1.3.dp, accent.copy(alpha = 0.65f)),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, color = ShafraColors.IvoryText, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold)
            Text(subtitle, color = ShafraColors.SecondaryText, fontSize = 12.sp, lineHeight = 18.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(shape = RoundedCornerShape(10.dp), color = ShafraColors.SurfaceElevated, border = BorderStroke(1.dp, ShafraColors.BorderViolet)) {
                    Text(leftPill, color = ShafraColors.VioletSoft, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                }
                Surface(shape = RoundedCornerShape(10.dp), color = accent.copy(alpha = 0.16f), border = BorderStroke(1.dp, accent.copy(alpha = 0.55f))) {
                    Text(rightPill, color = accent, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                }
            }
        }
    }
}

@Composable
private fun CompactOfflineCard(
    emoji: String,
    title: String,
    subtitle: String,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = ShafraColors.Surface,
        border = BorderStroke(1.3.dp, accent.copy(alpha = 0.65f)),
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(emoji, fontSize = 24.sp)
            Text(title, color = ShafraColors.IvoryText, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold)
            Text(subtitle, color = ShafraColors.SecondaryText, fontSize = 11.sp, lineHeight = 16.sp)
        }
    }
}

@Composable
private fun RoomsLobbyView(
    publicRooms: List<ChallengeRoom>,
    initialMode: String,
    roomError: String?,
    isBusy: Boolean,
    onBack: () -> Unit,
    onCreateRoom: (roomName: String, password: String, difficulty: Int, targetRounds: Int, mode: String) -> Unit,
    onJoinRoom: (code: String, password: String) -> Unit
) {
    var roomName by remember { mutableStateOf("") }
    var roomPassword by remember { mutableStateOf("") }
    var selectedDiff by remember { mutableIntStateOf(0) }
    var selectedRounds by remember { mutableIntStateOf(0) }
    var selectedMode by remember(initialMode) { mutableStateOf(initialMode) }
    var searchQuery by remember { mutableStateOf("") }
    var pendingJoinRoom by remember { mutableStateOf<ChallengeRoom?>(null) }
    var passwordAttempt by remember { mutableStateOf("") }

    val filteredRooms = remember(publicRooms, searchQuery, selectedMode) {
        val q = searchQuery.trim().lowercase()
        publicRooms.filter { room ->
            val modeOk = selectedMode == "all" || room.mode == selectedMode
            val queryOk = q.isEmpty() || room.name.lowercase().contains(q) || room.code.lowercase().contains(q)
            modeOk && queryOk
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

    if (pendingJoinRoom != null) {
        val target = pendingJoinRoom!!
        AlertDialog(
            onDismissRequest = {
                pendingJoinRoom = null
                passwordAttempt = ""
            },
            containerColor = ShafraColors.Surface,
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Lock, contentDescription = null, tint = ShafraColors.GoldLight)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "دخول: ${target.name}",
                        color = ShafraColors.IvoryText,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 16.sp
                    )
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "الغرفة دي محمية بكلمة مرور. اكتب كلمة السر اللي بعتهالك صاحب الغرفة:",
                        color = ShafraColors.SecondaryText,
                        fontSize = 13.sp
                    )
                    OutlinedTextField(
                        value = passwordAttempt,
                        onValueChange = { passwordAttempt = it },
                        placeholder = { Text("كلمة المرور", color = ShafraColors.SecondaryText) },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        shape = RoundedCornerShape(12.dp),
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onJoinRoom(target.code, passwordAttempt)
                        pendingJoinRoom = null
                        passwordAttempt = ""
                    }
                ) {
                    Text("دخول الغرفة", color = ShafraColors.GoldLight, fontWeight = FontWeight.ExtraBold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        pendingJoinRoom = null
                        passwordAttempt = ""
                    }
                ) {
                    Text("إلغاء", color = ShafraColors.SecondaryText)
                }
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack, modifier = Modifier.size(34.dp)) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع للأقسام", tint = ShafraColors.GoldLight)
            }
            Spacer(Modifier.width(6.dp))
            Column {
                Text("قسم الغرف — ${modeLabel(selectedMode)}", color = ShafraColors.IvoryText, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
                Text("مفتوحة لأي حد (سيب الباسورد فاضي) أو بباسورد • 2–4 لاعبين", color = ShafraColors.SecondaryText, fontSize = 10.sp)
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf("classic" to "🎯 غرف تحدي", "survival" to "❤️ البقاء للأقوى", "first_letter" to "🔤 الحرف الأول", "all" to "الكل").forEach { (m, label) ->
                val active = selectedMode == m
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (active) ShafraColors.GoldLight else ShafraColors.SurfaceElevated,
                    border = BorderStroke(1.dp, if (active) ShafraColors.GoldLight else ShafraColors.BorderViolet),
                    modifier = Modifier.clickable { selectedMode = m }
                ) {
                    Text(
                        text = label,
                        color = if (active) ShafraColors.Background else ShafraColors.IvoryText,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                    )
                }
            }
        }

        if (!roomError.isNullOrBlank()) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = ShafraColors.Error.copy(alpha = 0.16f),
                border = BorderStroke(1.dp, ShafraColors.Error.copy(alpha = 0.6f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = roomError,
                    color = ShafraColors.Error,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(10.dp)
                )
            }
        }

        // Create Room Card
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = ShafraColors.Surface,
            border = BorderStroke(1.4.dp, ShafraColors.GoldLight.copy(alpha = 0.65f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("أنشئ غرفة جديدة (أنت الأدمن بتاعها)", color = ShafraColors.GoldLight, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold)
                OutlinedTextField(
                    value = roomName,
                    onValueChange = { roomName = it },
                    placeholder = { Text("اسم الغرفة (مثال: تحدي الشلة)", fontSize = 13.sp, color = ShafraColors.SecondaryText) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = roomPassword,
                    onValueChange = { roomPassword = it },
                    placeholder = { Text("كلمة مرور الغرفة (اختياري أو لحمايتها)", fontSize = 13.sp, color = ShafraColors.SecondaryText) },
                    leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null, tint = ShafraColors.VioletSoft) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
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
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0 to "مفتوح", 5 to "بطولة 5 جولات", 10 to "بطولة 10 جولات").forEach { (r, label) ->
                        val active = selectedRounds == r
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (active) ShafraColors.VioletGlow else ShafraColors.SurfaceElevated,
                            border = BorderStroke(1.dp, if (active) ShafraColors.GoldLight else ShafraColors.BorderViolet),
                            modifier = Modifier.weight(1f).clickable { selectedRounds = r }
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
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color.Transparent,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(ShafraColors.GoldGradient)
                        .clickable(enabled = !isBusy) {
                            onCreateRoom(roomName, roomPassword, selectedDiff, selectedRounds, if (selectedMode == "all") "classic" else selectedMode)
                        }
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                        Icon(Icons.Filled.Add, contentDescription = null, tint = ShafraColors.Background)
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (isBusy) "جاري الإنشاء..." else "إنشاء الغرفة الآن",
                            color = ShafraColors.Background,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 15.sp
                        )
                    }
                }
            }
        }

        // Search Rooms by Name / Code
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("ابحث باسم الغرفة أو الكود...", fontSize = 13.sp, color = ShafraColors.SecondaryText) },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = ShafraColors.GoldLight) },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            colors = fieldColors,
            modifier = Modifier.fillMaxWidth()
        )

        Text(
            text = "الغرف المفتوحة (${filteredRooms.size})",
            color = ShafraColors.IvoryText,
            fontSize = 16.sp,
            fontWeight = FontWeight.ExtraBold
        )

        if (filteredRooms.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = ShafraColors.Surface.copy(alpha = 0.7f),
                border = BorderStroke(1.dp, ShafraColors.BorderViolet),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = if (searchQuery.isBlank()) {
                        "مفيش غرف مفتوحة حالياً — أنشئ أول غرفة!"
                    } else {
                        "مفيش غرفة مطابقة لـ \"$searchQuery\""
                    },
                    color = ShafraColors.SecondaryText,
                    textAlign = TextAlign.Center,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(18.dp)
                )
            }
        } else {
            filteredRooms.forEach { room ->
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = ShafraColors.Surface,
                    border = BorderStroke(1.dp, ShafraColors.VioletGlow.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (room.hasPassword) {
                                    Icon(Icons.Filled.Lock, contentDescription = "محمية بكلمة مرور", tint = ShafraColors.GoldLight, modifier = Modifier.size(16.dp))
                                }
                                Text(
                                    text = room.name,
                                    color = ShafraColors.IvoryText,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 15.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = "${modeLabel(room.mode)} • ${if (room.hasPassword) "🔒 بباسورد" else "🌐 مفتوحة"} • ${diffLabel(room.difficulty)} • ${room.players.size}/${ChallengeRoom.MAX_PLAYERS}",
                                color = ShafraColors.VioletSoft,
                                fontSize = 11.sp
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (room.isFull) ShafraColors.SurfaceElevated else ShafraColors.GoldLight,
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(enabled = !room.isFull && !isBusy) {
                                    if (room.hasPassword) {
                                        pendingJoinRoom = room
                                    } else {
                                        onJoinRoom(room.code, "")
                                    }
                                }
                        ) {
                            Text(
                                text = if (room.isFull) "ممتلئ" else "انضمام",
                                color = if (room.isFull) ShafraColors.Error else ShafraColors.Background,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 13.sp,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(92.dp))
    }
}

@Composable
private fun ActiveChallengeRoomView(
    user: UserProfile,
    room: ChallengeRoom,
    riddle: Riddle?,
    inputText: String,
    roomError: String?,
    isBusy: Boolean,
    isRecordingVoice: Boolean,
    speakerEnabled: Boolean,
    activeSpeakerUid: String?,
    activeSpeakerName: String?,
    onInputChanged: (String) -> Unit,
    onSubmitGuess: () -> Unit,
    onUnlockHint: () -> Unit,
    onNextRound: () -> Unit,
    onRematchRoom: () -> Unit,
    onRevealRoomLetter: () -> Unit,
    onExpireFirstLetterRound: () -> Unit,
    onDeleteRoom: () -> Unit,
    onLeaveRoom: () -> Unit,
    onToggleMic: () -> Unit,
    onToggleSpeaker: () -> Unit
) {
    val context = LocalContext.current
    val isMyTurn = room.activePlayer?.uid == user.uid && room.status == "playing"
    val isHost = room.hostUid == user.uid
    val myPoints = room.scores[user.uid] ?: 0
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) onToggleMic() else Toast.makeText(context, "لازم تسمح بالمايك عشان تتكلم في الغرفة", Toast.LENGTH_SHORT).show()
    }

    val handleMicClick = {
        val hasPerm = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if (hasPerm) onToggleMic() else micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            containerColor = ShafraColors.Surface,
            title = { Text("حذف الغرفة للكل؟", color = ShafraColors.Error, fontWeight = FontWeight.ExtraBold) },
            text = { Text("بما إنك أدمن الغرفة \"${room.name}\"، حذفها هيطلع كل اللاعبين منها نهائياً.", color = ShafraColors.IvoryText, fontSize = 14.sp) },
            confirmButton = {
                TextButton(onClick = { showDeleteConfirm = false; onDeleteRoom() }) {
                    Text("حذف نهائي", color = ShafraColors.Error, fontWeight = FontWeight.ExtraBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("إلغاء", color = ShafraColors.SecondaryText)
                }
            }
        )
    }

    val flTotalSec = room.firstLetterDurationSec()
    var flTimeLeft by remember(room.roundNumber, room.roundStartedAt, room.mode) {
        mutableIntStateOf(
            if (room.mode == "first_letter" && room.roundStartedAt > 0L) {
                val elapsed = ((System.currentTimeMillis() - room.roundStartedAt) / 1000L).toInt().coerceAtLeast(0)
                (flTotalSec - elapsed).coerceAtLeast(0)
            } else flTotalSec
        )
    }
    LaunchedEffect(room.status, room.roundNumber, room.roundStartedAt, room.mode) {
        if (room.mode == "first_letter" && room.status == "playing") {
            while (flTimeLeft > 0) {
                delay(1000L)
                flTimeLeft -= 1
            }
            if (flTimeLeft <= 0 && (isMyTurn || isHost)) {
                onExpireFirstLetterRound()
            }
        }
    }

    LaunchedEffect(room.status, room.roundNumber) {
        if (room.status == "solved") {
            val shouldAdvance = (room.winnerUid != null && room.winnerUid == user.uid) ||
                (room.winnerUid == null && isHost)
            if (shouldAdvance) {
                delay(1300L)
                onNextRound()
            }
        }
    }

    val shakeOffset = remember { Animatable(0f) }
    LaunchedEffect(room.updatedAt, room.lastGuessCorrect) {
        if (room.lastGuessCorrect == false) {
            listOf(-18f, 18f, -12f, 12f, -6f, 6f, 0f).forEach { target ->
                shakeOffset.animateTo(target, animationSpec = tween(42))
            }
        }
    }

    val infinite = rememberInfiniteTransition(label = "room_anim")
    val arrowBounce by infinite.animateFloat(
        initialValue = -5f, targetValue = 5f,
        animationSpec = infiniteRepeatable(tween(520, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "turn_arrow_bounce"
    )
    val micPulse by infinite.animateFloat(
        initialValue = 1f, targetValue = 1.15f,
        animationSpec = infiniteRepeatable(tween(500, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "mic_pulse"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Top Room Bar
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = ShafraColors.Surface,
            border = BorderStroke(1.dp, ShafraColors.GoldLight.copy(alpha = 0.5f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = room.name,
                        color = ShafraColors.GoldLight,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 15.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "كود: ${room.code}${if (room.hasPassword) " • 🔒" else ""} • جولة ${room.roundNumber}${if (room.targetRounds > 0) "/${room.targetRounds}" else ""} • ${room.players.size}/4",
                        color = ShafraColors.SecondaryText,
                        fontSize = 11.sp
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = {
                            val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cb.setPrimaryClip(ClipData.newPlainText("Shafra Room", "${room.name} | كود: ${room.code}${if (room.hasPassword) " | باسورد: ${room.password}" else ""}"))
                            Toast.makeText(context, "تم نسخ بيانات الغرفة!", Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = "نسخ", tint = ShafraColors.VioletSoft, modifier = Modifier.size(18.dp))
                    }
                    IconButton(
                        onClick = {
                            val passLine = if (room.hasPassword) "\nكلمة المرور: ${room.password}" else ""
                            val text = "🔥 ادخل معايا غرفة \"${room.name}\" في Shafra!\nالكود: ${room.code}$passLine\nحمّل التطبيق 👇\n$DEFAULT_UPDATE_URL"
                            val intent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, text)
                            }
                            context.startActivity(Intent.createChooser(intent, "مشاركة الغرفة"))
                        },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(Icons.Filled.Share, contentDescription = "مشاركة", tint = ShafraColors.GoldLight, modifier = Modifier.size(18.dp))
                    }
                    if (isHost) {
                        IconButton(onClick = { showDeleteConfirm = true }, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Filled.DeleteForever, contentDescription = "حذف الغرفة", tint = ShafraColors.Error, modifier = Modifier.size(20.dp))
                        }
                    }
                    IconButton(onClick = onLeaveRoom, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = "خروج", tint = ShafraColors.SecondaryText, modifier = Modifier.size(20.dp))
                    }
                }
            }
        }

        // Players Row with Animated Turn Arrow + Avatar + Small Live Mic Icon + Name + Points
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.Bottom
        ) {
            room.players.forEachIndexed { idx, player ->
                val isTurn = room.status == "playing" && idx == room.currentTurnIndex
                val isWinner = room.status == "solved" && room.winnerUid == player.uid
                val isTalking = activeSpeakerUid == player.uid
                val micIsOpen = player.micOn || isTalking || (player.uid == user.uid && isRecordingVoice)
                val avatarBmp = remember(player.avatarBase64) { AvatarImageHelper.base64ToBitmap(player.avatarBase64) }

                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                    if (isTurn) {
                        Icon(Icons.Filled.ArrowDownward, contentDescription = "دوره", tint = ShafraColors.GoldLight, modifier = Modifier.size(22.dp).offset(y = arrowBounce.dp))
                    } else if (isWinner) {
                        Icon(Icons.Filled.EmojiEvents, contentDescription = "الفائز", tint = ShafraColors.GoldLight, modifier = Modifier.size(22.dp))
                    } else {
                        Spacer(Modifier.height(22.dp))
                    }

                    Box(modifier = Modifier.size(62.dp), contentAlignment = Alignment.Center) {
                        Box(
                            modifier = Modifier
                                .size(58.dp)
                                .scale(if (isTurn || isTalking) 1.07f else 0.94f)
                                .clip(CircleShape)
                                .border(
                                    width = if (isTalking || isTurn || isWinner) 3.dp else 1.5.dp,
                                    color = when {
                                        isTalking -> ShafraColors.Success
                                        isWinner -> ShafraColors.GoldLight
                                        isTurn -> ShafraColors.GoldLight
                                        else -> ShafraColors.BorderViolet
                                    },
                                    shape = CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (avatarBmp != null) {
                                Image(bitmap = avatarBmp.asImageBitmap(), contentDescription = player.displayName, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                            } else {
                                Image(painter = painterResource(id = R.drawable.shafra_logo), contentDescription = player.displayName, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                            }
                        }

                        // Small live mic indicator badge right on the player's avatar
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(if (micIsOpen) ShafraColors.Success else ShafraColors.SurfaceElevated)
                                .border(1.5.dp, ShafraColors.Background, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (micIsOpen) Icons.Filled.Mic else Icons.Filled.MicOff,
                                contentDescription = if (micIsOpen) "المايك مفتوح" else "المايك مغلق",
                                tint = if (micIsOpen) ShafraColors.Background else ShafraColors.SecondaryText,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }

                    val playerWins = room.wins[player.uid] ?: 0
                    val isKing = room.topWins > 0 && playerWins == room.topWins
                    val rank = rankForWins(playerWins)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = (if (isKing) "👑 " else "") + player.displayName.ifBlank { "لاعب" },
                        color = if (isTurn || isWinner || isKing) ShafraColors.GoldLight else ShafraColors.IvoryText,
                        fontSize = 11.sp,
                        fontWeight = if (isTurn || isWinner || isKing) FontWeight.ExtraBold else FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${rank.badge} ${rank.title}",
                        color = rank.borderColor,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "🏆 $playerWins • ⭐ ${room.scores[player.uid] ?: 0} ن",
                        color = ShafraColors.GoldLight,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                    if (room.mode == "survival") {
                        val h = (room.hearts[player.uid] ?: 3).coerceIn(0, 3)
                        Text(
                            text = if (h > 0) "❤️".repeat(h) + "🖤".repeat(3 - h) else "💀 خرج",
                            fontSize = 10.sp,
                            color = if (h > 0) ShafraColors.IvoryText else ShafraColors.Error
                        )
                    }
                }
            }
        }

        AnimatedVisibility(visible = !activeSpeakerName.isNullOrBlank()) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = ShafraColors.Success.copy(alpha = 0.18f),
                border = BorderStroke(1.dp, ShafraColors.Success),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.VolumeUp, contentDescription = null, tint = ShafraColors.Success, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("$activeSpeakerName بيتكلم دلوقتي...", color = ShafraColors.Success, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        // Active Riddle Card (Paid hint = 20 points deducted from buyer!)
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer { translationX = shakeOffset.value },
            shape = RoundedCornerShape(24.dp),
            color = ShafraColors.Surface,
            border = BorderStroke(
                1.8.dp,
                when {
                    room.status == "solved" -> ShafraColors.GoldLight
                    room.lastGuessCorrect == false -> ShafraColors.Error
                    else -> ShafraColors.VioletGlow
                }
            )
        ) {
            Column(modifier = Modifier.padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "${modeLabel(room.mode)} • ${diffLabel(room.difficulty)}",
                            color = ShafraColors.GoldLight,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                        if (room.mode == "first_letter" && room.status == "playing") {
                            val tColor = when {
                                flTimeLeft <= 7 -> ShafraColors.Error
                                flTimeLeft <= 15 -> ShafraColors.GoldLight
                                else -> ShafraColors.Success
                            }
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = tColor.copy(alpha = 0.18f),
                                border = BorderStroke(1.dp, tColor)
                            ) {
                                Text("⏱ $flTimeLeft ث", color = tColor, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp))
                            }
                        }
                    }
                    if (room.status == "playing" && !room.hintRevealed && !riddle?.hint.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (myPoints >= ChallengeRoom.HINT_COST_POINTS) ShafraColors.GoldLight.copy(alpha = 0.2f) else ShafraColors.SurfaceElevated,
                            border = BorderStroke(1.dp, if (myPoints >= ChallengeRoom.HINT_COST_POINTS) ShafraColors.GoldLight else ShafraColors.BorderViolet),
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(enabled = !isBusy) { onUnlockHint() }
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            ) {
                                Icon(Icons.Filled.Lightbulb, contentDescription = null, tint = ShafraColors.GoldLight, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = "تلميح (${ChallengeRoom.HINT_COST_POINTS} ن)",
                                    color = if (myPoints >= ChallengeRoom.HINT_COST_POINTS) ShafraColors.GoldLight else ShafraColors.SecondaryText,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))
                Text(
                    text = riddle?.question ?: "جاري تحميل اللغز...",
                    color = ShafraColors.IvoryText,
                    fontSize = 19.sp,
                    lineHeight = 29.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )

                // First Letter Mode: Shared Masked Answer & Reveal Letter Button
                if (room.mode == "first_letter" && riddle != null) {
                    val canonical = riddle.canonicalAnswer
                    val revealable = canonical.mapIndexedNotNull { idx, c -> if (!c.isWhitespace()) idx else null }
                    val hiddenLeft = revealable.filter { it !in room.revealedIndices }
                    val masked = buildString {
                        canonical.forEachIndexed { idx, ch ->
                            when {
                                ch.isWhitespace() -> append("   ")
                                idx in room.revealedIndices -> { append(ch); append(" ") }
                                else -> append("_ ")
                            }
                        }
                    }.trim()
                    Spacer(Modifier.height(12.dp))
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = ShafraColors.SurfaceElevated,
                        border = BorderStroke(1.2.dp, Color(0xFF38BDF8).copy(alpha = 0.65f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = if (room.status == "playing") masked else canonical,
                            color = ShafraColors.GoldLight,
                            fontSize = 20.sp,
                            letterSpacing = 2.sp,
                            fontWeight = FontWeight.ExtraBold,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp)
                        )
                    }
                    if (room.status == "playing" && hiddenLeft.size > 1) {
                        Spacer(Modifier.height(8.dp))
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color(0xFF38BDF8).copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, Color(0xFF38BDF8)),
                            modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable(enabled = !isBusy) { onRevealRoomLetter() }
                        ) {
                            Text(
                                text = "👁 اكشف حرف (-3 من الجائزة)",
                                color = Color(0xFF7DD3FC),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                }

                // Revealed Room Hint
                if (room.hintRevealed && room.hintText.isNotBlank()) {
                    Spacer(Modifier.height(12.dp))
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = ShafraColors.GoldLight.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, ShafraColors.GoldLight.copy(alpha = 0.6f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "💡 تلميح (${room.hintUnlockedBy}): ${room.hintText}",
                            color = ShafraColors.GoldLight,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                if (room.lastGuessBy.isNotBlank() && room.lastGuessText.isNotBlank()) {
                    Spacer(Modifier.height(12.dp))
                    AnimatedVisibility(visible = true, enter = fadeIn() + scaleIn()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (room.lastGuessCorrect == true) ShafraColors.Success.copy(alpha = 0.2f) else ShafraColors.Error.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, if (room.lastGuessCorrect == true) ShafraColors.Success else ShafraColors.Error),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = if (room.lastGuessCorrect == true) {
                                    "🎉 ${room.winnerName ?: room.lastGuessBy} كسب +${ChallengeRoom.POINTS_PER_SOLVE} نقاط! الإجابة: ${riddle?.canonicalAnswer ?: room.lastGuessText}"
                                } else {
                                    "❌ ${room.lastGuessBy} جرّب \"${room.lastGuessText}\" — غلط! الدور على ${room.activePlayer?.displayName ?: "اللاعب التالي"}"
                                },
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

                if (room.status == "finished") {
                    val standings = room.players.sortedWith(
                        compareByDescending<RoomPlayer> { room.wins[it.uid] ?: 0 }
                            .thenByDescending { room.scores[it.uid] ?: 0 }
                    )
                    val champ = standings.firstOrNull()
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("👑 تتويج البطل!", color = ShafraColors.GoldLight, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
                        if (champ != null) {
                            Text(
                                text = "الفائز: ${champ.displayName} (${room.wins[champ.uid] ?: 0} 🏆)",
                                color = ShafraColors.IvoryText,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        standings.forEachIndexed { i, p ->
                            val w = room.wins[p.uid] ?: 0
                            val sc = room.scores[p.uid] ?: 0
                            val rk = rankForWins(w)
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
                                    Text(
                                        text = "${if (i == 0) "👑" else "#${i + 1}"} ${p.displayName} (${rk.title})",
                                        color = ShafraColors.IvoryText,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp
                                    )
                                    Text("🏆 $w • ⭐ $sc ن", color = ShafraColors.GoldLight, fontSize = 12.sp, fontWeight = FontWeight.Bold)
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
                                .clickable(enabled = !isBusy) { onRematchRoom() }
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                                Icon(Icons.Filled.Refresh, contentDescription = null, tint = ShafraColors.Background)
                                Spacer(Modifier.width(6.dp))
                                Text("إعادة الماتش", color = ShafraColors.Background, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                            }
                        }
                    }
                } else if (room.status == "solved") {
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
                } else if (isMyTurn) {
                    OutlinedTextField(
                        value = inputText,
                        onValueChange = onInputChanged,
                        placeholder = { Text("دورك! اكتب إجابتك هنا...", color = ShafraColors.SecondaryText) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { onSubmitGuess() }),
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ShafraColors.GoldLight,
                            unfocusedBorderColor = ShafraColors.BorderViolet,
                            focusedContainerColor = ShafraColors.SurfaceElevated,
                            unfocusedContainerColor = ShafraColors.SurfaceElevated,
                            focusedTextColor = ShafraColors.IvoryText,
                            unfocusedTextColor = ShafraColors.IvoryText,
                            cursorColor = ShafraColors.GoldLight
                        ),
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
                            .clickable(enabled = !isBusy) { onSubmitGuess() }
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                            Icon(Icons.Filled.Send, contentDescription = null, tint = ShafraColors.Background)
                            Spacer(Modifier.width(8.dp))
                            Text("إرسال الإجابة", color = ShafraColors.Background, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
                        }
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = ShafraColors.SurfaceElevated,
                        border = BorderStroke(1.dp, ShafraColors.BorderViolet),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "⏳ استنى دورك... الدور دلوقتي على ${room.activePlayer?.displayName ?: "لاعب آخر"}",
                            color = ShafraColors.VioletSoft,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }

                if (!roomError.isNullOrBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text(text = roomError, color = ShafraColors.Error, fontSize = 12.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                }
            }
        }

        // Voice Chat Bar
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = ShafraColors.Surface,
            border = BorderStroke(1.dp, if (isRecordingVoice) ShafraColors.Error else ShafraColors.BorderViolet),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .weight(1f)
                        .clickable { handleMicClick() }
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .scale(if (isRecordingVoice) micPulse else 1f)
                            .clip(CircleShape)
                            .background(
                                if (isRecordingVoice) {
                                    Brush.radialGradient(listOf(ShafraColors.Error, Color(0xFFB91C1C)))
                                } else {
                                    Brush.radialGradient(listOf(ShafraColors.VioletGlow, Color(0xFF5B21B6)))
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isRecordingVoice) Icons.Filled.Mic else Icons.Filled.MicOff,
                            contentDescription = "المايك",
                            tint = Color.White,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            text = if (isRecordingVoice) "🔴 جاري التسجيل... اضغط للإرسال" else "اضغط لفتح المايك والتكلم",
                            color = if (isRecordingVoice) ShafraColors.Error else ShafraColors.IvoryText,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text("نقاطك الحالية: $myPoints ن • الإجابة الصح +10 • التلميح -20", color = ShafraColors.SecondaryText, fontSize = 11.sp)
                    }
                }
                IconButton(onClick = onToggleSpeaker) {
                    Icon(
                        imageVector = if (speakerEnabled) Icons.Filled.VolumeUp else Icons.Filled.VolumeOff,
                        contentDescription = "السماعة",
                        tint = if (speakerEnabled) ShafraColors.GoldLight else ShafraColors.SecondaryText
                    )
                }
            }
        }

        Spacer(Modifier.height(92.dp))
    }
}
