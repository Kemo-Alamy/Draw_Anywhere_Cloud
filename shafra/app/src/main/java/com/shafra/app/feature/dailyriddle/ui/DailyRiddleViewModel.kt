package com.shafra.app.feature.dailyriddle.ui

import com.shafra.app.core.security.SecurityGuard

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.shafra.app.BuildConfig
import com.shafra.app.core.audio.ShafraSoundPlayer
import com.shafra.app.feature.admin.AppConfig
import com.shafra.app.feature.admin.AppConfigRepository
import com.shafra.app.feature.admin.DEFAULT_UPDATE_URL
import com.shafra.app.feature.admin.isAdminUser
import com.shafra.app.feature.auth.AuthRepository
import com.shafra.app.feature.auth.GoogleSignInResult
import com.shafra.app.feature.dailyriddle.data.RiddleRepository
import com.shafra.app.feature.dailyriddle.domain.AttemptStatus
import com.shafra.app.feature.dailyriddle.domain.DailyCycle
import com.shafra.app.feature.dailyriddle.domain.DailyProgress
import com.shafra.app.feature.dailyriddle.domain.GuessOutcome
import com.shafra.app.feature.dailyriddle.domain.RiddleAttemptEngine
import com.shafra.app.feature.dailyriddle.domain.UserProfile
import com.shafra.app.feature.notifications.NotificationScheduler
import com.shafra.app.feature.profile.LeaderboardRepository
import com.shafra.app.feature.rooms.RoomRepository
import com.shafra.app.feature.rooms.RoomVoiceHelper
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDateTime

class DailyRiddleViewModel(application: Application) : AndroidViewModel(application) {

    private val authRepository = AuthRepository(application)
    private val riddleRepository = RiddleRepository(application)
    private val appConfigRepository = AppConfigRepository(application)
    private val leaderboardRepository = LeaderboardRepository(application)
    private val roomRepository = RoomRepository(application)
    private val voiceHelper = RoomVoiceHelper(application)
    val soundPlayer = ShafraSoundPlayer(application)
    private val notificationScheduler = NotificationScheduler(application)

    private var progressSyncJob: Job? = null
    private var publicRoomsJob: Job? = null
    private var activeRoomJob: Job? = null
    private var voiceListenJob: Job? = null
    private val playedVoiceIds = mutableSetOf<String>()

    private val _uiState = MutableStateFlow(DailyRiddleUiState())
    val uiState: StateFlow<DailyRiddleUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            launch {
                soundPlayer.isSoundEnabledFlow().collect { enabled ->
                    _uiState.update { it.copy(soundEnabled = enabled) }
                }
            }
            val savedUser = authRepository.currentUser()
            if (savedUser != null) {
                loadGameData(savedUser)
            } else if (!SecurityGuard.isNetworkAvailable(application)) {
                continueOfflineGuest()
            } else {
                _uiState.update { it.copy(isCheckingSession = false) }
            }
            startConfigListener()
            startCountdownLoop()
        }
    }

    fun selectTab(tab: HomeTab) {
        _uiState.update { it.copy(selectedTab = tab, roomError = null) }
        if (tab == HomeTab.PROFILE) {
            refreshLeaderboard()
        } else if (tab == HomeTab.ROOMS) {
            startPublicRoomsListener()
        }
    }

    fun toggleSound(enabled: Boolean) {
        viewModelScope.launch {
            soundPlayer.setSoundEnabled(enabled)
        }
    }

    fun refreshLeaderboard() {
        viewModelScope.launch {
            val entries = leaderboardRepository.fetchTopPlayers()
            _uiState.update { it.copy(leaderboard = entries) }
        }
    }

    fun startGoogleSignIn(activityContext: Context) {
        viewModelScope.launch {
            if (!SecurityGuard.isNetworkAvailable(activityContext)) {
                continueOfflineGuest()
                return@launch
            }
            _uiState.update { it.copy(isSigningIn = true, authError = null) }
            when (val res = authRepository.signInWithGoogle(activityContext)) {
                is GoogleSignInResult.Success -> {
                    loadGameData(res.profile)
                    checkAppConfig()
                }
                is GoogleSignInResult.Cancelled -> _uiState.update { it.copy(isSigningIn = false) }
                is GoogleSignInResult.Error -> {
                    if (!SecurityGuard.isNetworkAvailable(activityContext)) {
                        continueOfflineGuest()
                    } else {
                        _uiState.update { it.copy(isSigningIn = false, authError = res.message) }
                    }
                }
            }
        }
    }

    fun continueOfflineGuest() {
        viewModelScope.launch {
            val guest = UserProfile(
                uid = "local_guest",
                displayName = "لاعب شفرة",
                email = "offline@shafra.local",
                profileLocked = false,
                avatarBase64 = null
            )
            authRepository.saveSignedInUser(guest)
            loadGameData(guest)
        }
    }

    fun getLocalRiddles(): List<com.shafra.app.feature.dailyriddle.domain.Riddle> = riddleRepository.loadRiddles()

    fun saveOneTimeProfile(name: String, avatarBase64: String?) {
        val currentUser = _uiState.value.user ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isSavingProfile = true) }
            val updated = authRepository.completeOneTimeProfileSetup(currentUser, name, avatarBase64)
            _uiState.update { it.copy(user = updated, isSavingProfile = false) }
        }
    }

    fun lockWheelDifficulty(difficulty: Int) {
        val current = _uiState.value.progress ?: return
        viewModelScope.launch {
            val (chosenRiddle, progressAndUsed) = riddleRepository.getOrPickTodayRiddle(
                current = current,
                requestedDifficulty = difficulty
            )
            val (updatedProgress, updatedUsed) = progressAndUsed
            soundPlayer.playWheelWin()
            _uiState.update {
                it.copy(
                    todayRiddle = chosenRiddle,
                    progress = updatedProgress,
                    usedRiddlesCount = updatedUsed.size,
                    showCelebration = updatedProgress.status == AttemptStatus.SOLVED
                )
            }
            notificationScheduler.syncForToday(
                isSolvedOrLocked = updatedProgress.status != AttemptStatus.IN_PROGRESS
            )
        }
    }

    fun revealHintOnce() {
        val state = _uiState.value
        val progress = state.progress ?: return
        val riddle = state.todayRiddle ?: return
        if (progress.status != AttemptStatus.IN_PROGRESS) return
        if (progress.guesses.size != RiddleAttemptEngine.MAX_ATTEMPTS - 1) return
        if (progress.hintUsed || riddle.hint.isBlank()) return

        soundPlayer.playHint()
        val updated = progress.copy(hintUsed = true)
        _uiState.update { it.copy(progress = updated, showHintDialog = true) }
        persistProgressAndReminders(updated)
    }

    fun dismissHintDialog() {
        _uiState.update { it.copy(showHintDialog = false) }
    }

    fun updateAvatarOnly(avatarBase64: String) {
        val currentUser = _uiState.value.user ?: return
        viewModelScope.launch {
            val updated = authRepository.updateAvatar(currentUser, avatarBase64)
            _uiState.update { it.copy(user = updated) }
        }
    }

    fun updateDisplayName(newName: String) {
        val currentUser = _uiState.value.user ?: return
        if (newName.trim().length < 2) return
        viewModelScope.launch {
            val updated = authRepository.updateDisplayName(currentUser, newName)
            _uiState.update { it.copy(user = updated) }
        }
    }

    fun setStreakDialogVisible(visible: Boolean) {
        _uiState.update { it.copy(showStreakDialog = visible) }
    }

    fun setSettingsDialogVisible(visible: Boolean) {
        _uiState.update { it.copy(showSettingsDialog = visible) }
    }

    // ---- Admin Actions ----
    fun openAdminDialog() {
        if (!isAdminUser(_uiState.value.user?.email)) return
        _uiState.update { it.copy(showAdminDialog = true, adminStatusMessage = null) }
        viewModelScope.launch {
            val latest = appConfigRepository.fetchGlobalConfig()
            if (latest != null) _uiState.update { it.copy(appConfig = latest) }
        }
    }

    fun dismissAdminDialog() {
        _uiState.update { it.copy(showAdminDialog = false, adminStatusMessage = null) }
    }

    fun saveAdminUpdateConfig(versionCode: Int, versionName: String, url: String, message: String, force: Boolean) {
        if (!isAdminUser(_uiState.value.user?.email)) return
        viewModelScope.launch {
            _uiState.update { it.copy(isAdminBusy = true, adminStatusMessage = null) }
            val result = appConfigRepository.saveUpdateConfig(
                versionCode, versionName, url.ifBlank { DEFAULT_UPDATE_URL }, message, force
            )
            result.fold(
                onSuccess = {
                    val refreshed = appConfigRepository.fetchGlobalConfig() ?: AppConfig(
                        latestVersionCode = versionCode, latestVersionName = versionName,
                        updateUrl = url.ifBlank { DEFAULT_UPDATE_URL }, updateMessage = message, forceUpdate = force
                    )
                    _uiState.update {
                        it.copy(isAdminBusy = false, appConfig = refreshed, adminStatusMessage = "تم حفظ التحديث v$versionName (كود $versionCode) بنجاح!")
                    }
                },
                onFailure = { err ->
                    _uiState.update { it.copy(isAdminBusy = false, adminStatusMessage = "فشل حفظ التحديث: ${err.localizedMessage ?: "خطأ غير متوقع"}") }
                }
            )
        }
    }

    fun clearAdminUpdateConfig() {
        if (!isAdminUser(_uiState.value.user?.email)) return
        viewModelScope.launch {
            _uiState.update { it.copy(isAdminBusy = true, adminStatusMessage = null) }
            appConfigRepository.clearUpdateConfig().fold(
                onSuccess = {
                    val cur = _uiState.value.appConfig ?: AppConfig()
                    _uiState.update {
                        it.copy(
                            isAdminBusy = false,
                            appConfig = cur.copy(latestVersionCode = 0, latestVersionName = "", updateMessage = "", forceUpdate = false),
                            adminStatusMessage = "تم حذف التحديث المنشور بنجاح."
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update { it.copy(isAdminBusy = false, adminStatusMessage = "فشل حذف التحديث: ${err.localizedMessage ?: "خطأ"}") }
                }
            )
        }
    }

    fun sendAdminBroadcast(title: String, message: String) {
        if (!isAdminUser(_uiState.value.user?.email)) return
        if (message.isBlank()) {
            _uiState.update { it.copy(adminStatusMessage = "اكتب نص الرسالة الجماعية الأول.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isAdminBusy = true, adminStatusMessage = null) }
            appConfigRepository.sendBroadcast(title, message).fold(
                onSuccess = { id ->
                    val cur = _uiState.value.appConfig ?: AppConfig()
                    _uiState.update {
                        it.copy(
                            isAdminBusy = false,
                            appConfig = cur.copy(broadcastId = id, broadcastTitle = title.ifBlank { "رسالة من المطور" }, broadcastMessage = message.trim()),
                            adminStatusMessage = "تم إرسال الرسالة الجماعية لكل المستخدمين!"
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update { it.copy(isAdminBusy = false, adminStatusMessage = "فشل الإرسال: ${err.localizedMessage ?: "خطأ"}") }
                }
            )
        }
    }

    fun clearAdminBroadcast() {
        if (!isAdminUser(_uiState.value.user?.email)) return
        viewModelScope.launch {
            _uiState.update { it.copy(isAdminBusy = true, adminStatusMessage = null) }
            appConfigRepository.clearBroadcast().fold(
                onSuccess = {
                    val cur = _uiState.value.appConfig ?: AppConfig()
                    _uiState.update {
                        it.copy(
                            isAdminBusy = false,
                            appConfig = cur.copy(broadcastId = "", broadcastTitle = "", broadcastMessage = ""),
                            adminStatusMessage = "تم مسح الرسالة الجماعية الحالية."
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update { it.copy(isAdminBusy = false, adminStatusMessage = "فشل المسح: ${err.localizedMessage ?: "خطأ"}") }
                }
            )
        }
    }

    fun dismissUpdateDialog() {
        if (_uiState.value.appConfig?.forceUpdate != true) {
            _uiState.update { it.copy(showUpdateDialog = false) }
        }
    }

    fun dismissBroadcastDialog() {
        val id = _uiState.value.appConfig?.broadcastId.orEmpty()
        _uiState.update { it.copy(showBroadcastDialog = false) }
        if (id.isNotBlank()) viewModelScope.launch { appConfigRepository.markBroadcastSeen(id) }
    }

    // ---- Daily Riddle Actions ----
    fun onInputChanged(value: String) {
        _uiState.update { it.copy(inputText = value, feedbackMessage = null) }
    }

    fun submitAnswer() {
        val state = _uiState.value
        val riddle = state.todayRiddle ?: return
        val progress = state.progress ?: return

        val result = RiddleAttemptEngine.submitGuess(progress, riddle, state.inputText)

        when (result.outcome) {
            GuessOutcome.IGNORED_EMPTY -> {
                _uiState.update { it.copy(feedbackMessage = "اكتب إجابتك الأول قبل الإرسال.", isErrorFeedback = false) }
            }
            GuessOutcome.IGNORED_LOCKED -> Unit
            GuessOutcome.WRONG_TRY_AGAIN -> {
                soundPlayer.playWrong()
                val left = RiddleAttemptEngine.MAX_ATTEMPTS - result.progress.guesses.size
                val hintReady = if (left == 1) " • 💡 أيقونة التلميح ظهرت جنبك!" else ""
                _uiState.update {
                    it.copy(
                        progress = result.progress,
                        inputText = "",
                        feedbackMessage = "إجابة غير صحيحة.. باقيلك $left ${if (left == 1) "محاولة" else "محاولات"}!$hintReady",
                        isErrorFeedback = true,
                        shakeCounter = it.shakeCounter + 1
                    )
                }
                persistProgressAndReminders(result.progress)
            }
            GuessOutcome.SOLVED -> {
                soundPlayer.playCorrect()
                val shieldBonus = if (result.progress.streakFreezes > progress.streakFreezes) "\n🛡️ كسبت درع تجميد سلسلة جديد!" else ""
                _uiState.update {
                    it.copy(
                        progress = result.progress,
                        inputText = "",
                        feedbackMessage = "عبقري! فكّيت شفرة اليوم ومولّعها نار 🔥$shieldBonus",
                        isErrorFeedback = false,
                        showCelebration = true
                    )
                }
                persistProgressAndReminders(result.progress)
            }
            GuessOutcome.FAILED_OUT_OF_ATTEMPTS -> {
                soundPlayer.playWrong()
                _uiState.update {
                    it.copy(
                        progress = result.progress,
                        inputText = "",
                        feedbackMessage = "خلصت محاولاتك الـ 3 النهارده.. استنى شفرة جديدة الساعة 4 الفجر!",
                        isErrorFeedback = true,
                        shakeCounter = it.shakeCounter + 1
                    )
                }
                persistProgressAndReminders(result.progress)
            }
        }
    }

    // ---- Multiplayer Rooms & Voice Chat ----
    private fun startPublicRoomsListener() {
        if (publicRoomsJob?.isActive == true) return
        publicRoomsJob = viewModelScope.launch {
            roomRepository.observePublicRooms().collect { rooms ->
                _uiState.update { it.copy(publicRooms = rooms) }
            }
        }
    }

    fun createRoom(roomName: String, password: String, difficulty: Int, targetRounds: Int = 0, mode: String = "classic") {
        val user = _uiState.value.user ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isRoomBusy = true, roomError = null) }
            val chosenDiff = if (difficulty in 2..5) difficulty else listOf(2, 3, 4, 5).random()
            val riddle = riddleRepository.pickRiddleForDifficulty(chosenDiff, emptySet())
            roomRepository.createRoom(user, roomName, password, chosenDiff, riddle, targetRounds, mode).fold(
                onSuccess = { room ->
                    enterActiveRoom(room.code)
                    _uiState.update { it.copy(isRoomBusy = false, activeRoom = room, activeRoomRiddle = riddle) }
                },
                onFailure = { err ->
                    _uiState.update { it.copy(isRoomBusy = false, roomError = err.localizedMessage ?: "فشل إنشاء الغرفة") }
                }
            )
        }
    }

    fun joinRoom(code: String, password: String) {
        val user = _uiState.value.user ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isRoomBusy = true, roomError = null) }
            roomRepository.joinRoom(code, password, user).fold(
                onSuccess = { room ->
                    val riddle = riddleRepository.findRiddleByIndex(room.riddleIndex)
                    enterActiveRoom(room.code)
                    _uiState.update { it.copy(isRoomBusy = false, activeRoom = room, activeRoomRiddle = riddle) }
                },
                onFailure = { err ->
                    _uiState.update { it.copy(isRoomBusy = false, roomError = err.localizedMessage ?: "تعذّر الدخول للغرفة") }
                }
            )
        }
    }

    private fun enterActiveRoom(code: String) {
        val joinedAt = System.currentTimeMillis() - 1_500L
        playedVoiceIds.clear()

        activeRoomJob?.cancel()
        activeRoomJob = viewModelScope.launch {
            roomRepository.observeRoom(code).collect { room ->
                if (room == null) {
                    _uiState.update { it.copy(activeRoom = null, activeRoomRiddle = null, roomError = "تم إغلاق الغرفة.") }
                    return@collect
                }
                val riddle = riddleRepository.findRiddleByIndex(room.riddleIndex)
                val prev = _uiState.value.activeRoom
                if (prev != null && prev.updatedAt != room.updatedAt) {
                    when (room.lastGuessCorrect) {
                        true -> soundPlayer.playCorrect()
                        false -> soundPlayer.playWrong()
                        null -> Unit
                    }
                }
                _uiState.update { it.copy(activeRoom = room, activeRoomRiddle = riddle) }
            }
        }

        voiceListenJob?.cancel()
        voiceListenJob = viewModelScope.launch {
            voiceHelper.observeIncomingVoiceClips(code, joinedAt).collect { clip ->
                if (clip.id in playedVoiceIds) return@collect
                playedVoiceIds.add(clip.id)
                val myUid = _uiState.value.user?.uid
                if (clip.senderUid == myUid) return@collect
                if (!_uiState.value.speakerEnabled) return@collect

                _uiState.update { it.copy(activeSpeakerUid = clip.senderUid, activeSpeakerName = clip.senderName) }
                voiceHelper.playVoiceClip(clip.audioBase64) {
                    _uiState.update { st ->
                        if (st.activeSpeakerUid == clip.senderUid) {
                            st.copy(activeSpeakerUid = null, activeSpeakerName = null)
                        } else {
                            st
                        }
                    }
                }
            }
        }
    }

    fun onRoomInputChanged(value: String) {
        _uiState.update { it.copy(roomInput = value, roomError = null) }
    }

    fun submitRoomGuess() {
        val state = _uiState.value
        val user = state.user ?: return
        val room = state.activeRoom ?: return
        val riddle = state.activeRoomRiddle ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isRoomBusy = true, roomError = null) }
            roomRepository.submitTurnGuess(room, user, state.roomInput, riddle).fold(
                onSuccess = {
                    _uiState.update { it.copy(isRoomBusy = false, roomInput = "") }
                },
                onFailure = { err ->
                    _uiState.update { it.copy(isRoomBusy = false, roomError = err.localizedMessage) }
                }
            )
        }
    }

    fun unlockRoomHint() {
        val state = _uiState.value
        val user = state.user ?: return
        val room = state.activeRoom ?: return
        val riddle = state.activeRoomRiddle ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isRoomBusy = true, roomError = null) }
            roomRepository.unlockRoomHint(room, user, riddle).fold(
                onSuccess = {
                    soundPlayer.playHint()
                    _uiState.update { it.copy(isRoomBusy = false) }
                },
                onFailure = { err ->
                    _uiState.update { it.copy(isRoomBusy = false, roomError = err.localizedMessage) }
                }
            )
        }
    }

    fun deleteActiveRoom() {
        val room = _uiState.value.activeRoom ?: return
        if (_uiState.value.isRecordingVoice) voiceHelper.cancelRecording()
        activeRoomJob?.cancel()
        voiceListenJob?.cancel()
        _uiState.update {
            it.copy(
                activeRoom = null, activeRoomRiddle = null, roomInput = "",
                roomError = "تم حذف الغرفة بنجاح.", isRecordingVoice = false,
                activeSpeakerUid = null, activeSpeakerName = null
            )
        }
        viewModelScope.launch { roomRepository.deleteRoom(room.code) }
    }

    fun startNextRoomRound() {
        val room = _uiState.value.activeRoom ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isRoomBusy = true, roomError = null) }
            val nextRiddle = riddleRepository.pickRiddleForDifficulty(room.difficulty, emptySet())
            roomRepository.startNextRound(room, nextRiddle).fold(
                onSuccess = { _uiState.update { it.copy(isRoomBusy = false, roomInput = "") } },
                onFailure = { err -> _uiState.update { it.copy(isRoomBusy = false, roomError = err.localizedMessage) } }
            )
        }
    }

    fun revealRoomLetter() {
        val state = _uiState.value
        val room = state.activeRoom ?: return
        val riddle = state.activeRoomRiddle ?: return
        viewModelScope.launch {
            roomRepository.revealRoomLetter(room, riddle).onSuccess {
                soundPlayer.playHint()
            }
        }
    }

    fun expireFirstLetterRound() {
        val room = _uiState.value.activeRoom ?: return
        viewModelScope.launch {
            roomRepository.expireFirstLetterRound(room)
        }
    }

    fun rematchActiveRoom() {
        val room = _uiState.value.activeRoom ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isRoomBusy = true, roomError = null) }
            val nextRiddle = riddleRepository.pickRiddleForDifficulty(room.difficulty, emptySet())
            roomRepository.rematchRoom(room, nextRiddle).fold(
                onSuccess = { _uiState.update { it.copy(isRoomBusy = false, roomInput = "") } },
                onFailure = { err -> _uiState.update { it.copy(isRoomBusy = false, roomError = err.localizedMessage) } }
            )
        }
    }

    fun leaveRoom() {
        val user = _uiState.value.user
        val room = _uiState.value.activeRoom
        if (_uiState.value.isRecordingVoice) {
            voiceHelper.cancelRecording()
        }
        activeRoomJob?.cancel()
        voiceListenJob?.cancel()
        _uiState.update {
            it.copy(
                activeRoom = null,
                activeRoomRiddle = null,
                roomInput = "",
                roomError = null,
                isRecordingVoice = false,
                activeSpeakerUid = null,
                activeSpeakerName = null
            )
        }
        if (user != null && room != null) {
            viewModelScope.launch { roomRepository.leaveRoom(room, user.uid) }
        }
    }

    fun toggleRoomMic() {
        val user = _uiState.value.user ?: return
        val room = _uiState.value.activeRoom ?: return
        if (!_uiState.value.isRecordingVoice) {
            val started = voiceHelper.startRecording()
            if (started) {
                _uiState.update { it.copy(isRecordingVoice = true, roomError = null) }
                viewModelScope.launch { roomRepository.setPlayerMicState(room, user.uid, true) }
            } else {
                _uiState.update { it.copy(roomError = "تعذّر تشغيل المايك حالياً.") }
            }
        } else {
            _uiState.update { it.copy(isRecordingVoice = false) }
            viewModelScope.launch {
                roomRepository.setPlayerMicState(room, user.uid, false)
                val encoded = voiceHelper.stopAndEncode()
                if (encoded != null) {
                    voiceHelper.sendVoiceClip(room.code, user.uid, user.displayName, encoded)
                }
            }
        }
    }

    fun toggleRoomSpeaker() {
        _uiState.update { it.copy(speakerEnabled = !it.speakerEnabled) }
    }

    fun signOut() {
        progressSyncJob?.cancel()
        publicRoomsJob?.cancel()
        activeRoomJob?.cancel()
        voiceListenJob?.cancel()
        voiceHelper.cancelRecording()
        viewModelScope.launch {
            authRepository.signOut()
            _uiState.value = DailyRiddleUiState(isCheckingSession = false)
        }
    }

    override fun onCleared() {
        super.onCleared()
        voiceHelper.release()
    }

    private fun startConfigListener() {
        viewModelScope.launch {
            appConfigRepository.observeGlobalConfig().collect { config ->
                if (config != null) applyGlobalConfig(config)
            }
        }
    }

    private suspend fun checkAppConfig() {
        val config = appConfigRepository.fetchGlobalConfig() ?: return
        applyGlobalConfig(config)
    }

    private suspend fun applyGlobalConfig(config: AppConfig) {
        val needsUpdate = config.latestVersionCode > BuildConfig.VERSION_CODE
        val lastSeenId = appConfigRepository.getLastSeenBroadcastId()
        val hasNewBroadcast = config.broadcastId.isNotBlank() &&
            config.broadcastMessage.isNotBlank() &&
            config.broadcastId != lastSeenId

        _uiState.update {
            it.copy(
                appConfig = config,
                showUpdateDialog = needsUpdate,
                showBroadcastDialog = !needsUpdate && hasNewBroadcast
            )
        }
    }

    private suspend fun loadGameData(user: UserProfile) {
        val (todayRiddle, progress) = riddleRepository.loadOrCreateTodayProgress()
        val yesterday = riddleRepository.loadYesterdayRiddle()
        val usedIndices = riddleRepository.loadUsedRiddleIndices()
        val totalCount = riddleRepository.totalRiddleCount()
        notificationScheduler.syncForToday(isSolvedOrLocked = progress.status != AttemptStatus.IN_PROGRESS)
        _uiState.update {
            it.copy(
                isCheckingSession = false,
                isSigningIn = false,
                user = user,
                todayRiddle = todayRiddle,
                progress = progress,
                yesterdayRiddle = yesterday,
                usedRiddlesCount = usedIndices.size,
                totalRiddlesCount = totalCount,
                showCelebration = progress.status == AttemptStatus.SOLVED
            )
        }
        startProgressSyncListener(progress.dayKey)
    }

    private fun startProgressSyncListener(todayKey: String) {
        progressSyncJob?.cancel()
        progressSyncJob = viewModelScope.launch {
            riddleRepository.observeTodayAttempt(todayKey).collect { update ->
                if (update == null) return@collect
                val (remoteRiddle, remoteAttempt) = update
                _uiState.update { state ->
                    val current = state.progress ?: return@update state
                    if (current.dayKey != todayKey) return@update state
                    val merged = current.copy(
                        riddleIndex = remoteAttempt.riddleIndex,
                        guesses = remoteAttempt.guesses,
                        status = remoteAttempt.status,
                        selectedDifficulty = remoteAttempt.selectedDifficulty ?: current.selectedDifficulty
                    )
                    if (merged == current) state else state.copy(
                        todayRiddle = remoteRiddle,
                        progress = merged,
                        showCelebration = merged.status == AttemptStatus.SOLVED
                    )
                }
            }
        }
    }

    private fun persistProgressAndReminders(progress: DailyProgress) {
        viewModelScope.launch {
            riddleRepository.saveProgress(progress)
            notificationScheduler.syncForToday(isSolvedOrLocked = progress.status != AttemptStatus.IN_PROGRESS)
        }
    }

    private suspend fun startCountdownLoop() {
        while (true) {
            val remaining = DailyCycle.remainingUntilReset(LocalDateTime.now())
            _uiState.update { it.copy(countdownText = DailyCycle.formatCountdown(remaining)) }
            delay(1_000L)
        }
    }
}
