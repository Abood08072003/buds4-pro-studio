package com.abood.buds4pro.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.abood.buds4pro.BudsApplication
import com.abood.buds4pro.service.BudsForegroundService
import com.abood.buds4pro.ui.screens.AntiLossScreen
import com.abood.buds4pro.ui.screens.AppSettingsScreen
import com.abood.buds4pro.ui.screens.AudioRoutingScreen
import com.abood.buds4pro.ui.screens.BatteryAlertsScreen
import com.abood.buds4pro.ui.screens.BatteryUsageScreen
import com.abood.buds4pro.ui.screens.HomeScreen
import com.abood.buds4pro.ui.screens.MediaControlsScreen
import com.abood.buds4pro.ui.screens.NotificationReaderScreen
import com.abood.buds4pro.ui.screens.PerAppVolumeScreen
import com.abood.buds4pro.ui.screens.VoiceCommandsScreen
import com.abood.buds4pro.ui.theme.OneUiTheme

class MainActivity : ComponentActivity() {

    private val permLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        startCompanionIfPermitted()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        requestCorePermissions()

        setContent {
            OneUiTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    CompanionNavHost()
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        startCompanionIfPermitted()
        BudsApplication.instance.smepMonitor.refreshAsync(includeHistory = true)
    }

    private fun requestCorePermissions() {
        val needed = mutableListOf<String>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED
        ) {
            needed += Manifest.permission.BLUETOOTH_CONNECT
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            needed += Manifest.permission.POST_NOTIFICATIONS
        }
        if (needed.isNotEmpty()) {
            permLauncher.launch(needed.toTypedArray())
        } else {
            startCompanionIfPermitted()
        }
    }

    private fun startCompanionIfPermitted() {
        val hasBt = Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
        if (hasBt) {
            BudsForegroundService.start(this, fromForegroundUi = true)
        }
    }
}

@Composable
private fun CompanionNavHost() {
    val nav = rememberNavController()
    NavHost(navController = nav, startDestination = "home") {
        composable("home") {
            HomeScreen(
                onOpenBatteryUsage = { nav.navigate("battery_usage") },
                onOpenAudioRouting = { nav.navigate("audio_routing") },
                onOpenTouchControls = { nav.navigate("touch_controls") },
                onOpenVoiceCommands = { nav.navigate("voice_commands") },
                onOpenBatteryAlerts = { nav.navigate("battery_alerts") },
                onOpenPerAppVolume = { nav.navigate("per_app_volume") },
                onOpenNotificationReader = { nav.navigate("notification_reader") },
                onOpenAntiLoss = { nav.navigate("anti_loss") },
                onOpenAppSettings = { nav.navigate("app_settings") }
            )
        }
        composable("battery_usage") { BatteryUsageScreen(onBack = { nav.popBackStack() }) }
        composable("audio_routing") { AudioRoutingScreen(onBack = { nav.popBackStack() }) }
        composable("touch_controls") { MediaControlsScreen(onBack = { nav.popBackStack() }) }
        composable("voice_commands") { VoiceCommandsScreen(onBack = { nav.popBackStack() }) }
        composable("battery_alerts") { BatteryAlertsScreen(onBack = { nav.popBackStack() }) }
        composable("per_app_volume") { PerAppVolumeScreen(onBack = { nav.popBackStack() }) }
        composable("notification_reader") { NotificationReaderScreen(onBack = { nav.popBackStack() }) }
        composable("anti_loss") { AntiLossScreen(onBack = { nav.popBackStack() }) }
        composable("app_settings") { AppSettingsScreen(onBack = { nav.popBackStack() }) }
    }
}
