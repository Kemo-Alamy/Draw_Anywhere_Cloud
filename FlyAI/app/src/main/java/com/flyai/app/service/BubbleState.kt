package com.flyai.app.service

/** علم بسيط يتشاركه الـ Service والـ Tile عشان يعرفوا حالة بعض. */
object BubbleState {
    @Volatile
    var isRunning: Boolean = false
}
