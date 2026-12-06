package com.example.domoticzmodern

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SmartDeviceTile(
    device: DomoticzDevice,
    historyPoints: List<Float>,
    customization: TileCustomization,
    isEditMode: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onMoveLeft: () -> Unit,
    onMoveRight: () -> Unit,
    onToggleSize: () -> Unit,
    onCycleColor: () -> Unit,
    onToggleHidden: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val isThermostat = device.isThermostat()
    val isOn = device.Status?.equals("On", true) == true ||
            device.Status?.startsWith("Set Level", true) == true ||
            device.Data.equals("On", true)

    val (icon, defaultAccentColor) = remember(device.Type, device.SubType, device.SwitchType) {
        when {
            isThermostat -> Icons.Rounded.Thermostat to NeonMagenta
            device.Type.contains("Temp", true) -> Icons.Rounded.DeviceThermostat to NeonAmber
            device.Type.contains("Humidity", true) -> Icons.Rounded.WaterDrop to NeonCyan
            device.Type.contains("Usage", true) || device.Data.contains("Watt", true) -> Icons.Rounded.Bolt to NeonAmber
            device.Type.contains("Scene", true) || device.Type.contains("Group", true) -> Icons.Rounded.AutoAwesome to NeonMagenta
            device.isSwitchOrLight() -> Icons.Rounded.Lightbulb to NeonEmerald
            else -> Icons.Rounded.Sensors to NeonCyan
        }
    }

    val selectedTheme = remember(customization.colorName) {
        TileColorTheme.entries.firstOrNull { it.name == customization.colorName } ?: TileColorTheme.AUTO
    }
    val accentColor = selectedTheme.color ?: defaultAccentColor

    val displayValue = remember(device) {
        when {
            isThermostat -> {
                val target = String.format(Locale.US, "%.1f°C", device.getNumericSetpoint())
                if (device.Temp != null) "$target (akt. ${device.Temp}°)" else target
            }
            device.Status != null && device.isSwitchOrLight() -> device.Status
            else -> device.Data
        }
    }

    val activeHighlight = isOn || isThermostat || selectedTheme != TileColorTheme.AUTO
    val hasHistory = historyPoints.size >= 2 && !isEditMode

    GlassCard(
        modifier = Modifier
            .height(if (isEditMode) 172.dp else if (hasHistory) 170.dp else 138.dp)
            .alpha(if (customization.hidden && isEditMode) 0.45f else 1f)
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
                onLongClick = onLongClick
            ),
        isPressedEffect = isPressed,
        glowBrush = if (activeHighlight) Brush.radialGradient(
            colors = listOf(accentColor.copy(alpha = if (isOn || isThermostat) 0.30f else 0.16f), Color.Transparent),
            center = Offset(80f, 60f),
            radius = 350f
        ) else null,
        borderColor = when {
            isEditMode -> NeonAmber
            activeHighlight -> accentColor.copy(alpha = 0.75f)
            else -> GlassBorder
        }
    ) {
        Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
            if (isEditMode) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        SmallEditAction(icon = Icons.Rounded.ChevronLeft, onClick = onMoveLeft)
                        SmallEditAction(icon = Icons.Rounded.ChevronRight, onClick = onMoveRight)
                    }

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color.White.copy(alpha = 0.16f))
                            .clickable { onToggleSize() }
                            .padding(horizontal = 7.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = if (customization.spanWide) "2x1" else "1x1",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = NeonCyan
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        SmallEditAction(icon = Icons.Rounded.Palette, tint = accentColor, onClick = onCycleColor)
                        SmallEditAction(
                            icon = if (customization.hidden) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            tint = if (customization.hidden) NeonCrimson else Color.White,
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
                    // Trójwymiarowa kapsuła ikony z cieniem i obwódką świetlną
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .shadow(if (activeHighlight) 10.dp else 4.dp, CircleShape, spotColor = if (activeHighlight) accentColor else Color.Black)
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(
                                    colors = if (activeHighlight) listOf(accentColor.copy(alpha = 0.45f), accentColor.copy(alpha = 0.18f))
                                    else listOf(Color(0xFF334155), Color(0xFF1E293B))
                                )
                            )
                            .border(
                                1.dp,
                                if (activeHighlight) Color.White.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.15f),
                                CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = if (activeHighlight) Color.White else Color.White.copy(alpha = 0.75f),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Text("#${device.idx}", fontSize = 11.sp, color = Color.White.copy(alpha = 0.35f))
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = if (isEditMode) selectedTheme.label else displayValue,
                    fontSize = if (isEditMode) 13.sp else 16.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (activeHighlight) accentColor else Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = device.Name,
                    fontSize = 13.sp,
                    color = Color.White.copy(alpha = 0.78f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                if (hasHistory) {
                    TileSparkline(
                        points = historyPoints,
                        lineColor = accentColor,
                        modifier = Modifier.fillMaxWidth().height(26.dp).padding(top = 2.dp)
                    )
                }
            }
        }
    }
}
