package com.drawOn.app

import android.app.PendingIntent
import android.content.Intent
import android.graphics.drawable.Icon
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService

/**
 * ✅ بلاطة (Tile) في ستارة الإشعارات — بتفتح/تقفل الشريط العائم بتاع DrawOn
 * بضغطة واحدة من غير ما تفتح التطبيق، بالظبط زي اللي كانت DrawAnywhere بتعمله.
 */
class DrawTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        refreshTile()
    }

    override fun onClick() {
        super.onClick()
        when {
            DrawingService.isRunning -> stopService(Intent(this, DrawingService::class.java))
            Settings.canDrawOverlays(this) -> startDrawingService()
            else -> requestOverlayPermission()
        }
        refreshTile()
    }

    private fun startDrawingService() {
        val intent = Intent(this, DrawingService::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(intent)
        } else {
            @Suppress("DEPRECATION")
            startService(intent)
        }
    }

    private fun requestOverlayPermission() {
        val permIntent = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))
        when {
            Build.VERSION.SDK_INT >= 34 -> {
                val pi = PendingIntent.getActivity(
                    this, 0, permIntent,
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
                )
                startActivityAndCollapse(pi)
            }
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.N -> {
                @Suppress("DEPRECATION")
                startActivityAndCollapse(permIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
            else -> startActivity(permIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    private fun refreshTile() {
        qsTile?.apply {
            state = if (DrawingService.isRunning) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
            icon = Icon.createWithResource(this@DrawTileService, R.drawable.ic_pen)
            updateTile()
        }
    }
}
