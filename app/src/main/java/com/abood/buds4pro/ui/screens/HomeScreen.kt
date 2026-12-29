package com.abood.buds4pro.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.abood.buds4pro.R
import com.abood.buds4pro.data.AppSettingsState
import com.abood.buds4pro.data.BudsAction
import com.abood.buds4pro.data.GestureSlot
import com.abood.buds4pro.protocol.BudsProtocolEncoder
import com.abood.buds4pro.protocol.BudsRfcommClient
import com.abood.buds4pro.protocol.BudsState
import com.abood.buds4pro.protocol.ConnectionState
import com.abood.buds4pro.protocol.NoiseControlMode
import com.abood.buds4pro.protocol.PinchHoldPreset
import com.abood.buds4pro.service.DeviceCapabilities
import com.abood.buds4pro.ui.components.Buds4ProHeroArtwork
import com.abood.buds4pro.ui.components.OneUiCard
import com.abood.buds4pro.ui.components.OneUiDivider
import com.abood.buds4pro.ui.components.OneUiNavRow
import com.abood.buds4pro.ui.components.OneUiNoiseControlBar
import com.abood.buds4pro.ui.components.OneUiSectionHeader
import com.abood.buds4pro.ui.components.OneUiSliderRow
import com.abood.buds4pro.ui.components.OneUiSplitSwitchRow
import com.abood.buds4pro.ui.theme.LocalOneUiColors
import java.util.Locale

@Composable
fun HomeScreen(
    budsState: BudsState,
    appSettings: AppSettingsState,
    capabilities: DeviceCapabilities,
    rfcomm: BudsRfcommClient,
    onReconnect: () -> Unit,
    onPauseOfficialApp: () -> Unit,
    onNavigate: (String) -> Unit
) {
    val c = LocalOneUiColors.current
    val isArabic = Locale.getDefault().language == "ar"
    var menuExpanded by remember { mutableStateOf(false) }

    val displayName = remember(budsState.deviceName, appSettings.lastDeviceName) {
        val raw = budsState.deviceName.ifBlank { appSettings.lastDeviceName }
        // Wrap naturally like official Samsung One UI header ("Abdulrahman\nSultan's Buds4 Pro")
        val idx = raw.indexOf(' ')
        if (idx in 4..18 && raw.length > 20) {
            raw.substring(0, idx) + "\n" + raw.substring(idx + 1)
        } else {
            raw
        }
    }

    val batteryL = if (budsState.batteryLeft >= 0) "${budsState.batteryLeft}%" else "—"
    val batteryR = if (budsState.batteryRight >= 0) "${budsState.batteryRight}%" else "—"
    val batteryCase = if (budsState.batteryCase >= 0) "${budsState.batteryCase}%" else "—"
    val budsBatLabel = if (budsState.batteryLeft >= 0 && budsState.batteryLeft == budsState.batteryRight) {
        "L • R $batteryL"
    } else {
        "L $batteryL • R $batteryR"
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colorStops = arrayOf(
                        0.0f to c.background,
                        0.22f to c.spotlightTop.copy(alpha = 0.55f),
                        0.45f to c.background,
                        1.0f to c.background
                    )
                )
            )
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Top Header matching official Buds4 Pro screen
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 24.dp, end = 10.dp, top = 16.dp),
            verticalAlignment = Alignment.Top
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = displayName,
                    color = c.textPrimary,
                    fontSize = 29.sp,
                    lineHeight = 35.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Headphones,
                        contentDescription = null,
                        tint = c.textSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = budsBatLabel,
                        color = c.textSecondary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = "  |  ",
                        color = c.divider,
                        fontSize = 14.sp
                    )
                    Icon(
                        imageVector = Icons.Rounded.BatteryChargingFull,
                        contentDescription = null,
                        tint = c.textSecondary,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = batteryCase,
                        color = c.textSecondary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            IconButton(onClick = { onNavigate("search") }) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = "Search",
                    tint = c.textPrimary
                )
            }
            Box {
                IconButton(onClick = { menuExpanded = true }) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = "More",
                        tint = c.textPrimary
                    )
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false }
                ) {
                    DropdownMenuItem(
                        text = { Text(if (isArabic) "إعادة الاتصال بالسماعة" else "Reconnect earbuds") },
                        onClick = {
                            menuExpanded = false
                            onReconnect()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(if (isArabic) "إعدادات التطبيق والتعايش" else "App settings & Shizuku") },
                        onClick = {
                            menuExpanded = false
                            onNavigate("app_settings")
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(if (isArabic) "فاحص البروتوكول RFCOMM" else "Protocol Inspector") },
                        onClick = {
                            menuExpanded = false
                            onNavigate("protocol_inspector")
                        }
                    )
                }
            }
        }

        // Hero Galaxy Buds4 Pro Artwork
        Buds4ProHeroArtwork(
            leftConnected = budsState.batteryLeft != 0,
            rightConnected = budsState.batteryRight != 0
        )

        // Subtle Connection / Conflict Banner (only visible when not connected)
        AnimatedVisibility(visible = budsState.connectionState != ConnectionState.CONNECTED) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(
                        if (budsState.connectionState == ConnectionState.CONFLICT_WITH_OFFICIAL_APP)
                            Color(0xFF332211) else c.cardElevated
                    )
                    .clickable {
                        if (budsState.connectionState == ConnectionState.CONFLICT_WITH_OFFICIAL_APP) {
                            onPauseOfficialApp()
                        } else {
                            onReconnect()
                        }
                    }
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Sync,
                        contentDescription = null,
                        tint = c.accentBlue,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        val title = when (budsState.connectionState) {
                            ConnectionState.CONNECTING ->
                                if (isArabic) "جارٍ الاتصال عبر RFCOMM…" else "Connecting via RFCOMM…"
                            ConnectionState.CONFLICT_WITH_OFFICIAL_APP ->
                                if (isArabic) "تطبيق سامسونج يشغل القناة — اضغط لتجميده مؤقتاً"
                                else "Official plugin holds RFCOMM — tap to pause via Shizuku"
                            else ->
                                if (isArabic) "غير متصل — اضغط للاتصال بـ Buds4 Pro"
                                else "Disconnected — tap to connect Buds4 Pro"
                        }
                        Text(title, color = c.textPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.Medium)
                        Text(
                            text = capabilities.activeCodecLabel,
                            color = c.textSecondary,
                            fontSize = 12.sp
                        )
                    }
                }
            }
        }

        // Card 1: Noise Controls (Exact One UI 7 4-button bar + Dynamic Sliders + Auto Switch)
        OneUiCard {
            OneUiNoiseControlBar(
                selectedMode = budsState.noiseControlMode,
                onSelectMode = { mode ->
                    rfcomm.sendAsync(BudsProtocolEncoder.setNoiseControl(mode)) {
                        it.copy(noiseControlMode = mode)
                    }
                }
            )

            AnimatedVisibility(visible = budsState.noiseControlMode == NoiseControlMode.ANC) {
                Column {
                    OneUiDivider()
                    OneUiSliderRow(
                        title = if (isArabic) "مستوى إلغاء الضوضاء النشط" else "Active noise canceling level",
                        value = budsState.ancLevel,
                        range = 0..4,
                        lowLabel = if (isArabic) "منخفض" else "Low",
                        highLabel = if (isArabic) "عالي" else "High",
                        onValueChange = { lvl ->
                            rfcomm.sendAsync(BudsProtocolEncoder.setAncLevel(lvl)) {
                                it.copy(ancLevel = lvl)
                            }
                        }
                    )
                }
            }

            AnimatedVisibility(visible = budsState.noiseControlMode == NoiseControlMode.AMBIENT) {
                Column {
                    OneUiDivider()
                    OneUiSliderRow(
                        title = if (isArabic) "مستوى الصوت المحيطي" else "Ambient sound volume",
                        value = budsState.ambientLevel,
                        range = 0..4,
                        lowLabel = if (isArabic) "منخفض" else "Low",
                        highLabel = if (isArabic) "عالي" else "High",
                        onValueChange = { lvl ->
                            rfcomm.sendAsync(BudsProtocolEncoder.setAmbientLevel(lvl)) {
                                it.copy(ambientLevel = lvl)
                            }
                        }
                    )
                }
            }

            OneUiDivider()

            val autoSwitchSub = buildList {
                if (budsState.voiceDetectEnabled) add(if (isArabic) "اكتشاف الصوت" else "Voice detect")
                if (budsState.sirenDetectEnabled) add(if (isArabic) "صفارات الإنذار" else "Siren detect")
            }.joinToString(" • ").ifBlank { stringResource(R.string.off) }

            OneUiNavRow(
                title = stringResource(R.string.auto_switch_ambient),
                subtitle = autoSwitchSub,
                subtitleHighlight = budsState.voiceDetectEnabled || budsState.sirenDetectEnabled,
                onClick = { onNavigate("noise_detail") }
            )
        }

        Spacer(Modifier.height(14.dp))

        // Card 2: Media controls (Exact official split-switch card)
        OneUiCard {
            val customPinchCount = listOf(
                GestureSlot.SINGLE_PINCH,
                GestureSlot.DOUBLE_PINCH,
                GestureSlot.TRIPLE_PINCH,
                GestureSlot.SWIPE_UP,
                GestureSlot.SWIPE_DOWN
            ).count { (appSettings.touchMappings[it] ?: BudsAction.Default) !is BudsAction.Default }

            val mediaSub = if (customPinchCount > 0) {
                if (isArabic) "ضغط • سحب • $customPinchCount مخصصة"
                else "Pinch • Swipe • $customPinchCount custom"
            } else {
                stringResource(R.string.media_controls_sub)
            }

            OneUiSplitSwitchRow(
                title = stringResource(R.string.media_controls),
                subtitle = mediaSub,
                subtitleHighlight = customPinchCount > 0,
                checked = budsState.mediaControlsEnabled,
                onRowClick = { onNavigate("media_controls") },
                onCheckedChange = { enabled ->
                    rfcomm.sendAsync(BudsProtocolEncoder.setLockTouchpad(!enabled)) {
                        it.copy(mediaControlsEnabled = enabled)
                    }
                }
            )
        }

        // Section: Pinch and hold controls (Exact official Left / Right card)
        OneUiSectionHeader(stringResource(R.string.pinch_and_hold_controls))
        OneUiCard {
            val leftCustom = appSettings.touchMappings[GestureSlot.PINCH_HOLD_LEFT]
            val leftLabel = if (budsState.pinchHoldLeft == PinchHoldPreset.CUSTOM_ACTION && leftCustom != null) {
                if (isArabic) leftCustom.labelAr else leftCustom.labelEn
            } else {
                if (isArabic) budsState.pinchHoldLeft.labelAr else budsState.pinchHoldLeft.labelEn
            }

            val rightCustom = appSettings.touchMappings[GestureSlot.PINCH_HOLD_RIGHT]
            val rightLabel = if (budsState.pinchHoldRight == PinchHoldPreset.CUSTOM_ACTION && rightCustom != null) {
                if (isArabic) rightCustom.labelAr else rightCustom.labelEn
            } else {
                if (isArabic) budsState.pinchHoldRight.labelAr else budsState.pinchHoldRight.labelEn
            }

            OneUiSplitSwitchRow(
                title = stringResource(R.string.left),
                subtitle = leftLabel,
                subtitleHighlight = true,
                checked = budsState.pinchHoldLeftEnabled,
                onRowClick = { onNavigate("pinch_hold_left") },
                onCheckedChange = { checked ->
                    rfcomm.updateState { it.copy(pinchHoldLeftEnabled = checked) }
                }
            )
            OneUiDivider()
            OneUiSplitSwitchRow(
                title = stringResource(R.string.right),
                subtitle = rightLabel,
                subtitleHighlight = true,
                checked = budsState.pinchHoldRightEnabled,
                onRowClick = { onNavigate("pinch_hold_right") },
                onCheckedChange = { checked ->
                    rfcomm.updateState { it.copy(pinchHoldRightEnabled = checked) }
                }
            )
        }

        // Section: Call controls, Head gestures (Unlocked!), Voice commands
        OneUiSectionHeader(stringResource(R.string.call_controls))
        OneUiCard {
            OneUiNavRow(
                title = stringResource(R.string.call_controls),
                subtitle = if (budsState.sidetoneEnabled) {
                    if (isArabic) "الصوت المحيطي أثناء المكالمات مفعّل" else "Ambient sound during calls on"
                } else {
                    if (isArabic) "الضغط للرد وإنهاء المكالمات" else "Pinch to answer or end calls"
                },
                onClick = { onNavigate("call_controls") }
            )
            OneUiDivider()
            OneUiSplitSwitchRow(
                title = stringResource(R.string.head_gestures),
                subtitle = if (budsState.headGestureEnabled) {
                    if (isArabic) "إيماء للرد • هزّ للرفض (مفتوح عبر 0xE7)" else "Nod yes • Shake no (Unlocked 0xE7)"
                } else {
                    if (isArabic) "متوقف • متاح عبر البروتوكول المباشر" else "Off • Unlocked via direct firmware 0xE7"
                },
                subtitleHighlight = budsState.headGestureEnabled,
                checked = budsState.headGestureEnabled,
                onRowClick = { onNavigate("head_gestures") },
                onCheckedChange = { active ->
                    rfcomm.sendAsync(BudsProtocolEncoder.setHeadGesture(active = active, mode = 0, registered = true)) {
                        it.copy(headGestureEnabled = active)
                    }
                }
            )
            OneUiDivider()
            val customVoiceCount = appSettings.customVoiceCommands.count { it.enabled }
            val voiceSub = when {
                appSettings.smartInEarVoiceEnabled && budsState.builtInVoiceCommandsEnabled ->
                    if (isArabic) "مفعّل • $customVoiceCount أوامر مخصصة بدون خفض الصوت"
                    else "On • $customVoiceCount custom commands (zero ducking)"
                budsState.builtInVoiceCommandsEnabled ->
                    if (isArabic) "مفعّل (${budsState.voiceCommandLanguage})" else "On (${budsState.voiceCommandLanguage})"
                else -> stringResource(R.string.off)
            }
            OneUiSplitSwitchRow(
                title = stringResource(R.string.voice_commands),
                subtitle = voiceSub,
                subtitleHighlight = budsState.builtInVoiceCommandsEnabled || appSettings.smartInEarVoiceEnabled,
                checked = budsState.builtInVoiceCommandsEnabled,
                onRowClick = { onNavigate("voice_commands") },
                onCheckedChange = { enabled ->
                    rfcomm.sendAsync(BudsProtocolEncoder.setHotCommand(enabled)) {
                        it.copy(builtInVoiceCommandsEnabled = enabled)
                    }
                }
            )
        }

        Spacer(Modifier.height(14.dp))

        // Section: Sound quality, Accessibility, Advanced features (incl. Auto Wear Audio Routing!)
        OneUiCard {
            OneUiNavRow(
                title = stringResource(R.string.sound_quality_and_effects),
                subtitle = "${if (isArabic) budsState.eqPreset.labelAr else budsState.eqPreset.labelEn} • ${capabilities.activeCodecLabel}",
                onClick = { onNavigate("sound_quality") }
            )
            OneUiDivider()
            OneUiNavRow(
                title = stringResource(R.string.accessibility),
                subtitle = if (isArabic) "تحسينات السمع • التوازن • تذكير الرقبة" else "Hearing enhancements • Balance • Neck stretch",
                onClick = { onNavigate("accessibility") }
            )
            OneUiDivider()
            val advSub = buildList {
                if (appSettings.autoRouteAudioByWear) add(if (isArabic) "توجيه الصوت التلقائي" else "Auto wear audio routing")
                if (budsState.gamingModeEnabled) add(if (isArabic) "وضع الألعاب" else "Gaming mode")
                if (budsState.pauseMediaWhenRemoved) add(if (isArabic) "إيقاف عند الخلع" else "In-ear detection")
            }.joinToString(" • ").ifBlank {
                if (isArabic) "توجيه الصوت التلقائي • وضع الألعاب • اختبار الملاءمة"
                else "Auto wear audio • Gaming mode • Fit test"
            }
            OneUiNavRow(
                title = stringResource(R.string.advanced_features),
                subtitle = advSub,
                subtitleHighlight = appSettings.autoRouteAudioByWear || budsState.gamingModeEnabled,
                onClick = { onNavigate("advanced_features") }
            )
        }

        Spacer(Modifier.height(14.dp))

        // Section: Find My Earbuds, About, App Settings
        OneUiCard {
            OneUiNavRow(
                title = stringResource(R.string.find_my_earbuds),
                subtitle = if (budsState.findMyBudsActive) {
                    if (isArabic) "جارٍ الرنين…" else "Ringing…"
                } else null,
                subtitleHighlight = budsState.findMyBudsActive,
                onClick = { onNavigate("find_my_earbuds") }
            )
            OneUiDivider()
            OneUiNavRow(
                title = stringResource(R.string.about_earbuds),
                subtitle = if (budsState.firmwareVersion != "—") budsState.firmwareVersion else "SM-R640 • Buds4 Pro",
                onClick = { onNavigate("about_earbuds") }
            )
            OneUiDivider()
            OneUiNavRow(
                title = stringResource(R.string.app_settings),
                subtitle = if (isArabic) "تجميد الرسمي • النافذة المنبثقة • الصلاحيات" else "Official app coexistence • Pop-up • Permissions",
                onClick = { onNavigate("app_settings") }
            )
        }

        Spacer(Modifier.height(32.dp))
    }
}
