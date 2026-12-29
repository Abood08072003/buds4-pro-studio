package com.abood.buds4pro.ui.screens

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.drawable.Drawable
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.abood.buds4pro.BudsApplication
import com.abood.buds4pro.telemetry.AppAudioUsage
import com.abood.buds4pro.telemetry.formatDurationShort
import com.abood.buds4pro.ui.components.OneUiBatteryChart
import com.abood.buds4pro.ui.components.OneUiCard
import com.abood.buds4pro.ui.components.OneUiDivider
import com.abood.buds4pro.ui.components.OneUiMasterSwitchCard
import com.abood.buds4pro.ui.components.OneUiSubScreenTopBar
import com.abood.buds4pro.ui.theme.LocalOneUiColors
import java.util.Locale

/**
 * Samsung One UI 7 Device Care style "Since last charge" battery & usage screen for Galaxy Buds4 Pro.
 */
@Composable
fun BatteryUsageScreen(onBack: () -> Unit) {
    val c = LocalOneUiColors.current
    val app = BudsApplication.instance
    val summary by app.smepMonitor.usageSummary.collectAsState()
    val telemetry by app.smepMonitor.state.collectAsState()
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
            title = if (isArabic) "منذ آخر شحن" else "Since last charge",
            onBack = onBack,
            trailing = {
                Row {
                    IconButton(onClick = { app.smepMonitor.refreshAsync(includeHistory = true) }) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Sync SMEP",
                            tint = c.textPrimary
                        )
                    }
                    IconButton(onClick = { app.smepMonitor.resetBatterySession() }) {
                        Icon(
                            imageVector = Icons.Rounded.RestartAlt,
                            contentDescription = "Reset session",
                            tint = c.textPrimary
                        )
                    }
                }
            }
        )

        // Independent ON/OFF master switch for Battery Tracking
        OneUiMasterSwitchCard(
            checked = settings.batteryTrackingEnabled,
            onCheckedChange = { app.preferences.setBatteryTrackingEnabled(it) },
            labelOn = if (isArabic) "تتبع البطارية مفعّل" else "Tracking on",
            labelOff = if (isArabic) "تتبع البطارية متوقف" else "Tracking off"
        )

        Spacer(Modifier.height(12.dp))

        // Main One UI 7 "Since last charge" Card
        OneUiCard {
            Column(modifier = Modifier.padding(horizontal = 22.dp, vertical = 20.dp)) {
                val elapsedText = formatDurationShort(summary.elapsedMillis, isArabic)
                val headline = if (summary.currentPercent in 0..100) {
                    if (isArabic) {
                        "تم استخدام ${summary.usedPercent}% خلال $elapsedText"
                    } else {
                        "Used ${summary.usedPercent}% in $elapsedText"
                    }
                } else {
                    if (isArabic) "بانتظار اتصال سماعة Buds4 Pro..." else "Waiting for Buds4 Pro..."
                }

                Text(
                    text = headline,
                    color = c.textPrimary,
                    fontSize = 23.sp,
                    fontWeight = FontWeight.Bold
                )

                Spacer(Modifier.height(10.dp))

                Text(
                    text = if (isArabic) {
                        "وقت الارتداء الفعلي: ${formatDurationShort(summary.inEarMillis, true)}"
                    } else {
                        "In-ear active time: ${formatDurationShort(summary.inEarMillis, false)}"
                    },
                    color = c.textSecondary,
                    fontSize = 14.5.sp
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = if (isArabic) {
                        "وقت الاتصال الخامل: ${formatDurationShort(summary.idleConnectedMillis, true)}"
                    } else {
                        "Connected idle time: ${formatDurationShort(summary.idleConnectedMillis, false)}"
                    },
                    color = c.textSecondary,
                    fontSize = 14.5.sp
                )

                Spacer(Modifier.height(18.dp))

                // Exact One UI 7 Area Graph
                OneUiBatteryChart(summary = summary, isArabic = isArabic)

                Spacer(Modifier.height(18.dp))

                // L / R / Case + Drain Rate Health Strip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(c.cardElevated)
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    BatteryPillStat(
                        label = if (isArabic) "يسار" else "Left",
                        value = if (telemetry.batteryLeft >= 0) "${telemetry.batteryLeft}%" else "--"
                    )
                    BatteryPillStat(
                        label = if (isArabic) "يمين" else "Right",
                        value = if (telemetry.batteryRight >= 0) "${telemetry.batteryRight}%" else "--"
                    )
                    BatteryPillStat(
                        label = if (isArabic) "العلبة" else "Case",
                        value = if (telemetry.batteryCase >= 0) "${telemetry.batteryCase}%" else "--"
                    )
                    BatteryPillStat(
                        label = if (isArabic) "معدل الصرف" else "Drain/hr",
                        value = if (summary.drainRatePerHour > 0) "${summary.drainRatePerHour}%" else "--"
                    )
                }

                Spacer(Modifier.height(22.dp))

                // "Usage by apps and features" section matching One UI 7 screenshot
                Text(
                    text = if (isArabic) "الاستخدام حسب التطبيقات والميزات" else "Usage by apps and features",
                    color = c.textSecondary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium
                )

                Spacer(Modifier.height(12.dp))

                if (summary.appUsage.isEmpty()) {
                    Text(
                        text = if (isArabic) {
                            "سيظهر هنا وقت استماعك ونسبة الاستهلاك لكل تطبيق (YouTube، WhatsApp، PUBG...) أثناء استخدام السماعة. تأكد من تفعيل خدمة إمكانية الوصول لدقة تتبع التطبيقات."
                        } else {
                            "Listening time and battery share per app (YouTube, WhatsApp, PUBG...) will appear here as you use your Buds4 Pro. Enable Accessibility for automatic per-app tracking."
                        },
                        color = c.textSecondary,
                        fontSize = 13.5.sp,
                        lineHeight = 19.sp
                    )
                } else {
                    summary.appUsage.forEachIndexed { index, item ->
                        AppUsageRow(item = item, isArabic = isArabic)
                        if (index < summary.appUsage.lastIndex) {
                            Spacer(Modifier.height(12.dp))
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        // ANC / Wear Breakdown Card
        OneUiCard {
            Column(modifier = Modifier.padding(horizontal = 22.dp, vertical = 16.dp)) {
                Text(
                    text = if (isArabic) "تفاصيل صحة البطارية" else "Battery health breakdown",
                    color = c.textPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(8.dp))
                OneUiDivider()
                Spacer(Modifier.height(10.dp))
                val delta = telemetry.leftRightDelta
                val deltaColor = if (delta >= 15) Color(0xFFF87171) else Color(0xFF34D399)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (isArabic) "الفرق بين اليسار واليمين" else "Left / Right balance delta",
                        color = c.textSecondary,
                        fontSize = 14.sp
                    )
                    Text(
                        text = "$delta%",
                        color = deltaColor,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (isArabic) "وقت استخدام العزل (ANC / تكيفي)" else "ANC / Adaptive active time",
                        color = c.textSecondary,
                        fontSize = 14.sp
                    )
                    Text(
                        text = formatDurationShort(summary.ancActiveMillis, isArabic),
                        color = c.textPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (isArabic) "مصدر القراءة" else "Telemetry source",
                        color = c.textSecondary,
                        fontSize = 14.sp
                    )
                    Text(
                        text = if (isArabic) telemetry.source.labelAr else telemetry.source.labelEn,
                        color = c.accentBlue,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }

        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun BatteryPillStat(label: String, value: String) {
    val c = LocalOneUiColors.current
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, color = c.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(2.dp))
        Text(label, color = c.textSecondary, fontSize = 11.5.sp)
    }
}

@Composable
private fun AppUsageRow(item: AppAudioUsage, isArabic: Boolean) {
    val c = LocalOneUiColors.current
    val context = LocalContext.current
    val iconBitmap = remember(item.packageName) {
        runCatching {
            val d = context.packageManager.getApplicationIcon(item.packageName)
            drawableToBitmap(d, 96)
        }.getOrNull()
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (iconBitmap != null) {
            Image(
                bitmap = iconBitmap.asImageBitmap(),
                contentDescription = item.appLabel,
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
            )
        } else {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(c.cardElevated),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Headphones,
                    contentDescription = null,
                    tint = c.accentBlue,
                    modifier = Modifier.size(22.dp)
                )
            }
        }

        Spacer(Modifier.width(14.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.appLabel,
                color = c.textPrimary,
                fontSize = 16.5.sp,
                fontWeight = FontWeight.Medium
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = if (isArabic) {
                    "${formatDurationShort(item.activeMillis, true)} على السماعة"
                } else {
                    "${formatDurationShort(item.activeMillis, false)} on Buds"
                },
                color = c.textSecondary,
                fontSize = 13.5.sp
            )
        }

        Text(
            text = "${item.estimatedBatteryPercent}%",
            color = c.textPrimary,
            fontSize = 15.5.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

private fun drawableToBitmap(drawable: Drawable, sizePx: Int): Bitmap {
    val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(bmp)
    drawable.setBounds(0, 0, sizePx, sizePx)
    drawable.draw(canvas)
    return bmp
}
