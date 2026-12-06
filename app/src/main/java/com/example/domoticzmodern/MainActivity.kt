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
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberPermissionState
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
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

// ============================================================================
// API DOMOTICZ (Retrofit + Basic Auth)
// ============================================================================
data class DomoticzResponse(
    val status: String,
    val result: List<DomoticzDevice>?
)

data class DomoticzDevice(
    val idx: String,
    val Name: String,
    val Type: String,
    val SubType: String,
    val Status: String?,
    val Data: String,
    val Level: Int?,
    val Favorite: Int
)

interface DomoticzService {
    @GET("json.htm")
    suspend fun getDevices(
        @Query("type") type: String = "command",
        @Query("param") param: String = "getdevices",
        @Query("used") used: String = "true"
    ): DomoticzResponse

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
        @Query("switchcmd") switchCmd: String = "On"
    ): DomoticzResponse
}

object DomoticzClient {
    fun create(baseUrl: String, username: String, password: String): DomoticzService {
        val cleanUrl = if (baseUrl.endsWith("/")) baseUrl else "$baseUrl/"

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
// ZAPIS USTAWIEŃ (DataStore)
// ============================================================================
val Context.dataStore by preferencesDataStore(name = "domoticz_wallpanel")

class PreferencesManager(private val context: Context) {
    companion object {
        val SERVER_URL = stringPreferencesKey("server_url")
        val USERNAME = stringPreferencesKey("username")
        val PASSWORD = stringPreferencesKey("password")
        val CAMERA_SENSITIVITY = intPreferencesKey("camera_sensitivity")
    }

    val serverUrl: Flow<String> = context.dataStore.data.map { it[SERVER_URL] ?: "http://192.168.1.100:8080" }
    val username: Flow<String> = context.dataStore.data.map { it[USERNAME] ?: "" }
    val password: Flow<String> = context.dataStore.data.map { it[PASSWORD] ?: "" }
    val cameraSensitivity: Flow<Int> = context.dataStore.data.map { it[CAMERA_SENSITIVITY] ?: 75 }

    suspend fun saveCredentials(url: String, user: String, pass: String, sensitivity: Int) {
        context.dataStore.edit {
            it[SERVER_URL] = url
            it[USERNAME] = user
            it[PASSWORD] = pass
            it[CAMERA_SENSITIVITY] = sensitivity
        }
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

    var activeSensitivity by remember(savedSensitivity) { mutableIntStateOf(savedSensitivity) }
    var isLoggedIn by remember { mutableStateOf(false) }
    var devices by remember { mutableStateOf<List<DomoticzDevice>>(emptyList()) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    fun connectAndFetch(url: String, user: String, pass: String) {
        scope.launch {
            isLoading = true
            errorMsg = null
            try {
                val api = DomoticzClient.create(url, user, pass)
                val response = api.getDevices()
                if (response.status == "OK" && response.result != null) {
                    devices = response.result
                    isLoggedIn = true
                } else {
                    errorMsg = "Nieprawidłowa odpowiedź serwera Domoticz"
                }
            } catch (e: Exception) {
                errorMsg = "Błąd połączenia: ${e.localizedMessage}"
            } finally {
                isLoading = false
            }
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
                    prefs.saveCredentials(url, user, pass, sens)
                    connectAndFetch(url, user, pass)
                }
            },
            onDemoMode = { sens ->
                activeSensitivity = sens
                isLoggedIn = true
            }
        )
    } else {
        FuturisticWallpanelScreen(
            devices = devices,
            sensitivity = activeSensitivity,
            onLogout = { isLoggedIn = false },
            onSetThermostat = { temp ->
                scope.launch {
                    val thermostat = devices.firstOrNull { it.Type.contains("Thermostat", ignoreCase = true) }
                    if (thermostat != null) {
                        runCatching {
                            DomoticzClient.create(savedUrl, savedUser, savedPass)
                                .setSetpoint(idx = thermostat.idx, setpoint = temp)
                        }
                    }
                }
            },
            onSetDimmer = { level ->
                scope.launch {
                    val dimmer = devices.firstOrNull { it.SubType.contains("Switch", ignoreCase = true) || it.Type.contains("Light", ignoreCase = true) }
                    if (dimmer != null) {
                        runCatching {
                            DomoticzClient.create(savedUrl, savedUser, savedPass)
                                .switchLight(idx = dimmer.idx, switchCmd = "Set Level", level = level)
                        }
                    }
                }
            },
            onSetBlinds = { level ->
                scope.launch {
                    val blinds = devices.firstOrNull { it.SubType.contains("Blinds", ignoreCase = true) }
                    if (blinds != null) {
                        runCatching {
                            DomoticzClient.create(savedUrl, savedUser, savedPass)
                                .switchLight(idx = blinds.idx, switchCmd = "Set Level", level = level)
                        }
                    }
                }
            },
            onTriggerScene = {
                scope.launch {
                    runCatching {
                        DomoticzClient.create(savedUrl, savedUser, savedPass)
                            .switchScene(idx = "1", switchCmd = "On")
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
// FUTURYSTYCZNY DASHBOARD WALLPANEL (BENTO GRID + GLASSMORPHISM)
// ============================================================================
@Composable
fun FuturisticWallpanelScreen(
    devices: List<DomoticzDevice>,
    sensitivity: Int,
    onLogout: () -> Unit,
    onSetThermostat: (Float) -> Unit,
    onSetDimmer: (Int) -> Unit,
    onSetBlinds: (Int) -> Unit,
    onTriggerScene: () -> Unit
) {
    var selectedRoom by remember { mutableStateOf("Salon") }
    var targetTemp by remember { mutableFloatStateOf(22.0f) }
    var lightLevel by remember { mutableFloatStateOf(0.75f) }
    var blindsLevel by remember { mutableFloatStateOf(0.40f) }
    var isMovieSceneActive by remember { mutableStateOf(true) }
    var motionStatus by remember { mutableStateOf(MotionStatus.STANDBY) }

    CameraMotionDetector(
        sensitivityPercent = sensitivity,
        onStatusChange = { motionStatus = it }
    )

    val currentTempText = remember(devices) {
        devices.firstOrNull { it.Type.contains("Temp", ignoreCase = true) }?.Data ?: "22.4°C"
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
                selectedRoom = selectedRoom,
                motionStatus = motionStatus,
                onSelectRoom = { selectedRoom = it },
                onLogout = onLogout
            )

            Column(
                modifier = Modifier
                    .weight(0.74f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    SceneGlowCard(
                        modifier = Modifier
                            .weight(1.15f)
                            .fillMaxHeight(),
                        title = "Wieczór Filmowy",
                        subtitle = "Scena oświetleniowa • $selectedRoom",
                        isActive = isMovieSceneActive,
                        onToggle = {
                            isMovieSceneActive = !isMovieSceneActive
                            onTriggerScene()
                        }
                    )

                    ThermostatDialCard(
                        modifier = Modifier
                            .weight(0.85f)
                            .fillMaxHeight(),
                        temperature = targetTemp,
                        onTemperatureChange = {
                            targetTemp = it
                            onSetThermostat(it)
                        }
                    )
                }

                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    QuickToggleCard(
                        modifier = Modifier
                            .weight(0.55f)
                            .fillMaxHeight(),
                        title = "Oświetlenie",
                        status = if (lightLevel > 0) "${(lightLevel * 100).toInt()}%" else "Wył.",
                        icon = Icons.Rounded.Lightbulb,
                        accentColor = NeonAmber,
                        isActive = lightLevel > 0,
                        onClick = {
                            lightLevel = if (lightLevel > 0) 0f else 0.8f
                            onSetDimmer((lightLevel * 100).toInt())
                        }
                    )

                    QuickToggleCard(
                        modifier = Modifier
                            .weight(0.55f)
                            .fillMaxHeight(),
                        title = "Rolety",
                        status = "${(blindsLevel * 100).toInt()}%",
                        icon = Icons.Rounded.RollerShades,
                        accentColor = NeonCyan,
                        isActive = blindsLevel > 0,
                        onClick = {
                            blindsLevel = if (blindsLevel > 0) 0f else 1f
                            onSetBlinds((blindsLevel * 100).toInt())
                        }
                    )

                    VerticalSlidersCard(
                        modifier = Modifier
                            .weight(0.75f)
                            .fillMaxHeight(),
                        lightValue = lightLevel,
                        onLightChange = {
                            lightLevel = it
                            onSetDimmer((it * 100).toInt())
                        },
                        blindsValue = blindsLevel,
                        onBlindsChange = {
                            blindsLevel = it
                            onSetBlinds((it * 100).toInt())
                        }
                    )

                    Column(
                        modifier = Modifier
                            .weight(0.75f)
                            .fillMaxHeight(),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        SparklineCard(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            title = "Temperatura",
                            value = currentTempText,
                            lineColor = NeonAmber,
                            points = listOf(21.2f, 21.5f, 21.4f, 21.9f, 22.3f, 22.1f, 22.4f)
                        )
                        SparklineCard(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            title = "Jakość powietrza",
                            value = "14 AQI",
                            lineColor = NeonEmerald,
                            points = listOf(18f, 16f, 22f, 15f, 14f, 13f, 14f)
                        )
                    }
                }
            }
        }
    }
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
            .clip(RoundedCornerShape(26.dp))
            .background(GlassSurface)
            .then(if (glowBrush != null) Modifier.background(glowBrush) else Modifier)
            .border(1.dp, borderColor, RoundedCornerShape(26.dp))
            .padding(18.dp),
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
    selectedRoom: String,
    motionStatus: MotionStatus,
    onSelectRoom: (String) -> Unit,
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
                fontSize = 54.sp,
                fontWeight = FontWeight.Light,
                color = Color.White,
                letterSpacing = (-1).sp,
                modifier = Modifier.clickable { onLogout() }
            )
            Text(
                text = dateText,
                fontSize = 14.sp,
                color = Color.White.copy(alpha = 0.6f)
            )
            MotionStatusBadge(status = motionStatus)
        }

        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(165.dp)) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val stroke = 10.dp.toPx()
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
                Text("Solar", fontSize = 12.sp, color = NeonAmber)
                Text("1.2 kW", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Color.White)
                Text("Dom", fontSize = 12.sp, color = NeonCyan)
            }
        }

        val rooms = listOf("Salon", "Kuchnia", "Ogród", "Alarm")
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            rooms.chunked(2).forEach { rowRooms ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    rowRooms.forEach { room ->
                        val isSelected = room == selectedRoom
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp)
                                .clip(CircleShape)
                                .background(if (isSelected) NeonCyan.copy(alpha = 0.18f) else GlassSurface)
                                .border(
                                    1.dp,
                                    if (isSelected) NeonCyan else GlassBorder,
                                    CircleShape
                                )
                                .clickable { onSelectRoom(room) }
                        ) {
                            Text(
                                text = room,
                                color = if (isSelected) Color.White else Color.White.copy(alpha = 0.65f),
                                fontSize = 13.sp,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SceneGlowCard(
    modifier: Modifier = Modifier,
    title: String,
    subtitle: String,
    isActive: Boolean,
    onToggle: () -> Unit
) {
    val activeGradient = Brush.linearGradient(
        colors = listOf(
            NeonAmber.copy(alpha = if (isActive) 0.55f else 0.1f),
            NeonMagenta.copy(alpha = if (isActive) 0.45f else 0.08f),
            Color.Transparent
        )
    )

    GlassCard(
        modifier = modifier.clickable { onToggle() },
        glowBrush = activeGradient,
        borderColor = if (isActive) NeonAmber.copy(alpha = 0.5f) else GlassBorder
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                Icon(
                    imageVector = Icons.Rounded.MovieFilter,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.85f),
                    modifier = Modifier.size(22.dp)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Column {
                    Text(title, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
                    Text(subtitle, fontSize = 13.sp, color = Color.White.copy(alpha = 0.75f))
                }
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.2f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isActive) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        tint = Color.White
                    )
                }
            }
        }
    }
}

@Composable
fun ThermostatDialCard(
    modifier: Modifier = Modifier,
    temperature: Float,
    onTemperatureChange: (Float) -> Unit
) {
    val minTemp = 16f
    val maxTemp = 28f
    val progress = ((temperature - minTemp) / (maxTemp - minTemp)).coerceIn(0f, 1f)

    GlassCard(modifier = modifier) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectDragGestures { change, _ ->
                        val center = Offset(size.width / 2f, size.height / 2f)
                        val touch = change.position
                        val angle = Math.toDegrees(
                            atan2((touch.y - center.y).toDouble(), (touch.x - center.x).toDouble())
                        ).toFloat()
                        val normalizedAngle = (angle + 225f + 360f) % 360f
                        if (normalizedAngle <= 270f) {
                            val newTemp = minTemp + (normalizedAngle / 270f) * (maxTemp - minTemp)
                            onTemperatureChange((newTemp * 2).roundToInt() / 2f)
                        }
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.size(160.dp)) {
                val stroke = 11.dp.toPx()
                drawArc(
                    color = Color.White.copy(alpha = 0.1f),
                    startAngle = 135f,
                    sweepAngle = 270f,
                    useCenter = false,
                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                )
                drawArc(
                    brush = Brush.horizontalGradient(listOf(NeonCyan, NeonAmber)),
                    startAngle = 135f,
                    sweepAngle = 270f * progress,
                    useCenter = false,
                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                )
                val endAngleRad = Math.toRadians((135f + 270f * progress).toDouble())
                val radius = size.minDimension / 2f
                val knobX = center.x + radius * cos(endAngleRad).toFloat()
                val knobY = center.y + radius * sin(endAngleRad).toFloat()
                drawCircle(color = Color.White, radius = 7.dp.toPx(), center = Offset(knobX, knobY))
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = String.format(Locale.US, "%.1f°C", temperature),
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Text("Termostat", fontSize = 12.sp, color = Color.White.copy(alpha = 0.6f))
            }
        }
    }
}

@Composable
fun QuickToggleCard(
    modifier: Modifier = Modifier,
    title: String,
    status: String,
    icon: ImageVector,
    accentColor: Color,
    isActive: Boolean,
    onClick: () -> Unit
) {
    GlassCard(
        modifier = modifier.clickable { onClick() },
        glowBrush = if (isActive) Brush.verticalGradient(
            listOf(accentColor.copy(alpha = 0.22f), Color.Transparent)
        ) else null,
        borderColor = if (isActive) accentColor.copy(alpha = 0.45f) else GlassBorder
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(if (isActive) accentColor.copy(alpha = 0.25f) else Color.White.copy(alpha = 0.08f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (isActive) accentColor else Color.White.copy(alpha = 0.7f)
                )
            }
            Column {
                Text(status, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color.White)
                Text(title, fontSize = 13.sp, color = Color.White.copy(alpha = 0.65f))
            }
        }
    }
}

@Composable
fun VerticalSlidersCard(
    modifier: Modifier = Modifier,
    lightValue: Float,
    onLightChange: (Float) -> Unit,
    blindsValue: Float,
    onBlindsChange: (Float) -> Unit
) {
    GlassCard(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            VerticalPillSlider(
                label = "Światło",
                value = lightValue,
                brush = Brush.verticalGradient(listOf(NeonMagenta, NeonAmber)),
                icon = Icons.Rounded.WbSunny,
                onValueChange = onLightChange
            )
            VerticalPillSlider(
                label = "Rolety",
                value = blindsValue,
                brush = Brush.verticalGradient(listOf(NeonCyan, NeonEmerald)),
                icon = Icons.Rounded.Blinds,
                onValueChange = onBlindsChange
            )
        }
    }
}

@Composable
fun VerticalPillSlider(
    label: String,
    value: Float,
    brush: Brush,
    icon: ImageVector,
    onValueChange: (Float) -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxHeight()
    ) {
        Text(label, fontSize = 11.sp, color = Color.White.copy(alpha = 0.7f))
        Box(
            modifier = Modifier
                .width(38.dp)
                .weight(1f)
                .clip(RoundedCornerShape(14.dp))
                .background(Color.White.copy(alpha = 0.08f))
                .pointerInput(Unit) {
                    detectVerticalDragGestures { change, _ ->
                        val newVal = 1f - (change.position.y / size.height).coerceIn(0f, 1f)
                        onValueChange(newVal)
                    }
                },
            contentAlignment = Alignment.BottomCenter
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(value.coerceIn(0.05f, 1f))
                    .background(brush)
            )
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier
                    .padding(bottom = 8.dp)
                    .size(18.dp)
            )
        }
    }
}

@Composable
fun SparklineCard(
    modifier: Modifier = Modifier,
    title: String,
    value: String,
    lineColor: Color,
    points: List<Float>
) {
    GlassCard(modifier = modifier) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(title, fontSize = 12.sp, color = Color.White.copy(alpha = 0.7f))
                Text(value, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = lineColor)
            }

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(34.dp)
            ) {
                if (points.size < 2) return@Canvas
                val minVal = points.min()
                val maxVal = points.max()
                val range = (maxVal - minVal).takeIf { it > 0f } ?: 1f
                val stepX = size.width / (points.size - 1)

                val path = Path()
                points.forEachIndexed { index, point ->
                    val x = index * stepX
                    val y = size.height - ((point - minVal) / range) * size.height
                    if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }

                drawPath(
                    path = path,
                    color = lineColor,
                    style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }
        }
    }
}
