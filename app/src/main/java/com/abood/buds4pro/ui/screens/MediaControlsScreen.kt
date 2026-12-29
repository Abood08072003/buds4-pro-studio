package com.abood.buds4pro.ui.screens

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.abood.buds4pro.BudsApplication
import com.abood.buds4pro.data.BudsAction
import com.abood.buds4pro.data.GestureSlot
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

@Composable
fun MediaControlsScreen(onBack: () -> Unit) {
    val c = LocalOneUiColors.current
    val context = LocalContext.current
    val app = BudsApplication.instance
    val settings by app.preferences.settings.collectAsState()
    val isArabic = Locale.getDefault().language == "ar"
    val a11yRunning = TouchRemapAccessibilityService.isServiceRunning
    var editingSlot by remember { mutableStateOf<GestureSlot?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.background)
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
    ) {
        OneUiSubScreenTopBar(
            title = if (isArabic) "تخصيص اللمسات الكامل" else "Custom touch controls",
            onBack = onBack
        )

        OneUiMasterSwitchCard(
            checked = settings.touchRemapEnabled,
            onCheckedChange = { app.preferences.setTouchRemapEnabled(it) },
            labelOn = if (isArabic) "مفعّل" else "On",
            labelOff = if (isArabic) "متوقف" else "Off"
        )

        Spacer(Modifier.height(12.dp))

        OneUiCard {
            PinchGestureIllustration(modifier = Modifier.padding(16.dp).fillMaxWidth().height(175.dp))
        }

        if (!a11yRunning) {
            Spacer(Modifier.height(12.dp))
            OneUiCard {
                OneUiNavRow(
                    title = if (isArabic) "تفعيل خدمة إمكانية الوصول" else "Enable Accessibility service",
                    subtitle = if (isArabic) {
                        "اضغط لتفعيل Buds4 Pro+ حتى تعمل اللمسات المخصصة بجانب التطبيق الرسمي"
                    } else {
                        "Tap to enable Buds4 Pro+ so custom pinches work alongside Samsung's official app"
                    },
                    subtitleHighlight = true,
                    onClick = { context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
                )
            }
        }

        OneUiSectionHeader(if (isArabic) "تخصيص كل إيماءة" else "Customize each gesture")

        OneUiCard {
            GestureSlot.entries.forEachIndexed { idx, slot ->
                val current = settings.touchMappings[slot] ?: BudsAction.Default
                OneUiNavRow(
                    title = if (isArabic) slot.labelAr else slot.labelEn,
                    subtitle = if (isArabic) current.labelAr else current.labelEn,
                    subtitleHighlight = current !is BudsAction.Default,
                    enabled = settings.touchRemapEnabled,
                    onClick = { editingSlot = slot }
                )
                if (idx < GestureSlot.entries.lastIndex) OneUiDivider()
            }
        }
        Spacer(Modifier.height(24.dp))
    }

    editingSlot?.let { slot ->
        val presets = remember { BudsAction.standardPresets() }
        AlertDialog(
            onDismissRequest = { editingSlot = null },
            title = { Text(if (isArabic) slot.labelAr else slot.labelEn) },
            text = {
                LazyColumn(modifier = Modifier.height(340.dp)) {
                    items(presets) { action ->
                        Text(
                            text = if (isArabic) action.labelAr else action.labelEn,
                            color = c.textPrimary,
                            fontSize = 15.sp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    app.preferences.setTouchAction(slot, action)
                                    editingSlot = null
                                }
                                .padding(vertical = 11.dp, horizontal = 4.dp)
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { editingSlot = null }) {
                    Text(if (isArabic) "إلغاء" else "Cancel")
                }
            }
        )
    }
}
