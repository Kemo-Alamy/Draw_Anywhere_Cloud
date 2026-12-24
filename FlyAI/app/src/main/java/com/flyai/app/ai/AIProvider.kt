package com.flyai.app.ai

/**
 * واجهة موحّدة لأي مزود نموذج ذكاء اصطناعي (Gemini, DeepSeek, OpenAI...).
 * أي موديل جديد عايز تضيفه، يكفي إنك تعمل class بيطبّق الواجهة دي.
 */
interface AIProvider {
    val name: String

    /**
     * يبعت الـ prompt للموديل ويرجّع الرد كنص.
     * لازم ترمي Exception لو حصل خطأ (شبكة، مفتاح غلط، إلخ) عشان AIManager يتعامل معاها.
     */
    suspend fun ask(prompt: String): String

    /** هل المزود ده عنده مفتاح API متظبط فعلاً ولا لأ */
    fun isConfigured(): Boolean
}

data class AIResult(
    val providerName: String,
    val text: String,
    val latencyMs: Long,
    val success: Boolean
)
