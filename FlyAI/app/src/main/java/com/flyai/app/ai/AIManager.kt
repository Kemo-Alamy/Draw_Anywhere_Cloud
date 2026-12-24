package com.flyai.app.ai

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.net.SocketTimeoutException
import java.net.UnknownHostException

/**
 * بياخد كل المزودين اللي معاهم مفتاح API شغال، يسأل كل واحد فيهم بالتوازي
 * في سكوب منفصل عن استدعاء الدالة نفسها، عشان نرجّع أول رد ناجح فورًا
 * من غير ما نستنى أبطأ موديل يخلص (حتى لو فشل أو اتأخر).
 *
 * لو موديل واحد وقع ومعاه موديل تاني شغال، مفيش أي رسالة خطأ بتظهر للمستخدم
 * أصلاً — بيكمل على الناجح بصمت. الرسالة بتظهر بس لو **كل** الموديلات المتاحة فشلت.
 */
class AIManager(allProviders: List<AIProvider>) {

    private val providers = allProviders.filter { it.isConfigured() }
    private val raceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val configuredProviderNames: List<String>
        get() = providers.map { it.name }

    // تعليمة ثابتة قبل كل سؤال: رد مختصر وواضح مناسب للصوت (مش مقال طويل)،
    // وده كمان بيخلي الرد يوصل ويتقال بصوته أسرع فعليًا
    private val voiceSystemPrefix =
        "جاوب بإيجاز ووضوح بالعربي المصري، في جملتين أو تلاتة بالكتير، لأن الرد " +
            "ده هيتقال بصوت مش هيتقرا. لو السؤال محتاج معلومة حالية أو حقيقة، دور " +
            "عليها كويس وجاوب بدقة. السؤال: "

    /**
     * voiceStyle=true (الافتراضي): بيضيف تعليمة "رد مختصر مناسب للصوت" قبل السؤال.
     * voiceStyle=false: يبعت النص زي ما هو من غير إضافة - ده اللي TaskPlanner
     * بيستخدمه، عشان تعليمة "جاوب بإيجاز بالصوت" متتصدمش مع تعليمات تنسيق الـ JSON.
     */
    suspend fun fastestAnswer(rawPrompt: String, timeoutMs: Long = 20_000, voiceStyle: Boolean = true): AIResult {
        val prompt = if (voiceStyle) voiceSystemPrefix + rawPrompt else rawPrompt
        if (providers.isEmpty()) {
            return AIResult(
                providerName = "none",
                text = "مفيش ولا موديل متظبط بمفتاح API دلوقتي. افتح الإعدادات وحط مفتاح Gemini أو DeepSeek.",
                latencyMs = 0,
                success = false
            )
        }

        val winner = CompletableDeferred<AIResult>()
        val failures = mutableListOf<Pair<String, String>>() // (اسم الموديل، سبب الفشل بالعربي)
        val lock = Any()

        providers.forEach { provider ->
            raceScope.launch {
                val start = System.currentTimeMillis()
                try {
                    val text = provider.ask(prompt)
                    winner.complete(AIResult(provider.name, text, System.currentTimeMillis() - start, true))
                } catch (e: Exception) {
                    val reason = friendlyErrorReason(e)
                    synchronized(lock) {
                        failures.add(provider.name to reason)
                        // كل الموديلات فشلت ومفيش رد ناجح -> نرجّع رسالة واضحة فيها كل الأسباب
                        if (failures.size == providers.size && !winner.isCompleted) {
                            val details = failures.joinToString("\n") { (name, why) -> "• $name: $why" }
                            winner.complete(
                                AIResult(
                                    providerName = "none",
                                    text = "كل الموديلات المتاحة فشلت في الرد:\n$details",
                                    latencyMs = System.currentTimeMillis() - start,
                                    success = false
                                )
                            )
                        }
                    }
                }
            }
        }

        return withTimeoutOrNull(timeoutMs) { winner.await() }
            ?: AIResult("timeout", "محصلش رد من ولا موديل خلال الوقت المحدد، جرب تاني", timeoutMs, false)
    }

    /** يقفل الطلبات الجارية لما نستبدل AIManager بواحد جديد (بعد حفظ مفاتيح جديدة مثلاً). */
    fun shutdown() {
        raceScope.cancel()
    }

    private fun friendlyErrorReason(e: Exception): String = when (e) {
        is UnknownHostException -> "تعذر الوصول للإنترنت (تأكد من الشبكة أو إن السيرفر مش محظور عندك)"
        is SocketTimeoutException -> "الاتصال اتأخر جدًا، جرب تاني"
        else -> {
            val msg = e.message ?: ""
            when {
                msg.contains("401") || msg.contains("403") -> "المفتاح غلط أو منتهي، راجعه من الإعدادات"
                msg.contains("429") -> "تجاوزت الحد المسموح من الطلبات دلوقتي، جرب بعد شوية"
                msg.isNotBlank() -> msg
                else -> "خطأ غير معروف"
            }
        }
    }
}
