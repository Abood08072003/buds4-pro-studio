package com.abood.buds4pro.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.abood.buds4pro.R
import com.abood.buds4pro.protocol.BudsProtocolEncoder
import com.abood.buds4pro.protocol.BudsRfcommClient
import com.abood.buds4pro.protocol.BudsState
import com.abood.buds4pro.protocol.EqualizerPreset
import com.abood.buds4pro.service.DeviceCapabilities
import com.abood.buds4pro.ui.components.OneUiCard
import com.abood.buds4pro.ui.components.OneUiDivider
import com.abood.buds4pro.ui.components.OneUiSectionHeader
import com.abood.buds4pro.ui.components.OneUiSubScreenTopBar
import com.abood.buds4pro.ui.components.OneUiSwitchRow
import com.abood.buds4pro.ui.theme.LocalOneUiColors
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SoundQualityScreen(
    budsState: BudsState,
    capabilities: DeviceCapabilities,
    rfcomm: BudsRfcommClient,
    onBack: () -> Unit
) {
    val c = LocalOneUiColors.current
    val isArabic = Locale.getDefault().language == "ar"
    val bandLabels = listOf("63", "125", "250", "500", "1K", "2K", "4K", "8K", "16K")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.background)
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
    ) {
        OneUiSubScreenTopBar(
            title = stringResource(R.string.sound_quality_and_effects),
            onBack = onBack
        )

        // Live Audio Codec Card
        OneUiCard {
            Column(modifier = Modifier.padding(horizontal = 22.dp, vertical = 16.dp)) {
                Text(
                    text = if (isArabic) "الترميز الصوتي النشط" else "Active Bluetooth Audio Codec",
                    color = c.textSecondary,
                    fontSize = 13.sp
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = capabilities.activeCodecLabel,
                    color = c.accentBlue,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        // Equalizer Presets + 9-Band Custom EQ
        OneUiSectionHeader(if (isArabic) "معادل الصوت (Equalizer)" else "Equalizer")
        OneUiCard {
            FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                EqualizerPreset.entries.forEach { preset ->
                    val active = preset == budsState.eqPreset
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .background(if (active) c.accentBlue else c.cardElevated)
                            .clickable {
                                rfcomm.sendAsync(BudsProtocolEncoder.setEqualizerPreset(preset)) {
                                    it.copy(eqPreset = preset)
                                }
                            }
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = if (isArabic) preset.labelAr else preset.labelEn,
                            color = if (active) Color.White else c.textPrimary,
                            fontSize = 13.5.sp,
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal
                        )
                    }
                }
            }

            AnimatedVisibility(visible = budsState.eqPreset == EqualizerPreset.CUSTOM) {
                Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)) {
                    OneUiDivider()
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = if (isArabic) "معادل مخصص (9 نطاقات)" else "9-Band Custom Equalizer",
                        color = c.textPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Spacer(Modifier.height(6.dp))
                    bandLabels.forEachIndexed { idx, hz ->
                        val v = budsState.customEqBands.getOrElse(idx) { 0 }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${hz}Hz",
                                color = c.textSecondary,
                                fontSize = 12.sp,
                                modifier = Modifier.padding(end = 8.dp)
                            )
                            Slider(
                                value = v.toFloat(),
                                onValueChange = { nv ->
                                    val updated = budsState.customEqBands.toMutableList()
                                    while (updated.size < 9) updated.add(0)
                                    updated[idx] = nv.toInt()
                                    rfcomm.sendAsync(BudsProtocolEncoder.setCustomEqualizer(updated)) {
                                        it.copy(customEqBands = updated)
                                    }
                                },
                                valueRange = -10f..10f,
                                modifier = Modifier.weight(1f),
                                colors = SliderDefaults.colors(
                                    thumbColor = c.accentBlue,
                                    activeTrackColor = c.accentBlue,
                                    inactiveTrackColor = c.divider
                                )
                            )
                            Text(
                                text = "${if (v > 0) "+" else ""}${v}dB",
                                color = c.accentBlue,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }
        }

        // Sound Effects
        OneUiSectionHeader(if (isArabic) "تحسينات الصوت" else "Sound effects")
        OneUiCard {
            OneUiSwitchRow(
                title = if (isArabic) "ضبط الصوت حسب الملاءمة (Adaptive EQ)" else "Adjust sound to fit",
                subtitle = if (isArabic) "يحسّن الصوت ديناميكياً حسب شكل أذنك" else "Dynamically optimizes sound based on earbud fit",
                checked = budsState.adjustSoundToFit,
                onCheckedChange = { enabled ->
                    rfcomm.sendAsync(BudsProtocolEncoder.setAdjustSoundToFit(enabled)) {
                        it.copy(adjustSoundToFit = enabled)
                    }
                }
            )
            OneUiDivider()
            OneUiSwitchRow(
                title = if (isArabic) "تعزيز الحوار (Boost dialogue)" else "Boost dialogue",
                subtitle = if (isArabic) "يوضح أصوات الكلام في الأفلام والفيديوهات" else "Makes voices clearer in videos and podcasts",
                checked = budsState.boostDialogue,
                onCheckedChange = { enabled ->
                    rfcomm.sendAsync(BudsProtocolEncoder.setBoostLoudness(enabled, budsState.loudnessNormalization)) {
                        it.copy(boostDialogue = enabled)
                    }
                }
            )
            OneUiDivider()
            OneUiSwitchRow(
                title = if (isArabic) "موازنة ارتفاع الصوت (Loudness normalization)" else "Loudness normalization",
                subtitle = if (isArabic) "يوحّد مستوى الصوت بين المقاطع المختلفة" else "Keeps volume consistent across tracks",
                checked = budsState.loudnessNormalization,
                onCheckedChange = { enabled ->
                    rfcomm.sendAsync(BudsProtocolEncoder.setBoostLoudness(budsState.boostDialogue, enabled)) {
                        it.copy(loudnessNormalization = enabled)
                    }
                }
            )
            OneUiDivider()
            OneUiSwitchRow(
                title = if (isArabic) "صوت 360 (360 Audio)" else "360 Audio",
                subtitle = if (isArabic) "صوت محيطي غامر مع تتبع حركة الرأس" else "Immersive spatial audio with head tracking",
                checked = budsState.audio360Enabled,
                onCheckedChange = { enabled ->
                    rfcomm.updateState { it.copy(audio360Enabled = enabled) }
                }
            )
        }

        // Dynamic Hardware-Aware Options (Auto-unlocked on S23+/BT 5.3+, cleanly explained on S21 Ultra!)
        OneUiSectionHeader(if (isArabic) "خيارات الجودة المتقدمة (حسب عتاد الهاتف)" else "Advanced quality options (Hardware-aware)")
        OneUiCard {
            OneUiSwitchRow(
                title = if (isArabic) "صوت فائق الجودة UHQ (24-bit / 96 kHz)" else "Ultra high quality audio (24-bit / 96 kHz)",
                subtitle = capabilities.uhqReason,
                checked = capabilities.supportsUhq96k,
                enabled = capabilities.supportsUhq96k,
                badge = if (capabilities.supportsUhq96k) "ACTIVE" else "S23+",
                onCheckedChange = {}
            )
            OneUiDivider()
            OneUiSwitchRow(
                title = if (isArabic) "بث Auracast و LE Audio" else "Auracast & LE Audio",
                subtitle = capabilities.leAudioReason,
                checked = capabilities.supportsLeAudioAuracast,
                enabled = capabilities.supportsLeAudioAuracast,
                badge = if (capabilities.supportsLeAudioAuracast) "BT 5.3+" else "BT 5.2",
                onCheckedChange = {}
            )
        }
        Spacer(Modifier.height(28.dp))
    }
}
