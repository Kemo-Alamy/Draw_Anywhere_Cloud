package com.shafra.app.feature.auth

import android.content.Context
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.shafra.app.R
import com.shafra.app.feature.dailyriddle.domain.UserProfile
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

private val Context.authDataStore by preferencesDataStore(name = "shafra_auth")

sealed class GoogleSignInResult {
    data class Success(val profile: UserProfile) : GoogleSignInResult()
    data object Cancelled : GoogleSignInResult()
    data class Error(val message: String) : GoogleSignInResult()
}

class AuthRepository(private val context: Context) {

    private val signedInKey = booleanPreferencesKey("signed_in")
    private val uidKey = stringPreferencesKey("uid")
    private val nameKey = stringPreferencesKey("display_name")
    private val emailKey = stringPreferencesKey("email")
    private val lockedKey = booleanPreferencesKey("profile_locked")
    private val avatarKey = stringPreferencesKey("avatar_base64")

    suspend fun currentUser(): UserProfile? {
        if (isFirebaseReady()) {
            val fbUser = FirebaseAuth.getInstance().currentUser
            if (fbUser != null) {
                val remote = fetchRemoteProfile(fbUser.uid)
                if (remote != null) {
                    val profile = UserProfile(
                        uid = fbUser.uid,
                        displayName = remote.first.ifBlank { fbUser.displayName ?: "لاعب شفرة" },
                        email = fbUser.email ?: "",
                        profileLocked = remote.second,
                        avatarBase64 = remote.third
                    )
                    saveSignedInUser(profile)
                    return profile
                }
            }
        }

        val prefs = context.authDataStore.data.map { it }.first()
        if (prefs[signedInKey] == true) {
            return UserProfile(
                uid = prefs[uidKey] ?: "local_player",
                displayName = prefs[nameKey] ?: "لاعب شفرة",
                email = prefs[emailKey] ?: "",
                profileLocked = prefs[lockedKey] ?: false,
                avatarBase64 = prefs[avatarKey]
            )
        }
        return null
    }

    suspend fun signInWithGoogle(activityContext: Context): GoogleSignInResult {
        return try {
            val credentialManager = CredentialManager.create(activityContext)
            val webClientId = activityContext.getString(R.string.default_web_client_id)

            val googleIdOption = GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(false)
                .setServerClientId(webClientId)
                .setAutoSelectEnabled(false)
                .build()

            val request = GetCredentialRequest.Builder()
                .addCredentialOption(googleIdOption)
                .build()

            val result = credentialManager.getCredential(
                request = request,
                context = activityContext
            )

            val googleCredential = GoogleIdTokenCredential.createFrom(result.credential.data)
            val idToken = googleCredential.idToken

            val firebaseCredential = GoogleAuthProvider.getCredential(idToken, null)
            val authResult = FirebaseAuth.getInstance()
                .signInWithCredential(firebaseCredential)
                .await()

            val user = authResult.user
                ?: return GoogleSignInResult.Error("تعذّر إتمام تسجيل الدخول عبر Firebase.")

            // Check Firestore: if user already locked their custom name before, keep it forever!
            val remote = fetchRemoteProfile(user.uid)
            val profile = if (remote != null && remote.second) {
                UserProfile(
                    uid = user.uid,
                    displayName = remote.first,
                    email = user.email ?: googleCredential.id,
                    profileLocked = true,
                    avatarBase64 = remote.third
                )
            } else {
                UserProfile(
                    uid = user.uid,
                    displayName = user.displayName ?: googleCredential.displayName ?: "",
                    email = user.email ?: googleCredential.id,
                    profileLocked = false,
                    avatarBase64 = remote?.third
                )
            }
            saveSignedInUser(profile)
            GoogleSignInResult.Success(profile)
        } catch (_: GetCredentialCancellationException) {
            GoogleSignInResult.Cancelled
        } catch (e: Exception) {
            GoogleSignInResult.Error(e.localizedMessage ?: "حصل خطأ أثناء تسجيل الدخول بـ Google.")
        }
    }

    suspend fun completeOneTimeProfileSetup(
        current: UserProfile,
        chosenName: String,
        avatarBase64: String?
    ): UserProfile {
        val finalName = chosenName.trim()
        val updated = current.copy(
            displayName = finalName,
            profileLocked = true,
            avatarBase64 = avatarBase64 ?: current.avatarBase64
        )
        saveSignedInUser(updated)
        if (isFirebaseReady()) {
            runCatching {
                val map = mutableMapOf<String, Any>(
                    "displayName" to updated.displayName,
                    "email" to updated.email,
                    "profileLocked" to true
                )
                if (!updated.avatarBase64.isNullOrBlank()) {
                    map["avatarBase64"] = updated.avatarBase64
                }
                FirebaseFirestore.getInstance()
                    .collection("users")
                    .document(updated.uid)
                    .set(map, SetOptions.merge())
                    .await()
            }
        }
        return updated
    }

    suspend fun updateDisplayName(current: UserProfile, newName: String): UserProfile {
        val cleaned = newName.trim()
        val updated = current.copy(displayName = cleaned, profileLocked = true)
        saveSignedInUser(updated)
        if (isFirebaseReady()) {
            runCatching {
                FirebaseFirestore.getInstance()
                    .collection("users")
                    .document(updated.uid)
                    .set(mapOf("displayName" to cleaned, "profileLocked" to true), SetOptions.merge())
                    .await()
            }
        }
        return updated
    }

    suspend fun updateAvatar(current: UserProfile, avatarBase64: String): UserProfile {
        val updated = current.copy(avatarBase64 = avatarBase64)
        saveSignedInUser(updated)
        if (isFirebaseReady()) {
            runCatching {
                FirebaseFirestore.getInstance()
                    .collection("users")
                    .document(updated.uid)
                    .set(mapOf("avatarBase64" to avatarBase64), SetOptions.merge())
                    .await()
            }
        }
        return updated
    }

    private suspend fun fetchRemoteProfile(uid: String): Triple<String, Boolean, String?>? {
        if (!isFirebaseReady()) return null
        return runCatching {
            val doc = FirebaseFirestore.getInstance()
                .collection("users")
                .document(uid)
                .get()
                .await()
            if (!doc.exists()) return null
            val name = doc.getString("displayName").orEmpty()
            val locked = doc.getBoolean("profileLocked") ?: false
            val avatar = doc.getString("avatarBase64")
            Triple(name, locked, avatar)
        }.getOrNull()
    }

    suspend fun saveSignedInUser(profile: UserProfile) {
        context.authDataStore.edit { prefs ->
            prefs[signedInKey] = true
            prefs[uidKey] = profile.uid
            prefs[nameKey] = profile.displayName
            prefs[emailKey] = profile.email
            prefs[lockedKey] = profile.profileLocked
            if (profile.avatarBase64 != null) {
                prefs[avatarKey] = profile.avatarBase64
            }
        }
    }

    suspend fun signOut() {
        if (isFirebaseReady()) {
            FirebaseAuth.getInstance().signOut()
        }
        context.authDataStore.edit { it.clear() }
    }

    fun isFirebaseReady(): Boolean {
        return try {
            FirebaseApp.getApps(context).isNotEmpty()
        } catch (_: Exception) {
            false
        }
    }
}
