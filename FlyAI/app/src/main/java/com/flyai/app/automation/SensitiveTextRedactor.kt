package com.flyai.app.automation

/**
 * بيدوّر في نص الأمر على أي حاجة شكلها باسورد/كلمة سر، ويشيلها محليًا
 * قبل ما أي جزء من النص يتبعت لموديل ذكاء اصطناعي على الإنترنت.
 *
 * بيرجّع نسخة من النص فيها "[SECRET_0]"، "[SECRET_1]"... بدل القيم الحقيقية،
 * مع خريطة تربط كل عنصر مؤقت بالقيمة الحقيقية بتاعته - عشان لما ننفذ خطوة
 * "اكتب [SECRET_0]" فعليًا على الشاشة، نجيب القيمة الحقيقية من الخريطة دي
 * (اللي بتفضل على الموبايل بس ومتتبعتش لحتة تانية خالص).
 */
object SensitiveTextRedactor {

    // كلمات بتدل على إن اللي بعدها قيمة حساسة (باسورد/كلمة سر/بن كود)
    private val triggerWords = listOf("باسورد", "الباسورد", "كلمة السر", "كلمة المرور", "password", "pin", "الرقم السري")

    data class RedactionResult(
        val redactedText: String,
        val secrets: Map<String, String> // "[SECRET_0]" -> القيمة الحقيقية
    )

    // كلمات بتدل على أمر تنفيذي (مش سؤال عادي) - فحص محلي سريع من غير ما نبعت
    // أي حاجة للإنترنت أصلاً، عشان السؤال العادي يوصله رد بسرعة من غير استدعاء زيادة
    private val actionWords = listOf(
        "افتح", "سجل دخول", "ابعت", "ارسل", "دوس", "اضغط", "اكتب", "اقفل",
        "امسح", "شغل", "حط", "دخول", "open", "tap", "click", "send", "type", "login"
    )

    fun looksLikeActionCommand(text: String): Boolean =
        actionWords.any { text.contains(it, ignoreCase = true) }

    fun redact(original: String): RedactionResult {
        val words = original.trim().split(Regex("\\s+")).toMutableList()
        val secrets = mutableMapOf<String, String>()
        var secretIndex = 0

        var i = 0
        while (i < words.size) {
            val wordNormalized = words[i].trim(':', '،', ',', '؟', '?')
            if (triggerWords.any { wordNormalized.contains(it, ignoreCase = true) }) {
                // أقرب كلمة/كلمتين بعد كلمة "باسورد" غالبًا هي القيمة نفسها
                val valueIndex = i + 1
                if (valueIndex < words.size) {
                    val placeholder = "[SECRET_$secretIndex]"
                    secrets[placeholder] = words[valueIndex]
                    words[valueIndex] = placeholder
                    secretIndex++
                    i = valueIndex
                }
            }
            i++
        }

        return RedactionResult(words.joinToString(" "), secrets)
    }

    /** يرجّع القيم الحقيقية مكان العناصر المؤقتة - يُستخدم وقت التنفيذ الفعلي بس، أبدًا قبل الإرسال لأي موديل. */
    fun restore(text: String, secrets: Map<String, String>): String {
        var result = text
        secrets.forEach { (placeholder, real) -> result = result.replace(placeholder, real) }
        return result
    }
}
