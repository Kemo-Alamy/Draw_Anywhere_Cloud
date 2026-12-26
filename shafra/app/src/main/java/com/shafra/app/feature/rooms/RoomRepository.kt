package com.shafra.app.feature.rooms

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import com.shafra.app.core.text.ArabicNormalizer
import com.shafra.app.feature.dailyriddle.domain.Riddle
import com.shafra.app.feature.dailyriddle.domain.UserProfile
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kotlin.random.Random

class RoomRepository(private val context: Context) {

    private fun isFirebaseReady(): Boolean {
        return try {
            FirebaseApp.getApps(context).isNotEmpty()
        } catch (_: Exception) {
            false
        }
    }

    private fun generateCode(): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        return buildString(6) {
            repeat(6) { append(chars[Random.nextInt(chars.length)]) }
        }
    }

    @Suppress("UNCHECKED_CAST")
    private fun docToRoom(doc: DocumentSnapshot): ChallengeRoom? {
        if (!doc.exists()) return null
        val code = doc.getString("code") ?: doc.id
        val rawPlayers = doc.get("players") as? List<Map<String, Any?>> ?: emptyList()
        val players = rawPlayers.map { map ->
            RoomPlayer(
                uid = map["uid"] as? String ?: "",
                displayName = map["displayName"] as? String ?: "لاعب",
                avatarBase64 = map["avatarBase64"] as? String,
                micOn = map["micOn"] as? Boolean ?: false
            )
        }.filter { it.uid.isNotBlank() }
        val rawScores = doc.get("scores") as? Map<String, Any?> ?: emptyMap()
        val scores = rawScores.mapValues { (_, v) -> (v as? Number)?.toInt() ?: 0 }
        val rawWins = doc.get("wins") as? Map<String, Any?> ?: emptyMap()
        val wins = rawWins.mapValues { (_, v) -> (v as? Number)?.toInt() ?: 0 }
        val rawHearts = doc.get("hearts") as? Map<String, Any?> ?: emptyMap()
        val hearts = rawHearts.mapValues { (_, v) -> (v as? Number)?.toInt() ?: 3 }
        val rawStreaks = doc.get("streaks") as? Map<String, Any?> ?: emptyMap()
        val streaks = rawStreaks.mapValues { (_, v) -> (v as? Number)?.toInt() ?: 0 }
        val rawRevealed = doc.get("revealedIndices") as? List<Any?> ?: emptyList()
        val revealedIndices = rawRevealed.mapNotNull { (it as? Number)?.toInt() }
        return ChallengeRoom(
            code = code,
            name = doc.getString("name").orEmpty().ifBlank { "غرفة $code" },
            password = doc.getString("password").orEmpty(),
            hostUid = doc.getString("hostUid").orEmpty(),
            difficulty = (doc.getLong("difficulty") ?: 3L).toInt(),
            riddleIndex = (doc.getLong("riddleIndex") ?: 1L).toInt(),
            players = players,
            scores = scores,
            wins = wins,
            currentTurnIndex = (doc.getLong("currentTurnIndex") ?: 0L).toInt(),
            status = doc.getString("status").orEmpty().ifBlank { "playing" },
            winnerUid = doc.getString("winnerUid"),
            winnerName = doc.getString("winnerName"),
            lastGuessText = doc.getString("lastGuessText").orEmpty(),
            lastGuessBy = doc.getString("lastGuessBy").orEmpty(),
            lastGuessCorrect = doc.getBoolean("lastGuessCorrect"),
            hintRevealed = doc.getBoolean("hintRevealed") ?: false,
            hintText = doc.getString("hintText").orEmpty(),
            hintUnlockedBy = doc.getString("hintUnlockedBy").orEmpty(),
            roundNumber = (doc.getLong("roundNumber") ?: 1L).toInt(),
            targetRounds = (doc.getLong("targetRounds") ?: 0L).toInt(),
            mode = doc.getString("mode").orEmpty().ifBlank { "classic" },
            hearts = hearts,
            streaks = streaks,
            revealedIndices = revealedIndices,
            roundStartedAt = doc.getLong("roundStartedAt") ?: 0L,
            updatedAt = doc.getLong("updatedAt") ?: 0L
        )
    }

    private fun playersToMaps(players: List<RoomPlayer>): List<Map<String, Any?>> {
        return players.map { p ->
            mapOf(
                "uid" to p.uid,
                "displayName" to p.displayName,
                "avatarBase64" to p.avatarBase64,
                "micOn" to p.micOn
            )
        }
    }

    fun observePublicRooms(): Flow<List<ChallengeRoom>> = callbackFlow {
        if (!isFirebaseReady()) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val listener = FirebaseFirestore.getInstance()
            .collection("rooms")
            .orderBy("updatedAt", Query.Direction.DESCENDING)
            .limit(40)
            .addSnapshotListener { snap, error ->
                if (error != null || snap == null) return@addSnapshotListener
                val list = snap.documents.mapNotNull { docToRoom(it) }.filter { it.players.isNotEmpty() }
                trySend(list)
            }
        awaitClose { listener.remove() }
    }

    fun observeRoom(code: String): Flow<ChallengeRoom?> = callbackFlow {
        if (!isFirebaseReady() || code.isBlank()) {
            trySend(null)
            close()
            return@callbackFlow
        }
        val listener = FirebaseFirestore.getInstance()
            .collection("rooms")
            .document(code.uppercase())
            .addSnapshotListener { doc, error ->
                if (error != null) return@addSnapshotListener
                trySend(if (doc != null && doc.exists()) docToRoom(doc) else null)
            }
        awaitClose { listener.remove() }
    }

    suspend fun createRoom(
        host: UserProfile,
        roomName: String,
        password: String,
        difficulty: Int,
        riddle: Riddle,
        targetRounds: Int = 0,
        mode: String = "classic"
    ): Result<ChallengeRoom> {
        if (!isFirebaseReady()) return Result.failure(IllegalStateException("Firebase غير جاهز حالياً"))
        val cleanName = roomName.trim()
        if (cleanName.length < 2) return Result.failure(IllegalArgumentException("اكتب اسم للغرفة (حرفين على الأقل)."))
        val cleanPass = password.trim()
        return runCatching {
            val code = generateCode()
            val player = RoomPlayer(uid = host.uid, displayName = host.displayName, avatarBase64 = host.avatarBase64, micOn = false)
            val now = System.currentTimeMillis()
            val room = ChallengeRoom(
                code = code,
                name = cleanName,
                password = cleanPass,
                hostUid = host.uid,
                difficulty = difficulty,
                riddleIndex = riddle.index,
                players = listOf(player),
                scores = mapOf(host.uid to 0),
                wins = mapOf(host.uid to 0),
                currentTurnIndex = 0,
                status = "playing",
                hintRevealed = false,
                hintText = "",
                hintUnlockedBy = "",
                roundNumber = 1,
                targetRounds = targetRounds,
                mode = mode,
                hearts = mapOf(host.uid to 3),
                streaks = mapOf(host.uid to 0),
                revealedIndices = emptyList(),
                roundStartedAt = now,
                updatedAt = now
            )
            val payload = mapOf(
                "code" to code,
                "name" to cleanName,
                "password" to cleanPass,
                "hostUid" to host.uid,
                "difficulty" to difficulty,
                "riddleIndex" to riddle.index,
                "players" to playersToMaps(room.players),
                "scores" to room.scores,
                "wins" to room.wins,
                "currentTurnIndex" to 0,
                "status" to "playing",
                "winnerUid" to null,
                "winnerName" to null,
                "lastGuessText" to "",
                "lastGuessBy" to "",
                "lastGuessCorrect" to null,
                "hintRevealed" to false,
                "hintText" to "",
                "hintUnlockedBy" to "",
                "roundNumber" to 1,
                "targetRounds" to targetRounds,
                "mode" to mode,
                "hearts" to room.hearts,
                "streaks" to room.streaks,
                "revealedIndices" to emptyList<Int>(),
                "roundStartedAt" to now,
                "updatedAt" to now
            )
            FirebaseFirestore.getInstance()
                .collection("rooms")
                .document(code)
                .set(payload)
                .await()
            room
        }
    }

    suspend fun joinRoom(rawCode: String, enteredPassword: String, user: UserProfile): Result<ChallengeRoom> {
        if (!isFirebaseReady()) return Result.failure(IllegalStateException("Firebase غير جاهز حالياً"))
        val code = rawCode.trim().uppercase()
        if (code.length < 4) return Result.failure(IllegalArgumentException("اكتب كود الغرفة بشكل صحيح."))
        return runCatching {
            val ref = FirebaseFirestore.getInstance().collection("rooms").document(code)
            val doc = ref.get().await()
            val room = docToRoom(doc) ?: throw IllegalStateException("مفيش غرفة بالاسم أو الكود ده!")
            if (room.players.any { it.uid == user.uid }) {
                return@runCatching room
            }
            if (room.isFull) {
                throw IllegalStateException("الغرفة مكتملة (الحد الأقصى 4 لاعبين).")
            }
            if (room.password.isNotBlank() && room.password != enteredPassword.trim()) {
                throw IllegalStateException("كلمة المرور غير صحيحة!")
            }
            val updatedPlayers = room.players + RoomPlayer(
                uid = user.uid,
                displayName = user.displayName,
                avatarBase64 = user.avatarBase64,
                micOn = false
            )
            val updatedScores = room.scores.toMutableMap().apply { putIfAbsent(user.uid, 0) }
            val updatedWins = room.wins.toMutableMap().apply { putIfAbsent(user.uid, 0) }
            val updatedHearts = room.hearts.toMutableMap().apply { putIfAbsent(user.uid, 3) }
            val updatedStreaks = room.streaks.toMutableMap().apply { putIfAbsent(user.uid, 0) }
            ref.set(
                mapOf(
                    "players" to playersToMaps(updatedPlayers),
                    "scores" to updatedScores,
                    "wins" to updatedWins,
                    "hearts" to updatedHearts,
                    "streaks" to updatedStreaks,
                    "updatedAt" to System.currentTimeMillis()
                ),
                SetOptions.merge()
            ).await()
            room.copy(
                players = updatedPlayers,
                scores = updatedScores,
                wins = updatedWins,
                hearts = updatedHearts,
                streaks = updatedStreaks
            )
        }
    }

    suspend fun setPlayerMicState(room: ChallengeRoom, uid: String, micOn: Boolean) {
        if (!isFirebaseReady()) return
        runCatching {
            val updatedPlayers = room.players.map { p ->
                if (p.uid == uid) p.copy(micOn = micOn) else p
            }
            FirebaseFirestore.getInstance()
                .collection("rooms")
                .document(room.code)
                .set(
                    mapOf(
                        "players" to playersToMaps(updatedPlayers),
                        "updatedAt" to System.currentTimeMillis()
                    ),
                    SetOptions.merge()
                ).await()
        }
    }

    suspend fun unlockRoomHint(room: ChallengeRoom, user: UserProfile, riddle: Riddle): Result<Unit> {
        if (!isFirebaseReady()) return Result.failure(IllegalStateException("Firebase غير جاهز"))
        if (room.hintRevealed) return Result.success(Unit)
        if (riddle.hint.isBlank()) return Result.failure(IllegalStateException("مفيش تلميح متاح للغز ده."))
        val myPoints = room.scores[user.uid] ?: 0
        if (myPoints < ChallengeRoom.HINT_COST_POINTS) {
            return Result.failure(
                IllegalStateException("محتاج ${ChallengeRoom.HINT_COST_POINTS} نقطة عشان تفتح التلميح (معاك $myPoints نقطة).")
            )
        }
        return runCatching {
            val updatedScores = room.scores.toMutableMap()
            updatedScores[user.uid] = myPoints - ChallengeRoom.HINT_COST_POINTS
            FirebaseFirestore.getInstance()
                .collection("rooms")
                .document(room.code)
                .set(
                    mapOf(
                        "scores" to updatedScores,
                        "hintRevealed" to true,
                        "hintText" to riddle.hint,
                        "hintUnlockedBy" to user.displayName,
                        "updatedAt" to System.currentTimeMillis()
                    ),
                    SetOptions.merge()
                ).await()
            Unit
        }
    }

    suspend fun submitTurnGuess(
        room: ChallengeRoom,
        user: UserProfile,
        rawGuess: String,
        riddle: Riddle
    ): Result<Boolean> {
        if (!isFirebaseReady()) return Result.failure(IllegalStateException("Firebase غير جاهز"))
        val cleaned = rawGuess.trim()
        if (cleaned.isEmpty()) return Result.failure(IllegalArgumentException("اكتب إجابتك الأول!"))
        if (room.status == "solved") return Result.failure(IllegalStateException("اللغز اتحل بالفعل!"))
        val active = room.activePlayer
        if (active == null || active.uid != user.uid) {
            return Result.failure(IllegalStateException("مش دورك دلوقتي! استنى دورك."))
        }
        return runCatching {
            val isCorrect = ArabicNormalizer.isMatch(cleaned, riddle.acceptedAnswers)
            val ref = FirebaseFirestore.getInstance().collection("rooms").document(room.code)
            val now = System.currentTimeMillis()
            if (isCorrect) {
                val updatedScores = room.scores.toMutableMap()
                val ptsDelta = if (room.mode == "first_letter") {
                    (room.firstLetterBaseReward() - (room.revealedIndices.size * 3)).coerceAtLeast(2)
                } else {
                    ChallengeRoom.POINTS_PER_SOLVE
                }
                updatedScores[user.uid] = (updatedScores[user.uid] ?: 0) + ptsDelta
                val updatedWins = room.wins.toMutableMap()
                updatedWins[user.uid] = (updatedWins[user.uid] ?: 0) + 1
                val updatedStreaks = room.streaks.toMutableMap()
                val updatedHearts = room.hearts.toMutableMap()
                if (room.mode == "survival") {
                    val newStreak = (updatedStreaks[user.uid] ?: 0) + 1
                    updatedStreaks[user.uid] = newStreak
                    val currentH = updatedHearts[user.uid] ?: 3
                    if (newStreak % 5 == 0 && currentH < 3) {
                        updatedHearts[user.uid] = currentH + 1
                    }
                }
                ref.set(
                    mapOf(
                        "status" to "solved",
                        "scores" to updatedScores,
                        "wins" to updatedWins,
                        "hearts" to updatedHearts,
                        "streaks" to updatedStreaks,
                        "winnerUid" to user.uid,
                        "winnerName" to user.displayName,
                        "lastGuessText" to cleaned,
                        "lastGuessBy" to user.displayName,
                        "lastGuessCorrect" to true,
                        "updatedAt" to now
                    ),
                    SetOptions.merge()
                ).await()
            } else {
                val updatedHearts = room.hearts.toMutableMap()
                val updatedStreaks = room.streaks.toMutableMap()
                var nextStatus = room.status
                if (room.mode == "survival") {
                    val newH = ((updatedHearts[user.uid] ?: 3) - 1).coerceAtLeast(0)
                    updatedHearts[user.uid] = newH
                    updatedStreaks[user.uid] = 0
                    val alive = room.players.filter { (updatedHearts[it.uid] ?: 3) > 0 }
                    if (alive.isEmpty() || (room.players.size >= 2 && alive.size == 1)) {
                        nextStatus = "finished"
                    }
                }
                var nextIndex = if (room.players.isEmpty()) 0 else (room.currentTurnIndex + 1) % room.players.size
                if (room.mode == "survival" && room.players.isNotEmpty() && nextStatus != "finished") {
                    var steps = 0
                    while (steps < room.players.size && (updatedHearts[room.players[nextIndex].uid] ?: 3) <= 0) {
                        nextIndex = (nextIndex + 1) % room.players.size
                        steps += 1
                    }
                }
                ref.set(
                    mapOf(
                        "status" to nextStatus,
                        "hearts" to updatedHearts,
                        "streaks" to updatedStreaks,
                        "currentTurnIndex" to nextIndex,
                        "lastGuessText" to cleaned,
                        "lastGuessBy" to user.displayName,
                        "lastGuessCorrect" to false,
                        "updatedAt" to now
                    ),
                    SetOptions.merge()
                ).await()
            }
            isCorrect
        }
    }

    suspend fun startNextRound(room: ChallengeRoom, nextRiddle: Riddle): Result<Unit> {
        if (!isFirebaseReady()) return Result.failure(IllegalStateException("Firebase غير جاهز"))
        return runCatching {
            val ref = FirebaseFirestore.getInstance().collection("rooms").document(room.code)
            if (room.targetRounds > 0 && room.roundNumber >= room.targetRounds) {
                ref.set(
                    mapOf(
                        "status" to "finished",
                        "updatedAt" to System.currentTimeMillis()
                    ),
                    SetOptions.merge()
                ).await()
                return@runCatching Unit
            }
            var nextTurnIndex = if (room.players.isEmpty()) 0 else (room.currentTurnIndex + 1) % room.players.size
            if (room.mode == "survival" && room.players.isNotEmpty()) {
                var steps = 0
                while (steps < room.players.size && (room.hearts[room.players[nextTurnIndex].uid] ?: 3) <= 0) {
                    nextTurnIndex = (nextTurnIndex + 1) % room.players.size
                    steps += 1
                }
            }
            val now = System.currentTimeMillis()
            ref.set(
                mapOf(
                    "riddleIndex" to nextRiddle.index,
                    "difficulty" to nextRiddle.difficulty,
                    "status" to "playing",
                    "winnerUid" to null,
                    "winnerName" to null,
                    "lastGuessText" to "",
                    "lastGuessBy" to "",
                    "lastGuessCorrect" to null,
                    "hintRevealed" to false,
                    "hintText" to "",
                    "hintUnlockedBy" to "",
                    "revealedIndices" to emptyList<Int>(),
                    "roundStartedAt" to now,
                    "currentTurnIndex" to nextTurnIndex,
                    "roundNumber" to (room.roundNumber + 1),
                    "updatedAt" to now
                ),
                SetOptions.merge()
            ).await()
            Unit
        }
    }

    suspend fun rematchRoom(room: ChallengeRoom, nextRiddle: Riddle): Result<Unit> {
        if (!isFirebaseReady()) return Result.failure(IllegalStateException("Firebase غير جاهز"))
        return runCatching {
            val resetScores = room.players.associate { it.uid to 0 }
            val resetWins = room.players.associate { it.uid to 0 }
            val resetHearts = room.players.associate { it.uid to 3 }
            val resetStreaks = room.players.associate { it.uid to 0 }
            val now = System.currentTimeMillis()
            FirebaseFirestore.getInstance()
                .collection("rooms")
                .document(room.code)
                .set(
                    mapOf(
                        "riddleIndex" to nextRiddle.index,
                        "difficulty" to nextRiddle.difficulty,
                        "scores" to resetScores,
                        "wins" to resetWins,
                        "hearts" to resetHearts,
                        "streaks" to resetStreaks,
                        "revealedIndices" to emptyList<Int>(),
                        "roundStartedAt" to now,
                        "status" to "playing",
                        "winnerUid" to null,
                        "winnerName" to null,
                        "lastGuessText" to "",
                        "lastGuessBy" to "",
                        "lastGuessCorrect" to null,
                        "hintRevealed" to false,
                        "hintText" to "",
                        "hintUnlockedBy" to "",
                        "currentTurnIndex" to 0,
                        "roundNumber" to 1,
                        "updatedAt" to now
                    ),
                    SetOptions.merge()
                )
                .await()

            Unit
        }
    }

    suspend fun revealRoomLetter(room: ChallengeRoom, riddle: Riddle): Result<Unit> {
        if (!isFirebaseReady()) return Result.failure(IllegalStateException("Firebase غير جاهز"))
        if (room.mode != "first_letter" || room.status != "playing") return Result.success(Unit)
        val revealable = riddle.canonicalAnswer.mapIndexedNotNull { idx, c ->
            if (!c.isWhitespace()) idx else null
        }
        val hidden = revealable.filter { it !in room.revealedIndices }
        if (hidden.size <= 1) return Result.success(Unit)
        return runCatching {
            val pick = hidden.random()
            val updated = room.revealedIndices + pick
            FirebaseFirestore.getInstance()
                .collection("rooms")
                .document(room.code)
                .set(
                    mapOf(
                        "revealedIndices" to updated,
                        "updatedAt" to System.currentTimeMillis()
                    ),
                    SetOptions.merge()
                ).await()
            Unit
        }
    }

    suspend fun expireFirstLetterRound(room: ChallengeRoom): Result<Unit> {
        if (!isFirebaseReady()) return Result.failure(IllegalStateException("Firebase غير جاهز"))
        if (room.status != "playing") return Result.success(Unit)
        return runCatching {
            FirebaseFirestore.getInstance()
                .collection("rooms")
                .document(room.code)
                .set(
                    mapOf(
                        "status" to "solved",
                        "winnerUid" to null,
                        "winnerName" to "انتهى الوقت",
                        "lastGuessBy" to "انتهى الوقت",
                        "lastGuessText" to "خلص الوقت!",
                        "lastGuessCorrect" to false,
                        "updatedAt" to System.currentTimeMillis()
                    ),
                    SetOptions.merge()
                ).await()
            Unit
        }
    }

    suspend fun deleteRoom(code: String): Result<Unit> {
        if (!isFirebaseReady()) return Result.failure(IllegalStateException("Firebase غير جاهز"))
        return runCatching {
            FirebaseFirestore.getInstance()
                .collection("rooms")
                .document(code.uppercase())
                .delete()
                .await()
            Unit
        }
    }

    suspend fun leaveRoom(room: ChallengeRoom, uid: String) {
        if (!isFirebaseReady()) return
        runCatching {
            val ref = FirebaseFirestore.getInstance().collection("rooms").document(room.code)
            val remaining = room.players.filter { it.uid != uid }
            if (remaining.isEmpty()) {
                ref.delete().await()
            } else {
                val newHost = if (room.hostUid == uid) remaining.first().uid else room.hostUid
                val safeTurn = room.currentTurnIndex.coerceIn(0, remaining.lastIndex)
                ref.set(
                    mapOf(
                        "players" to playersToMaps(remaining),
                        "hostUid" to newHost,
                        "currentTurnIndex" to safeTurn,
                        "updatedAt" to System.currentTimeMillis()
                    ),
                    SetOptions.merge()
                ).await()
            }
        }
    }
}
