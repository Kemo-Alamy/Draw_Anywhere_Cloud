package com.flyai.app.service

import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService

/**
 * البلاطة (Tile) اللي بتظهر في بانل الإعدادات السريعة (زي اللي في صورتك
 * فيها DrawAnywhere وScreen recorder). دوسة واحدة عليها تشغّل أو توقف
 * الأيقونة العائمة بتاعة Fly AI من غير ما تفتح التطبيق أصلاً.
 */
class FlyAITileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        updateTileState()
    }

    override fun onClick() {
        super.onClick()
        if (BubbleState.isRunning) {
            stopBubble()
        } else {
            startBubble()
        }
        // تحديث فوري للشكل، والخدمة نفسها هتأكد الحالة تاني لما تشتغل/تقف فعليًا
        updateTileState()
    }

    private fun startBubble() {
        val intent = Intent(this, FloatingBubbleService::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(intent)
        } else {
            startService(intent)
        }
    }

    private fun stopBubble() {
        val intent = Intent(this, FloatingBubbleService::class.java).apply {
            action = FloatingBubbleService.ACTION_STOP_BUBBLE
        }
        startService(intent)
    }

    private fun updateTileState() {
        val tile = qsTile ?: return
        tile.state = if (BubbleState.isRunning) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.label = getString(com.flyai.app.R.string.app_name)
        tile.updateTile()
    }
}
