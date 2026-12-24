package com.flyai.app.data

import android.content.Context

/**
 * بيخزّن مفاتيح الـ API اللي المستخدم بيحطها بنفسه من شاشة الإعدادات،
 * عشان يقدر يغيّرها من غير ما يعمل build جديد للتطبيق.
 */
object ApiKeyStore {
    private const val PREFS = "fly_ai_prefs"
    private const val KEY_GEMINI = "key_gemini"
    private const val KEY_DEEPSEEK = "key_deepseek"
    private const val KEY_OPENAI = "key_openai"

    fun getGemini(context: Context): String = prefs(context).getString(KEY_GEMINI, "") ?: ""
    fun getDeepSeek(context: Context): String = prefs(context).getString(KEY_DEEPSEEK, "") ?: ""
    fun getOpenAI(context: Context): String = prefs(context).getString(KEY_OPENAI, "") ?: ""

    fun save(context: Context, gemini: String, deepseek: String, openai: String) {
        prefs(context).edit()
            .putString(KEY_GEMINI, gemini.trim())
            .putString(KEY_DEEPSEEK, deepseek.trim())
            .putString(KEY_OPENAI, openai.trim())
            .apply()
    }

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
