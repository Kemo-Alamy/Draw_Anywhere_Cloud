package com.shafra.app.feature.dailyriddle.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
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
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.fadeOut
import com.shafra.app.R
import com.shafra.app.core.media.AvatarImageHelper
import com.shafra.app.core.theme.ShafraColors
import com.shafra.app.feature.admin.isAdminUser
import com.shafra.app.feature.dailyriddle.domain.AttemptStatus
import com.shafra.app.feature.dailyriddle.ui.components.AttemptDots
import com.shafra.app.feature.dailyriddle.ui.components.CosmicBackground
import com.shafra.app.feature.dailyriddle.ui.components.CountdownBanner
import com.shafra.app.feature.dailyriddle.ui.components.GoldenCelebrationOverlay
import com.shafra.app.feature.dailyriddle.ui.components.YesterdayRevealCard
import com.shafra.app.feature.share.ShareCardBuilder

@Composable
fun DailyRiddleScreen(
    state: DailyRiddleUiState,
    isTablet: Boolean,
    onInputChanged: (String) -> Unit,
    onSubmitAnswer: () -> Unit,
    onUpdateAvatar: (String) -> Unit,
    onUpdateName: (String) -> Unit,
    onFlameClick: () -> Unit,
    onDismissStreakDialog: () -> Unit,
    onOpenSettings: () -> Unit,
    onDismissSettings: () -> Unit,
    onRevealHint: () -> Unit = {},
    onDismissHint: () -> Unit = {},
    onOpenAdmin: () -> Unit = {},
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val riddle = state.todayRiddle ?: return
    val progress = state.progress ?: return

    val avatarBitmap = remember(state.user?.avatarBase64) {
        AvatarImageHelper.base64ToBitmap(state.user?.avatarBase64)
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val encoded = AvatarImageHelper.uriToCompressedBase64(context, uri)
            if (encoded != null) {
                onUpdateAvatar(encoded)
            }
        }
    }

    val shakeOffset = remember { Animatable(0f) }
    LaunchedEffect(state.shakeCounter) {
        if (state.shakeCounter > 0) {
            listOf(-18f, 18f, -12f, 12f, -6f, 6f, 0f).forEach { target ->
                shakeOffset.animateTo(target, animationSpec = tween(42))
            }
        }
    }

    val infinite = rememberInfiniteTransition(label = "card_halo")
    val borderGlow by infinite.animateFloat(
        initialValue = 0.4f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(
            animation = tween(2600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "border_glow"
    )

    val difficultyLabel = when (riddle.difficulty) {
        2 -> "متوسط"
        3 -> "فوق المتوسط"
        4 -> "صعب"
        5 -> "صعب نار 🔥"
        else -> "تحدي"
    }

    if (false && state.showSettingsDialog) {
        var editedName by remember(state.user?.displayName) {
            mutableStateOf(state.user?.displayName.orEmpty())
        }
        AlertDialog(
            onDismissRequest = onDismissSettings,
            containerColor = ShafraColors.Surface,
            title = {
                Text(
                    text = "الإعدادات",
                    color = ShafraColors.IvoryText,
                    fontWeight = FontWeight.ExtraBold
                )
            },
            text = {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (avatarBitmap != null) {
                            Image(
                                bitmap = avatarBitmap.asImageBitmap(),
                                contentDescription = "صورتك",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(84.dp)
                                    .clip(CircleShape)
                                    .border(2.dp, ShafraColors.GoldLight, CircleShape)
                            )
                        } else {
                            Image(
                                painter = painterResource(id = R.drawable.shafra_logo),
                                contentDescription = "شفرة",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(84.dp)
                                    .clip(CircleShape)
                                    .border(2.dp, ShafraColors.VioletGlow, CircleShape)
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Surface(
                            shape = CircleShape,
                            color = ShafraColors.GoldLight,
                            modifier = Modifier
                                .size(42.dp)
                                .clickable {
                                    photoPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.CameraAlt,
                                    contentDescription = "تغيير الصورة",
                                    tint = ShafraColors.Background,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(18.dp))

                    OutlinedTextField(
                        value = editedName,
                        onValueChange = { editedName = it },
                        label = { Text("تغيير الاسم", color = ShafraColors.SecondaryText) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ShafraColors.VioletGlow,
                            unfocusedBorderColor = ShafraColors.BorderViolet,
                            focusedContainerColor = ShafraColors.SurfaceElevated,
                            unfocusedContainerColor = ShafraColors.SurfaceElevated,
                            focusedTextColor = ShafraColors.IvoryText,
                            unfocusedTextColor = ShafraColors.IvoryText,
                            cursorColor = ShafraColors.GoldLight
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (editedName.trim().length >= 2) {
                            onUpdateName(editedName.trim())
                        }
                        onDismissSettings()
                    }
                ) {
                    Text(
                        text = "حفظ",
                        color = ShafraColors.GoldLight,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissSettings) {
                    Text(text = "إلغاء", color = ShafraColors.SecondaryText)
                }
            }
        )
    }

    if (state.showStreakDialog) {
        AlertDialog(
            onDismissRequest = onDismissStreakDialog,
            containerColor = ShafraColors.Surface,
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.LocalFireDepartment,
                        contentDescription = null,
                        tint = ShafraColors.GoldLight
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (progress.currentStreak > 0) "مولّعة نار! 🔥" else "ولّع سلسلتك النهارده!",
                        color = ShafraColors.GoldLight,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            },
            text = {
                val message = if (progress.currentStreak > 0) {
                    "أنت مولّعها نار بقالك ${progress.currentStreak} يوم ورا بعض!\nأفضل سلسلة ليك: ${progress.bestStreak} يوم\nإجمالي الألغاز اللي حليتها: ${progress.totalSolved}"
                } else {
                    "علامة النار دي معناها السلسلة اليومية بتاعتك مولّعة نار لما تحل كل يوم ورا بعض!\nحل لغز النهارده عشان تبدأ أول يوم.\nأفضل سلسلة ليك: ${progress.bestStreak} يوم"
                }
                Text(
                    text = message,
                    color = ShafraColors.IvoryText,
                    fontSize = 15.sp,
                    lineHeight = 24.sp
                )
            },
            confirmButton = {
                TextButton(onClick = onDismissStreakDialog) {
                    Text(
                        text = "تمام، يلا نحل!",
                        color = ShafraColors.GoldLight,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        )
    }

    if (state.showHintDialog && riddle.hint.isNotBlank()) {
        AlertDialog(
            onDismissRequest = onDismissHint,
            containerColor = ShafraColors.Surface,
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.Lightbulb,
                        contentDescription = null,
                        tint = ShafraColors.GoldLight,
                        modifier = Modifier.size(28.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "💡 تلميح الفرصة الأخيرة!",
                        color = ShafraColors.GoldLight,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            },
            text = {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = ShafraColors.SurfaceElevated,
                    border = BorderStroke(1.2.dp, ShafraColors.GoldLight.copy(alpha = 0.65f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = riddle.hint,
                        color = ShafraColors.IvoryText,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        lineHeight = 28.sp,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = onDismissHint) {
                    Text(
                        text = "فهمت! يلا أجاوب",
                        color = ShafraColors.GoldLight,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
        )
    }

    CosmicBackground(modifier = modifier) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .imePadding()
                    .verticalScroll(rememberScrollState())
                    .padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 96.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.clickable { onOpenSettings() }
                    ) {
                        if (avatarBitmap != null) {
                            Image(
                                bitmap = avatarBitmap.asImageBitmap(),
                                contentDescription = "الإعدادات",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(CircleShape)
                                    .border(1.5.dp, ShafraColors.GoldLight, CircleShape)
                            )
                        } else {
                            Image(
                                painter = painterResource(id = R.drawable.shafra_logo),
                                contentDescription = "الإعدادات",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(CircleShape)
                                    .border(1.5.dp, ShafraColors.VioletGlow, CircleShape)
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "Shafra",
                                color = ShafraColors.IvoryText,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = state.user?.displayName ?: "لاعب شفرة",
                                color = ShafraColors.SecondaryText,
                                fontSize = 13.sp
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (isAdminUser(state.user?.email)) {
                            IconButton(onClick = onOpenAdmin) {
                                Icon(
                                    imageVector = Icons.Filled.AdminPanelSettings,
                                    contentDescription = "لوحة الأدمن",
                                    tint = ShafraColors.GoldLight
                                )
                            }
                        }
                        IconButton(onClick = onSignOut) {
                            Icon(
                                imageVector = Icons.Filled.Logout,
                                contentDescription = "تسجيل الخروج",
                                tint = ShafraColors.SecondaryText
                            )
                        }
                    }
                }

                Spacer(Modifier.height(16.dp))

                val riddleCardContent: @Composable () -> Unit = {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .graphicsLayer { translationX = shakeOffset.value },
                        shape = RoundedCornerShape(24.dp),
                        color = ShafraColors.Surface,
                        border = BorderStroke(
                            width = 1.5.dp,
                            color = if (progress.status == AttemptStatus.SOLVED) {
                                ShafraColors.GoldLight
                            } else {
                                ShafraColors.VioletGlow.copy(alpha = borderGlow)
                            }
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(22.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            val canShowHintBulb = progress.status == AttemptStatus.IN_PROGRESS &&
                                progress.guesses.size == 2 &&
                                !progress.hintUsed &&
                                riddle.hint.isNotBlank()
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "لغز اليوم • $difficultyLabel",
                                    color = ShafraColors.GoldLight,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                AnimatedVisibility(
                                    visible = canShowHintBulb,
                                    enter = fadeIn() + scaleIn(),
                                    exit = fadeOut() + scaleOut()
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = ShafraColors.GoldLight.copy(alpha = 0.2f),
                                        border = BorderStroke(1.5.dp, ShafraColors.GoldLight),
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clickable { onRevealHint() }
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Filled.Lightbulb,
                                                contentDescription = "تلميح",
                                                tint = ShafraColors.GoldLight,
                                                modifier = Modifier.size(22.dp)
                                            )
                                        }
                                    }
                                }
                            }
                            Spacer(Modifier.height(18.dp))
                            Text(
                                text = riddle.question,
                                style = MaterialTheme.typography.headlineMedium,
                                textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(20.dp))
                            AttemptDots(
                                usedAttempts = progress.guesses.size,
                                status = progress.status
                            )
                            Spacer(Modifier.height(22.dp))

                            if (progress.status == AttemptStatus.IN_PROGRESS) {
                                OutlinedTextField(
                                    value = state.inputText,
                                    onValueChange = onInputChanged,
                                    placeholder = {
                                        Text(
                                            text = "اكتب إجابتك هنا...",
                                            color = ShafraColors.SecondaryText
                                        )
                                    },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                    keyboardActions = KeyboardActions(onDone = { onSubmitAnswer() }),
                                    shape = RoundedCornerShape(16.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = ShafraColors.VioletGlow,
                                        unfocusedBorderColor = ShafraColors.BorderViolet,
                                        focusedContainerColor = ShafraColors.SurfaceElevated,
                                        unfocusedContainerColor = ShafraColors.SurfaceElevated,
                                        focusedTextColor = ShafraColors.IvoryText,
                                        unfocusedTextColor = ShafraColors.IvoryText,
                                        cursorColor = ShafraColors.GoldLight
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Spacer(Modifier.height(14.dp))
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = Color.Transparent,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(54.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(ShafraColors.GoldGradient)
                                        .clickable { onSubmitAnswer() }
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Send,
                                            contentDescription = null,
                                            tint = ShafraColors.Background,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = "إرسال الإجابة",
                                            color = ShafraColors.Background,
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 17.sp
                                        )
                                    }
                                }
                            } else {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = if (progress.status == AttemptStatus.SOLVED) {
                                        ShafraColors.Success.copy(alpha = 0.14f)
                                    } else {
                                        ShafraColors.Error.copy(alpha = 0.14f)
                                    },
                                    border = BorderStroke(
                                        1.dp,
                                        if (progress.status == AttemptStatus.SOLVED) ShafraColors.Success else ShafraColors.Error
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = if (progress.status == AttemptStatus.SOLVED) {
                                            "تم الحل بنجاح! الإجابة: ${riddle.canonicalAnswer}"
                                        } else {
                                            "اتقفلت محاولات النهارده.. الإجابة هتظهرلك بكرة مع اللغز الجديد."
                                        },
                                        color = ShafraColors.IvoryText,
                                        fontWeight = FontWeight.Bold,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.padding(14.dp)
                                    )
                                }
                                Spacer(Modifier.height(14.dp))
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = Color.Transparent,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(52.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(ShafraColors.GoldGradient)
                                        .clickable { ShareCardBuilder.shareChallenge(context, riddle, progress) }
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Share,
                                            contentDescription = null,
                                            tint = ShafraColors.Background
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = "تحدّى صحابك (صورة + سؤال + رابط)",
                                            color = ShafraColors.Background,
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 14.sp
                                        )
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = ShafraColors.SurfaceElevated,
                                    border = BorderStroke(1.dp, ShafraColors.VioletGlow.copy(alpha = 0.7f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(44.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable { ShareCardBuilder.share(context, progress, riddle) }
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = "شارك نتيجتك بدون حرق (صورة)",
                                            color = ShafraColors.VioletSoft,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp
                                        )
                                    }
                                }
                            }

                            AnimatedVisibility(
                                visible = state.feedbackMessage != null,
                                enter = fadeIn() + slideInVertically { it / 2 }
                            ) {
                                Text(
                                    text = state.feedbackMessage.orEmpty(),
                                    color = if (state.isErrorFeedback) ShafraColors.Error else ShafraColors.GoldLight,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(top = 14.dp)
                                )
                            }
                        }
                    }
                }

                val sidePanelContent: @Composable () -> Unit = {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        CountdownBanner(
                            countdownText = state.countdownText,
                            currentStreak = progress.currentStreak,
                            riddleIndex = riddle.index,
                            onFlameClick = onFlameClick
                        )
                        state.yesterdayRiddle?.let { YesterdayRevealCard(riddle = it) }
                    }
                }

                if (isTablet) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(20.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Box(modifier = Modifier.weight(1.35f)) { riddleCardContent() }
                        Box(modifier = Modifier.weight(0.85f)) { sidePanelContent() }
                    }
                } else {
                    sidePanelContent()
                    Spacer(Modifier.height(16.dp))
                    riddleCardContent()
                }
            }

            GoldenCelebrationOverlay(trigger = state.showCelebration)
        }
    }
}
