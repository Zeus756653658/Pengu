package com.devrayan.pengu.ui.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Subscriptions
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.HourglassTop
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Subscriptions
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import com.devrayan.pengu.ui.common.HapticFeedback.slightHapticFeedback
import com.devrayan.pengu.ui.common.LocalDarkTheme
import com.devrayan.pengu.ui.common.Route
import com.devrayan.pengu.ui.common.intState
import com.devrayan.pengu.util.PENGU_GLASS_STYLE
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

data class BottomNavItem(
    val route: String,
    val title: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
)

val BottomNavItems =
    listOf(
        BottomNavItem(
            route = Route.HOME,
            title = "Home",
            selectedIcon = Icons.Filled.Home,
            unselectedIcon = Icons.Outlined.Home,
        ),
        BottomNavItem(
            route = Route.DOWNLOAD_QUEUE,
            title = "Progress",
            selectedIcon = Icons.Filled.HourglassTop,
            unselectedIcon = Icons.Outlined.HourglassTop,
        ),
        BottomNavItem(
            route = Route.DOWNLOADS,
            title = "Downloads",
            selectedIcon = Icons.Filled.Subscriptions,
            unselectedIcon = Icons.Outlined.Subscriptions,
        ),
        BottomNavItem(
            route = Route.MUSIC,
            title = "Music",
            selectedIcon = Icons.Filled.MusicNote,
            unselectedIcon = Icons.Outlined.MusicNote,
        ),
        BottomNavItem(
            route = Route.SETTINGS_PAGE,
            title = "Settings",
            selectedIcon = Icons.Filled.Settings,
            unselectedIcon = Icons.Outlined.Settings,
        ),
    )

/**
 * Instagram-inspired Liquid Glass Floating Capsule Bottom Navigation Bar.
 *
 * Features a translucent glass capsule with specular highlights and realistic depth, minimal white
 * icons with uniform spacing, real-time finger-tracking horizontal swipe gestures, organic elastic
 * pill morphing, spring-based snapping, and zero-recomposition GPU-layer animations.
 */
@Composable
fun PenguBottomBar(
    modifier: Modifier = Modifier,
    currentRoute: String?,
    onNavigate: (String) -> Unit,
) {
    val isDark = LocalDarkTheme.current.isDarkTheme()
    val glassStyle by PENGU_GLASS_STYLE.intState
    val isLiquid = glassStyle == 0
    val view = LocalView.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    val selectedIndex =
        BottomNavItems.indexOfFirst { item ->
                when (item.route) {
                    Route.HOME -> currentRoute == Route.HOME
                    Route.DOWNLOAD_QUEUE ->
                        currentRoute == Route.DOWNLOAD_QUEUE ||
                            currentRoute?.startsWith(Route.TASK_LIST) == true ||
                            currentRoute?.startsWith(Route.TASK_LOG) == true
                    Route.DOWNLOADS -> currentRoute == Route.DOWNLOADS
                    Route.MUSIC -> currentRoute == Route.MUSIC
                    Route.SETTINGS_PAGE ->
                        currentRoute == Route.SETTINGS_PAGE || currentRoute?.startsWith("settings") == true
                    else -> currentRoute == item.route
                }
            }
            .coerceAtLeast(0)

    val latestSelectedIndex by rememberUpdatedState(selectedIndex)
    val latestCurrentRoute by rememberUpdatedState(currentRoute)
    val latestOnNavigate by rememberUpdatedState(onNavigate)

    // Capsule & Glass Brushes (translucent smoky Liquid Glass so white icons stay crisp in all themes)
    val capsuleBackground =
        remember(isDark, isLiquid) {
            if (isLiquid) {
                Brush.verticalGradient(
                    listOf(
                        Color(0xFF1F222A).copy(alpha = if (isDark) 0.72f else 0.76f),
                        Color(0xFF111319).copy(alpha = if (isDark) 0.82f else 0.84f),
                    )
                )
            } else {
                val matte = Color(0xFF181A22).copy(alpha = 0.92f)
                Brush.verticalGradient(listOf(matte, matte))
            }
        }

    val capsuleTopHighlight =
        remember(isLiquid) {
            Brush.verticalGradient(
                listOf(
                    Color.White.copy(alpha = if (isLiquid) 0.16f else 0.06f),
                    Color.Transparent,
                    Color.White.copy(alpha = if (isLiquid) 0.05f else 0.0f),
                )
            )
        }

    val capsuleRimBorder =
        remember(isLiquid) {
            if (isLiquid) {
                Brush.linearGradient(
                    listOf(
                        Color.White.copy(alpha = 0.44f),
                        Color.White.copy(alpha = 0.10f),
                        Color.White.copy(alpha = 0.24f),
                    )
                )
            } else {
                val soft = Color.White.copy(alpha = 0.14f)
                Brush.linearGradient(listOf(soft, soft))
            }
        }

    val activePillFill =
        remember(isLiquid) {
            if (isLiquid) {
                Brush.verticalGradient(
                    listOf(
                        Color.White.copy(alpha = 0.26f),
                        Color.White.copy(alpha = 0.13f),
                        Color.White.copy(alpha = 0.19f),
                    )
                )
            } else {
                val mattePill = Color.White.copy(alpha = 0.18f)
                Brush.verticalGradient(listOf(mattePill, mattePill))
            }
        }

    val activePillRim =
        remember(isLiquid) {
            if (isLiquid) {
                Brush.linearGradient(
                    listOf(
                        Color.White.copy(alpha = 0.82f),
                        Color.White.copy(alpha = 0.18f),
                        Color.White.copy(alpha = 0.52f),
                    )
                )
            } else {
                val soft = Color.White.copy(alpha = 0.30f)
                Brush.linearGradient(listOf(soft, soft))
            }
        }

    var trackWidthPx by remember { mutableFloatStateOf(0f) }
    val tabCount = BottomNavItems.size
    val slotWidthPx = if (trackWidthPx > 0f) trackWidthPx / tabCount else 0f

    var isDragging by remember { mutableStateOf(false) }
    var hoveredIndex by remember { mutableIntStateOf(selectedIndex) }
    var dragVelocityBoost by remember { mutableFloatStateOf(0f) }

    val pillOffsetPx = remember { Animatable(0f) }
    val snapSpring = remember { spring<Float>(dampingRatio = 0.68f, stiffness = 380f) }

    val morphFactorState =
        animateFloatAsState(
            targetValue = if (isDragging) (0.30f + dragVelocityBoost).coerceIn(0.30f, 1f) else 0f,
            animationSpec =
                spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMedium,
                ),
            label = "liquidPillMorph",
        )

    // Synchronize pill position with selected tab whenever route or layout width changes
    LaunchedEffect(selectedIndex, slotWidthPx, isDragging) {
        if (isDragging || slotWidthPx <= 0f) return@LaunchedEffect
        hoveredIndex = selectedIndex
        val targetX = selectedIndex * slotWidthPx
        if (pillOffsetPx.value == 0f && selectedIndex == 0) {
            pillOffsetPx.snapTo(0f)
        } else {
            pillOffsetPx.animateTo(targetX, snapSpring)
        }
    }

    fun navigateSafely(targetIndex: Int) {
        val clamped = targetIndex.coerceIn(0, BottomNavItems.lastIndex)
        val route = BottomNavItems[clamped].route
        if (clamped != latestSelectedIndex && latestCurrentRoute != route) {
            view.slightHapticFeedback()
            latestOnNavigate(route)
        }
    }

    Box(
        modifier =
            modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            contentAlignment = Alignment.CenterStart,
            modifier =
                Modifier.widthIn(max = 360.dp)
                    .fillMaxWidth()
                    .height(60.dp)
                    .shadow(
                        elevation = if (isLiquid) 20.dp else 12.dp,
                        shape = CircleShape,
                        spotColor = Color.Black.copy(alpha = 0.48f),
                        ambientColor = Color.Black.copy(alpha = 0.28f),
                    )
                    .clip(CircleShape)
                    .background(capsuleBackground)
                    .background(capsuleTopHighlight)
                    .border(
                        width = if (isLiquid) 1.dp else 0.8.dp,
                        brush = capsuleRimBorder,
                        shape = CircleShape,
                    )
                    .padding(5.dp)
                    .onSizeChanged { size ->
                        val newWidth = size.width.toFloat()
                        if (newWidth != trackWidthPx && newWidth > 0f) {
                            trackWidthPx = newWidth
                            val initialSlot = newWidth / tabCount
                            scope.launch { pillOffsetPx.snapTo(latestSelectedIndex * initialSlot) }
                        }
                    }
                    .pointerInput(tabCount) {
                        detectHorizontalDragGestures(
                            onDragStart = {
                                if (slotWidthPx <= 0f) return@detectHorizontalDragGestures
                                isDragging = true
                                hoveredIndex = latestSelectedIndex
                                dragVelocityBoost = 0.25f
                            },
                            onHorizontalDrag = { change, dragAmount ->
                                change.consume()
                                if (slotWidthPx <= 0f) return@detectHorizontalDragGestures

                                val maxX = (tabCount - 1) * slotWidthPx
                                val rawNext = pillOffsetPx.value + dragAmount
                                val bounded =
                                    when {
                                        rawNext < 0f -> rawNext * 0.22f
                                        rawNext > maxX -> maxX + (rawNext - maxX) * 0.22f
                                        else -> rawNext
                                    }

                                dragVelocityBoost = (abs(dragAmount) / 24f).coerceIn(0f, 0.70f)

                                val nearest =
                                    (bounded / slotWidthPx)
                                        .roundToInt()
                                        .coerceIn(0, BottomNavItems.lastIndex)
                                if (nearest != hoveredIndex) {
                                    hoveredIndex = nearest
                                    view.slightHapticFeedback()
                                }

                                scope.launch { pillOffsetPx.snapTo(bounded) }
                            },
                            onDragEnd = {
                                if (slotWidthPx <= 0f) {
                                    isDragging = false
                                    dragVelocityBoost = 0f
                                    return@detectHorizontalDragGestures
                                }
                                val targetIdx =
                                    (pillOffsetPx.value / slotWidthPx)
                                        .roundToInt()
                                        .coerceIn(0, BottomNavItems.lastIndex)
                                isDragging = false
                                dragVelocityBoost = 0f
                                scope.launch {
                                    pillOffsetPx.animateTo(targetIdx * slotWidthPx, snapSpring)
                                }
                                navigateSafely(targetIdx)
                            },
                            onDragCancel = {
                                isDragging = false
                                dragVelocityBoost = 0f
                                if (slotWidthPx > 0f) {
                                    scope.launch {
                                        pillOffsetPx.animateTo(
                                            latestSelectedIndex * slotWidthPx,
                                            snapSpring,
                                        )
                                    }
                                }
                            },
                        )
                    },
        ) {
            // Sliding Liquid Glass Active Pill (GPU-accelerated graphicsLayer, 0 recompositions on drag)
            if (slotWidthPx > 0f) {
                val pillWidthDp = with(density) { slotWidthPx.toDp() }
                Box(
                    modifier =
                        Modifier.graphicsLayer {
                                val morph = morphFactorState.value
                                translationX = pillOffsetPx.value
                                transformOrigin = TransformOrigin.Center
                                scaleX = 1f + morph * 0.16f
                                scaleY = 1f - morph * 0.06f
                            }
                            .width(pillWidthDp)
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .background(activePillFill)
                            .border(
                                width = if (isDragging) 1.35.dp else 1.05.dp,
                                brush = activePillRim,
                                shape = CircleShape,
                            )
                )
            }

            // Minimal White Icons Row (uniform equal-width slots)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxSize(),
            ) {
                BottomNavItems.forEachIndexed { index, item ->
                    val isSelected = index == selectedIndex
                    val isHighlighted = if (isDragging) index == hoveredIndex else isSelected
                    val iconScaleState =
                        animateFloatAsState(
                            targetValue =
                                when {
                                    isHighlighted && isDragging -> 1.14f
                                    isHighlighted -> 1.04f
                                    else -> 1.0f
                                },
                            animationSpec =
                                spring(
                                    dampingRatio = Spring.DampingRatioMediumBouncy,
                                    stiffness = Spring.StiffnessMedium,
                                ),
                            label = "navIconScale",
                        )

                    Box(
                        contentAlignment = Alignment.Center,
                        modifier =
                            Modifier.weight(1f)
                                .fillMaxHeight()
                                .clip(CircleShape)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                ) {
                                    navigateSafely(index)
                                },
                    ) {
                        Icon(
                            imageVector =
                                if (isHighlighted) item.selectedIcon else item.unselectedIcon,
                            contentDescription = item.title,
                            tint =
                                if (isHighlighted) Color.White else Color.White.copy(alpha = 0.78f),
                            modifier =
                                Modifier.size(23.dp).graphicsLayer {
                                    val s = iconScaleState.value
                                    scaleX = s
                                    scaleY = s
                                },
                        )
                    }
                }
            }
        }
    }
}
