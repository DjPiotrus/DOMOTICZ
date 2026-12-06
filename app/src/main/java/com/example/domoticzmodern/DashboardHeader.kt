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
