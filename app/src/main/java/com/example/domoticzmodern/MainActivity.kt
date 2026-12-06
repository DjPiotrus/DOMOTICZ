package com.example.domoticzmodern

import android.Manifest
import android.app.Activity
import android.content.Context
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.util.Base64
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberPermissionState
import com.google.gson.Gson
import com.google.gson.annotations.SerializedName
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.GET
import retrofit2.http.Query
import java.text.SimpleDateFormat
import java.util.*
import java.util.concurrent.Executors
import kotlin.math.*

// ============================================================================
// PALETA KOLORÓW (Obsidian & Neon Glow)
// ============================================================================
val ObsidianBg = Color(0xFF090D16)
val GlassSurface = Color(0x14FFFFFF)
val GlassBorder = Color(0x26FFFFFF)
val NeonCyan = Color(0xFF38BDF8)
val NeonAmber = Color(0xFFF59E0B)
val NeonMagenta = Color(0xFFEC4899)
val NeonEmerald = Color(0xFF10B981)
val NeonRed = Color(0xFFEF4444)
val NeonViolet = Color(0xFF8B5CF6)

val TileColorOptions = listOf(
    "AUTO" to Color.Unspecified,
    "CYAN" to NeonCyan,
    "EMERALD" to NeonEmerald,
    "AMBER" to NeonAmber,
    "MAGENTA" to NeonMagenta,
    "RED" to NeonRed,
    "VIOLET" to NeonViolet
)

fun resolveCustomColor(key: String?, fallback: Color): Color {
    if (key == null || key == "AUTO") return fallback
    return TileColorOptions.firstOrNull { it.first == key }?.second ?: fallback
}

// ============================================================================
// MODEL KONFIGURACJI KAFELKA (TRYB EDYCJI)
// ============================================================================
data class TileConfig(
    val orderIndex: Int = 9999,
    val spanWide: Boolean = false,
    val colorKey: String = "AUTO",
    val hidden: Boolean = false
)

// ============================================================================
// API DOMOTICZ (Retrofit + Basic Auth + Bezpieczne mapowanie JSON)
// ============================================================================
data class DomoticzResponse(
    @SerializedName("status") val status: String?,
    @SerializedName("result") val result: List<DomoticzDevice>?
)

data class DomoticzPlansResponse(
    @SerializedName("status") val status: String?,
    @SerializedName("result") val result: List<DomoticzPlan>?
)

data class DomoticzPlan(
    @SerializedName("idx") val idx: String,
    @SerializedName("Name") val Name: String
)

data class DomoticzDevice(
    @SerializedName("idx") val idx: String,
    @SerializedName("Name") val Name: String,
    @SerializedName("Type") val Type: String,
    @SerializedName("SubType") val SubType: String?,
    @SerializedName("SwitchType") val SwitchType: String?,
    @SerializedName("Status") val Status: String?,
    @SerializedName("Data") val Data: String,
    @SerializedName("Level") val Level: Int?,
    @SerializedName("SetPoint") val SetPoint: String?,
    @SerializedName("PlanID") val PlanID: String?,
    @SerializedName("PlanIDs") val PlanIDs: List<Int>?,
    @SerializedName("Favorite") val Favorite: Int
)

interface DomoticzService {
    @GET("json.htm")
    suspend fun getDevices(
        @Query("type") type: String = "command",
        @Query("param") param: String = "getdevices",
        @Query("used") used: String = "true"
    ): DomoticzResponse

    @GET("json.htm")
    suspend fun getPlans(
        @Query("type") type: String = "command",
        @Query("param") param: String = "getplans",
        @Query("order") order: String = "name",
        @Query("used") used: String = "true"
    ): DomoticzPlansResponse

    @GET("json.htm")
    suspend fun switchLight(
        @Query("type") type: String = "command",
        @Query("param") param: String = "switchlight",
        @Query("idx") idx: String,
        @Query("switchcmd") switchCmd: String,
        @Query("level") level: Int? = null
    ): DomoticzResponse

    @GET("json.htm")
    suspend fun setSetpoint(
        @Query("type") type: String = "command",
        @Query("param") param: String = "setsetpoint",
        @Query("idx") idx: String,
        @Query("setpoint") setpoint: Float
    ): DomoticzResponse

    @GET("json.htm")
    suspend fun switchScene(
        @Query("type") type: String = "command",
        @Query("param") param: String = "switchscene",
        @Query("idx") idx: String,
        @Query("switchcmd") switchCmd: String = "Toggle"
    ): DomoticzResponse
}

object DomoticzClient {
    fun create(baseUrl: String, username: String, password: String): DomoticzService {
        val trimmed = baseUrl.trim()
        val withProtocol = if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) trimmed else "http://$trimmed"
        val cleanUrl = if (withProtocol.endsWith("/")) withProtocol else "$withProtocol/"

        val client = OkHttpClient.Builder().addInterceptor { chain ->
            val requestBuilder = chain.request().newBuilder()
            if (username.isNotEmpty() || password.isNotEmpty()) {
                val credentials = "$username:$password"
                val basicAuth = "Basic " + Base64.encodeToString(credentials.toByteArray(), Base64.NO_WRAP)
                requestBuilder.addHeader("Authorization", basicAuth)
            }
            chain.proceed(requestBuilder.build())
        }.build()

        return Retrofit.Builder()
            .baseUrl(cleanUrl)
            .client(client)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(DomoticzService::class.java)
    }
}

// ============================================================================
// ZAPIS USTAWIEŃ I UKŁADU KAFELKÓW (DataStore)
// ============================================================================
val Context.dataStore by preferencesDataStore(name = "domoticz_wallpanel")

class PreferencesManager(private val context: Context) {
    private val gson = Gson()

    companion object {
        val SERVER_URL = stringPreferencesKey("server_url")
        val USERNAME = stringPreferencesKey("username")
        val PASSWORD = stringPreferencesKey("password")
        val CAMERA_SENSITIVITY = intPreferencesKey("camera_sensitivity")
        val AUTO_LOGIN = booleanPreferencesKey("auto_login")
        val TILE_CONFIGS_JSON = stringPreferencesKey("tile_configs_json")
    }

    val serverUrl: Flow<String> = context.dataStore.data.map { it[SERVER_URL] ?: "http://192.168.1.100:8080" }
    val username: Flow<String> = context.dataStore.data.map { it[USERNAME] ?: "" }
    val password: Flow<String> = context.dataStore.data.map { it[PASSWORD] ?: "" }
    val cameraSensitivity: Flow<Int> = context.dataStore.data.map { it[CAMERA_SENSITIVITY] ?: 75 }
    val autoLogin: Flow<Boolean> = context.dataStore.data.map { it[AUTO_LOGIN] ?: false }

    val tileConfigs: Flow<Map<String, TileConfig>> = context.dataStore.data.map { prefs ->
        val json = prefs[TILE_CONFIGS_JSON]
        if (json.isNullOrBlank()) {
            emptyMap()
        } else {
            runCatching {
                val type = object : TypeToken<Map<String, TileConfig>>() {}.type
                gson.fromJson<Map<String, TileConfig>>(json, type) ?: emptyMap()
            }.getOrDefault(emptyMap())
        }
    }

    suspend fun saveCredentials(url: String, user: String, pass: String, sensitivity: Int) {
        context.dataStore.edit {
            it[SERVER_URL] = url
            it[USERNAME] = user
            it[PASSWORD] = pass
            it[CAMERA_SENSITIVITY] = sensitivity
            it[AUTO_LOGIN] = true
        }
    }

    suspend fun setAutoLogin(enabled: Boolean) {
        context.dataStore.edit { it[AUTO_LOGIN] = enabled }
    }

    suspend fun saveTileConfigs(configs: Map<String, TileConfig>) {
        val json = gson.toJson(configs)
        context.dataStore.edit { it[TILE_CONFIGS_JSON] = json }
    }
}

// ============================================================================
// WYBUDZANIE EKRANU I DETEKCJA RUCHU PRZEDNIĄ KAMERĄ
// ============================================================================
enum class MotionStatus {
    DISABLED,
    STANDBY,
    MOTION_DETECTED
}

fun wakeUpScreen(context: Context) {
    val activity = context as? Activity ?: return
    activity.runOnUiThread {
        val layoutParams = activity.window.attributes
        layoutParams.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
        activity.window.attributes = layoutParams
        activity.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    val powerManager = context.getSystemService(Context.POWER_SERVICE) as PowerManager
    if (!powerManager.isInteractive) {
        @Suppress("DEPRECATION")
        val wakeLock = powerManager.newWakeLock(
            PowerManager.SCREEN_BRIGHT_WAKE_LOCK or PowerManager.ACQUIRE_CAUSES_WAKEUP,
            "DomoticzWallpanel::MotionWakeLock"
        )
        wakeLock.acquire(5000L)
    }
}

fun dimScreen(context: Context) {
    val activity = context as? Activity ?: return
    activity.runOnUiThread {
        activity.window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val layoutParams = activity.window.attributes
        layoutParams.screenBrightness = 0.01f
        activity.window.attributes = layoutParams
    }
}

@OptIn(ExperimentalPermissionsApi::class)
@Composable
fun CameraMotionDetector(
    sensitivityPercent: Int = 75,
    inactivityTimeoutMs: Long = 60_000L,
    onStatusChange: (MotionStatus) -> Unit
) {
    val pixelThreshold = remember(sensitivityPercent) {
        (65 - (sensitivityPercent * 0.55f)).toInt().coerceIn(8, 60)
    }

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val cameraPermissionState = rememberPermissionState(Manifest.permission.CAMERA)

    var lastMotionTime by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var isAwake by remember { mutableStateOf(true) }

    LaunchedEffect(cameraPermissionState.status.isGranted) {
        if (!cameraPermissionState.status.isGranted) {
            onStatusChange(MotionStatus.DISABLED)
            cameraPermissionState.launchPermissionRequest()
        } else {
            onStatusChange(MotionStatus.STANDBY)
        }
    }

    LaunchedEffect(lastMotionTime, cameraPermissionState.status.isGranted) {
        if (!cameraPermissionState.status.isGranted) return@LaunchedEffect
        while (true) {
            delay(1000)
            val elapsed = System.currentTimeMillis() - lastMotionTime
            if (elapsed > 2000L) {
                onStatusChange(MotionStatus.STANDBY)
            }
            if (elapsed > inactivityTimeoutMs && isAwake) {
                isAwake = false
                dimScreen(context)
            }
        }
    }

    if (cameraPermissionState.status.isGranted) {
        DisposableEffect(lifecycleOwner, pixelThreshold) {
            val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
            val executor = Executors.newSingleThreadExecutor()
            var previousFrame: ByteArray? = null

            cameraProviderFuture.addListener({
                val cameraProvider = cameraProviderFuture.get()
                val imageAnalysis = ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()

                imageAnalysis.setAnalyzer(executor) { imageProxy ->
                    val buffer = imageProxy.planes[0].buffer
                    val currentFrame = ByteArray(buffer.remaining())
                    buffer.get(currentFrame)

                    previousFrame?.let { prev ->
                        if (prev.size == currentFrame.size) {
                            var diffSum = 0L
                            var sampledPixels = 0
                            for (i in currentFrame.indices step 32) {
                                val diff = abs((currentFrame[i].toInt() and 0xFF) - (prev[i].toInt() and 0xFF))
                                if (diff > pixelThreshold) diffSum++
                                sampledPixels++
                            }

                            if (sampledPixels > 0 && (diffSum.toFloat() / sampledPixels) > 0.05f) {
                                lastMotionTime = System.currentTimeMillis()
                                onStatusChange(MotionStatus.MOTION_DETECTED)
                                if (!isAwake) {
                                    isAwake = true
                                    wakeUpScreen(context)
                                }
                            }
                        }
                    }
                    previousFrame = currentFrame
                    imageProxy.close()
                }

                try {
                    cameraProvider.unbindAll()
                    cameraProvider.bindToLifecycle(
                        lifecycleOwner,
                        CameraSelector.DEFAULT_FRONT_CAMERA,
                        imageAnalysis
                    )
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }, ContextCompat.getMainExecutor(context))

            onDispose { executor.shutdown() }
        }
    }
}

// ============================================================================
// GŁÓWNA AKTYWNOŚĆ I NAWIGACJA
// ============================================================================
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
    val savedTileConfigs by prefs.tileConfigs.collectAsState(initial = emptyMap())

    var activeSensitivity by remember(savedSensitivity) { mutableIntStateOf(savedSensitivity) }
    var isLoggedIn by remember { mutableStateOf(false) }
    var devices by remember { mutableStateOf<List<DomoticzDevice>>(emptyList()) }
    var plans by remember { mutableStateOf<List<DomoticzPlan>>(emptyList()) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    suspend fun fetchAllData(url: String, user: String, pass: String): Boolean {
        return try {
            val api = DomoticzClient.create(url, user, pass)
            val devResponse = api.getDevices()
            val planResponse = runCatching { api.getPlans() }.getOrNull()

            if (devResponse.status == "OK" && devResponse.result != null) {
                devices = devResponse.result
                plans = planResponse?.result ?: emptyList()
                true
            } else {
                errorMsg = "Nieprawidłowa odpowiedź serwera Domoticz"
                false
            }
        } catch (e: Exception) {
            errorMsg = "Błąd połączenia: ${e.localizedMessage}"
            false
        }
    }

    LaunchedEffect(Unit) {
        val shouldAutoLogin = prefs.autoLogin.first()
        if (shouldAutoLogin) {
            val u = prefs.serverUrl.first()
            val usr = prefs.username.first()
            val p = prefs.password.first()
            activeSensitivity = prefs.cameraSensitivity.first()
            isLoading = true
            if (fetchAllData(u, usr, p)) {
                isLoggedIn = true
            }
            isLoading = false
        }
    }

    LaunchedEffect(isLoggedIn) {
        while (isLoggedIn) {
            delay(5000)
            fetchAllData(savedUrl, savedUser, savedPass)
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
                    if (fetchAllData(url, user, pass)) {
                        isLoggedIn = true
                    }
                    isLoading = false
                }
            },
            onDemoMode = { sens ->
                activeSensitivity = sens
                devices = listOf(
                    DomoticzDevice("1", "Lampa Salon", "Light/Switch", "Switch", "On/Off", "On", "On", 100, null, "1", listOf(1), 1),
                    DomoticzDevice("2", "Temperatura Salon", "Temp + Humidity", "THGN122", null, null, "22.4 °C, 48 %", null, null, "1", listOf(1), 1),
                    DomoticzDevice("3", "Rolety Taras", "Light/Switch", "Switch", "Blinds Percentage", "Open", "Set Level: 60 %", 60, null, "1", listOf(1), 1),
                    DomoticzDevice("4", "Ogrzewanie", "Thermostat", "SetPoint", null, null, "21.5", null, "21.5", "1", listOf(1), 1),
                    DomoticzDevice("5", "Światło Kuchnia", "Light/Switch", "Switch", "Dimmer", "Set Level: 75 %", "Set Level: 75 %", 75, null, "2", listOf(2), 1),
                    DomoticzDevice("6", "Licznik Energii", "Usage", "Electric", null, null, "1240 Watt", null, null, "2", listOf(2), 1)
                )
                plans = listOf(DomoticzPlan("1", "Salon"), DomoticzPlan("2", "Kuchnia"))
                isLoggedIn = true
            }
        )
    } else {
        DynamicWallpanelScreen(
            devices = devices,
            plans = plans,
            tileConfigs = savedTileConfigs,
            sensitivity = activeSensitivity,
            onSaveTileConfigs = { updatedConfigs ->
                scope.launch { prefs.saveTileConfigs(updatedConfigs) }
            },
            onLogout = {
                scope.launch {
                    prefs.setAutoLogin(false)
                    isLoggedIn = false
                }
            },
            onRefresh = {
                scope.launch { fetchAllData(savedUrl, savedUser, savedPass) }
            },
            onToggleSwitch = { device ->
                scope.launch {
                    runCatching {
                        val api = DomoticzClient.create(savedUrl, savedUser, savedPass)
                        if (device.Type.contains("Scene", ignoreCase = true) || device.Type.contains("Group", ignoreCase = true)) {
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
                        DomoticzClient.create(savedUrl, savedUser, savedPass)
                            .setSetpoint(idx = device.idx, setpoint = temp)
                        delay(300)
                        fetchAllData(savedUrl, savedUser, savedPass)
                    }
                }
            }
        )
    }
}

// ============================================================================
// EKRAN LOGOWANIA
// ============================================================================
@Composable
fun WallpanelLoginScreen(
    initialUrl: String,
    initialUser: String,
    initialPass: String,
    initialSensitivity: Int,
    isLoading: Boolean,
    error: String?,
    onLogin: (String, String, String, Int) -> Unit,
    onDemoMode: (Int) -> Unit
) {
    var url by remember(initialUrl) { mutableStateOf(initialUrl) }
    var user by remember(initialUser) { mutableStateOf(initialUser) }
    var pass by remember(initialPass) { mutableStateOf(initialPass) }
    var sensitivity by remember(initialSensitivity) { mutableFloatStateOf(initialSensitivity.toFloat()) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg),
        contentAlignment = Alignment.Center
    ) {
        GlassCard(modifier = Modifier.width(480.dp)) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.SpaceDashboard,
                    contentDescription = null,
                    tint = NeonCyan,
                    modifier = Modifier.size(44.dp)
                )
                Text("Domoticz Wallpanel", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Color.White)

                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text("Adres serwera (np. http://192.168.1.100:8080)") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    singleLine = true
                )
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = user,
                        onValueChange = { user = it },
                        label = { Text("Użytkownik") },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(16.dp),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = pass,
                        onValueChange = { pass = it },
                        label = { Text("Hasło") },
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(16.dp),
                        singleLine = true
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.White.copy(alpha = 0.05f))
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Rounded.Sensors, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(18.dp))
                            Text("Czułość wybudzania kamerą", fontSize = 13.sp, color = Color.White.copy(alpha = 0.85f))
                        }
                        Text("${sensitivity.toInt()}%", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = NeonCyan)
                    }
                    Slider(
                        value = sensitivity,
                        onValueChange = { sensitivity = it },
                        valueRange = 10f..100f,
                        colors = SliderDefaults.colors(
                            thumbColor = NeonCyan,
                            activeTrackColor = NeonCyan,
                            inactiveTrackColor = Color.White.copy(alpha = 0.2f)
                        )
                    )
                }

                if (error != null) {
                    Text(error, color = Color(0xFFF87171), fontSize = 12.sp)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = { onDemoMode(sensitivity.toInt()) },
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Text("Podgląd Demo")
                    }
                    Button(
                        onClick = { onLogin(url, user, pass, sensitivity.toInt()) },
                        enabled = !isLoading,
                        modifier = Modifier
                            .weight(1.4f)
                            .height(50.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = NeonCyan, contentColor = Color.Black)
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator(modifier = Modifier.size(22.dp), color = Color.Black)
                        } else {
                            Text("Połącz z Domoticz", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

// ============================================================================
// DYNAMICZNY DASHBOARD WALLPANEL Z WBUDOWANYM TRYBEM EDYCJI
// ============================================================================
@Composable
fun DynamicWallpanelScreen(
    devices: List<DomoticzDevice>,
    plans: List<DomoticzPlan>,
    tileConfigs: Map<String, TileConfig>,
    sensitivity: Int,
    onSaveTileConfigs: (Map<String, TileConfig>) -> Unit,
    onLogout: () -> Unit,
    onRefresh: () -> Unit,
    onToggleSwitch: (DomoticzDevice) -> Unit,
    onSetLevel: (DomoticzDevice, Int) -> Unit,
    onSetSetpoint: (DomoticzDevice, Float) -> Unit
) {
    var selectedCategory by remember { mutableStateOf("Ulubione") }
    var motionStatus by remember { mutableStateOf(MotionStatus.STANDBY) }
    var editingDevice by remember { mutableStateOf<DomoticzDevice?>(null) }
    var isEditMode by remember { mutableStateOf(false) }

    CameraMotionDetector(
        sensitivityPercent = sensitivity,
        onStatusChange = { motionStatus = it }
    )

    val categories = remember(plans) {
        val base = mutableListOf("Ulubione", "Wszystkie")
        if (plans.isNotEmpty()) {
            base.addAll(plans.map { it.Name })
        } else {
            base.addAll(listOf("Światła", "Czujniki", "Rolety", "Klimat"))
        }
        base
    }

    val filteredDevices = remember(devices, plans, selectedCategory, tileConfigs, isEditMode) {
        val rawList = when (selectedCategory) {
            "Ulubione" -> devices.filter { it.Favorite == 1 }.ifEmpty { devices }
            "Wszystkie" -> devices
            "Światła" -> devices.filter { it.Type.contains("Light", true) || it.Type.contains("Switch", true) }
            "Czujniki" -> devices.filter { it.Type.contains("Temp", true) || it.Type.contains("Humidity", true) || it.Type.contains("Usage", true) || it.Type.contains("General", true) }
            "Rolety" -> devices.filter { it.SwitchType?.contains("Blinds", true) == true }
            "Klimat" -> devices.filter { it.Type.contains("Thermostat", true) || it.Type.contains("Temp", true) }
            else -> {
                val plan = plans.firstOrNull { it.Name == selectedCategory }
                if (plan != null) {
                    val planIdInt = plan.idx.toIntOrNull()
                    devices.filter { dev ->
                        dev.PlanID == plan.idx || (planIdInt != null && dev.PlanIDs?.contains(planIdInt) == true)
                    }
                } else devices
            }
        }

        val visibleList = if (isEditMode) rawList else rawList.filter { tileConfigs[it.idx]?.hidden != true }

        visibleList.sortedWith(
            compareBy<DomoticzDevice> { tileConfigs[it.idx]?.orderIndex ?: 9999 }
                .thenBy { it.idx.toIntOrNull() ?: 9999 }
        )
    }

    fun moveTile(index: Int, direction: Int) {
        val targetIndex = index + direction
        if (targetIndex !in filteredDevices.indices) return

        val mutableOrdered = filteredDevices.toMutableList()
        val item = mutableOrdered.removeAt(index)
        mutableOrdered.add(targetIndex, item)

        val updatedMap = tileConfigs.toMutableMap()
        mutableOrdered.forEachIndexed { idxPos, dev ->
            val current = updatedMap[dev.idx] ?: TileConfig()
            updatedMap[dev.idx] = current.copy(orderIndex = idxPos)
        }
        onSaveTileConfigs(updatedMap)
    }

    fun toggleTileWidth(idx: String) {
        val updatedMap = tileConfigs.toMutableMap()
        val current = updatedMap[idx] ?: TileConfig()
        updatedMap[idx] = current.copy(spanWide = !current.spanWide)
        onSaveTileConfigs(updatedMap)
    }

    fun cycleTileColor(idx: String) {
        val updatedMap = tileConfigs.toMutableMap()
        val current = updatedMap[idx] ?: TileConfig()
        val currentIdx = TileColorOptions.indexOfFirst { it.first == current.colorKey }.coerceAtLeast(0)
        val nextKey = TileColorOptions[(currentIdx + 1) % TileColorOptions.size].first
        updatedMap[idx] = current.copy(colorKey = nextKey)
        onSaveTileConfigs(updatedMap)
    }

    fun toggleTileHidden(idx: String) {
        val updatedMap = tileConfigs.toMutableMap()
        val current = updatedMap[idx] ?: TileConfig()
        updatedMap[idx] = current.copy(hidden = !current.hidden)
        onSaveTileConfigs(updatedMap)
    }

    val powerDevice = remember(devices) {
        devices.firstOrNull { it.Type.contains("Usage", true) || it.Data.contains("Watt", true) || it.Data.contains("kW", true) }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
            .background(
                Brush.radialGradient(
                    colors = listOf(NeonCyan.copy(alpha = 0.08f), Color.Transparent),
                    center = Offset(200f, 200f),
                    radius = 900f
                )
            )
            .padding(20.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            LeftSidebar(
                modifier = Modifier
                    .weight(0.26f)
                    .fillMaxHeight(),
                categories = categories,
                selectedCategory = selectedCategory,
                motionStatus = motionStatus,
                powerValue = powerDevice?.Data ?: "${devices.size} urz.",
                powerLabel = powerDevice?.Name ?: "Wykryto",
                onSelectCategory = { selectedCategory = it },
                onLogout = onLogout
            )

            Column(
                modifier = Modifier
                    .weight(0.74f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (isEditMode) NeonAmber.copy(alpha = 0.14f) else Color.Transparent)
                        .padding(horizontal = if (isEditMode) 12.dp else 0.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = if (isEditMode) "Tryb edycji układu • $selectedCategory" else "$selectedCategory (${filteredDevices.size})",
                            fontSize = 19.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isEditMode) NeonAmber else Color.White
                        )
                        if (isEditMode) {
                            Text(
                                text = "Zmieniaj kolejność (◀ ▶), rozmiar (1x1/2x1), kolor lub ukrywaj kafelki",
                                fontSize = 11.sp,
                                color = Color.White.copy(alpha = 0.7f)
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (isEditMode) {
                            TextButton(onClick = { onSaveTileConfigs(emptyMap()) }) {
                                Text("Resetuj", color = NeonRed, fontSize = 12.sp)
                            }
                        }
                        IconButton(
                            onClick = { isEditMode = !isEditMode },
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (isEditMode) NeonAmber else GlassSurface)
                        ) {
                            Icon(
                                imageVector = if (isEditMode) Icons.Rounded.Check else Icons.Rounded.Edit,
                                contentDescription = "Edytuj układ",
                                tint = if (isEditMode) Color.Black else NeonCyan
                            )
                        }
                        IconButton(onClick = onRefresh) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Odśwież", tint = NeonCyan)
                        }
                    }
                }

                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 190.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    itemsIndexed(
                        items = filteredDevices,
                        key = { _, dev -> dev.idx },
                        span = { _, dev ->
                            val isWide = tileConfigs[dev.idx]?.spanWide == true
                            GridItemSpan(if (isWide) 2 else 1)
                        }
                    ) { index, device ->
                        val cfg = tileConfigs[device.idx] ?: TileConfig()
                        SmartDeviceTile(
                            device = device,
                            config = cfg,
                            isEditMode = isEditMode,
                            canMoveLeft = index > 0,
                            canMoveRight = index < filteredDevices.lastIndex,
                            onMoveLeft = { moveTile(index, -1) },
                            onMoveRight = { moveTile(index, 1) },
                            onToggleSize = { toggleTileWidth(device.idx) },
                            onCycleColor = { cycleTileColor(device.idx) },
                            onToggleHidden = { toggleTileHidden(device.idx) },
                            onClick = {
                                if (isEditMode) return@SmartDeviceTile
                                val isSwitchable = device.Type.contains("Light", true) ||
                                        device.Type.contains("Switch", true) ||
                                        device.Type.contains("Scene", true) ||
                                        device.Type.contains("Group", true)
                                val hasSlider = device.SwitchType?.contains("Dimmer", true) == true ||
                                        device.SwitchType?.contains("Blinds", true) == true
                                val isThermostat = device.Type.contains("Thermostat", true)

                                when {
                                    isThermostat || hasSlider -> editingDevice = device
                                    isSwitchable -> onToggleSwitch(device)
                                }
                            },
                            onLongClick = {
                                editingDevice = device
                            }
                        )
                    }
                }
            }
        }

        editingDevice?.let { dev ->
            DeviceControlDialog(
                device = dev,
                onDismiss = { editingDevice = null },
                onToggle = {
                    onToggleSwitch(dev)
                    editingDevice = null
                },
                onSetLevel = { lvl ->
                    onSetLevel(dev, lvl)
                    editingDevice = null
                },
                onSetSetpoint = { temp ->
                    onSetSetpoint(dev, temp)
                    editingDevice = null
                }
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SmartDeviceTile(
    device: DomoticzDevice,
    config: TileConfig,
    isEditMode: Boolean,
    canMoveLeft: Boolean,
    canMoveRight: Boolean,
    onMoveLeft: () -> Unit,
    onMoveRight: () -> Unit,
    onToggleSize: () -> Unit,
    onCycleColor: () -> Unit,
    onToggleHidden: () -> Unit,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val isOn = device.Status?.equals("On", ignoreCase = true) == true ||
            device.Status?.startsWith("Set Level", ignoreCase = true) == true ||
            device.Data.equals("On", ignoreCase = true)

    val (icon, defaultColor) = remember(device.Type, device.SubType, device.SwitchType) {
        when {
            device.Type.contains("Thermostat", true) -> Icons.Rounded.Thermostat to NeonMagenta
            device.Type.contains("Temp", true) -> Icons.Rounded.DeviceThermostat to NeonAmber
            device.Type.contains("Humidity", true) -> Icons.Rounded.WaterDrop to NeonCyan
            device.Type.contains("Usage", true) || device.Data.contains("Watt", true) -> Icons.Rounded.Bolt to NeonAmber
            device.SwitchType?.contains("Blinds", true) == true -> Icons.Rounded.RollerShades to NeonCyan
            device.Type.contains("Scene", true) || device.Type.contains("Group", true) -> Icons.Rounded.AutoAwesome to NeonMagenta
            device.Type.contains("Light", true) || device.Type.contains("Switch", true) -> Icons.Rounded.Lightbulb to NeonEmerald
            else -> Icons.Rounded.Sensors to NeonCyan
        }
    }

    val accentColor = resolveCustomColor(config.colorKey, defaultColor)

    val displayValue = remember(device) {
        when {
            device.Type.contains("Thermostat", true) -> "${device.SetPoint ?: device.Data}°C"
            device.Status != null && (device.Type.contains("Light", true) || device.Type.contains("Switch", true)) -> device.Status
            else -> device.Data
        }
    }

    GlassCard(
        modifier = Modifier
            .height(if (isEditMode) 155.dp else 135.dp)
            .alpha(if (config.hidden && isEditMode) 0.42f else 1f)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            ),
        glowBrush = if (isOn || config.colorKey != "AUTO") Brush.verticalGradient(
            listOf(accentColor.copy(alpha = if (isOn) 0.24f else 0.12f), Color.Transparent)
        ) else null,
        borderColor = when {
            isEditMode -> NeonAmber.copy(alpha = 0.65f)
            isOn -> accentColor.copy(alpha = 0.55f)
            config.colorKey != "AUTO" -> accentColor.copy(alpha = 0.35f)
            else -> GlassBorder
        }
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            if (isEditMode) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        SmallEditIconBtn(Icons.Rounded.ChevronLeft, enabled = canMoveLeft, onClick = onMoveLeft)
                        SmallEditIconBtn(Icons.Rounded.ChevronRight, enabled = canMoveRight, onClick = onMoveRight)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color.White.copy(alpha = 0.12f))
                                .clickable { onToggleSize() }
                                .padding(horizontal = 6.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = if (config.spanWide) "2x1" else "1x1",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = NeonCyan
                            )
                        }
                        SmallEditIconBtn(Icons.Rounded.Palette, tint = accentColor, onClick = onCycleColor)
                        SmallEditIconBtn(
                            icon = if (config.hidden) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            tint = if (config.hidden) NeonRed else Color.White,
                            onClick = onToggleHidden
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(if (isOn) accentColor.copy(alpha = 0.25f) else Color.White.copy(alpha = 0.08f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = if (isOn || config.colorKey != "AUTO") accentColor else Color.White.copy(alpha = 0.75f)
                        )
                    }
                    Text(
                        text = "#${device.idx}",
                        fontSize = 11.sp,
                        color = Color.White.copy(alpha = 0.35f)
                    )
                }
            }

            Column {
                Text(
                    text = displayValue,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isOn || config.colorKey != "AUTO") accentColor else Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = device.Name,
                    fontSize = 13.sp,
                    color = Color.White.copy(alpha = 0.75f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun SmallEditIconBtn(
    icon: ImageVector,
    tint: Color = Color.White,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(26.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = if (enabled) 0.12f else 0.03f))
            .clickable(enabled = enabled) { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (enabled) tint else Color.White.copy(alpha = 0.2f),
            modifier = Modifier.size(16.dp)
        )
    }
}

@Composable
fun DeviceControlDialog(
    device: DomoticzDevice,
    onDismiss: () -> Unit,
    onToggle: () -> Unit,
    onSetLevel: (Int) -> Unit,
    onSetSetpoint: (Float) -> Unit
) {
    val isThermostat = device.Type.contains("Thermostat", true)
    var sliderLevel by remember { mutableFloatStateOf((device.Level ?: 50).toFloat()) }
    var targetTemp by remember {
        mutableFloatStateOf((device.SetPoint ?: device.Data).toFloatOrNull() ?: 21.5f)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF131B2E),
        title = { Text(device.Name, color = Color.White, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text("Typ: ${device.Type} (${device.SwitchType ?: device.SubType ?: "-"})", color = Color.White.copy(alpha = 0.6f), fontSize = 12.sp)

                if (isThermostat) {
                    Text("Temperatura zadana: ${String.format(Locale.US, "%.1f°C", targetTemp)}", color = NeonCyan, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Slider(
                        value = targetTemp,
                        onValueChange = { targetTemp = (it * 2).roundToInt() / 2f },
                        valueRange = 10f..30f
                    )
                } else {
                    Text("Poziom: ${sliderLevel.toInt()}%", color = NeonCyan, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Slider(
                        value = sliderLevel,
                        onValueChange = { sliderLevel = it },
                        valueRange = 0f..100f
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (isThermostat) onSetSetpoint(targetTemp)
                    else onSetLevel(sliderLevel.toInt())
                },
                colors = ButtonDefaults.buttonColors(containerColor = NeonCyan, contentColor = Color.Black)
            ) {
                Text("Zastosuj", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!isThermostat) {
                    TextButton(onClick = onToggle) {
                        Text("Przełącz On/Off", color = NeonAmber)
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text("Zamknij", color = Color.White.copy(alpha = 0.7f))
                }
            }
        }
    )
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    glowBrush: Brush? = null,
    borderColor: Color = GlassBorder,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(24.dp))
            .background(GlassSurface)
            .then(if (glowBrush != null) Modifier.background(glowBrush) else Modifier)
            .border(1.dp, borderColor, RoundedCornerShape(24.dp))
            .padding(16.dp),
        content = content
    )
}

@Composable
fun MotionStatusBadge(status: MotionStatus) {
    val badgeColor = when (status) {
        MotionStatus.MOTION_DETECTED -> NeonEmerald
        MotionStatus.STANDBY -> NeonAmber
        MotionStatus.DISABLED -> Color.White.copy(alpha = 0.3f)
    }
    val label = when (status) {
        MotionStatus.MOTION_DETECTED -> "Ruch"
        MotionStatus.STANDBY -> "Czuwanie"
        MotionStatus.DISABLED -> "Kamera wył."
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .padding(top = 6.dp)
            .clip(CircleShape)
            .background(badgeColor.copy(alpha = 0.14f))
            .border(1.dp, badgeColor.copy(alpha = 0.4f), CircleShape)
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(badgeColor)
        )
        Text(
            text = label,
            fontSize = 11.sp,
            color = badgeColor,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
fun LeftSidebar(
    modifier: Modifier = Modifier,
    categories: List<String>,
    selectedCategory: String,
    motionStatus: MotionStatus,
    powerValue: String,
    powerLabel: String,
    onSelectCategory: (String) -> Unit,
    onLogout: () -> Unit
) {
    var timeText by remember { mutableStateOf("20:13") }
    var dateText by remember { mutableStateOf("Sobota, 5 Gru") }

    LaunchedEffect(Unit) {
        val timeFormat = SimpleDateFormat("HH:mm", Locale("pl", "PL"))
        val dateFormat = SimpleDateFormat("EEEE, d MMM", Locale("pl", "PL"))
        while (true) {
            val now = Date()
            timeText = timeFormat.format(now)
            dateText = dateFormat.format(now).replaceFirstChar { it.uppercase() }
            delay(10_000)
        }
    }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.SpaceBetween,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = timeText,
                fontSize = 48.sp,
                fontWeight = FontWeight.Light,
                color = Color.White,
                letterSpacing = (-1).sp,
                modifier = Modifier.clickable { onLogout() }
            )
            Text(
                text = dateText,
                fontSize = 13.sp,
                color = Color.White.copy(alpha = 0.6f)
            )
            MotionStatusBadge(status = motionStatus)
        }

        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(140.dp)) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val stroke = 9.dp.toPx()
                drawArc(
                    color = Color.White.copy(alpha = 0.08f),
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    style = Stroke(width = stroke)
                )
                drawArc(
                    brush = Brush.sweepGradient(listOf(NeonCyan, NeonAmber, NeonCyan)),
                    startAngle = -90f,
                    sweepAngle = 240f,
                    useCenter = false,
                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(powerLabel, fontSize = 11.sp, color = NeonAmber, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(powerValue, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1)
                Text("Domoticz", fontSize = 11.sp, color = NeonCyan)
            }
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 180.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(categories) { category ->
                val isSelected = category == selectedCategory
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(40.dp)
                        .clip(CircleShape)
                        .background(if (isSelected) NeonCyan.copy(alpha = 0.18f) else GlassSurface)
                        .border(1.dp, if (isSelected) NeonCyan else GlassBorder, CircleShape)
                        .clickable { onSelectCategory(category) }
                ) {
                    Text(
                        text = category,
                        color = if (isSelected) Color.White else Color.White.copy(alpha = 0.65f),
                        fontSize = 13.sp,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
