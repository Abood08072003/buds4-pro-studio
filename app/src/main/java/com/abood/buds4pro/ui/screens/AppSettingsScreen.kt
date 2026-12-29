package com.abood.buds4pro.ui.screens

import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.abood.buds4pro.BudsApplication
import com.abood.buds4pro.BuildConfig
import com.abood.buds4pro.service.BudsNotificationListenerService
import com.abood.buds4pro.service.OfficialAppCoexistence
import com.abood.buds4pro.service.ShizukuStatus
import com.abood.buds4pro.service.TouchRemapAccessibilityService
import com.abood.buds4pro.ui.components.OneUiCard
import com.abood.buds4pro.ui.components.OneUiDivider
import com.abood.buds4pro.ui.components.OneUiNavRow
import com.abood.buds4pro.ui.components.OneUiSectionHeader
import com.abood.buds4pro.ui.components.OneUiSubScreenTopBar
import com.abood.buds4pro.ui.theme.LocalOneUiColors
import rikka.shizuku.Shizuku
import java.util.Locale

@Composable
fun AppSettingsScreen(onBack: () -> Unit) {
    val c = LocalOneUiColors.current
    val context = LocalContext.current
    val app = BudsApplication.instance
    val telemetry by app.smepMonitor.state.collectAsState()
    val isArabic = Locale.getDefault().language == "ar"

    var shizukuStatus by remember { mutableStateOf(OfficialAppCoexistence.getShizukuStatus()) }
    val officialInstalled = remember { OfficialAppCoexistence.isOfficialAppInstalled(context) }

    DisposableEffect(Unit) {
        val permListener = Shizuku.OnRequestPermissionResultListener { requestCode, grantResult ->
            if (requestCode == OfficialAppCoexistence.SHIZUKU_PERMISSION_REQUEST_CODE) {
                shizukuStatus = if (grantResult == PackageManager.PERMISSION_GRANTED) {
                    ShizukuStatus.AUTHORIZED
                } else {
                    OfficialAppCoexistence.getShizukuStatus()
                }
                if (shizukuStatus == ShizukuStatus.AUTHORIZED) {
                    app.smepMonitor.refreshAsync(includeHistory = true)
                }
            }
        }
        runCatching { Shizuku.addRequestPermissionResultListener(permListener) }
        onDispose {
            runCatching { Shizuku.removeRequestPermissionResultListener(permListener) }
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
            title = if (isArabic) "إعدادات التطبيق و Shizuku" else "Companion settings",
            onBack = onBack
        )

        OneUiSectionHeader(if (isArabic) "التكامل مع التطبيق الرسمي" else "Official Samsung app coexistence")

        OneUiCard {
            OneUiNavRow(
                title = if (isArabic) "فتح تطبيق Galaxy Buds4 Pro الرسمي" else "Open official Galaxy Buds4 Pro app",
                subtitle = if (officialInstalled) {
                    if (isArabic) "يعمل التطبيق الرسمي بشكل طبيعي 100% بدون أي تعارض RFCOMM" else "Official app stays 100% active with zero RFCOMM conflict"
                } else {
                    if (isArabic) "التطبيق الرسمي غير مثبّت" else "Official plugin not installed"
                },
                subtitleHighlight = officialInstalled,
                onClick = { OfficialAppCoexistence.openOfficialBudsApp(context) }
            )
            OneUiDivider()
            OneUiNavRow(
                title = if (isArabic) "ربط Shizuku (مزامنة سجل البطارية SMEP)" else "Shizuku SMEP history sync",
                subtitle = OfficialAppCoexistence.formatShizukuStatus(shizukuStatus, isArabic),
                subtitleHighlight = shizukuStatus == ShizukuStatus.AUTHORIZED,
                onClick = {
                    shizukuStatus = OfficialAppCoexistence.getShizukuStatus()
                    if (shizukuStatus == ShizukuStatus.PERMISSION_REQUIRED) {
                        OfficialAppCoexistence.requestShizukuPermission()
                    } else if (shizukuStatus == ShizukuStatus.AUTHORIZED) {
                        app.smepMonitor.refreshAsync(includeHistory = true)
                    }
                }
            )
        }

        OneUiSectionHeader(if (isArabic) "صلاحيات المميزات الذكية" else "Smart feature permissions")

        OneUiCard {
            val a11yOn = TouchRemapAccessibilityService.isServiceRunning
            OneUiNavRow(
                title = if (isArabic) "خدمة إمكانية الوصول (Accessibility)" else "Accessibility service",
                subtitle = if (a11yOn) {
                    if (isArabic) "مفعّلة — اللمسات المخصصة وبروفايل التطبيقات وتتبع الاستهلاك" else "Active — Touch remap, Per-app volume & App usage tracking"
                } else {
                    if (isArabic) "غير مفعّلة — اضغط للتفعيل" else "Off — Tap to enable in Android Settings"
                },
                subtitleHighlight = a11yOn,
                onClick = { context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
            )
            OneUiDivider()
            val notifOn = BudsNotificationListenerService.instance != null
            OneUiNavRow(
                title = if (isArabic) "الوصول للإشعارات (Notification access)" else "Notification access",
                subtitle = if (notifOn) {
                    if (isArabic) "مفعّل — قراءة الإشعارات الذكية أثناء الارتداء" else "Active — Smart Arabic/English in-ear notification reader"
                } else {
                    if (isArabic) "غير مفعّل — اضغط للتفعيل" else "Off — Tap to grant notification access"
                },
                subtitleHighlight = notifOn,
                onClick = { context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
            )
        }

        OneUiSectionHeader(if (isArabic) "حالة Samsung SMEP الحية" else "Live Samsung SMEP diagnostics")

        OneUiCard {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(
                    text = "${telemetry.deviceName} (${telemetry.modelName})",
                    color = c.textPrimary,
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "MAC: ${telemetry.macAddress.ifBlank { "--" }}  •  FW: ${telemetry.firmwareVersion.ifBlank { "--" }}",
                    color = c.textSecondary,
                    fontSize = 13.sp
                )
                Text(
                    text = "L: ${telemetry.batteryLeft}% (${telemetry.wearLeft.labelEn})  |  R: ${telemetry.batteryRight}% (${telemetry.wearRight.labelEn})  |  Case: ${telemetry.batteryCase}%",
                    color = c.textSecondary,
                    fontSize = 13.sp
                )
                Text(
                    text = "Source: ${telemetry.source.labelEn}  •  Noise: ${telemetry.noiseMode.labelEn}",
                    color = c.accentBlue,
                    fontSize = 13.sp
                )
            }
        }

        OneUiSectionHeader(if (isArabic) "حول التطبيق" else "About")

        OneUiCard {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(
                    text = "Buds4 Pro+ Companion v${BuildConfig.VERSION_NAME}",
                    color = c.textPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = if (isArabic) {
                        "تطبيق مُكمّل مفتوح المصدر (MIT) يعمل بسلام بجانب تطبيق سامسونج الرسمي."
                    } else {
                        "Open-source (MIT) One UI 7 companion working seamlessly alongside Samsung's official Buds4 Pro app."
                    },
                    color = c.textSecondary,
                    fontSize = 13.5.sp
                )
            }
        }

        Spacer(Modifier.height(24.dp))
    }
}
