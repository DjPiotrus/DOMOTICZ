package com.example.domoticzmodern

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun Thermostat3DDial(
    temperature: Float,
    minTemp: Float = 5f,
    maxTemp: Float = 35f,
    onTemperatureChange: (Float) -> Unit
) {
    val progress = ((temperature - minTemp) / (maxTemp - minTemp)).coerceIn(0f, 1f)
    val dialAccent = when {
        temperature < 19f -> NeonCyan
        temperature < 22.5f -> NeonEmerald
        temperature < 25.5f -> NeonAmber
        else -> NeonCrimson
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(220.dp)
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
            }
    ) {
        // Zewnętrzny pierścień 3D z cieniem i łukiem postępu
        Canvas(modifier = Modifier.fillMaxSize().padding(10.dp)) {
            val stroke = 14.dp.toPx()
            drawArc(
                color = Color.Black.copy(alpha = 0.55f),
                startAngle = 135f,
                sweepAngle = 270f,
                useCenter = false,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
            drawArc(
                brush = Brush.sweepGradient(listOf(NeonCyan, NeonEmerald, NeonAmber, NeonCrimson)),
                startAngle = 135f,
                sweepAngle = 270f * progress,
                useCenter = false,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )

            // Wypukła gałka 3D na końcu łuku
            val endAngleRad = Math.toRadians((135f + 270f * progress).toDouble())
            val radius = size.minDimension / 2f
            val knobX = center.x + radius * cos(endAngleRad).toFloat()
            val knobY = center.y + radius * sin(endAngleRad).toFloat()

            drawCircle(color = dialAccent.copy(alpha = 0.45f), radius = 14.dp.toPx(), center = Offset(knobX, knobY))
            drawCircle(color = Color.White, radius = 8.dp.toPx(), center = Offset(knobX, knobY))
        }

        // Wypukła tarcza środkowa 3D (efekt metalicznego/szklanego dysku)
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(142.dp)
                .shadow(16.dp, CircleShape, spotColor = dialAccent.copy(alpha = 0.7f))
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        colors = listOf(Color(0xFF283548), Color(0xFF0F172A), Color(0xFF070B14)),
                        center = Offset(45f, 35f),
                        radius = 150f
                    )
                )
                .border(
                    1.5.dp,
                    Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.45f), dialAccent.copy(alpha = 0.4f))),
                    CircleShape
                )
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = String.format(Locale.US, "%.1f°", temperature),
                    fontSize = 32.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White
                )
                Text(
                    text = "ZADANA",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = dialAccent,
                    letterSpacing = 1.5.sp
                )
            }
        }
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
    val isThermostat = device.isThermostat()
    var sliderLevel by remember { mutableFloatStateOf((device.Level ?: 50).toFloat()) }
    var targetTemp by remember { mutableFloatStateOf(device.getNumericSetpoint().coerceIn(5f, 35f)) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF0F172A),
        shape = RoundedCornerShape(28.dp),
        title = {
            Column {
                Text(device.Name, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                Text(
                    text = "${device.Type} • ${device.SwitchType ?: device.SubType ?: "Urządzenie"}",
                    color = Color.White.copy(alpha = 0.55f),
                    fontSize = 12.sp
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                if (isThermostat) {
                    Thermostat3DDial(
                        temperature = targetTemp,
                        onTemperatureChange = { targetTemp = it }
                    )

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(24.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilledTonalIconButton(
                            onClick = { targetTemp = (targetTemp - 0.5f).coerceAtLeast(5f) },
                            colors = IconButtonDefaults.filledTonalIconButtonColors(containerColor = Color(0xFF1E293B))
                        ) {
                            Icon(Icons.Rounded.Remove, contentDescription = "Zmniejsz", tint = NeonCyan)
                        }
                        Text("Krok 0.5°C", color = Color.White.copy(alpha = 0.6f), fontSize = 12.sp)
                        FilledTonalIconButton(
                            onClick = { targetTemp = (targetTemp + 0.5f).coerceAtMost(35f) },
                            colors = IconButtonDefaults.filledTonalIconButtonColors(containerColor = Color(0xFF1E293B))
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = "Zwiększ", tint = NeonAmber)
                        }
                    }
                } else {
                    Text("Poziom: ${sliderLevel.toInt()}%", color = NeonCyan, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
                    Slider(value = sliderLevel, onValueChange = { sliderLevel = it }, valueRange = 0f..100f)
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
