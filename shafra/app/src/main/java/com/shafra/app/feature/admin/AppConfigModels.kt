package com.shafra.app.feature.admin

const val ADMIN_EMAIL = "kareemammar2025@gmail.com"
const val DEFAULT_UPDATE_URL = "https://website-kemo-developer-3d.vercel.app/"

data class AppConfig(
    val latestVersionCode: Int = 1,
    val latestVersionName: String = "1.0.0",
    val updateUrl: String = DEFAULT_UPDATE_URL,
    val updateMessage: String = "",
    val forceUpdate: Boolean = false,
    val broadcastId: String = "",
    val broadcastTitle: String = "",
    val broadcastMessage: String = ""
) {
    fun hasUpdateFor(currentVersionCode: Int): Boolean =
        latestVersionCode > currentVersionCode && updateUrl.isNotBlank()

    fun hasUnseenBroadcast(lastSeenId: String): Boolean =
        broadcastId.isNotBlank() && broadcastMessage.isNotBlank() && broadcastId != lastSeenId
}

fun isAdminUser(email: String?): Boolean =
    email?.trim()?.equals(ADMIN_EMAIL, ignoreCase = true) == true
