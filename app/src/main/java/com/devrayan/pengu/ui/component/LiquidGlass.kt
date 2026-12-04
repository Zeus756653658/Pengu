package com.devrayan.pengu.ui.component

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.devrayan.pengu.ui.common.LocalDarkTheme
import com.devrayan.pengu.ui.common.intState
import com.devrayan.pengu.util.PENGU_GLASS_STYLE

/**
 * Applies either Liquid Glass (0: translucent optical depth + diagonal specular rim + spring bounce)
 * or Frosted Glass (1: matte frosted surface + soft uniform border) based on user's Look & Feel setting.
 */
fun Modifier.liquidGlass(
    shape: Shape = CircleShape,
    tint: Color = Color.Unspecified,
    elevation: Dp = 16.dp,
    interactive: Boolean = false,
    interactionSource: InteractionSource? = null,
): Modifier = composed {
    val isDark = LocalDarkTheme.current.isDarkTheme()
    val glassStyle by PENGU_GLASS_STYLE.intState
    val isLiquid = glassStyle == 0

    val isPressed =
        if (interactive && interactionSource != null) {
            interactionSource.collectIsPressedAsState().value
        } else false

    val pressScale by
        animateFloatAsState(
            targetValue = if (isPressed) (if (isLiquid) 0.97f else 0.99f) else 1f,
            animationSpec =
                spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMedium,
                ),
            label = "liquidGlassScale",
        )

    val baseBrush =
        if (isLiquid) {
            if (isDark) {
                Brush.verticalGradient(
                    listOf(
                        Color(0xFF232634).copy(alpha = 0.80f),
                        Color(0xFF151722).copy(alpha = 0.86f),
                    )
                )
            } else {
                Brush.verticalGradient(
                    listOf(
                        Color(0xFFFFFFFF).copy(alpha = 0.88f),
                        Color(0xFFF3F6FC).copy(alpha = 0.80f),
                    )
                )
            }
        } else {
            val matteColor =
                if (isDark) Color(0xFF1A1B24).copy(alpha = 0.95f)
                else Color(0xFFF8FAFC).copy(alpha = 0.96f)
            Brush.verticalGradient(listOf(matteColor, matteColor))
        }

    val rimBrush =
        if (isLiquid) {
            if (isDark) {
                Brush.linearGradient(
                    listOf(
                        Color.White.copy(alpha = if (isPressed) 0.44f else 0.32f),
                        Color.White.copy(alpha = 0.06f),
                        Color.White.copy(alpha = 0.16f),
                    )
                )
            } else {
                Brush.linearGradient(
                    listOf(
                        Color.White.copy(alpha = 0.96f),
                        Color.Black.copy(alpha = 0.07f),
                        Color.White.copy(alpha = 0.72f),
                    )
                )
            }
        } else {
            val softBorder =
                if (isDark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.07f)
            Brush.linearGradient(listOf(softBorder, softBorder))
        }

    this.scale(pressScale)
        .shadow(
            elevation = if (isLiquid) elevation else (elevation * 0.65f),
            shape = shape,
            spotColor = Color.Black.copy(alpha = if (isDark) 0.45f else 0.18f),
            ambientColor = Color.Black.copy(alpha = if (isDark) 0.30f else 0.10f),
        )
        .clip(shape)
        .background(baseBrush)
        .then(
            if (tint != Color.Unspecified) {
                Modifier.background(tint.copy(alpha = if (isDark) 0.16f else 0.10f))
            } else Modifier
        )
        .border(width = if (isLiquid) 1.dp else 0.8.dp, brush = rimBrush, shape = shape)
}
