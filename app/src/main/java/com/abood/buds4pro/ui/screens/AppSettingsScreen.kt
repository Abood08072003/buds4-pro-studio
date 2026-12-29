package com.abood.buds4pro.ui.screens

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import android.content.pm.PackageManager
import rikka.shizuku.Shizuku
import com.abood.buds4pro.service.ShizukuStatus
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.abood.buds4pro.R
import com.abood.buds4pro.data.AppSettingsState
import com.abood.buds4pro.data.BudsPreferencesRepository
import com.abood.buds4pro.protocol.BudsState
import com.abood.buds4pro.service.BudsNotificationListenerService
import com.abood.buds4pro.service.DeviceCapabilities
import com.abood.buds4pro.service.OfficialAppCoexistence
import com.abood.buds4pro.service.TouchRemapAccessibilityService
import com.abood.buds4pro.ui.components.OneUiCard
import com.abood.buds4pro.ui.components.OneUiDivider
import com.abood.buds4pro.ui.components.OneUiNavRow
import com.abood.buds4pro.ui.components.OneUiSectionHeader
import com.abood.buds4pro.ui.components.OneUiSubScreenTopBar
import com.abood.buds4pro.ui.components.OneUiSwitchRow
import com.abood.buds4pro.ui.theme.LocalOneUiColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

@Composable
fun AppSettingsScreen(
    appSettings: AppSettingsState,
    prefs: BudsPreferencesRepository,
    onReconnect: () -> Unit,
    onOpenProtocolInspector: () -> Unit,
    onBack: () -> Unit
) {
    val c = LocalOneUiColors.current
    val context = LocalContext.current
    val isArabic = Locale.getDefault().language == "ar"
    val scope = rememberCoroutineScope()

    var officialFrozen by remember { mutableStateOf(OfficialAppCoexistence.isOfficialAppDisabled(context)) }
    var shizukuStatus by remember { mutableStateOf(OfficialAppCoexistence.getShizukuStatus()) }
    var pendingFreezeTarget by remember { mutableStateOf<Boolean?>(null) }
    var shizukuFeedback by remember { mutableStateOf<String?>(null) }

    fun executeFreezeToggle(freeze: Boolean) {
        scope.launch {
            val (ok, msg) = withContext(Dispatchers.IO) {
                OfficialAppCoexistence.setOfficialAppFrozen(freeze)
            }
            shizukuStatus = OfficialAppCoexistence.getShizukuStatus()
            if (ok) {
                officialFrozen = OfficialAppCoexistence.isOfficialAppDisabled(context)
                shizukuFeedback = if (officialFrozen) {
                    if (isArabic) "تم التجميد عبر Shizuku بنجاح — جارٍ الاتصال…" else "Paused via Shizuku — reconnecting…"
                } else {
                    if (isArabic) "تمت استعادة تطبيق سامسونج الرسمي بنجاح" else "Official Samsung plugin restored"
                }
                if (officialFrozen) onReconnect()
            } else {
                shizukuFeedback = msg
            }
        }
    }

    DisposableEffect(Unit) {
        val listener = Shizuku.OnRequestPermissionResultListener { requestCode, grantResult ->
            if (requestCode == OfficialAppCoexistence.SHIZUKU_PERMISSION_REQUEST_CODE) {
                shizukuStatus = OfficialAppCoexistence.getShizukuStatus()
                if (grantResult == PackageManager.PERMISSION_GRANTED) {
                    pendingFreezeTarget?.let { target ->
                        pendingFreezeTarget = null
                        executeFreezeToggle(target)
                    }
                } else {
                    pendingFreezeTarget = null
                    shizukuFeedback = if (isArabic) "تم رفض صلاحية Shizuku" else "Shizuku permission denied"
                }
            }
        }
        runCatching { Shizuku.addRequestPermissionResultListener(listener) }
        onDispose {
            runCatching { Shizuku.removeRequestPermissionResultListener(listener) }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.background)
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
    ) {
        OneUiSubScreenTopBar(
            title = stringResource(R.string.app_settings),
            onBack = onBack
        )

        // Official App Coexistence (Freeze / Restore without uninstalling via Official Shizuku Binder SDK)
        OneUiSectionHeader(if (isArabic) "التعايش مع تطبيق سامسونج الرسمي" else "Official Samsung Plugin Coexistence")
        OneUiCard {
            OneUiSwitchRow(
                title = if (isArabic) "تجميد إضافة Buds Unite الرسمية مؤقتاً" else "Pause official Buds Unite plugin (Shizuku)",
                subtitle = shizukuFeedback ?: buildString {
                    append(OfficialAppCoexistence.formatShizukuStatus(shizukuStatus, isArabic))
                    append(" • ")
                    append(
                        if (officialFrozen) {
                            if (isArabic) "الإضافة الرسمية مجمّدة حالياً" else "Official plugin currently paused"
                        } else {
                            if (isArabic) "الإضافة الرسمية نشطة" else "Official plugin active"
                        }
                    )
                },
                checked = officialFrozen,
                onCheckedChange = { freeze ->
                    val status = OfficialAppCoexistence.getShizukuStatus()
                    shizukuStatus = status
                    when (status) {
                        ShizukuStatus.AUTHORIZED -> executeFreezeToggle(freeze)
                        ShizukuStatus.PERMISSION_REQUIRED -> {
                            pendingFreezeTarget = freeze
                            shizukuFeedback = if (isArabic) "يرجى الموافقة على نافذة Shizuku…" else "Please allow Buds4 Pro in Shizuku…"
                            OfficialAppCoexistence.requestShizukuPermission()
                        }
                        ShizukuStatus.NOT_RUNNING -> {
                            shizukuFeedback = OfficialAppCoexistence.formatShizukuStatus(status, isArabic)
                        }
                    }
                }
            )
        }

        // Official-Style Case-Open Pop-up
        OneUiSectionHeader(if (isArabic) "النافذة المنبثقة (Pop-up)" else "Case-Open Pop-up")
        OneUiCard {
            OneUiSwitchRow(
                title = if (isArabic) "إظهار النافذة المنبثقة عند الاتصال" else "Show One UI Pop-up card on connect",
                subtitle = if (Settings.canDrawOverlays(context)) {
                    if (isArabic) "صلاحية الظهور فوق التطبيقات مفعّلة" else "Appear on top permission granted"
                } else {
                    if (isArabic) "يتطلب صلاحية الظهور فوق التطبيقات" else "Requires Appear on top permission"
                },
                checked = appSettings.popupOverlayEnabled,
                onCheckedChange = { enabled ->
                    prefs.setPopupOverlayEnabled(enabled)
                    if (enabled && !Settings.canDrawOverlays(context)) {
                        runCatching {
                            context.startActivity(
                                Intent(
                                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                    Uri.parse("package:${context.packageName}")
                                )
                            )
                        }
                    }
                }
            )
            OneUiDivider()
            OneUiSwitchRow(
                title = if (isArabic) "استشعار فتح العلبة عبر BLE (0x0075)" else "Case-open BLE beacon detection (0x0075)",
                subtitle = if (isArabic) "مسح منخفض الطاقة مفلتر عتادياً مثل تطبيق سامسونج الرسمي" else "Low-power hardware-filtered Samsung beacon detection",
                checked = appSettings.bleCaseOpenScanEnabled,
                onCheckedChange = { prefs.setBleCaseOpenScanEnabled(it) }
            )
        }

        // Permissions Health
        OneUiSectionHeader(if (isArabic) "الصلاحيات والخدمات" else "Permissions & Services")
        OneUiCard {
            OneUiNavRow(
                title = if (isArabic) "خدمة تخصيص اللمسات (Accessibility)" else "Touch Remap Accessibility Service",
                subtitle = if (TouchRemapAccessibilityService.isServiceRunning) "Active" else "Tap to enable",
                subtitleHighlight = TouchRemapAccessibilityService.isServiceRunning,
                onClick = { runCatching { context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) } }
            )
            OneUiDivider()
            OneUiNavRow(
                title = if (isArabic) "الوصول للإشعارات (لمكالمات VoIP والمنبّهات)" else "Notification Access (VoIP Calls & Alarms)",
                subtitle = if (BudsNotificationListenerService.isConnected()) "Active" else "Tap to enable",
                subtitleHighlight = BudsNotificationListenerService.isConnected(),
                onClick = { runCatching { context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) } }
            )
            OneUiDivider()
            OneUiNavRow(
                title = if (isArabic) "فاحص البروتوكول المباشر (Protocol Inspector)" else "Live RFCOMM Protocol Inspector",
                subtitle = if (isArabic) "عرض حزم TX/RX السداسية الحية مع السماعة" else "Inspect live TX/RX hex frames with Buds4 Pro",
                onClick = onOpenProtocolInspector
            )
        }
        Spacer(Modifier.height(28.dp))
    }
}

@Composable
fun AboutEarbudsScreen(
    budsState: BudsState,
    capabilities: DeviceCapabilities,
    onBack: () -> Unit
) {
    val c = LocalOneUiColors.current
    val isArabic = Locale.getDefault().language == "ar"

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.background)
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
    ) {
        OneUiSubScreenTopBar(
            title = stringResource(R.string.about_earbuds),
            onBack = onBack
        )

        OneUiCard {
            OneUiNavRow(if (isArabic) "اسم الجهاز" else "Device name", budsState.deviceName) {}
            OneUiDivider()
            OneUiNavRow("MAC Address", budsState.macAddress.ifBlank { "—" }) {}
            OneUiDivider()
            OneUiNavRow(if (isArabic) "إصدار النظام الداخلي" else "Firmware version", budsState.firmwareVersion) {}
            OneUiDivider()
            OneUiNavRow(if (isArabic) "الرقم التسلسلي (يسار)" else "Left serial number", budsState.leftSerial) {}
            OneUiDivider()
            OneUiNavRow(if (isArabic) "الرقم التسلسلي (يمين)" else "Right serial number", budsState.rightSerial) {}
            OneUiDivider()
            OneUiNavRow(if (isArabic) "الهاتف المضيف" else "Host device", "${capabilities.modelName} • ${capabilities.activeCodecLabel}") {}
            OneUiDivider()
            OneUiNavRow("Buds4 Pro Studio", "v1.0.1 • Open Source (MIT) • github.com/Abood08072003/buds4-pro-studio") {}
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
fun ProtocolInspectorScreen(
    budsState: BudsState,
    onBack: () -> Unit
) {
    val c = LocalOneUiColors.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.background)
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
    ) {
        OneUiSubScreenTopBar(title = "RFCOMM Protocol Inspector", onBack = onBack)
        OneUiCard {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "UUID: B4A9D6A0-B2E3-4E40-976D-A69F167EA895 • ${budsState.connectionState}",
                    color = c.accentBlue,
                    fontSize = 12.sp,
                    fontFamily = FontFamily.Monospace
                )
                Spacer(Modifier.height(10.dp))
                if (budsState.protocolLogs.isEmpty()) {
                    Text(
                        text = "No frames captured yet. Connect Buds4 Pro to observe live TX/RX packets.",
                        color = c.textSecondary,
                        fontSize = 13.sp
                    )
                } else {
                    budsState.protocolLogs.asReversed().forEach { log ->
                        Text(
                            text = "[${log.direction}] ${log.msgIdHex}  ${log.hex}",
                            color = if (log.direction == "TX") c.accentBlue else c.textPrimary,
                            fontSize = 11.5.sp,
                            fontFamily = FontFamily.Monospace,
                            modifier = Modifier.padding(vertical = 3.dp)
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
fun SearchSettingsScreen(
    onNavigate: (String) -> Unit,
    onBack: () -> Unit
) {
    val c = LocalOneUiColors.current
    val isArabic = Locale.getDefault().language == "ar"
    var query by remember { mutableStateOf("") }

    val entries = listOf(
        Triple("noise_detail", "Auto switch to ambient sound / ANC / Siren detect", "التبديل التلقائي للصوت المحيطي / العزل / صفارات الإنذار"),
        Triple("media_controls", "Media controls / Custom touch remapping / Pinch", "عناصر التحكم بالوسائط / تخصيص اللمسات"),
        Triple("pinch_hold_left", "Pinch and hold Left", "الضغط المطوّل اليسار"),
        Triple("pinch_hold_right", "Pinch and hold Right", "الضغط المطوّل اليمين"),
        Triple("head_gestures", "Head gestures (Nod Yes / Shake No)", "إيماءات الرأس (نعم / لا)"),
        Triple("voice_commands", "Voice commands / Custom Arabic & English commands", "الأوامر الصوتية / أوامر مخصصة"),
        Triple("sound_quality", "Sound quality / Equalizer / 9-band EQ / 360 Audio / UHQ", "جودة الصوت / المعادل / 360 / UHQ"),
        Triple("call_controls", "Call controls / Sidetone / Ambient during calls", "المكالمات / الصوت المحيطي أثناء المكالمات"),
        Triple("accessibility", "Accessibility / Hearing enhancements / Neck stretch", "إمكانية الوصول / السمع / تمديد الرقبة"),
        Triple("advanced_features", "Auto wear audio routing / Gaming mode / Earbud fit test", "توجيه الصوت التلقائي / وضع الألعاب / اختبار الملاءمة"),
        Triple("find_my_earbuds", "Find My Earbuds / Ring", "العثور على سماعاتي / الرنين"),
        Triple("app_settings", "Shizuku / Pause official app / Pop-up / Protocol Inspector", "تجميد الرسمي / النافذة المنبثقة / فاحص البروتوكول")
    )

    val filtered = entries.filter { (_, en, ar) ->
        query.isBlank() || en.contains(query, ignoreCase = true) || ar.contains(query, ignoreCase = true)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.background)
            .navigationBarsPadding()
    ) {
        OneUiSubScreenTopBar(
            title = if (isArabic) "بحث في إعدادات السماعة" else "Search settings",
            onBack = onBack
        )
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text(if (isArabic) "ابحث عن ميزة…" else "Search any feature…") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
        )
        Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
            OneUiCard {
                filtered.forEachIndexed { idx, (route, en, ar) ->
                    OneUiNavRow(
                        title = if (isArabic) ar else en,
                        onClick = { onNavigate(route) }
                    )
                    if (idx < filtered.lastIndex) OneUiDivider()
                }
            }
        }
    }
}
