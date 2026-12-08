package com.devrayan.pengu.ui.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.devrayan.pengu.ui.common.HapticFeedback.slightHapticFeedback
import kotlin.math.abs
import kotlinx.coroutines.launch

/**
 * SwiftUI-inspired spring specs and interactive gesture modifiers.
 */
object SwiftMotion {
    val PushIntSpring =
        spring(
            dampingRatio = 0.90f,
            stiffness = 620f,
            visibilityThreshold = IntOffset.VisibilityThreshold,
        )

    val SheetIntSpring =
        spring(
            dampingRatio = 0.90f,
            stiffness = 560f,
            visibilityThreshold = IntOffset.VisibilityThreshold,
        )

    val TabFadeSpring =
        spring<Float>(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = 750f,
        )

    val InteractiveSpring =
        spring<Float>(
            dampingRatio = 0.84f,
            stiffness = 650f,
        )

    val BouncyPressSpring =
        spring<Float>(
            dampingRatio = 0.65f,
            stiffness = 550f,
        )
}

/**
 * Interactive iOS-style left-edge swipe-back gesture.
 *
 * Only intercepts horizontal drags starting within [edgeWidth] of the left edge
 * when [enabled] is true, so inner horizontal carousels and lists remain unaffected.
 */
fun Modifier.swiftEdgeSwipeBack(
    enabled: Boolean,
    edgeWidth: Dp = 28.dp,
    onBack: () -> Unit,
): Modifier = composed {
    val density = LocalDensity.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val edgeWidthPx = with(density) { edgeWidth.toPx() }
    val dragOffsetX = remember { Animatable(0f) }
    var containerWidthPx by remember { mutableFloatStateOf(1080f) }

    LaunchedEffect(enabled) {
        if (!enabled && dragOffsetX.value != 0f) {
            dragOffsetX.snapTo(0f)
        }
    }

    this.onSizeChanged { size ->
        if (size.width > 0) containerWidthPx = size.width.toFloat()
    }
        .pointerInput(enabled, edgeWidthPx) {
            if (!enabled) return@pointerInput
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                if (down.position.x > edgeWidthPx) return@awaitEachGesture

                val velocityTracker = VelocityTracker()
                var totalDragX = 0f
                var isDragging = false

                val dragCompleted =
                    horizontalDrag(down.id) { change ->
                        val deltaX = change.positionChange().x
                        if (!isDragging && abs(totalDragX + deltaX) > 6f) {
                            isDragging = true
                        }
                        if (isDragging) {
                            totalDragX = (totalDragX + deltaX).coerceAtLeast(0f)
                            velocityTracker.addPosition(change.uptimeMillis, change.position)
                            change.consume()
                            scope.launch { dragOffsetX.snapTo(totalDragX) }
                        }
                    }

                if (isDragging) {
                    val velocityX = velocityTracker.calculateVelocity().x
                    val dismissThreshold = containerWidthPx * 0.28f
                    val shouldPop =
                        dragCompleted && (dragOffsetX.value >= dismissThreshold || velocityX >= 750f)

                    scope.launch {
                        if (shouldPop) {
                            view.slightHapticFeedback()
                            dragOffsetX.animateTo(
                                targetValue = containerWidthPx,
                                animationSpec = SwiftMotion.InteractiveSpring,
                            )
                            dragOffsetX.snapTo(0f)
                            onBack()
                        } else {
                            dragOffsetX.animateTo(
                                targetValue = 0f,
                                animationSpec = SwiftMotion.InteractiveSpring,
                            )
                        }
                    }
                }
            }
        }
        .graphicsLayer {
            translationX = dragOffsetX.value
        }
        .drawWithContent {
            drawContent()
            val offset = dragOffsetX.value
            if (offset > 1f) {
                val progress = (offset / containerWidthPx.coerceAtLeast(1f)).coerceIn(0f, 1f)
                val shadowAlpha = 0.22f * (1f - progress)
                val shadowWidth = 20.dp.toPx()
                drawRect(
                    brush =
                        Brush.horizontalGradient(
                            colors = listOf(Color.Transparent, Color.Black.copy(alpha = shadowAlpha)),
                            startX = -shadowWidth,
                            endX = 0f,
                        ),
                    topLeft = Offset(-shadowWidth, 0f),
                    size = Size(shadowWidth, size.height),
                )
            }
        }
}

/**
 * Tactile SwiftUI-style bouncy press scale animation.
 */
fun Modifier.swiftPressScale(
    interactionSource: MutableInteractionSource,
    pressedScale: Float = 0.96f,
): Modifier = composed {
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by
        animateFloatAsState(
            targetValue = if (isPressed) pressedScale else 1f,
            animationSpec = SwiftMotion.BouncyPressSpring,
            label = "swiftPressScale",
        )
    this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}
