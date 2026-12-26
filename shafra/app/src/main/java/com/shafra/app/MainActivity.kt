package com.shafra.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.TextButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import com.shafra.app.core.media.AvatarImageHelper
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.shafra.app.core.theme.ShafraColors
import com.shafra.app.core.theme.ShafraTheme
import com.shafra.app.feature.admin.AdminSettingsDialog
import com.shafra.app.feature.admin.AppUpdateDialog
import com.shafra.app.feature.admin.BroadcastMessageDialog
import com.shafra.app.feature.admin.isAdminUser
import com.shafra.app.feature.auth.ProfileSetupScreen
import com.shafra.app.feature.auth.SignInScreen
import com.shafra.app.feature.dailyriddle.ui.DailyRiddleScreen
import com.shafra.app.feature.dailyriddle.ui.DailyRiddleViewModel
import com.shafra.app.feature.dailyriddle.ui.DifficultyWheelScreen
import com.shafra.app.feature.dailyriddle.ui.HomeTab
import com.shafra.app.feature.profile.ProfileScreen
import com.shafra.app.feature.rooms.RoomsScreen

private enum class AppRoute { SIGN_IN, PROFILE_SETUP, WHEEL, GAME }

class MainActivity : ComponentActivity() {

    @OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            ShafraTheme {
                val windowSize = calculateWindowSizeClass(this)
                val isTablet = windowSize.widthSizeClass != WindowWidthSizeClass.Compact
                val vm: DailyRiddleViewModel = viewModel()
                val state by vm.uiState.collectAsState()

                val route = when {
                    state.user == null -> AppRoute.SIGN_IN
                    state.user?.profileLocked != true -> AppRoute.PROFILE_SETUP
                    state.progress?.selectedDifficulty == null && state.selectedTab == HomeTab.DAILY -> AppRoute.WHEEL
                    else -> AppRoute.GAME
                }

                AnimatedContent(
                    targetState = route,
                    transitionSpec = {
                        (fadeIn(tween(420)) + slideInHorizontally(tween(420)) { it / 6 })
                            .togetherWith(fadeOut(tween(280)) + slideOutHorizontally(tween(280)) { -it / 6 })
                    },
                    label = "shafra_route"
                ) { current ->
                    when (current) {
                        AppRoute.SIGN_IN -> SignInScreen(
                            isLoading = state.isSigningIn || state.isCheckingSession,
                            errorMessage = state.authError,
                            onGoogleSignInClick = { vm.startGoogleSignIn(this@MainActivity) }
                        )
                        AppRoute.PROFILE_SETUP -> ProfileSetupScreen(
                            suggestedName = state.user?.displayName.orEmpty(),
                            isSaving = state.isSavingProfile,
                            onSaveProfile = { name, avatar -> vm.saveOneTimeProfile(name, avatar) }
                        )
                        AppRoute.WHEEL -> DifficultyWheelScreen(
                            onDifficultyLocked = { tier -> vm.lockWheelDifficulty(tier) },
                            usedCount = state.usedRiddlesCount,
                            totalCount = state.totalRiddlesCount,
                            onTickSound = { vm.soundPlayer.playWheelTick() }
                        )
                        AppRoute.GAME -> Box(modifier = Modifier.fillMaxSize()) {
                            val currentUser = state.user
                            val currentProgress = state.progress
                            when (state.selectedTab) {
                                HomeTab.DAILY -> DailyRiddleScreen(
                                    state = state,
                                    isTablet = isTablet,
                                    onInputChanged = vm::onInputChanged,
                                    onSubmitAnswer = vm::submitAnswer,
                                    onUpdateAvatar = vm::updateAvatarOnly,
                                    onUpdateName = vm::updateDisplayName,
                                    onFlameClick = { vm.setStreakDialogVisible(true) },
                                    onDismissStreakDialog = { vm.setStreakDialogVisible(false) },
                                    onOpenSettings = { vm.setSettingsDialogVisible(true) },
                                    onDismissSettings = { vm.setSettingsDialogVisible(false) },
                                    onRevealHint = vm::revealHintOnce,
                                    onDismissHint = vm::dismissHintDialog,
                                    onOpenAdmin = vm::openAdminDialog,
                                    onSignOut = vm::signOut
                                )
                                HomeTab.ROOMS -> if (currentUser != null) {
                                    RoomsScreen(
                                        user = currentUser,
                                        publicRooms = state.publicRooms,
                                        activeRoom = state.activeRoom,
                                        activeRoomRiddle = state.activeRoomRiddle,
                                        roomInput = state.roomInput,
                                        roomError = state.roomError,
                                        isBusy = state.isRoomBusy,
                                        isRecordingVoice = state.isRecordingVoice,
                                        speakerEnabled = state.speakerEnabled,
                                        activeSpeakerUid = state.activeSpeakerUid,
                                        activeSpeakerName = state.activeSpeakerName,
                                        onCreateRoom = vm::createRoom,
                                        onJoinRoom = vm::joinRoom,
                                        onRoomInputChanged = vm::onRoomInputChanged,
                                        onSubmitRoomGuess = vm::submitRoomGuess,
                                        onUnlockRoomHint = vm::unlockRoomHint,
                                        onNextRound = vm::startNextRoomRound,
                                        onRematchRoom = vm::rematchActiveRoom,
                                        onRevealRoomLetter = vm::revealRoomLetter,
                                        onExpireFirstLetterRound = vm::expireFirstLetterRound,
                                        onDeleteRoom = vm::deleteActiveRoom,
                                        onLeaveRoom = vm::leaveRoom,
                                        onToggleMic = vm::toggleRoomMic,
                                        onToggleSpeaker = vm::toggleRoomSpeaker,
                                        localRiddles = remember { vm.getLocalRiddles() },
                                        onPlayCorrect = { vm.soundPlayer.playCorrect() },
                                        onPlayWrong = { vm.soundPlayer.playWrong() },
                                        onPlayHint = { vm.soundPlayer.playHint() }
                                    )
                                }
                                HomeTab.PROFILE -> if (currentUser != null && currentProgress != null) {
                                    ProfileScreen(
                                        user = currentUser,
                                        progress = currentProgress,
                                        usedCount = state.usedRiddlesCount,
                                        totalCount = state.totalRiddlesCount,
                                        soundEnabled = state.soundEnabled,
                                        leaderboard = state.leaderboard,
                                        onToggleSound = vm::toggleSound,
                                        onOpenSettings = { vm.setSettingsDialogVisible(true) },
                                        onOpenAdmin = vm::openAdminDialog,
                                        onSignOut = vm::signOut
                                    )
                                }
                            }

                            ShafraBottomBar(
                                selectedTab = state.selectedTab,
                                onSelectTab = vm::selectTab,
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .navigationBarsPadding()
                                    .padding(horizontal = 18.dp, vertical = 10.dp)
                            )
                        }
                    }
                }

                // Global Settings Dialog (works from Profile gear icon AND Daily Riddle!)
                if (state.showSettingsDialog && state.user != null) {
                    val ctx = LocalContext.current
                    val avatarBmp = remember(state.user?.avatarBase64) {
                        AvatarImageHelper.base64ToBitmap(state.user?.avatarBase64)
                    }
                    var editedName by remember(state.user?.displayName) {
                        mutableStateOf(state.user?.displayName.orEmpty())
                    }
                    val photoPicker = rememberLauncherForActivityResult(
                        contract = ActivityResultContracts.PickVisualMedia()
                    ) { uri ->
                        if (uri != null) {
                            val encoded = AvatarImageHelper.uriToCompressedBase64(ctx, uri)
                            if (encoded != null) vm.updateAvatarOnly(encoded)
                        }
                    }
                    AlertDialog(
                        onDismissRequest = { vm.setSettingsDialogVisible(false) },
                        containerColor = ShafraColors.Surface,
                        title = {
                            Text(
                                text = "إعدادات الحساب",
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
                                    if (avatarBmp != null) {
                                        Image(
                                            bitmap = avatarBmp.asImageBitmap(),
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
                                            .size(44.dp)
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
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = "اضغط على أيقونة الكاميرا لتغيير الصورة",
                                    color = ShafraColors.SecondaryText,
                                    fontSize = 11.sp
                                )
                                Spacer(Modifier.height(14.dp))
                                OutlinedTextField(
                                    value = editedName,
                                    onValueChange = { editedName = it },
                                    label = { Text("تغيير الاسم", color = ShafraColors.SecondaryText) },
                                    singleLine = true,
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
                            }
                        },
                        confirmButton = {
                            TextButton(
                                onClick = {
                                    if (editedName.trim().length >= 2) {
                                        vm.updateDisplayName(editedName.trim())
                                    }
                                    vm.setSettingsDialogVisible(false)
                                }
                            ) {
                                Text("حفظ", color = ShafraColors.GoldLight, fontWeight = FontWeight.ExtraBold)
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { vm.setSettingsDialogVisible(false) }) {
                                Text("إلغاء", color = ShafraColors.SecondaryText)
                            }
                        }
                    )
                }

                // Update prompt dialog
                val appConfig = state.appConfig
                if (state.showUpdateDialog && appConfig != null) {
                    AppUpdateDialog(
                        config = appConfig,
                        currentVersionName = BuildConfig.VERSION_NAME,
                        onDismiss = vm::dismissUpdateDialog
                    )
                }

                // Broadcast message dialog
                if (state.showBroadcastDialog && appConfig != null && appConfig.broadcastMessage.isNotBlank()) {
                    BroadcastMessageDialog(
                        title = appConfig.broadcastTitle.ifBlank { "رسالة من المطور" },
                        message = appConfig.broadcastMessage,
                        onDismiss = vm::dismissBroadcastDialog
                    )
                }

                // Admin control panel (strictly kareemammar2025@gmail.com)
                if (state.showAdminDialog && isAdminUser(state.user?.email)) {
                    AdminSettingsDialog(
                        currentConfig = appConfig,
                        currentAppVersionCode = BuildConfig.VERSION_CODE,
                        currentAppVersionName = BuildConfig.VERSION_NAME,
                        isBusy = state.isAdminBusy,
                        statusMessage = state.adminStatusMessage,
                        onSaveUpdate = vm::saveAdminUpdateConfig,
                        onClearUpdate = vm::clearAdminUpdateConfig,
                        onSendBroadcast = vm::sendAdminBroadcast,
                        onClearBroadcast = vm::clearAdminBroadcast,
                        onDismiss = vm::dismissAdminDialog
                    )
                }
            }
        }
    }
}

@Composable
private fun ShafraBottomBar(
    selectedTab: HomeTab,
    onSelectTab: (HomeTab) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = ShafraColors.Surface.copy(alpha = 0.95f),
        border = BorderStroke(1.2.dp, ShafraColors.BorderViolet),
        shadowElevation = 10.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            BottomNavItem(
                icon = Icons.Filled.AutoAwesome,
                label = "لغز اليوم",
                selected = selectedTab == HomeTab.DAILY,
                onClick = { onSelectTab(HomeTab.DAILY) },
                modifier = Modifier.weight(1f)
            )
            BottomNavItem(
                icon = Icons.Filled.Groups,
                label = "التحديات",
                selected = selectedTab == HomeTab.ROOMS,
                onClick = { onSelectTab(HomeTab.ROOMS) },
                modifier = Modifier.weight(1f)
            )
            BottomNavItem(
                icon = Icons.Filled.Person,
                label = "حسابي",
                selected = selectedTab == HomeTab.PROFILE,
                onClick = { onSelectTab(HomeTab.PROFILE) },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun BottomNavItem(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tint = if (selected) ShafraColors.GoldLight else ShafraColors.SecondaryText
    Column(
        modifier = modifier
            .clickable { onClick() }
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(if (selected) 24.dp else 21.dp)
        )
        Text(
            text = label,
            color = tint,
            fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium
        )
    }
}
