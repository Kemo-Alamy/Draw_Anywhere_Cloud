package com.shafra.app.feature.admin

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.google.firebase.FirebaseApp
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

private val Context.appConfigDataStore by preferencesDataStore(name = "shafra_app_config")

class AppConfigRepository(private val context: Context) {

    private val lastSeenBroadcastKey = stringPreferencesKey("last_seen_broadcast_id")

    private fun isFirebaseReady(): Boolean {
        return try {
            FirebaseApp.getApps(context).isNotEmpty()
        } catch (_: Exception) {
            false
        }
    }

    fun observeGlobalConfig(): Flow<AppConfig?> = callbackFlow {
        if (!isFirebaseReady()) {
            trySend(null)
            close()
            return@callbackFlow
        }
        val listener = FirebaseFirestore.getInstance()
            .collection("app_config")
            .document("global")
            .addSnapshotListener { doc, error ->
                if (error != null || doc == null || !doc.exists()) {
                    return@addSnapshotListener
                }
                val config = AppConfig(
                    latestVersionCode = (doc.getLong("latestVersionCode") ?: 0L).toInt(),
                    latestVersionName = doc.getString("latestVersionName").orEmpty(),
                    updateUrl = doc.getString("updateUrl").orEmpty().ifBlank { DEFAULT_UPDATE_URL },
                    updateMessage = doc.getString("updateMessage").orEmpty(),
                    forceUpdate = doc.getBoolean("forceUpdate") ?: false,
                    broadcastId = doc.getString("broadcastId").orEmpty(),
                    broadcastTitle = doc.getString("broadcastTitle").orEmpty(),
                    broadcastMessage = doc.getString("broadcastMessage").orEmpty()
                )
                trySend(config)
            }
        awaitClose { listener.remove() }
    }

    suspend fun fetchGlobalConfig(): AppConfig? {
        if (!isFirebaseReady()) return null
        return runCatching {
            val doc = FirebaseFirestore.getInstance()
                .collection("app_config")
                .document("global")
                .get()
                .await()
            if (!doc.exists()) return null
            AppConfig(
                latestVersionCode = (doc.getLong("latestVersionCode") ?: 0L).toInt(),
                latestVersionName = doc.getString("latestVersionName").orEmpty(),
                updateUrl = doc.getString("updateUrl").orEmpty().ifBlank { DEFAULT_UPDATE_URL },
                updateMessage = doc.getString("updateMessage").orEmpty(),
                forceUpdate = doc.getBoolean("forceUpdate") ?: false,
                broadcastId = doc.getString("broadcastId").orEmpty(),
                broadcastTitle = doc.getString("broadcastTitle").orEmpty(),
                broadcastMessage = doc.getString("broadcastMessage").orEmpty()
            )
        }.getOrNull()
    }

    suspend fun saveUpdateConfig(
        versionCode: Int,
        versionName: String,
        updateUrl: String,
        updateMessage: String,
        forceUpdate: Boolean
    ): Result<Unit> {
        if (!isFirebaseReady()) return Result.failure(IllegalStateException("Firebase غير جاهز حالياً"))
        return runCatching {
            val payload = mapOf(
                "latestVersionCode" to versionCode,
                "latestVersionName" to versionName.trim(),
                "updateUrl" to updateUrl.trim().ifBlank { DEFAULT_UPDATE_URL },
                "updateMessage" to updateMessage.trim(),
                "forceUpdate" to forceUpdate,
                "updatedAt" to System.currentTimeMillis()
            )
            FirebaseFirestore.getInstance()
                .collection("app_config")
                .document("global")
                .set(payload, SetOptions.merge())
                .await()
            Unit
        }
    }

    suspend fun clearUpdateConfig(): Result<Unit> {
        if (!isFirebaseReady()) return Result.failure(IllegalStateException("Firebase غير جاهز حالياً"))
        return runCatching {
            val payload = mapOf(
                "latestVersionCode" to 0,
                "latestVersionName" to "",
                "updateMessage" to "",
                "forceUpdate" to false,
                "updatedAt" to System.currentTimeMillis()
            )
            FirebaseFirestore.getInstance()
                .collection("app_config")
                .document("global")
                .set(payload, SetOptions.merge())
                .await()
            Unit
        }
    }

    suspend fun sendBroadcast(title: String, message: String): Result<String> {
        if (!isFirebaseReady()) return Result.failure(IllegalStateException("Firebase غير جاهز حالياً"))
        return runCatching {
            val id = System.currentTimeMillis().toString()
            val payload = mapOf(
                "broadcastId" to id,
                "broadcastTitle" to title.trim().ifBlank { "رسالة من المطور 💌" },
                "broadcastMessage" to message.trim(),
                "broadcastSentAt" to System.currentTimeMillis()
            )
            FirebaseFirestore.getInstance()
                .collection("app_config")
                .document("global")
                .set(payload, SetOptions.merge())
                .await()
            id
        }
    }

    suspend fun clearBroadcast(): Result<Unit> {
        if (!isFirebaseReady()) return Result.failure(IllegalStateException("Firebase غير جاهز حالياً"))
        return runCatching {
            val payload = mapOf(
                "broadcastId" to "",
                "broadcastTitle" to "",
                "broadcastMessage" to ""
            )
            FirebaseFirestore.getInstance()
                .collection("app_config")
                .document("global")
                .set(payload, SetOptions.merge())
                .await()
            Unit
        }
    }

    suspend fun getLastSeenBroadcastId(): String {
        return context.appConfigDataStore.data.map { it[lastSeenBroadcastKey].orEmpty() }.first()
    }

    suspend fun markBroadcastSeen(broadcastId: String) {
        context.appConfigDataStore.edit { prefs ->
            prefs[lastSeenBroadcastKey] = broadcastId
        }
    }
}
