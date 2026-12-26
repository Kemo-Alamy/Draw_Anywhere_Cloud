package com.shafra.app.feature.dailyriddle.ui

import com.shafra.app.feature.admin.AppConfig
import com.shafra.app.feature.dailyriddle.domain.DailyProgress
import com.shafra.app.feature.dailyriddle.domain.Riddle
import com.shafra.app.feature.dailyriddle.domain.UserProfile
import com.shafra.app.feature.profile.LeaderboardEntry
import com.shafra.app.feature.rooms.ChallengeRoom

enum class HomeTab {
    DAILY,
    ROOMS,
    PROFILE
}

data class DailyRiddleUiState(
    val isCheckingSession: Boolean = true,
    val isSigningIn: Boolean = false,
    val isSavingProfile: Boolean = false,
    val authError: String? = null,
    val user: UserProfile? = null,
    val selectedTab: HomeTab = HomeTab.DAILY,
    val todayRiddle: Riddle? = null,
    val progress: DailyProgress? = null,
    val yesterdayRiddle: Riddle? = null,
    val usedRiddlesCount: Int = 0,
    val totalRiddlesCount: Int = 4000,
    val inputText: String = "",
    val feedbackMessage: String? = null,
    val isErrorFeedback: Boolean = false,
    val shakeCounter: Int = 0,
    val showCelebration: Boolean = false,
    val showHintDialog: Boolean = false,
    val showStreakDialog: Boolean = false,
    val showSettingsDialog: Boolean = false,
    val soundEnabled: Boolean = true,
    val showAdminDialog: Boolean = false,
    val isAdminBusy: Boolean = false,
    val adminStatusMessage: String? = null,
    val appConfig: AppConfig? = null,
    val showUpdateDialog: Boolean = false,
    val showBroadcastDialog: Boolean = false,
    val countdownText: String = "00:00:00",
    // Profile / Leaderboard
    val leaderboard: List<LeaderboardEntry> = emptyList(),
    // Multiplayer Rooms + Voice
    val publicRooms: List<ChallengeRoom> = emptyList(),
    val activeRoom: ChallengeRoom? = null,
    val activeRoomRiddle: Riddle? = null,
    val roomInput: String = "",
    val roomError: String? = null,
    val isRoomBusy: Boolean = false,
    val isRecordingVoice: Boolean = false,
    val speakerEnabled: Boolean = true,
    val activeSpeakerUid: String? = null,
    val activeSpeakerName: String? = null
)
