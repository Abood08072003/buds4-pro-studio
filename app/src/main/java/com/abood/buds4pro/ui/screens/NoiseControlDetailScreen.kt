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
import com.abood.buds4pro.ui.components.OneUiSectionHeader
import com.abood.buds4pro.ui.components.OneUiSliderRow
import com.abood.buds4pro.ui.components.OneUiSubScreenTopBar
import com.abood.buds4pro.ui.components.OneUiSwitchRow
import com.abood.buds4pro.ui.theme.LocalOneUiColors
import java.util.Locale

@Composable
fun NoiseControlDetailScreen(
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
            title = stringResource(R.string.auto_switch_ambient),
            onBack = onBack
        )

        OneUiCard {
            OneUiSwitchRow(
                title = if (isArabic) "اكتشاف الصوت (Voice detect)" else "Voice detect",
                subtitle = if (isArabic) "يخفض صوت الوسائط ويفتح الصوت المحيطي تلقائياً عندما تتحدث" else "Switch to ambient sound and lower media volume when you speak",
                checked = budsState.voiceDetectEnabled,
                onCheckedChange = { enabled ->
                    rfcomm.sendAsync(BudsProtocolEncoder.setVoiceDetect(enabled)) {
                        it.copy(voiceDetectEnabled = enabled)
                    }
                }
            )
            OneUiDivider()
            OneUiSwitchRow(
                title = if (isArabic) "اكتشاف صفارات الإنذار (Siren detect)" else "Siren detect",
                subtitle = if (isArabic) "ينقلك تلقائياً للصوت المحيطي عند سماع سيارات الإسعاف أو الإنذار" else "Automatically switch to ambient sound when emergency sirens are detected",
                checked = budsState.sirenDetectEnabled,
                onCheckedChange = { enabled ->
                    rfcomm.sendAsync(BudsProtocolEncoder.setSirenDetect(enabled)) {
                        it.copy(sirenDetectEnabled = enabled)
                    }
                }
            )
            OneUiDivider()
            OneUiSwitchRow(
                title = if (isArabic) "التحكم بالضوضاء بسماعة واحدة" else "Noise controls with one earbud",
                subtitle = if (isArabic) "تفعيل ANC أو الصوت المحيطي عند ارتداء سماعة واحدة فقط" else "Use ANC or Ambient sound while wearing a single earbud",
                checked = budsState.ancWithOneEarbud,
                onCheckedChange = { enabled ->
                    rfcomm.sendAsync(BudsProtocolEncoder.setAncWithOneEarbud(enabled)) {
                        it.copy(ancWithOneEarbud = enabled)
                    }
                }
            )
        }

        OneUiSectionHeader(if (isArabic) "ضبط الحساسية والمستويات" else "Fine-tuning levels")
        OneUiCard {
            OneUiSliderRow(
                title = if (isArabic) "قوة إلغاء الضوضاء (ANC)" else "Active noise canceling level",
                value = budsState.ancLevel,
                range = 0..4,
                onValueChange = { lvl ->
                    rfcomm.sendAsync(BudsProtocolEncoder.setAncLevel(lvl)) { it.copy(ancLevel = lvl) }
                }
            )
            OneUiDivider()
            OneUiSliderRow(
                title = if (isArabic) "مستوى الصوت المحيطي" else "Ambient sound volume",
                value = budsState.ambientLevel,
                range = 0..4,
                onValueChange = { lvl ->
                    rfcomm.sendAsync(BudsProtocolEncoder.setAmbientLevel(lvl)) { it.copy(ambientLevel = lvl) }
                }
            )
            OneUiDivider()
            OneUiSliderRow(
                title = if (isArabic) "استجابة الوضع التكيفي" else "Adaptive response sensitivity",
                value = budsState.adaptiveResponseLevel,
                range = 0..4,
                onValueChange = { lvl ->
                    rfcomm.sendAsync(BudsProtocolEncoder.setAdaptiveResponseLevel(lvl)) {
                        it.copy(adaptiveResponseLevel = lvl)
                    }
                }
            )
        }
        Spacer(Modifier.height(24.dp))
    }
}
