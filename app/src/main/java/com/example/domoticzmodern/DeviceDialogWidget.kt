package com.example.domoticzmodern

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale
import kotlin.math.roundToInt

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
        containerColor = Color(0xFF131B2E),
        title = { Text(device.Name, color = Color.White, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text(
                    text = "Typ: ${device.Type} (${device.SwitchType ?: device.SubType ?: "-"})",
                    color = Color.White.copy(alpha = 0.6f),
                    fontSize = 12.sp
                )

                if (isThermostat) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilledTonalIconButton(onClick = { targetTemp = (targetTemp - 0.5f).coerceAtLeast(5f) }) {
                            Icon(Icons.Rounded.Remove, contentDescription = "Zmniejsz")
                        }
                        Text(
                            text = String.format(Locale.US, "%.1f°C", targetTemp),
                            color = NeonCyan,
                            fontSize = 26.sp,
                            fontWeight = FontWeight.Bold
                        )
                        FilledTonalIconButton(onClick = { targetTemp = (targetTemp + 0.5f).coerceAtMost(35f) }) {
                            Icon(Icons.Rounded.Add, contentDescription = "Zwiększ")
                        }
                    }
                    Slider(
                        value = targetTemp,
                        onValueChange = { targetTemp = (it * 2).roundToInt() / 2f },
                        valueRange = 5f..35f
                    )
                } else {
                    Text("Poziom: ${sliderLevel.toInt()}%", color = NeonCyan, fontSize = 18.sp, fontWeight = FontWeight.Bold)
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
