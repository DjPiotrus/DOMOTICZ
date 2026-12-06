package com.example.domoticzmodern

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.SpaceDashboard
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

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
        modifier = Modifier.fillMaxSize().background(ObsidianBg),
        contentAlignment = Alignment.Center
    ) {
        GlassCard(modifier = Modifier.width(480.dp)) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(Icons.Rounded.SpaceDashboard, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(44.dp))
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

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedButton(
                        onClick = { onDemoMode(sensitivity.toInt()) },
                        modifier = Modifier.weight(1f).height(50.dp),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Text("Podgląd Demo")
                    }
                    Button(
                        onClick = { onLogin(url, user, pass, sensitivity.toInt()) },
                        enabled = !isLoading,
                        modifier = Modifier.weight(1.4f).height(50.dp),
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
