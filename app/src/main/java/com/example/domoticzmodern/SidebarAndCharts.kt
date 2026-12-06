package com.example.domoticzmodern

import androidx.compose.animation.core.*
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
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
            val y = size.height - ((point - minVal) / range) * (size.height * 0.82f) - (size.height * 0.08f)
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
            brush = Brush.verticalGradient(listOf(lineColor.copy(alpha = 0.35f), Color.Transparent))
        )
        // Poświata 3D pod linią wykresu
        drawPath(
            path = linePath,
            color = lineColor.copy(alpha = 0.4f),
            style = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        drawPath(
            path = linePath,
            color = Color.White.copy(alpha = 0.95f),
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

    val infiniteTransition = rememberInfiniteTransition(label = "orb3d")
    val glowAlpha by infiniteTransition.animateFloat(
        initialValue = 0.25f,
        targetValue = 0.55f,
        animationSpec = infiniteRepeatable(tween(2400, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "orbGlow"
    )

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
                fontSize = 50.sp,
                fontWeight = FontWeight.Light,
                color = Color.White,
                letterSpacing = (-1.5).sp,
                modifier = Modifier.clickable { onLogout() }
            )
            Text(text = dateText, fontSize = 13.sp, color = Color.White.copy(alpha = 0.65f))
            MotionStatusBadge(status = motionStatus)
        }

        // Przestrzenna sfera 3D z poświatą
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(152.dp)
                .shadow(18.dp, CircleShape, spotColor = NeonCyan.copy(alpha = 0.6f))
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        colors = listOf(Color(0xFF1E293B), Color(0xFF0B1120)),
                        center = Offset(55f, 45f),
                        radius = 160f
                    )
                )
                .border(1.5.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.35f), NeonCyan.copy(alpha = 0.3f))), CircleShape)
        ) {
            Canvas(modifier = Modifier.fillMaxSize().padding(10.dp)) {
                val stroke = 10.dp.toPx()
                drawArc(
                    color = Color.Black.copy(alpha = 0.45f),
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    style = Stroke(width = stroke)
                )
                drawArc(
                    brush = Brush.sweepGradient(listOf(NeonCyan, NeonEmerald, NeonAmber, NeonCyan)),
                    startAngle = -90f,
                    sweepAngle = 255f,
                    useCenter = false,
                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(powerLabel, fontSize = 11.sp, color = NeonAmber, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(powerValue, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = Color.White, maxLines = 1)
                Text("DOMOTICZ 3D", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = NeonCyan.copy(alpha = glowAlpha + 0.4f))
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxWidth().heightIn(max = 185.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            items(categories) { category ->
                val isSelected = category == selectedCategory
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(42.dp)
                        .shadow(if (isSelected) 10.dp else 4.dp, CircleShape, spotColor = if (isSelected) NeonCyan else Color.Black)
                        .clip(CircleShape)
                        .background(
                            if (isSelected) Brush.horizontalGradient(listOf(NeonCyan.copy(alpha = 0.35f), NeonViolet.copy(alpha = 0.25f)))
                            else Brush.verticalGradient(listOf(Color(0xFF1E293B), Color(0xFF0F172A)))
                        )
                        .border(
                            1.2.dp,
                            if (isSelected) Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.7f), NeonCyan))
                            else Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.18f), Color.Black.copy(alpha = 0.4f))),
                            CircleShape
                        )
                        .clickable { onSelectCategory(category) }
                ) {
                    Text(
                        text = category,
                        color = if (isSelected) Color.White else Color.White.copy(alpha = 0.7f),
                        fontSize = 13.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
