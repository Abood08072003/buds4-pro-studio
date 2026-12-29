package com.abood.buds4pro.ui.screens

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.abood.buds4pro.BudsApplication
import com.abood.buds4pro.data.AudioRouteTarget
import com.abood.buds4pro.data.PerAppVolumeRule
import com.abood.buds4pro.service.BudsNotificationListenerService
import com.abood.buds4pro.service.TouchRemapAccessibilityService
import com.abood.buds4pro.ui.components.OneUiCard
import com.abood.buds4pro.ui.components.OneUiDivider
import com.abood.buds4pro.ui.components.OneUiMasterSwitchCard
import com.abood.buds4pro.ui.components.OneUiNavRow
import com.abood.buds4pro.ui.components.OneUiSectionHeader
import com.abood.buds4pro.ui.components.OneUiSubScreenTopBar
import com.abood.buds4pro.ui.components.OneUiSwitch
import com.abood.buds4pro.ui.components.OneUiSwitchRow
import com.abood.buds4pro.ui.theme.LocalOneUiColors
import java.util.Locale
import kotlin.math.roundToInt

/**
 * 1. Auto Wear-Based Audio Routing Screen
 */
@Composable
fun AudioRoutingScreen(onBack: () -> Unit) {
    val c = LocalOneUiColors.current
    val app = BudsApplication.instance
    val settings by app.preferences.settings.collectAsState()
    val telemetry by app.smepMonitor.state.collectAsState()
    val isArabic = Locale.getDefault().language == "ar"

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.background)
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
    ) {
        OneUiSubScreenTopBar(
            title = if (isArabic) "توجيه الصوت حسب الارتداء" else "Wear-based audio routing",
            onBack = onBack
        )

        OneUiMasterSwitchCard(
            checked = settings.autoRouteAudioByWear,
            onCheckedChange = {
                app.preferences.setAutoRouteAudioByWear(it)
                app.audioRouter.onTelemetryUpdated(telemetry)
            },
            labelOn = if (isArabic) "مفعّل" else "On",
            labelOff = if (isArabic) "متوقف" else "Off"
        )

        Spacer(Modifier.height(12.dp))

        OneUiCard {
            OneUiSwitchRow(
                title = if (isArabic) "تبديل صوت الوسائط والفيديو" else "Switch media & video audio",
                subtitle = if (isArabic) "YouTube و Spotify والوسائط تلقائياً" else "YouTube, Spotify, and media streams",
                checked = settings.routeMediaAudioByWear,
                enabled = settings.autoRouteAudioByWear,
                onCheckedChange = {
                    app.preferences.setWearAudioRouteOptions(it, settings.routeCallAudioByWear)
                }
            )
            OneUiDivider()
            OneUiSwitchRow(
                title = if (isArabic) "تبديل صوت المكالمات" else "Switch call audio",
                subtitle = if (isArabic) "توجيه المكالمة لسماعة الهاتف عند نزع السماعتين" else "Switch calls to phone speaker when both buds are out",
                checked = settings.routeCallAudioByWear,
                enabled = settings.autoRouteAudioByWear,
                onCheckedChange = {
                    app.preferences.setWearAudioRouteOptions(settings.routeMediaAudioByWear, it)
                }
            )
        }

        OneUiSectionHeader(if (isArabic) "الحالة الحية والتبديل اليدوي" else "Live sensor & manual override")

        OneUiCard {
            Column(modifier = Modifier.padding(20.dp)) {
                val wearText = when {
                    !telemetry.isConnected -> if (isArabic) "السماعة غير متصلة" else "Earbuds disconnected"
                    telemetry.isBothInEar -> if (isArabic) "السماعتان داخل الأذن ← الصوت من Buds4 Pro" else "Both buds in ear → Buds4 Pro"
                    telemetry.isAnyInEar -> if (isArabic) "سماعة واحدة داخل الأذن ← الصوت من Buds4 Pro" else "One bud in ear → Buds4 Pro"
                    telemetry.hasValidWearState -> if (isArabic) "السماعتان خارج الأذن ← سماعة الهاتف" else "Both buds removed → Phone speaker"
                    else -> if (isArabic) "قراءة حساس الارتداء بانتظار تحديث SMEP" else "Waiting for Samsung SMEP wear sensor"
                }
                Text(wearText, color = c.textPrimary, fontSize = 15.5.sp, fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(6.dp))
                val currentRouteLabel = if (telemetry.currentRoute == AudioRouteTarget.PHONE_SPEAKER) {
                    if (isArabic) "المخرج الحالي: سماعة الهاتف" else "Current output: Phone speaker"
                } else {
                    if (isArabic) "المخرج الحالي: سماعة Buds4 Pro" else "Current output: Buds4 Pro"
                }
                Text(currentRouteLabel, color = c.accentBlue, fontSize = 13.5.sp)
                Spacer(Modifier.height(14.dp))
                Button(
                    onClick = {
                        val next = app.audioRouter.toggleManualRoute()
                        app.smepMonitor.updateCurrentRoute(next)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = c.accentBlue),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        if (telemetry.currentRoute == AudioRouteTarget.PHONE_SPEAKER) {
                            if (isArabic) "إرجاع الصوت إلى Buds4 Pro الآن" else "Switch back to Buds4 Pro now"
                        } else {
                            if (isArabic) "تحويل الصوت لسماعة الهاتف الآن" else "Switch audio to Phone speaker now"
                        }
                    )
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

/**
 * 2. Smart Battery Alerts & Health Screen
 */
@Composable
fun BatteryAlertsScreen(onBack: () -> Unit) {
    val c = LocalOneUiColors.current
    val app = BudsApplication.instance
    val settings by app.preferences.settings.collectAsState()
    val isArabic = Locale.getDefault().language == "ar"

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.background)
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
    ) {
        OneUiSubScreenTopBar(
            title = if (isArabic) "تنبيهات البطارية الذكية" else "Smart battery alerts",
            onBack = onBack
        )

        OneUiMasterSwitchCard(
            checked = settings.batteryAlertsEnabled,
            onCheckedChange = { app.preferences.setBatteryAlertsEnabled(it) },
            labelOn = if (isArabic) "مفعّل" else "On",
            labelOff = if (isArabic) "متوقف" else "Off"
        )

        Spacer(Modifier.height(12.dp))

        OneUiCard {
            Column(modifier = Modifier.padding(horizontal = 22.dp, vertical = 14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        if (isArabic) "حد تنبيه انخفاض البطارية" else "Low battery alert level",
                        color = c.textPrimary,
                        fontSize = 16.sp
                    )
                    Text(
                        "${settings.lowBatteryThreshold}%",
                        color = c.accentBlue,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Slider(
                    value = settings.lowBatteryThreshold.toFloat(),
                    onValueChange = {
                        app.preferences.setBatteryAlertOptions(lowThreshold = (it / 5f).roundToInt() * 5)
                    },
                    valueRange = 10f..40f,
                    steps = 5,
                    enabled = settings.batteryAlertsEnabled,
                    colors = SliderDefaults.colors(thumbColor = c.accentBlue, activeTrackColor = c.accentBlue)
                )
            }
            OneUiDivider()
            OneUiSwitchRow(
                title = if (isArabic) "تنبيه اكتمال الشحن (100%)" else "Full charge alert (100%)",
                subtitle = if (isArabic) "إشعار فور وصول السماعة إلى 100%" else "Notify as soon as earbuds reach 100%",
                checked = settings.fullChargeAlertEnabled,
                enabled = settings.batteryAlertsEnabled,
                onCheckedChange = { app.preferences.setBatteryAlertOptions(fullCharge = it) }
            )
            OneUiDivider()
            OneUiSwitchRow(
                title = if (isArabic) "تنبيه تفاوت اليسار واليمين" else "Left/Right imbalance alert",
                subtitle = if (isArabic) "تحذير إذا زاد الفرق بين السماعتين عن 15%" else "Warn if L/R battery gap exceeds 15%",
                checked = settings.imbalanceAlertEnabled,
                enabled = settings.batteryAlertsEnabled,
                onCheckedChange = { app.preferences.setBatteryAlertOptions(imbalance = it) }
            )
            OneUiDivider()
            OneUiSwitchRow(
                title = if (isArabic) "نطق التنبيه داخل السماعة" else "Speak alerts in-ear",
                subtitle = if (isArabic) "قراءة صوتية خفيفة للتنبيه أثناء ارتداء السماعة" else "Announce battery alerts via TTS while worn",
                checked = settings.speakBatteryAlerts,
                enabled = settings.batteryAlertsEnabled,
                onCheckedChange = { app.preferences.setBatteryAlertOptions(speak = it) }
            )
        }
        Spacer(Modifier.height(24.dp))
    }
}

/**
 * 3. Per-App Smart Volume Profiles Screen
 */
@Composable
fun PerAppVolumeScreen(onBack: () -> Unit) {
    val c = LocalOneUiColors.current
    val context = LocalContext.current
    val app = BudsApplication.instance
    val settings by app.preferences.settings.collectAsState()
    val isArabic = Locale.getDefault().language == "ar"
    val a11yRunning = TouchRemapAccessibilityService.isServiceRunning
    var showAppPicker by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.background)
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
    ) {
        OneUiSubScreenTopBar(
            title = if (isArabic) "بروفايل الصوت لكل تطبيق" else "Per-app volume profiles",
            onBack = onBack,
            trailing = {
                IconButton(onClick = { showAppPicker = true }) {
                    Icon(Icons.Rounded.Add, contentDescription = "Add app", tint = c.accentBlue)
                }
            }
        )

        OneUiMasterSwitchCard(
            checked = settings.perAppProfilesEnabled,
            onCheckedChange = { app.preferences.setPerAppProfilesEnabled(it) },
            labelOn = if (isArabic) "مفعّل" else "On",
            labelOff = if (isArabic) "متوقف" else "Off"
        )

        if (!a11yRunning) {
            Spacer(Modifier.height(10.dp))
            OneUiCard {
                OneUiNavRow(
                    title = if (isArabic) "تفعيل خدمة إمكانية الوصول" else "Enable Accessibility service",
                    subtitle = if (isArabic) "مطلوبة لمعرفة التطبيق المفتوح وتعديل الصوت تلقائياً" else "Required to detect foreground apps automatically",
                    subtitleHighlight = true,
                    onClick = {
                        context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                    }
                )
            }
        }

        OneUiSectionHeader(if (isArabic) "قواعد التطبيقات المحفوظة" else "Saved app volume rules")

        OneUiCard {
            if (settings.perAppVolumeRules.isEmpty()) {
                Text(
                    text = if (isArabic) "اضغط (+) لإضافة تطبيق وحفظ مستوى الصوت المفضل له." else "Tap (+) to add an app and save its preferred Buds volume.",
                    color = c.textSecondary,
                    fontSize = 14.sp,
                    modifier = Modifier.padding(22.dp)
                )
            } else {
                settings.perAppVolumeRules.forEachIndexed { idx, rule ->
                    Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(rule.appLabel, color = c.textPrimary, fontSize = 16.5.sp, fontWeight = FontWeight.Medium)
                                Text("${rule.volumePercent}%", color = c.accentBlue, fontSize = 13.sp)
                            }
                            OneUiSwitch(
                                checked = rule.enabled,
                                enabled = settings.perAppProfilesEnabled,
                                onCheckedChange = { app.preferences.upsertPerAppRule(rule.copy(enabled = it)) }
                            )
                            IconButton(onClick = { app.preferences.deletePerAppRule(rule.packageName) }) {
                                Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = c.textSecondary)
                            }
                        }
                        Slider(
                            value = rule.volumePercent.toFloat(),
                            onValueChange = {
                                app.preferences.upsertPerAppRule(rule.copy(volumePercent = it.roundToInt()))
                            },
                            valueRange = 10f..100f,
                            enabled = settings.perAppProfilesEnabled && rule.enabled,
                            colors = SliderDefaults.colors(thumbColor = c.accentBlue, activeTrackColor = c.accentBlue)
                        )
                    }
                    if (idx < settings.perAppVolumeRules.lastIndex) OneUiDivider()
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }

    if (showAppPicker) {
        val installedApps = remember {
            val pm = context.packageManager
            val mainIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            pm.queryIntentActivities(mainIntent, 0)
                .mapNotNull { info ->
                    val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
                    val label = info.loadLabel(pm)?.toString() ?: pkg
                    pkg to label
                }
                .distinctBy { it.first }
                .sortedBy { it.second.lowercase() }
        }
        AlertDialog(
            onDismissRequest = { showAppPicker = false },
            title = { Text(if (isArabic) "اختر تطبيقاً" else "Select an app") },
            text = {
                LazyColumn(modifier = Modifier.height(340.dp)) {
                    items(installedApps) { (pkg, label) ->
                        Text(
                            text = label,
                            color = c.textPrimary,
                            fontSize = 15.sp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    app.preferences.upsertPerAppRule(PerAppVolumeRule(pkg, label, 65, true))
                                    showAppPicker = false
                                }
                                .padding(vertical = 10.dp, horizontal = 6.dp)
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAppPicker = false }) {
                    Text(if (isArabic) "إغلاق" else "Close")
                }
            }
        )
    }
}

/**
 * 4. Smart Arabic/English Notification Reader Screen
 */
@Composable
fun NotificationReaderScreen(onBack: () -> Unit) {
    val c = LocalOneUiColors.current
    val context = LocalContext.current
    val app = BudsApplication.instance
    val settings by app.preferences.settings.collectAsState()
    val isArabic = Locale.getDefault().language == "ar"
    val notifConnected = BudsNotificationListenerService.instance != null

    val popularApps = remember {
        listOf(
            "com.whatsapp" to "WhatsApp",
            "com.whatsapp.w4b" to "WhatsApp Business",
            "org.telegram.messenger" to "Telegram",
            "com.samsung.android.messaging" to "Samsung Messages",
            "com.google.android.apps.messaging" to "Google Messages",
            "com.instagram.android" to "Instagram",
            "com.facebook.orca" to "Messenger",
            "com.google.android.gm" to "Gmail"
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.background)
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
    ) {
        OneUiSubScreenTopBar(
            title = if (isArabic) "قراءة الإشعارات الذكية" else "Smart notification reader",
            onBack = onBack
        )

        OneUiMasterSwitchCard(
            checked = settings.notificationReaderEnabled,
            onCheckedChange = { app.preferences.setNotificationReaderEnabled(it) },
            labelOn = if (isArabic) "مفعّل (أثناء الارتداء فقط)" else "On (in-ear only)",
            labelOff = if (isArabic) "متوقف" else "Off"
        )

        Spacer(Modifier.height(10.dp))

        if (!notifConnected) {
            OneUiCard {
                OneUiNavRow(
                    title = if (isArabic) "منح صلاحية الوصول للإشعارات" else "Grant Notification access",
                    subtitle = if (isArabic) "اضغط لفتح الإعدادات وتفعيل Buds4 Pro+" else "Tap to enable Buds4 Pro+ in Notification access",
                    subtitleHighlight = true,
                    onClick = {
                        context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                    }
                )
            }
            Spacer(Modifier.height(10.dp))
        }

        OneUiCard {
            OneUiNavRow(
                title = if (isArabic) "تجربة القراءة الصوتية الآن" else "Test voice announcement",
                subtitle = if (isArabic) "تقرأ الإشعارات بالعربية والإنجليزية تلقائياً وتتوقف أثناء المكالمات" else "Auto-detects Arabic & English and pauses during calls",
                onClick = {
                    app.actionExecutor.speak(
                        if (isArabic) "رسالة تجريبية من عبد الرحمن على واتساب: أهلاً بك في Buds4 Pro بلس"
                        else "Sample message from Abdulrahman on WhatsApp: Welcome to Buds4 Pro Plus"
                    )
                }
            )
        }

        OneUiSectionHeader(if (isArabic) "التطبيقات المسموح بقراءتها" else "Apps to read aloud")

        OneUiCard {
            popularApps.forEachIndexed { idx, (pkg, label) ->
                val checked = pkg in settings.notificationReaderPackages
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = settings.notificationReaderEnabled) {
                            app.preferences.toggleNotificationReaderPackage(pkg)
                        }
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = label,
                        color = c.textPrimary,
                        fontSize = 16.sp,
                        modifier = Modifier.weight(1f)
                    )
                    Checkbox(
                        checked = checked,
                        enabled = settings.notificationReaderEnabled,
                        onCheckedChange = { app.preferences.toggleNotificationReaderPackage(pkg) }
                    )
                }
                if (idx < popularApps.lastIndex) OneUiDivider()
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

/**
 * 5. Anti-Loss Disconnect Alert Screen
 */
@Composable
fun AntiLossScreen(onBack: () -> Unit) {
    val c = LocalOneUiColors.current
    val app = BudsApplication.instance
    val settings by app.preferences.settings.collectAsState()
    val isArabic = Locale.getDefault().language == "ar"

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.background)
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
    ) {
        OneUiSubScreenTopBar(
            title = if (isArabic) "حماية نسيان السماعة" else "Anti-loss disconnect alert",
            onBack = onBack
        )

        OneUiMasterSwitchCard(
            checked = settings.antiLossAlertEnabled,
            onCheckedChange = { app.preferences.setAntiLossAlertEnabled(it) },
            labelOn = if (isArabic) "مفعّل" else "On",
            labelOff = if (isArabic) "متوقف" else "Off"
        )

        Spacer(Modifier.height(12.dp))

        OneUiCard {
            Column(modifier = Modifier.padding(22.dp)) {
                Text(
                    text = if (isArabic) "كيف تعمل الحماية؟" else "How it protects your Buds",
                    color = c.textPrimary,
                    fontSize = 16.5.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = if (isArabic) {
                        "إذا وضعت السماعة داخل العلبة وأغلقتها فلن يزعجك أي تنبيه. أما إذا انفصلت السماعة فجأة وهي خارج العلبة (مثلاً نسيتها على طاولة أو في السيارة)، سيهتز هاتفك فوراً مع إشعار تنبيهي ويحفظ وقت وآخر نسبة بطارية."
                    } else {
                        "Tucking your buds safely inside the case stays silent. If they unexpectedly disconnect while outside the case (e.g., left on a desk or in a car), your phone vibrates immediately with an alert and logs the timestamp & battery level."
                    },
                    color = c.textSecondary,
                    fontSize = 14.sp,
                    lineHeight = 20.sp
                )
            }
        }

        if (settings.lastDisconnectSummary.isNotBlank()) {
            OneUiSectionHeader(if (isArabic) "آخر تنبيه مسجّل" else "Last recorded alert")
            OneUiCard {
                Column(modifier = Modifier.padding(22.dp)) {
                    Text(
                        text = settings.lastDisconnectSummary,
                        color = Color(0xFFF59E0B),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}
