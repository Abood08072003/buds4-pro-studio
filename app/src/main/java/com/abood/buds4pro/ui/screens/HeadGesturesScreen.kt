package com.abood.buds4pro.ui.screens

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.background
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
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
import com.abood.buds4pro.service.BudsNotificationListenerService
import com.abood.buds4pro.ui.components.HeadGestureIllustration
import com.abood.buds4pro.ui.components.OneUiCard
import com.abood.buds4pro.ui.components.OneUiDivider
import com.abood.buds4pro.ui.components.OneUiMasterSwitchCard
import com.abood.buds4pro.ui.components.OneUiNavRow
import com.abood.buds4pro.ui.components.OneUiSectionHeader
import com.abood.buds4pro.ui.components.OneUiSubScreenTopBar
import com.abood.buds4pro.ui.components.OneUiSwitchRow
import com.abood.buds4pro.ui.theme.LocalOneUiColors
import java.util.Locale

/**
 * Unlocked Hardware Head Gestures (MSG_ID_HEAD_GESTURE 0xE7) screen:
 * Works on Galaxy S21 Ultra / One UI 7.0 by sending 0xE7 directly over RFCOMM!
 */
@Composable
fun HeadGesturesScreen(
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
            title = stringResource(R.string.head_gestures),
            onBack = onBack
        )

        OneUiMasterSwitchCard(
            checked = budsState.headGestureEnabled,
            onCheckedChange = { active ->
                rfcomm.sendAsync(BudsProtocolEncoder.setHeadGesture(active = active, mode = 0, registered = true)) {
                    it.copy(headGestureEnabled = active)
                }
            },
            labelOn = stringResource(R.string.on),
            labelOff = stringResource(R.string.off)
        )

        Spacer(Modifier.height(14.dp))

        // Live Interactive Hardware Test Card
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp)
                .clip(RoundedCornerShape(26.dp))
                .background(c.cardSurface)
                .padding(18.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                HeadGestureIllustration(lastPositive = budsState.lastHeadGesturePositive)
                Spacer(Modifier.height(8.dp))
                val statusText = when (budsState.lastHeadGesturePositive) {
                    true -> if (isArabic) "تم رصد: إيماءة نعم (Nod Yes)" else "Detected: Nod Yes (0xE7 = 0)"
                    false -> if (isArabic) "تم رصد: هزّ الرأس لا (Shake No)" else "Detected: Shake No (0xE7 = 1)"
                    null -> if (isArabic) "أومئ برأسك للأعلى والأسفل للرد، أو هزّه يميناً ويساراً للرفض" else "Nod up and down for Yes, shake side to side for No"
                }
                Text(
                    text = statusText,
                    color = if (budsState.lastHeadGesturePositive != null) c.accentBlue else c.textSecondary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }

        OneUiSectionHeader(if (isArabic) "المكالمات والمنبّهات" else "Calls & Alarms")
        OneUiCard {
            OneUiSwitchRow(
                title = if (isArabic) "الرد على المكالمات الخلوية أو رفضها" else "Answer or decline phone calls",
                subtitle = if (isArabic) "إيماء للرد • هزّ للرفض" else "Nod to answer • Shake to decline",
                checked = appSettings.headGestureAnswerCalls,
                onCheckedChange = { checked ->
                    prefs.setHeadGestureOptions(checked, appSettings.headGestureVoipAndAlarms)
                }
            )
            OneUiDivider()
            OneUiSwitchRow(
                title = if (isArabic) "مكالمات واتساب وتيليجرام والمنبّهات" else "WhatsApp / Telegram calls & Clock alarms",
                subtitle = if (BudsNotificationListenerService.isConnected()) {
                    if (isArabic) "متصل بخدمة الإشعارات" else "Connected to Notification Listener"
                } else {
                    if (isArabic) "يتطلب صلاحية الوصول للإشعارات" else "Requires Notification Access"
                },
                checked = appSettings.headGestureVoipAndAlarms,
                onCheckedChange = { checked ->
                    prefs.setHeadGestureOptions(appSettings.headGestureAnswerCalls, checked)
                    if (checked && !BudsNotificationListenerService.isConnected()) {
                        runCatching { context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
                    }
                }
            )
        }

        OneUiSectionHeader(if (isArabic) "إجراءات مخصصة خارج المكالمات" else "Custom actions outside calls")
        OneUiCard {
            val nodAct = appSettings.touchMappings[GestureSlot.HEAD_NOD_YES] ?: BudsAction.Default
            val shakeAct = appSettings.touchMappings[GestureSlot.HEAD_SHAKE_NO] ?: BudsAction.Default
            OneUiNavRow(
                title = if (isArabic) GestureSlot.HEAD_NOD_YES.labelAr else GestureSlot.HEAD_NOD_YES.labelEn,
                subtitle = if (isArabic) nodAct.labelAr else nodAct.labelEn,
                subtitleHighlight = nodAct !is BudsAction.Default,
                onClick = { editingSlot = GestureSlot.HEAD_NOD_YES }
            )
            OneUiDivider()
            OneUiNavRow(
                title = if (isArabic) GestureSlot.HEAD_SHAKE_NO.labelAr else GestureSlot.HEAD_SHAKE_NO.labelEn,
                subtitle = if (isArabic) shakeAct.labelAr else shakeAct.labelEn,
                subtitleHighlight = shakeAct !is BudsAction.Default,
                onClick = { editingSlot = GestureSlot.HEAD_SHAKE_NO }
            )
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
