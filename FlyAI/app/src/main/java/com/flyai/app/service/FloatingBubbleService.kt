package com.flyai.app.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.service.quicksettings.TileService
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.util.DisplayMetrics
import android.view.GestureDetector
import android.view.Gravity
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import androidx.core.app.NotificationCompat
import com.flyai.app.FlyAIApp
import com.flyai.app.R
import com.flyai.app.automation.ClauseSplitter
import com.flyai.app.automation.SensitiveTextRedactor
import com.flyai.app.automation.TaskExecutor
import com.flyai.app.ui.MainActivity
import com.flyai.app.voice.VoiceManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.hypot

/**
 * الخدمة اللي بتشغّل الأيقونة العائمة فوق كل التطبيقات.
 *
 * السلوك المطلوب:
 *  - تاب عادي -> يبدأ جلسة استماع مستمرة (Listening يفضل شغال لحد ما تدوس تاني).
 *    وانت لسه بتتكلم (قبل ما تخلص الجملة)، بيقسم كلامك لخطوات أول بأول
 *    (زي "افتح كروم" / "ابحث عن كذا" / "افتحها") وينفذهم **بالترتيب** واحدة
 *    ورا التانية وهو لسه بيسمع باقي كلامك - مش بيستنى تخلص الجملة كلها الأول.
 *  - تاب تاني وهو في وضع الاستماع -> يقفل الجلسة تمامًا (يوقف السماع وأي
 *    خطوات لسه في الطابور، وأي حاجة بتتنفذ دلوقتي).
 *  - دوسة مستمرة 2 ثانية -> يدخل "وضع السحب"، وتظهر علامة X شفافة تحت
 *  - سحب في وضع السحب -> الأيقونة بتتحرك يمين/شمال مع إصبعك
 *  - لو سيّبت الأيقونة فوق الـ X -> يتم مسحها (إيقاف الخدمة تمامًا)
 *  - سحبة سريعة (swipe) عادية من غير دخول وضع السحب -> إخفاء الأيقونة لحد ما تفتح التطبيق تاني
 */
class FloatingBubbleService : Service() {

    companion object {
        const val CHANNEL_ID = "fly_ai_bubble_channel"
        const val NOTIFICATION_ID = 1001
        const val ACTION_SHOW_BUBBLE = "com.flyai.app.action.SHOW_BUBBLE"
        const val ACTION_STOP_BUBBLE = "com.flyai.app.action.STOP_BUBBLE"
        const val EXTRA_PREFILL_QUESTION = "extra_prefill_question"
        const val EXTRA_AUTO_SEND = "extra_auto_send"

        private const val LONG_PRESS_MS = 2000L
        private const val SWIPE_HIDE_VELOCITY = 800f
    }

    private lateinit var windowManager: WindowManager
    private val voiceManager: VoiceManager
        get() = (application as FlyAIApp).voiceManager
    private val aiManager
        get() = (application as FlyAIApp).aiManager
    private var bubbleView: View? = null
    private var closeZoneView: View? = null
    private var listeningBadgeView: View? = null
    private var bubbleParams: WindowManager.LayoutParams? = null
    private var closeZoneParams: WindowManager.LayoutParams? = null
    private var listeningBadgeParams: WindowManager.LayoutParams? = null

    // جلسة الاستماع المستمرة: شغالة من أول تاب لحد تاني تاب
    private var isListeningActive = false
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val restartHandler = android.os.Handler(android.os.Looper.getMainLooper())

    // طابور الخطوات: كل جملة متقسمة بتتضاف هنا وتتنفذ بالترتيب، من غير ما
    // تلغي اللي قبلها - عكس السلوك القديم اللي كان بيلغي كل حاجة قديمة
    private val clauseQueue = ArrayDeque<String>()
    private var workerJob: Job? = null
    private var dispatchedClauseCount = 0

    private var isDragMode = false
    private var isHidden = false

    private var initialX = 0
    private var initialY = 0
    private var touchStartX = 0f
    private var touchStartY = 0f
    private var screenWidth = 0
    private var screenHeight = 0

    private val longPressHandler = android.os.Handler(android.os.Looper.getMainLooper())
    private var longPressTriggered = false
    private val longPressRunnable = Runnable {
        longPressTriggered = true
        enterDragMode()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val metrics = DisplayMetrics()
        @Suppress("DEPRECATION")
        windowManager.defaultDisplay.getMetrics(metrics)
        screenWidth = metrics.widthPixels
        screenHeight = metrics.heightPixels

        startForegroundWithNotification()
        addBubble()
        BubbleState.isRunning = true
        requestTileRefresh()
    }

    private fun requestTileRefresh() {
        try {
            TileService.requestListeningState(this, ComponentName(this, FlyAITileService::class.java))
        } catch (_: Exception) {
            // الجهاز مش فيه Quick Settings أو حصل خطأ بسيط - نتجاهل بهدوء
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_SHOW_BUBBLE -> showBubbleAgain()
            ACTION_STOP_BUBBLE -> {
                stopSelf()
            }
        }
        return START_STICKY
    }

    private fun overlayType(): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        else
            @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE

    private fun addBubble() {
        val inflater = LayoutInflater.from(this)
        bubbleView = inflater.inflate(R.layout.layout_bubble, null)

        bubbleParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = screenWidth - 150
            y = screenHeight / 3
        }

        val gestureDetector = GestureDetector(this, object : GestureDetector.SimpleOnGestureListener() {
            override fun onSingleTapUp(e: MotionEvent): Boolean {
                if (!isDragMode) {
                    if (isListeningActive) stopListeningSession() else startListeningSession()
                }
                return true
            }

            override fun onFling(
                e1: MotionEvent?,
                e2: MotionEvent,
                velocityX: Float,
                velocityY: Float
            ): Boolean {
                if (!isDragMode && hypot(velocityX.toDouble(), velocityY.toDouble()) > SWIPE_HIDE_VELOCITY) {
                    hideBubble()
                    return true
                }
                return false
            }
        })

        bubbleView?.setOnTouchListener { v, event ->
            gestureDetector.onTouchEvent(event)

            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    longPressTriggered = false
                    touchStartX = event.rawX
                    touchStartY = event.rawY
                    initialX = bubbleParams?.x ?: 0
                    initialY = bubbleParams?.y ?: 0
                    longPressHandler.postDelayed(longPressRunnable, LONG_PRESS_MS)
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - touchStartX
                    val dy = event.rawY - touchStartY

                    // لو اتحرك قبل ما يكمّل الـ 2 ثانية، نلغي اللونج برس عادي
                    if (!isDragMode && (abs(dx) > 25 || abs(dy) > 25)) {
                        longPressHandler.removeCallbacks(longPressRunnable)
                    }

                    if (isDragMode) {
                        bubbleParams?.x = (initialX + dx).toInt()
                        bubbleParams?.y = (initialY + dy).toInt()
                        windowManager.updateViewLayout(bubbleView, bubbleParams)
                        updateCloseZoneHighlight(event.rawX, event.rawY)
                    }
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    longPressHandler.removeCallbacks(longPressRunnable)
                    if (isDragMode) {
                        if (isOverCloseZone(event.rawX, event.rawY)) {
                            removeBubbleAndStop()
                        } else {
                            exitDragMode()
                        }
                    }
                    true
                }
                else -> false
            }
        }

        windowManager.addView(bubbleView, bubbleParams)
    }

    private fun enterDragMode() {
        isDragMode = true
        showCloseZone()
        bubbleView?.animate()?.scaleX(1.15f)?.scaleY(1.15f)?.setDuration(150)?.start()
    }

    private fun exitDragMode() {
        isDragMode = false
        bubbleView?.animate()?.scaleX(1f)?.scaleY(1f)?.setDuration(150)?.start()
        removeCloseZone()
    }

    private fun showCloseZone() {
        if (closeZoneView != null) return
        val inflater = LayoutInflater.from(this)
        closeZoneView = inflater.inflate(R.layout.layout_close_zone, null)

        closeZoneParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            y = 120
        }

        windowManager.addView(closeZoneView, closeZoneParams)
    }

    private fun removeCloseZone() {
        closeZoneView?.let {
            try { windowManager.removeView(it) } catch (_: Exception) {}
        }
        closeZoneView = null
    }

    private fun isOverCloseZone(rawX: Float, rawY: Float): Boolean {
        val zone = closeZoneView ?: return false
        val closeZoneY = screenHeight - 120 - (zone.height / 2)
        val closeZoneX = screenWidth / 2
        val distance = hypot((rawX - closeZoneX).toDouble(), (rawY - closeZoneY).toDouble())
        return distance < 100
    }

    private fun updateCloseZoneHighlight(rawX: Float, rawY: Float) {
        val scale = if (isOverCloseZone(rawX, rawY)) 1.3f else 1f
        closeZoneView?.animate()?.scaleX(scale)?.scaleY(scale)?.setDuration(80)?.start()
    }

    private fun hideBubble() {
        isHidden = true
        bubbleView?.visibility = View.GONE
    }

    private fun showBubbleAgain() {
        isHidden = false
        bubbleView?.visibility = View.VISIBLE
    }

    private fun removeBubbleAndStop() {
        exitDragMode()
        stopSelf()
    }

    /** تاب أول -> يبدأ جلسة استماع مستمرة تفضل شغالة لحد ما تدوس تاني. */
    private fun startListeningSession() {
        isListeningActive = true
        voiceManager.stopSpeaking()
        showListeningBadge()
        listenOnce()
    }

    /** تاب تاني -> يقفل كل حاجة: الاستماع والطابور وأي تنفيذ شغال دلوقتي. */
    private fun stopListeningSession() {
        isListeningActive = false
        workerJob?.cancel()
        clauseQueue.clear()
        voiceManager.stopListening()
        voiceManager.stopSpeaking()
        restartHandler.removeCallbacksAndMessages(null)
        removeListeningBadge()
    }

    /** يسمع عبارة، ولو الجلسة لسه شغالة بعد ما يخلص، يسمع تاني فورًا - عشان يبقى "مستمر". */
    private fun listenOnce() {
        if (!isListeningActive) return
        dispatchedClauseCount = 0

        voiceManager.startListening(
            onPartial = { partialText ->
                // وهو لسه بيتكلم: أي جملة "خلصت" (مش آخر واحدة لسه بتتكون) تتضاف للطابور فورًا
                val clauses = ClauseSplitter.split(partialText)
                if (clauses.size > dispatchedClauseCount + 1) {
                    val ready = clauses.subList(dispatchedClauseCount, clauses.size - 1)
                    ready.forEach { enqueueClause(it) }
                    dispatchedClauseCount = clauses.size - 1
                }
            },
            onResult = { text ->
                // خلص الكلام: أي جملة متبقية (حتى لو واحدة بس) تتضاف دلوقتي
                val clauses = ClauseSplitter.split(text)
                if (clauses.size > dispatchedClauseCount) {
                    clauses.subList(dispatchedClauseCount, clauses.size).forEach { enqueueClause(it) }
                }
                if (isListeningActive) listenOnce()
            },
            onError = { _ ->
                // صمت عادي أثناء الاستماع المستمر مش خطأ - نكمل نسمع تاني من غير ما نضايقه
                if (isListeningActive) {
                    restartHandler.postDelayed({ listenOnce() }, 400)
                }
            }
        )
    }

    /** بيضيف خطوة للطابور ويشغّل العامل (worker) لو مش شغال. */
    private fun enqueueClause(clause: String) {
        if (clause.isBlank()) return
        clauseQueue.addLast(clause)
        if (workerJob?.isActive != true) {
            workerJob = serviceScope.launch { processQueue() }
        }
    }

    /**
     * بينفذ خطوات الطابور **بالترتيب، واحدة ورا التانية** من غير ما يلغي
     * اللي قبلها - عشان "افتح كروم" يخلص فعلاً قبل ما "ابحث عن كذا" يبدأ.
     */
    private suspend fun processQueue() {
        if (aiManager.configuredProviderNames.isEmpty()) {
            voiceManager.speak("محطتش ولا مفتاح API. افتح Fly AI وحط مفتاح من الإعدادات.")
            clauseQueue.clear()
            return
        }

        setWorkingVisible(true)
        try {
            while (clauseQueue.isNotEmpty()) {
                val clause = clauseQueue.removeFirst()

                // فاصل بسيط بين كل نداء والتاني - عشان لو التقسيم طلع خطوات
                // كتير بالغلط، منضربش الموديل بسرعة ونخلّص حد الطلبات المجاني
                kotlinx.coroutines.delay(600)

                // فحص محلي سريع من غير أي نداء إنترنت: ده أمر تنفيذي ولا سؤال عادي
                val looksLikeTask = SensitiveTextRedactor.looksLikeActionCommand(clause)

                val answer: String = if (FlyAccessibilityService.isConnected() && looksLikeTask) {
                    val taskExecutor = TaskExecutor(this@FloatingBubbleService, aiManager, voiceManager)
                    taskExecutor.run(clause) ?: aiManager.fastestAnswer(clause).text
                } else {
                    aiManager.fastestAnswer(clause).text
                }

                // interrupt=false: نسيب كل رد يتقال كامل قبل ما اللي بعده يبدأ،
                // عشان الخطوات تتقال بالترتيب مش توقف بعضها
                voiceManager.speak(answer, interrupt = false)
            }
        } finally {
            setWorkingVisible(false)
        }
    }

    private fun showListeningBadge() {
        if (listeningBadgeView != null) return
        val inflater = LayoutInflater.from(this)
        listeningBadgeView = inflater.inflate(R.layout.layout_listening_badge, null)

        listeningBadgeParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = (bubbleParams?.x ?: (screenWidth - 150)) - 90
            y = (bubbleParams?.y ?: (screenHeight / 3)) + 65
        }

        windowManager.addView(listeningBadgeView, listeningBadgeParams)
    }

    private fun setWorkingVisible(visible: Boolean) {
        listeningBadgeView?.findViewById<View>(R.id.workingLabelText)?.visibility =
            if (visible) View.VISIBLE else View.GONE
    }

    private fun removeListeningBadge() {
        listeningBadgeView?.let {
            try { windowManager.removeView(it) } catch (_: Exception) {}
        }
        listeningBadgeView = null
    }

    private fun startForegroundWithNotification() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_MIN
            )
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }

        val openAppIntent = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(getString(R.string.app_name))
            .setContentText(getString(R.string.notification_text))
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentIntent(openAppIntent)
            .setOngoing(true)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        bubbleView?.let {
            try { windowManager.removeView(it) } catch (_: Exception) {}
        }
        removeCloseZone()
        stopListeningSession()
        serviceScope.cancel()
        BubbleState.isRunning = false
        requestTileRefresh()
    }
}
