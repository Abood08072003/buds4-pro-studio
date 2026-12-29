package com.abood.buds4pro.ui.screens

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.abood.buds4pro.R
import com.abood.buds4pro.data.AppSettingsState
import com.abood.buds4pro.data.BudsAction
import com.abood.buds4pro.data.BudsPreferencesRepository
import com.abood.buds4pro.data.GestureSlot
import com.abood.buds4pro.protocol.BudsProtocolEncoder
import com.abood.buds4pro.protocol.BudsRfcommClient
import com.abood.buds4pro.protocol.BudsState
import com.abood.buds4pro.service.TouchRemapAccessibilityService
import com.abood.buds4pro.ui.components.OneUiCard
import com.abood.buds4pro.ui.components.OneUiDivider
import com.abood.buds4pro.ui.components.OneUiMasterSwitchCard
import com.abood.buds4pro.ui.components.OneUiNavRow
import com.abood.buds4pro.ui.components.OneUiSectionHeader
import com.abood.buds4pro.ui.components.OneUiSubScreenTopBar
import com.abood.buds4pro.ui.components.PinchGestureIllustration
import com.abood.buds4pro.ui.theme.LocalOneUiColors
import java.util.Locale

/**
 * Pixel-faithful replica of the official Media controls screen (master On pill,
 * animated pinch-stem illustration card, 4 official bullet lines) + seamless
 * Full Custom Touch Remapper for Single/Double/Triple pinch and Swipe!
 */
@Composable
fun MediaControlsScreen(
    budsState: BudsState,
    appSettings: AppSettingsState,
    rfcomm: BudsRfcommClient,
    prefs: BudsPreferencesRepository,
    onBack: () -> Unit
) {
    val c = LocalOneUiColors.current
    val context = LocalContext.current
    val isArabic = Locale.getDefault().language == "ar"
    var editingSlot by remember { mutableStateOf<GestureSlot?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.background)
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
    ) {
        OneUiSubScreenTopBar(
            title = stringResource(R.string.media_controls),
            onBack = onBack
        )

        OneUiMasterSwitchCard(
            checked = budsState.mediaControlsEnabled,
            onCheckedChange = { enabled ->
                rfcomm.sendAsync(BudsProtocolEncoder.setLockTouchpad(!enabled)) {
                    it.copy(mediaControlsEnabled = enabled)
                }
            },
            labelOn = stringResource(R.string.on),
            labelOff = stringResource(R.string.off)
        )

        Spacer(Modifier.height(14.dp))

        // Official dark rounded gesture illustration card
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp)
                .clip(RoundedCornerShape(26.dp))
                .background(c.cardSurface)
                .padding(top = 12.dp)
        ) {
            PinchGestureIllustration()
        }

        // Exact official 4 gesture hints (with second line accent-highlighted like One UI 7)
        Column(modifier = Modifier.padding(horizontal = 24.dp, vertical = 18.dp)) {
            val bullets = if (isArabic) {
                listOf(
                    "• اضغط مرة للتشغيل / الإيقاف المؤقت",
                    "• اضغط مرتين للمقطع التالي",
                    "• اضغط ثلاث مرات للمقطع السابق",
                    "• اسحب للأعلى والأسفل للتحكم بمستوى الصوت"
                )
            } else {
                listOf(
                    "• Pinch to play/pause",
                    "• Double pinch for next track",
                    "• Triple pinch for previous track",
                    "• Swipe up and down to control volume"
                )
            }
            bullets.forEachIndexed { i, line ->
                Text(
                    text = line,
                    color = if (i == 1) c.accentBlue else c.textPrimary,
                    fontSize = 15.sp,
                    lineHeight = 24.sp
                )
            }
        }

        // Seamless One UI 7 Power-User Section: Full Custom Touch Remapping
        OneUiSectionHeader(
            if (isArabic) "تخصيص كامل للمسات السماعة" else "Custom touch remapping"
        )

        if (!TouchRemapAccessibilityService.isServiceRunning) {
            OneUiCard {
                OneUiNavRow(
                    title = if (isArabic) "تفعيل خدمة تخصيص اللمسات" else "Enable Touch Remap service",
                    subtitle = if (isArabic) "مطلوب فقط عند تغيير الضغط المفرد أو المزدوج أو الثلاثي عن الافتراضي" else "Required only when overriding Single, Double, or Triple pinch from Default",
                    subtitleHighlight = true,
                    onClick = {
                        runCatching {
                            context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                        }
                    }
                )
            }
            Spacer(Modifier.height(10.dp))
        }

        val slots = listOf(
            GestureSlot.SINGLE_PINCH,
            GestureSlot.DOUBLE_PINCH,
            GestureSlot.TRIPLE_PINCH,
            GestureSlot.SWIPE_UP,
            GestureSlot.SWIPE_DOWN
        )
        OneUiCard {
            slots.forEachIndexed { idx, slot ->
                val action = appSettings.touchMappings[slot] ?: BudsAction.Default
                OneUiNavRow(
                    title = if (isArabic) slot.labelAr else slot.labelEn,
                    subtitle = if (isArabic) action.labelAr else action.labelEn,
                    subtitleHighlight = action !is BudsAction.Default,
                    onClick = { editingSlot = slot }
                )
                if (idx < slots.lastIndex) OneUiDivider()
            }
        }

        Spacer(Modifier.height(28.dp))
    }

    editingSlot?.let { slot ->
        ActionPickerDialog(
            title = if (isArabic) slot.labelAr else slot.labelEn,
            selected = appSettings.touchMappings[slot] ?: BudsAction.Default,
            isArabic = isArabic,
            onPick = { chosen ->
                prefs.setTouchAction(slot, chosen)
                editingSlot = null
            },
            onDismiss = { editingSlot = null }
        )
    }
}

@Composable
fun ActionPickerDialog(
    title: String,
    selected: BudsAction,
    isArabic: Boolean,
    onPick: (BudsAction) -> Unit,
    onDismiss: () -> Unit
) {
    val c = LocalOneUiColors.current
    val presets = remember { BudsAction.standardPresets() }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.cardSurface,
        title = { Text(title, color = c.textPrimary) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                presets.forEach { action ->
                    val isSel = action.key == selected.key
                    Text(
                        text = (if (isSel) "✓  " else "") + if (isArabic) action.labelAr else action.labelEn,
                        color = if (isSel) c.accentBlue else c.textPrimary,
                        fontSize = 15.sp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onPick(action) }
                            .padding(vertical = 10.dp, horizontal = 4.dp)
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(if (isArabic) "إغلاق" else "Close", color = c.accentBlue)
            }
        }
    )
}
