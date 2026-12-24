package com.flyai.app

import android.app.Application
import com.flyai.app.ai.AIManager
import com.flyai.app.ai.DeepSeekProvider
import com.flyai.app.ai.GeminiProvider
import com.flyai.app.ai.OpenAIProvider
import com.flyai.app.data.ApiKeyStore
import com.flyai.app.voice.VoiceManager

class FlyAIApp : Application() {

    lateinit var aiManager: AIManager
        private set

    // نسخة واحدة من الصوت يشتركها كل التطبيق (الأيقونة العائمة + شاشة الشات)،
    // عشان لو المستخدم دوس على الأيقونة وهو لسه بيسمع رد، يتقطع الرد فورًا
    // ويبدأ يسمع الأمر الجديد - بدل ما يبقى كل واحد فيهم له صوت منفصل.
    val voiceManager: VoiceManager by lazy { VoiceManager(this) }

    override fun onCreate() {
        super.onCreate()
        rebuildAIManager()
    }

    /**
     * بيبني AIManager من جديد بالمفاتيح الحالية.
     * الأولوية لمفاتيح شاشة الإعدادات (اللي المستخدم حطها بنفسه على الموبايل)،
     * ولو فاضية بيرجع لمفاتيح BuildConfig (اللي جاية من local.properties أو GitHub Secrets).
     * بتتنادى تاني أول ما المستخدم يحفظ مفاتيح جديدة من شاشة الإعدادات.
     */
    fun rebuildAIManager() {
        if (::aiManager.isInitialized) {
            aiManager.shutdown()
        }
        val gemini = ApiKeyStore.getGemini(this).ifBlank { BuildConfig.GEMINI_API_KEY }
        val deepseek = ApiKeyStore.getDeepSeek(this).ifBlank { BuildConfig.DEEPSEEK_API_KEY }
        val openai = ApiKeyStore.getOpenAI(this).ifBlank { BuildConfig.OPENAI_API_KEY }

        aiManager = AIManager(
            listOf(
                GeminiProvider(gemini),
                DeepSeekProvider(deepseek),
                OpenAIProvider(openai),
            )
        )
    }
}
