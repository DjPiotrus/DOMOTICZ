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
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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
                    background = DeepObsidian,
                    surface = GraphiteCardBg,
                    primary = ElectricCyan
                )
            ) {
                Surface(modifier = Modifier.fillMaxSize(), color = DeepObsidian) {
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
    val savedPages by prefs.pageNames.collectAsState(initial = listOf("Ekran 1", "Ekran 2", "Ekran 3"))

    val apiClient = remember(savedUrl, savedUser, savedPass) {
        runCatching { DomoticzClient.create(savedUrl, savedUser, savedPass) }.getOrNull()
    }

    var activeSensitivity by remember(savedSensitivity) { mutableIntStateOf(savedSensitivity) }
    var isLoggedIn by remember { mutableStateOf(false) }
    var devices by remember { mutableStateOf<List<DomoticzDevice>>(emptyList()) }
    var historyMap by remember { mutableStateOf<Map<String, List<Float>>>(emptyMap()) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    suspend fun fetchAllData(client: DomoticzService?, loadHistory: Boolean = false): Boolean {
        if (client == null) {
            errorMsg = "Nieprawidłowy adres serwera"
            return false
        }
        return try {
            val devResponse = withContext(Dispatchers.IO) { client.getDevices() }

            if (devResponse.status == "OK" && devResponse.result != null) {
                val cleanDevices = devResponse.result.filterNot { it.isBlinds() }
                devices = cleanDevices

                if (loadHistory || historyMap.isEmpty()) {
                    scope.launch(Dispatchers.IO) {
                        val targets = cleanDevices.filter { it.hasHistoryGraph() }.take(20)
                        val results: List<Pair<String, List<Float>>> = targets.map { dev ->
                            async<Pair<String, List<Float>>?> {
                                val pts = DomoticzClient.fetchHistoryPoints(client, dev)
                                if (pts.size >= 2) Pair(dev.idx, pts) else null
                            }
                        }.awaitAll().filterNotNull()

                        if (results.isNotEmpty()) {
                            withContext(Dispatchers.Main) {
                                historyMap = historyMap + results.toMap()
                            }
                        }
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
                val initClient = DomoticzClient.create(u, usr, p)
                if (fetchAllData(initClient, loadHistory = true)) {
                    isLoggedIn = true
                }
                isLoading = false
            }
        }.onFailure {
            isLoading = false
            errorMsg = "Błąd odczytu ustawień: ${it.localizedMessage}"
        }
    }

    LaunchedEffect(isLoggedIn, apiClient) {
        var counter = 0
        while (isLoggedIn && apiClient != null) {
            delay(5000)
            counter++
            fetchAllData(apiClient, loadHistory = (counter % 12 == 0))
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
                    val loginClient = runCatching { DomoticzClient.create(url, user, pass) }.getOrNull()
                    if (fetchAllData(loginClient, loadHistory = true)) {
                        isLoggedIn = true
                    }
                    isLoading = false
                }
            }
        )
    } else {
        DynamicWallpanelScreen(
            devices = devices,
            historyMap = historyMap,
            sensitivity = activeSensitivity,
            savedOrder = savedOrder,
            savedCustomizations = savedCustomizations,
            savedPages = savedPages,
            onSaveLayout = { order, customs, pages ->
                scope.launch { prefs.saveLayout(order, customs, pages) }
            },
            onLogout = { scope.launch { prefs.setAutoLogin(false); isLoggedIn = false } },
            onRefresh = { scope.launch { fetchAllData(apiClient, loadHistory = true) } },
            onToggleSwitch = { device ->
                val currentlyOn = device.Status?.equals("On", true) == true ||
                        device.Status?.startsWith("Set Level", true) == true
                val nextStatus = if (currentlyOn) "Off" else "On"
                devices = devices.map { if (it.idx == device.idx) it.copy(Status = nextStatus, Data = nextStatus) else it }

                scope.launch(Dispatchers.IO) {
                    runCatching {
                        val client = apiClient ?: return@runCatching
                        if (device.Type.contains("Scene", true) || device.Type.contains("Group", true)) {
                            client.switchScene(idx = device.idx, switchCmd = "Toggle")
                        } else {
                            client.switchLight(idx = device.idx, switchCmd = "Toggle")
                        }
                        delay(250)
                        fetchAllData(client)
                    }
                }
            },
            onSetLevel = { device, level ->
                val nextStatus = if (level > 0) "Set Level: $level %" else "Off"
                devices = devices.map { if (it.idx == device.idx) it.copy(Status = nextStatus, Level = level) else it }

                scope.launch(Dispatchers.IO) {
                    runCatching {
                        val client = apiClient ?: return@runCatching
                        client.switchLight(idx = device.idx, switchCmd = "Set Level", level = level)
                        delay(250)
                        fetchAllData(client)
                    }
                }
            },
            onSetSetpoint = { device, temp ->
                val formatted = DomoticzClient.formatSetpoint(temp)
                devices = devices.map { if (it.idx == device.idx) it.copy(SetPoint = formatted, Data = formatted) else it }

                scope.launch(Dispatchers.IO) {
                    runCatching {
                        val client = apiClient ?: return@runCatching
                        client.setSetpoint(idx = device.idx, setpoint = formatted)
                        delay(300)
                        fetchAllData(client, loadHistory = true)
                    }
                }
            }
        )
    }
}
