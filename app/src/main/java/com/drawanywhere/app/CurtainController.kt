package com.drawOn.app

import android.content.ContentValues
import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DiscretePathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.graphics.drawable.GradientDrawable
import android.graphics.pdf.PdfDocument
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.PopupWindow
import android.widget.TextView
import android.widget.Toast
import java.io.File
import java.io.FileOutputStream
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

/**
 * ✅ يدير ميزة "الستارة" — صفحة بيضاء (زي ورقة/سبورة) بتطلع من تحت الشاشة وتتكتب عليها
 * مباشرة بالقلم اللي شغال بيه دلوقتي، وتتحفظ كـ PDF.
 */
class CurtainController(
    private val service: DrawingService,
    private val windowManager: WindowManager,
    private val drawingCanvas: DrawingCanvas
) {
    private var bandView: PageView? = null
    private var bandParams: WindowManager.LayoutParams? = null
    private var isVisible = false

    // ✅ مستند واحد بعدة صفحات — بيعيشوا هنا مش جوه الـ PageView، عشان ميتمسحوش لما تقفل الستارة وتفتحها تاني
    private val pages = mutableListOf<Bitmap>()
    private var currentPageIndex = 0

    private val pageBitmap: Bitmap? get() = pages.getOrNull(currentPageIndex)
    private var pageCanvas: Canvas? = null

    // ✅ كل صفحة بتتعمل بحجم الشاشة الكامل مرة واحدة وتفضل كده — عشان تكبير/تصغير الستارة
    // (سحب الكبسولة) ميضيعش أي حاجة مكتوبة، ومجرد بيغيّر مقدار اللي ظاهر من نفس الصفحة بس
    private fun ensurePageBitmap() {
        if (pages.isNotEmpty()) { pageCanvas = Canvas(pages[currentPageIndex]); return }
        pages.add(Bitmap.createBitmap(screenWidth.coerceAtLeast(1), screenHeight.coerceAtLeast(1), Bitmap.Config.ARGB_8888))
        currentPageIndex = 0
        pageCanvas = Canvas(pages[0])
    }

    /** ✅ يضيف صفحة فاضية جديدة في نفس المستند وينقلك ليها */
    private fun addNewPage() {
        pages.add(Bitmap.createBitmap(screenWidth.coerceAtLeast(1), screenHeight.coerceAtLeast(1), Bitmap.Config.ARGB_8888))
        currentPageIndex = pages.lastIndex
        pageCanvas = Canvas(pages[currentPageIndex])
        bandView?.invalidate()
        bandView?.refreshPageControls()
    }

    private fun goToPreviousPage() {
        if (currentPageIndex <= 0) return
        currentPageIndex--
        pageCanvas = Canvas(pages[currentPageIndex])
        bandView?.invalidate()
        bandView?.refreshPageControls()
    }

    private fun goToNextPage() {
        if (currentPageIndex >= pages.lastIndex) return
        currentPageIndex++
        pageCanvas = Canvas(pages[currentPageIndex])
        bandView?.invalidate()
        bandView?.refreshPageControls()
    }

    private val density get() = service.resources.displayMetrics.density
    private fun dp(v: Int): Int = (v * density).toInt()
    private val screenHeight get() = service.resources.displayMetrics.heightPixels
    private val screenWidth get() = service.resources.displayMetrics.widthPixels

    private val MIN_HEIGHT_DP = 160

    fun toggle() { if (isVisible) hide() else show() }
    fun destroy() { if (isVisible) hide() }

    private fun show() {
        if (isVisible) return
        val prefs = service.appPreferences
        val height = prefs.curtainHeight.toInt().coerceIn(dp(MIN_HEIGHT_DP), screenHeight)

        val view = PageView(service)
        bandView = view

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            height,
            overlayType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.OPAQUE
        ).apply { gravity = Gravity.BOTTOM or Gravity.START; x = 0; y = 0 }
        bandParams = params

        windowManager.addView(view, params)
        isVisible = true
    }

    private fun hide() {
        val view = bandView ?: return
        bandParams?.let { p -> service.appPreferences.curtainHeight = p.height.toFloat() }
        try { windowManager.removeView(view) } catch (_: Exception) { }
        bandView = null; bandParams = null
        isVisible = false
    }

    private fun updateLayout() {
        val view = bandView ?: return
        val p = bandParams ?: return
        try { windowManager.updateViewLayout(view, p) } catch (_: Exception) { }
    }

    private fun toast(msg: String) {
        Handler(Looper.getMainLooper()).post { Toast.makeText(service, msg, Toast.LENGTH_SHORT).show() }
    }

    private fun overlayType(): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        else @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE

    // ─── تصدير PDF ───────────────────────────────────────────────────────────

    private fun exportAsPdf() {
        val view = bandView ?: return
        if (pages.isEmpty()) { toast("الصفحة فاضية، اكتب حاجة الأول"); return }

        val document = PdfDocument()
        pages.forEachIndexed { index, _ ->
            val bmp = view.renderPageBitmap(index) ?: return@forEachIndexed
            val pageInfo = PdfDocument.PageInfo.Builder(bmp.width, bmp.height, index + 1).create()
            val pdfPage = document.startPage(pageInfo)
            pdfPage.canvas.drawBitmap(bmp, 0f, 0f, null)
            document.finishPage(pdfPage)
        }

        val fileName = "DrawOn_${System.currentTimeMillis()}.pdf"
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                    put(MediaStore.MediaColumns.MIME_TYPE, "application/pdf")
                    put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/DrawOn")
                }
                val uri = service.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                if (uri != null) {
                    service.contentResolver.openOutputStream(uri)?.use { document.writeTo(it) }
                    toast("اتحفظ في Downloads/DrawOn (${pages.size} صفحة في ملف واحد)")
                } else toast("حصل خطأ في الحفظ")
            } else {
                @Suppress("DEPRECATION")
                val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "DrawOn")
                if (!dir.exists()) dir.mkdirs()
                val file = File(dir, fileName)
                FileOutputStream(file).use { document.writeTo(it) }
                toast("اتحفظ في ${file.path} (${pages.size} صفحة في ملف واحد)")
            }
        } catch (e: Exception) {
            e.printStackTrace(); toast("فشل حفظ الـ PDF")
        } finally {
            document.close()
        }
    }

    // ─── Settings Popup (لون الصفحة + حفظ PDF) ─────────────────────────────────

    private fun showSettingsPopup(anchor: View) {
        val prefs = service.appPreferences
        val ctx = service

        val root = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(14), dp(16), dp(14))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#F21E1E1E")); cornerRadius = dp(14).toFloat()
            }
        }
        root.addView(TextView(ctx).apply {
            text = "لون الصفحة"; setTextColor(Color.WHITE); textSize = 13f
            setPadding(0, 0, 0, dp(6))
        })
        val pageColors = intArrayOf(
            Color.WHITE, Color.parseColor("#FDF6E3"), Color.parseColor("#1E1E1E"), Color.parseColor("#0B3D0B")
        )
        val row = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
        pageColors.forEach { c ->
            val swatch = View(ctx).apply {
                layoutParams = LinearLayout.LayoutParams(dp(26), dp(26)).apply { marginEnd = dp(8) }
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL; setColor(c); setStroke(dp(1), Color.GRAY)
                }
                setOnClickListener {
                    prefs.curtainFillColor = c
                    bandView?.setPageColor(c)
                }
            }
            row.addView(swatch)
        }
        root.addView(row)

        // ✅ خطوط مسطرة في الصفحة — اختياري، بتتطبق على الشاشة وعلى الـ PDF المُصدّر لو شغالة
        val ruledRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(10), 0, 0)
        }
        ruledRow.addView(TextView(ctx).apply {
            text = "خطوط الصفحة"; setTextColor(Color.WHITE); textSize = 13f
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        })
        val ruledSwitch = android.widget.Switch(ctx).apply { isChecked = prefs.curtainRuledLines }
        ruledSwitch.setOnCheckedChangeListener { _, checked ->
            prefs.curtainRuledLines = checked
            bandView?.invalidate()
        }
        ruledRow.addView(ruledSwitch)
        root.addView(ruledRow)

        val saveBtn = TextView(ctx).apply {
            text = "حفظ كـ PDF"
            setTextColor(Color.WHITE); gravity = Gravity.CENTER; textSize = 14f
            setPadding(0, dp(12), 0, dp(12))
            setBackgroundColor(Color.parseColor("#2196F3"))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(12)
            }
        }
        root.addView(saveBtn)

        val popup = PopupWindow(root, dp(210), FrameLayout.LayoutParams.WRAP_CONTENT, true)
        saveBtn.setOnClickListener { exportAsPdf(); popup.dismiss() }
        popup.showAsDropDown(anchor, 0, -dp(10))
    }

    private fun showPenConfigPopup(anchor: View) {
        val prefs = service.appPreferences
        val ctx = service
        val root = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(14), dp(16), dp(14))
            background = GradientDrawable().apply { setColor(Color.parseColor("#F21E1E1E")); cornerRadius = dp(14).toFloat() }
        }
        root.addView(TextView(ctx).apply {
            text = "شكل طرف الممحاة"; setTextColor(Color.WHITE); textSize = 13f; setPadding(0, 0, 0, dp(6))
        })
        val shapeRow = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
        val roundBtn = shapeToggleButton("دائري", !prefs.eraserTipSquare)
        val squareBtn = shapeToggleButton("مربع", prefs.eraserTipSquare)
        roundBtn.setOnClickListener {
            prefs.eraserTipSquare = false; drawingCanvas.setEraserTipShape(false)
            roundBtn.alpha = 1f; squareBtn.alpha = 0.5f
        }
        squareBtn.setOnClickListener {
            prefs.eraserTipSquare = true; drawingCanvas.setEraserTipShape(true)
            squareBtn.alpha = 1f; roundBtn.alpha = 0.5f
        }
        shapeRow.addView(roundBtn); shapeRow.addView(squareBtn)
        root.addView(shapeRow)

        val popup = PopupWindow(root, dp(200), FrameLayout.LayoutParams.WRAP_CONTENT, true)
        popup.showAsDropDown(anchor, 0, -dp(10))
    }

    private fun shapeToggleButton(label: String, selected: Boolean): TextView = TextView(service).apply {
        text = label; setTextColor(Color.WHITE); textSize = 13f; gravity = Gravity.CENTER
        alpha = if (selected) 1f else 0.5f
        setPadding(dp(14), dp(8), dp(14), dp(8))
        layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(6) }
        background = GradientDrawable().apply { cornerRadius = dp(8).toFloat(); setColor(Color.parseColor("#33FFFFFF")) }
    }

    // ─── صفحة الستارة نفسها (قابلة للكتابة مباشرة) ──────────────────────────────

    inner class PageView(context: android.content.Context) : FrameLayout(context) {

        // ✅ دايمًا لون صريح بدون شفافية (الستارة بقت صفحة مصمتة زي الورق)
        private var pageBgColor = service.appPreferences.curtainFillColor or 0xFF000000.toInt()
        private var isDrawingStroke = false
        private var lastX = 0f
        private var lastY = 0f

        private val penPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
            isDither = true
        }
        private val eraserPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
            xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
        }
        private val eraserCursorFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL; color = Color.WHITE; alpha = 60
        }
        private val eraserCursorStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = 2f; color = Color.parseColor("#888888")
        }
        private val ruledLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = 1.2f; color = Color.parseColor("#33000000")
        }
        private val dabStampCache = HashMap<String, Bitmap>()

        private var dragMode = 0 // 0=none 1=resize
        private var startRawY = 0f
        private var startWindowHeight = 0

        init {
            setWillNotDraw(false)
            buildChildren()
        }

        fun setPageColor(color: Int) { pageBgColor = color; invalidate() }

        fun renderPageBitmap(pageIndex: Int): Bitmap? {
            val sb = pages.getOrNull(pageIndex) ?: return null
            val out = Bitmap.createBitmap(sb.width.coerceAtLeast(1), sb.height.coerceAtLeast(1), Bitmap.Config.ARGB_8888)
            val c = Canvas(out)
            c.drawColor(pageBgColor)
            if (service.appPreferences.curtainRuledLines) drawRuledLines(c, out.width, out.height)
            c.drawBitmap(sb, 0f, 0f, null)
            return out
        }

        /** ✅ بتحدّث نص رقم الصفحة وتوهّج أسهم التنقل كل ما الصفحة تتغير */
        fun refreshPageControls() {
            pageLabel?.text = "${currentPageIndex + 1}/${pages.size}"
            prevArrowRef?.alpha = if (currentPageIndex > 0) 1f else 0.3f
            nextArrowRef?.alpha = if (currentPageIndex < pages.lastIndex) 1f else 0.3f
        }

        private var pageLabel: TextView? = null
        private var prevArrowRef: ImageView? = null
        private var nextArrowRef: ImageView? = null

        override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
            super.onSizeChanged(w, h, oldw, oldh)
            ensurePageBitmap()
        }

        private fun drawRuledLines(canvas: Canvas, w: Int, h: Int) {
            val gap = dp(34).toFloat()
            var y = gap
            while (y < h) {
                canvas.drawLine(0f, y, w.toFloat(), y, ruledLinePaint)
                y += gap
            }
        }

        private fun buildChildren() {
            // صف فوق في أعلى الصفحة: كبسولة التحكم في الحجم + جنبها الألوان
            val topRow = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                layoutParams = LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, Gravity.TOP or Gravity.CENTER_HORIZONTAL).apply {
                    topMargin = dp(6)
                }
            }
            val handle = View(context).apply {
                layoutParams = LinearLayout.LayoutParams(dp(56), dp(18)).apply { marginEnd = dp(8) }
                background = GradientDrawable().apply { cornerRadius = dp(9).toFloat(); setColor(Color.parseColor("#55000000")) }
            }
            handle.setOnTouchListener { _, event -> resizeDrag(event) }
            topRow.addView(handle)

            val paletteIcon = ImageView(context).apply {
                layoutParams = LinearLayout.LayoutParams(dp(32), dp(32))
                setPadding(dp(5), dp(5), dp(5), dp(5))
                setImageResource(R.drawable.ic_palette)
                setColorFilter(Color.DKGRAY)
                background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.parseColor("#22000000")) }
                isClickable = true; isFocusable = true
                setOnClickListener { showSettingsPopup(this) }
            }
            topRow.addView(paletteIcon)
            addView(topRow)

            // ترتيب الأيقونات (من فوق لتحت): القلم، الممحاة، السلة
            val iconsCol = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, Gravity.BOTTOM or Gravity.START).apply {
                    marginStart = dp(10); bottomMargin = dp(10)
                }
            }
            // ✅ صف أسهم التنقل بين الصفحات + رقم الصفحة، فوق زرار "+"
            // (مثبت LTR بالقوة عشان ترتيب يمين/شمال يفضل زي ما هو حتى مع لغة عربية RTL)
            val navRow = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                layoutDirection = View.LAYOUT_DIRECTION_LTR
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT)
            }
            val prevArrow = ImageView(context).apply {
                layoutParams = LinearLayout.LayoutParams(dp(30), dp(30))
                setPadding(dp(3), dp(3), dp(3), dp(3))
                setImageResource(R.drawable.ic_chevron_left); setColorFilter(Color.DKGRAY)
                background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.parseColor("#22000000")) }
                isClickable = true; isFocusable = true
                setOnClickListener { goToPreviousPage() }
            }
            val pageLbl = TextView(context).apply {
                textSize = 12f; setTextColor(Color.DKGRAY); gravity = Gravity.CENTER
                setSingleLine(true)
                setPadding(dp(6), 0, dp(6), 0)
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT)
            }
            val nextArrow = ImageView(context).apply {
                layoutParams = LinearLayout.LayoutParams(dp(30), dp(30))
                setPadding(dp(3), dp(3), dp(3), dp(3))
                setImageResource(R.drawable.ic_chevron_right); setColorFilter(Color.DKGRAY)
                background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.parseColor("#22000000")) }
                isClickable = true; isFocusable = true
                setOnClickListener { goToNextPage() }
            }
            pageLabel = pageLbl; prevArrowRef = prevArrow; nextArrowRef = nextArrow
            navRow.addView(prevArrow); navRow.addView(pageLbl); navRow.addView(nextArrow)

            // ✅ زرار "+": بيضيف صفحة فاضية جديدة جوه نفس المستند (كله هيتحفظ PDF واحد في الآخر)
            val addIcon = makeIconButton(R.drawable.ic_add_page) { addNewPage() }

            // ✅ ضغطة عادية على "القلم" = رجوع فوري لآخر قلم كان شغال (بيحل مشكلة إنه "بيعلق")
            // ضغطة طويلة = بوب-أب اختيار الريشة/اللون/السمك/الشفافية (نفس اللي في الشريط الأصلي)
            val penIcon = makeIconButton(R.drawable.ic_pen) {
                val tool = service.appPreferences.lastPenTool
                drawingCanvas.switchTool(tool, service.appPreferences.getToolState(tool))
                service.toolbarManager.updateToolIcon(tool)
            }
            penIcon.setOnLongClickListener { service.panelManager.togglePenNibsPopup(); true }

            val eraserIcon = makeIconButton(R.drawable.ic_pixel_eraser) {
                drawingCanvas.switchTool(DrawingTool.PIXEL_ERASER, service.appPreferences.getToolState(DrawingTool.PIXEL_ERASER))
                service.toolbarManager.updateToolIcon(DrawingTool.PIXEL_ERASER)
            }
            // ✅ ضغطة طويلة على الممحاة = شكل طرفها (دائري/مربع)
            eraserIcon.setOnLongClickListener { showPenConfigPopup(eraserIcon); true }
            val trashIcon = makeIconButton(R.drawable.ic_trash) {
                pageBitmap?.eraseColor(Color.TRANSPARENT); invalidate()
            }
            iconsCol.addView(navRow); iconsCol.addView(spacer())
            iconsCol.addView(addIcon); iconsCol.addView(spacer())
            iconsCol.addView(penIcon); iconsCol.addView(spacer())
            iconsCol.addView(eraserIcon); iconsCol.addView(spacer())
            iconsCol.addView(trashIcon)
            addView(iconsCol)

            refreshPageControls()
        }

        private fun spacer(): View = View(context).apply { layoutParams = LinearLayout.LayoutParams(dp(1), dp(6)) }

        private fun makeIconButton(resId: Int, onClick: (View) -> Unit): ImageView = ImageView(context).apply {
            layoutParams = LinearLayout.LayoutParams(dp(38), dp(38))
            setPadding(dp(8), dp(8), dp(8), dp(8))
            setImageResource(resId); setColorFilter(Color.DKGRAY)
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.parseColor("#22000000")) }
            isClickable = true; isFocusable = true
            setOnClickListener { onClick(this) }
        }

        private fun resizeDrag(event: MotionEvent): Boolean {
            val p = bandParams ?: return false
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> { dragMode = 1; startRawY = event.rawY; startWindowHeight = p.height; return true }
                MotionEvent.ACTION_MOVE -> {
                    if (dragMode != 1) return false
                    // سحب لفوق (قيمة rawY بتقل) → يكبّر الصفحة؛ سحب لتحت → يصغّرها
                    val dy = startRawY - event.rawY
                    p.height = (startWindowHeight + dy.toInt()).coerceIn(dp(MIN_HEIGHT_DP), screenHeight)
                    updateLayout()
                    return true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    dragMode = 0; service.appPreferences.curtainHeight = p.height.toFloat(); return true
                }
            }
            return false
        }

        // ─── الرسم على الصفحة: مسار كامل لكل ضغطة عشان تكسچر الريشة يتطبق صح على طولها ───

        private var activePath: Path? = null
        private var activeTool: DrawingTool = DrawingTool.PEN
        private var cursorX = -1f
        private var cursorY = -1f
        private var showCursor = false

        private fun isEraserTool(tool: DrawingTool) =
            tool == DrawingTool.PIXEL_ERASER || tool == DrawingTool.STROKE_ERASER

        /** ✅ بيظبط شكل القلم حسب الريشة المختارة — تقريب بسيط لتكسچر كل قلم، مش محرك رسم كامل منفصل */
        private fun configuredPenPaint(tool: DrawingTool): Paint = penPaint.apply {
            color = drawingCanvas.currentColor
            alpha = drawingCanvas.currentOpacity
            strokeWidth = drawingCanvas.currentStrokeWidth
            strokeCap = Paint.Cap.ROUND
            pathEffect = null
            maskFilter = null
            when (tool) {
                // بولبوينت: ناعم برضه بس بخشونة خفيفة جدًا شبه مش محسوسة
                DrawingTool.MATTE_PEN -> pathEffect = DiscretePathEffect(22f, strokeWidth * 0.05f)
                DrawingTool.LASER -> maskFilter = BlurMaskFilter(strokeWidth, BlurMaskFilter.Blur.NORMAL)
                else -> {}
            }
        }

        private fun usesDabEngine(tool: DrawingTool) =
            tool == DrawingTool.BRUSH || tool == DrawingTool.CALLIGRAPHY || tool == DrawingTool.HIGHLIGHTER

        /** ✅ بترسم الخط بنفس أسلوب "الطوابع" (dab stamping) اللي محركات الرسم الاحترافية بتستخدمه —
         * طابع صغير شفاف بيتكرر ورا بعضه على طول المسار بدل خط واحد ناعم، وده اللي بيدي قوام حقيقي */
        private fun stampPathWithDabs(cvs: Canvas, path: Path, tool: DrawingTool) {
            val color = drawingCanvas.currentColor
            val opacity = drawingCanvas.currentOpacity
            val widthPx = drawingCanvas.currentStrokeWidth.coerceAtLeast(4f)
            val stamp = getDabStamp(tool, widthPx.toInt())
            val tintPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                colorFilter = PorterDuffColorFilter(color, PorterDuff.Mode.SRC_IN)
                alpha = opacity
            }
            val pm = android.graphics.PathMeasure(path, false)
            val spacing = (widthPx * when (tool) {
                DrawingTool.HIGHLIGHTER -> 0.55f
                else -> 0.22f
            }).coerceAtLeast(1.5f)
            val rotates = tool == DrawingTool.HIGHLIGHTER || tool == DrawingTool.CALLIGRAPHY
            val pos = FloatArray(2); val tan = FloatArray(2)
            val half = stamp.width / 2f
            var totalLen = pm.length
            var remaining = totalLen
            var currentContour = true
            var distance = 0f
            while (currentContour) {
                if (pm.getPosTan(distance, pos, tan)) {
                    cvs.save()
                    cvs.translate(pos[0], pos[1])
                    if (rotates) cvs.rotate(Math.toDegrees(atan2(tan[1].toDouble(), tan[0].toDouble())).toFloat())
                    cvs.drawBitmap(stamp, -half, -half, tintPaint)
                    cvs.restore()
                }
                if (distance >= totalLen) {
                    currentContour = pm.nextContour()
                    if (currentContour) { totalLen = pm.length; distance = 0f } else break
                } else {
                    distance = (distance + spacing).coerceAtMost(totalLen)
                    if (distance == totalLen) {
                        // لسه محتاجين نرسم آخر طابع بالظبط عند النهاية قبل ما نقفل الكونتور ده
                        if (pm.getPosTan(distance, pos, tan)) {
                            cvs.save(); cvs.translate(pos[0], pos[1])
                            if (rotates) cvs.rotate(Math.toDegrees(atan2(tan[1].toDouble(), tan[0].toDouble())).toFloat())
                            cvs.drawBitmap(stamp, -half, -half, tintPaint)
                            cvs.restore()
                        }
                        currentContour = pm.nextContour()
                        if (currentContour) { totalLen = pm.length; distance = 0f }
                    }
                }
            }
        }

        private fun getDabStamp(tool: DrawingTool, sizePx: Int): Bitmap {
            val key = "${tool}-$sizePx"
            dabStampCache[key]?.let { return it }
            val s = sizePx.coerceAtLeast(6)
            val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ALPHA_8)
            val cvs = Canvas(bmp)
            val p = Paint(Paint.ANTI_ALIAS_FLAG)
            val cx = s / 2f; val cy = s / 2f; val r = s / 2f
            when (tool) {
                DrawingTool.BRUSH, DrawingTool.CALLIGRAPHY -> {
                    // ✅ قوام خشن حقيقي: مجموعة نقط بكثافة وشفافية متفاوتة بدل دايرة مصمتة
                    val rnd = java.util.Random((s.toLong() * 31) + tool.ordinal)
                    val dotCount = (s * s * 0.03f).toInt().coerceAtLeast(14)
                    repeat(dotCount) {
                        val ang = rnd.nextFloat() * (2 * Math.PI).toFloat()
                        val rad = Math.sqrt(rnd.nextDouble()).toFloat() * r
                        val x = cx + rad * cos(ang); val y = cy + rad * sin(ang)
                        p.color = Color.WHITE
                        p.alpha = 70 + rnd.nextInt(140)
                        cvs.drawCircle(x, y, (s * 0.07f).coerceAtLeast(1f), p)
                    }
                }
                DrawingTool.HIGHLIGHTER -> {
                    p.color = Color.WHITE; p.alpha = 255
                    cvs.drawRoundRect(
                        RectF(0f, s * 0.12f, s.toFloat(), s * 0.88f), s * 0.08f, s * 0.08f, p
                    )
                }
                else -> {
                    p.color = Color.WHITE; p.alpha = 255
                    cvs.drawCircle(cx, cy, r, p)
                }
            }
            dabStampCache[key] = bmp
            return bmp
        }

        // ✅ أي لمسة في باقي مساحة الصفحة (مش على الكبسولة ولا الأيقونات) بتكتب فعليًا على الصفحة
        override fun onTouchEvent(event: MotionEvent): Boolean {
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    isDrawingStroke = true
                    activeTool = drawingCanvas.currentTool
                    lastX = event.x; lastY = event.y
                    cursorX = event.x; cursorY = event.y
                    showCursor = isEraserTool(activeTool)
                    if (isEraserTool(activeTool)) {
                        // ✅ الممحاة: بتمسح فورًا أول ما تلمس (مش لازم تسحب الأول)
                        pageCanvas?.drawCircle(
                            event.x, event.y, drawingCanvas.currentStrokeWidth.coerceAtLeast(20f) / 2f,
                            eraserPaint.apply { strokeWidth = drawingCanvas.currentStrokeWidth.coerceAtLeast(20f) }
                        )
                    } else {
                        activePath = Path().apply { moveTo(event.x, event.y) }
                    }
                    invalidate()
                    return true
                }
                MotionEvent.ACTION_MOVE -> {
                    if (!isDrawingStroke) return false
                    cursorX = event.x; cursorY = event.y
                    if (isEraserTool(activeTool)) {
                        // ✅ المسح بيتطبق فورًا وهو بيتحرك، مباشرة على البيتماب (علشان ميبانش خط أسود على الشاشة)
                        pageCanvas?.drawLine(
                            lastX, lastY, event.x, event.y,
                            eraserPaint.apply { strokeWidth = drawingCanvas.currentStrokeWidth.coerceAtLeast(20f) }
                        )
                        lastX = event.x; lastY = event.y
                    } else {
                        val p = activePath ?: return false
                        p.quadTo(lastX, lastY, (event.x + lastX) / 2f, (event.y + lastY) / 2f)
                        lastX = event.x; lastY = event.y
                    }
                    invalidate()
                    return true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    isDrawingStroke = false; showCursor = false
                    if (!isEraserTool(activeTool)) {
                        val p = activePath
                        val cvs = pageCanvas
                        if (p != null && cvs != null) {
                            p.lineTo(lastX, lastY)
                            if (usesDabEngine(activeTool)) stampPathWithDabs(cvs, p, activeTool)
                            else cvs.drawPath(p, configuredPenPaint(activeTool))
                        }
                    }
                    activePath = null
                    invalidate()
                    return true
                }
            }
            return false
        }

        override fun onDraw(canvas: Canvas) {
            canvas.drawColor(pageBgColor)
            if (service.appPreferences.curtainRuledLines) drawRuledLines(canvas, width, height)
            pageBitmap?.let { canvas.drawBitmap(it, 0f, 0f, null) }

            // ✅ معاينة حية لخط القلم بس وهو لسه بيترسم (الممحاة بتتطبق فورًا على البيتماب فمحتاجاش معاينة منفصلة)
            if (!isEraserTool(activeTool)) {
                activePath?.let { p ->
                    if (usesDabEngine(activeTool)) stampPathWithDabs(canvas, p, activeTool)
                    else canvas.drawPath(p, configuredPenPaint(activeTool))
                }
            }

            // ✅ دايرة المؤشر وقت المسح — بتتحرك وبتكبر/تصغر مع سمك خط الممحاة، من غير أي خط أسود
            if (showCursor) {
                val r = drawingCanvas.currentStrokeWidth.coerceAtLeast(20f) / 2f
                canvas.drawCircle(cursorX, cursorY, r, eraserCursorFillPaint)
                canvas.drawCircle(cursorX, cursorY, r, eraserCursorStrokePaint)
            }
            super.onDraw(canvas)
        }
    }
}
