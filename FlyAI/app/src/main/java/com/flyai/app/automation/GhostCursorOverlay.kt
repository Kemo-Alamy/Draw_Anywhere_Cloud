package com.flyai.app.automation

import android.content.Context
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import com.flyai.app.R

/**
 * نقطة "شبح" بتظهر فجأة فوق أي زرار/خانة بيتم التعامل معها دلوقتي، وتختفي
 * تلقائيًا بعد نص ثانية - عشان المستخدم يشوف فعليًا هو بيدوس فين، من غير
 * ما يبقى فيه مؤشر ثابت بيتحرك باستمرار على الشاشة.
 */
class GhostCursorOverlay(private val context: Context) {

    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val mainHandler = Handler(Looper.getMainLooper())
    private var currentView: View? = null

    fun showAt(centerX: Int, centerY: Int, durationMs: Long = 500) {
        mainHandler.post {
            removeCurrent()

            val dot = FrameLayout(context).apply {
                setBackgroundResource(R.drawable.ghost_cursor_dot)
            }

            val size = 56
            val params = WindowManager.LayoutParams(
                size, size,
                overlayType(),
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.START
                x = centerX - size / 2
                y = centerY - size / 2
            }

            try {
                windowManager.addView(dot, params)
                currentView = dot

                dot.alpha = 0f
                dot.scaleX = 0.5f
                dot.scaleY = 0.5f
                dot.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(120).start()

                mainHandler.postDelayed({
                    dot.animate().alpha(0f).setDuration(150).withEndAction {
                        removeCurrent()
                    }.start()
                }, durationMs)
            } catch (_: Exception) {
                // الجهاز رافض الـ overlay لسبب ما - نتجاهل بهدوء، المهمة نفسها لازم تكمل برضو
            }
        }
    }

    private fun removeCurrent() {
        currentView?.let {
            try { windowManager.removeView(it) } catch (_: Exception) {}
        }
        currentView = null
    }

    private fun overlayType(): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        else
            @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE
}
