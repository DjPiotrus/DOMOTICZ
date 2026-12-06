package com.example.domoticzmodern

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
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

                DashboardDeviceGrid(
                    devices = filteredDevices,
                    historyMap = historyMap,
                    customizations = localCustomizations,
                    isEditMode = isEditMode,
                    onDeviceClick = { device ->
                        if (!isEditMode) {
                            when {
                                device.isThermostat() || device.SwitchType?.contains("Dimmer", true) == true -> editingDevice = device
                                device.isSwitchOrLight() -> onToggleSwitch(device)
                            }
                        }
                    },
                    onDeviceLongClick = { if (!isEditMode) editingDevice = it },
                    onMoveDevice = { idx, dir -> moveDevice(idx, dir) },
                    onToggleSize = { idx -> updateCustomization(idx) { it.copy(spanWide = !it.spanWide) } },
                    onCycleColor = { idx ->
                        updateCustomization(idx) { current ->
                            val themes = TileColorTheme.entries
                            val nextIdx = (themes.indexOfFirst { it.name == current.colorName }.coerceAtLeast(0) + 1) % themes.size
                            current.copy(colorName = themes[nextIdx].name)
                        }
                    },
                    onToggleHidden = { idx -> updateCustomization(idx) { it.copy(hidden = !it.hidden) } }
                )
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
