package com.example.domoticzmodern

import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        }
        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    background = ObsidianBg,
                    surface = Color(0xFF1E293B),
                    primary = NeonCyan
                )
            ) {
                Surface(modifier = Modifier.fillMaxSize(), color = ObsidianBg) {
                    DomoticzWallpanelApp()
                }
            }
        }
    }
}

@Composable
fun DomoticzWallpanelApp() {
    val context = LocalContext.current
    val prefs = remember { PreferencesManager(context) }
    val scope = rememberCoroutineScope()

    val savedUrl by prefs.serverUrl.collectAsState(initial = "http://192.168.1.100:8080")
    val savedUser by prefs.username.collectAsState(initial = "")
    val savedPass by prefs.password.collectAsState(initial = "")
    val savedSensitivity by prefs.cameraSensitivity.collectAsState(initial = 75)
    val savedOrder by prefs.deviceOrder.collectAsState(initial = emptyList())
    val savedCustomizations by prefs.tileCustomizations.collectAsState(initial = emptyMap())

    var activeSensitivity by remember(savedSensitivity) { mutableIntStateOf(savedSensitivity) }
    var isLoggedIn by remember { mutableStateOf(false) }
    var devices by remember { mutableStateOf<List<DomoticzDevice>>(emptyList()) }
    var plans by remember { mutableStateOf<List<DomoticzPlan>>(emptyList()) }
    var historyMap by remember { mutableStateOf<Map<String, List<Float>>>(emptyMap()) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    suspend fun fetchAllData(url: String, user: String, pass: String, loadHistory: Boolean = false): Boolean {
        return try {
            val api = DomoticzClient.create(url, user, pass)
            val devResponse = api.getDevices()
            val planResponse = runCatching { api.getPlans() }.getOrNull()

            if (devResponse.status == "OK" && devResponse.result != null) {
                val cleanDevices = devResponse.result.filterNot { it.isBlinds() }
                devices = cleanDevices
                plans = planResponse?.result ?: emptyList()

                if (loadHistory || historyMap.isEmpty()) {
                    scope.launch {
                        val updatedHistory = historyMap.toMutableMap()
                        cleanDevices.filter { it.hasHistoryGraph() }.take(20).forEach { dev ->
                            val pts = DomoticzClient.fetchHistoryPoints(api, dev)
                            if (pts.size >= 2) {
                                updatedHistory[dev.idx] = pts
                            }
                        }
                        historyMap = updatedHistory
                    }
                }
                true
            } else {
                errorMsg = "Nieprawidłowa odpowiedź serwera Domoticz"
                false
            }
        } catch (e: Exception) {
            errorMsg = "Błąd połączenia: ${e.localizedMessage ?: e.javaClass.simpleName}"
            false
        }
    }

    LaunchedEffect(Unit) {
        runCatching {
            if (prefs.autoLogin.first()) {
                val u = prefs.serverUrl.first()
                val usr = prefs.username.first()
                val p = prefs.password.first()
                activeSensitivity = prefs.cameraSensitivity.first()
                isLoading = true
                if (fetchAllData(u, usr, p, loadHistory = true)) {
                    isLoggedIn = true
                }
                isLoading = false
            }
        }.onFailure {
            isLoading = false
            errorMsg = "Błąd odczytu ustawień: ${it.localizedMessage}"
        }
    }

    LaunchedEffect(isLoggedIn) {
        var counter = 0
        while (isLoggedIn) {
            delay(5000)
            counter++
            fetchAllData(savedUrl, savedUser, savedPass, loadHistory = (counter % 12 == 0))
        }
    }

    if (!isLoggedIn) {
        WallpanelLoginScreen(
            initialUrl = savedUrl,
            initialUser = savedUser,
            initialPass = savedPass,
            initialSensitivity = savedSensitivity,
            isLoading = isLoading,
            error = errorMsg,
            onLogin = { url, user, pass, sens ->
                activeSensitivity = sens
                scope.launch {
                    isLoading = true
                    errorMsg = null
                    prefs.saveCredentials(url, user, pass, sens)
                    if (fetchAllData(url, user, pass, loadHistory = true)) {
                        isLoggedIn = true
                    }
                    isLoading = false
                }
            },
            onDemoMode = { sens ->
                activeSensitivity = sens
                devices = listOf(
                    DomoticzDevice("1", "Lampa Salon", "Light/Switch", "Switch", "On/Off", "On", "On", null, null, 100, null, "1", listOf(1), 1),
                    DomoticzDevice("2", "Temperatura Salon", "Temp + Humidity", "THGN122", null, null, "22.4 °C, 48 %", 22.4f, 48.0f, null, null, "1", listOf(1), 1),
                    DomoticzDevice("4", "Termostat Salon", "Thermostat", "SetPoint", null, null, "21.5", 21.2f, null, null, "21.5", "1", listOf(1), 1),
                    DomoticzDevice("5", "Światło Kuchnia", "Light/Switch", "Switch", "Dimmer", "Set Level: 75 %", "Set Level: 75 %", null, null, 75, null, "2", listOf(2), 1),
                    DomoticzDevice("6", "Licznik Energii", "Usage", "Electric", null, null, "1240 Watt", null, null, null, null, "2", listOf(2), 1)
                )
                historyMap = mapOf(
                    "2" to listOf(21.1f, 21.4f, 21.8f, 22.0f, 22.3f, 22.1f, 22.4f),
                    "4" to listOf(20.5f, 20.5f, 21.0f, 21.5f, 21.5f, 21.5f, 21.5f),
                    "6" to listOf(820f, 950f, 1450f, 1100f, 980f, 1320f, 1240f)
                )
                plans = listOf(DomoticzPlan("1", "Salon"), DomoticzPlan("2", "Kuchnia"))
                isLoggedIn = true
            }
        )
    } else {
        DynamicWallpanelScreen(
            devices = devices,
            plans = plans,
            historyMap = historyMap,
            sensitivity = activeSensitivity,
            savedOrder = savedOrder,
            savedCustomizations = savedCustomizations,
            onSaveLayout = { order, customs -> scope.launch { prefs.saveLayout(order, customs) } },
            onLogout = { scope.launch { prefs.setAutoLogin(false); isLoggedIn = false } },
            onRefresh = { scope.launch { fetchAllData(savedUrl, savedUser, savedPass, loadHistory = true) } },
            onToggleSwitch = { device ->
                scope.launch {
                    runCatching {
                        val api = DomoticzClient.create(savedUrl, savedUser, savedPass)
                        if (device.Type.contains("Scene", true) || device.Type.contains("Group", true)) {
                            api.switchScene(idx = device.idx, switchCmd = "Toggle")
                        } else {
                            api.switchLight(idx = device.idx, switchCmd = "Toggle")
                        }
                        delay(300)
                        fetchAllData(savedUrl, savedUser, savedPass)
                    }
                }
            },
            onSetLevel = { device, level ->
                scope.launch {
                    runCatching {
                        DomoticzClient.create(savedUrl, savedUser, savedPass)
                            .switchLight(idx = device.idx, switchCmd = "Set Level", level = level)
                        delay(300)
                        fetchAllData(savedUrl, savedUser, savedPass)
                    }
                }
            },
            onSetSetpoint = { device, temp ->
                scope.launch {
                    runCatching {
                        val api = DomoticzClient.create(savedUrl, savedUser, savedPass)
                        api.setSetpoint(idx = device.idx, setpoint = DomoticzClient.formatSetpoint(temp))
                        delay(350)
                        fetchAllData(savedUrl, savedUser, savedPass, loadHistory = true)
                    }
                }
            }
        )
    }
}
