package com.devrayan.pengu.ui.component

import android.graphics.BitmapFactory
import android.os.Build
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.devrayan.pengu.database.objects.DownloadedVideoInfo
import com.devrayan.pengu.ui.common.HapticFeedback.slightHapticFeedback
import com.devrayan.pengu.ui.common.LocalDarkTheme
import com.devrayan.pengu.ui.common.booleanState
import com.devrayan.pengu.ui.common.intState
import com.devrayan.pengu.util.PENGU_BADGE_STYLE
import com.devrayan.pengu.util.PENGU_GLASS_BLUR
import com.devrayan.pengu.util.PENGU_GLASS_REFRACTION
import com.devrayan.pengu.util.PENGU_GLASS_STYLE
import com.devrayan.pengu.util.PENGU_GLASS_TRANSPARENCY
import com.devrayan.pengu.util.PENGU_LIQUID_GLASS_ENABLED
import com.devrayan.pengu.util.PenguAudioManager
import com.devrayan.pengu.util.PreferenceUtil
import com.devrayan.pengu.util.PreferenceUtil.getInt
import com.devrayan.pengu.util.PreferenceUtil.updateInt
import com.devrayan.pengu.util.formatClockMs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun PenguThemePresetsCard() {
    val view = LocalView.current
    val isDark = LocalDarkTheme.current.isDarkTheme()
    val appSettings by PreferenceUtil.AppSettingsStateFlow.collectAsStateWithLifecycle()
    var badgeStyle by remember { mutableIntStateOf(PENGU_BADGE_STYLE.getInt()) }
    var glassStyle by remember { mutableIntStateOf(com.devrayan.pengu.util.PENGU_GLASS_STYLE.getInt()) }

    val presets =
        remember {
            listOf(
                "Violet" to 0xFF7C3AED.toInt(),
                "Apple Blue" to 0xFF007AFF.toInt(),
                "Emerald" to 0xFF10B981.toInt(),
                "Rose" to 0xFFF43F5E.toInt(),
                "Obsidian" to 0xFF334155.toInt(),
            )
        }

    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 8.dp),
        shape = RoundedCornerShape(18.dp),
        colors =
            CardDefaults.cardColors(
                containerColor = if (isDark) Color(0xFF1C1C22) else Color(0xFFF5F6FA)
            ),
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(14.dp)) {
            Text(
                text = "Curated Theme Presets",
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                presets.forEach { (label, argb) ->
                    val selected = !appSettings.isDynamicColorEnabled && appSettings.seedColor == argb
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color =
                            if (selected) Color(argb).copy(alpha = 0.16f)
                            else if (isDark) Color(0xFF282830) else Color.White,
                        modifier =
                            Modifier.clip(RoundedCornerShape(12.dp))
                                .then(
                                    if (selected) {
                                        Modifier.border(1.5.dp, Color(argb), RoundedCornerShape(12.dp))
                                    } else Modifier
                                )
                                .clickable {
                                    view.slightHapticFeedback()
                                    val targetStyle =
                                        if (appSettings.paletteStyleIndex == com.devrayan.pengu.util.STYLE_MONOCHROME)
                                            com.devrayan.pengu.util.STYLE_TONAL_SPOT
                                        else appSettings.paletteStyleIndex
                                    PreferenceUtil.switchDynamicColor(false)
                                    PreferenceUtil.modifyThemeSeedColor(argb, targetStyle)
                                },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier =
                                    Modifier.size(14.dp).clip(CircleShape).background(Color(argb))
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = label,
                                fontSize = 12.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
            Text(
                text = "Pengu Header Badge Style",
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf("Classic", "Violet Aura", "Minimal").forEachIndexed { idx, label ->
                    val active = badgeStyle == idx
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color =
                            if (active) Color(0xFF7C3AED)
                            else if (isDark) Color(0xFF282830) else Color.White,
                        modifier =
                            Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).clickable {
                                view.slightHapticFeedback()
                                badgeStyle = idx
                                PENGU_BADGE_STYLE.updateInt(idx)
                            },
                    ) {
                        Text(
                            text = label,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (active) Color.White else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
                            maxLines = 1,
                        )
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
            Text(
                text = "Glass Style",
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf("Liquid Glass", "Frosted Glass").forEachIndexed { idx, label ->
                    val active = glassStyle == idx
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color =
                            if (active) MaterialTheme.colorScheme.primary
                            else if (isDark) Color(0xFF282830) else Color.White,
                        modifier =
                            Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).clickable {
                                view.slightHapticFeedback()
                                glassStyle = idx
                                com.devrayan.pengu.util.PENGU_GLASS_STYLE.updateInt(idx)
                            },
                    ) {
                        Text(
                            text = label,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color =
                                if (active) MaterialTheme.colorScheme.onPrimary
                                else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(vertical = 8.dp, horizontal = 8.dp),
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}


/**
 * Animated mascot mood badge displayed on Pengu Home Hub header.
 */
@Composable
fun PenguMiniPlayerBar(
    state: PenguAudioManager.PlaybackState,
    isDark: Boolean,
    onOpenPlayer: (Int) -> Unit,
    onTogglePlay: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val info = state.mediaInfo ?: return
    val view = LocalView.current
    val density = LocalDensity.current
    val miniInteraction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val isPressed by miniInteraction.collectIsPressedAsState()
    val pressScale by
        animateFloatAsState(
            targetValue = if (isPressed) 0.98f else 1f,
            animationSpec =
                spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMedium,
                ),
            label = "miniPlayerPressScale",
        )
    var dragAccum by remember { mutableFloatStateOf(0f) }

    val glassEnabled by PENGU_LIQUID_GLASS_ENABLED.booleanState
    val glassTransparency by PENGU_GLASS_TRANSPARENCY.intState
    val glassBlur by PENGU_GLASS_BLUR.intState
    val glassRefraction by PENGU_GLASS_REFRACTION.intState
    val glassStyle by PENGU_GLASS_STYLE.intState
    val isLiquid = glassEnabled && glassStyle == 0
    val opacityScale = ((100 - glassTransparency) / 100f).coerceIn(0f, 1f)
    val backdropCapture = LocalBackdropCapture.current
    val hasLiveBackdrop = glassEnabled && backdropCapture != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val liquidShader =
        remember(isLiquid) {
            if (isLiquid && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                createLiquidGlassShader()
            } else null
        }

    var pillSizePx by remember { mutableStateOf(IntSize.Zero) }
    var pillOriginInRoot by remember { mutableStateOf(Offset.Zero) }

    val pillShape = RoundedCornerShape(28.dp)
    val pillBackground =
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
                    val matteAlpha = ((100 - glassTransparency) * 0.0040f).coerceIn(0.02f, 0.40f)
                    val matte = (if (isDark) Color(0xFF14161F) else Color.White).copy(alpha = matteAlpha)
                    Brush.verticalGradient(listOf(matte, matte))
                }
                isLiquid -> {
                    val scale = opacityScale.coerceAtLeast(0.15f)
                    Brush.verticalGradient(
                        listOf(
                            Color.White.copy(alpha = (if (isDark) 0.14f else 0.35f) * scale),
                            Color.White.copy(alpha = (if (isDark) 0.08f else 0.22f) * scale),
                        )
                    )
                }
                else -> {
                    val scale = opacityScale.coerceAtLeast(0.25f)
                    val matte = (if (isDark) Color(0xFF1E222A) else Color(0xFFF8FAFC)).copy(alpha = 0.85f * scale)
                    Brush.verticalGradient(listOf(matte, matte))
                }
            }
        }
    val pillRimBorder =
        remember(isDark, glassEnabled, isLiquid) {
            when {
                !glassEnabled -> {
                    val border = if (isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.08f)
                    Brush.linearGradient(listOf(border, border))
                }
                isLiquid ->
                    Brush.linearGradient(
                        listOf(
                            Color.White.copy(alpha = if (isDark) 0.58f else 0.85f),
                            Color.White.copy(alpha = 0.14f),
                            Color.White.copy(alpha = if (isDark) 0.36f else 0.65f),
                        )
                    )
                else -> {
                    val soft = Color.White.copy(alpha = 0.22f)
                    Brush.linearGradient(listOf(soft, soft))
                }
            }
        }

    val artBitmap =
        remember(state.embeddedArtBytes) {
            state.embeddedArtBytes?.let { bytes ->
                runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size) }.getOrNull()
            }
        }
    val progress =
        if (state.durationMs > 0) (state.positionMs.toFloat() / state.durationMs.toFloat()).coerceIn(0f, 1f)
        else 0f

    Box(
        modifier =
            modifier
                .fillMaxWidth()
                .scale(pressScale)
                .shadow(
                    elevation = if (glassEnabled && isLiquid) 18.dp else 10.dp,
                    shape = pillShape,
                    spotColor = Color.Black.copy(alpha = if (isDark) 0.45f else 0.18f),
                    ambientColor = Color.Black.copy(alpha = if (isDark) 0.25f else 0.10f),
                )
                .clip(pillShape)
                .onSizeChanged { pillSizePx = it }
                .onGloballyPositioned { pillOriginInRoot = it.positionInRoot() }
                .background(pillBackground)
                .border(
                    width = if (glassEnabled && isLiquid) 1.15.dp else 0.85.dp,
                    brush = pillRimBorder,
                    shape = pillShape,
                )
                .pointerInput(info.id) {
                    detectHorizontalDragGestures(
                        onDragStart = { dragAccum = 0f },
                        onHorizontalDrag = { _, delta -> dragAccum += delta },
                        onDragEnd = {
                            if (dragAccum < -70f) {
                                view.slightHapticFeedback()
                                PenguAudioManager.skipToNext()
                            } else if (dragAccum > 70f) {
                                view.slightHapticFeedback()
                                PenguAudioManager.skipToPrevious()
                            }
                            dragAccum = 0f
                        },
                    )
                }
                .clickable(
                    interactionSource = miniInteraction,
                    indication = null,
                    onClick = { onOpenPlayer(info.id) },
                ),
    ) {
        if (hasLiveBackdrop && backdropCapture != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val blurPx = with(density) { (if (isLiquid) glassBlur.dp else glassBlur.coerceAtLeast(4).dp).toPx() }
            val refractionPx = with(density) { glassRefraction.dp.toPx() }
            val chromaPx = with(density) { (glassRefraction * 0.14f).dp.toPx() }
            var cachedKey by remember { mutableStateOf("") }
            var cachedEffect by remember { mutableStateOf<androidx.compose.ui.graphics.RenderEffect?>(null) }

            Canvas(
                modifier =
                    Modifier.matchParentSize().graphicsLayer {
                        clip = true
                        shape = pillShape
                        if (pillSizePx.width > 1 && pillSizePx.height > 1) {
                            val nextKey =
                                "${pillSizePx.width}x${pillSizePx.height}_${blurPx.toInt()}_${refractionPx.toInt()}_${glassTransparency}_${isDark}_${isLiquid}"
                            if (nextKey != cachedKey) {
                                cachedKey = nextKey
                                cachedEffect =
                                    buildLiquidGlassRenderEffect(
                                        shader = liquidShader,
                                        widthPx = pillSizePx.width.toFloat(),
                                        heightPx = pillSizePx.height.toFloat(),
                                        lensCenterX = pillSizePx.width * 0.5f,
                                        lensCenterY = pillSizePx.height * 0.5f,
                                        lensHalfW = pillSizePx.width * 0.44f,
                                        lensHalfH = pillSizePx.height * 0.42f,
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
                val dx = pillOriginInRoot.x - backdropCapture.originInRoot.x
                val dy = pillOriginInRoot.y - backdropCapture.originInRoot.y
                translate(left = -dx, top = -dy) { drawLayer(backdropCapture.layer) }
            }
        }
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 10.dp, end = 4.dp, top = 8.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier =
                        Modifier.size(40.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .background(
                                Brush.linearGradient(listOf(Color(0xFF6366F1), Color(0xFFD946EF)))
                            ),
                    contentAlignment = Alignment.Center,
                ) {
                    when {
                        artBitmap != null ->
                            Image(
                                bitmap = artBitmap.asImageBitmap(),
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        info.thumbnailUrl.isNotBlank() ->
                            AsyncImage(
                                model = info.thumbnailUrl,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        else ->
                            Icon(
                                imageVector = Icons.Rounded.MusicNote,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(20.dp),
                            )
                    }
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = info.videoTitle,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text =
                            listOfNotNull(
                                    state.artistTag.takeIf { it.isNotBlank() },
                                    "${formatClockMs(state.positionMs.toLong())} / ${formatClockMs(state.durationMs.toLong())}",
                                )
                                .joinToString(" • "),
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(onClick = onTogglePlay) {
                    Icon(
                        imageVector = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (state.isPlaying) "Pause" else "Play",
                        tint = Color(0xFF7C3AED),
                    )
                }
                IconButton(onClick = {
                    view.slightHapticFeedback()
                    PenguAudioManager.skipToNext()
                }) {
                    Icon(
                        imageVector = Icons.Rounded.SkipNext,
                        contentDescription = "Next Track",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(20.dp),
                    )
                }
                IconButton(onClick = {
                    view.slightHapticFeedback()
                    onClose()
                }) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close Mini Player",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            LinearProgressIndicator(
                progress = { progress },
                color = Color(0xFF7C3AED),
                trackColor = if (isDark) Color(0xFF2D2D38) else Color(0xFFE5E7EB),
                modifier = Modifier.fillMaxWidth().height(3.dp),
            )
        }
    }
}

/**
 * Dialog shown when user submits a normalized URL already saved locally.
 */
@Composable
fun DuplicateLinkAlertDialog(
    existingInfo: DownloadedVideoInfo,
    onPlayExisting: () -> Unit,
    onDownloadAgain: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Already in Downloads") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = existingInfo.videoTitle,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text =
                        "Saved via ${existingInfo.extractor.ifBlank { "Pengu" }}. Would you like to open it now or download a fresh copy?",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            Button(onClick = onPlayExisting) { Text("Play Now") }
        },
        dismissButton = {
            TextButton(onClick = onDownloadAgain) { Text("Download Again") }
        },
    )
}
