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
import com.abood.buds4pro.service.DeviceCapabilities
import com.abood.buds4pro.ui.components.OneUiCard
import com.abood.buds4pro.ui.components.OneUiDivider
import com.abood.buds4pro.ui.components.OneUiSubScreenTopBar
import com.abood.buds4pro.ui.components.OneUiSwitchRow
import com.abood.buds4pro.ui.theme.LocalOneUiColors
import java.util.Locale

@Composable
fun CallControlsScreen(
    budsState: BudsState,
    capabilities: DeviceCapabilities,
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
            title = stringResource(R.string.call_controls),
            onBack = onBack
        )

        OneUiCard {
            OneUiSwitchRow(
                title = if (isArabic) "استخدام الصوت المحيطي أثناء المكالمات" else "Use Ambient sound during calls",
                subtitle = if (isArabic) "يتيح لك سماع صوتك بوضوح أثناء المكالمة (Sidetone)" else "Hear your own voice naturally while on a call",
                checked = budsState.sidetoneEnabled,
                onCheckedChange = { enabled ->
                    rfcomm.sendAsync(BudsProtocolEncoder.setSidetone(enabled)) {
                        it.copy(sidetoneEnabled = enabled)
                    }
                }
            )
            OneUiDivider()
            OneUiSwitchRow(
                title = if (isArabic) "توجيه المكالمات حسب استشعار الأذن" else "In-ear detection for calls",
                subtitle = if (isArabic) "تشغيل صوت المكالمة في السماعة عند ارتدائها وفي الهاتف عند خلعها" else "Play call audio through earbuds when worn and phone when removed",
                checked = budsState.inEarCallRouting,
                onCheckedChange = { enabled ->
                    rfcomm.sendAsync(BudsProtocolEncoder.setInEarCallRouting(enabled)) {
                        it.copy(inEarCallRouting = enabled)
                    }
                }
            )
            OneUiDivider()
            OneUiSwitchRow(
                title = if (isArabic) "مكالمات فائقة الوضوح (Super Clear Call)" else "Super Clear Call (16 kHz SWB)",
                subtitle = if (capabilities.supportsSuperWideband) {
                    if (isArabic) "مدعوم على هذا الجهاز" else "Supported on this device"
                } else {
                    if (isArabic) "يستخدم عزل السماعة القياسي (النطاق 16kHz يتطلب BT 5.3+)" else "Uses standard mic isolation (16kHz SWB requires BT 5.3+)"
                },
                checked = budsState.superClearCallEnabled,
                enabled = capabilities.supportsSuperWideband,
                onCheckedChange = { enabled ->
                    rfcomm.sendAsync(BudsProtocolEncoder.setExtraClearCall(enabled)) {
                        it.copy(superClearCallEnabled = enabled)
                    }
                }
            )
        }
        Spacer(Modifier.height(24.dp))
    }
}
