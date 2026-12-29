package com.abood.buds4pro.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.abood.buds4pro.R
import com.abood.buds4pro.data.AppSettingsState
import com.abood.buds4pro.data.BudsAction
import com.abood.buds4pro.data.BudsPreferencesRepository
import com.abood.buds4pro.data.CustomVoiceCommand
import com.abood.buds4pro.protocol.BudsProtocolEncoder
import com.abood.buds4pro.protocol.BudsRfcommClient
import com.abood.buds4pro.protocol.BudsState
import com.abood.buds4pro.protocol.NoiseControlMode
import com.abood.buds4pro.service.SmartVoiceCommandEngine
import com.abood.buds4pro.ui.components.OneUiCard
import com.abood.buds4pro.ui.components.OneUiDivider
import com.abood.buds4pro.ui.components.OneUiMasterSwitchCard
import com.abood.buds4pro.ui.components.OneUiNavRow
import com.abood.buds4pro.ui.components.OneUiSectionHeader
import com.abood.buds4pro.ui.components.OneUiStatusDot
import com.abood.buds4pro.ui.components.OneUiSubScreenTopBar
import com.abood.buds4pro.ui.components.OneUiSwitch
import com.abood.buds4pro.ui.components.OneUiSwitchRow
import com.abood.buds4pro.ui.theme.LocalOneUiColors
import kotlinx.coroutines.launch
import java.util.Locale
import java.util.UUID

/**
 * Pixel-faithful replica of the official Galaxy Buds4 Pro Voice commands screen
 * (On pill, Language card "العربية (الفصحى)", Music/Volume/Phone phrases)
 * + seamlessly integrated Zero-Ducking Custom Voice Commands (Smart In-Ear)!
 */
@Composable
fun VoiceCommandsScreen(
    budsState: BudsState,
    appSettings: AppSettingsState,
    rfcomm: BudsRfcommClient,
    prefs: BudsPreferencesRepository,
    voiceEngine: SmartVoiceCommandEngine,
    onBack: () -> Unit
) {
    val c = LocalOneUiColors.current
    val isArabic = Locale.getDefault().language == "ar"
    val scope = rememberCoroutineScope()
    val isListening by voiceEngine.isListening.collectAsState()
    val lastMatched by voiceEngine.lastMatchedPhrase.collectAsState()

    var showLanguageDialog by remember { mutableStateOf(false) }
    var showAddDialog by remember { mutableStateOf(false) }
    var recordingCmdId by remember { mutableStateOf<String?>(null) }

    val languages = listOf(
        "العربية (الفصحى)",
        "English (United States)",
        "English (United Kingdom)",
        "한국어 (대한민국)",
        "Français (France)",
        "Deutsch (Deutschland)",
        "Español (España)"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.background)
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
    ) {
        OneUiSubScreenTopBar(
            title = stringResource(R.string.voice_commands),
            onBack = onBack
        )

        // Exact official master On/Off pill for built-in firmware Hot Commands (0x64)
        OneUiMasterSwitchCard(
            checked = budsState.builtInVoiceCommandsEnabled,
            onCheckedChange = { enabled ->
                rfcomm.sendAsync(BudsProtocolEncoder.setHotCommand(enabled)) {
                    it.copy(builtInVoiceCommandsEnabled = enabled)
                }
            },
            labelOn = stringResource(R.string.on),
            labelOff = stringResource(R.string.off)
        )

        Spacer(Modifier.height(14.dp))

        // Exact official Language card
        OneUiCard {
            OneUiNavRow(
                title = if (isArabic) "اللغة" else "Language",
                subtitle = budsState.voiceCommandLanguage,
                subtitleHighlight = true,
                onClick = { showLanguageDialog = true }
            )
        }

        // Exact official Built-In Command Reference list (Music / Volume / Phone)
        Column(modifier = Modifier.padding(horizontal = 24.dp, vertical = 18.dp)) {
            val isArLang = budsState.voiceCommandLanguage.contains("العربية")
            BuiltInVoiceCategory(
                title = if (isArabic) "الموسيقى" else "Music",
                phrases = if (isArLang) "\"شغل الموسيقى\", \"أوقف الموسيقى\", \"الأغنية التالية\", \"الأغنية السابقة\""
                else "\"Play music\", \"Stop music\", \"Next song\", \"Previous song\""
            )
            Spacer(Modifier.height(18.dp))
            BuiltInVoiceCategory(
                title = if (isArabic) "مستوى الصوت" else "Volume",
                phrases = if (isArLang) "\"ارفع الصوت\", \"اخفض الصوت\""
                else "\"Volume up\", \"Volume down\""
            )
            Spacer(Modifier.height(18.dp))
            BuiltInVoiceCategory(
                title = if (isArabic) "الهاتف" else "Phone",
                phrases = if (isArLang) "\"أجب المكالمة\", \"ارفض المكالمة\""
                else "\"Answer call\", \"Reject call\""
            )
        }

        // Seamless One UI 7 Power-User Section: Custom Voice Commands (Zero Audio Ducking!)
        OneUiSectionHeader(
            if (isArabic) "أوامر صوتية مخصصة (استماع ذكي داخل الأذن)" else "Custom voice commands (Smart In-Ear)"
        )

        OneUiCard {
            OneUiSwitchRow(
                title = if (isArabic) "تفعيل الأوامر الصوتية المخصصة" else "Enable custom voice commands",
                subtitle = if (isArabic) "يعمل فقط عند ارتداء السماعة • بدون خفض صوت الموسيقى نهائياً" else "Active strictly while worn • Zero music ducking or SSC drop",
                checked = appSettings.smartInEarVoiceEnabled,
                badge = if (isListening) (if (isArabic) "يستمع" else "LIVE") else null,
                onCheckedChange = { enabled ->
                    prefs.setSmartInEarVoiceEnabled(enabled)
                    voiceEngine.updateEligibility(budsState, inCall = false)
                }
            )
            if (lastMatched != null) {
                OneUiDivider()
                Row(
                    modifier = Modifier.padding(horizontal = 22.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OneUiStatusDot(active = isListening)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (isArabic) "آخر أمر مُنفّذ: \"$lastMatched\"" else "Last matched: \"$lastMatched\"",
                        color = c.accentBlue,
                        fontSize = 13.sp
                    )
                }
            }
            OneUiDivider()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showAddDialog = true }
                    .padding(horizontal = 22.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, tint = c.accentBlue, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(10.dp))
                Text(
                    text = if (isArabic) "إضافة أمر صوتي جديد" else "Add custom voice command",
                    color = c.accentBlue,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        // List of user's Custom Voice Commands with 1-tap Voiceprint Enrollment
        OneUiCard {
            appSettings.customVoiceCommands.forEachIndexed { idx, cmd ->
                val isRec = recordingCmdId == cmd.id
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 12.dp, top = 12.dp, bottom = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "\"${cmd.phrase}\"",
                            color = c.textPrimary,
                            fontSize = 16.5.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = (if (isArabic) cmd.action.labelAr else cmd.action.labelEn) +
                                " • " + if (cmd.voiceTemplates.isNotEmpty()) {
                                if (isArabic) "${cmd.voiceTemplates.size} عينة صوتية جاهزة" else "${cmd.voiceTemplates.size} voiceprint(s) trained"
                            } else {
                                if (isArabic) "اضغط الميكروفون لتسجيل صوتك" else "Tap mic to enroll voiceprint"
                            },
                            color = if (cmd.voiceTemplates.isNotEmpty()) c.accentBlue else c.textSecondary,
                            fontSize = 12.5.sp
                        )
                    }
                    IconButton(
                        enabled = recordingCmdId == null,
                        onClick = {
                            recordingCmdId = cmd.id
                            scope.launch {
                                val sample = voiceEngine.recordEnrollmentSample(2000L)
                                if (sample != null) {
                                    prefs.upsertVoiceCommand(
                                        cmd.copy(voiceTemplates = (cmd.voiceTemplates + listOf(sample)).takeLast(3))
                                    )
                                }
                                recordingCmdId = null
                            }
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Mic,
                            contentDescription = "Enroll",
                            tint = if (isRec) Color(0xFFEF4444) else c.accentBlue
                        )
                    }
                    OneUiSwitch(
                        checked = cmd.enabled,
                        onCheckedChange = { checked ->
                            prefs.upsertVoiceCommand(cmd.copy(enabled = checked))
                        }
                    )
                    IconButton(onClick = { prefs.deleteVoiceCommand(cmd.id) }) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete",
                            tint = c.textSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                if (idx < appSettings.customVoiceCommands.lastIndex) OneUiDivider()
            }
        }

        Spacer(Modifier.height(28.dp))
    }

    if (showLanguageDialog) {
        AlertDialog(
            onDismissRequest = { showLanguageDialog = false },
            containerColor = c.cardSurface,
            title = { Text(if (isArabic) "لغة الأوامر الصوتية" else "Voice command language", color = c.textPrimary) },
            text = {
                Column {
                    languages.forEach { lang ->
                        Text(
                            text = lang,
                            color = if (lang == budsState.voiceCommandLanguage) c.accentBlue else c.textPrimary,
                            fontSize = 15.5.sp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    rfcomm.updateState { it.copy(voiceCommandLanguage = lang) }
                                    showLanguageDialog = false
                                }
                                .padding(vertical = 10.dp)
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showLanguageDialog = false }) {
                    Text(if (isArabic) "إغلاق" else "Close", color = c.accentBlue)
                }
            }
        )
    }

    if (showAddDialog) {
        AddVoiceCommandDialog(
            isArabic = isArabic,
            voiceEngine = voiceEngine,
            onSave = { cmd ->
                prefs.upsertVoiceCommand(cmd)
                showAddDialog = false
            },
            onDismiss = { showAddDialog = false }
        )
    }
}

@Composable
private fun BuiltInVoiceCategory(title: String, phrases: String) {
    val c = LocalOneUiColors.current
    Text(text = title, color = c.textSecondary, fontSize = 13.5.sp)
    Spacer(Modifier.height(6.dp))
    Text(
        text = phrases,
        color = c.textPrimary,
        fontSize = 17.sp,
        lineHeight = 25.sp
    )
}

@Composable
private fun AddVoiceCommandDialog(
    isArabic: Boolean,
    voiceEngine: SmartVoiceCommandEngine,
    onSave: (CustomVoiceCommand) -> Unit,
    onDismiss: () -> Unit
) {
    val c = LocalOneUiColors.current
    val scope = rememberCoroutineScope()
    var phrase by remember { mutableStateOf("") }
    var selectedAction by remember { mutableStateOf<BudsAction>(BudsAction.SetNoiseControl(NoiseControlMode.ANC)) }
    var showActionPicker by remember { mutableStateOf(false) }
    var templates by remember { mutableStateOf<List<List<FloatArray>>>(emptyList()) }
    var isRecording by remember { mutableStateOf(false) }
    var recordError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.cardSurface,
        title = { Text(if (isArabic) "أمر صوتي جديد" else "New Voice Command", color = c.textPrimary) },
        text = {
            Column {
                OutlinedTextField(
                    value = phrase,
                    onValueChange = { phrase = it },
                    label = { Text(if (isArabic) "العبارة (مثلاً: شغل العزل)" else "Phrase (e.g. Turn on ANC)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showActionPicker = true }
                        .padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(if (isArabic) "الإجراء:" else "Action:", color = c.textSecondary)
                    Text(
                        if (isArabic) selectedAction.labelAr else selectedAction.labelEn,
                        color = c.accentBlue,
                        fontWeight = FontWeight.Medium
                    )
                }
                Spacer(Modifier.height(10.dp))
                Button(
                    enabled = !isRecording,
                    onClick = {
                        isRecording = true
                        recordError = null
                        scope.launch {
                            val feat = voiceEngine.recordEnrollmentSample(2000L)
                            if (feat != null) {
                                templates = templates + listOf(feat)
                            } else {
                                recordError = if (isArabic) "لم يتم التقاط صوت واضح أو صلاحية الميكروفون مرفوضة" else "No clear speech captured or Microphone permission denied"
                            }
                            isRecording = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isRecording) Color(0xFFDC2626) else c.accentBlue
                    ),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.Mic, contentDescription = null, tint = Color.White)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = when {
                            isRecording -> if (isArabic) "تحدث الآن (ثانيتان)…" else "Speak now (2s)…"
                            templates.isEmpty() -> if (isArabic) "تسجيل بصمة صوتك للأمر" else "Record voiceprint sample"
                            else -> if (isArabic) "تم تسجيل ${templates.size} عينة (اضغط لإضافة عينة)" else "${templates.size} sample(s) recorded (tap to add)"
                        },
                        color = Color.White
                    )
                }
                if (recordError != null) {
                    Spacer(Modifier.height(6.dp))
                    Text(recordError!!, color = Color(0xFFF87171), fontSize = 12.sp)
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = phrase.isNotBlank(),
                onClick = {
                    onSave(
                        CustomVoiceCommand(
                            id = UUID.randomUUID().toString(),
                            phrase = phrase.trim(),
                            languageTag = if (isArabic) "ar" else "en",
                            action = selectedAction,
                            enabled = true,
                            voiceTemplates = templates
                        )
                    )
                }
            ) {
                Text(if (isArabic) "حفظ" else "Save", color = c.accentBlue)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(if (isArabic) "إلغاء" else "Cancel", color = c.textSecondary)
            }
        }
    )

    if (showActionPicker) {
        ActionPickerDialog(
            title = if (isArabic) "اختر إجراء الأمر الصوتي" else "Choose Action",
            selected = selectedAction,
            isArabic = isArabic,
            onPick = {
                selectedAction = it
                showActionPicker = false
            },
            onDismiss = { showActionPicker = false }
        )
    }
}
