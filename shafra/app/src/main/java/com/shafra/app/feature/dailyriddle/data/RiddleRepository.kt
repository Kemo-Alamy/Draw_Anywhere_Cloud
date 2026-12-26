package com.shafra.app.feature.dailyriddle.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.shafra.app.feature.dailyriddle.domain.AttemptStatus
import com.shafra.app.feature.dailyriddle.domain.DailyCycle
import com.shafra.app.feature.dailyriddle.domain.DailyProgress
import com.shafra.app.feature.dailyriddle.domain.Riddle
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.LocalDateTime

private val Context.riddleDataStore by preferencesDataStore(name = "shafra_progress")

class RiddleRepository(private val context: Context) {

    private val json = Json { ignoreUnknownKeys = true }

    private fun activeUid(): String {
        return if (isFirebaseReady()) {
            FirebaseAuth.getInstance().currentUser?.uid ?: "guest"
        } else {
            "guest"
        }
    }

    private fun progressKey() = stringPreferencesKey("daily_progress_json_${activeUid()}")
    private fun yesterdayKey() = stringPreferencesKey("yesterday_riddle_json_${activeUid()}")
    private fun usedIndicesKey() = stringPreferencesKey("used_riddle_indices_json_${activeUid()}")

    private var cachedRiddles: List<Riddle>? = null

    fun loadRiddles(): List<Riddle> {
        cachedRiddles?.let { return it }
        val text = context.assets.open("sample_riddles.json").bufferedReader().use { it.readText() }
        val list = json.decodeFromString<List<Riddle>>(text)
        cachedRiddles = list
        return list
    }

    fun totalRiddleCount(): Int = loadRiddles().size

    fun findRiddleByIndex(index: Int): Riddle {
        val localRiddles = loadRiddles()
        return localRiddles.firstOrNull { it.index == index }
            ?: localRiddles[(index - 1).coerceIn(0, localRiddles.lastIndex)]
    }

    private suspend fun fetchRemoteUsedIndices(uid: String): Set<Int> {
        if (!isFirebaseReady()) return emptySet()
        return runCatching {
            val doc = FirebaseFirestore.getInstance()
                .collection("users")
                .document(uid)
                .get()
                .await()
            @Suppress("UNCHECKED_CAST")
            val rawList = doc.get("usedRiddleIndices") as? List<Long>
            rawList?.map { it.toInt() }?.toSet() ?: emptySet()
        }.getOrDefault(emptySet())
    }

    suspend fun loadUsedRiddleIndices(): Set<Int> {
        val rawLocal = context.riddleDataStore.data.map { it[usedIndicesKey()] }.first()
        val localSet = rawLocal?.let {
            runCatching { json.decodeFromString<List<Int>>(it).toSet() }.getOrNull()
        } ?: emptySet()

        if (isFirebaseReady()) {
            val uid = FirebaseAuth.getInstance().currentUser?.uid
            if (uid != null) {
                val remoteSet = fetchRemoteUsedIndices(uid)
                val merged = localSet + remoteSet
                if (merged.size != localSet.size) {
                    saveUsedRiddleIndicesLocal(merged)
                }
                return merged
            }
        }
        return localSet
    }

    private suspend fun saveUsedRiddleIndicesLocal(indices: Set<Int>) {
        context.riddleDataStore.edit { prefs ->
            prefs[usedIndicesKey()] = json.encodeToString(indices.sorted())
        }
    }

    suspend fun markRiddleUsed(index: Int): Set<Int> {
        val current = loadUsedRiddleIndices()
        val updated = current + index
        saveUsedRiddleIndicesLocal(updated)
        return updated
    }

    /**
     * Picks an unused riddle from the chosen difficulty so the player never sees
     * the same riddle twice until all riddles in that difficulty (4,000 total across
     * all 4 tiers) have been played.
     */
    fun pickRiddleForDifficulty(difficulty: Int, usedIndices: Set<Int>): Riddle {
        val all = loadRiddles()
        val matching = all.filter { it.difficulty == difficulty }.ifEmpty { all }
        val unusedInTier = matching.filter { it.index !in usedIndices }
        return if (unusedInTier.isNotEmpty()) {
            unusedInTier.random()
        } else {
            matching.random()
        }
    }

    private data class RemoteAttempt(
        val riddleIndex: Int,
        val guesses: List<String>,
        val status: AttemptStatus,
        val selectedDifficulty: Int?,
        val hintUsed: Boolean = false
    )

    private fun parseAttemptStatus(raw: String?): AttemptStatus {
        return when (raw?.lowercase()) {
            "solved" -> AttemptStatus.SOLVED
            "failed" -> AttemptStatus.FAILED
            else -> AttemptStatus.IN_PROGRESS
        }
    }

    private suspend fun fetchRemoteAttempt(uid: String, dayKey: String): RemoteAttempt? {
        if (!isFirebaseReady()) return null
        return runCatching {
            val doc = FirebaseFirestore.getInstance()
                .collection("users")
                .document(uid)
                .collection("attempts")
                .document(dayKey)
                .get()
                .await()
            if (!doc.exists()) return null
            val riddleIndex = (doc.getLong("riddleIndex") ?: 0L).toInt()
            if (riddleIndex <= 0) return null
            @Suppress("UNCHECKED_CAST")
            val guesses = (doc.get("guesses") as? List<String>) ?: emptyList()
            val rawStatus = doc.getString("status")
            var status = parseAttemptStatus(rawStatus)
            if (status != AttemptStatus.IN_PROGRESS && guesses.isEmpty()) {
                status = AttemptStatus.IN_PROGRESS
            }
            val diffRaw = (doc.getLong("selectedDifficulty") ?: 0L).toInt()
            RemoteAttempt(
                riddleIndex = riddleIndex,
                guesses = guesses,
                status = status,
                selectedDifficulty = if (diffRaw > 0) diffRaw else null,
                hintUsed = doc.getBoolean("hintUsed") ?: false
            )
        }.getOrNull()
    }

    private data class RemoteUserStats(
        val currentStreak: Int,
        val bestStreak: Int,
        val totalSolved: Int,
        val completedDaysCount: Int,
        val lastActiveDayKey: String,
        val usedRiddleIndices: Set<Int>,
        val streakFreezes: Int = 0,
        val firstTrySolves: Int = 0,
        val hardFireSolved: Int = 0
    )

    private suspend fun fetchRemoteUserStats(uid: String): RemoteUserStats? {
        if (!isFirebaseReady()) return null
        return runCatching {
            val doc = FirebaseFirestore.getInstance()
                .collection("users")
                .document(uid)
                .get()
                .await()
            if (!doc.exists()) return null
            @Suppress("UNCHECKED_CAST")
            val rawUsed = doc.get("usedRiddleIndices") as? List<Long>
            RemoteUserStats(
                currentStreak = (doc.getLong("currentStreak") ?: 0L).toInt(),
                bestStreak = (doc.getLong("bestStreak") ?: 0L).toInt(),
                totalSolved = (doc.getLong("totalSolved") ?: 0L).toInt(),
                completedDaysCount = (doc.getLong("completedDaysCount") ?: 0L).toInt(),
                lastActiveDayKey = doc.getString("lastActiveDayKey").orEmpty(),
                usedRiddleIndices = rawUsed?.map { it.toInt() }?.toSet() ?: emptySet(),
                streakFreezes = (doc.getLong("streakFreezes") ?: 0L).toInt(),
                firstTrySolves = (doc.getLong("firstTrySolves") ?: 0L).toInt(),
                hardFireSolved = (doc.getLong("hardFireSolved") ?: 0L).toInt()
            )
        }.getOrNull()
    }

    private suspend fun fetchRiddleFromFirestore(index: Int): Riddle? {
        if (!isFirebaseReady()) return null
        return runCatching {
            val db = FirebaseFirestore.getInstance()
            val snap = db.collection("riddles")
                .whereEqualTo("index", index)
                .limit(1)
                .get()
                .await()
            val doc = snap.documents.firstOrNull() ?: return null
            @Suppress("UNCHECKED_CAST")
            val accepted = (doc.get("acceptedAnswers") as? List<String>) ?: emptyList()
            val question = doc.getString("question") ?: return null
            val canonical = doc.getString("canonicalAnswer") ?: accepted.firstOrNull().orEmpty()
            if (accepted.isEmpty()) return null
            Riddle(
                index = (doc.getLong("index") ?: index.toLong()).toInt(),
                question = question,
                acceptedAnswers = accepted,
                canonicalAnswer = canonical,
                difficulty = (doc.getLong("difficulty") ?: 3L).toInt(),
                hint = doc.getString("hint").orEmpty()
            )
        }.getOrNull()
    }

    /**
     * Checks Firestore first before rolling a new random riddle so tablet + phone
     * signed in with the same email ALWAYS get the exact same riddle for today.
     */
    suspend fun getOrPickTodayRiddle(
        current: DailyProgress,
        requestedDifficulty: Int
    ): Pair<Riddle, Pair<DailyProgress, Set<Int>>> {
        val used = loadUsedRiddleIndices()
        if (isFirebaseReady()) {
            val uid = FirebaseAuth.getInstance().currentUser?.uid
            if (uid != null) {
                val remote = fetchRemoteAttempt(uid, current.dayKey)
                if (remote != null && remote.selectedDifficulty != null) {
                    val existingRiddle = fetchRiddleFromFirestore(remote.riddleIndex)
                        ?: findRiddleByIndex(remote.riddleIndex)
                    val syncedStats = fetchRemoteUserStats(uid)
                    val syncedProgress = current.copy(
                        riddleIndex = existingRiddle.index,
                        selectedDifficulty = remote.selectedDifficulty,
                        guesses = remote.guesses,
                        status = remote.status,
                        currentStreak = syncedStats?.currentStreak ?: current.currentStreak,
                        bestStreak = syncedStats?.bestStreak ?: current.bestStreak,
                        totalSolved = syncedStats?.totalSolved ?: current.totalSolved,
                        completedDaysCount = syncedStats?.completedDaysCount ?: current.completedDaysCount
                    )
                    val mergedUsed = used + (syncedStats?.usedRiddleIndices ?: emptySet()) + existingRiddle.index
                    saveProgressLocal(syncedProgress, mergedUsed)
                    return existingRiddle to (syncedProgress to mergedUsed)
                }
            }
        }

        val chosenRiddle = pickRiddleForDifficulty(
            difficulty = requestedDifficulty,
            usedIndices = used
        )
        val updatedUsed = used + chosenRiddle.index
        val updatedProgress = current.copy(
            riddleIndex = chosenRiddle.index,
            selectedDifficulty = requestedDifficulty
        )
        saveProgress(updatedProgress, updatedUsed)
        return chosenRiddle to (updatedProgress to updatedUsed)
    }

    /**
     * Real-time listener on users/{uid}/attempts/{todayKey} so changes made on
     * another device (tablet/phone) signed in with the same email appear immediately.
     */
    fun observeTodayAttempt(todayKey: String): Flow<Pair<Riddle, DailyProgress>?> = callbackFlow {
        if (!isFirebaseReady()) {
            trySend(null)
            close()
            return@callbackFlow
        }
        val uid = FirebaseAuth.getInstance().currentUser?.uid
        if (uid == null) {
            trySend(null)
            close()
            return@callbackFlow
        }

        val listener = FirebaseFirestore.getInstance()
            .collection("users")
            .document(uid)
            .collection("attempts")
            .document(todayKey)
            .addSnapshotListener { doc, error ->
                if (error != null || doc == null || !doc.exists()) {
                    return@addSnapshotListener
                }
                val riddleIndex = (doc.getLong("riddleIndex") ?: 0L).toInt()
                val diffRaw = (doc.getLong("selectedDifficulty") ?: 0L).toInt()
                if (riddleIndex <= 0 || diffRaw <= 0) return@addSnapshotListener

                @Suppress("UNCHECKED_CAST")
                val guesses = (doc.get("guesses") as? List<String>) ?: emptyList()
                var status = parseAttemptStatus(doc.getString("status"))
                if (status != AttemptStatus.IN_PROGRESS && guesses.isEmpty()) {
                    status = AttemptStatus.IN_PROGRESS
                }
                val riddle = findRiddleByIndex(riddleIndex)
                val synced = DailyProgress(
                    dayKey = todayKey,
                    riddleIndex = riddle.index,
                    guesses = guesses,
                    status = status,
                    selectedDifficulty = diffRaw
                )
                trySend(riddle to synced)
            }

        awaitClose { listener.remove() }
    }

    suspend fun loadOrCreateTodayProgress(now: LocalDateTime = LocalDateTime.now()): Pair<Riddle, DailyProgress> {
        val localRiddles = loadRiddles()
        val todayKey = DailyCycle.dayKeyFor(now)
        val raw = context.riddleDataStore.data.map { it[progressKey()] }.first()
        val localExisting = raw?.let {
            runCatching { json.decodeFromString<DailyProgress>(it) }.getOrNull()
        }

        // REMOTE FIRST: If signed in, always prioritize Firestore so tablet & phone stay 100% synced
        if (isFirebaseReady()) {
            val uid = FirebaseAuth.getInstance().currentUser?.uid
            if (uid != null) {
                val remoteStats = fetchRemoteUserStats(uid)
                val remoteAttempt = fetchRemoteAttempt(uid, todayKey)

                if (remoteAttempt != null) {
                    val syncedProgress = DailyProgress(
                        dayKey = todayKey,
                        riddleIndex = remoteAttempt.riddleIndex,
                        guesses = remoteAttempt.guesses,
                        status = remoteAttempt.status,
                        currentStreak = remoteStats?.currentStreak ?: localExisting?.currentStreak ?: 0,
                        bestStreak = remoteStats?.bestStreak ?: localExisting?.bestStreak ?: 0,
                        totalSolved = remoteStats?.totalSolved ?: localExisting?.totalSolved ?: 0,
                        completedDaysCount = remoteStats?.completedDaysCount ?: localExisting?.completedDaysCount ?: 0,
                        selectedDifficulty = remoteAttempt.selectedDifficulty,
                        hintUsed = remoteAttempt.hintUsed,
                        streakFreezes = remoteStats?.streakFreezes ?: localExisting?.streakFreezes ?: 0,
                        firstTrySolves = remoteStats?.firstTrySolves ?: localExisting?.firstTrySolves ?: 0,
                        hardFireSolved = remoteStats?.hardFireSolved ?: localExisting?.hardFireSolved ?: 0
                    )
                    val mergedUsed = (loadUsedRiddleIndices() +
                        (remoteStats?.usedRiddleIndices ?: emptySet()) +
                        if (remoteAttempt.selectedDifficulty != null) setOf(remoteAttempt.riddleIndex) else emptySet())
                    saveProgressLocal(syncedProgress, mergedUsed)
                    val riddle = fetchRiddleFromFirestore(syncedProgress.riddleIndex)
                        ?: findRiddleByIndex(syncedProgress.riddleIndex)
                    return riddle to syncedProgress
                }

                // No attempt for today on Firestore yet: carry over yesterday's stats from Firestore!
                if (remoteStats != null) {
                    val yesterdayKeyStr = DailyCycle.dayKeyFor(now.minusDays(1))
                    val yesterdayAttempt = fetchRemoteAttempt(uid, yesterdayKeyStr)
                    if (yesterdayAttempt != null) {
                        val prevRiddle = fetchRiddleFromFirestore(yesterdayAttempt.riddleIndex)
                            ?: findRiddleByIndex(yesterdayAttempt.riddleIndex)
                        saveYesterdayRiddleLocal(prevRiddle)
                    }
                    val solvedYesterday = yesterdayAttempt?.status == AttemptStatus.SOLVED ||
                        (remoteStats.lastActiveDayKey == yesterdayKeyStr && remoteStats.currentStreak > 0)
                    var nextFreezes = remoteStats.streakFreezes
                    val carryStreak = when {
                        solvedYesterday -> remoteStats.currentStreak
                        remoteStats.currentStreak > 0 && nextFreezes > 0 -> {
                            nextFreezes -= 1
                            remoteStats.currentStreak
                        }
                        else -> 0
                    }
                    val placeholder = localRiddles.first()
                    val freshProgress = DailyProgress(
                        dayKey = todayKey,
                        riddleIndex = placeholder.index,
                        guesses = emptyList(),
                        status = AttemptStatus.IN_PROGRESS,
                        currentStreak = carryStreak,
                        bestStreak = remoteStats.bestStreak,
                        totalSolved = remoteStats.totalSolved,
                        completedDaysCount = remoteStats.completedDaysCount +
                            if (remoteStats.lastActiveDayKey.isNotBlank() && remoteStats.lastActiveDayKey != todayKey) 1 else 0,
                        selectedDifficulty = null,
                        streakFreezes = nextFreezes,
                        firstTrySolves = remoteStats.firstTrySolves,
                        hardFireSolved = remoteStats.hardFireSolved
                    )
                    saveProgress(freshProgress, remoteStats.usedRiddleIndices)
                    return placeholder to freshProgress
                }
            }
        }

        // Offline / local fallback
        if (localExisting != null && localExisting.dayKey == todayKey) {
            val safeExisting = if (localExisting.status != AttemptStatus.IN_PROGRESS && localExisting.guesses.isEmpty()) {
                localExisting.copy(status = AttemptStatus.IN_PROGRESS)
            } else {
                localExisting
            }
            if (safeExisting != localExisting) {
                saveProgress(safeExisting)
            }
            if (safeExisting.selectedDifficulty != null) {
                markRiddleUsed(safeExisting.riddleIndex)
            }
            val riddle = findRiddleByIndex(safeExisting.riddleIndex)
            return riddle to safeExisting
        }

        var nextCompletedCount = 0
        var carryStreak = 0
        var bestStreak = 0
        var totalSolved = 0

        if (localExisting != null) {
            val prevRiddle = findRiddleByIndex(localExisting.riddleIndex)
            saveYesterdayRiddleLocal(prevRiddle)
            nextCompletedCount = localExisting.completedDaysCount + 1
            carryStreak = if (localExisting.status == AttemptStatus.SOLVED) localExisting.currentStreak else 0
            bestStreak = localExisting.bestStreak
            totalSolved = localExisting.totalSolved
        }

        val placeholder = localRiddles.first()
        val freshProgress = DailyProgress(
            dayKey = todayKey,
            riddleIndex = placeholder.index,
            guesses = emptyList(),
            status = AttemptStatus.IN_PROGRESS,
            currentStreak = carryStreak,
            bestStreak = bestStreak,
            totalSolved = totalSolved,
            completedDaysCount = nextCompletedCount,
            selectedDifficulty = null
        )
        saveProgress(freshProgress)
        return placeholder to freshProgress
    }

    private suspend fun saveProgressLocal(progress: DailyProgress, usedIndices: Set<Int>? = null) {
        context.riddleDataStore.edit { prefs ->
            prefs[progressKey()] = json.encodeToString(progress)
            if (usedIndices != null) {
                prefs[usedIndicesKey()] = json.encodeToString(usedIndices.sorted())
            }
        }
    }

    private suspend fun saveYesterdayRiddleLocal(riddle: Riddle) {
        context.riddleDataStore.edit { prefs ->
            prefs[yesterdayKey()] = json.encodeToString(riddle)
        }
    }

    suspend fun saveProgress(progress: DailyProgress, usedIndices: Set<Int>? = null) {
        saveProgressLocal(progress, usedIndices)
        val finalUsed = usedIndices ?: loadUsedRiddleIndices()
        syncProgressToFirestore(progress, finalUsed)
    }

    private suspend fun syncProgressToFirestore(progress: DailyProgress, usedIndices: Set<Int>) {
        if (!isFirebaseReady()) return
        val user = FirebaseAuth.getInstance().currentUser ?: return
        runCatching {
            val db = FirebaseFirestore.getInstance()
            val userRef = db.collection("users").document(user.uid)
            userRef.set(
                mapOf(
                    "email" to (user.email ?: ""),
                    "currentStreak" to progress.currentStreak,
                    "bestStreak" to progress.bestStreak,
                    "totalSolved" to progress.totalSolved,
                    "lastActiveDayKey" to progress.dayKey,
                    "completedDaysCount" to progress.completedDaysCount,
                    "usedRiddleIndices" to usedIndices.sorted(),
                    "streakFreezes" to progress.streakFreezes,
                    "firstTrySolves" to progress.firstTrySolves,
                    "hardFireSolved" to progress.hardFireSolved
                ),
                SetOptions.merge()
            ).await()

            userRef.collection("attempts").document(progress.dayKey).set(
                mapOf(
                    "riddleIndex" to progress.riddleIndex,
                    "guesses" to progress.guesses,
                    "status" to progress.status.name.lowercase(),
                    "selectedDifficulty" to (progress.selectedDifficulty ?: 0),
                    "hintUsed" to progress.hintUsed
                ),
                SetOptions.merge()
            ).await()
        }
    }

    suspend fun loadYesterdayRiddle(now: LocalDateTime = LocalDateTime.now()): Riddle? {
        if (isFirebaseReady()) {
            val uid = FirebaseAuth.getInstance().currentUser?.uid
            if (uid != null) {
                val yesterdayKeyStr = DailyCycle.dayKeyFor(now.minusDays(1))
                val remoteAttempt = fetchRemoteAttempt(uid, yesterdayKeyStr)
                if (remoteAttempt != null) {
                    val riddle = fetchRiddleFromFirestore(remoteAttempt.riddleIndex)
                        ?: findRiddleByIndex(remoteAttempt.riddleIndex)
                    saveYesterdayRiddleLocal(riddle)
                    return riddle
                }
            }
        }
        val raw = context.riddleDataStore.data.map { it[yesterdayKey()] }.first() ?: return null
        return runCatching { json.decodeFromString<Riddle>(raw) }.getOrNull()
    }

    private fun isFirebaseReady(): Boolean {
        return try {
            FirebaseApp.getApps(context).isNotEmpty()
        } catch (_: Exception) {
            false
        }
    }
}
