package com.abood.buds4pro.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBackIos
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.abood.buds4pro.ui.theme.LocalOneUiColors

@Composable
fun OneUiCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val c = LocalOneUiColors.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .clip(RoundedCornerShape(26.dp))
            .background(c.cardSurface),
        content = content
    )
}

@Composable
fun OneUiSectionHeader(title: String) {
    val c = LocalOneUiColors.current
    Text(
        text = title,
        color = c.sectionTitle,
        fontSize = 13.sp,
        fontWeight = FontWeight.Medium,
        modifier = Modifier.padding(start = 28.dp, end = 28.dp, top = 16.dp, bottom = 8.dp)
    )
}

@Composable
fun OneUiDivider() {
    val c = LocalOneUiColors.current
    HorizontalDivider(
        color = c.divider,
        thickness = 0.7.dp,
        modifier = Modifier.padding(horizontal = 20.dp)
    )
}

@Composable
fun OneUiSubScreenTopBar(
    title: String,
    onBack: () -> Unit,
    trailing: (@Composable () -> Unit)? = null
) {
    val c = LocalOneUiColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 8.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBackIos,
                contentDescription = "Back",
                tint = c.headerAccent,
                modifier = Modifier.size(20.dp)
            )
        }
        Text(
            text = title,
            color = c.headerAccent,
            fontSize = 21.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f)
        )
        if (trailing != null) trailing()
    }
}

@Composable
fun OneUiMasterSwitchCard(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    labelOn: String = "On",
    labelOff: String = "Off"
) {
    val c = LocalOneUiColors.current
    OneUiCard {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onCheckedChange(!checked) }
                .padding(horizontal = 22.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (checked) labelOn else labelOff,
                color = c.textPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f)
            )
            OneUiSwitch(checked = checked, onCheckedChange = onCheckedChange)
        }
    }
}

@Composable
fun OneUiSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true
) {
    val c = LocalOneUiColors.current
    Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        enabled = enabled,
        colors = SwitchDefaults.colors(
            checkedThumbColor = c.switchThumb,
            checkedTrackColor = c.switchCheckedTrack,
            checkedBorderColor = Color.Transparent,
            uncheckedThumbColor = c.switchThumb,
            uncheckedTrackColor = c.switchUncheckedTrack,
            uncheckedBorderColor = Color.Transparent,
            disabledCheckedTrackColor = c.switchCheckedTrack.copy(alpha = 0.4f),
            disabledUncheckedTrackColor = c.switchUncheckedTrack.copy(alpha = 0.4f)
        )
    )
}

/**
 * Matches One UI 7 split row (click left side to open detail screen, vertical hairline divider, toggle switch on right).
 */
@Composable
fun OneUiSplitSwitchRow(
    title: String,
    subtitle: String? = null,
    subtitleHighlight: Boolean = false,
    checked: Boolean,
    enabled: Boolean = true,
    onRowClick: () -> Unit,
    onCheckedChange: (Boolean) -> Unit
) {
    val c = LocalOneUiColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else 0.45f)
            .clickable(enabled = enabled, onClick = onRowClick)
            .padding(start = 22.dp, end = 18.dp, top = 14.dp, bottom = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = c.textPrimary,
                fontSize = 17.sp,
                fontWeight = FontWeight.Normal
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    color = if (subtitleHighlight) c.accentBlue else c.textSecondary,
                    fontSize = 13.5.sp
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Box(
            modifier = Modifier
                .width(1.dp)
                .height(24.dp)
                .background(c.divider)
        )
        Spacer(Modifier.width(14.dp))
        OneUiSwitch(checked = checked, onCheckedChange = onCheckedChange, enabled = enabled)
    }
}

@Composable
fun OneUiSwitchRow(
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    enabled: Boolean = true,
    badge: String? = null,
    onCheckedChange: (Boolean) -> Unit
) {
    val c = LocalOneUiColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else 0.45f)
            .clickable(enabled = enabled) { onCheckedChange(!checked) }
            .padding(start = 22.dp, end = 18.dp, top = 14.dp, bottom = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = title,
                    color = c.textPrimary,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Normal
                )
                if (!badge.isNullOrBlank()) {
                    Spacer(Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(c.accentBlue.copy(alpha = 0.18f))
                            .padding(horizontal = 7.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = badge,
                            color = c.accentBlue,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
            if (!subtitle.isNullOrBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    color = c.textSecondary,
                    fontSize = 13.5.sp
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        OneUiSwitch(checked = checked, onCheckedChange = onCheckedChange, enabled = enabled)
    }
}

@Composable
fun OneUiNavRow(
    title: String,
    subtitle: String? = null,
    subtitleHighlight: Boolean = false,
    enabled: Boolean = true,
    badge: String? = null,
    onClick: () -> Unit
) {
    val c = LocalOneUiColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else 0.45f)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 22.dp, vertical = 15.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = title,
                color = c.textPrimary,
                fontSize = 17.sp,
                fontWeight = FontWeight.Normal
            )
            if (!badge.isNullOrBlank()) {
                Spacer(Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(c.accentBlue.copy(alpha = 0.18f))
                        .padding(horizontal = 7.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = badge,
                        color = c.accentBlue,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
        if (!subtitle.isNullOrBlank()) {
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                color = if (subtitleHighlight) c.accentBlue else c.textSecondary,
                fontSize = 13.5.sp
            )
        }
    }
}

@Composable
fun OneUiSliderRow(
    title: String,
    value: Int,
    range: IntRange,
    lowLabel: String = "Low",
    highLabel: String = "High",
    onValueChange: (Int) -> Unit
) {
    val c = LocalOneUiColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 22.dp, vertical = 10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(title, color = c.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.Medium)
            Text("${value + 1} / ${range.last + 1}", color = c.accentBlue, fontSize = 13.sp)
        }
        Slider(
            value = value.toFloat(),
            onValueChange = { onValueChange(it.toInt()) },
            valueRange = range.first.toFloat()..range.last.toFloat(),
            steps = (range.last - range.first - 1).coerceAtLeast(0),
            colors = SliderDefaults.colors(
                thumbColor = c.accentBlue,
                activeTrackColor = c.accentBlue,
                inactiveTrackColor = c.divider
            )
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(lowLabel, color = c.textSecondary, fontSize = 12.sp)
            Text(highLabel, color = c.textSecondary, fontSize = 12.sp)
        }
    }
}

@Composable
fun OneUiStatusDot(active: Boolean) {
    val color = if (active) Color(0xFF34D399) else Color(0xFF6B7280)
    Box(
        modifier = Modifier
            .size(8.dp)
            .clip(CircleShape)
            .background(color)
    )
}
