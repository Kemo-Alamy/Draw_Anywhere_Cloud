package com.flyai.app.voice

import android.content.Context
import android.content.Intent
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import java.util.Locale

/**
 * بيلف على الاستماع (Speech-to-Text) والرد الصوتي (Text-to-Speech) في مكان واحد.
 */
class VoiceManager(private val context: Context) {

    private var speechRecognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false

    init {
        tts = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val arabicResult = tts?.setLanguage(Locale("ar"))
                // لو صوت العربي مش متثبت على الجهاز، نرجع للإنجليزي بدل ما نفضل ساكتين
                if (arabicResult == TextToSpeech.LANG_MISSING_DATA ||
                    arabicResult == TextToSpeech.LANG_NOT_SUPPORTED
                ) {
                    tts?.setLanguage(Locale.US)
                }
                tts?.setSpeechRate(1.0f)
                tts?.setPitch(1.0f)
                ttsReady = true
            }
        }
    }

    /**
     * يبدأ الاستماع. onPartial بيتنادى بالنص وهو لسه بيتكلم (قبل ما يخلص)،
     * onResult بالنص النهائي بعد ما يخلص، onError لو حصل مشكلة.
     */
    fun startListening(
        onPartial: (String) -> Unit = {},
        onResult: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            onError("التعرف على الصوت مش متاح على الجهاز ده")
            return
        }

        speechRecognizer?.destroy()
        speechRecognizer = SpeechRecognizer.createSpeechRecognizer(context).apply {
            setRecognitionListener(object : RecognitionListener {
                override fun onResults(results: android.os.Bundle?) {
                    val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val text = matches?.firstOrNull()
                    if (text.isNullOrBlank()) {
                        onError("معرفتش أسمع كلام واضح")
                    } else {
                        onResult(text)
                    }
                }

                override fun onError(error: Int) {
                    onError("خطأ في الاستماع (كود $error)")
                }

                override fun onReadyForSpeech(params: android.os.Bundle?) {}
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {}
                override fun onPartialResults(partialResults: android.os.Bundle?) {
                    val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val text = matches?.firstOrNull()
                    if (!text.isNullOrBlank()) onPartial(text)
                }
                override fun onEvent(eventType: Int, params: android.os.Bundle?) {}
            })
        }

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ar-EG")
            // لازم نفعّلها عشان نقدر نقسم المهام ونبدأ ننفذ وهو لسه بيتكلم
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        }

        speechRecognizer?.startListening(intent)
    }

    fun stopListening() {
        speechRecognizer?.stopListening()
    }

    /**
     * interrupt=true (الافتراضي): يقطع أي كلام شغال ويبدأ يقول الجملة دي فورًا.
     * interrupt=false: يضيفها في الآخر بعد ما يخلص اللي قبلها - يُستخدم لما
     * بننفذ خطوات متتالية (افتح كروم، ابحث، افتحها) عشان كل رد يتقال كامل
     * قبل ما اللي بعده يبدأ.
     */
    fun speak(text: String, interrupt: Boolean = true) {
        if (ttsReady) {
            val mode = if (interrupt) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
            tts?.speak(text, mode, null, "fly_ai_utterance")
        }
    }

    /** يقطع أي كلام شغّال دلوقتي فورًا - يُستخدم لما المستخدم يدوس على الأيقونة يقاطع بيها. */
    fun stopSpeaking() {
        tts?.stop()
    }

    fun release() {
        speechRecognizer?.destroy()
        tts?.stop()
        tts?.shutdown()
    }
}
