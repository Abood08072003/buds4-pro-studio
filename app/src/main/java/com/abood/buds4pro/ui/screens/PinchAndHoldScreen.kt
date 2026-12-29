package com.abood.buds4pro.ui.screens

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.abood.buds4pro.data.AppSettingsState
import com.abood.buds4pro.data.BudsAction
import com.abood.buds4pro.data.BudsPreferencesRepository
import com.abood.buds4pro.data.GestureSlot
import com.abood.buds4pro.protocol.BudsProtocolEncoder
import com.abood.buds4pro.protocol.BudsRfcommClient
import com.abood.buds4pro.protocol.BudsState
import com.abood.buds4pro.protocol.PinchHoldPreset
import com.abood.buds4pro.ui.components.OneUiCard
import com.abood.buds4pro.ui.components.OneUiDivider
import com.abood.buds4pro.ui.components.OneUiNavRow
import com.abood.buds4pro.ui.components.OneUiSectionHeader
import com.abood.buds4pro.ui.components.OneUiSubScreenTopBar
import com.abood.buds4pro.ui.theme.LocalOneUiColors
import java.util.Locale

@Composable
fun PinchAndHoldScreen(
    isLeft: Boolean,
    budsState: BudsState,
    appSettings: AppSettingsState,
    rfcomm: BudsRfcommClient,
    prefs: BudsPreferencesRepository,
    onBack: () -> Unit
) {
    val c = LocalOneUiColors.current
    val context = LocalContext.current
    val isArabic = Locale.getDefault().language == "ar"
    val slot = if (isLeft) GestureSlot.PINCH_HOLD_LEFT else GestureSlot.PINCH_HOLD_RIGHT
    val currentPreset = if (isLeft) budsState.pinchHoldLeft else budsState.pinchHoldRight
    val currentCustom = appSettings.touchMappings[slot] ?: BudsAction.CycleNoiseControl

    var showCustomActionPicker by remember { mutableStateOf(false) }
    var showAppPicker by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.background)
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
    ) {
        OneUiSubScreenTopBar(
            title = if (isLeft) {
                if (isArabic) "الضغط المطوّل — اليسار" else "Pinch and hold • Left"
            } else {
                if (isArabic) "الضغط المطوّل — اليمين" else "Pinch and hold • Right"
            },
            onBack = onBack
        )

        OneUiCard {
            PinchHoldPreset.entries.forEachIndexed { idx, preset ->
                val selected = preset == currentPreset
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            val newLeft = if (isLeft) preset else budsState.pinchHoldLeft
                            val newRight = if (!isLeft) preset else budsState.pinchHoldRight
                            rfcomm.sendAsync(BudsProtocolEncoder.setTouchpadOption(newLeft, newRight)) {
                                it.copy(pinchHoldLeft = newLeft, pinchHoldRight = newRight)
                            }
                        }
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(
                        selected = selected,
                        onClick = null,
                        colors = RadioButtonDefaults.colors(
                            selectedColor = c.accentBlue,
                            unselectedColor = c.textSecondary
                        )
                    )
                    Column(modifier = Modifier.padding(start = 10.dp)) {
                        Text(
                            text = if (isArabic) preset.labelAr else preset.labelEn,
                            color = c.textPrimary,
                            fontSize = 17.sp
                        )
                        if (preset == PinchHoldPreset.CUSTOM_ACTION) {
                            Text(
                                text = if (isArabic) "يعمل مباشرة عبر حزمة RFCOMM 0x93 بدون خطف المساعد" else "Direct firmware RFCOMM 0x93 event (zero assistant conflict)",
                                color = c.textSecondary,
                                fontSize = 12.5.sp
                            )
                        }
                    }
                }
                if (idx < PinchHoldPreset.entries.lastIndex) OneUiDivider()
            }
        }

        if (currentPreset == PinchHoldPreset.CUSTOM_ACTION) {
            OneUiSectionHeader(if (isArabic) "الإجراء المخصص عبر 0x93" else "Custom 0x93 Action")
            OneUiCard {
                OneUiNavRow(
                    title = if (isArabic) "اختر إجراءً للسماعة أو الهاتف" else "Choose earbud or phone action",
                    subtitle = if (isArabic) currentCustom.labelAr else currentCustom.labelEn,
                    subtitleHighlight = true,
                    onClick = { showCustomActionPicker = true }
                )
                OneUiDivider()
                OneUiNavRow(
                    title = if (isArabic) "تشغيل تطبيق مثبت على الهاتف" else "Launch an installed app",
                    subtitle = (currentCustom as? BudsAction.LaunchApp)?.appLabel
                        ?: if (isArabic) "اختر أي تطبيق" else "Select any app",
                    onClick = { showAppPicker = true }
                )
            }
        }
        Spacer(Modifier.height(24.dp))
    }

    if (showCustomActionPicker) {
        ActionPickerDialog(
            title = if (isArabic) "اختر إجراء الضغط المطوّل" else "Pinch & Hold Action",
            selected = currentCustom,
            isArabic = isArabic,
            onPick = { chosen ->
                prefs.setTouchAction(slot, chosen)
                showCustomActionPicker = false
            },
            onDismiss = { showCustomActionPicker = false }
        )
    }

    if (showAppPicker) {
        val apps = remember {
            val pm = context.packageManager
            val mainIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            pm.queryIntentActivities(mainIntent, 0)
                .map { ri ->
                    ri.activityInfo.packageName to ri.loadLabel(pm).toString()
                }
                .distinctBy { it.first }
                .sortedBy { it.second.lowercase() }
        }
        AlertDialog(
            onDismissRequest = { showAppPicker = false },
            containerColor = c.cardSurface,
            title = { Text(if (isArabic) "اختر تطبيقاً" else "Select App", color = c.textPrimary) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    apps.take(80).forEach { (pkg, label) ->
                        Text(
                            text = label,
                            color = c.textPrimary,
                            fontSize = 15.sp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    prefs.setTouchAction(slot, BudsAction.LaunchApp(pkg, label))
                                    showAppPicker = false
                                }
                                .padding(vertical = 10.dp)
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAppPicker = false }) {
                    Text(if (isArabic) "إلغاء" else "Cancel", color = c.accentBlue)
                }
            }
        )
    }
}
