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
import java.util.Locale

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

    val tempSummary = remember(devices) {
        devices.firstOrNull { it.Temp != null }?.Temp?.let { String.format(Locale.US, "%.1f °C", it) }
    }

    val humiditySummary = remember(devices) {
        devices.firstOrNull { it.Humidity != null }?.Humidity?.let { String.format(Locale.US, "%.0f%%", it) }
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
            .background(Color(0xFF0E1015))
            .background(
                Brush.radialGradient(
                    colors = listOf(Color(0xFF2B241E).copy(alpha = 0.65f), Color.Transparent),
                    center = Offset(1100f, 350f),
                    radius = 950f
                )
            )
            .background(
                Brush.radialGradient(
                    colors = listOf(Color(0xFF172234).copy(alpha = 0.55f), Color.Transparent),
                    center = Offset(250f, 650f),
                    radius = 850f
                )
            )
            .padding(22.dp)
    ) {
        Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(22.dp)) {
            LeftSidebar(
                modifier = Modifier.width(275.dp).fillMaxHeight(),
                categories = categories,
                selectedCategory = selectedCategory,
                motionStatus = motionStatus,
                powerValue = powerDevice?.Data ?: "${devices.size} urz.",
                powerLabel = powerDevice?.Name ?: "Aktywne urządzenia",
                onSelectCategory = { selectedCategory = it },
                onLogout = onLogout
            )

            Column(
                modifier = Modifier.weight(1f).fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                DashboardTopBar(
                    categories = categories,
                    selectedCategory = selectedCategory,
                    onSelectCategory = { selectedCategory = it },
                    tempSummary = tempSummary,
                    humiditySummary = humiditySummary,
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
                    columns = GridCells.Adaptive(minSize = 230.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    itemsIndexed(
                        items = filteredDevices,
                        key = { _, dev -> dev.idx },
                        span = { _, dev ->
                            GridItemSpan(if (localCustomizations[dev.idx]?.spanWide == true) 2 else 1)
                        }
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
                                        device.isThermostat() -> editingDevice = device
                                        device.isSwitchOrLight() -> onToggleSwitch(device)
                                    }
                                }
                            },
                            onLongClick = { if (!isEditMode) editingDevice = device },
                            onQuickSetLevel = { lvl -> onSetLevel(device, lvl) },
                            onQuickSetSetpoint = { temp -> onSetSetpoint(device, temp) },
                            onMoveLeft = { moveDevice(device.idx, -1) },
                            onMoveRight = { moveDevice(device.idx, 1) },
                            onToggleSize = { updateCustomization(device.idx) { it.copy(spanWide = !it.spanWide) } },
                            onCycleColor = {
                                updateCustomization(device.idx) { current ->
                                    val themes = TileColorTheme.entries
                                    val nextIdx = (themes.indexOfFirst { it.name == current.colorName }.coerceAtLeast(0) + 1) % themes.size
                                    current.copy(colorName = themes[nextIdx].name)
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
