package com.shafra.app.feature.admin

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.shafra.app.core.theme.ShafraColors

@Composable
fun AppUpdateDialog(
    config: AppConfig,
    currentVersionName: String,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current

    Dialog(
        onDismissRequest = { if (!config.forceUpdate) onDismiss() },
        properties = DialogProperties(
            dismissOnBackPress = !config.forceUpdate,
            dismissOnClickOutside = !config.forceUpdate,
            usePlatformDefaultWidth = false
        )
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp),
            shape = RoundedCornerShape(28.dp),
            color = ShafraColors.Surface,
            border = BorderStroke(
                1.8.dp,
                Brush.linearGradient(
                    listOf(ShafraColors.GoldLight, ShafraColors.VioletGlow, ShafraColors.GoldLight)
                )
            )
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                listOf(
                                    ShafraColors.GoldLight.copy(alpha = 0.35f),
                                    ShafraColors.VioletGlow.copy(alpha = 0.15f)
                                )
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.RocketLaunch,
                        contentDescription = null,
                        tint = ShafraColors.GoldLight,
                        modifier = Modifier.size(36.dp)
                    )
                }

                Spacer(Modifier.height(14.dp))

                Text(
                    text = "تحديث جديد متاح! 🚀",
                    color = ShafraColors.IvoryText,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.ExtraBold,
                    textAlign = TextAlign.Center
                )

                Spacer(Modifier.height(8.dp))

                Surface(
                    shape = RoundedCornerShape(99.dp),
                    color = ShafraColors.VioletGlow.copy(alpha = 0.2f),
                    border = BorderStroke(1.dp, ShafraColors.GoldLight.copy(alpha = 0.6f))
                ) {
                    Text(
                        text = "الإصدار الحالي $currentVersionName  ←  الإصدار الجديد ${config.latestVersionName}",
                        color = ShafraColors.GoldLight,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                    )
                }

                Spacer(Modifier.height(16.dp))

                Text(
                    text = config.updateMessage.ifBlank {
                        "في نسخة جديدة من Shafra فيها تحسينات وألغاز أكتر! حدّث التطبيق دلوقتي عشان تستمتع بآخر المميزات."
                    },
                    color = ShafraColors.SecondaryText,
                    fontSize = 15.sp,
                    lineHeight = 23.sp,
                    textAlign = TextAlign.Center
                )

                Spacer(Modifier.height(22.dp))

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color.Transparent,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(ShafraColors.GoldGradient)
                        .clickable {
                            runCatching {
                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(config.updateUrl))
                                context.startActivity(intent)
                            }
                        }
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.SystemUpdate,
                            contentDescription = null,
                            tint = ShafraColors.Background,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "تحديث الآن",
                            color = ShafraColors.Background,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }

                if (!config.forceUpdate) {
                    Spacer(Modifier.height(8.dp))
                    TextButton(onClick = onDismiss) {
                        Text(
                            text = "لاحقاً",
                            color = ShafraColors.SecondaryText,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun BroadcastMessageDialog(
    title: String,
    message: String,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp),
            shape = RoundedCornerShape(28.dp),
            color = ShafraColors.Surface,
            border = BorderStroke(
                1.8.dp,
                Brush.linearGradient(
                    listOf(Color(0xFF8B5CF6), ShafraColors.GoldLight, Color(0xFFEC4899))
                )
            )
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                listOf(
                                    Color(0xFF8B5CF6).copy(alpha = 0.4f),
                                    ShafraColors.GoldLight.copy(alpha = 0.12f)
                                )
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Campaign,
                        contentDescription = null,
                        tint = ShafraColors.GoldLight,
                        modifier = Modifier.size(36.dp)
                    )
                }

                Spacer(Modifier.height(14.dp))

                Surface(
                    shape = RoundedCornerShape(99.dp),
                    color = ShafraColors.GoldLight.copy(alpha = 0.16f)
                ) {
                    Text(
                        text = "رسالة من فريق Shafra",
                        color = ShafraColors.GoldLight,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                    )
                }

                Spacer(Modifier.height(10.dp))

                Text(
                    text = title.ifBlank { "إشعار جديد 💌" },
                    color = ShafraColors.IvoryText,
                    fontSize = 21.sp,
                    fontWeight = FontWeight.ExtraBold,
                    textAlign = TextAlign.Center
                )

                Spacer(Modifier.height(14.dp))

                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = ShafraColors.SurfaceElevated,
                    border = BorderStroke(1.dp, ShafraColors.BorderViolet),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = message,
                        color = ShafraColors.IvoryText,
                        fontSize = 15.sp,
                        lineHeight = 24.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(16.dp)
                    )
                }

                Spacer(Modifier.height(20.dp))

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color.Transparent,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(ShafraColors.GoldGradient)
                        .clickable(onClick = onDismiss)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "تمام، وصلت! 👍",
                            color = ShafraColors.Background,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun AdminSettingsDialog(
    currentConfig: AppConfig?,
    currentAppVersionCode: Int,
    currentAppVersionName: String,
    isBusy: Boolean,
    statusMessage: String?,
    onSaveUpdate: (versionCode: Int, versionName: String, url: String, message: String, force: Boolean) -> Unit,
    onClearUpdate: () -> Unit,
    onSendBroadcast: (title: String, message: String) -> Unit,
    onClearBroadcast: () -> Unit,
    onDismiss: () -> Unit
) {
    var versionCodeText by remember(currentConfig?.latestVersionCode) {
        mutableStateOf((currentConfig?.latestVersionCode ?: currentAppVersionCode).toString())
    }
    var versionNameText by remember(currentConfig?.latestVersionName) {
        mutableStateOf(currentConfig?.latestVersionName?.ifBlank { currentAppVersionName } ?: currentAppVersionName)
    }
    var updateUrlText by remember(currentConfig?.updateUrl) {
        mutableStateOf(currentConfig?.updateUrl?.ifBlank { DEFAULT_UPDATE_URL } ?: DEFAULT_UPDATE_URL)
    }
    var updateMsgText by remember(currentConfig?.updateMessage) {
        mutableStateOf(currentConfig?.updateMessage.orEmpty())
    }
    var forceUpdate by remember(currentConfig?.forceUpdate) {
        mutableStateOf(currentConfig?.forceUpdate ?: false)
    }

    var broadcastTitle by remember { mutableStateOf("رسالة من المطور 💌") }
    var broadcastMessage by remember { mutableStateOf("") }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = ShafraColors.GoldLight,
        unfocusedBorderColor = ShafraColors.BorderViolet,
        focusedContainerColor = ShafraColors.SurfaceElevated,
        unfocusedContainerColor = ShafraColors.SurfaceElevated,
        focusedTextColor = ShafraColors.IvoryText,
        unfocusedTextColor = ShafraColors.IvoryText,
        cursorColor = ShafraColors.GoldLight
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 680.dp)
                .imePadding()
                .padding(horizontal = 16.dp),
            shape = RoundedCornerShape(26.dp),
            color = ShafraColors.Surface,
            border = BorderStroke(1.5.dp, ShafraColors.GoldLight.copy(alpha = 0.7f))
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(ShafraColors.GoldLight.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AdminPanelSettings,
                                contentDescription = null,
                                tint = ShafraColors.GoldLight,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "لوحة تحكم الأدمن",
                                color = ShafraColors.IvoryText,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = "النسخة الحالية المثبتة: $currentAppVersionName (code $currentAppVersionCode)",
                                color = ShafraColors.SecondaryText,
                                fontSize = 11.sp
                            )
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "إغلاق",
                            tint = ShafraColors.SecondaryText
                        )
                    }
                }

                if (!statusMessage.isNullOrBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = ShafraColors.GoldLight.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, ShafraColors.GoldLight.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = statusMessage,
                            color = ShafraColors.GoldLight,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Section 1: App Update
                    Text(
                        text = "🚀 إدارة التحديثات",
                        color = ShafraColors.GoldLight,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = versionCodeText,
                            onValueChange = { versionCodeText = it.filter(Char::isDigit) },
                            label = { Text("Version Code", fontSize = 11.sp) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            shape = RoundedCornerShape(12.dp),
                            colors = fieldColors,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = versionNameText,
                            onValueChange = { versionNameText = it },
                            label = { Text("Version Name", fontSize = 11.sp) },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            colors = fieldColors,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    OutlinedTextField(
                        value = updateUrlText,
                        onValueChange = { updateUrlText = it },
                        label = { Text("رابط التحديث", fontSize = 11.sp) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = updateMsgText,
                        onValueChange = { updateMsgText = it },
                        label = { Text("وصف التحديث (اختياري)", fontSize = 11.sp) },
                        shape = RoundedCornerShape(12.dp),
                        colors = fieldColors,
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "تحديث إجباري (مفيش زرار لاحقاً)",
                            color = ShafraColors.IvoryText,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Switch(
                            checked = forceUpdate,
                            onCheckedChange = { forceUpdate = it },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = ShafraColors.Background,
                                checkedTrackColor = ShafraColors.GoldLight
                            )
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color.Transparent,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(ShafraColors.GoldGradient)
                            .clickable(enabled = !isBusy) {
                                val code = versionCodeText.toIntOrNull() ?: currentAppVersionCode
                                onSaveUpdate(code, versionNameText, updateUrlText, updateMsgText, forceUpdate)
                            }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = if (isBusy) "جاري الحفظ..." else "حفظ إعدادات التحديث",
                                color = ShafraColors.Background,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 15.sp
                            )
                        }
                    }

                    if (currentConfig != null && currentConfig.latestVersionCode > 0) {
                        Spacer(Modifier.height(4.dp))
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = ShafraColors.SurfaceElevated,
                            border = BorderStroke(1.dp, ShafraColors.GoldLight.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "التحديث المنشور: v${currentConfig.latestVersionName.ifBlank { "?" }} (code ${currentConfig.latestVersionCode})",
                                        color = ShafraColors.GoldLight,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    if (currentConfig.updateMessage.isNotBlank()) {
                                        Text(
                                            text = currentConfig.updateMessage,
                                            color = ShafraColors.IvoryText,
                                            fontSize = 12.sp
                                        )
                                    }
                                    if (currentConfig.forceUpdate) {
                                        Text(
                                            text = "إجباري",
                                            color = ShafraColors.Error,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = onClearUpdate,
                                    enabled = !isBusy
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.DeleteOutline,
                                        contentDescription = "حذف التحديث",
                                        tint = ShafraColors.Error
                                    )
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(6.dp))
                    HorizontalDivider(color = ShafraColors.BorderViolet)
                    Spacer(Modifier.height(6.dp))

                    // Section 2: Broadcast Message
                    Text(
                        text = "📣 إرسال رسالة جماعية للجميع",
                        color = ShafraColors.GoldLight,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold
                    )

                    OutlinedTextField(
                        value = broadcastTitle,
                        onValueChange = { broadcastTitle = it },
                        label = { Text("عنوان الرسالة", fontSize = 11.sp) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = broadcastMessage,
                        onValueChange = { broadcastMessage = it },
                        label = { Text("نص الرسالة اللي هتظهر للناس...", fontSize = 11.sp) },
                        shape = RoundedCornerShape(12.dp),
                        colors = fieldColors,
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0xFF7B3FE4),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable(enabled = !isBusy && broadcastMessage.isNotBlank()) {
                                onSendBroadcast(broadcastTitle, broadcastMessage)
                                broadcastMessage = ""
                            }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Send,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "إرسال الرسالة للكل",
                                color = Color.White,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 14.sp
                            )
                        }
                    }

                    if (currentConfig != null && currentConfig.broadcastMessage.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = ShafraColors.SurfaceElevated,
                            border = BorderStroke(1.dp, ShafraColors.VioletGlow.copy(alpha = 0.6f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = currentConfig.broadcastTitle.ifBlank { "الرسالة المرسلة" },
                                        color = ShafraColors.VioletSoft,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = currentConfig.broadcastMessage,
                                        color = ShafraColors.IvoryText,
                                        fontSize = 12.sp
                                    )
                                }
                                IconButton(
                                    onClick = onClearBroadcast,
                                    enabled = !isBusy
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.DeleteOutline,
                                        contentDescription = "حذف الرسالة",
                                        tint = ShafraColors.Error
                                    )
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(6.dp))
                }
            }
        }
    }
}
