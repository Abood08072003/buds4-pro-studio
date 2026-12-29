package com.abood.buds4pro.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.abood.buds4pro.R
import com.abood.buds4pro.data.AppSettingsState
import com.abood.buds4pro.data.BudsPreferencesRepository
import com.abood.buds4pro.protocol.BudsProtocolEncoder
import com.abood.buds4pro.protocol.BudsRfcommClient
import com.abood.buds4pro.protocol.BudsState
import com.abood.buds4pro.protocol.FitTestResult
import com.abood.buds4pro.ui.components.OneUiCard
import com.abood.buds4pro.ui.components.OneUiDivider
import com.abood.buds4pro.ui.components.OneUiSectionHeader
import com.abood.buds4pro.ui.components.OneUiSubScreenTopBar
import com.abood.buds4pro.ui.components.OneUiSwitchRow
import com.abood.buds4pro.ui.theme.LocalOneUiColors
import java.util.Locale

@Composable
fun AdvancedFeaturesScreen(
    budsState: BudsState,
    appSettings: AppSettingsState,
    rfcomm: BudsRfcommClient,
    prefs: BudsPreferencesRepository,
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
            title = stringResource(R.string.advanced_features),
            onBack = onBack
        )

        // Smart In-Ear Audio Routing (User's requested toggleable feature!)
        OneUiSectionHeader(if (isArabic) "استشعار الارتداء وتوجيه الصوت الذكي" else "In-ear detection & smart routing")
        OneUiCard {
            OneUiSwitchRow(
                title = if (isArabic) "توجيه الصوت التلقائي حسب الارتداء" else "Auto-route audio by earbud wear",
                subtitle = if (isArabic) "عند ارتداء السماعة يخرج الصوت منها، وعند خلعها يتحول الصوت تلقائياً لسماعة الهاتف" else "Routes audio to Buds4 Pro while worn and switches to phone speaker when removed",
                checked = appSettings.autoRouteAudioByWear,
                badge = if (budsState.isAnyBudInEar) (if (isArabic) "في الأذن" else "IN EAR") else (if (isArabic) "مخلوعة" else "REMOVED"),
                onCheckedChange = { enabled ->
                    prefs.setAutoRouteAudioByWear(enabled)
                }
            )
            OneUiDivider()
            OneUiSwitchRow(
                title = if (isArabic) "إيقاف الوسائط عند خلع سماعة واحدة" else "Pause media when one earbud is removed",
                subtitle = if (isArabic) "يوقف الموسيقى أو الفيديو مؤقتاً فور خلع إحدى السماعتين" else "Automatically pause playback when you take an earbud out",
                checked = budsState.pauseMediaWhenRemoved,
                onCheckedChange = { enabled ->
                    rfcomm.sendAsync(BudsProtocolEncoder.setPauseMediaWhenRemoved(enabled)) {
                        it.copy(pauseMediaWhenRemoved = enabled)
                    }
                }
            )
        }

        OneUiSectionHeader(if (isArabic) "الأداء والاتصال (Labs)" else "Labs & connectivity")
        OneUiCard {
            OneUiSwitchRow(
                title = if (isArabic) "وضع الألعاب (Gaming mode)" else "Gaming mode",
                subtitle = if (isArabic) "يقلل زمن تأخير الصوت لمزامنة مثالية أثناء اللعب" else "Minimize audio delay for vivid, synchronized gaming sound",
                checked = budsState.gamingModeEnabled,
                onCheckedChange = { enabled ->
                    rfcomm.sendAsync(BudsProtocolEncoder.setGamingMode(enabled)) {
                        it.copy(gamingModeEnabled = enabled)
                    }
                }
            )
            OneUiDivider()
            OneUiSwitchRow(
                title = if (isArabic) "الاتصال السلس بالسماعة (Seamless connection)" else "Seamless earbud connection",
                subtitle = if (isArabic) "تبديل سريع بين أجهزة Galaxy دون فصل الاتصال يدوياً" else "Switch quickly to nearby devices without disconnecting",
                checked = budsState.seamlessConnection,
                onCheckedChange = { enabled ->
                    rfcomm.sendAsync(BudsProtocolEncoder.setSeamlessConnection(enabled)) {
                        it.copy(seamlessConnection = enabled)
                    }
                }
            )
        }

        // Earbud Fit Test
        OneUiSectionHeader(if (isArabic) "اختبار ملاءمة السماعة (Earbud fit test)" else "Earbud fit test")
        OneUiCard {
            Column(modifier = Modifier.padding(20.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = (if (isArabic) "اليسار: " else "Left: ") +
                            if (isArabic) budsState.fitTestLeft.labelAr else budsState.fitTestLeft.labelEn,
                        color = c.textPrimary,
                        fontSize = 15.sp
                    )
                    Text(
                        text = (if (isArabic) "اليمين: " else "Right: ") +
                            if (isArabic) budsState.fitTestRight.labelAr else budsState.fitTestRight.labelEn,
                        color = c.textPrimary,
                        fontSize = 15.sp
                    )
                }
                Spacer(Modifier.height(14.dp))
                Button(
                    onClick = {
                        rfcomm.sendAsync(BudsProtocolEncoder.startFitTest()) {
                            it.copy(fitTestLeft = FitTestResult.TESTING, fitTestRight = FitTestResult.TESTING)
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = c.accentBlue),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (isArabic) "بدء اختبار الملاءمة" else "Start fit test",
                        color = Color.White,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
        Spacer(Modifier.height(28.dp))
    }
}

@Composable
fun FindMyEarbudsScreen(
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
            .navigationBarsPadding()
    ) {
        OneUiSubScreenTopBar(
            title = stringResource(R.string.find_my_earbuds),
            onBack = onBack
        )

        OneUiCard {
            Column(modifier = Modifier.padding(22.dp)) {
                Text(
                    text = if (budsState.findMyBudsActive) {
                        if (isArabic) "السماعتان تصدران صوت رنين الآن…" else "Earbuds are chirping now…"
                    } else {
                        if (isArabic) "اضغط بدء لإصدار صوت رنين عالٍ من السماعتين للعثور عليهما" else "Tap Start to play a loud chirping tone from your earbuds"
                    },
                    color = c.textPrimary,
                    fontSize = 15.5.sp
                )
                Spacer(Modifier.height(16.dp))
                Button(
                    onClick = {
                        val next = !budsState.findMyBudsActive
                        rfcomm.sendAsync(BudsProtocolEncoder.setFindMyEarbuds(next)) {
                            it.copy(findMyBudsActive = next)
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (budsState.findMyBudsActive) Color(0xFFDC2626) else c.accentBlue
                    ),
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (budsState.findMyBudsActive) {
                            if (isArabic) "إيقاف الرنين" else "Stop ringing"
                        } else {
                            if (isArabic) "بدء الرنين" else "Start ringing"
                        },
                        color = Color.White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
            if (budsState.findMyBudsActive) {
                OneUiDivider()
                OneUiSwitchRow(
                    title = if (isArabic) "كتم السماعة اليسرى" else "Mute Left earbud",
                    checked = budsState.findMyBudsMuteLeft,
                    onCheckedChange = { muteL ->
                        rfcomm.sendAsync(BudsProtocolEncoder.setFindMyEarbudsMute(muteL, budsState.findMyBudsMuteRight)) {
                            it.copy(findMyBudsMuteLeft = muteL)
                        }
                    }
                )
                OneUiDivider()
                OneUiSwitchRow(
                    title = if (isArabic) "كتم السماعة اليمنى" else "Mute Right earbud",
                    checked = budsState.findMyBudsMuteRight,
                    onCheckedChange = { muteR ->
                        rfcomm.sendAsync(BudsProtocolEncoder.setFindMyEarbudsMute(budsState.findMyBudsMuteLeft, muteR)) {
                            it.copy(findMyBudsMuteRight = muteR)
                        }
                    }
                )
            }
        }
    }
}
