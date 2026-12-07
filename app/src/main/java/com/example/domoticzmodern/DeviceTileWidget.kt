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
    onSwipeVertical: () -> Unit = {},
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
    val isEnergy = device.Type.contains("Usage", true) || device.Data.contains("Watt", true) || device.Data.contains("kWh", true)
    val isOn = device.Status?.equals("On", true) == true ||
            device.Status?.startsWith("Set Level", true) == true ||
            device.Data.equals("On", true)

    val (icon, defaultAccentColor) = remember(device.Type, device.SubType, device.SwitchType) {
        when {
            isThermostat -> Icons.Rounded.LocalFireDepartment to CoralAmber
            device.Type.contains("Temp", true) -> Icons.Rounded.Thermostat to ElectricCyan
            device.Type.contains("Humidity", true) -> Icons.Rounded.WaterDrop to ElectricCyan
            isEnergy -> Icons.Rounded.Bolt to ElectricCyan
            device.Type.contains("Scene", true) || device.Type.contains("Group", true) -> Icons.Rounded.AutoAwesome to CoralAmber
            device.isSwitchOrLight() -> Icons.Rounded.Lightbulb to CoralAmber
            else -> Icons.Rounded.Sensors to ElectricCyan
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
        isEditMode -> 165.dp
        isThermostat -> 182.dp
        isDimmer || hasHistory -> 124.dp
        else -> 88.dp
    }

    val cardBorder = when {
        isEditMode -> Brush.linearGradient(listOf(CoralAmber, ElectricCyan))
        activeHighlight -> Brush.verticalGradient(listOf(accentColor.copy(alpha = 0.65f), Color.White.copy(alpha = 0.08f)))
        else -> Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.24f), Color.White.copy(alpha = 0.05f)))
    }

    GlassCard(
        modifier = Modifier
            .height(tileHeight)
            .alpha(if (customization.hidden && isEditMode) 0.45f else 1f)
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
                onLongClick = {
                    if (hasHistory || isThermostat) {
                        onSwipeVertical()
                    } else {
                        onLongClick()
                    }
                }
            ),
        isPressedEffect = isPressed,
        contentPadding = if (isDimmer && !isEditMode) PaddingValues(0.dp) else PaddingValues(13.dp),
        glowBrush = if (activeHighlight && !isDimmer) Brush.radialGradient(
            colors = listOf(accentColor.copy(alpha = if (isOn || isThermostat) 0.22f else 0.08f), Color.Transparent),
            center = Offset(70f, 50f),
            radius = 300f
        ) else null,
        borderBrush = cardBorder
    ) {
        if (isEditMode) {
            Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        SmallEditAction(icon = Icons.Rounded.ChevronLeft, onClick = onMoveLeft)
                        SmallEditAction(icon = Icons.Rounded.ChevronRight, onClick = onMoveRight)
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(7.dp))
                            .background(Color.White.copy(alpha = 0.14f))
                            .clickable { onToggleSize() }
                            .padding(horizontal = 7.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = if (customization.spanWide) "2x1" else "1x1",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = ElectricCyan
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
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
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color.White.copy(alpha = 0.08f))
                        .padding(horizontal = 6.dp, vertical = 3.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SmallEditAction(
                        icon = Icons.Rounded.Remove,
                        onClick = { if (customization.pageIndex > 0) onMoveToPage(customization.pageIndex - 1) }
                    )
                    Text(
                        text = "Ekran ${customization.pageIndex + 1}/$totalPages",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White
                    )
                    SmallEditAction(
                        icon = Icons.Rounded.Add,
                        onClick = { if (customization.pageIndex < totalPages - 1) onMoveToPage(customization.pageIndex + 1) }
                    )
                }

                Column {
                    Text(selectedTheme.label, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = accentColor)
                    Text(device.Name, fontSize = 13.sp, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
                Text(
                    text = device.Name,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth()
                )

                Box(contentAlignment = Alignment.Center, modifier = Modifier.size(88.dp)) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val stroke = 8.dp.toPx()
                        drawArc(
                            color = Color.White.copy(alpha = 0.10f),
                            startAngle = 140f,
                            sweepAngle = 260f,
                            useCenter = false,
                            style = Stroke(width = stroke, cap = StrokeCap.Round)
                        )
                        drawArc(
                            brush = Brush.horizontalGradient(listOf(ElectricCyan, CoralAmber)),
                            startAngle = 140f,
                            sweepAngle = 260f * progress,
                            useCenter = false,
                            style = Stroke(width = stroke, cap = StrokeCap.Round)
                        )
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = String.format(Locale.US, "%.1f°", setpoint),
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        if (device.Temp != null) {
                            Text(
                                text = "${device.Temp}°",
                                fontSize = 10.sp,
                                color = ElectricCyan
                            )
                        }
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .width(40.dp)
                            .height(28.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.12f))
                            .border(1.dp, Color.White.copy(alpha = 0.18f), CircleShape)
                            .clickable { onQuickSetSetpoint((setpoint - 0.5f).coerceAtLeast(5f)) },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Remove, contentDescription = "Zmniejsz", tint = Color.White, modifier = Modifier.size(16.dp))
                    }

                    Box(
                        modifier = Modifier
                            .width(40.dp)
                            .height(28.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.12f))
                            .border(1.dp, Color.White.copy(alpha = 0.18f), CircleShape)
                            .clickable { onQuickSetSetpoint((setpoint + 0.5f).coerceAtMost(35f)) },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "Zwiększ", tint = Color.White, modifier = Modifier.size(16.dp))
                    }
                }
            }
        } else if (isDimmer) {
            SpatialFullTileSlider(
                level = if (isOn) (device.Level ?: 100) else 0,
                accentColor = accentColor,
                onLevelChanged = { newLevel -> onQuickSetLevel(newLevel) }
            ) { livePct ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(if (livePct > 0) accentColor.copy(alpha = 0.3f) else Color.White.copy(alpha = 0.1f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = if (livePct > 0) accentColor else Color.White.copy(alpha = 0.65f),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = device.Name,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (livePct > 0) "$livePct%" else "Wyłączone",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (livePct > 0) accentColor else Color.White.copy(alpha = 0.55f)
                        )
                    }
                }
            }
        } else {
            Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = device.Name,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White.copy(alpha = 0.92f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (!device.isSwitchOrLight()) {
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = displayValue,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = accentColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (device.isSwitchOrLight()) {
                        Box(
                            modifier = Modifier
                                .width(46.dp)
                                .height(26.dp)
                                .clip(CircleShape)
                                .background(if (isOn) accentColor else Color.White.copy(alpha = 0.12f))
                                .border(1.dp, Color.White.copy(alpha = 0.2f), CircleShape)
                                .padding(3.dp),
                            contentAlignment = if (isOn) Alignment.CenterEnd else Alignment.CenterStart
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(20.dp)
                                    .clip(CircleShape)
                                    .background(Color.White)
                            )
                        }
                    }
                }

                if (hasHistory) {
                    if (isEnergy) {
                        EnergyBarSparkline(
                            points = historyPoints,
                            barColor = ElectricCyan,
                            modifier = Modifier.fillMaxWidth().height(28.dp)
                        )
                    } else {
                        TileSparkline(
                            points = historyPoints,
                            lineColor = accentColor,
                            modifier = Modifier.fillMaxWidth().height(28.dp)
                        )
                    }
                }
            }
        }
    }
}
