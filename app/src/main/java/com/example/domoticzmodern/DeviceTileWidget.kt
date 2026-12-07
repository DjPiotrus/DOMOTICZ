package com.example.domoticzmodern

import androidx.compose.foundation.Canvas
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
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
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
    totalPages: Int,
    isEditMode: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onQuickSetLevel: (Int) -> Unit = {},
    onQuickSetSetpoint: (Float) -> Unit = {},
    onMoveLeft: () -> Unit,
    onMoveRight: () -> Unit,
    onMoveToPage: (Int) -> Unit,
    onToggleSize: () -> Unit,
    onCycleColor: () -> Unit,
    onToggleHidden: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val isThermostat = device.isThermostat()
    val isDimmer = device.SwitchType?.contains("Dimmer", true) == true
    val isOn = device.Status?.equals("On", true) == true ||
            device.Status?.startsWith("Set Level", true) == true ||
            device.Data.equals("On", true)

    val (icon, defaultAccentColor) = remember(device.Type, device.SubType, device.SwitchType) {
        when {
            isThermostat -> Icons.Rounded.LocalFireDepartment to Color(0xFFF97316)
            device.Type.contains("Temp", true) -> Icons.Rounded.Thermostat to Color(0xFF38BDF8)
            device.Type.contains("Humidity", true) -> Icons.Rounded.WaterDrop to Color(0xFF06B6D4)
            device.Type.contains("Usage", true) || device.Data.contains("Watt", true) -> Icons.Rounded.Bolt to Color(0xFFF59E0B)
            device.Type.contains("Scene", true) || device.Type.contains("Group", true) -> Icons.Rounded.AutoAwesome to Color(0xFFA855F7)
            device.isSwitchOrLight() -> Icons.Rounded.Lightbulb to Color(0xFFFBBF24)
            else -> Icons.Rounded.Sensors to Color(0xFF10B981)
        }
    }

    val selectedTheme = remember(customization.colorName) {
        TileColorTheme.entries.firstOrNull { it.name == customization.colorName } ?: TileColorTheme.AUTO
    }
    val accentColor = selectedTheme.color ?: defaultAccentColor

    val displayValue = remember(device) {
        when {
            isThermostat -> String.format(Locale.US, "%.1f°C", device.getNumericSetpoint())
            isDimmer && isOn -> "${device.Level ?: 100}%"
            device.Status != null && device.isSwitchOrLight() -> if (isOn) "Włączone" else "Wyłączone"
            else -> device.Data
        }
    }

    val activeHighlight = isOn || isThermostat || selectedTheme != TileColorTheme.AUTO
    val hasHistory = historyPoints.size >= 2 && !isEditMode && !isThermostat && !isDimmer

    val tileHeight = when {
        isEditMode -> 195.dp
        isThermostat -> 220.dp
        hasHistory -> 162.dp
        else -> 122.dp
    }

    val neonBorder = when {
        isEditMode -> Brush.linearGradient(listOf(Color(0xFFFBBF24), Color(0xFFF59E0B)))
        activeHighlight -> Brush.linearGradient(
            listOf(accentColor.copy(alpha = 0.85f), accentColor.copy(alpha = 0.18f), Color.White.copy(alpha = 0.12f))
        )
        else -> Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.18f), Color.White.copy(alpha = 0.04f)))
    }

    GlassCard(
        modifier = Modifier
            .height(tileHeight)
            .alpha(if (customization.hidden && isEditMode) 0.45f else 1f)
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
                onLongClick = onLongClick
            ),
        isPressedEffect = isPressed,
        contentPadding = if (isDimmer && !isEditMode) PaddingValues(0.dp) else PaddingValues(18.dp),
        glowBrush = if (activeHighlight && !isDimmer) Brush.radialGradient(
            colors = listOf(accentColor.copy(alpha = if (isOn || isThermostat) 0.28f else 0.12f), Color.Transparent),
            center = Offset(80f, 60f),
            radius = 380f
        ) else null,
        borderBrush = neonBorder
    ) {
        if (isEditMode) {
            Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        SmallEditAction(icon = Icons.Rounded.ChevronLeft, onClick = onMoveLeft)
                        SmallEditAction(icon = Icons.Rounded.ChevronRight, onClick = onMoveRight)
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color.White.copy(alpha = 0.16f))
                            .clickable { onToggleSize() }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = if (customization.spanWide) "2x1" else "1x1",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF38BDF8)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        SmallEditAction(icon = Icons.Rounded.Palette, tint = accentColor, onClick = onCycleColor)
                        SmallEditAction(
                            icon = if (customization.hidden) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            tint = if (customization.hidden) Color(0xFFEF4444) else Color.White,
                            onClick = onToggleHidden
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color.White.copy(alpha = 0.08f))
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SmallEditAction(
                        icon = Icons.Rounded.Remove,
                        onClick = { if (customization.pageIndex > 0) onMoveToPage(customization.pageIndex - 1) }
                    )
                    Text(
                        text = "Ekran ${customization.pageIndex + 1} / $totalPages",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White
                    )
                    SmallEditAction(
                        icon = Icons.Rounded.Add,
                        onClick = { if (customization.pageIndex < totalPages - 1) onMoveToPage(customization.pageIndex + 1) }
                    )
                }

                Column {
                    Text(selectedTheme.label, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = accentColor)
                    Text(device.Name, fontSize = 14.sp, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        } else if (isThermostat) {
            val setpoint = device.getNumericSetpoint()
            val progress = ((setpoint - 5f) / 30f).coerceIn(0f, 1f)

            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = device.Name,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(icon, contentDescription = null, tint = accentColor, modifier = Modifier.size(18.dp))
                }

                Box(contentAlignment = Alignment.Center, modifier = Modifier.size(108.dp)) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val stroke = 10.dp.toPx()
                        drawArc(
                            color = Color.White.copy(alpha = 0.10f),
                            startAngle = 140f,
                            sweepAngle = 260f,
                            useCenter = false,
                            style = Stroke(width = stroke, cap = StrokeCap.Round)
                        )
                        drawArc(
                            brush = Brush.sweepGradient(listOf(NeonCyan, NeonEmerald, NeonAmber, NeonCrimson)),
                            startAngle = 140f,
                            sweepAngle = 260f * progress,
                            useCenter = false,
                            style = Stroke(width = stroke, cap = StrokeCap.Round)
                        )
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = String.format(Locale.US, "%.1f°", setpoint),
                            fontSize = 23.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White
                        )
                        if (device.Temp != null) {
                            Text(
                                text = "Akt. ${device.Temp}°",
                                fontSize = 11.sp,
                                color = accentColor
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.10f))
                            .border(1.dp, Color.White.copy(alpha = 0.15f), CircleShape)
                            .clickable { onQuickSetSetpoint((setpoint - 0.5f).coerceAtLeast(5f)) },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Remove, contentDescription = "Zmniejsz", tint = Color.White, modifier = Modifier.size(18.dp))
                    }

                    Text(
                        text = "TERMOSTAT",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.2.sp,
                        color = accentColor
                    )

                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.10f))
                            .border(1.dp, Color.White.copy(alpha = 0.15f), CircleShape)
                            .clickable { onQuickSetSetpoint((setpoint + 0.5f).coerceAtMost(35f)) },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "Zwiększ", tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                }
            }
        } else if (isDimmer) {
            BubbleTileBackgroundSlider(
                level = if (isOn) (device.Level ?: 100) else 0,
                accentColor = accentColor,
                onLevelChanged = { newLevel -> onQuickSetLevel(newLevel) }
            ) { livePct ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(
                                if (livePct > 0) accentColor.copy(alpha = 0.28f)
                                else Color.White.copy(alpha = 0.08f)
                            )
                            .border(
                                1.dp,
                                if (livePct > 0) accentColor.copy(alpha = 0.6f) else Color.White.copy(alpha = 0.12f),
                                CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = if (livePct > 0) accentColor else Color.White.copy(alpha = 0.6f),
                            modifier = Modifier.size(24.dp)
                        )
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = device.Name,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = if (livePct > 0) "$livePct%" else "Wyłączone",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (livePct > 0) accentColor else Color.White.copy(alpha = 0.5f)
                        )
                    }
                }
            }
        } else {
            Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(
                                if (activeHighlight) accentColor.copy(alpha = 0.25f)
                                else Color.White.copy(alpha = 0.08f)
                            )
                            .border(
                                1.dp,
                                if (activeHighlight) accentColor.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.12f),
                                CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = if (activeHighlight) accentColor else Color.White.copy(alpha = 0.65f),
                            modifier = Modifier.size(23.dp)
                        )
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = device.Name,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = displayValue,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (activeHighlight) accentColor else Color.White.copy(alpha = 0.55f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (hasHistory) {
                    TileSparkline(
                        points = historyPoints,
                        lineColor = accentColor,
                        modifier = Modifier.fillMaxWidth().height(36.dp)
                    )
                }
            }
        }
    }
}
