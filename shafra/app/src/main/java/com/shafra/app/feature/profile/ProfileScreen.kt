package com.shafra.app.feature.profile
import com.shafra.app.core.security.SecurityGuard
import com.shafra.app.BuildConfig
import androidx.compose.ui.platform.LocalContext
import android.net.Uri
import android.content.Intent

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shafra.app.R
import com.shafra.app.core.media.AvatarImageHelper
import com.shafra.app.core.theme.ShafraColors
import com.shafra.app.feature.admin.isAdminUser
import com.shafra.app.feature.dailyriddle.domain.DailyProgress
import com.shafra.app.feature.dailyriddle.domain.UserProfile
import com.shafra.app.feature.dailyriddle.ui.components.CosmicBackground

private data class BadgeDef(
    val emoji: String,
    val title: String,
    val requirement: String,
    val unlocked: Boolean
)

@Composable
fun ProfileScreen(
    user: UserProfile,
    progress: DailyProgress,
    usedCount: Int,
    totalCount: Int,
    soundEnabled: Boolean,
    leaderboard: List<LeaderboardEntry>,
    onToggleSound: (Boolean) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenAdmin: () -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    val avatarBitmap = remember(user.avatarBase64) {
        AvatarImageHelper.base64ToBitmap(user.avatarBase64)
    }

    val badges = listOf(
        BadgeDef("🔓", "بداية الشفرة", "حل أول لغز", progress.totalSolved >= 1),
        BadgeDef("🔥", "ولّعها نار", "سلسلة 3 أيام", progress.bestStreak >= 3),
        BadgeDef("👑", "أسطورة الأسبوع", "سلسلة 7 أيام", progress.bestStreak >= 7),
        BadgeDef("🧠", "خبير الألغاز", "حل 10 ألغاز", progress.totalSolved >= 10),
        BadgeDef("🌋", "صياد الصعب نار", "حل لغز صعب نار", progress.hardFireSolved >= 1),
        BadgeDef("⚡", "قناص من أول مرة", "3 حلول من المحاولة 1", progress.firstTrySolves >= 3)
    )

    val firstTryRate = if (progress.totalSolved > 0) {
        ((progress.firstTrySolves * 100) / progress.totalSolved).coerceIn(0, 100)
    } else {
        0
    }

    val archiveProgress = (usedCount.toFloat() / totalCount.coerceAtLeast(1)).coerceIn(0f, 1f)

    CosmicBackground(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header Profile Card
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = ShafraColors.Surface,
                border = BorderStroke(1.3.dp, ShafraColors.GoldLight.copy(alpha = 0.55f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        if (avatarBitmap != null) {
                            Image(
                                bitmap = avatarBitmap.asImageBitmap(),
                                contentDescription = user.displayName,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(62.dp)
                                    .clip(CircleShape)
                                    .border(2.dp, ShafraColors.GoldLight, CircleShape)
                            )
                        } else {
                            Image(
                                painter = painterResource(id = R.drawable.shafra_logo),
                                contentDescription = user.displayName,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(62.dp)
                                    .clip(CircleShape)
                                    .border(2.dp, ShafraColors.VioletGlow, CircleShape)
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(
                                text = user.displayName,
                                color = ShafraColors.IvoryText,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = user.email,
                                color = ShafraColors.SecondaryText,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Row {
                        if (isAdminUser(user.email)) {
                            IconButton(onClick = onOpenAdmin) {
                                Icon(Icons.Filled.AdminPanelSettings, contentDescription = "الأدمن", tint = ShafraColors.GoldLight)
                            }
                        }
                        IconButton(onClick = onOpenSettings) {
                            Icon(Icons.Filled.Settings, contentDescription = "الإعدادات", tint = ShafraColors.VioletSoft)
                        }
                        IconButton(onClick = onSignOut) {
                            Icon(Icons.Filled.Logout, contentDescription = "خروج", tint = ShafraColors.SecondaryText)
                        }
                    }
                }
            }

            // Stats Grid (4 KPIs)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatTile(
                    icon = Icons.Filled.LocalFireDepartment,
                    tint = ShafraColors.GoldLight,
                    value = "${progress.currentStreak}",
                    label = "السلسلة الحالية",
                    modifier = Modifier.weight(1f)
                )
                StatTile(
                    icon = Icons.Filled.EmojiEvents,
                    tint = ShafraColors.VioletSoft,
                    value = "${progress.bestStreak}",
                    label = "أفضل سلسلة",
                    modifier = Modifier.weight(1f)
                )
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatTile(
                    icon = Icons.Filled.CheckCircle,
                    tint = ShafraColors.Success,
                    value = "${progress.totalSolved}",
                    label = "ألغاز محلولة",
                    modifier = Modifier.weight(1f)
                )
                StatTile(
                    icon = Icons.Filled.Shield,
                    tint = Color(0xFF38BDF8),
                    value = "${progress.streakFreezes}/2",
                    label = "درع تجميد السلسلة",
                    modifier = Modifier.weight(1f)
                )
            }

            // Archive Progress & Sound Toggle
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = ShafraColors.Surface,
                border = BorderStroke(1.dp, ShafraColors.BorderViolet),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("أرشيف الـ $totalCount لغز", color = ShafraColors.IvoryText, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Text("$usedCount / $totalCount", color = ShafraColors.GoldLight, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
                    }
                    LinearProgressIndicator(
                        progress = { archiveProgress },
                        color = ShafraColors.GoldLight,
                        trackColor = ShafraColors.SurfaceElevated,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp))
                    )
                    Text(
                        text = "نسبة الحل من أول محاولة: $firstTryRate% • درع الحماية بيتكسب تلقائي كل 7 أيام سلسلة متواصلة 🛡️",
                        color = ShafraColors.SecondaryText,
                        fontSize = 11.sp
                    )
                }
            }

            // Sound Switch
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = ShafraColors.Surface,
                border = BorderStroke(1.dp, ShafraColors.BorderViolet),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (soundEnabled) Icons.Filled.VolumeUp else Icons.Filled.VolumeOff,
                            contentDescription = null,
                            tint = if (soundEnabled) ShafraColors.GoldLight else ShafraColors.SecondaryText
                        )
                        Spacer(Modifier.width(10.dp))
                        Text("المؤثرات الصوتية للعبة", color = ShafraColors.IvoryText, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    }
                    Switch(
                        checked = soundEnabled,
                        onCheckedChange = onToggleSound,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = ShafraColors.Background,
                            checkedTrackColor = ShafraColors.GoldLight
                        )
                    )
                }
            }

            // Badges Section
            Text("الأوسمة والإنجازات", color = ShafraColors.IvoryText, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                badges.chunked(2).forEach { pair ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        pair.forEach { badge ->
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = if (badge.unlocked) ShafraColors.SurfaceElevated else ShafraColors.Surface.copy(alpha = 0.6f),
                                border = BorderStroke(1.dp, if (badge.unlocked) ShafraColors.GoldLight else ShafraColors.BorderViolet),
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(text = badge.emoji, fontSize = 26.sp)
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = badge.title,
                                        color = if (badge.unlocked) ShafraColors.GoldLight else ShafraColors.SecondaryText,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 12.sp,
                                        textAlign = TextAlign.Center
                                    )
                                    Text(
                                        text = badge.requirement,
                                        color = ShafraColors.SecondaryText,
                                        fontSize = 10.sp,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Leaderboard Section
            Text("لوحة المتصدرين 🏆", color = ShafraColors.IvoryText, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold)
            if (leaderboard.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = ShafraColors.Surface,
                    border = BorderStroke(1.dp, ShafraColors.BorderViolet),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "جاري تحميل المتصدرين أو لم يسجّل لاعبون بعد...",
                        color = ShafraColors.SecondaryText,
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(18.dp)
                    )
                }
            } else {
                leaderboard.take(15).forEachIndexed { idx, entry ->
                    val medal = when (idx) {
                        0 -> "🥇"
                        1 -> "🥈"
                        2 -> "🥉"
                        else -> "#${idx + 1}"
                    }
                    val isMe = entry.uid == user.uid
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (isMe) ShafraColors.SurfaceElevated else ShafraColors.Surface,
                        border = BorderStroke(1.dp, if (isMe) ShafraColors.GoldLight else ShafraColors.BorderViolet),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Text(medal, fontWeight = FontWeight.ExtraBold, color = ShafraColors.GoldLight, modifier = Modifier.width(34.dp))
                                val bmp = remember(entry.avatarBase64) { AvatarImageHelper.base64ToBitmap(entry.avatarBase64) }
                                if (bmp != null) {
                                    Image(
                                        bitmap = bmp.asImageBitmap(),
                                        contentDescription = entry.displayName,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .background(ShafraColors.BorderViolet),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(entry.displayName.take(1), color = ShafraColors.IvoryText, fontWeight = FontWeight.Bold)
                                    }
                                }
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = if (isMe) "${entry.displayName} (أنت)" else entry.displayName,
                                    color = if (isMe) ShafraColors.GoldLight else ShafraColors.IvoryText,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = "🔥 ${entry.currentStreak} • ✅ ${entry.totalSolved}",
                                color = ShafraColors.VioletSoft,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            // About App, Developer Info & Copyright Card
            AboutDeveloperCard()

            Spacer(Modifier.height(92.dp))
        }
    }
}

@Composable
private fun AboutDeveloperCard() {
    val context = LocalContext.current
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = ShafraColors.Surface,
        border = BorderStroke(1.2.dp, ShafraColors.GoldLight.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "عن التطبيق والمطور",
                color = ShafraColors.GoldLight,
                fontSize = 15.sp,
                fontWeight = FontWeight.ExtraBold
            )
            Text(
                text = "Shafra — الإصدار ${BuildConfig.VERSION_NAME} (بناء ${BuildConfig.VERSION_CODE})",
                color = ShafraColors.IvoryText,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "لعبة الألغاز العربية اليومية • 4,000 لغز أوفلاين • غرف تحدي أونلاين • البقاء للأقوى • تحدي الحرف الأول • ضد الوقت.",
                color = ShafraColors.SecondaryText,
                fontSize = 12.sp,
                textAlign = TextAlign.Center,
                lineHeight = 18.sp
            )
            Text(
                text = "تطوير وتصميم: ${SecurityGuard.developerName()}",
                color = ShafraColors.VioletSoft,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color.Transparent,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(ShafraColors.GoldGradient)
                    .clickable {
                        runCatching {
                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(SecurityGuard.developerWebsite()))
                            context.startActivity(intent)
                        }
                    }
            ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                    Text(
                        text = "صفحة المطور والتحديثات",
                        color = ShafraColors.Background,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 14.sp
                    )
                }
            }
            Text(
                text = SecurityGuard.copyrightText(),
                color = ShafraColors.SecondaryText,
                fontSize = 10.sp,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun StatTile(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    value: String,
    label: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = ShafraColors.Surface,
        border = BorderStroke(1.dp, ShafraColors.BorderViolet),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(24.dp))
            Spacer(Modifier.height(6.dp))
            Text(text = value, color = ShafraColors.IvoryText, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
            Text(text = label, color = ShafraColors.SecondaryText, fontSize = 11.sp, textAlign = TextAlign.Center)
        }
    }
}
