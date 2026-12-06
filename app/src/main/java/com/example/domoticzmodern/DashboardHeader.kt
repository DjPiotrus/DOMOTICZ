package com.example.domoticzmodern

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun DashboardTopBar(
    selectedCategory: String,
    devicesCount: Int,
    isEditMode: Boolean,
    onToggleEditMode: () -> Unit,
    onResetLayout: () -> Unit,
    onRefresh: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column {
            Text(
                text = if (isEditMode) "Tryb Edycji Panelu • $selectedCategory" else "$selectedCategory ($devicesCount)",
                fontSize = 20.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (isEditMode) NeonAmber else Color.White
            )
            if (isEditMode) {
                Text(
                    text = "Zmień kolejność (◀ ▶), rozmiar (1x1/2x1), kolor (🎨) lub widoczność (👁)",
                    fontSize = 12.sp,
                    color = Color.White.copy(alpha = 0.7f)
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (isEditMode) {
                OutlinedButton(
                    onClick = onResetLayout,
                    shape = CircleShape
                ) {
                    Text("Resetuj", fontSize = 12.sp, color = Color.White)
                }
            }

            FilledTonalIconButton(
                onClick = onToggleEditMode,
                colors = IconButtonDefaults.filledTonalIconButtonColors(
                    containerColor = if (isEditMode) NeonAmber else GlassSurface,
                    contentColor = if (isEditMode) Color.Black else NeonCyan
                )
            ) {
                Icon(
                    imageVector = if (isEditMode) Icons.Rounded.Check else Icons.Rounded.Edit,
                    contentDescription = "Edytuj układ"
                )
            }

            IconButton(onClick = onRefresh) {
                Icon(Icons.Rounded.Refresh, contentDescription = "Odśwież", tint = NeonCyan)
            }
        }
    }
}
package com.example.domoticzmodern

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import java.util.Collections

@Composable
fun DynamicWallpanelScreen(
    devices: List<DomoticzDevice>,
    plans: List<DomoticzPlan>,
    historyMap: Map<String, List<Float>>,
    sensitivity: Int,
    savedOrder: List<String>,
    savedCustomizations: Map<String, TileCustomization>,
    onSaveLayout: (List<String>, Map<String, TileCustomization>) -> Unit,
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
    var localOrder by remember(savedOrder) { mutableStateOf(savedOrder) }
    var localCustomizations by remember(savedCustomizations) { mutableStateOf(savedCustomizations) }

    CameraMotionDetector(sensitivityPercent = sensitivity, onStatusChange = { motionStatus = it })

    val categories = remember(plans) {
        val base = mutableListOf("Ulubione", "Wszystkie", "Termostaty")
        if (plans.isNotEmpty()) base.addAll(plans.map { it.Name })
        else base.addAll(listOf("Światła", "Czujniki"))
        base
    }

    val orderedDevices = remember(devices, localOrder) {
        if (localOrder.isEmpty()) devices
        else {
            val orderMap = localOrder.withIndex().associate { it.value to it.index }
            devices.sortedBy { orderMap[it.idx] ?: Int.MAX_VALUE }
        }
    }

    val filteredDevices = remember(orderedDevices, plans, selectedCategory, isEditMode, localCustomizations) {
        val byCategory = when (selectedCategory) {
            "Ulubione" -> orderedDevices.filter { it.Favorite == 1 }.ifEmpty { orderedDevices }
            "Wszystkie" -> orderedDevices
            "Termostaty" -> orderedDevices.filter { it.isThermostat() }
            "Światła" -> orderedDevices.filter { it.isSwitchOrLight() }
            "Czujniki" -> orderedDevices.filter { !it.isThermostat() && it.hasHistoryGraph() }
            else -> {
                val plan = plans.firstOrNull { it.Name == selectedCategory }
                val planIdInt = plan?.idx?.toIntOrNull()
                if (plan != null) orderedDevices.filter { it.PlanID == plan.idx || (planIdInt != null && it.PlanIDs?.contains(planIdInt) == true) }
                else orderedDevices
            }
        }
        if (isEditMode) byCategory else byCategory.filter { localCustomizations[it.idx]?.hidden != true }
    }

    val powerDevice = remember(devices) {
        devices.firstOrNull { it.Type.contains("Usage", true) || it.Data.contains("Watt", true) || it.Data.contains("kW", true) }
    }

    fun moveDevice(deviceIdx: String, direction: Int) {
        val currentIds = orderedDevices.map { it.idx }.toMutableList()
        val currentIndex = currentIds.indexOf(deviceIdx)
        val targetIndex = currentIndex + direction
        if (currentIndex != -1 && targetIndex in currentIds.indices) {
            Collections.swap(currentIds, currentIndex, targetIndex)
            localOrder = currentIds
            onSaveLayout(currentIds, localCustomizations)
        }
    }

    fun updateCustomization(deviceIdx: String, transform: (TileCustomization) -> TileCustomization) {
        val current = localCustomizations[deviceIdx] ?: TileCustomization()
        val updatedMap = localCustomizations.toMutableMap().apply { put(deviceIdx, transform(current)) }
        localCustomizations = updatedMap
        onSaveLayout(localOrder.ifEmpty { orderedDevices.map { it.idx } }, updatedMap)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
            .background(
                Brush.radialGradient(
                    colors = listOf(if (isEditMode) NeonAmber.copy(alpha = 0.12f) else NeonCyan.copy(alpha = 0.08f), Color.Transparent),
                    center = Offset(200f, 200f),
                    radius = 900f
                )
            )
            .padding(20.dp)
    ) {
        Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            LeftSidebar(
                modifier = Modifier.weight(0.26f).fillMaxHeight(),
                categories = categories,
                selectedCategory = selectedCategory,
                motionStatus = motionStatus,
                powerValue = powerDevice?.Data ?: "${devices.size} urz.",
                powerLabel = powerDevice?.Name ?: "Wykryto",
                onSelectCategory = { selectedCategory = it },
                onLogout = onLogout
            )

            Column(modifier = Modifier.weight(0.74f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                DashboardTopBar(
                    selectedCategory = selectedCategory,
                    devicesCount = filteredDevices.size,
                    isEditMode = isEditMode,
                    onToggleEditMode = { isEditMode = !isEditMode },
                    onResetLayout = {
                        localOrder = emptyList()
                        localCustomizations = emptyMap()
                        onSaveLayout(emptyList(), emptyMap())
                    },
                    onRefresh = onRefresh
                )

                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 195.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    itemsIndexed(
                        items = filteredDevices,
                        key = { _, dev -> dev.idx },
                        span = { _, dev -> GridItemSpan(if (localCustomizations[dev.idx]?.spanWide == true) 2 else 1) }
                    ) { _, device ->
                        val custom = localCustomizations[device.idx] ?: TileCustomization()
                        SmartDeviceTile(
                            device = device,
                            historyPoints = historyMap[device.idx] ?: emptyList(),
                            customization = custom,
                            isEditMode = isEditMode,
                            onClick = {
                                if (!isEditMode) {
                                    when {
                                        device.isThermostat() || device.SwitchType?.contains("Dimmer", true) == true -> editingDevice = device
                                        device.isSwitchOrLight() -> onToggleSwitch(device)
                                    }
                                }
                            },
                            onLongClick = { if (!isEditMode) editingDevice = device },
                            onMoveLeft = { moveDevice(device.idx, -1) },
                            onMoveRight = { moveDevice(device.idx, 1) },
                            onToggleSize = { updateCustomization(device.idx) { it.copy(spanWide = !it.spanWide) } },
                            onCycleColor = {
                                updateCustomization(device.idx) { current ->
                                    val themes = TileColorTheme.entries
                                    val idx = themes.indexOfFirst { it.name == current.colorName }.coerceAtLeast(0)
                                    current.copy(colorName = themes[(idx + 1) % themes.size].name)
                                }
                            },
                            onToggleHidden = { updateCustomization(device.idx) { it.copy(hidden = !it.hidden) } }
                        )
                    }
                }
            }
        }

        editingDevice?.let { dev ->
            DeviceControlDialog(
                device = dev,
                onDismiss = { editingDevice = null },
                onToggle = { onToggleSwitch(dev); editingDevice = null },
                onSetLevel = { lvl -> onSetLevel(dev, lvl); editingDevice = null },
                onSetSetpoint = { temp -> onSetSetpoint(dev, temp); editingDevice = null }
            )
        }
    }
}
