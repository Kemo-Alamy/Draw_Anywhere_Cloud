package com.shafra.app.core.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

private val Context.soundDataStore by preferencesDataStore(name = "shafra_sound_prefs")

class ShafraSoundPlayer(private val context: Context) {

    private val enabledKey = booleanPreferencesKey("sound_enabled")
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    @Volatile
    private var cachedEnabled: Boolean = true

    init {
        scope.launch {
            cachedEnabled = isSoundEnabledFlow().first()
        }
    }

    fun isSoundEnabledFlow(): Flow<Boolean> {
        return context.soundDataStore.data.map { prefs -> prefs[enabledKey] ?: true }
    }

    suspend fun setSoundEnabled(enabled: Boolean) {
        cachedEnabled = enabled
        context.soundDataStore.edit { prefs -> prefs[enabledKey] = enabled }
    }

    fun playWheelTick() {
        if (!cachedEnabled) return
        playToneSequence(listOf(ToneNote(freqHz = 760.0, durationMs = 26, volume = 0.28f)))
    }

    fun playWheelWin() {
        if (!cachedEnabled) return
        playToneSequence(
            listOf(
                ToneNote(523.25, 90, 0.35f),
                ToneNote(659.25, 90, 0.38f),
                ToneNote(783.99, 110, 0.40f),
                ToneNote(1046.50, 220, 0.45f)
            )
        )
    }

    fun playCorrect() {
        if (!cachedEnabled) return
        playToneSequence(
            listOf(
                ToneNote(587.33, 95, 0.40f),
                ToneNote(739.99, 95, 0.42f),
                ToneNote(880.00, 110, 0.45f),
                ToneNote(1174.66, 260, 0.50f)
            )
        )
    }

    fun playWrong() {
        if (!cachedEnabled) return
        playToneSequence(
            listOf(
                ToneNote(260.0, 130, 0.38f),
                ToneNote(195.0, 190, 0.40f)
            )
        )
    }

    fun playHint() {
        if (!cachedEnabled) return
        playToneSequence(
            listOf(
                ToneNote(698.46, 80, 0.32f),
                ToneNote(932.33, 80, 0.35f),
                ToneNote(1396.91, 200, 0.40f)
            )
        )
    }

    private data class ToneNote(
        val freqHz: Double,
        val durationMs: Int,
        val volume: Float
    )

    private fun playToneSequence(notes: List<ToneNote>) {
        scope.launch {
            runCatching {
                val sampleRate = 22050
                val totalSamples = notes.sumOf { (sampleRate * it.durationMs) / 1000 }
                if (totalSamples <= 0) return@runCatching
                val pcm = ShortArray(totalSamples)
                var offset = 0
                for (note in notes) {
                    val count = (sampleRate * note.durationMs) / 1000
                    for (i in 0 until count) {
                        val t = i.toDouble() / sampleRate
                        val progress = i.toDouble() / count.coerceAtLeast(1)
                        val attack = (i / 180.0).coerceAtMost(1.0)
                        val decay = exp(-progress * 3.2)
                        val sample = sin(2.0 * PI * note.freqHz * t) * attack * decay * note.volume
                        val value = (sample * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                        if (offset + i < pcm.size) {
                            pcm[offset + i] = value.toShort()
                        }
                    }
                    offset += count
                }
                val track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(pcm.size * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()
                track.write(pcm, 0, pcm.size)
                track.play()
                val sleepMs = notes.sumOf { it.durationMs }.toLong() + 140L
                Thread.sleep(sleepMs)
                track.stop()
                track.release()
            }
        }
    }
}
