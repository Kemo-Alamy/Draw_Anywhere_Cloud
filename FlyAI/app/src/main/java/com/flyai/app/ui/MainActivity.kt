package com.flyai.app.ui

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.appcompat.app.AppCompatActivity
import androidx.activity.result.contract.ActivityResultContracts
import android.widget.Button
import android.widget.TextView
import androidx.core.content.ContextCompat
import android.content.pm.PackageManager
import com.flyai.app.R
import com.flyai.app.service.FlyAccessibilityService
import com.flyai.app.service.FloatingBubbleService

class MainActivity : AppCompatActivity() {

    private lateinit var statusText: TextView
    private lateinit var btnGrantOverlay: Button
    private lateinit var btnToggleBubble: Button

    private var isServiceRunning = false

    private val micPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) startBubbleService() else updateStatus()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        statusText = findViewById(R.id.statusText)
        btnGrantOverlay = findViewById(R.id.btnGrantOverlay)
        btnToggleBubble = findViewById(R.id.btnToggleBubble)

        btnGrantOverlay.setOnClickListener { requestOverlayPermission() }
        btnToggleBubble.setOnClickListener { toggleBubble() }
        findViewById<Button>(R.id.btnSettings).setOnClickListener {
            startActivity(Intent(this, SettingsActivity::class.java))
        }
        findViewById<Button>(R.id.btnOpenChat).setOnClickListener {
            startActivity(Intent(this, ChatActivity::class.java))
        }
        findViewById<Button>(R.id.btnAccessibility).setOnClickListener {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }
    }

    override fun onResume() {
        super.onResume()
        updateStatus()
    }

    private fun hasOverlayPermission(): Boolean =
        Settings.canDrawOverlays(this)

    private fun hasMicPermission(): Boolean =
        ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED

    private fun requestOverlayPermission() {
        if (!hasOverlayPermission()) {
            val intent = Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:$packageName")
            )
            startActivity(intent)
        }
    }

    private fun toggleBubble() {
        if (!hasOverlayPermission()) {
            requestOverlayPermission()
            return
        }
        if (!hasMicPermission()) {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            return
        }

        if (isServiceRunning) {
            stopBubbleService()
        } else {
            startBubbleService()
        }
    }

    private fun startBubbleService() {
        val intent = Intent(this, FloatingBubbleService::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(intent)
        } else {
            startService(intent)
        }
        isServiceRunning = true
        updateStatus()
    }

    private fun stopBubbleService() {
        val intent = Intent(this, FloatingBubbleService::class.java).apply {
            action = FloatingBubbleService.ACTION_STOP_BUBBLE
        }
        startService(intent)
        isServiceRunning = false
        updateStatus()
    }

    private fun updateStatus() {
        val overlayOk = hasOverlayPermission()
        val micOk = hasMicPermission()

        val accessibilityOk = FlyAccessibilityService.isConnected()

        statusText.text = buildString {
            append(if (overlayOk) "✅ صلاحية الظهور فوق التطبيقات: مفعّلة\n" else "❌ صلاحية الظهور فوق التطبيقات: محتاجة تفعيل\n")
            append(if (micOk) "✅ صلاحية الميكروفون: مفعّلة\n" else "❌ صلاحية الميكروفون: محتاجة تفعيل\n")
            append(if (accessibilityOk) "✅ إمكانية الوصول (للتنفيذ الفعلي): مفعّلة" else "⚪ إمكانية الوصول (للتنفيذ الفعلي): اختياري، لسه مش مفعّلة")
        }

        btnGrantOverlay.isEnabled = !overlayOk
        btnToggleBubble.text = getString(
            if (isServiceRunning) R.string.stop_bubble else R.string.start_bubble
        )
    }
}
