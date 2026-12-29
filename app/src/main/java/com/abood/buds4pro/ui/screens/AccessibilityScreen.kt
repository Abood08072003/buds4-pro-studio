package com.abood.buds4pro.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.abood.buds4pro.R
import com.abood.buds4pro.protocol.BudsProtocolEncoder
import com.abood.buds4pro.protocol.BudsRfcommClient
import com.abood.buds4pro.protocol.BudsState
import com.abood.buds4pro.ui.components.OneUiCard
import com.abood.buds4pro.ui.components.OneUiDivider
import com.abood.buds4pro.ui.components.OneUiSliderRow
import com.abood.buds4pro.ui.components.OneUiSubScreenTopBar
import com.abood.buds4pro.ui.components.OneUiSwitchRow
import com.abood.buds4pro.ui.theme.LocalOneUiColors
import java.util.Locale

@Composable
fun AccessibilityScreen(
    budsState: BudsState,
    rfcomm: BudsRfcommClient,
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
            title = stringResource(R.string.accessibility),
            onBack = onBack
        )

        OneUiCard {
            OneUiSwitchRow(
                title = if (isArabic) "تحسينات السمع للصوت المحيطي" else "Hearing enhancements for ambient sound",
                subtitle = if (isArabic) "تضخيم الأصوات المحيطة وتحسين وضوح الكلام" else "Amplify nearby ambient sound and improve speech clarity",
                checked = budsState.hearingEnhancementsEnabled,
                onCheckedChange = { enabled ->
                    rfcomm.sendAsync(BudsProtocolEncoder.setHearingEnhancements(enabled, budsState.soundBalance)) {
                        it.copy(hearingEnhancementsEnabled = enabled)
                    }
                }
            )
            OneUiDivider()
            OneUiSliderRow(
                title = if (isArabic) "توازن الصوت (يمين / يسار)" else "Left / right sound balance",
                value = budsState.soundBalance + 16,
                range = 0..32,
                lowLabel = if (isArabic) "يسار" else "Left",
                highLabel = if (isArabic) "يمين" else "Right",
                onValueChange = { raw ->
                    val bal = raw - 16
                    rfcomm.sendAsync(BudsProtocolEncoder.setHearingEnhancements(budsState.hearingEnhancementsEnabled, bal)) {
                        it.copy(soundBalance = bal)
                    }
                }
            )
            OneUiDivider()
            OneUiSwitchRow(
                title = if (isArabic) "تذكير تمديد الرقبة (Neck stretch reminders)" else "Neck stretch reminders",
                subtitle = if (isArabic) "ينبهك إذا بقيت منحنياً برأسك لفترة طويلة" else "Reminds you to stretch when your head stays bent down",
                checked = budsState.neckStretchEnabled,
                onCheckedChange = { enabled ->
                    rfcomm.sendAsync(BudsProtocolEncoder.setNeckStretch(enabled)) {
                        it.copy(neckStretchEnabled = enabled)
                    }
                }
            )
        }
        Spacer(Modifier.height(24.dp))
    }
}
