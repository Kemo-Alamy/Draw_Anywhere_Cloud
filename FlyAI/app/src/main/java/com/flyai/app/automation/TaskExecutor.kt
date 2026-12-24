package com.flyai.app.automation

import android.content.Context
import com.flyai.app.ai.AIManager
import com.flyai.app.service.FlyAccessibilityService
import com.flyai.app.voice.VoiceManager
import kotlinx.coroutines.delay

/**
 * بياخد أمر المستخدم زي ما هو (ممكن يكون فيه باسورد حقيقي جواه)، بيحجب أي
 * حاجة حساسة قبل ما يبعت أي حرف لموديل الذكاء الاصطناعي، بيطلب خطة تنفيذ،
 * وبعد كده بينفذها فعليًا على الشاشة خطوة بخطوة مع إظهار نقطة الشبح.
 */
class TaskExecutor(
    private val context: Context,
    private val aiManager: AIManager,
    private val voiceManager: VoiceManager
) {
    private val ghostOverlay = GhostCursorOverlay(context)

    /**
     * يرجّع null لو الأمر مش تنفيذي خالص (سؤال عادي) - يبقى لازم اللي بينادي
     * الدالة دي يرجع يسأل AIManager.fastestAnswer() عادي بدالها.
     */
    suspend fun run(rawInstruction: String): String? {
        val redaction = SensitiveTextRedactor.redact(rawInstruction)
        val steps = TaskPlanner.plan(redaction.redactedText, aiManager)

        if (steps.isEmpty()) return null

        val service = FlyAccessibilityService.instance ?: return "خدمة إمكانية الوصول اتقفلت فجأة، جرب تفعّلها تاني."

        for (step in steps) {
            when (step) {
                is TaskStep.OpenApp -> {
                    val opened = service.openApp(step.appName)
                    if (!opened) return "معرفتش ألاقي تطبيق اسمه \"${step.appName}\" على الموبايل."
                }

                is TaskStep.TapText -> {
                    val node = service.findNodeByText(step.targetText)
                        ?: return "معرفتش ألاقي حاجة اسمها \"${step.targetText}\" على الشاشة دلوقتي."
                    val (cx, cy) = service.getNodeCenter(node)
                    ghostOverlay.showAt(cx, cy)
                    delay(200)
                    val tapped = service.tapNode(node)
                    if (!tapped) return "لقيت \"${step.targetText}\" بس معرفتش أدوس عليه."
                }

                is TaskStep.TypeText -> {
                    val node = service.findNodeByText(step.fieldHint)
                        ?: return "معرفتش ألاقي خانة \"${step.fieldHint}\" على الشاشة دلوقتي."
                    val (cx, cy) = service.getNodeCenter(node)
                    ghostOverlay.showAt(cx, cy)
                    // القيمة الحقيقية (زي الباسورد) بترجع هنا بس، وقت الكتابة الفعلية على
                    // الشاشة - ومتتبعتش لأي سيرفر في أي خطوة قبل كده
                    val realValue = SensitiveTextRedactor.restore(step.value, redaction.secrets)
                    val typed = service.typeIntoNode(node, realValue)
                    if (!typed) return "لقيت \"${step.fieldHint}\" بس معرفتش أكتب فيها."
                }

                is TaskStep.Wait -> delay(step.ms)
            }
        }

        return "تم تنفيذ الأمر."
    }
}
