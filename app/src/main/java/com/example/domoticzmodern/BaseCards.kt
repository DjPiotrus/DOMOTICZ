package com.example.domoticzmodern

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    glowBrush: Brush? = null,
    borderColor: Color = GlassBorder,
    isPressedEffect: Boolean = false,
    content: @Composable BoxScope.() -> Unit
) {
    val scale by animateFloatAsState(
        targetValue = if (isPressedEffect) 0.96f else 1f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 400f),
        label = "card3dScale"
    )

    val shape = RoundedCornerShape(26.dp)
    val surface3dBrush = Brush.linearGradient(
        colors = listOf(
            Color(0xFF1E293B).copy(alpha = 0.88f),
            Color(0xFF0F172A).copy(alpha = 0.95f),
            Color(0xFF090D16).copy(alpha = 0.98f)
        ),
        start = Offset(0f, 0f),
        end = Offset(400f, 400f)
    )

    val rimLightBrush = Brush.verticalGradient(
        colors = listOf(
            Color.White.copy(alpha = 0.32f),
            borderColor,
            Color.Black.copy(alpha = 0.6f)
        )
    )

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                shadowElevation = if (isPressedEffect) 8f else 24f
            }
            .shadow(
                elevation = if (isPressedEffect) 4.dp else 14.dp,
                shape = shape,
                ambientColor = Color.Black,
                spotColor = borderColor.copy(alpha = 0.45f)
            )
            .clip(shape)
            .background(surface3dBrush)
            .then(if (glowBrush != null) Modifier.background(glowBrush) else Modifier)
            .drawBehind {
                // Górny refleks świetlny 3D (efekt wypukłego szkła)
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color.White.copy(alpha = 0.14f), Color.Transparent),
                        startY = 0f,
                        endY = size.height * 0.35f
                    ),
                    cornerRadius = CornerRadius(26.dp.toPx(), 26.dp.toPx())
                )
            }
            .border(1.5.dp, rimLightBrush, shape)
            .padding(16.dp),
        content = content
    )
}

@Composable
fun MotionStatusBadge(status: MotionStatus) {
    val badgeColor = when (status) {
        MotionStatus.MOTION_DETECTED -> NeonEmerald
        MotionStatus.STANDBY -> NeonAmber
        MotionStatus.DISABLED -> Color.White.copy(alpha = 0.3f)
    }
    val label = when (status) {
        MotionStatus.MOTION_DETECTED -> "Ruch"
        MotionStatus.STANDBY -> "Czuwanie"
        MotionStatus.DISABLED -> "Kamera wył."
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .padding(top = 6.dp)
            .shadow(6.dp, CircleShape, spotColor = badgeColor)
            .clip(CircleShape)
            .background(
                Brush.horizontalGradient(
                    listOf(badgeColor.copy(alpha = 0.25f), badgeColor.copy(alpha = 0.10f))
                )
            )
            .border(1.dp, badgeColor.copy(alpha = 0.55f), CircleShape)
            .padding(horizontal = 12.dp, vertical = 5.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .shadow(4.dp, CircleShape, spotColor = badgeColor)
                .clip(CircleShape)
                .background(badgeColor)
        )
        Text(text = label, fontSize = 11.sp, color = Color.White, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun SmallEditAction(icon: ImageVector, tint: Color = Color.White, onClick: () -> Unit) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    Box(
        modifier = Modifier
            .size(28.dp)
            .shadow(if (isPressed) 1.dp else 4.dp, CircleShape)
            .clip(CircleShape)
            .background(
                Brush.verticalGradient(
                    listOf(Color.White.copy(alpha = 0.22f), Color.White.copy(alpha = 0.08f))
                )
            )
            .border(0.8.dp, Color.White.copy(alpha = 0.25f), CircleShape)
            .clickable(interactionSource = interactionSource, indication = null) { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
    }
}
