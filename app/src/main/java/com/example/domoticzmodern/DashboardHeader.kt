package com.example.domoticzmodern

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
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
    categories: List<String>,
    selectedCategory: String,
    onSelectCategory: (String) -> Unit,
    tempSummary: String?,
    humiditySummary: String?,
    isEditMode: Boolean,
    onToggleEditMode: () -> Unit,
    onResetLayout: () -> Unit,
    onRefresh: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(22.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                categories.forEach { cat ->
                    val isSelected = cat == selectedCategory
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.clickable { onSelectCategory(cat) }
                    ) {
                        Text(
                            text = cat,
                            fontSize = 15.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = if (isSelected) Color.White else Color.White.copy(alpha = 0.55f)
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Surface(
                            modifier = Modifier.width(if (isSelected) 28.dp else 0.dp).height(2.5.dp),
                            color = if (isSelected) Color.White else Color.Transparent,
                            shape = CircleShape
                        ) {}
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                if (isEditMode) {
                    OutlinedButton(onClick = onResetLayout, shape = CircleShape) {
                        Text("Resetuj", fontSize = 12.sp, color = Color.White)
                    }
                }

                IconButton(onClick = onToggleEditMode) {
                    Icon(
                        imageVector = if (isEditMode) Icons.Rounded.Check else Icons.Rounded.Edit,
                        contentDescription = "Edytuj układ",
                        tint = if (isEditMode) Color(0xFFFBBF24) else Color.White.copy(alpha = 0.75f)
                    )
                }

                IconButton(onClick = onRefresh) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Odśwież",
                        tint = Color.White.copy(alpha = 0.75f)
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TopSensorChip(
                icon = Icons.Rounded.Home,
                iconTint = Color(0xFF34D399),
                title = "System",
                value = "Połączono"
            )
            if (tempSummary != null) {
                TopSensorChip(
                    icon = Icons.Rounded.Thermostat,
                    iconTint = Color(0xFFFBBF24),
                    title = "Temperatura",
                    value = tempSummary
                )
            }
            if (humiditySummary != null) {
                TopSensorChip(
                    icon = Icons.Rounded.WaterDrop,
                    iconTint = Color(0xFF38BDF8),
                    title = "Wilgotność",
                    value = humiditySummary
                )
            }
        }
    }
}
