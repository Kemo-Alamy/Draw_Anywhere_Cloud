package com.shafra.app.feature.rooms

import android.content.Context
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import android.util.Base64
import com.google.firebase.FirebaseApp
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.io.File

data class VoiceClip(
    val id: String,
    val senderUid: String,
    val senderName: String,
    val audioBase64: String,
    val createdAt: Long
)

class RoomVoiceHelper(private val context: Context) {

    private var recorder: MediaRecorder? = null
    private var recordingFile: File? = null
    private var mediaPlayer: MediaPlayer? = null

    private fun isFirebaseReady(): Boolean {
        return try {
            FirebaseApp.getApps(context).isNotEmpty()
        } catch (_: Exception) {
            false
        }
    }

    fun startRecording(): Boolean {
        stopRecordingInternal(delete = true)
        return runCatching {
            val outFile = File(context.cacheDir, "shafra_voice_${System.currentTimeMillis()}.m4a")
            val r = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            r.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioSamplingRate(16000)
                setAudioEncodingBitRate(24000)
                setMaxDuration(12_000)
                setOutputFile(outFile.absolutePath)
                prepare()
                start()
            }
            recorder = r
            recordingFile = outFile
            true
        }.getOrElse {
            stopRecordingInternal(delete = true)
            false
        }
    }

    fun stopAndEncode(): String? {
        val file = recordingFile
        val r = recorder
        recorder = null
        recordingFile = null
        runCatching {
            r?.stop()
        }
        runCatching {
            r?.release()
        }
        if (file == null || !file.exists() || file.length() < 300L) {
            runCatching { file?.delete() }
            return null
        }
        return runCatching {
            val bytes = file.readBytes()
            file.delete()
            // Guard Firestore 1MB doc limit cleanly
            if (bytes.size > 220_000) return@runCatching null
            Base64.encodeToString(bytes, Base64.NO_WRAP)
        }.getOrNull()
    }

    fun cancelRecording() {
        stopRecordingInternal(delete = true)
    }

    private fun stopRecordingInternal(delete: Boolean) {
        runCatching { recorder?.stop() }
        runCatching { recorder?.release() }
        recorder = null
        if (delete) {
            runCatching { recordingFile?.delete() }
        }
        recordingFile = null
    }

    suspend fun sendVoiceClip(roomCode: String, senderUid: String, senderName: String, audioBase64: String): Result<Unit> {
        if (!isFirebaseReady()) return Result.failure(IllegalStateException("Firebase غير جاهز"))
        return runCatching {
            val now = System.currentTimeMillis()
            val ref = FirebaseFirestore.getInstance()
                .collection("rooms")
                .document(roomCode.uppercase())
                .collection("voice")
            ref.add(
                mapOf(
                    "senderUid" to senderUid,
                    "senderName" to senderName,
                    "audioBase64" to audioBase64,
                    "createdAt" to now
                )
            ).await()
            Unit
        }
    }

    fun observeIncomingVoiceClips(roomCode: String, joinedAtMs: Long): Flow<VoiceClip> = callbackFlow {
        if (!isFirebaseReady() || roomCode.isBlank()) {
            close()
            return@callbackFlow
        }
        val listener = FirebaseFirestore.getInstance()
            .collection("rooms")
            .document(roomCode.uppercase())
            .collection("voice")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(5)
            .addSnapshotListener { snap, error ->
                if (error != null || snap == null) return@addSnapshotListener
                for (doc in snap.documents) {
                    val ts = doc.getLong("createdAt") ?: 0L
                    if (ts < joinedAtMs) continue
                    val b64 = doc.getString("audioBase64").orEmpty()
                    if (b64.isBlank()) continue
                    trySend(
                        VoiceClip(
                            id = doc.id,
                            senderUid = doc.getString("senderUid").orEmpty(),
                            senderName = doc.getString("senderName").orEmpty(),
                            audioBase64 = b64,
                            createdAt = ts
                        )
                    )
                }
            }
        awaitClose { listener.remove() }
    }

    fun playVoiceClip(audioBase64: String, onFinished: () -> Unit = {}) {
        runCatching {
            val bytes = Base64.decode(audioBase64, Base64.NO_WRAP)
            val tmp = File(context.cacheDir, "shafra_play_${System.currentTimeMillis()}.m4a")
            tmp.writeBytes(bytes)
            mediaPlayer?.release()
            mediaPlayer = MediaPlayer().apply {
                setDataSource(tmp.absolutePath)
                setOnCompletionListener {
                    it.release()
                    tmp.delete()
                    onFinished()
                }
                setOnErrorListener { mp, _, _ ->
                    mp.release()
                    tmp.delete()
                    onFinished()
                    true
                }
                prepare()
                start()
            }
        }.onFailure {
            onFinished()
        }
    }

    fun release() {
        stopRecordingInternal(delete = true)
        runCatching { mediaPlayer?.release() }
        mediaPlayer = null
    }
}
