package com.abood.buds4pro.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.abood.buds4pro.BudsApplication
import com.abood.buds4pro.data.BudsAction
import com.abood.buds4pro.data.CustomVoiceCommand
import com.abood.buds4pro.service.BudsForegroundService
import com.abood.buds4pro.ui.components.OneUiCard
import com.abood.buds4pro.ui.components.OneUiDivider
import com.abood.buds4pro.ui.components.OneUiMasterSwitchCard
import com.abood.buds4pro.ui.components.OneUiSectionHeader
import com.abood.buds4pro.ui.components.OneUiStatusDot
import com.abood.buds4pro.ui.components.OneUiSubScreenTopBar
import com.abood.buds4pro.ui.components.OneUiSwitch
import com.abood.buds4pro.ui.theme.LocalOneUiColors
import kotlinx.coroutines.launch
import java.util.Locale
import java.util.UUID

@Composable
fun VoiceCommandsScreen(onBack: () -> Unit) {
    val c = LocalOneUiColors.current
    val context = LocalContext.current
    val app = BudsApplication.instance
    val settings by app.preferences.settings.collectAsState()
    val telemetry by app.smepMonitor.state.collectAsState()
    val listening by app.voiceEngine.isListening.collectAsState()
    val lastMatched by app.voiceEngine.lastMatchedPhrase.collectAsState()
    val isArabic = Locale.getDefault().language == "ar"
    val scope = rememberCoroutineScope()

    var showAddDialog by remember { mutableStateOf(false) }
    var enrollingId by remember { mutableStateOf<String?>(null) }

    val micPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            app.preferences.setSmartInEarVoiceEnabled(true)
            BudsForegroundService.start(context, fromForegroundUi = true)
            app.voiceEngine.updateEligibility(telemetry, false)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.background)
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
    ) {
        OneUiSubScreenTopBar(
            title = if (isArabic) "الأوامر الصوتية المخصصة" else "Custom voice commands",
            onBack = onBack,
            trailing = {
                IconButton(onClick = { showAddDialog = true }) {
                    Icon(Icons.Rounded.Add, contentDescription = "Add command", tint = c.accentBlue)
                }
            }
        )

        OneUiMasterSwitchCard(
            checked = settings.smartInEarVoiceEnabled,
            onCheckedChange = { wantEnable ->
                if (wantEnable) {
                    val hasMic = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.RECORD_AUDIO
                    ) == PackageManager.PERMISSION_GRANTED
                    if (hasMic) {
                        app.preferences.setSmartInEarVoiceEnabled(true)
                        BudsForegroundService.start(context, fromForegroundUi = true)
                        app.voiceEngine.updateEligibility(telemetry, false)
                    } else {
                        micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }
                } else {
                    app.preferences.setSmartInEarVoiceEnabled(false)
                    app.voiceEngine.stop()
                }
            },
            labelOn = if (isArabic) "مفعّل (أثناء الارتداء)" else "On (in-ear)",
            labelOff = if (isArabic) "متوقف" else "Off"
        )

        Spacer(Modifier.height(12.dp))

        OneUiCard {
            Column(modifier = Modifier.padding(20.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OneUiStatusDot(active = listening)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (listening) {
                            if (isArabic) "يستمع محلياً بدون خفض صوت الموسيقى" else "Listening locally (zero music ducking)"
                        } else {
                            if (isArabic) "خامل — يعمل فقط أثناء ارتداء السماعة ووجود أمر مدرّب" else "Standby — active only while worn with trained commands"
                        },
                        color = c.textPrimary,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
                if (!lastMatched.isNullOrBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = if (isArabic) "آخر أمر منفّذ: \"$lastMatched\"" else "Last triggered: \"$lastMatched\"",
                        color = c.accentBlue,
                        fontSize = 13.sp
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = if (isArabic) {
                        "تبقى أوامر سامسونج الرسمية مدمجة في السماعة، وهنا يمكنك إضافة وتدريب أوامرك الخاصة بالعربية أو الإنجليزية دون قطع SSC أو خفض الموسيقى."
                    } else {
                        "Samsung's built-in voice commands stay intact; add and train custom Arabic or English phrases here without interrupting SSC audio or ducking music."
                    },
                    color = c.textSecondary,
                    fontSize = 13.sp,
                    lineHeight = 18.sp
                )
            }
        }

        OneUiSectionHeader(if (isArabic) "أوامرك الصوتية المخصصة" else "Your custom commands")

        OneUiCard {
            settings.customVoiceCommands.forEachIndexed { idx, cmd ->
                Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("\"${cmd.phrase}\"", color = c.textPrimary, fontSize = 16.5.sp, fontWeight = FontWeight.SemiBold)
                            Text(
                                text = if (isArabic) cmd.action.labelAr else cmd.action.labelEn,
                                color = c.accentBlue,
                                fontSize = 13.sp
                            )
                            val sampleCount = cmd.voiceTemplates.size
                            Text(
                                text = if (sampleCount > 0) {
                                    if (isArabic) "مدرّب ($sampleCount بصمة صوتية)" else "Trained ($sampleCount sample${if (sampleCount > 1) "s" else ""})"
                                } else {
                                    if (isArabic) "اضغط «تدريب» لتسجيل صوتك (2 ثانية)" else "Tap Train to record 2s voice sample"
                                },
                                color = if (sampleCount > 0) Color(0xFF34D399) else c.textSecondary,
                                fontSize = 12.sp
                            )
                        }
                        OneUiSwitch(
                            checked = cmd.enabled,
                            onCheckedChange = {
                                app.preferences.upsertVoiceCommand(cmd.copy(enabled = it))
                                app.voiceEngine.updateEligibility(telemetry, false)
                            }
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val isRecordingThis = enrollingId == cmd.id
                        Button(
                            onClick = {
                                val hasMic = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.RECORD_AUDIO
                                ) == PackageManager.PERMISSION_GRANTED
                                if (!hasMic) {
                                    micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    return@Button
                                }
                                enrollingId = cmd.id
                                scope.launch {
                                    val feat = app.voiceEngine.recordEnrollmentSample(2000L)
                                    if (feat != null) {
                                        val updated = cmd.copy(
                                            voiceTemplates = (cmd.voiceTemplates + listOf(feat)).takeLast(3)
                                        )
                                        app.preferences.upsertVoiceCommand(updated)
                                        app.voiceEngine.updateEligibility(telemetry, false)
                                    }
                                    enrollingId = null
                                }
                            },
                            enabled = enrollingId == null,
                            colors = ButtonDefaults.buttonColors(containerColor = c.accentBlue)
                        ) {
                            Icon(Icons.Rounded.Mic, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text(
                                if (isRecordingThis) {
                                    if (isArabic) "تحدث الآن..." else "Speak now..."
                                } else {
                                    if (isArabic) "تدريب (2ث)" else "Train (2s)"
                                }
                            )
                        }

                        IconButton(onClick = { app.preferences.deleteVoiceCommand(cmd.id) }) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = c.textSecondary)
                        }
                    }
                }
                if (idx < settings.customVoiceCommands.lastIndex) OneUiDivider()
            }
        }
        Spacer(Modifier.height(24.dp))
    }

    if (showAddDialog) {
        var phrase by remember { mutableStateOf("") }
        var selectedAction by remember { mutableStateOf<BudsAction>(BudsAction.SpeakBattery) }
        val presets = remember { BudsAction.standardPresets().filterNot { it is BudsAction.Default } }

        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text(if (isArabic) "إضافة أمر صوتي جديد" else "Add custom voice command") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    OutlinedTextField(
                        value = phrase,
                        onValueChange = { phrase = it },
                        label = { Text(if (isArabic) "العبارة (مثلاً: حول الصوت)" else "Phrase (e.g. Switch audio)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        if (isArabic) "اختر الإجراء:" else "Choose action:",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp
                    )
                    Spacer(Modifier.height(6.dp))
                    presets.forEach { act ->
                        val isSel = act.key == selectedAction.key
                        Text(
                            text = (if (isSel) "✓ " else "   ") + (if (isArabic) act.labelAr else act.labelEn),
                            color = if (isSel) c.accentBlue else c.textPrimary,
                            fontSize = 14.sp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selectedAction = act }
                                .padding(vertical = 6.dp)
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (phrase.isNotBlank()) {
                            app.preferences.upsertVoiceCommand(
                                CustomVoiceCommand(
                                    id = UUID.randomUUID().toString(),
                                    phrase = phrase.trim(),
                                    languageTag = if (phrase.any { it in '\u0600'..'\u06FF' }) "ar" else "en",
                                    action = selectedAction,
                                    enabled = true
                                )
                            )
                            showAddDialog = false
                        }
                    }
                ) {
                    Text(if (isArabic) "إضافة" else "Add")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) {
                    Text(if (isArabic) "إلغاء" else "Cancel")
                }
            }
        )
    }
}
