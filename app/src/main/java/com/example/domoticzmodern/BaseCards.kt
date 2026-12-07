package com.example.domoticzmodern

import androidx.compose.animation.core.*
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
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

val CoralAmber = Color(0xFFFBBF24)
val ElectricCyan = Color(0xFF38BDF8)
val AuroraEmerald = Color(0xFF10B981)
val DeepObsidian = Color(0xFF050811)
val GraphiteCardBg = Color(0xFF131B2E)

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    glowBrush: Brush? = null,
    borderBrush: Brush = Brush.verticalGradient(
        listOf(Color.White.copy(alpha = 0.28f), Color.White.copy(alpha = 0.06f))
    ),
    isPressedEffect: Boolean = false,
    contentPadding: PaddingValues = PaddingValues(13.dp),
    content: @Composable BoxScope.() -> Unit
) {
    val scale by animateFloatAsState(
        targetValue = if (isPressedEffect) 0.97f else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 480f),
        label = "spatialScale"
    )

    val shape = RoundedCornerShape(24.dp)
    val frostedGlass = Brush.verticalGradient(
        colors = listOf(
            Color(0xFF1B253B).copy(alpha = 0.62f),
            Color(0xFF0D1322).copy(alpha = 0.78f)
        )
    )

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .shadow(
                elevation = 14.dp,
                shape = shape,
                ambientColor = Color.Black.copy(alpha = 0.65f),
                spotColor = Color.Black.copy(alpha = 0.65f)
            )
            .clip(shape)
            .background(frostedGlass)
            .then(if (glowBrush != null) Modifier.background(glowBrush) else Modifier)
            .border(1.1.dp, borderBrush, shape)
            .padding(contentPadding),
        content = content
    )
}

@Composable
fun CameraPulseDot(status: MotionStatus) {
    val dotColor = when (status) {
        MotionStatus.MOTION_DETECTED -> AuroraEmerald
        MotionStatus.STANDBY -> CoralAmber
        MotionStatus.DISABLED -> Color.White.copy(alpha = 0.25f)
    }

    val infiniteTransition = rememberInfiniteTransition(label = "camPulse")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = if (status == MotionStatus.MOTION_DETECTED) 1.75f else 1.2f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (status == MotionStatus.MOTION_DETECTED) 650 else 1800),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseScale"
    )

    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(18.dp)) {
        if (status != MotionStatus.DISABLED) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .scale(pulseScale)
                    .clip(CircleShape)
                    .background(dotColor.copy(alpha = 0.35f))
            )
        }
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(dotColor)
        )
    }
}
@Composable
fun SpatialFullTileSlider(
    level: Int,
    accentColor: Color,
    onLevelChanged: (Int) -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.(Int) -> Unit
) {
    var currentProgress by remember(level) { mutableFloatStateOf((level.coerceIn(0, 100)) / 100f) }
    val animatedProgress by animateFloatAsState(
        targetValue = currentProgress,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = 500f),
        label = "spatialFill"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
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
        if (animatedProgress > 0.01f) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(animatedProgress.coerceIn(0.06f, 1f))
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                accentColor.copy(alpha = 0.42f),
                                accentColor.copy(alpha = 0.20f)
                            )
                        )
                    )
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .fillMaxHeight()
                        .width(2.dp)
                        .background(accentColor.copy(alpha = 0.75f))
                )
            }
        }

        Box(modifier = Modifier.fillMaxSize().padding(13.dp)) {
            content((currentProgress * 100f).roundToInt())
        }
    }
}

@Composable
fun SmallEditAction(icon: ImageVector, tint: Color = Color.White, onClick: () -> Unit) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    Box(
        modifier = Modifier
            .size(28.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = if (isPressed) 0.28f else 0.14f))
            .border(1.dp, Color.White.copy(alpha = 0.25f), CircleShape)
            .clickable(interactionSource = interactionSource, indication = null) { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(15.dp))
    }
}
