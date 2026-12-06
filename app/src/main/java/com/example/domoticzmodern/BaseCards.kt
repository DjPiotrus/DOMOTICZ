package com.example.domoticzmodern

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    glowBrush: Brush? = null,
    borderColor: Color = Color.White.copy(alpha = 0.14f),
    isPressedEffect: Boolean = false,
    content: @Composable BoxScope.() -> Unit
) {
    val scale by animateFloatAsState(
        targetValue = if (isPressedEffect) 0.98f else 1f,
        animationSpec = spring(dampingRatio = 0.75f, stiffness = 450f),
        label = "frostedScale"
    )

    val shape = RoundedCornerShape(24.dp)
    val frostedBg = Brush.verticalGradient(
        colors = listOf(
            Color(0xFF23252C).copy(alpha = 0.78f),
            Color(0xFF181A20).copy(alpha = 0.86f)
        )
    )

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .shadow(
                elevation = 10.dp,
                shape = shape,
                ambientColor = Color.Black.copy(alpha = 0.65f),
                spotColor = Color.Black.copy(alpha = 0.65f)
            )
            .clip(shape)
            .background(frostedBg)
            .then(if (glowBrush != null) Modifier.background(glowBrush) else Modifier)
            .border(1.dp, borderColor, shape)
            .padding(18.dp),
        content = content
    )
}

@Composable
fun FrostedSliderBar(
    level: Int,
    accentColor: Color,
    onLevelChanged: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    var currentProgress by remember(level) { mutableFloatStateOf((level.coerceIn(0, 100)) / 100f) }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(38.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(accentColor.copy(alpha = 0.22f))
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val newPct = ((offset.x / size.width).coerceIn(0f, 1f) * 100f).roundToInt()
                    currentProgress = newPct / 100f
                    onLevelChanged(newPct)
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        val newPct = ((change.position.x / size.width).coerceIn(0f, 1f) * 100f).roundToInt()
                        currentProgress = newPct / 100f
                    },
                    onDragEnd = {
                        onLevelChanged((currentProgress * 100f).roundToInt())
                    }
                )
            }
    ) {
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .fillMaxWidth(currentProgress.coerceIn(0.04f, 1f))
                .clip(RoundedCornerShape(12.dp))
                .background(
                    Brush.horizontalGradient(
                        listOf(accentColor.copy(alpha = 0.85f), accentColor)
                    )
                )
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 6.dp)
                    .width(4.dp)
                    .height(18.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.85f))
            )
        }
    }
}

@Composable
fun TopSensorChip(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    value: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .clip(CircleShape)
            .background(Color(0xFF1F2128).copy(alpha = 0.82f))
            .border(1.dp, Color.White.copy(alpha = 0.12f), CircleShape)
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(24.dp)
                .clip(CircleShape)
                .background(iconTint.copy(alpha = 0.22f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(14.dp))
        }
        Column {
            Text(text = title, fontSize = 10.sp, color = Color.White.copy(alpha = 0.55f), lineHeight = 11.sp)
            Text(text = value, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White, lineHeight = 14.sp)
        }
    }
}

@Composable
fun MotionStatusBadge(status: MotionStatus) {
    val badgeColor = when (status) {
        MotionStatus.MOTION_DETECTED -> Color(0xFF34D399)
        MotionStatus.STANDBY -> Color(0xFFFBBF24)
        MotionStatus.DISABLED -> Color.White.copy(alpha = 0.4f)
    }
    val label = when (status) {
        MotionStatus.MOTION_DETECTED -> "Wykryto ruch"
        MotionStatus.STANDBY -> "Kamera aktywna"
        MotionStatus.DISABLED -> "Kamera wył."
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .clip(CircleShape)
            .background(badgeColor.copy(alpha = 0.16f))
            .border(1.dp, badgeColor.copy(alpha = 0.45f), CircleShape)
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(badgeColor)
        )
        Text(text = label, fontSize = 12.sp, color = Color.White, fontWeight = FontWeight.Medium)
    }
}

@Composable
fun SmallEditAction(icon: ImageVector, tint: Color = Color.White, onClick: () -> Unit) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    Box(
        modifier = Modifier
            .size(30.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = if (isPressed) 0.28f else 0.14f))
            .border(1.dp, Color.White.copy(alpha = 0.2f), CircleShape)
            .clickable(interactionSource = interactionSource, indication = null) { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
    }
}
