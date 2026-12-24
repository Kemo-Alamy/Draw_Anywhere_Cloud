package com.flyai.app.automation

import kotlin.math.abs

/**
 * بيقسم جملة مركبة ("افتح كروم وابحث عن كذا وافتحها وشوف الحصص") لخطوات
 * منفصلة، بالبحث عن بداية كل فعل جديد. بيشتغل على النص وهو لسه بيتزاد
 * (partial results) عشان نقدر ننفذ أول خطوة قبل ما يخلص الجملة كلها.
 *
 * ⚠️ ده تخمين لغوي (heuristic) مبني على كلمات شائعة، مش فهم نحوي حقيقي -
 * هيحتاج ضبط بعد تجربته على جمل حقيقية من المستخدم.
 *
 * مهم: المطابقة لازم تبقى على بداية كلمة فعلية (أول الجملة، بعد مسافة،
 * أو بعد "و" متصلة ببداية كلمة) - مش أي مكان جوه أي كلمة. غير كده كل جملة
 * عادية كانت بتتقسم لعشرات القطع الوهمية وتبعت نداءات كتير جدًا للموديل
 * من غير داعي (وده اللي كان بيخلّص حد الطلبات المجاني بسرعة).
 */
object ClauseSplitter {

    private val triggerWords = listOf(
        "افتح", "ابحث", "دوس", "اضغط", "اكتب", "ابعت", "ارسل",
        "روح", "ادخل", "اقفل", "امسح", "شغل", "حط", "سجل دخول"
    )

    fun split(text: String): List<String> {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return emptyList()

        val splitPoints = sortedSetOf(0)
        triggerWords.forEach { trigger ->
            var searchFrom = 1 // نتجاهل أول حرف عشان منقسمش بداية الجملة نفسها
            while (true) {
                val idx = trimmed.indexOf(trigger, searchFrom)
                if (idx == -1) break
                if (isWordStart(trimmed, idx) && splitPoints.none { abs(it - idx) < 3 }) {
                    splitPoints.add(idx)
                }
                searchFrom = idx + trigger.length
            }
        }

        val points = splitPoints.toList().sorted()
        val clauses = mutableListOf<String>()
        for (i in points.indices) {
            val start = points[i]
            val end = if (i + 1 < points.size) points[i + 1] else trimmed.length
            val clause = trimmed.substring(start, end).trim().trim('و', ' ')
            if (clause.isNotBlank()) clauses.add(clause)
        }
        return clauses
    }

    /** بيتأكد إن المطابقة فعلاً بداية كلمة (مش جوه كلمة تانية بالصدفة). */
    private fun isWordStart(text: String, idx: Int): Boolean {
        if (idx == 0) return true
        val before = text[idx - 1]
        if (before == ' ') return true
        // الحالة المتصلة: "و" ملتصقة ببداية الفعل ("وافتح")، وهي نفسها لازم
        // تبقى بداية كلمة (بعد مسافة أو أول النص)
        if (before == 'و') {
            return idx - 1 == 0 || text[idx - 2] == ' '
        }
        return false
    }
}
