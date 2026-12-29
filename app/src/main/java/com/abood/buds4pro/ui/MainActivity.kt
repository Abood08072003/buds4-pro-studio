package com.abood.buds4pro.ui

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.abood.buds4pro.BudsApplication
import com.abood.buds4pro.service.BudsForegroundService
import com.abood.buds4pro.service.DeviceCapabilityDetector
import com.abood.buds4pro.service.OfficialAppCoexistence
import com.abood.buds4pro.ui.screens.AboutEarbudsScreen
import com.abood.buds4pro.ui.screens.AccessibilityScreen
import com.abood.buds4pro.ui.screens.AdvancedFeaturesScreen
import com.abood.buds4pro.ui.screens.AppSettingsScreen
import com.abood.buds4pro.ui.screens.CallControlsScreen
import com.abood.buds4pro.ui.screens.FindMyEarbudsScreen
import com.abood.buds4pro.ui.screens.HeadGesturesScreen
import com.abood.buds4pro.ui.screens.HomeScreen
import com.abood.buds4pro.ui.screens.MediaControlsScreen
import com.abood.buds4pro.ui.screens.NoiseControlDetailScreen
import com.abood.buds4pro.ui.screens.PinchAndHoldScreen
import com.abood.buds4pro.ui.screens.ProtocolInspectorScreen
import com.abood.buds4pro.ui.screens.SearchSettingsScreen
import com.abood.buds4pro.ui.screens.SoundQualityScreen
import com.abood.buds4pro.ui.screens.VoiceCommandsScreen
import com.abood.buds4pro.ui.theme.OneUiTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        BudsForegroundService.startAndConnect(this)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        requestEssentialPermissions()

        setContent {
            OneUiTheme {
                val app = BudsApplication.instance
                val budsState by app.rfcomm.state.collectAsState()
                val appSettings by app.preferences.settings.collectAsState()
                val navController = rememberNavController()
                val scope = rememberCoroutineScope()

                var capabilities by remember {
                    mutableStateOf(DeviceCapabilityDetector.detect(this@MainActivity))
                }

                // Refresh live A2DP codec via optional shell/Shizuku on launch
                LaunchedEffect(budsState.isConnected) {
                    val liveCodec = withContext(Dispatchers.IO) {
                        OfficialAppCoexistence.readLiveA2dpCodec()
                    }
                    capabilities = DeviceCapabilityDetector.detect(this@MainActivity, liveCodec)
                }

                val onReconnect: () -> Unit = {
                    BudsForegroundService.startAndConnect(this@MainActivity)
                }

                val onPauseOfficialApp: () -> Unit = {
                    scope.launch {
                        val (ok, _) = withContext(Dispatchers.IO) {
                            OfficialAppCoexistence.setOfficialAppFrozen(true)
                        }
                        if (ok) BudsForegroundService.startAndConnect(this@MainActivity)
                        else navController.navigate("app_settings")
                    }
                }

                NavHost(navController = navController, startDestination = "home") {
                    composable("home") {
                        HomeScreen(
                            budsState = budsState,
                            appSettings = appSettings,
                            capabilities = capabilities,
                            rfcomm = app.rfcomm,
                            onReconnect = onReconnect,
                            onPauseOfficialApp = onPauseOfficialApp,
                            onNavigate = { route -> navController.navigate(route) }
                        )
                    }
                    composable("noise_detail") {
                        NoiseControlDetailScreen(
                            budsState = budsState,
                            rfcomm = app.rfcomm,
                            onBack = { navController.popBackStack() }
                        )
                    }
                    composable("media_controls") {
                        MediaControlsScreen(
                            budsState = budsState,
                            appSettings = appSettings,
                            rfcomm = app.rfcomm,
                            prefs = app.preferences,
                            onBack = { navController.popBackStack() }
                        )
                    }
                    composable("pinch_hold_left") {
                        PinchAndHoldScreen(
                            isLeft = true,
                            budsState = budsState,
                            appSettings = appSettings,
                            rfcomm = app.rfcomm,
                            prefs = app.preferences,
                            onBack = { navController.popBackStack() }
                        )
                    }
                    composable("pinch_hold_right") {
                        PinchAndHoldScreen(
                            isLeft = false,
                            budsState = budsState,
                            appSettings = appSettings,
                            rfcomm = app.rfcomm,
                            prefs = app.preferences,
                            onBack = { navController.popBackStack() }
                        )
                    }
                    composable("head_gestures") {
                        HeadGesturesScreen(
                            budsState = budsState,
                            appSettings = appSettings,
                            rfcomm = app.rfcomm,
                            prefs = app.preferences,
                            onBack = { navController.popBackStack() }
                        )
                    }
                    composable("voice_commands") {
                        VoiceCommandsScreen(
                            budsState = budsState,
                            appSettings = appSettings,
                            rfcomm = app.rfcomm,
                            prefs = app.preferences,
                            voiceEngine = app.voiceEngine,
                            onBack = { navController.popBackStack() }
                        )
                    }
                    composable("sound_quality") {
                        SoundQualityScreen(
                            budsState = budsState,
                            capabilities = capabilities,
                            rfcomm = app.rfcomm,
                            onBack = { navController.popBackStack() }
                        )
                    }
                    composable("call_controls") {
                        CallControlsScreen(
                            budsState = budsState,
                            capabilities = capabilities,
                            rfcomm = app.rfcomm,
                            onBack = { navController.popBackStack() }
                        )
                    }
                    composable("accessibility") {
                        AccessibilityScreen(
                            budsState = budsState,
                            rfcomm = app.rfcomm,
                            onBack = { navController.popBackStack() }
                        )
                    }
                    composable("advanced_features") {
                        AdvancedFeaturesScreen(
                            budsState = budsState,
                            appSettings = appSettings,
                            rfcomm = app.rfcomm,
                            prefs = app.preferences,
                            onBack = { navController.popBackStack() }
                        )
                    }
                    composable("find_my_earbuds") {
                        FindMyEarbudsScreen(
                            budsState = budsState,
                            rfcomm = app.rfcomm,
                            onBack = { navController.popBackStack() }
                        )
                    }
                    composable("about_earbuds") {
                        AboutEarbudsScreen(
                            budsState = budsState,
                            capabilities = capabilities,
                            onBack = { navController.popBackStack() }
                        )
                    }
                    composable("app_settings") {
                        AppSettingsScreen(
                            appSettings = appSettings,
                            prefs = app.preferences,
                            onReconnect = onReconnect,
                            onOpenProtocolInspector = { navController.navigate("protocol_inspector") },
                            onBack = { navController.popBackStack() }
                        )
                    }
                    composable("protocol_inspector") {
                        ProtocolInspectorScreen(
                            budsState = budsState,
                            onBack = { navController.popBackStack() }
                        )
                    }
                    composable("search") {
                        SearchSettingsScreen(
                            onNavigate = { route ->
                                navController.popBackStack()
                                navController.navigate(route)
                            },
                            onBack = { navController.popBackStack() }
                        )
                    }
                }
            }
        }
    }

    private fun requestEssentialPermissions() {
        val perms = mutableListOf<String>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            perms += Manifest.permission.BLUETOOTH_CONNECT
            perms += Manifest.permission.BLUETOOTH_SCAN
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            perms += Manifest.permission.POST_NOTIFICATIONS
        }
        perms += Manifest.permission.RECORD_AUDIO
        perms += Manifest.permission.ANSWER_PHONE_CALLS
        perms += Manifest.permission.READ_PHONE_STATE
        permissionLauncher.launch(perms.toTypedArray())
    }
}
