package com.shafra.app.feature.profile

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.tasks.await

data class LeaderboardEntry(
    val uid: String,
    val displayName: String,
    val avatarBase64: String?,
    val currentStreak: Int,
    val bestStreak: Int,
    val totalSolved: Int
)

class LeaderboardRepository(private val context: Context) {

    private fun isFirebaseReady(): Boolean {
        return try {
            FirebaseApp.getApps(context).isNotEmpty()
        } catch (_: Exception) {
            false
        }
    }

    suspend fun fetchTopPlayers(limit: Long = 30L): List<LeaderboardEntry> {
        if (!isFirebaseReady()) return emptyList()
        return runCatching {
            val snap = FirebaseFirestore.getInstance()
                .collection("users")
                .orderBy("totalSolved", Query.Direction.DESCENDING)
                .limit(limit)
                .get()
                .await()
            snap.documents.mapNotNull { doc ->
                val solved = (doc.getLong("totalSolved") ?: 0L).toInt()
                val streak = (doc.getLong("currentStreak") ?: 0L).toInt()
                val best = (doc.getLong("bestStreak") ?: 0L).toInt()
                val name = doc.getString("displayName").orEmpty().ifBlank { "لاعب شفرة" }
                LeaderboardEntry(
                    uid = doc.id,
                    displayName = name,
                    avatarBase64 = doc.getString("avatarBase64"),
                    currentStreak = streak,
                    bestStreak = best,
                    totalSolved = solved
                )
            }.sortedWith(
                compareByDescending<LeaderboardEntry> { it.currentStreak }
                    .thenByDescending { it.totalSolved }
                    .thenByDescending { it.bestStreak }
            )
        }.getOrDefault(emptyList())
    }
}
