package com.devrayan.pengu.ui.page.player

import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Cached
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.LibraryAdd
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.devrayan.pengu.R
import com.devrayan.pengu.database.objects.DownloadedVideoInfo
import com.devrayan.pengu.ui.common.HapticFeedback.slightHapticFeedback
import com.devrayan.pengu.util.FileUtil
import com.devrayan.pengu.util.NetworkDiagnostics
import com.devrayan.pengu.util.OnlineMusicBetaService
import com.devrayan.pengu.util.OnlineMusicTrack
import com.devrayan.pengu.util.PenguAudioManager
import com.devrayan.pengu.util.PenguPlaylist
import kotlinx.coroutines.launch

private data class EchoGenreCard(
    val title: String,
    val query: String,
    val startColor: Color,
    val endColor: Color,
)

private val EchoBrowseGenres =
    listOf(
        EchoGenreCard("Pengu Live", "live acoustic session", Color(0xFF27272A), Color(0xFF18181B)),
        EchoGenreCard("Hits", "top hits 2026", Color(0xFFE09F1F), Color(0xFF92400E)),
        EchoGenreCard("Alternative", "alternative indie", Color(0xFF65A30D), Color(0xFF365314)),
        EchoGenreCard("Pop", "pop hits", Color(0xFFEC4899), Color(0xFF9D174D)),
        EchoGenreCard("Hip-Hop", "hip hop rap", Color(0xFF2563EB), Color(0xFF1E3A8A)),
        EchoGenreCard("Country", "country music", Color(0xFFC27803), Color(0xFF78350F)),
        EchoGenreCard("Dance", "dance electronic", Color(0xFF059669), Color(0xFF064E3B)),
        EchoGenreCard("Rock", "rock classics", Color(0xFFDC2626), Color(0xFF7F1D1D)),
    )

@Composable
fun EchoSearchOverlay(
    allAudioTracks: List<DownloadedVideoInfo>,
    isDark: Boolean,
    onClose: () -> Unit,
    onPlayLocalTrack: (DownloadedVideoInfo) -> Unit,
    onPlayOnlineTrack: (DownloadedVideoInfo) -> Unit,
    onLongPressTrack: (DownloadedVideoInfo) -> Unit,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()

    var query by remember { mutableStateOf("") }
    var onlineResults by remember { mutableStateOf<List<OnlineMusicTrack>>(emptyList()) }
    var isSearching by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var resolvingId by remember { mutableStateOf<String?>(null) }

    val localMatches =
        remember(query, allAudioTracks) {
            val q = query.trim()
            if (q.isBlank()) emptyList()
            else {
                allAudioTracks.filter {
                    it.videoTitle.contains(q, ignoreCase = true) ||
                        it.videoAuthor.contains(q, ignoreCase = true)
                }
            }
        }

    fun triggerSearch(searchQuery: String) {
        val q = searchQuery.trim()
        if (q.isBlank() || isSearching) return
        isSearching = true
        errorMsg = null
        scope.launch {
            OnlineMusicBetaService.searchTracks(context, q)
                .onSuccess { onlineResults = it }
                .onFailure { errorMsg = NetworkDiagnostics.classifyError(it).userMessage }
            isSearching = false
        }
    }

    Column(
        modifier =
            Modifier.fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(horizontal = 16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = {
                    view.slightHapticFeedback()
                    onClose()
                }
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            Text(
                text = "Search",
                fontSize = 28.sp,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onBackground,
            )
        }

        // Rounded Pill Search Bar
        Surface(
            shape = CircleShape,
            color = if (isDark) Color(0xFF1C1E26) else Color(0xFFF3F4F6),
            border = BorderStroke(0.8.dp, Color.White.copy(alpha = if (isDark) 0.10f else 0.0f)),
            modifier = Modifier.fillMaxWidth().height(48.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.width(10.dp))
                Box(modifier = Modifier.weight(1f)) {
                    if (query.isEmpty()) {
                        Text(
                            text = "Artists, Songs, Lyrics &...",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 14.5.sp,
                        )
                    }
                    BasicTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        textStyle =
                            MaterialTheme.typography.bodyMedium.copy(
                                color = MaterialTheme.colorScheme.onSurface,
                                fontSize = 14.5.sp,
                            ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { triggerSearch(query) }),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (query.isNotEmpty()) {
                    IconButton(
                        onClick = {
                            query = ""
                            onlineResults = emptyList()
                            errorMsg = null
                        },
                        modifier = Modifier.size(30.dp),
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = "Clear", modifier = Modifier.size(16.dp))
                    }
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        if (query.isBlank() && onlineResults.isEmpty()) {
            // 2-Column Echo Browse Genre Grid
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 120.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                val rows = EchoBrowseGenres.chunked(2)
                items(rows) { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        pair.forEach { card ->
                            Box(
                                modifier =
                                    Modifier.weight(1f)
                                        .height(102.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(
                                            Brush.linearGradient(
                                                listOf(card.startColor, card.endColor)
                                            )
                                        )
                                        .clickable {
                                            view.slightHapticFeedback()
                                            query = card.title
                                            triggerSearch(card.query)
                                        }
                                        .padding(12.dp),
                            ) {
                                Text(
                                    text = card.title,
                                    color = Color.White,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 16.sp,
                                    maxLines = 2,
                                    modifier = Modifier.align(Alignment.BottomStart),
                                )
                            }
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 120.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (isSearching) {
                    item {
                        Box(
                            modifier = Modifier.fillMaxWidth().padding(24.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(28.dp))
                        }
                    }
                }
                if (errorMsg != null) {
                    item {
                        Text(
                            text = errorMsg.orEmpty(),
                            color = MaterialTheme.colorScheme.error,
                            fontSize = 12.5.sp,
                            modifier = Modifier.padding(8.dp),
                        )
                    }
                }
                if (localMatches.isNotEmpty()) {
                    item {
                        Text(
                            text = "In Your Library",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    items(localMatches, key = { "loc_${it.id}_${it.videoPath}" }) { track ->
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (isDark) Color(0xFF181A22) else Color(0xFFF3F4F6),
                            modifier =
                                Modifier.fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable { onPlayLocalTrack(track) },
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier =
                                        Modifier.size(44.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(Color(0xFF6366F1)),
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
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = track.videoTitle,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = track.videoAuthor,
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                    )
                                }
                                IconButton(onClick = { onLongPressTrack(track) }) {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = "Play")
                                }
                            }
                        }
                    }
                }
                if (onlineResults.isNotEmpty()) {
                    item {
                        Text(
                            text = "Online Results",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    items(onlineResults, key = { "on_${it.id}" }) { onlineTrack ->
                        OnlineTrackResultRow(
                            track = onlineTrack,
                            isResolving = resolvingId == onlineTrack.id,
                            isDark = isDark,
                            onPlay = {
                                if (resolvingId != null) return@OnlineTrackResultRow
                                resolvingId = onlineTrack.id
                                scope.launch {
                                    OnlineMusicBetaService.resolveStreamUrl(context, onlineTrack.webpageUrl)
                                        .onSuccess { streamUrl ->
                                            val info =
                                                DownloadedVideoInfo(
                                                    id = -(onlineTrack.id.hashCode().let { if (it == 0) 1 else kotlin.math.abs(it) }),
                                                    videoTitle = onlineTrack.title,
                                                    videoAuthor = onlineTrack.artist,
                                                    videoUrl = onlineTrack.webpageUrl,
                                                    thumbnailUrl = onlineTrack.thumbnailUrl,
                                                    videoPath = streamUrl,
                                                    extractor = "OnlineBeta",
                                                )
                                            onPlayOnlineTrack(info)
                                        }
                                        .onFailure {
                                            errorMsg = NetworkDiagnostics.classifyError(it).userMessage
                                        }
                                    resolvingId = null
                                }
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun LibraryPlaylistsHeaderSection(
    playlists: List<PenguPlaylist>,
    isDark: Boolean,
    onQuickFilter: (Int) -> Unit,
    onCreatePlaylist: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                shape = CircleShape,
                color = if (isDark) Color(0xFF1C1E26) else Color(0xFFF3F4F6),
            ) {
                Text(
                    text = "Date added",
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                )
            }
            Text(
                text = "${playlists.size} playlists",
                fontSize = 12.5.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.Medium,
            )
        }

        // 2-Column Echo Quick Pills
        val pillBg = if (isDark) Color(0xFF181A22) else Color(0xFFF3F4F6)
        val pillBorder = BorderStroke(0.8.dp, Color.White.copy(alpha = if (isDark) 0.10f else 0.0f))

        @Composable
        fun QuickPill(
            icon: ImageVector,
            label: String,
            tint: Color = MaterialTheme.colorScheme.onSurface,
            modifier: Modifier = Modifier,
            onClick: () -> Unit,
        ) {
            Surface(
                onClick = onClick,
                shape = CircleShape,
                color = pillBg,
                border = pillBorder,
                modifier = modifier.height(46.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
                    Text(
                        text = label,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            QuickPill(Icons.Filled.Favorite, "Liked", Color(0xFFFB7185), Modifier.weight(1f)) { onQuickFilter(0) }
            QuickPill(Icons.Rounded.DownloadDone, "Downloaded", modifier = Modifier.weight(1f)) { onQuickFilter(1) }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            QuickPill(Icons.Rounded.Upload, "Exported", modifier = Modifier.weight(1f)) { onQuickFilter(1) }
            QuickPill(Icons.Rounded.Cached, "Cached", modifier = Modifier.weight(1f)) { onQuickFilter(2) }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            QuickPill(Icons.AutoMirrored.Rounded.TrendingUp, "My top 50", modifier = Modifier.weight(1f)) { onQuickFilter(0) }
            QuickPill(Icons.Rounded.Album, "My bottom 50", modifier = Modifier.weight(1f)) { onQuickFilter(2) }
        }
        QuickPill(Icons.AutoMirrored.Rounded.PlaylistPlay, "Taste Mix", modifier = Modifier.fillMaxWidth()) {
            onQuickFilter(0)
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Playlists",
                fontSize = 21.sp,
                fontWeight = FontWeight.ExtraBold,
            )
            Surface(
                onClick = onCreatePlaylist,
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.Add, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("New", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SongActionBottomSheet(
    track: DownloadedVideoInfo,
    isDark: Boolean,
    onDismiss: () -> Unit,
    onAddToPlaylist: (DownloadedVideoInfo) -> Unit,
) {
    val context = LocalContext.current
    val view = LocalView.current
    var isLiked by remember(track.videoPath) { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = if (isDark) Color(0xFF14161D) else MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier =
                Modifier.fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Song Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier =
                        Modifier.size(48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFF6366F1)),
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
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.videoTitle,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = track.videoAuthor.ifBlank { "Unknown artist" },
                        fontSize = 12.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
                IconButton(
                    onClick = {
                        view.slightHapticFeedback()
                        isLiked = !isLiked
                    }
                ) {
                    Icon(
                        imageVector = if (isLiked) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                        contentDescription = "Favorite",
                        tint = if (isLiked) Color(0xFFFB7185) else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // 2-Column Add & Share Pills
            val cardColor = if (isDark) Color(0xFF1E202A) else Color(0xFFF3F4F6)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    onClick = {
                        onDismiss()
                        onAddToPlaylist(track)
                    },
                    shape = RoundedCornerShape(14.dp),
                    color = cardColor,
                    modifier = Modifier.weight(1f).height(46.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, null, modifier = Modifier.size(19.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Add", fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
                    }
                }
                Surface(
                    onClick = {
                        onDismiss()
                        FileUtil.createIntentForSharingFile(track.videoPath)?.let { intent ->
                            context.startActivity(Intent.createChooser(intent, context.getString(R.string.share)))
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    color = cardColor,
                    modifier = Modifier.weight(1f).height(46.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Rounded.Share, null, modifier = Modifier.size(19.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Share", fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
                    }
                }
            }

            // Group 1: Edit, Play next, Add to queue
            Surface(shape = RoundedCornerShape(18.dp), color = cardColor) {
                Column {
                    SheetActionRow(Icons.Rounded.Edit, "Edit", "Edit song") {
                        onDismiss()
                        Toast.makeText(context, track.videoTitle, Toast.LENGTH_SHORT).show()
                    }
                    HorizontalDivider(color = Color.White.copy(alpha = 0.06f))
                    SheetActionRow(Icons.AutoMirrored.Rounded.PlaylistPlay, "Play next", "Add to the top of your queue") {
                        PenguAudioManager.playNext(track)
                        onDismiss()
                        Toast.makeText(context, "Playing next", Toast.LENGTH_SHORT).show()
                    }
                    HorizontalDivider(color = Color.White.copy(alpha = 0.06f))
                    SheetActionRow(Icons.AutoMirrored.Rounded.QueueMusic, "Add to queue", "Add to the bottom of your queue") {
                        PenguAudioManager.addToQueue(track)
                        onDismiss()
                        Toast.makeText(context, "Added to queue", Toast.LENGTH_SHORT).show()
                    }
                }
            }

            // Group 2: Pin, Add to library, Hide from Home, Never recommend
            Surface(shape = RoundedCornerShape(18.dp), color = cardColor) {
                Column {
                    SheetActionRow(Icons.Rounded.PushPin, "Pin to Speed dial", null) {
                        onDismiss()
                        Toast.makeText(context, "Pinned to Speed dial", Toast.LENGTH_SHORT).show()
                    }
                    HorizontalDivider(color = Color.White.copy(alpha = 0.06f))
                    SheetActionRow(Icons.Rounded.LibraryAdd, "Add to library", "Save to your library") {
                        onDismiss()
                        onAddToPlaylist(track)
                    }
                    HorizontalDivider(color = Color.White.copy(alpha = 0.06f))
                    SheetActionRow(Icons.Rounded.VisibilityOff, "Hide from Home", "Keep this song out of Quick Picks") {
                        onDismiss()
                        Toast.makeText(context, "Hidden from Home", Toast.LENGTH_SHORT).show()
                    }
                    HorizontalDivider(color = Color.White.copy(alpha = 0.06f))
                    SheetActionRow(Icons.Filled.Close, "Never recommend again", "Exclude track from local recommendations") {
                        onDismiss()
                        Toast.makeText(context, "Excluded from recommendations", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
    }
}

@Composable
private fun SheetActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String?,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
        Column {
            Text(text = title, fontWeight = FontWeight.SemiBold, fontSize = 14.5.sp)
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    fontSize = 11.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
