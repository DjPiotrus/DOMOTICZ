package com.example.domoticzmodern

import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp

@Composable
fun DashboardDeviceGrid(
    selectedCategory: String = "Ulubione",
    devices: List<DomoticzDevice>,
    historyMap: Map<String, List<Float>>,
    customizations: Map<String, TileCustomization>,
    isEditMode: Boolean,
    onDeviceClick: (DomoticzDevice) -> Unit,
    onDeviceLongClick: (DomoticzDevice) -> Unit,
    onMoveDevice: (String, Int) -> Unit,
    onToggleSize: (String) -> Unit,
    onCycleColor: (String) -> Unit,
    onToggleHidden: (String) -> Unit
) {
    AnimatedContent(
        targetState = selectedCategory,
        transitionSpec = {
            (fadeIn(animationSpec = tween(280)) + scaleIn(initialScale = 0.94f, animationSpec = tween(280)))
                .togetherWith(fadeOut(animationSpec = tween(180)) + scaleOut(targetScale = 1.04f, animationSpec = tween(180)))
        },
        label = "room3dTransition",
        modifier = Modifier.fillMaxSize()
    ) { _ ->
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 195.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    cameraDistance = 16f * density
                    transformOrigin = TransformOrigin.Center
                }
        ) {
            itemsIndexed(
                items = devices,
                key = { _, dev -> dev.idx },
                span = { _, dev ->
                    GridItemSpan(if (customizations[dev.idx]?.spanWide == true) 2 else 1)
                }
            ) { _, device ->
                val custom = customizations[device.idx] ?: TileCustomization()
                SmartDeviceTile(
                    device = device,
                    historyPoints = historyMap[device.idx] ?: emptyList(),
                    customization = custom,
                    isEditMode = isEditMode,
                    onClick = { onDeviceClick(device) },
                    onLongClick = { onDeviceLongClick(device) },
                    onMoveLeft = { onMoveDevice(device.idx, -1) },
                    onMoveRight = { onMoveDevice(device.idx, 1) },
                    onToggleSize = { onToggleSize(device.idx) },
                    onCycleColor = { onCycleColor(device.idx) },
                    onToggleHidden = { onToggleHidden(device.idx) }
                )
            }
        }
    }
}
