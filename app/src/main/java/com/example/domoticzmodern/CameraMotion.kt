package com.example.domoticzmodern

import android.Manifest
import android.app.Activity
import android.content.Context
import android.os.PowerManager
import android.view.WindowManager
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.core.content.ContextCompat
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberPermissionState
import kotlinx.coroutines.delay
import java.util.concurrent.Executors
import kotlin.math.abs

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
