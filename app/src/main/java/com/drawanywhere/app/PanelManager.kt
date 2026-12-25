package com.drawOn.app

import android.animation.ObjectAnimator
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.*
import android.widget.*
import androidx.viewpager2.widget.ViewPager2

/** ✅ enum عادي ظاهر (مش private) — بيمنع أي مشاكل Visibility مستقبلية لو احتجنا نستخدمه برا الملف ده */
enum class PanelType { TOOLS, COLOR, SETTINGS, PEN_NIBS }

class PanelManager(
    private val service: DrawingService,
    private val windowManager: WindowManager
) {
    lateinit var drawingCanvas: DrawingCanvas
    lateinit var toolbarManager: ToolbarManager

    private val panelViews = mutableMapOf<PanelType, View>()
    private val mainHandler = Handler(Looper.getMainLooper())

    private val toolStates = mutableMapOf<DrawingTool, ToolState>()

    private val nibIconToTool = mapOf(
        R.id.nib_pen         to DrawingTool.PEN,
        R.id.nib_calligraphy to DrawingTool.CALLIGRAPHY,
        R.id.nib_matte       to DrawingTool.MATTE_PEN,
        R.id.nib_brush       to DrawingTool.BRUSH,
        R.id.nib_highlighter to DrawingTool.HIGHLIGHTER,
        R.id.nib_laser       to DrawingTool.LASER
    )

    init {
        DrawingTool.entries.forEach { tool -> toolStates[tool] = service.appPreferences.getToolState(tool) }
    }

    fun isOpen(type: PanelType): Boolean = panelViews[type] != null

    fun dismissAll() {
        PanelType.entries.forEach { dismiss(it) }
    }

    /** ✅ Hard Gate — بينضف الحالة والـ Map فوراً قبل إزالة الـ View الفعلي من الـ WindowManager */
    fun dismiss(type: PanelType) {
        val view = panelViews[type] ?: return
        panelViews.remove(type)
        mainHandler.post {
            try { windowManager.removeView(view) }
            catch (e: Exception) { e.printStackTrace() }
        }
    }

    private fun dismissAllExcept(type: PanelType) {
        PanelType.entries.filter { it != type }.forEach { dismiss(it) }
    }

    private fun togglePanel(type: PanelType, showFn: () -> Unit) {
        if (isOpen(type)) {
            dismiss(type)
        } else {
            dismissAllExcept(type)
            showFn()
        }
    }

    // ─── القائمة الأساسية (Click عادي) ─────────────────────────────────────────

    fun toggleToolsPanel() = togglePanel(PanelType.TOOLS) { showToolsPanel() }

    private fun showToolsPanel() {
        val v = inflate(R.layout.popup_tools_list_container)
        panelViews[PanelType.TOOLS] = v
        val pager = v.findViewById<ViewPager2>(R.id.tools_pager)
        val dot0 = v.findViewById<View>(R.id.tools_dot_0); val dot1 = v.findViewById<View>(R.id.tools_dot_1)
        val dot2 = v.findViewById<View>(R.id.tools_dot_2)
        val adapter = ToolsListPagerAdapter(
            onPage1Ready = { page -> bindToolsListPage(page) },
            onPage2Ready = { page -> bindToolsListPage(page) },
            onPage3Ready = { page -> bindToolsListPage(page) }
        )
        pager?.adapter = adapter; pager?.offscreenPageLimit = 2
        pager?.registerOnPageChangeCallback(object : ViewPager2.OnPageChangeCallback() {
            override fun onPageSelected(position: Int) {
                dot0?.setBackgroundResource(if (position == 0) R.drawable.bg_dot_active else R.drawable.bg_dot_inactive)
                dot1?.setBackgroundResource(if (position == 1) R.drawable.bg_dot_active else R.drawable.bg_dot_inactive)
                dot2?.setBackgroundResource(if (position == 2) R.drawable.bg_dot_active else R.drawable.bg_dot_inactive)
            }
        })
        addPanel(v, PanelType.TOOLS, anchorTo = PanelAnchor.TOOLS_BUTTON)
    }

    private fun bindToolsListPage(page: View) {
        val toolButtons = listOf(
            DrawingTool.PEN           to R.id.tool_pen,
            DrawingTool.LASER         to R.id.tool_laser,
            DrawingTool.RECTANGLE     to R.id.tool_rectangle,
            DrawingTool.ELLIPSE       to R.id.tool_ellipse,
            DrawingTool.STROKE_ERASER to R.id.tool_stroke_eraser,
            DrawingTool.PIXEL_ERASER  to R.id.tool_pixel_eraser,
            DrawingTool.MATTE_PEN     to R.id.tool_matte_pen,
            DrawingTool.BRUSH         to R.id.tool_brush,
            DrawingTool.HIGHLIGHTER   to R.id.tool_highlighter,
            DrawingTool.CALLIGRAPHY   to R.id.tool_calligraphy,
            DrawingTool.LASSO         to R.id.tool_lasso,
            DrawingTool.LINE          to R.id.tool_line,
            DrawingTool.ARROW         to R.id.tool_arrow,
            DrawingTool.TRIANGLE      to R.id.tool_triangle,
            DrawingTool.STAR          to R.id.tool_star
        )
        for ((tool, id) in toolButtons) {
            val btn = page.findViewById<TextView>(id) ?: continue
            val isActive = drawingCanvas.currentTool == tool
            btn.setBackgroundResource(if (isActive) R.drawable.bg_tool_item_selected else R.drawable.bg_tool_item_default)
            btn.setTextColor(if (isActive) service.getColor(R.color.tool_item_text_selected) else service.getColor(R.color.tool_item_text_default))
            btn.setOnClickListener { selectTool(tool) }
        }
    }

    private fun selectTool(tool: DrawingTool) {
        drawingCanvas.switchTool(tool, currentStateFor(tool))
        toolbarManager.updateColorDot(currentStateFor(tool).color)
        toolbarManager.updateToolIcon(tool)
        dismiss(PanelType.TOOLS)
    }

    // ─── Pen Nibs Popup (Long-Press) ───────────────────────────────────────────

    fun togglePenNibsPopup() = togglePanel(PanelType.PEN_NIBS) { showPenNibsPopup() }

    private fun showPenNibsPopup() {
        val v = inflate(R.layout.popup_pen_nibs_container)
        panelViews[PanelType.PEN_NIBS] = v

        val pager = v.findViewById<ViewPager2>(R.id.pen_nibs_pager)
        val dot0  = v.findViewById<View>(R.id.pen_nibs_dot_0)
        val dot1  = v.findViewById<View>(R.id.pen_nibs_dot_1)

        val startTool = if (drawingCanvas.currentTool in nibIconToTool.values) drawingCanvas.currentTool else DrawingTool.PEN

        val adapter = PenNibsPagerAdapter(
            onPage1Ready = { page -> bindPenNibsPage1(page, startTool) },
            onPage2Ready = { page -> bindPenNibsPage2(page, startTool) }
        )
        pager?.adapter = adapter
        pager?.offscreenPageLimit = 2

        pager?.registerOnPageChangeCallback(object : ViewPager2.OnPageChangeCallback() {
            override fun onPageSelected(position: Int) {
                dot0?.setBackgroundResource(if (position == 0) R.drawable.bg_dot_active else R.drawable.bg_dot_inactive)
                dot1?.setBackgroundResource(if (position == 1) R.drawable.bg_dot_active else R.drawable.bg_dot_inactive)
            }
        })

        addPanel(v, PanelType.PEN_NIBS, anchorTo = PanelAnchor.TOOLS_BUTTON)
    }

    private fun bindPenNibsPage1(page: View, selectedTool: DrawingTool) {
        page.findViewById<TextView>(R.id.tv_pen_nibs_title)?.text = selectedTool.displayName

        val density = service.resources.displayMetrics.density
        val raiseDistance = 10f * density

        for ((iconId, tool) in nibIconToTool) {
            val icon = page.findViewById<ImageView>(iconId) ?: continue
            val isSelected = tool == selectedTool

            ObjectAnimator.ofFloat(icon, View.TRANSLATION_Y, icon.translationY, if (isSelected) -raiseDistance else 0f)
                .apply { duration = 180L; start() }
            icon.alpha = if (isSelected) 1f else 0.6f

            icon.setOnClickListener {
                drawingCanvas.switchTool(tool, currentStateFor(tool))
                toolbarManager.updateColorDot(currentStateFor(tool).color)
                toolbarManager.updateToolIcon(tool)
                bindPenNibsPage1(page, tool)
            }
        }

        val widthLabel = page.findViewById<TextView>(R.id.label_pen_width_value)
        page.findViewById<SeekBar>(R.id.seek_pen_width)?.apply {
            setOnSeekBarChangeListener(null)
            val st = currentStateFor(drawingCanvas.currentTool)
            max = 95; progress = (st.strokeWidth - 5f).toInt().coerceIn(0, 95)
            widthLabel?.text = "${st.strokeWidth.toInt()}px"
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, p: Int, f: Boolean) {
                    val w = p + 5f
                    widthLabel?.text = "${w.toInt()}px"
                    val state = currentStateFor(drawingCanvas.currentTool)
                    state.strokeWidth = w
                    service.appPreferences.saveToolState(drawingCanvas.currentTool, state)
                    if (drawingCanvas.currentTool != DrawingTool.LASER) drawingCanvas.currentStrokeWidth = w
                }
                override fun onStartTrackingTouch(s: SeekBar?) {}
                override fun onStopTrackingTouch(s: SeekBar?) {}
            })
        }

        val opacityLabel = page.findViewById<TextView>(R.id.label_pen_opacity_value)
        page.findViewById<SeekBar>(R.id.seek_pen_opacity)?.apply {
            setOnSeekBarChangeListener(null)
            val st = currentStateFor(drawingCanvas.currentTool)
            max = 100; progress = ((st.opacity / 255f) * 100).toInt().coerceIn(0, 100)
            opacityLabel?.text = "$progress%"
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, p: Int, f: Boolean) {
                    opacityLabel?.text = "$p%"
                    val op = ((p / 100f) * 255f).toInt().coerceIn(0, 255)
                    val state = currentStateFor(drawingCanvas.currentTool)
                    state.opacity = op
                    service.appPreferences.saveToolState(drawingCanvas.currentTool, state)
                    drawingCanvas.currentOpacity = op
                }
                override fun onStartTrackingTouch(s: SeekBar?) {}
                override fun onStopTrackingTouch(s: SeekBar?) {}
            })
        }

        val quickColorIds = listOf(R.id.pen_color_01, R.id.pen_color_02, R.id.pen_color_03, R.id.pen_color_04, R.id.pen_color_05, R.id.pen_color_06)
        quickColorIds.forEach { id ->
            page.findViewById<View>(id)?.setOnClickListener {
                val bg = it.background
                val color = (bg as? android.graphics.drawable.ColorDrawable)?.color ?: Color.RED
                applySharedColor(color)
            }
        }
    }

    private fun bindPenNibsPage2(page: View, selectedTool: DrawingTool) {
        val tool = drawingCanvas.currentTool.let { if (it in nibIconToTool.values) it else selectedTool }
        val state = currentStateFor(tool)

        val picker     = page.findViewById<HsvColorPickerView>(R.id.hsv_picker)
        val tvHex      = page.findViewById<TextView>(R.id.tv_hex_value)
        val seekBright = page.findViewById<SeekBar>(R.id.seek_brightness)
        val applyBtn   = page.findViewById<View>(R.id.btn_apply)

        picker?.setColor(state.color)
        tvHex?.text = toHex(state.color)
        picker?.onColorChanged = { color -> tvHex?.text = toHex(color); applySharedColor(color) }

        val hsv = FloatArray(3)
        Color.colorToHSV(state.color, hsv)
        seekBright?.setOnSeekBarChangeListener(null)
        seekBright?.apply {
            max = 100; progress = (hsv[2] * 100).toInt()
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, p: Int, f: Boolean) {
                    picker?.setBrightness(p / 100f)
                    tvHex?.text = toHex(picker?.getSelectedColor() ?: state.color)
                }
                override fun onStartTrackingTouch(s: SeekBar?) {}
                override fun onStopTrackingTouch(s: SeekBar?) {}
            })
        }

        applyBtn?.setOnClickListener {
            val color = picker?.getSelectedColor() ?: state.color
            applySharedColor(color)
            dismiss(PanelType.PEN_NIBS)
        }
    }

    private fun applySharedColor(color: Int) {
        val tool = drawingCanvas.currentTool
        if (tool == DrawingTool.HIGHLIGHTER) {
            service.appPreferences.highlighterColor = color
        } else if (tool != DrawingTool.LASER) {
            service.appPreferences.updateGlobalPenColor(color)
        }
        drawingCanvas.currentColor = color
        toolbarManager.updateColorDot(color)
        toolStates[tool] = currentStateFor(tool).apply { this.color = color }
    }

    private fun currentStateFor(tool: DrawingTool): ToolState =
        toolStates.getOrPut(tool) { service.appPreferences.getToolState(tool) }.also {
            if (tool != DrawingTool.HIGHLIGHTER && tool != DrawingTool.LASER) it.color = service.appPreferences.globalPenColor
            if (tool == DrawingTool.HIGHLIGHTER) it.color = service.appPreferences.highlighterColor
        }

    // ─── Color Panel ────────────────────────────────────────────────────────

    fun toggleColorPanel() = togglePanel(PanelType.COLOR) { showColorPanel() }

    private fun showColorPanel() {
        val v = inflate(R.layout.popup_unified_container)
        panelViews[PanelType.COLOR] = v
        val pager = v.findViewById<ViewPager2>(R.id.unified_pager)
        val dot0 = v.findViewById<View>(R.id.unified_dot_0); val dot1 = v.findViewById<View>(R.id.unified_dot_1)
        val adapter = ColorPagerAdapter(
            onPage1Ready = { page -> bindColorPage1(page) },
            onPage2Ready = { page -> bindColorPage2(page) }
        )
        pager?.adapter = adapter; pager?.offscreenPageLimit = 2
        pager?.registerOnPageChangeCallback(object : ViewPager2.OnPageChangeCallback() {
            override fun onPageSelected(position: Int) {
                dot0?.setBackgroundResource(if (position == 0) R.drawable.bg_dot_active else R.drawable.bg_dot_inactive)
                dot1?.setBackgroundResource(if (position == 1) R.drawable.bg_dot_active else R.drawable.bg_dot_inactive)
            }
        })
        addPanel(v, PanelType.COLOR, anchorTo = PanelAnchor.COLOR_DOT)
    }

    private fun bindColorPage1(page: View) {
        page.findViewById<View>(R.id.view_current_color)?.setBackgroundColor(drawingCanvas.currentColor)
        val swatchIds = listOf(R.id.color_01, R.id.color_02, R.id.color_03, R.id.color_04, R.id.color_05, R.id.color_06,
            R.id.color_07, R.id.color_08, R.id.color_09, R.id.color_10, R.id.color_11, R.id.color_12,
            R.id.color_16, R.id.color_17, R.id.color_18, R.id.color_19, R.id.color_20)
        val colorResIds = listOf(R.color.preset_01, R.color.preset_02, R.color.preset_03, R.color.preset_04, R.color.preset_05, R.color.preset_06,
            R.color.preset_07, R.color.preset_08, R.color.preset_09, R.color.preset_10, R.color.preset_11, R.color.preset_12,
            R.color.preset_16, R.color.preset_17, R.color.preset_18, R.color.preset_19, R.color.preset_20)
        swatchIds.forEachIndexed { i, id ->
            page.findViewById<View>(id)?.let { sw ->
                val color = service.getColor(colorResIds[i])
                sw.setBackgroundColor(color)
                sw.setOnClickListener { applySharedColor(color); dismiss(PanelType.COLOR) }
            }
        }

        val state = currentStateFor(drawingCanvas.currentTool)
        val widthLabel = page.findViewById<TextView>(R.id.label_width_value)
        page.findViewById<SeekBar>(R.id.seek_width)?.apply {
            max = 95; progress = (state.strokeWidth - 5f).toInt().coerceIn(0, 95)
            widthLabel?.text = "${state.strokeWidth.toInt()}px"
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, p: Int, f: Boolean) {
                    val w = p + 5f; widthLabel?.text = "${w.toInt()}px"
                    drawingCanvas.currentStrokeWidth = w
                    val st = currentStateFor(drawingCanvas.currentTool); st.strokeWidth = w
                    service.appPreferences.saveToolState(drawingCanvas.currentTool, st)
                }
                override fun onStartTrackingTouch(s: SeekBar?) {}
                override fun onStopTrackingTouch(s: SeekBar?) {}
            })
        }

        val opacityLabel = page.findViewById<TextView>(R.id.label_opacity_value)
        page.findViewById<SeekBar>(R.id.seek_opacity)?.apply {
            val pct = (state.opacity / 255f * 100).toInt()
            max = 100; progress = pct
            opacityLabel?.text = "$pct%"
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, p: Int, f: Boolean) {
                    val alpha = (p / 100f * 255).toInt(); opacityLabel?.text = "$p%"
                    drawingCanvas.currentOpacity = alpha
                    val st = currentStateFor(drawingCanvas.currentTool); st.opacity = alpha
                    service.appPreferences.saveToolState(drawingCanvas.currentTool, st)
                }
                override fun onStartTrackingTouch(s: SeekBar?) {}
                override fun onStopTrackingTouch(s: SeekBar?) {}
            })
        }
    }

    private fun bindColorPage2(page: View) {
        val picker = page.findViewById<HsvColorPickerView>(R.id.hsv_picker)
        val tvHex = page.findViewById<TextView>(R.id.tv_hex_value)
        val seekBright = page.findViewById<SeekBar>(R.id.seek_brightness)
        val applyBtn = page.findViewById<View>(R.id.btn_apply)

        picker?.setColor(drawingCanvas.currentColor)
        tvHex?.text = toHex(drawingCanvas.currentColor)
        picker?.onColorChanged = { color -> tvHex?.text = toHex(color); applySharedColor(color) }

        val hsv = FloatArray(3)
        Color.colorToHSV(drawingCanvas.currentColor, hsv)
        seekBright?.apply {
            max = 100; progress = (hsv[2] * 100).toInt()
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, p: Int, f: Boolean) {
                    picker?.setBrightness(p / 100f)
                    tvHex?.text = toHex(picker?.getSelectedColor() ?: drawingCanvas.currentColor)
                }
                override fun onStartTrackingTouch(s: SeekBar?) {}
                override fun onStopTrackingTouch(s: SeekBar?) {}
            })
        }

        applyBtn?.setOnClickListener {
            applySharedColor(picker?.getSelectedColor() ?: drawingCanvas.currentColor)
            dismiss(PanelType.COLOR)
        }
    }

    // ─── Settings Panel ──────────────────────────────────────────────────────

    fun toggleSettingsPanel() = togglePanel(PanelType.SETTINGS) { showSettingsPanel() }

    private fun showSettingsPanel() {
        val v = inflate(R.layout.popup_unified_container)
        panelViews[PanelType.SETTINGS] = v
        val pager = v.findViewById<ViewPager2>(R.id.unified_pager)
        val dot0 = v.findViewById<View>(R.id.unified_dot_0); val dot1 = v.findViewById<View>(R.id.unified_dot_1)
        val adapter = SettingsPagerAdapter(onSettingsPageReady = { page -> bindSettingsPage(page) }, onAboutPageReady = { })
        pager?.adapter = adapter; pager?.offscreenPageLimit = 2
        pager?.registerOnPageChangeCallback(object : ViewPager2.OnPageChangeCallback() {
            override fun onPageSelected(position: Int) {
                dot0?.setBackgroundResource(if (position == 0) R.drawable.bg_dot_active else R.drawable.bg_dot_inactive)
                dot1?.setBackgroundResource(if (position == 1) R.drawable.bg_dot_active else R.drawable.bg_dot_inactive)
            }
        })
        addPanel(v, PanelType.SETTINGS, anchorTo = PanelAnchor.SETTINGS_BUTTON)
    }

    private fun bindSettingsPage(page: View) {
        val prefs = service.appPreferences
        val btnH = page.findViewById<TextView>(R.id.btn_horizontal); val btnV = page.findViewById<TextView>(R.id.btn_vertical)
        fun refreshOrient(o: ToolbarOrientation) {
            val sel = R.drawable.bg_setting_selected; val uns = R.drawable.bg_setting_unselected
            val selT = service.getColor(R.color.setting_selected_text); val unsT = service.getColor(R.color.setting_unselected_text)
            if (o == ToolbarOrientation.HORIZONTAL) { btnH?.setBackgroundResource(sel); btnH?.setTextColor(selT); btnV?.setBackgroundResource(uns); btnV?.setTextColor(unsT) }
            else { btnV?.setBackgroundResource(sel); btnV?.setTextColor(selT); btnH?.setBackgroundResource(uns); btnH?.setTextColor(unsT) }
        }
        refreshOrient(prefs.toolbarOrientation)
        btnH?.setOnClickListener { service.applyOrientation(ToolbarOrientation.HORIZONTAL); dismiss(PanelType.SETTINGS) }
        btnV?.setOnClickListener { service.applyOrientation(ToolbarOrientation.VERTICAL); dismiss(PanelType.SETTINGS) }
        page.findViewById<CheckBox>(R.id.chk_clear_on_hide)?.apply { isChecked = prefs.clearOnHide; setOnCheckedChangeListener { _, c -> prefs.clearOnHide = c } }
        page.findViewById<CheckBox>(R.id.chk_open_on_start)?.apply { isChecked = prefs.openOnStart; setOnCheckedChangeListener { _, c -> prefs.openOnStart = c } }
        page.findViewById<CheckBox>(R.id.chk_finger_drawing)?.apply { isChecked = prefs.fingerDrawing; setOnCheckedChangeListener { _, c -> prefs.fingerDrawing = c; service.refreshCanvasTouchMode() } }
        page.findViewById<View>(R.id.btn_quit)?.setOnClickListener { dismissAll(); service.stopSelf() }

        page.findViewById<View>(R.id.btn_contact_developer)?.setOnClickListener {
            openWhatsAppChat("201115168017")
        }

        page.findViewById<View>(R.id.btn_updates)?.setOnClickListener {
            openExternalLink("https://kemo-alamy.github.io/Website_Kemo_Developer/")
        }
    }

    private fun openWhatsAppChat(phoneWithCountryCode: String) {
        try {
            val uri = Uri.parse("https://wa.me/$phoneWithCountryCode")
            val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            service.startActivity(intent)
            dismissAll()
        } catch (e: Exception) { e.printStackTrace() }
    }

    private fun openExternalLink(url: String) {
        try {
            val uri = Uri.parse(url)
            val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            service.startActivity(intent)
            dismissAll()
        } catch (e: Exception) { e.printStackTrace() }
    }

    // ─── Helpers ─────────────────────────────────────────────────────────────

    private fun toHex(color: Int): String = "#%06X".format(0xFFFFFF and color)
    private fun inflate(id: Int): View = LayoutInflater.from(service).inflate(id, null)

    private enum class PanelAnchor { TOOLS_BUTTON, COLOR_DOT, SETTINGS_BUTTON }

    private fun addPanel(view: View, type: PanelType, anchorTo: PanelAnchor) {
        val params = buildPanelParams(anchorTo)
        mainHandler.post {
            try { windowManager.addView(view, params) }
            catch (e: Exception) { e.printStackTrace() }
        }
        view.setOnTouchListener { _, event ->
            if (event.action == MotionEvent.ACTION_OUTSIDE) {
                if (::drawingCanvas.isInitialized) drawingCanvas.suppressNextTouchGesture()
                dismiss(type)
                true
            } else false
        }
    }

    private fun buildPanelParams(anchorTo: PanelAnchor): WindowManager.LayoutParams {
        val isH = service.appPreferences.toolbarOrientation == ToolbarOrientation.HORIZONTAL
        val pxD = service.resources.displayMetrics.density
        val px = { dp: Int -> (dp * pxD).toInt() }
        val baseX = px(30); val baseY = px(80)
        val (offsetX, offsetY) = when (anchorTo) {
            PanelAnchor.TOOLS_BUTTON    -> if (isH) Pair(0, px(56)) else Pair(px(64), px(70))
            PanelAnchor.COLOR_DOT       -> if (isH) Pair(0, px(56)) else Pair(px(58), px(170))
            PanelAnchor.SETTINGS_BUTTON -> if (isH) Pair(px(-70), px(56)) else Pair(px(58), px(260))
        }
        return WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT, overlayType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                    or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                    or WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH
                    or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.TOP or Gravity.START; x = baseX + offsetX; y = baseY + offsetY }
    }

    private fun overlayType(): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        else @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE
}
