package com.example.domoticzmodern

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.*

@Composable
fun TileSparkline(points: List<Float>, lineColor: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        if (points.size < 2) return@Canvas
        val minVal = points.min()
        val maxVal = points.max()
        val range = (maxVal - minVal).takeIf { it > 0f } ?: 1f
        val stepX = size.width / (points.size - 1)

        val linePath = Path()
        val fillPath = Path()

        points.forEachIndexed { index, point ->
            val x = index * stepX
            val y = size.height - ((point - minVal) / range) * (size.height * 0.85f) - (size.height * 0.05f)
            if (index == 0) {
                linePath.moveTo(x, y)
                fillPath.moveTo(x, size.height)
                fillPath.lineTo(x, y)
            } else {
                linePath.lineTo(x, y)
                fillPath.lineTo(x, y)
            }
        }

        fillPath.lineTo(size.width, size.height)
        fillPath.close()

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(listOf(lineColor.copy(alpha = 0.28f), Color.Transparent))
        )
        drawPath(
            path = linePath,
            color = lineColor,
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}

@Composable
fun LeftSidebar(
    modifier: Modifier = Modifier,
    categories: List<String>,
    selectedCategory: String,
    motionStatus: MotionStatus,
    powerValue: String,
    powerLabel: String,
    onSelectCategory: (String) -> Unit,
    onLogout: () -> Unit
) {
    var timeText by remember { mutableStateOf("20:13") }
    var dateText by remember { mutableStateOf("Sobota, 5 Gru") }

    LaunchedEffect(Unit) {
        val timeFormat = SimpleDateFormat("HH:mm", Locale("pl", "PL"))
        val dateFormat = SimpleDateFormat("EEEE, d MMM", Locale("pl", "PL"))
        while (true) {
            val now = Date()
            timeText = timeFormat.format(now)
            dateText = dateFormat.format(now).replaceFirstChar { it.uppercase() }
            delay(10_000)
        }
    }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.SpaceBetween,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = timeText,
                fontSize = 48.sp,
                fontWeight = FontWeight.Light,
                color = Color.White,
                letterSpacing = (-1).sp,
                modifier = Modifier.clickable { onLogout() }
            )
            Text(text = dateText, fontSize = 13.sp, color = Color.White.copy(alpha = 0.6f))
            MotionStatusBadge(status = motionStatus)
        }

        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(140.dp)) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val stroke = 9.dp.toPx()
                drawArc(
                    color = Color.White.copy(alpha = 0.08f),
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    style = Stroke(width = stroke)
                )
                drawArc(
                    brush = Brush.sweepGradient(listOf(NeonCyan, NeonAmber, NeonCyan)),
                    startAngle = -90f,
                    sweepAngle = 240f,
                    useCenter = false,
                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(powerLabel, fontSize = 11.sp, color = NeonAmber, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(powerValue, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1)
                Text("Domoticz", fontSize = 11.sp, color = NeonCyan)
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxWidth().heightIn(max = 180.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(categories) { category ->
                val isSelected = category == selectedCategory
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(40.dp)
                        .clip(CircleShape)
                        .background(if (isSelected) NeonCyan.copy(alpha = 0.18f) else GlassSurface)
                        .border(1.dp, if (isSelected) NeonCyan else GlassBorder, CircleShape)
                        .clickable { onSelectCategory(category) }
                ) {
                    Text(
                        text = category,
                        color = if (isSelected) Color.White else Color.White.copy(alpha = 0.65f),
                        fontSize = 13.sp,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
