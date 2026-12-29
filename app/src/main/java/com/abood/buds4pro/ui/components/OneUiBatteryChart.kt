package com.abood.buds4pro.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.abood.buds4pro.telemetry.BatterySample
import com.abood.buds4pro.telemetry.BatteryUsageSummary
import com.abood.buds4pro.telemetry.formatDurationShort
import com.abood.buds4pro.ui.theme.LocalOneUiColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Pixel-faithful Samsung One UI 7 "Since last charge" Battery Area Graph:
 *   - ⚡100 start badge pill
 *   - Smooth filled steel-blue area polygon (#C2D4EC dark / #559BFF light)
 *   - Crisp vertical "now" marker line + bright current % pill
 *   - Dashed/muted projected remaining battery tail + "X h Y m left" label
 *   - Battery level / Estimated battery level legend + tap-to-inspect tooltip
 */
@Composable
fun OneUiBatteryChart(
    summary: BatteryUsageSummary,
    isArabic: Boolean,
    modifier: Modifier = Modifier
) {
    val c = LocalOneUiColors.current
    val areaColor = if (c.isDark) Color(0xFFC2D4EC) else Color(0xFF4F94F8)
    val estimateColor = if (c.isDark) Color(0xFF4D5159) else Color(0xFFC5CEDB)
    val gridColor = if (c.isDark) Color(0xFF34363C) else Color(0xFFD5D9E2)

    val samples = remember(summary.samples, summary.startPercent, summary.currentPercent) {
        if (summary.samples.size >= 2) {
            summary.samples
        } else if (summary.currentPercent in 0..100) {
            val now = System.currentTimeMillis()
            val startMs = summary.sessionStartMs.takeIf { it > 0L } ?: (now - 60_000L)
            listOf(
                BatterySample(startMs, summary.startPercent, summary.startPercent, summary.startPercent, true, false),
                BatterySample(now, summary.currentPercent, summary.leftBattery, summary.rightBattery, true, false)
            )
        } else {
            emptyList()
        }
    }

    var inspectedSample by remember(samples) { mutableStateOf<BatterySample?>(null) }

    Column(modifier = modifier.fillMaxWidth()) {
        // Top row: ⚡100 pill on left + "100" axis label on right
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (c.isDark) Color(0xFF383A40) else Color(0xFFE3E7F0))
                    .padding(horizontal = 9.dp, vertical = 3.dp)
            ) {
                Text(
                    text = "⚡${summary.startPercent}",
                    color = c.textPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            if (inspectedSample != null) {
                val s = inspectedSample!!
                val timeStr = SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date(s.timestampMs))
                Text(
                    text = "$timeStr • ${s.batteryPercent}% (L ${s.leftPercent}% / R ${s.rightPercent}%)",
                    color = c.accentBlue,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
            }

            Text(
                text = "100",
                color = c.textSecondary,
                fontSize = 12.sp
            )
        }

        // Main Area Chart Canvas
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(148.dp)
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(148.dp)
                    .pointerInput(samples) {
                        detectTapGestures { offset ->
                            if (samples.isNotEmpty()) {
                                val chartWidth = size.width * 0.84f
                                val frac = (offset.x / chartWidth).coerceIn(0f, 1f)
                                val idx = (frac * (samples.size - 1)).toInt().coerceIn(0, samples.lastIndex)
                                inspectedSample = samples[idx]
                            }
                        }
                    }
            ) {
                val w = size.width
                val h = size.height
                val topPad = 4f
                val bottomPad = 6f
                val usableH = (h - topPad - bottomPad).coerceAtLeast(1f)
                val nowX = w * 0.84f // 84% historical curve, 16% projected remaining tail

                // Top 100% baseline & bottom 0% baseline
                drawLine(
                    color = gridColor,
                    start = Offset(0f, topPad),
                    end = Offset(w, topPad),
                    strokeWidth = 1.4f
                )
                drawLine(
                    color = gridColor,
                    start = Offset(0f, h - bottomPad),
                    end = Offset(w, h - bottomPad),
                    strokeWidth = 1.4f
                )
                // Mid 50% subtle dashed line
                drawLine(
                    color = gridColor.copy(alpha = 0.55f),
                    start = Offset(0f, topPad + usableH * 0.5f),
                    end = Offset(w, topPad + usableH * 0.5f),
                    strokeWidth = 1f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
                )

                if (samples.size >= 2) {
                    val tStart = samples.first().timestampMs
                    val tEnd = samples.last().timestampMs.coerceAtLeast(tStart + 1L)
                    val span = (tEnd - tStart).toFloat()

                    val areaPath = Path()
                    val strokePath = Path()
                    var lastX = 0f
                    var lastY = h - bottomPad

                    samples.forEachIndexed { idx, s ->
                        val frac = if (span > 1f) {
                            ((s.timestampMs - tStart) / span).coerceIn(0f, 1f)
                        } else {
                            idx.toFloat() / (samples.size - 1).coerceAtLeast(1)
                        }
                        val x = frac * nowX
                        val pctNorm = (s.batteryPercent.coerceIn(0, 100) / 100f)
                        val y = topPad + (1f - pctNorm) * usableH

                        if (idx == 0) {
                            areaPath.moveTo(x, h - bottomPad)
                            areaPath.lineTo(x, y)
                            strokePath.moveTo(x, y)
                        } else {
                            areaPath.lineTo(x, y)
                            strokePath.lineTo(x, y)
                        }
                        lastX = x
                        lastY = y
                    }

                    areaPath.lineTo(lastX, h - bottomPad)
                    areaPath.close()

                    // Historical filled area
                    drawPath(path = areaPath, color = areaColor)
                    drawPath(
                        path = strokePath,
                        color = areaColor,
                        style = Stroke(width = 2.5f, cap = StrokeCap.Round)
                    )

                    // Estimated remaining drain triangle (from nowX to w)
                    if (summary.currentPercent > 0) {
                        val estPath = Path().apply {
                            moveTo(nowX, h - bottomPad)
                            lineTo(nowX, lastY)
                            lineTo(w, h - bottomPad)
                            close()
                        }
                        drawPath(path = estPath, color = estimateColor.copy(alpha = 0.55f))
                        drawLine(
                            color = estimateColor,
                            start = Offset(nowX, lastY),
                            end = Offset(w, h - bottomPad),
                            strokeWidth = 2f,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                        )
                    }

                    // Crisp One UI 7 vertical "now" white divider line
                    drawLine(
                        color = if (c.isDark) Color.White else c.accentBlue,
                        start = Offset(nowX, topPad),
                        end = Offset(nowX, h - bottomPad),
                        strokeWidth = 2.4f
                    )
                }
            }

            // Current battery white pill positioned near bottom-right of the "now" line (matching screenshot)
            if (summary.currentPercent in 0..100) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 18.dp, bottom = 4.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (c.isDark) Color(0xFFF6F7FA) else c.accentBlue)
                        .padding(horizontal = 10.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "${summary.currentPercent}%",
                        color = if (c.isDark) Color(0xFF101215) else Color.White,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        Spacer(Modifier.height(6.dp))

        // Remaining time estimate row aligned right (matching "44 m left  (%)" in One UI 7 screenshot)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val remText = if (summary.estimatedRemainingMillis > 0L) {
                val dur = formatDurationShort(summary.estimatedRemainingMillis, isArabic)
                if (isArabic) "متبقي $dur" else "$dur left"
            } else {
                if (isArabic) "جاري الحساب..." else "Estimating..."
            }
            Text(
                text = remText,
                color = c.textPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium
            )
            Spacer(Modifier.width(12.dp))
            Text(
                text = "(%)",
                color = c.textSecondary,
                fontSize = 12.sp
            )
        }

        Spacer(Modifier.height(10.dp))

        // Legend matching One UI 7 ("● Battery level" / "● Estimated battery level")
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(areaColor)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (isArabic) "مستوى البطارية" else "Battery level",
                    color = c.textSecondary,
                    fontSize = 13.sp
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(estimateColor)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (isArabic) "مستوى البطارية المتوقع" else "Estimated battery level",
                    color = c.textSecondary,
                    fontSize = 13.sp
                )
            }
        }
    }
}
