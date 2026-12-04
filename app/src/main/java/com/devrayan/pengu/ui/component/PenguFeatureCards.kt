package com.devrayan.pengu.ui.component

import android.graphics.BitmapFactory
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.devrayan.pengu.database.objects.DownloadedVideoInfo
import com.devrayan.pengu.ui.common.HapticFeedback.slightHapticFeedback
import com.devrayan.pengu.ui.common.LocalDarkTheme
import com.devrayan.pengu.util.PENGU_BADGE_STYLE
import com.devrayan.pengu.util.PenguAudioManager
import com.devrayan.pengu.util.PreferenceUtil
import com.devrayan.pengu.util.PreferenceUtil.getInt
import com.devrayan.pengu.util.PreferenceUtil.updateInt
import com.devrayan.pengu.util.RingtoneToolsUtil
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
    val miniInteraction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    var dragAccum by remember { mutableFloatStateOf(0f) }
    val artBitmap =
        remember(state.embeddedArtBytes) {
            state.embeddedArtBytes?.let { bytes ->
                runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size) }.getOrNull()
            }
        }
    val progress =
        if (state.durationMs > 0) (state.positionMs.toFloat() / state.durationMs.toFloat()).coerceIn(0f, 1f)
        else 0f

    Card(
        modifier =
            modifier
                .fillMaxWidth()
                .liquidGlass(
                    shape = RoundedCornerShape(28.dp),
                    elevation = 16.dp,
                    interactive = true,
                    interactionSource = miniInteraction,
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
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
    ) {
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
                                    "${RingtoneToolsUtil.formatClockMs(state.positionMs.toLong())} / ${RingtoneToolsUtil.formatClockMs(state.durationMs.toLong())}",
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
                IconButton(onClick = onClose) {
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
