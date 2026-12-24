package com.drawOn.app

import android.content.ContentValues
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PixelFormat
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
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import java.io.File
import java.io.FileOutputStream

/**
 * ✅ يدير ميزة "الستارة" — إطار اختيار شفاف قابل للسحب والتكبير فوق شاشة الرسم،
 * بيتحكم في محتواه (مسح/تصدير PDF) من غير ما يأثر على باقي الرسمة.
 */
class CurtainController(
    private val service: DrawingService,
    private val windowManager: WindowManager,
    private val drawingCanvas: DrawingCanvas
) {
    private var bandView: BandView? = null
    private var bandParams: WindowManager.LayoutParams? = null
    private var isVisible = false

    private val density get() = service.resources.displayMetrics.density
    private fun dp(v: Int): Int = (v * density).toInt()

    private val screenWidth get() = service.resources.displayMetrics.widthPixels
    private val screenHeight get() = service.resources.displayMetrics.heightPixels

    private val MIN_HEIGHT_DP = 140

    fun toggle() {
        if (isVisible) hide() else show()
    }

    fun destroy() {
        if (isVisible) hide()
    }

    private fun show() {
        if (isVisible) return
        val prefs = service.appPreferences
        val top = prefs.curtainTop.toInt().coerceIn(0, (screenHeight - dp(MIN_HEIGHT_DP)).coerceAtLeast(0))
        val height = prefs.curtainHeight.toInt().coerceIn(dp(MIN_HEIGHT_DP), screenHeight)

        val view = BandView(service)
        bandView = view

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            height,
            overlayType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.TOP or Gravity.START; x = 0; y = top }
        bandParams = params

        windowManager.addView(view, params)
        isVisible = true
    }

    private fun hide() {
        val view = bandView ?: return
        // ✅ نحفظ آخر مكان وحجم عشان ترجع بنفس الوضع لو اتفتحت تاني
        bandParams?.let { p ->
            service.appPreferences.curtainTop = p.y.toFloat()
            service.appPreferences.curtainHeight = p.height.toFloat()
        }
        try { windowManager.removeView(view) } catch (_: Exception) { }
        bandView = null; bandParams = null
        isVisible = false
    }

    private fun currentRect(): RectF {
        val p = bandParams ?: return RectF()
        return RectF(0f, p.y.toFloat(), screenWidth.toFloat(), (p.y + p.height).toFloat())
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

    // ─── الإجراءات (ترس / ممحاة / سلة) ─────────────────────────────────────────

    private fun onEraserTapped() {
        // ✅ تبسيط: بتفعل أداة الممحاة الجزئية عشان تمسح يدوي؛ مش مقصورة هندسيًا على مربع الستارة بس
        drawingCanvas.switchTool(DrawingTool.PIXEL_ERASER, service.appPreferences.getToolState(DrawingTool.PIXEL_ERASER))
        service.toolbarManager.updateToolIcon(DrawingTool.PIXEL_ERASER)
        toast("أداة الممحاة اتفعلت — امسح اللي عايزه")
    }

    private fun onTrashTapped() {
        drawingCanvas.deleteStrokesIntersectingRect(currentRect())
    }

    private fun onPaletteTapped(anchor: View) {
        showSettingsPopup(anchor)
    }

    private fun onPenTapped(anchor: View) {
        showPenConfigPopup(anchor)
    }

    // ─── تصدير PDF ───────────────────────────────────────────────────────────

    private fun exportAsPdf() {
        val bmp = drawingCanvas.snapshotForCurtain(currentRect())
        if (bmp == null) { toast("مفيش حاجة داخل الستارة عشان تتحفظ"); return }

        val bgColor = service.appPreferences.curtainPdfBgColor
        val document = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(bmp.width, bmp.height, 1).create()
        val page = document.startPage(pageInfo)
        page.canvas.drawColor(bgColor)
        page.canvas.drawBitmap(bmp, 0f, 0f, null)
        document.finishPage(page)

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
                    toast("اتحفظ في Downloads/DrawOn")
                } else toast("حصل خطأ في الحفظ")
            } else {
                @Suppress("DEPRECATION")
                val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "DrawOn")
                if (!dir.exists()) dir.mkdirs()
                val file = File(dir, fileName)
                FileOutputStream(file).use { document.writeTo(it) }
                toast("اتحفظ في ${file.path}")
            }
        } catch (e: Exception) {
            e.printStackTrace(); toast("فشل حفظ الـ PDF")
        } finally {
            document.close()
            bmp.recycle()
        }
    }

    // ─── Settings Popup ──────────────────────────────────────────────────────

    private fun showSettingsPopup(anchor: View) {
        val prefs = service.appPreferences
        val ctx = service

        val root = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(14), dp(16), dp(14))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#F21E1E1E"))
                cornerRadius = dp(14).toFloat()
            }
        }

        fun sectionLabel(text: String) {
            root.addView(TextView(ctx).apply {
                this.text = text
                setTextColor(Color.WHITE)
                textSize = 13f
                setPadding(0, dp(8), 0, dp(4))
            })
        }

        // لون الستارة
        sectionLabel("لون الستارة")
        val fillColors = intArrayOf(
            Color.parseColor("#4DFFFFFF"), Color.parseColor("#4D2196F3"), Color.parseColor("#4D4CAF50"),
            Color.parseColor("#4DFFC107"), Color.parseColor("#4DF44336"), Color.parseColor("#4D9C27B0")
        )
        root.addView(colorSwatchRow(fillColors) { color ->
            prefs.curtainFillColor = color
            bandView?.invalidate()
        })

        // الحدود: تفعيل + سمك
        val borderRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(10), 0, 0)
        }
        borderRow.addView(TextView(ctx).apply {
            text = "الحدود"; setTextColor(Color.WHITE); textSize = 13f
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        })
        val borderSwitch = Switch(ctx).apply { isChecked = prefs.curtainBorderEnabled }
        borderRow.addView(borderSwitch)
        root.addView(borderRow)

        sectionLabel("سمك الخط")
        val widthSeek = SeekBar(ctx).apply {
            max = 9; progress = (prefs.curtainBorderWidth - 1f).toInt().coerceIn(0, 9)
        }
        root.addView(widthSeek)

        borderSwitch.setOnCheckedChangeListener { _, checked ->
            prefs.curtainBorderEnabled = checked; bandView?.invalidate()
        }
        widthSeek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) {
                prefs.curtainBorderWidth = (p + 1).toFloat(); bandView?.invalidate()
            }
            override fun onStartTrackingTouch(sb: SeekBar?) {}
            override fun onStopTrackingTouch(sb: SeekBar?) {}
        })

        // لون خلفية الـ PDF
        sectionLabel("لون خلفية الـ PDF")
        val pdfColors = intArrayOf(Color.WHITE, Color.parseColor("#F5F5DC"), Color.parseColor("#1E1E1E"), Color.TRANSPARENT)
        root.addView(colorSwatchRow(pdfColors) { color -> prefs.curtainPdfBgColor = color })

        // زرار الحفظ
        val saveBtn = TextView(ctx).apply {
            text = "حفظ كـ PDF"
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            textSize = 14f
            setPadding(0, dp(12), 0, dp(12))
            setBackgroundColor(Color.parseColor("#2196F3"))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(12)
            }
        }
        root.addView(saveBtn)

        val popup = PopupWindow(root, dp(230), FrameLayout.LayoutParams.WRAP_CONTENT, true)
        saveBtn.setOnClickListener { exportAsPdf(); popup.dismiss() }
        popup.showAsDropDown(anchor, 0, -dp(10))
    }

    /** ✅ بانل صغير لاختيار شكل وسمك طرف الممحاة */
    private fun showPenConfigPopup(anchor: View) {
        val prefs = service.appPreferences
        val ctx = service

        val root = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(14), dp(16), dp(14))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#F21E1E1E"))
                cornerRadius = dp(14).toFloat()
            }
        }

        root.addView(TextView(ctx).apply {
            text = "شكل طرف الممحاة"; setTextColor(Color.WHITE); textSize = 13f
            setPadding(0, 0, 0, dp(6))
        })

        val shapeRow = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
        val roundBtn = shapeToggleButton("دائري", !prefs.eraserTipSquare)
        val squareBtn = shapeToggleButton("مربع", prefs.eraserTipSquare)
        roundBtn.setOnClickListener {
            prefs.eraserTipSquare = false; drawingCanvas.setEraserTipShape(false)
            roundBtn.isSelected = true; squareBtn.isSelected = false
            roundBtn.alpha = 1f; squareBtn.alpha = 0.5f
        }
        squareBtn.setOnClickListener {
            prefs.eraserTipSquare = true; drawingCanvas.setEraserTipShape(true)
            squareBtn.isSelected = true; roundBtn.isSelected = false
            squareBtn.alpha = 1f; roundBtn.alpha = 0.5f
        }
        shapeRow.addView(roundBtn); shapeRow.addView(squareBtn)
        root.addView(shapeRow)

        root.addView(TextView(ctx).apply {
            text = "سمك خط الممحاة"; setTextColor(Color.WHITE); textSize = 13f
            setPadding(0, dp(10), 0, dp(4))
        })
        val state = prefs.getToolState(DrawingTool.PIXEL_ERASER)
        val widthSeek = SeekBar(ctx).apply { max = 80; progress = state.strokeWidth.toInt().coerceIn(4, 84) - 4 }
        widthSeek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) {
                val newState = ToolState(Color.TRANSPARENT, (p + 4).toFloat(), 255, LineStyle.SOLID)
                prefs.saveToolState(DrawingTool.PIXEL_ERASER, newState)
                if (drawingCanvas.currentTool == DrawingTool.PIXEL_ERASER) {
                    drawingCanvas.switchTool(DrawingTool.PIXEL_ERASER, newState)
                }
            }
            override fun onStartTrackingTouch(sb: SeekBar?) {}
            override fun onStopTrackingTouch(sb: SeekBar?) {}
        })
        root.addView(widthSeek)

        val popup = PopupWindow(root, dp(220), FrameLayout.LayoutParams.WRAP_CONTENT, true)
        popup.showAsDropDown(anchor, 0, -dp(10))
    }

    private fun shapeToggleButton(label: String, selected: Boolean): TextView = TextView(service).apply {
        text = label; setTextColor(Color.WHITE); textSize = 13f; gravity = Gravity.CENTER
        isSelected = selected; alpha = if (selected) 1f else 0.5f
        setPadding(dp(14), dp(8), dp(14), dp(8))
        layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(6) }
        background = GradientDrawable().apply { cornerRadius = dp(8).toFloat(); setColor(Color.parseColor("#33FFFFFF")) }
    }

    private fun colorSwatchRow(colors: IntArray, onPick: (Int) -> Unit): LinearLayout {
        val row = LinearLayout(service).apply { orientation = LinearLayout.HORIZONTAL }
        colors.forEach { c ->
            val swatch = View(service).apply {
                layoutParams = LinearLayout.LayoutParams(dp(26), dp(26)).apply { marginEnd = dp(8) }
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(if (c == Color.TRANSPARENT) Color.DKGRAY else c)
                    setStroke(dp(1), Color.WHITE)
                }
                setOnClickListener { onPick(c) }
            }
            row.addView(swatch)
        }
        return row
    }

    // ─── View الستارة نفسها ──────────────────────────────────────────────────

    inner class BandView(context: android.content.Context) : FrameLayout(context) {

        private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#CC000000") }

        private var dragMode = 0 // 0=none 1=move(handle) 2=resize(bottom grip)
        private var startRawY = 0f
        private var startWindowY = 0
        private var startWindowHeight = 0

        init {
            setWillNotDraw(false)
            buildChildren()
        }

        private fun buildChildren() {
            // صف فوق في النص: الكبسولة (تحريك) + جنبها أيقونة الألوان
            val topRow = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                layoutParams = LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, Gravity.CENTER)
            }

            val handle = View(context).apply {
                layoutParams = LinearLayout.LayoutParams(dp(56), dp(18)).apply { marginEnd = dp(8) }
                background = GradientDrawable().apply {
                    cornerRadius = dp(9).toFloat()
                    setColor(Color.parseColor("#AAFFFFFF"))
                }
            }
            handle.setOnTouchListener { _, event -> handleDrag(event) }
            topRow.addView(handle)

            val paletteIcon = ImageView(context).apply {
                layoutParams = LinearLayout.LayoutParams(dp(32), dp(32))
                setPadding(dp(5), dp(5), dp(5), dp(5))
                setImageResource(R.drawable.ic_palette)
                setColorFilter(Color.WHITE)
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.parseColor("#88000000"))
                }
                isClickable = true; isFocusable = true
                setOnClickListener { onPaletteTapped(this) }
            }
            topRow.addView(paletteIcon)
            addView(topRow)

            // مقبض تغيير الحجم من تحت
            val resizeGrip = View(context).apply {
                layoutParams = LayoutParams(dp(44), dp(14), Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL).apply {
                    bottomMargin = dp(2)
                }
                background = GradientDrawable().apply {
                    cornerRadius = dp(7).toFloat()
                    setColor(Color.parseColor("#88FFFFFF"))
                }
            }
            resizeGrip.setOnTouchListener { _, event -> resizeDrag(event) }
            addView(resizeGrip)

            // ترتيب الأيقونات (من فوق لتحت): القلم (شكل/سمك الممحاة)، الممحاة، السلة
            val iconsCol = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, Gravity.BOTTOM or Gravity.START).apply {
                    marginStart = dp(10); bottomMargin = dp(10)
                }
            }
            val penIcon = makeIconButton(R.drawable.ic_pen) { v -> onPenTapped(v) }
            val eraserIcon = makeIconButton(R.drawable.ic_pixel_eraser) { onEraserTapped() }
            val trashIcon = makeIconButton(R.drawable.ic_trash) { onTrashTapped() }
            iconsCol.addView(penIcon)
            iconsCol.addView(spacer())
            iconsCol.addView(eraserIcon)
            iconsCol.addView(spacer())
            iconsCol.addView(trashIcon)
            addView(iconsCol)
        }

        private fun spacer(): View = View(context).apply {
            layoutParams = LinearLayout.LayoutParams(dp(1), dp(6))
        }

        private fun makeIconButton(resId: Int, onClick: (View) -> Unit): ImageView =
            ImageView(context).apply {
                layoutParams = LinearLayout.LayoutParams(dp(38), dp(38))
                setPadding(dp(8), dp(8), dp(8), dp(8))
                setImageResource(resId)
                setColorFilter(Color.WHITE)
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.parseColor("#66000000"))
                }
                isClickable = true; isFocusable = true
                setOnClickListener { onClick(this) }
            }

        private fun handleDrag(event: MotionEvent): Boolean {
            val p = bandParams ?: return false
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    dragMode = 1; startRawY = event.rawY; startWindowY = p.y
                    return true
                }
                MotionEvent.ACTION_MOVE -> {
                    if (dragMode != 1) return false
                    val dy = event.rawY - startRawY
                    val maxY = (screenHeight - p.height).coerceAtLeast(0)
                    p.y = (startWindowY + dy.toInt()).coerceIn(0, maxY)
                    updateLayout()
                    return true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    dragMode = 0
                    service.appPreferences.curtainTop = p.y.toFloat()
                    return true
                }
            }
            return false
        }

        private fun resizeDrag(event: MotionEvent): Boolean {
            val p = bandParams ?: return false
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    dragMode = 2; startRawY = event.rawY; startWindowHeight = p.height
                    return true
                }
                MotionEvent.ACTION_MOVE -> {
                    if (dragMode != 2) return false
                    val dy = event.rawY - startRawY
                    val maxHeight = (screenHeight - p.y).coerceAtLeast(dp(MIN_HEIGHT_DP))
                    p.height = (startWindowHeight + dy.toInt()).coerceIn(dp(MIN_HEIGHT_DP), maxHeight)
                    updateLayout()
                    return true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    dragMode = 0
                    service.appPreferences.curtainHeight = p.height.toFloat()
                    return true
                }
            }
            return false
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val prefs = service.appPreferences
            fillPaint.color = prefs.curtainFillColor
            canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), fillPaint)

            if (prefs.curtainBorderEnabled) {
                val bw = prefs.curtainBorderWidth * density
                borderPaint.strokeWidth = bw
                canvas.drawLine(0f, bw / 2f, width.toFloat(), bw / 2f, borderPaint)
                canvas.drawLine(0f, height - bw / 2f, width.toFloat(), height - bw / 2f, borderPaint)
            }
        }
    }
}
