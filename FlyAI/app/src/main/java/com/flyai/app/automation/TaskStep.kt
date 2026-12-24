package com.flyai.app.automation

/**
 * خطوة واحدة من خطة التنفيذ. الموديل بيرجّع قائمة من الخطوات دي كـ JSON،
 * وإحنا بننفذها واحدة واحدة فعليًا على الشاشة.
 */
sealed class TaskStep {
    data class OpenApp(val appName: String) : TaskStep()
    data class TapText(val targetText: String) : TaskStep()
    data class TypeText(val fieldHint: String, val value: String) : TaskStep()
    data class Wait(val ms: Long) : TaskStep()
}
