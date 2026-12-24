package com.flyai.app.automation

import com.flyai.app.ai.AIManager
import org.json.JSONArray

/**
 * بيبعت النص المحجوب (من غير باسوردات حقيقية) للموديل، وبيطلب منه يرجّع
 * خطة تنفيذ بصيغة JSON بس - من غير أي كلام زيادة - وبيحوّلها لقايمة TaskStep.
 */
object TaskPlanner {

    private val SYSTEM_PROMPT = """
        إنت محرك تخطيط لتطبيق أتمتة على أندرويد. حوّل أمر المستخدم إلى خطة تنفيذ
        JSON فقط - من غير أي شرح أو نص زيادة قبلها أو بعدها، ومن غير ```.

        مهم جدًا: لو أمر المستخدم مجرد سؤال عادي أو كلام مش طالب فيه فتح/دوسة/
        كتابة على الشاشة (زي "إيه حالة الطقس" أو "احكيلي نكتة")، رجّع array فاضي []
        بالظبط - متحاولش تخترع خطوات له.

        كل خطوة Object فيه "action" وبعدها بارامتراتها:
        - {"action":"open_app","app_name":"اسم التطبيق زي ما المستخدم قاله"}
        - {"action":"tap_text","target_text":"النص الظاهر على الزرار/العنصر اللي هيتدوس عليه"}
        - {"action":"type_text","field_hint":"وصف الخانة (زي: اسم المستخدم، كلمة المرور، الرسالة)","value":"القيمة اللي هتتكتب - لو القيمة فيها [SECRET_N] سيبها زي ما هي بالظبط، متخترعش قيمة بدالها"}
        - {"action":"wait","ms":800}

        رجّع array واحد بس. متضيفش أي action مش موجود فوق. متخترعش تفاصيل مش
        موجودة في أمر المستخدم.

        أمر المستخدم: 
    """.trimIndent()

    suspend fun plan(redactedInstruction: String, aiManager: AIManager): List<TaskStep> {
        val result = aiManager.fastestAnswer(SYSTEM_PROMPT + redactedInstruction, voiceStyle = false)
        if (!result.success) return emptyList()
        return parseSteps(extractJsonArray(result.text))
    }

    /** الموديل أحيانًا بيحط JSON جوه ```json ... ``` رغم التعليمات - نشيلها لو موجودة. */
    private fun extractJsonArray(raw: String): String {
        val start = raw.indexOf('[')
        val end = raw.lastIndexOf(']')
        return if (start != -1 && end != -1 && end > start) raw.substring(start, end + 1) else "[]"
    }

    private fun parseSteps(json: String): List<TaskStep> {
        val steps = mutableListOf<TaskStep>()
        try {
            val array = JSONArray(json)
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                when (obj.optString("action")) {
                    "open_app" -> steps.add(TaskStep.OpenApp(obj.optString("app_name")))
                    "tap_text" -> steps.add(TaskStep.TapText(obj.optString("target_text")))
                    "type_text" -> steps.add(
                        TaskStep.TypeText(obj.optString("field_hint"), obj.optString("value"))
                    )
                    "wait" -> steps.add(TaskStep.Wait(obj.optLong("ms", 800)))
                }
            }
        } catch (_: Exception) {
            // الموديل رجّع حاجة مش JSON سليم - نرجّع قايمة فاضية بدل ما نكسر التطبيق
        }
        return steps
    }
}
