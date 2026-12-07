package com.example.domoticzmodern

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

@Composable
fun DynamicWallpanelScreen(
    devices: List<DomoticzDevice>,
    historyMap: Map<String, List<Float>>,
    sensitivity: Int,
    savedOrder: List<String>,
    savedCustomizations: Map<String, TileCustomization>,
    savedPages: List<String>,
    onSaveLayout: (List<String>, Map<String, TileCustomization>, List<String>) -> Unit,
    onLogout: () -> Unit,
    onRefresh: () -> Unit,
    onToggleSwitch: (DomoticzDevice) -> Unit,
    onSetLevel: (DomoticzDevice, Int) -> Unit,
    onSetSetpoint: (DomoticzDevice, Float) -> Unit
) {
    var motionStatus by remember { mutableStateOf(MotionStatus.STANDBY) }
    var editingDevice by remember { mutableStateOf<DomoticzDevice?>(null) }
    var renamingPageIndex by remember { mutableStateOf<Int?>(null) }
    var isEditMode by remember { mutableStateOf(false) }

    var timeText by remember { mutableStateOf("10:42") }
    var dateText by remember { mutableStateOf("7 gru 2026") }

    LaunchedEffect(Unit) {
        val timeFormat = SimpleDateFormat("HH:mm", Locale("pl", "PL"))
        val dateFormat = SimpleDateFormat("d MMM yyyy", Locale("pl", "PL"))
        while (true) {
            val now = Date()
            timeText = timeFormat.format(now)
            dateText = dateFormat.format(now)
            delay(5_000)
        }
    }

    var localOrder by remember(savedOrder) { mutableStateOf(savedOrder) }
    var localCustomizations by remember(savedCustomizations) { mutableStateOf(savedCustomizations) }
    var localPages by remember(savedPages) { mutableStateOf(savedPages.ifEmpty { listOf("Ekran 1", "Ekran 2", "Ekran 3") }) }

    val pagerState = rememberPagerState(pageCount = { localPages.size })
    val scope = rememberCoroutineScope()

    CameraMotionDetector(sensitivityPercent = sensitivity, onStatusChange = { motionStatus = it })

    val orderedDevices = remember(devices, localOrder) {
        if (localOrder.isEmpty()) devices
        else {
            val orderMap = localOrder.withIndex().associate { it.value to it.index }
            devices.sortedBy { orderMap[it.idx] ?: Int.MAX_VALUE }
        }
    }

    fun persist(
        order: List<String> = localOrder.ifEmpty { orderedDevices.map { it.idx } },
        customs: Map<String, TileCustomization> = localCustomizations,
        pages: List<String> = localPages
    ) {
        onSaveLayout(order, customs, pages)
    }

    fun moveDevice(deviceIdx: String, direction: Int) {
        val currentIds = orderedDevices.map { it.idx }.toMutableList()
        val currentIndex = currentIds.indexOf(deviceIdx)
        val targetIndex = currentIndex + direction
        if (currentIndex != -1 && targetIndex in currentIds.indices) {
            Collections.swap(currentIds, currentIndex, targetIndex)
            localOrder = currentIds
            persist(order = currentIds)
        }
    }

    fun updateCustomization(deviceIdx: String, transform: (TileCustomization) -> TileCustomization) {
        val current = localCustomizations[deviceIdx] ?: TileCustomization()
        val updatedMap = localCustomizations.toMutableMap().apply { put(deviceIdx, transform(current)) }
        localCustomizations = updatedMap
        persist(customs = updatedMap)
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF06080D))
            .background(
                Brush.radialGradient(
                    colors = listOf(Color(0xFF0F2942).copy(alpha = 0.55f), Color.Transparent),
                    center = Offset(300f, 120f),
                    radius = 900f
                )
            )
            .background(
                Brush.radialGradient(
                    colors = listOf(Color(0xFF2B193D).copy(alpha = 0.40f), Color.Transparent),
                    center = Offset(1250f, 750f),
                    radius = 950f
                )
            )
            .padding(20.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(26.dp))
                    .background(Color(0xFF131722).copy(alpha = 0.82f))
                    .border(
                        1.dp,
                        Brush.horizontalGradient(
                            listOf(NeonCyan.copy(alpha = 0.45f), Color.White.copy(alpha = 0.12f), NeonViolet.copy(alpha = 0.35f))
                        ),
                        RoundedCornerShape(26.dp)
                    )
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CameraPulseDot(status = motionStatus)
                        Text(
                            text = "SmartDom",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                            letterSpacing = 0.5.sp
                        )
                    }

                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(26.dp)
                            .background(Color.White.copy(alpha = 0.15f))
                    )

                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = timeText,
                            fontSize = 28.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            letterSpacing = (-0.5).sp
                        )
                        Text(
                            text = dateText,
                            fontSize = 13.sp,
                            color = Color.White.copy(alpha = 0.6f),
                            modifier = Modifier.padding(bottom = 4.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 24.dp)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        localPages.forEachIndexed { index, pageTitle ->
                            val isSelected = pagerState.currentPage == index
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(
                                        if (isSelected) NeonCyan.copy(alpha = 0.22f)
                                        else Color.White.copy(alpha = 0.05f)
                                    )
                                    .border(
                                        1.dp,
                                        if (isSelected) NeonCyan.copy(alpha = 0.65f) else Color.Transparent,
                                        CircleShape
                                    )
                                    .clickable {
                                        if (isEditMode && isSelected) {
                                            renamingPageIndex = index
                                        } else {
                                            scope.launch { pagerState.animateScrollToPage(index) }
                                        }
                                    }
                                    .padding(horizontal = 16.dp, vertical = 8.dp)
                            ) {
                                Text(
                                    text = pageTitle,
                                    fontSize = 14.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSelected) Color.White else Color.White.copy(alpha = 0.6f)
                                )
                                if (isEditMode && isSelected) {
                                    Icon(
                                        Icons.Rounded.Edit,
                                        contentDescription = "Zmień nazwę",
                                        tint = Color(0xFFFBBF24),
                                        modifier = Modifier.size(13.dp)
                                    )
                                }
                            }
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (isEditMode) {
                        OutlinedButton(
                            onClick = {
                                val newPages = localPages + "Ekran ${localPages.size + 1}"
                                localPages = newPages
                                persist(pages = newPages)
                                scope.launch { pagerState.animateScrollToPage(newPages.lastIndex) }
                            },
                            shape = CircleShape
                        ) {
                            Text("+ Ekran", fontSize = 12.sp, color = NeonCyan)
                        }

                        if (localPages.size > 1) {
                            OutlinedButton(
                                onClick = {
                                    val removedIdx = pagerState.currentPage
                                    val newPages = localPages.toMutableList().apply { removeAt(removedIdx) }
                                    val updatedCustoms = localCustomizations.mapValues { (_, c) ->
                                        when {
                                            c.pageIndex == removedIdx -> c.copy(pageIndex = 0)
                                            c.pageIndex > removedIdx -> c.copy(pageIndex = c.pageIndex - 1)
                                            else -> c
                                        }
                                    }
                                    localPages = newPages
                                    localCustomizations = updatedCustoms
                                    persist(customs = updatedCustoms, pages = newPages)
                                },
                                shape = CircleShape
                            ) {
                                Text("- Usuń", fontSize = 12.sp, color = Color(0xFFF87171))
                            }
                        }

                        OutlinedButton(
                            onClick = {
                                val defaultPages = listOf("Ekran 1", "Ekran 2", "Ekran 3")
                                localOrder = emptyList()
                                localCustomizations = emptyMap()
                                localPages = defaultPages
                                persist(order = emptyList(), customs = emptyMap(), pages = defaultPages)
                            },
                            shape = CircleShape
                        ) {
                            Text("Reset", fontSize = 12.sp, color = Color.White)
                        }
                    }

                    IconButton(onClick = { isEditMode = !isEditMode }) {
                        Icon(
                            imageVector = if (isEditMode) Icons.Rounded.Check else Icons.Rounded.Edit,
                            contentDescription = "Konfiguruj",
                            tint = if (isEditMode) Color(0xFFFBBF24) else Color.White.copy(alpha = 0.8f)
                        )
                    }

                    IconButton(onClick = onRefresh) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Odśwież",
                            tint = Color.White.copy(alpha = 0.8f)
                        )
                    }

                    IconButton(onClick = onLogout) {
                        Icon(
                            imageVector = Icons.Rounded.Logout,
                            contentDescription = "Wyloguj",
                            tint = Color.White.copy(alpha = 0.55f)
                        )
                    }
                }
            }
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize()
            ) { pageIndex ->
                val pageDevices = remember(orderedDevices, pageIndex, isEditMode, localCustomizations, localPages.size) {
                    orderedDevices.filter { dev ->
                        val custom = localCustomizations[dev.idx] ?: TileCustomization()
                        val targetPage = custom.pageIndex.coerceIn(0, localPages.lastIndex)
                        targetPage == pageIndex && (isEditMode || !custom.hidden)
                    }
                }

                if (pageDevices.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            text = "Brak kafelków na tym ekranie.\nKliknij ikonę ołówka u góry, aby przenieść tu urządzenia.",
                            color = Color.White.copy(alpha = 0.45f),
                            fontSize = 14.sp
                        )
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 240.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        itemsIndexed(
                            items = pageDevices,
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
                                totalPages = localPages.size,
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
                                onMoveToPage = { newPage ->
                                    updateCustomization(device.idx) { it.copy(pageIndex = newPage) }
                                },
                                onToggleSize = {
                                    updateCustomization(device.idx) { it.copy(spanWide = !it.spanWide) }
                                },
                                onCycleColor = {
                                    updateCustomization(device.idx) { current ->
                                        val themes = TileColorTheme.entries
                                        val nextIdx = (themes.indexOfFirst { it.name == current.colorName }.coerceAtLeast(0) + 1) % themes.size
                                        current.copy(colorName = themes[nextIdx].name)
                                    }
                                },
                                onToggleHidden = {
                                    updateCustomization(device.idx) { it.copy(hidden = !it.hidden) }
                                }
                            )
                        }
                    }
                }
            }
        }
        renamingPageIndex?.let { idx ->
            var tempName by remember { mutableStateOf(localPages.getOrElse(idx) { "Ekran ${idx + 1}" }) }
            AlertDialog(
                onDismissRequest = { renamingPageIndex = null },
                containerColor = Color(0xFF0F172A),
                shape = RoundedCornerShape(24.dp),
                title = { Text("Nazwa ekranu", color = Color.White, fontWeight = FontWeight.Bold) },
                text = {
                    OutlinedTextField(
                        value = tempName,
                        onValueChange = { tempName = it },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            if (tempName.isNotBlank()) {
                                val updated = localPages.toMutableList().apply { set(idx, tempName.trim()) }
                                localPages = updated
                                persist(pages = updated)
                            }
                            renamingPageIndex = null
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = NeonCyan, contentColor = Color.Black)
                    ) {
                        Text("Zapisz", fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { renamingPageIndex = null }) {
                        Text("Anuluj", color = Color.White.copy(alpha = 0.7f))
                    }
                }
            )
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
