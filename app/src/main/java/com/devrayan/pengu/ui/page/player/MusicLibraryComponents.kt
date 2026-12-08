package com.devrayan.pengu.ui.page.player

import android.graphics.BitmapFactory
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import coil.compose.AsyncImage
import com.devrayan.pengu.database.objects.DownloadedVideoInfo
import com.devrayan.pengu.ui.common.HapticFeedback.slightHapticFeedback
import com.devrayan.pengu.util.OnlineMusicTrack
import com.devrayan.pengu.util.PenguPlaylist
import com.devrayan.pengu.util.formatClockMs
import com.devrayan.pengu.util.loadEmbeddedArtBytes
import kotlin.math.abs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Stacked 3-card cover-art deck: only displays tracks that have cover artwork.
 * Swiping the front card dismisses it and promotes the next card behind it.
 */
@Composable
fun StackedCoverCardDeck(
    coverTracks: List<DownloadedVideoInfo>,
    activePlayingPath: String?,
    onPlayTrack: (DownloadedVideoInfo) -> Unit,
    onAddToPlaylist: (DownloadedVideoInfo) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (coverTracks.isEmpty()) return
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    var topIndex by remember(coverTracks.size) { mutableIntStateOf(0) }
    var isUserDragging by remember { mutableStateOf(false) }
    val dragOffsetX = remember { Animatable(0f) }

    LaunchedEffect(topIndex, coverTracks.size, isUserDragging) {
        if (coverTracks.size <= 1 || isUserDragging) return@LaunchedEffect
        kotlinx.coroutines.delay(5_000L)
        if (!isUserDragging) {
            dragOffsetX.animateTo(
                -1050f,
                tween(durationMillis = 380, easing = FastOutSlowInEasing),
            )
            topIndex = (topIndex + 1) % coverTracks.size
            dragOffsetX.snapTo(0f)
        }
    }

    val visibleCount = minOf(3, coverTracks.size)
    val stackIndices =
        remember(topIndex, coverTracks.size, visibleCount) {
            (visibleCount - 1 downTo 0).map { depth ->
                val idx = (topIndex + depth) % coverTracks.size
                depth to idx
            }
        }

    Box(
        modifier = modifier.fillMaxWidth().height(266.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        stackIndices.forEach { (depth, trackIdx) ->
            key(trackIdx) {
                val track = coverTracks[trackIdx]
                val isFront = depth == 0

                val frontModifier =
                    if (isFront && coverTracks.size > 1) {
                        Modifier.pointerInput(track.videoPath, topIndex) {
                            detectHorizontalDragGestures(
                                onDragStart = { isUserDragging = true },
                                onHorizontalDrag = { change, dragAmount ->
                                    change.consume()
                                    scope.launch { dragOffsetX.snapTo(dragOffsetX.value + dragAmount) }
                                },
                                onDragEnd = {
                                    val threshold = 150f
                                    if (abs(dragOffsetX.value) > threshold) {
                                        val dir = if (dragOffsetX.value > 0f) 1f else -1f
                                        view.slightHapticFeedback()
                                        scope.launch {
                                            dragOffsetX.animateTo(
                                                dir * 1050f,
                                                tween(durationMillis = 280, easing = FastOutSlowInEasing),
                                            )
                                            topIndex = (topIndex + 1) % coverTracks.size
                                            dragOffsetX.snapTo(0f)
                                            isUserDragging = false
                                        }
                                    } else {
                                        scope.launch {
                                            dragOffsetX.animateTo(
                                                0f,
                                                spring(
                                                    dampingRatio = 0.78f,
                                                    stiffness = Spring.StiffnessMedium,
                                                ),
                                            )
                                            isUserDragging = false
                                        }
                                    }
                                },
                                onDragCancel = {
                                    scope.launch {
                                        dragOffsetX.animateTo(0f, spring())
                                        isUserDragging = false
                                    }
                                },
                            )
                        }
                    } else {
                        Modifier
                    }

                CoverDeckCard(
                    track = track,
                    isPlayingNow = activePlayingPath == track.videoPath,
                    onPlay = {
                        if (isFront) {
                            view.slightHapticFeedback()
                            onPlayTrack(track)
                        }
                    },
                    onAddToPlaylist = {
                        if (isFront) {
                            view.slightHapticFeedback()
                            onAddToPlaylist(track)
                        }
                    },
                    modifier =
                        Modifier.zIndex((visibleCount - depth).toFloat())
                            .fillMaxWidth(0.86f)
                            .height(256.dp)
                            .graphicsLayer {
                                val x = dragOffsetX.value
                                val progress = (abs(x) / 360f).coerceIn(0f, 1f)
                                when (depth) {
                                    0 -> {
                                        translationX = x
                                        rotationZ = (x / 46f).coerceIn(-10f, 10f)
                                        val frontScale = 1f - progress * 0.06f
                                        scaleX = frontScale
                                        scaleY = frontScale
                                        alpha = 1f - progress * 0.45f
                                    }
                                    1 -> {
                                        translationX = 64f * (1f - progress)
                                        val midScale = 0.92f + progress * 0.08f
                                        scaleX = midScale
                                        scaleY = midScale
                                        alpha = 0.86f + progress * 0.14f
                                    }
                                    else -> {
                                        translationX = 122f - progress * 58f
                                        val backScale = 0.84f + progress * 0.08f
                                        scaleX = backScale
                                        scaleY = backScale
                                        alpha = 0.66f + progress * 0.20f
                                    }
                                }
                            }
                            .then(frontModifier),
                )
            }
        }
    }
}

@Composable
private fun CoverDeckCard(
    track: DownloadedVideoInfo,
    isPlayingNow: Boolean,
    onPlay: () -> Unit,
    onAddToPlaylist: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val embeddedBitmap by
        produceState<android.graphics.Bitmap?>(initialValue = null, key1 = track.videoPath) {
            if (track.thumbnailUrl.isBlank()) {
                value =
                    withContext(Dispatchers.IO) {
                        loadEmbeddedArtBytes(track.videoPath)?.let { bytes ->
                            runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size) }.getOrNull()
                        }
                    }
            }
        }

    Box(
        modifier =
            modifier
                .shadow(16.dp, RoundedCornerShape(24.dp))
                .clip(RoundedCornerShape(24.dp))
                .background(Color(0xFF14161D))
                .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(24.dp))
                .clickable(onClick = onPlay),
    ) {
        when {
            embeddedBitmap != null -> {
                Image(
                    bitmap = embeddedBitmap!!.asImageBitmap(),
                    contentDescription = track.videoTitle,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            track.thumbnailUrl.isNotBlank() -> {
                AsyncImage(
                    model = track.thumbnailUrl,
                    contentDescription = track.videoTitle,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }

        // Bottom readability scrim
        Box(
            modifier =
                Modifier.fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color.Black.copy(alpha = 0.16f),
                                Color.Black.copy(alpha = 0.28f),
                                Color.Black.copy(alpha = 0.88f),
                            )
                        )
                    )
        )

        // Top-left status glass pill
        Surface(
            shape = CircleShape,
            color = Color.Black.copy(alpha = 0.45f),
            border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.25f)),
            modifier = Modifier.align(Alignment.TopStart).padding(14.dp),
        ) {
            Text(
                text = if (isPlayingNow) "Now Playing" else track.extractor.ifBlank { "Music" },
                color = Color.White,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
            )
        }

        // Bottom title, artist, Play Now + Add to Playlist (+)
        Column(
            modifier = Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = track.videoTitle,
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = track.videoAuthor.takeIf { it.isNotBlank() && it != "Author" } ?: "Pengu Audio",
                    color = Color.White.copy(alpha = 0.78f),
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color.White.copy(alpha = 0.22f),
                    border = BorderStroke(0.9.dp, Color.White.copy(alpha = 0.35f)),
                    modifier = Modifier.weight(1f).height(42.dp).clip(RoundedCornerShape(14.dp)).clickable(onClick = onPlay),
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = if (isPlayingNow) "Open Player" else "Play Now",
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color.White.copy(alpha = 0.18f),
                    border = BorderStroke(0.9.dp, Color.White.copy(alpha = 0.32f)),
                    modifier = Modifier.size(42.dp).clip(RoundedCornerShape(14.dp)).clickable(onClick = onAddToPlaylist),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Rounded.Add,
                            contentDescription = "Add to Playlist",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun OnlineMusicBetaHeaderCard(
    query: String,
    onQueryChange: (String) -> Unit,
    onSearch: () -> Unit,
    onQuickSearch: (String) -> Unit = { q ->
        onQueryChange(q)
        onSearch()
    },
    isSearching: Boolean,
    errorMessage: String?,
    isDark: Boolean,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Compact Beta Test Notice Card
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = if (isDark) Color(0xFF1A1728) else Color(0xFFF5F3FF),
            border = BorderStroke(1.dp, Color(0xFF7C3AED).copy(alpha = 0.35f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    Icons.Rounded.Science,
                    contentDescription = null,
                    tint = Color(0xFF7C3AED),
                    modifier = Modifier.size(18.dp),
                )
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Surface(
                        shape = CircleShape,
                        color = Color(0xFF7C3AED).copy(alpha = 0.16f),
                    ) {
                        Text(
                            text = "BETA TEST",
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFF7C3AED),
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                        )
                    }
                    Text(
                        text =
                            "This online music search is in Beta Test and may occasionally fail or not work as expected. Once development is complete, it will work smoothly and reliably.",
                        fontSize = 11.sp,
                        lineHeight = 15.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        // Sleek Pill Search Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                placeholder = { Text("Search songs, artists, moods...", fontSize = 13.sp) },
                leadingIcon = {
                    Icon(
                        Icons.Rounded.Search,
                        contentDescription = null,
                        tint = Color(0xFF7C3AED),
                        modifier = Modifier.size(20.dp),
                    )
                },
                singleLine = true,
                shape = CircleShape,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onSearch() }),
                modifier = Modifier.weight(1f),
            )
            Button(
                onClick = onSearch,
                enabled = query.isNotBlank() && !isSearching,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF7C3AED)),
                contentPadding = PaddingValues(horizontal = 16.dp),
                modifier = Modifier.height(50.dp),
            ) {
                if (isSearching) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = Color.White,
                        strokeWidth = 2.dp,
                    )
                } else {
                    Text("Go", fontWeight = FontWeight.Bold, color = Color.White)
                }
            }
        }

        // Quick Mood / Genre Search Chips
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            listOf("Lo-Fi", "Chill", "Bollywood", "Phonk", "Workout", "Acoustic").forEach { tag ->
                Surface(
                    onClick = { onQuickSearch("$tag songs") },
                    shape = CircleShape,
                    color = if (isDark) Color(0xFF1B1C26) else Color(0xFFF1F5F9),
                    border = BorderStroke(0.8.dp, Color(0xFF7C3AED).copy(alpha = 0.25f)),
                ) {
                    Text(
                        text = tag,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
            }
        }

        if (!errorMessage.isNullOrBlank()) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = errorMessage,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(12.dp),
                )
            }
        }
    }
}

@Composable
fun OnlineTrackResultRow(
    track: OnlineMusicTrack,
    isResolving: Boolean,
    isDark: Boolean,
    onPlay: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = if (isDark) Color(0xFF181822) else Color(0xFFF8FAFC),
        border = BorderStroke(0.8.dp, if (isDark) Color.White.copy(alpha = 0.06f) else Color.Black.copy(alpha = 0.05f)),
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).clickable(enabled = !isResolving, onClick = onPlay),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier.size(52.dp).clip(RoundedCornerShape(13.dp)).background(Color(0xFF272736)),
                contentAlignment = Alignment.Center,
            ) {
                if (track.thumbnailUrl.isNotBlank()) {
                    AsyncImage(
                        model = track.thumbnailUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Icon(Icons.Rounded.MusicNote, null, tint = Color.White)
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = track.title,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val durText =
                    if (isResolving) "Preparing stream..."
                    else if (track.durationSec > 0) formatClockMs(track.durationSec * 1000L)
                    else "Stream"
                Text(
                    text = "${track.artist} • $durText",
                    fontSize = 12.sp,
                    color = if (isResolving) Color(0xFF7C3AED) else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Surface(
                shape = CircleShape,
                color = Color(0xFF7C3AED).copy(alpha = 0.14f),
                modifier = Modifier.size(38.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (isResolving) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Color(0xFF7C3AED))
                    } else {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = "Stream", tint = Color(0xFF7C3AED), modifier = Modifier.size(20.dp))
                    }
                }
            }
        }
    }
}

@Composable
fun PlaylistSummaryCard(
    playlist: PenguPlaylist,
    allTracksByPath: Map<String, DownloadedVideoInfo>,
    isDark: Boolean,
    onPlayPlaylist: (List<DownloadedVideoInfo>) -> Unit,
    onDeletePlaylist: () -> Unit,
) {
    val resolvedTracks =
        remember(playlist.trackPaths, allTracksByPath) {
            playlist.trackPaths.mapNotNull { allTracksByPath[it] }
        }
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (isDark) Color(0xFF181822) else Color(0xFFF8FAFC),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier =
                    Modifier.size(46.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Brush.linearGradient(listOf(Color(0xFF6366F1), Color(0xFFEC4899)))),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.AutoMirrored.Rounded.PlaylistPlay, null, tint = Color.White, modifier = Modifier.size(24.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(playlist.name, fontWeight = FontWeight.Bold, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${resolvedTracks.size} tracks", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            IconButton(
                onClick = { if (resolvedTracks.isNotEmpty()) onPlayPlaylist(resolvedTracks) },
                enabled = resolvedTracks.isNotEmpty(),
            ) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = "Play Playlist", tint = Color(0xFF7C3AED))
            }
            IconButton(onClick = onDeletePlaylist) {
                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete Playlist", tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddToPlaylistBottomSheet(
    track: DownloadedVideoInfo?,
    playlists: List<PenguPlaylist>,
    onDismiss: () -> Unit,
    onCreateAndAdd: (String, String?) -> Unit,
    onAddToExisting: (String, String) -> Unit,
) {
    var newName by remember { mutableStateOf("") }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 26.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = if (track != null) "Add to Playlist" else "Create Playlist",
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
            )
            if (track != null) {
                Text(
                    text = track.videoTitle,
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    placeholder = { Text("New playlist name") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f),
                )
                Button(
                    onClick = {
                        if (newName.isNotBlank()) {
                            onCreateAndAdd(newName.trim(), track?.videoPath)
                            newName = ""
                            onDismiss()
                        }
                    },
                    enabled = newName.isNotBlank(),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF7C3AED)),
                ) {
                    Text("Create")
                }
            }

            if (track != null && playlists.isNotEmpty()) {
                Text("Existing Playlists", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                playlists.forEach { pl ->
                    val alreadyAdded = track.videoPath in pl.trackPaths
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier =
                            Modifier.fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(enabled = !alreadyAdded) {
                                    onAddToExisting(pl.id, track.videoPath)
                                    onDismiss()
                                },
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(pl.name, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                            Text(
                                text = if (alreadyAdded) "Added" else "${pl.trackPaths.size} tracks",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}
