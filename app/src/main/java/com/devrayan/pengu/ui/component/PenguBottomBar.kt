package com.devrayan.pengu.ui.component

import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.devrayan.pengu.ui.common.HapticFeedback.slightHapticFeedback
import com.devrayan.pengu.ui.common.LocalDarkTheme
import com.devrayan.pengu.ui.common.Route
import com.devrayan.pengu.ui.common.booleanState
import com.devrayan.pengu.ui.common.intState
import com.devrayan.pengu.util.PENGU_GLASS_BLUR
import com.devrayan.pengu.util.PENGU_GLASS_REFRACTION
import com.devrayan.pengu.util.PENGU_GLASS_STYLE
import com.devrayan.pengu.util.PENGU_GLASS_TRANSPARENCY
import com.devrayan.pengu.util.PENGU_LIQUID_GLASS_ENABLED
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
    val glassEnabled by PENGU_LIQUID_GLASS_ENABLED.booleanState
    val glassTransparency by PENGU_GLASS_TRANSPARENCY.intState
    val glassBlur by PENGU_GLASS_BLUR.intState
    val glassRefraction by PENGU_GLASS_REFRACTION.intState
    val glassStyle by PENGU_GLASS_STYLE.intState
    val isLiquid = glassEnabled && glassStyle == 0
    val opacityScale = ((100 - glassTransparency) / 100f).coerceIn(0f, 1f)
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
    val backdropCapture = LocalBackdropCapture.current
    val hasLiveBackdrop = glassEnabled && backdropCapture != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val liquidShader =
        remember(isLiquid) {
            if (isLiquid && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                createLiquidGlassShader()
            } else null
        }

    // 100% iOS Liquid Glass: clear optical surface with live refraction (fallback tint only when no live backdrop)
    val capsuleBackground =
        remember(isDark, glassEnabled, isLiquid, hasLiveBackdrop, glassTransparency) {
            when {
                !glassEnabled -> {
                    val solid = if (isDark) Color(0xFF1A1C24) else Color(0xFFF3F4F8)
                    Brush.verticalGradient(listOf(solid, solid))
                }
                hasLiveBackdrop && isLiquid -> {
                    val tintAlpha = ((100 - glassTransparency) * 0.0025f).coerceIn(0.0f, 0.20f)
                    val tint = (if (isDark) Color(0xFF12141C) else Color.White).copy(alpha = tintAlpha)
                    Brush.verticalGradient(listOf(tint, tint))
                }
                hasLiveBackdrop -> {
                    val matte =
                        if (isDark) Color(0xFF14161F).copy(alpha = 0.28f)
                        else Color.White.copy(alpha = 0.34f)
                    Brush.verticalGradient(listOf(matte, matte))
                }
                isLiquid ->
                    Brush.verticalGradient(
                        listOf(
                            Color.White.copy(alpha = if (isDark) 0.08f else 0.20f),
                            Color.White.copy(alpha = if (isDark) 0.04f else 0.10f),
                        )
                    )
                else -> {
                    val matte =
                        if (isDark) Color(0xFF1E222A).copy(alpha = 0.35f)
                        else Color.White.copy(alpha = 0.55f)
                    Brush.verticalGradient(listOf(matte, matte))
                }
            }
        }

    val capsuleTopHighlight =
        remember(isLiquid, hasLiveBackdrop) {
            if (hasLiveBackdrop && isLiquid) {
                Brush.verticalGradient(listOf(Color.Transparent, Color.Transparent))
            } else {
                Brush.verticalGradient(
                    listOf(
                        Color.White.copy(alpha = if (isLiquid) 0.16f else 0.08f),
                        Color.Transparent,
                        Color.White.copy(alpha = if (isLiquid) 0.04f else 0.0f),
                    )
                )
            }
        }

    val capsuleRimBorder =
        remember(isDark, isLiquid) {
            if (isLiquid) {
                Brush.linearGradient(
                    listOf(
                        Color.White.copy(alpha = if (isDark) 0.58f else 0.85f),
                        Color.White.copy(alpha = 0.14f),
                        Color.White.copy(alpha = if (isDark) 0.36f else 0.65f),
                    )
                )
            } else {
                val soft = Color.White.copy(alpha = 0.22f)
                Brush.linearGradient(listOf(soft, soft))
            }
        }

    val activePillFill =
        remember(isDark, isLiquid, opacityScale, hasLiveBackdrop) {
            val scale = if (hasLiveBackdrop) opacityScale else opacityScale.coerceAtLeast(0.35f)
            if (isLiquid) {
                Brush.verticalGradient(
                    listOf(
                        Color.White.copy(alpha = (if (isDark) 0.20f else 0.42f) * scale),
                        Color.White.copy(alpha = (if (isDark) 0.09f else 0.22f) * scale),
                        Color.White.copy(alpha = (if (isDark) 0.15f else 0.32f) * scale),
                    )
                )
            } else {
                val mattePill = Color.White.copy(alpha = (if (isDark) 0.16f else 0.35f) * scale)
                Brush.verticalGradient(listOf(mattePill, mattePill))
            }
        }

    val activePillRim =
        remember(isDark, isLiquid) {
            if (isLiquid) {
                Brush.linearGradient(
                    listOf(
                        Color.White.copy(alpha = if (isDark) 0.85f else 0.95f),
                        Color.White.copy(alpha = 0.20f),
                        Color.White.copy(alpha = if (isDark) 0.55f else 0.78f),
                    )
                )
            } else {
                val soft = Color.White.copy(alpha = 0.32f)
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

    var capsuleSizePx by remember { mutableStateOf(IntSize.Zero) }
    var capsuleOriginInRoot by remember { mutableStateOf(Offset.Zero) }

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
                        elevation = if (isLiquid) 18.dp else 10.dp,
                        shape = CircleShape,
                        spotColor = Color.Black.copy(alpha = if (isDark) 0.45f else 0.18f),
                        ambientColor = Color.Black.copy(alpha = if (isDark) 0.25f else 0.10f),
                    )
                    .clip(CircleShape)
                    .onSizeChanged { capsuleSizePx = it }
                    .onGloballyPositioned { capsuleOriginInRoot = it.positionInRoot() }
                    .background(capsuleBackground)
                    .background(capsuleTopHighlight)
                    .border(
                        width = if (isLiquid) 1.15.dp else 0.85.dp,
                        brush = capsuleRimBorder,
                        shape = CircleShape,
                    ),
        ) {
            if (hasLiveBackdrop && backdropCapture != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val lensPadPx = with(density) { 5.dp.toPx() }
                val blurPx = with(density) { (if (isLiquid) glassBlur.dp else glassBlur.coerceAtLeast(4).dp).toPx() }
                val refractionPx = with(density) { glassRefraction.dp.toPx() }
                val chromaPx = with(density) { (glassRefraction * 0.14f).dp.toPx() }
                var cachedKey by remember { mutableStateOf("") }
                var cachedEffect by remember { mutableStateOf<androidx.compose.ui.graphics.RenderEffect?>(null) }

                Canvas(
                    modifier =
                        Modifier.matchParentSize().graphicsLayer {
                            clip = true
                            shape = CircleShape
                            if (capsuleSizePx.width > 1 && capsuleSizePx.height > 1) {
                                val morph = morphFactorState.value
                                val baseSlotW =
                                    if (slotWidthPx > 0f) slotWidthPx
                                    else capsuleSizePx.width / tabCount.toFloat()
                                val activeW = baseSlotW * (1f + morph * 0.16f)
                                val activeH =
                                    (capsuleSizePx.height - lensPadPx * 2f).coerceAtLeast(1f) *
                                        (1f - morph * 0.06f)
                                val lensCx = lensPadPx + pillOffsetPx.value + baseSlotW * 0.5f
                                val lensCy = capsuleSizePx.height * 0.5f
                                val nextKey =
                                    "${capsuleSizePx.width}x${capsuleSizePx.height}_${lensCx.toInt()}_${morph}_${blurPx.toInt()}_${refractionPx.toInt()}_${glassTransparency}_${isDark}_${isLiquid}"
                                if (nextKey != cachedKey) {
                                    cachedKey = nextKey
                                    cachedEffect =
                                        buildLiquidGlassRenderEffect(
                                            shader = liquidShader,
                                            widthPx = capsuleSizePx.width.toFloat(),
                                            heightPx = capsuleSizePx.height.toFloat(),
                                            lensCenterX = lensCx,
                                            lensCenterY = lensCy,
                                            lensHalfW = activeW * 0.5f,
                                            lensHalfH = activeH * 0.5f,
                                            blurRadiusPx = blurPx,
                                            refractionPx = refractionPx,
                                            chromaPx = chromaPx,
                                            isDark = isDark,
                                            isLiquid = isLiquid,
                                            sheenStrength = opacityScale,
                                        )
                                }
                                renderEffect = cachedEffect
                            }
                        }
                ) {
                    val dx = capsuleOriginInRoot.x - backdropCapture.originInRoot.x
                    val dy = capsuleOriginInRoot.y - backdropCapture.originInRoot.y
                    translate(left = -dx, top = -dy) { drawLayer(backdropCapture.layer) }
                }
            }

            Box(
                contentAlignment = Alignment.CenterStart,
                modifier =
                    Modifier.fillMaxSize()
                        .padding(5.dp)
                        .onSizeChanged { size ->
                            val newWidth = size.width.toFloat()
                            if (newWidth != trackWidthPx && newWidth > 0f) {
                                trackWidthPx = newWidth
                                val initialSlot = newWidth / tabCount
                                scope.launch {
                                    pillOffsetPx.snapTo(latestSelectedIndex * initialSlot)
                                }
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
                        val activeIconColor = if (isDark) Color.White else Color(0xFF111827)
                        Icon(
                            imageVector =
                                if (isHighlighted) item.selectedIcon else item.unselectedIcon,
                            contentDescription = item.title,
                            tint =
                                if (isHighlighted) activeIconColor
                                else activeIconColor.copy(alpha = 0.68f),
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
}
