package com.abood.buds4pro.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SpeakerPhone
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.abood.buds4pro.BudsApplication
import com.abood.buds4pro.data.AudioRouteTarget
import com.abood.buds4pro.service.OfficialAppCoexistence
import com.abood.buds4pro.telemetry.formatDurationShort
import com.abood.buds4pro.ui.components.Buds4ProHeroArtwork
import com.abood.buds4pro.ui.components.OneUiCard
import com.abood.buds4pro.ui.components.OneUiDivider
import com.abood.buds4pro.ui.components.OneUiNavRow
import com.abood.buds4pro.ui.components.OneUiSectionHeader
import com.abood.buds4pro.ui.components.OneUiSplitSwitchRow
import com.abood.buds4pro.ui.components.OneUiStatusDot
import com.abood.buds4pro.ui.theme.LocalOneUiColors
import java.util.Locale

/**
 * Buds4 Pro+ Companion v2.0 Home Screen.
 * Authentic One UI 7 layout running peacefully alongside Samsung's official Buds Unite app
 * via zero-conflict Samsung SMEP telemetry — featuring Battery Usage, Auto Wear Routing,
 * Touch Remap, Zero-Ducking Voice Commands, and all 5 individually toggleable smart features.
 */
@Composable
fun HomeScreen(
    onOpenBatteryUsage: () -> Unit,
    onOpenAudioRouting: () -> Unit,
    onOpenTouchControls: () -> Unit,
    onOpenVoiceCommands: () -> Unit,
    onOpenBatteryAlerts: () -> Unit,
    onOpenPerAppVolume: () -> Unit,
    onOpenNotificationReader: () -> Unit,
    onOpenAntiLoss: () -> Unit,
    onOpenAppSettings: () -> Unit
) {
    val c = LocalOneUiColors.current
    val context = LocalContext.current
    val app = BudsApplication.instance
    val telemetry by app.smepMonitor.state.collectAsState()
    val usage by app.smepMonitor.usageSummary.collectAsState()
    val settings by app.preferences.settings.collectAsState()
    val isArabic = Locale.getDefault().language == "ar"

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.background)
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
    ) {
        // One UI 7 Header Backdrop with Radial Glow + Buds4 Pro Artwork
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(c.spotlightTop.copy(alpha = 0.55f), c.background)
                    )
                )
                .statusBarsPadding()
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 24.dp, end = 10.dp, top = 16.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = telemetry.deviceName,
                            color = c.textPrimary,
                            fontSize = 27.sp,
                            lineHeight = 33.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(6.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            OneUiStatusDot(active = telemetry.isConnected)
                            Spacer(Modifier.width(7.dp))
                            val batText = if (telemetry.isConnected) {
                                val l = if (telemetry.batteryLeft >= 0) "${telemetry.batteryLeft}%" else "--"
                                val r = if (telemetry.batteryRight >= 0) "${telemetry.batteryRight}%" else "--"
                                val casePart = if (telemetry.batteryCase >= 0) "  |  Case ${telemetry.batteryCase}%" else ""
                                "L $l · R $r$casePart"
                            } else {
                                if (isArabic) "غير متصلة — بانتظار البلوتوث" else "Disconnected — waiting for Buds"
                            }
                            Text(
                                text = batText,
                                color = c.textSecondary,
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }

                    IconButton(onClick = { app.smepMonitor.refreshAsync(includeHistory = true) }) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Refresh",
                            tint = c.textPrimary
                        )
                    }
                    IconButton(onClick = onOpenAppSettings) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = "Settings",
                            tint = c.textPrimary
                        )
                    }
                }

                // Live Wear / Noise / Route Status Chips
                if (telemetry.isConnected) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val wearChip = when {
                            telemetry.isBothInEar -> if (isArabic) "داخل الأذنين" else "Both in ear"
                            telemetry.isAnyInEar -> if (isArabic) "أذن واحدة" else "1 bud in ear"
                            telemetry.hasValidWearState -> if (isArabic) "خارج الأذن" else "Out of ear"
                            else -> if (isArabic) "متصلة" else "Connected"
                        }
                        StatusChip(
                            text = wearChip,
                            accent = telemetry.isAnyInEar
                        )
                        if (telemetry.noiseMode.wireValue >= 0) {
                            StatusChip(
                                text = if (isArabic) telemetry.noiseMode.labelAr else telemetry.noiseMode.labelEn,
                                accent = false
                            )
                        }
                    }
                }

                Buds4ProHeroArtwork(
                    leftConnected = telemetry.isConnected && (telemetry.batteryLeft >= 0 || !telemetry.hasValidWearState),
                    rightConnected = telemetry.isConnected && (telemetry.batteryRight >= 0 || !telemetry.hasValidWearState)
                )
            }
        }

        // Quick 2-Action Bar: Switch Audio Output + Open Official Samsung App
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            val isSpeaker = telemetry.currentRoute == AudioRouteTarget.PHONE_SPEAKER
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(22.dp))
                    .background(if (isSpeaker) c.accentBlue.copy(alpha = 0.22f) else c.cardSurface)
                    .clickable {
                        val next = app.audioRouter.toggleManualRoute()
                        app.smepMonitor.updateCurrentRoute(next)
                    }
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = if (isSpeaker) Icons.Rounded.SpeakerPhone else Icons.Rounded.Headphones,
                    contentDescription = null,
                    tint = c.accentBlue,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(
                        text = if (isSpeaker) {
                            if (isArabic) "سماعة الهاتف" else "Phone speaker"
                        } else {
                            if (isArabic) "صوت السماعة" else "Buds audio"
                        },
                        color = c.textPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = if (isArabic) "اضغط للتبديل" else "Tap to switch",
                        color = c.textSecondary,
                        fontSize = 11.5.sp
                    )
                }
            }

            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(22.dp))
                    .background(c.cardSurface)
                    .clickable { OfficialAppCoexistence.openOfficialBudsApp(context) }
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.OpenInNew,
                    contentDescription = null,
                    tint = c.accentBlue,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(
                        text = if (isArabic) "التطبيق الرسمي" else "Official app",
                        color = c.textPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = if (isArabic) "العزل والمعادل" else "ANC, EQ & Updates",
                        color = c.textSecondary,
                        fontSize = 11.5.sp
                    )
                }
            }
        }

        // Section 1: Battery & Usage (One UI 7 Since Last Charge)
        OneUiSectionHeader(if (isArabic) "البطارية ووقت الاستخدام" else "Battery & usage")

        OneUiCard {
            val usageSubtitle = if (usage.currentPercent in 0..100) {
                val dur = formatDurationShort(usage.elapsedMillis, isArabic)
                val rem = formatDurationShort(usage.estimatedRemainingMillis, isArabic)
                if (isArabic) "استُخدم ${usage.usedPercent}% خلال $dur • متبقي $rem"
                else "Used ${usage.usedPercent}% in $dur • $rem left"
            } else {
                if (isArabic) "منحنى استهلاك البطارية ووقت كل تطبيق" else "Battery drain graph & per-app listening time"
            }
            OneUiSplitSwitchRow(
                title = if (isArabic) "منذ آخر شحن" else "Since last charge",
                subtitle = usageSubtitle,
                subtitleHighlight = usage.currentPercent in 0..100,
                checked = settings.batteryTrackingEnabled,
                onRowClick = onOpenBatteryUsage,
                onCheckedChange = { app.preferences.setBatteryTrackingEnabled(it) }
            )
            OneUiDivider()
            OneUiSplitSwitchRow(
                title = if (isArabic) "تنبيهات البطارية الذكية" else "Smart battery alerts",
                subtitle = if (isArabic) {
                    "انخفاض ${settings.lowBatteryThreshold}% • اكتمال الشحن • توازن اليسار/اليمين"
                } else {
                    "Low ${settings.lowBatteryThreshold}% • Full charge • L/R balance"
                },
                checked = settings.batteryAlertsEnabled,
                onRowClick = onOpenBatteryAlerts,
                onCheckedChange = { app.preferences.setBatteryAlertsEnabled(it) }
            )
        }

        // Section 2: Smart Audio & Controls
        OneUiSectionHeader(if (isArabic) "التحكم الذكي والصوت" else "Smart audio & controls")

        OneUiCard {
            OneUiSplitSwitchRow(
                title = if (isArabic) "توجيه الصوت حسب الارتداء" else "Auto wear audio routing",
                subtitle = if (isArabic) "في الأذن ← السماعة • خارج الأذن ← الهاتف" else "In-ear → Buds • Out of ear → Phone speaker",
                subtitleHighlight = settings.autoRouteAudioByWear,
                checked = settings.autoRouteAudioByWear,
                onRowClick = onOpenAudioRouting,
                onCheckedChange = {
                    app.preferences.setAutoRouteAudioByWear(it)
                    app.audioRouter.onTelemetryUpdated(telemetry)
                }
            )
            OneUiDivider()
            val mappedCount = settings.touchMappings.size
            OneUiSplitSwitchRow(
                title = if (isArabic) "تخصيص اللمسات الكامل" else "Custom touch controls",
                subtitle = if (isArabic) {
                    if (mappedCount > 0) "$mappedCount إيماءات مخصصة" else "ضغطة • ضغطتان • ثلاث • السحب"
                } else {
                    if (mappedCount > 0) "$mappedCount custom gestures active" else "Single • Double • Triple • Swipe"
                },
                checked = settings.touchRemapEnabled,
                onRowClick = onOpenTouchControls,
                onCheckedChange = { app.preferences.setTouchRemapEnabled(it) }
            )
            OneUiDivider()
            val trainedCount = settings.customVoiceCommands.count { it.enabled && it.voiceTemplates.isNotEmpty() }
            OneUiSplitSwitchRow(
                title = if (isArabic) "الأوامر الصوتية المخصصة" else "Custom voice commands",
                subtitle = if (isArabic) {
                    "بدون خفض الموسيقى • $trainedCount أوامر مدرّبة"
                } else {
                    "Zero music ducking • $trainedCount trained"
                },
                checked = settings.smartInEarVoiceEnabled,
                onRowClick = onOpenVoiceCommands,
                onCheckedChange = { app.preferences.setSmartInEarVoiceEnabled(it) }
            )
        }

        // Section 3: Extra Companion Automation (All Individually Toggleable)
        OneUiSectionHeader(if (isArabic) "مميزات ذكية إضافية" else "Extra smart features")

        OneUiCard {
            val activeRules = settings.perAppVolumeRules.count { it.enabled }
            OneUiSplitSwitchRow(
                title = if (isArabic) "بروفايل الصوت لكل تطبيق" else "Per-app volume profiles",
                subtitle = if (isArabic) "$activeRules تطبيقات بمستوى صوت تلقائي" else "$activeRules apps with auto volume rules",
                checked = settings.perAppProfilesEnabled,
                onRowClick = onOpenPerAppVolume,
                onCheckedChange = { app.preferences.setPerAppProfilesEnabled(it) }
            )
            OneUiDivider()
            OneUiSplitSwitchRow(
                title = if (isArabic) "قراءة الإشعارات الذكية" else "Smart notification reader",
                subtitle = if (isArabic) {
                    "نطق رسائل ${settings.notificationReaderPackages.size} تطبيقات أثناء الارتداء"
                } else {
                    "Reads ${settings.notificationReaderPackages.size} apps aloud in-ear only"
                },
                checked = settings.notificationReaderEnabled,
                onRowClick = onOpenNotificationReader,
                onCheckedChange = { app.preferences.setNotificationReaderEnabled(it) }
            )
            OneUiDivider()
            OneUiSplitSwitchRow(
                title = if (isArabic) "حماية نسيان السماعة" else "Anti-loss disconnect alert",
                subtitle = if (settings.lastDisconnectSummary.isNotBlank()) {
                    settings.lastDisconnectSummary
                } else {
                    if (isArabic) "تنبيه فوري عند الانفصال خارج العلبة" else "Alert if buds disconnect outside the case"
                },
                checked = settings.antiLossAlertEnabled,
                onRowClick = onOpenAntiLoss,
                onCheckedChange = { app.preferences.setAntiLossAlertEnabled(it) }
            )
        }

        // Section 4: Settings & Official Coexistence
        OneUiSectionHeader(if (isArabic) "النظام والتكامل" else "System & integration")

        OneUiCard {
            OneUiNavRow(
                title = if (isArabic) "إعدادات التطبيق و Shizuku" else "Companion settings & Shizuku",
                subtitle = if (isArabic) {
                    "مصدر البيانات: ${telemetry.source.labelAr}"
                } else {
                    "Telemetry: ${telemetry.source.labelEn}"
                },
                onClick = onOpenAppSettings
            )
        }

        Spacer(Modifier.height(28.dp))
    }
}

@Composable
private fun StatusChip(text: String, accent: Boolean) {
    val c = LocalOneUiColors.current
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(if (accent) c.accentBlue.copy(alpha = 0.2f) else c.cardElevated)
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text(
            text = text,
            color = if (accent) c.accentBlue else c.textSecondary,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium
        )
    }
}
