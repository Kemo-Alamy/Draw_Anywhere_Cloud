package com.flyai.app.service

import android.accessibilityservice.AccessibilityService
import android.content.pm.ApplicationInfo
import android.graphics.Rect
import android.os.Bundle
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

/**
 * الخدمة اللي بتقرأ عناصر الشاشة الحقيقية (أزرار، خانات كتابة) وتقدر تدوس
 * عليها أو تكتب فيها - ده اللي بيخلي التنفيذ الفعلي ممكن (فتح تطبيق، دوسة
 * على زرار باسمه، كتابة في خانة باسمها) بدل التخمين بإحداثيات بكسل.
 *
 * ⚠️ لازم تتفعّل يدويًا من المستخدم في: الإعدادات > إمكانية الوصول > Fly AI
 * — ده قيد أمان من أندرويد نفسه، مفيش تطبيق يقدر يفعّلها لوحده من غير المستخدم.
 */
class FlyAccessibilityService : AccessibilityService() {

    companion object {
        var instance: FlyAccessibilityService? = null
            private set

        fun isConnected(): Boolean = instance != null
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // مش محتاجين نرد على كل حدث دلوقتي - المحرك بيقرأ الشجرة وقت التنفيذ مباشرة
    }

    override fun onInterrupt() {
        // قيد التطوير
    }

    override fun onDestroy() {
        super.onDestroy()
        if (instance == this) instance = null
    }

    /** بيدوّر على أول عنصر نصه أو وصفه قريب من targetText، في الشاشة الحالية. */
    fun findNodeByText(targetText: String): AccessibilityNodeInfo? {
        val root = rootInActiveWindow ?: return null
        return searchNode(root, targetText.trim())
    }

    private fun searchNode(node: AccessibilityNodeInfo, target: String): AccessibilityNodeInfo? {
        val text = node.text?.toString() ?: ""
        val desc = node.contentDescription?.toString() ?: ""
        if (target.isNotBlank() && (text.contains(target, true) || desc.contains(target, true))) {
            return node
        }
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            val found = searchNode(child, target)
            if (found != null) return found
        }
        return null
    }

    /** يدوس على العنصر لو قابل للدوس، أو على أقرب أب قابل للدوس ليه. */
    fun tapNode(node: AccessibilityNodeInfo): Boolean {
        var target: AccessibilityNodeInfo? = node
        var depth = 0
        while (target != null && !target.isClickable && depth < 6) {
            target = target.parent
            depth++
        }
        return target?.performAction(AccessibilityNodeInfo.ACTION_CLICK) ?: false
    }

    /** يكتب نص داخل خانة قابلة للتعديل. */
    fun typeIntoNode(node: AccessibilityNodeInfo, value: String): Boolean {
        var target: AccessibilityNodeInfo? = node
        var depth = 0
        while (target != null && !target.isEditable && depth < 6) {
            target = target.parent
            depth++
        }
        val editable = target ?: return false
        val args = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, value)
        }
        return editable.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
    }

    /** بيرجّع حدود العنصر على الشاشة (عشان نظهر نقطة الشبح فوقه بالظبط). */
    fun getNodeCenter(node: AccessibilityNodeInfo): Pair<Int, Int> {
        val rect = Rect()
        node.getBoundsInScreen(rect)
        return rect.centerX() to rect.centerY()
    }

    /** يدوّر على تطبيق مثبّت اسمه قريب من appName ويفتحه. */
    fun openApp(appName: String): Boolean {
        val pm = packageManager
        val apps = pm.getInstalledApplications(android.content.pm.PackageManager.GET_META_DATA)
        val normalizedTarget = appName.trim()

        val match = apps.firstOrNull { app: ApplicationInfo ->
            val label = pm.getApplicationLabel(app).toString()
            label.contains(normalizedTarget, true) || normalizedTarget.contains(label, true)
        } ?: return false

        val launchIntent = pm.getLaunchIntentForPackage(match.packageName) ?: return false
        launchIntent.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
        startActivity(launchIntent)
        return true
    }
}
