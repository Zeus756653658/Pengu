package com.devrayan.pengu.ui.page.player

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.devrayan.pengu.database.objects.DownloadedVideoInfo
import com.devrayan.pengu.ui.common.HapticFeedback.slightHapticFeedback
import com.devrayan.pengu.ui.common.LocalDarkTheme
import com.devrayan.pengu.util.AUDIO_REGEX
import com.devrayan.pengu.util.DatabaseUtil
import com.devrayan.pengu.util.FileUtil.getFileSize
import com.devrayan.pengu.util.NetworkDiagnostics
import com.devrayan.pengu.util.OnlineMusicBetaService
import com.devrayan.pengu.util.OnlineMusicTrack
import com.devrayan.pengu.util.PenguAudioManager
import com.devrayan.pengu.util.PenguPlaylistStore
import com.devrayan.pengu.util.hasKnownCoverArt
import com.devrayan.pengu.util.loadEmbeddedArtBytes
import com.devrayan.pengu.util.toFileSizeText
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private fun requiredAudioPermission(): String =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Manifest.permission.READ_MEDIA_AUDIO
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }

private fun hasAudioPermission(context: Context): Boolean =
    ContextCompat.checkSelfPermission(context, requiredAudioPermission()) ==
        PackageManager.PERMISSION_GRANTED

private fun queryDeviceAudioTracks(context: Context): List<DownloadedVideoInfo> {
    if (!hasAudioPermission(context)) return emptyList()
    val result = mutableListOf<DownloadedVideoInfo>()
    val projection =
        arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.DATA,
            MediaStore.Audio.Media.ALBUM_ID,
            MediaStore.Audio.Media.DURATION,
        )
    val sortOrder = "${MediaStore.Audio.Media.DATE_ADDED} DESC"
    runCatching {
        context.contentResolver
            .query(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, projection, null, null, sortOrder)
            ?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val dataCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATA)
                val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
                val durCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)

                while (cursor.moveToNext()) {
                    val mediaId = cursor.getLong(idCol)
                    val path = cursor.getString(dataCol).orEmpty()
                    val duration = cursor.getLong(durCol)
                    if (path.isBlank() || duration < 1_000L) continue
                    val file = File(path)
                    if (!file.exists() || !path.lowercase().contains(Regex(AUDIO_REGEX))) continue

                    val title = cursor.getString(titleCol)?.takeIf { it.isNotBlank() } ?: file.nameWithoutExtension
                    val rawArtist = cursor.getString(artistCol).orEmpty()
                    val artist = if (rawArtist == "<unknown>" || rawArtist.isBlank()) "Device Audio" else rawArtist
                    val albumId = cursor.getLong(albumCol)
                    val artUri =
                        if (albumId > 0L) {
                            ContentUris.withAppendedId(
                                Uri.parse("content://media/external/audio/albumart"),
                                albumId,
                            ).toString()
                        } else ""

                    result +=
                        DownloadedVideoInfo(
                            id = -((mediaId % Int.MAX_VALUE).toInt().coerceAtLeast(1)),
                            videoTitle = title,
                            videoAuthor = artist,
                            videoUrl = "",
                            thumbnailUrl = artUri,
                            videoPath = path,
                            extractor = "Device",
                        )
                }
            }
    }
    return result
}

/**
 * Top-level Music Player hub accessible directly from the main bottom pill bar between
 * Downloads and Settings. Displays both Pengu-downloaded tracks and device storage MP3/audio files.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun MusicLibraryPage(
    onOpenPlayer: (Int) -> Unit,
    onNavigateToDownloads: () -> Unit,
) {
    val isDark = LocalDarkTheme.current.isDarkTheme()
    val context = LocalContext.current
    val view = LocalView.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val navBottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    val scope = rememberCoroutineScope()
    var audioPermGranted by remember { mutableStateOf(hasAudioPermission(context)) }
    var selectedFilter by rememberSaveable { mutableIntStateOf(0) } // 0=All, 1=Downloaded, 2=On Device, 3=Playlists, 4=Online(Beta)

    var playlists by remember { mutableStateOf(PenguPlaylistStore.loadPlaylists()) }
    var showPlaylistSheet by remember { mutableStateOf(false) }
    var playlistTargetTrack by remember { mutableStateOf<DownloadedVideoInfo?>(null) }
    var showEchoSearch by rememberSaveable { mutableStateOf(false) }
    var showFilterMenu by remember { mutableStateOf(false) }
    var actionSheetTrack by remember { mutableStateOf<DownloadedVideoInfo?>(null) }

    var onlineQuery by rememberSaveable { mutableStateOf("") }
    var onlineResults by remember { mutableStateOf<List<OnlineMusicTrack>>(emptyList()) }
    var isSearchingOnline by remember { mutableStateOf(false) }
    var onlineError by remember { mutableStateOf<String?>(null) }
    var resolvingOnlineId by remember { mutableStateOf<String?>(null) }

    val permissionLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            audioPermGranted = granted || hasAudioPermission(context)
        }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                audioPermGranted = hasAudioPermission(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val history by DatabaseUtil.getDownloadHistoryFlow().collectAsStateWithLifecycle(emptyList())
    val downloadedTracks =
        remember(history) {
            history.reversed().filter { item ->
                val f = File(item.videoPath)
                f.exists() && item.videoPath.lowercase().contains(Regex(AUDIO_REGEX))
            }
        }

    val deviceTracks by
        produceState(initialValue = emptyList<DownloadedVideoInfo>(), key1 = audioPermGranted) {
            value =
                if (audioPermGranted) {
                    withContext(Dispatchers.IO) { queryDeviceAudioTracks(context) }
                } else emptyList()
        }

    val uniqueDeviceTracks =
        remember(downloadedTracks, deviceTracks) {
            val downloadedPaths = downloadedTracks.map { File(it.videoPath).absolutePath }.toHashSet()
            deviceTracks.filter { File(it.videoPath).absolutePath !in downloadedPaths }
        }

    val allAudioTracks =
        remember(downloadedTracks, uniqueDeviceTracks) {
            downloadedTracks + uniqueDeviceTracks
        }

    val displayedTracks =
        remember(selectedFilter, allAudioTracks, downloadedTracks, uniqueDeviceTracks) {
            when (selectedFilter) {
                1 -> downloadedTracks
                2 -> uniqueDeviceTracks
                else -> allAudioTracks
            }
        }

    LaunchedEffect(allAudioTracks) {
        PenguAudioManager.updateLibraryTracks(allAudioTracks)
    }

    val verifiedCoverPaths by
        produceState(initialValue = emptySet<String>(), key1 = allAudioTracks) {
            value =
                withContext(Dispatchers.IO) {
                    allAudioTracks
                        .filter { track ->
                            val thumb = track.thumbnailUrl
                            when {
                                thumb.startsWith("http://", true) || thumb.startsWith("https://", true) -> true
                                thumb.startsWith("content://", true) -> {
                                    val readable =
                                        runCatching {
                                            context.contentResolver.openInputStream(Uri.parse(thumb))?.use { true }
                                                ?: false
                                        }.getOrDefault(false)
                                    readable || loadEmbeddedArtBytes(track.videoPath) != null
                                }
                                else -> loadEmbeddedArtBytes(track.videoPath) != null
                            }
                        }
                        .map { it.videoPath }
                        .toSet()
                }
        }

    val coverArtTracks =
        remember(allAudioTracks, verifiedCoverPaths) {
            allAudioTracks.filter { it.videoPath in verifiedCoverPaths }
        }

    val allTracksByPath =
        remember(allAudioTracks) {
            allAudioTracks.associateBy { it.videoPath }
        }

    val playback by PenguAudioManager.state.collectAsStateWithLifecycle()

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            val activeFilterLabel =
                when (selectedFilter) {
                    1 -> "Downloaded"
                    2 -> "On Device"
                    3 -> "Playlists"
                    4 -> "Online"
                    else -> "All"
                }
            TopAppBar(
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "Library",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 24.sp,
                        )
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                        ) {
                            Text(
                                text = activeFilterLabel,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                            )
                        }
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            view.slightHapticFeedback()
                            showEchoSearch = true
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = "Search Music",
                        )
                    }
                    Box {
                        IconButton(
                            onClick = {
                                view.slightHapticFeedback()
                                showFilterMenu = true
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MoreVert,
                                contentDescription = "Filter Library",
                            )
                        }
                        DropdownMenu(
                            expanded = showFilterMenu,
                            onDismissRequest = { showFilterMenu = false },
                        ) {
                            val menuFilters =
                                listOf(
                                    0 to "All (${allAudioTracks.size})",
                                    1 to "Downloaded (${downloadedTracks.size})",
                                    2 to "On Device (${uniqueDeviceTracks.size})",
                                    3 to "Playlists (${playlists.size})",
                                    4 to "Online (Beta)",
                                )
                            menuFilters.forEach { (idx, label) ->
                                DropdownMenuItem(
                                    text = { Text(label, fontWeight = if (selectedFilter == idx) FontWeight.Bold else FontWeight.Normal) },
                                    trailingIcon = {
                                        if (selectedFilter == idx) {
                                            Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                                        }
                                    },
                                    onClick = {
                                        view.slightHapticFeedback()
                                        selectedFilter = idx
                                        showFilterMenu = false
                                    },
                                )
                            }
                        }
                    }
                },
                colors =
                    TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                        scrolledContainerColor = MaterialTheme.colorScheme.background,
                    ),
                windowInsets = WindowInsets.statusBars,
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding =
                PaddingValues(
                    top = innerPadding.calculateTopPadding() + 6.dp,
                    bottom = 112.dp + navBottomInset,
                    start = 16.dp,
                    end = 16.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Stacked Cover-Art Card Deck (shows only tracks with cover artwork)
            if (selectedFilter != 4 && coverArtTracks.isNotEmpty()) {
                item {
                    StackedCoverCardDeck(
                        coverTracks = coverArtTracks,
                        activePlayingPath = playback.mediaInfo?.videoPath,
                        onPlayTrack = { track ->
                            PenguAudioManager.loadAndPlay(track, preserveQueue = false)
                            onOpenPlayer(track.id)
                        },
                        onAddToPlaylist = { track ->
                            playlistTargetTrack = track
                            showPlaylistSheet = true
                        },
                    )
                }
            }

            // Device Storage Audio Permission Card (when not yet granted)
            if (!audioPermGranted) {
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = if (isDark) Color(0xFF181822) else Color(0xFFF3F4F8),
                        border = BorderStroke(1.dp, Color(0xFF6366F1).copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Box(
                                modifier =
                                    Modifier.size(40.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(Color(0xFF6366F1).copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    Icons.Rounded.FolderOpen,
                                    contentDescription = null,
                                    tint = Color(0xFF6366F1),
                                )
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "Play Device MP3 & Songs",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = "Allow Music & Audio access to play songs from your phone storage.",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Button(
                                onClick = {
                                    view.slightHapticFeedback()
                                    permissionLauncher.launch(requiredAudioPermission())
                                },
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                colors =
                                    ButtonDefaults.buttonColors(
                                        containerColor = Color(0xFF6366F1),
                                        contentColor = Color.White,
                                    ),
                            ) {
                                Text("Allow", fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                            }
                        }
                    }
                }
            }

            // Quick Actions Row (fixed equal height & single-line text — never wraps onto 2 lines)
            if (displayedTracks.isNotEmpty()) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Button(
                            onClick = {
                                view.slightHapticFeedback()
                                val first = displayedTracks.first()
                                if (!PenguAudioManager.state.value.shuffleEnabled) {
                                    PenguAudioManager.toggleShuffle()
                                }
                                PenguAudioManager.loadAndPlay(first, preserveQueue = false)
                                onOpenPlayer(first.id)
                            },
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                            colors =
                                ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFF6366F1),
                                    contentColor = Color.White,
                                ),
                        ) {
                            Icon(Icons.Rounded.Shuffle, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                "Shuffle All",
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            if (selectedFilter == 4) {
                item {
                    OnlineMusicBetaHeaderCard(
                        query = onlineQuery,
                        onQueryChange = { onlineQuery = it },
                        onSearch = {
                            if (onlineQuery.isBlank() || isSearchingOnline) return@OnlineMusicBetaHeaderCard
                            isSearchingOnline = true
                            onlineError = null
                            scope.launch {
                                OnlineMusicBetaService.searchTracks(context, onlineQuery)
                                    .onSuccess { onlineResults = it }
                                    .onFailure {
                                        onlineError = NetworkDiagnostics.classifyError(it).userMessage
                                    }
                                isSearchingOnline = false
                            }
                        },
                        onQuickSearch = { quickTag ->
                            onlineQuery = quickTag
                            if (!isSearchingOnline) {
                                isSearchingOnline = true
                                onlineError = null
                                scope.launch {
                                    OnlineMusicBetaService.searchTracks(context, quickTag)
                                        .onSuccess { onlineResults = it }
                                        .onFailure {
                                            onlineError = NetworkDiagnostics.classifyError(it).userMessage
                                        }
                                    isSearchingOnline = false
                                }
                            }
                        },
                        isSearching = isSearchingOnline,
                        errorMessage = onlineError,
                        isDark = isDark,
                    )
                }
                items(onlineResults, key = { it.id }) { onlineTrack ->
                    OnlineTrackResultRow(
                        track = onlineTrack,
                        isResolving = resolvingOnlineId == onlineTrack.id,
                        isDark = isDark,
                        onPlay = {
                            if (resolvingOnlineId != null) return@OnlineTrackResultRow
                            resolvingOnlineId = onlineTrack.id
                            onlineError = null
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
                                        PenguAudioManager.loadAndPlay(info, preserveQueue = false)
                                        onOpenPlayer(info.id)
                                    }
                                    .onFailure {
                                        onlineError = NetworkDiagnostics.classifyError(it).userMessage
                                    }
                                resolvingOnlineId = null
                            }
                        },
                    )
                }
            } else if (selectedFilter == 3) {
                item {
                    LibraryPlaylistsHeaderSection(
                        playlists = playlists,
                        isDark = isDark,
                        onQuickFilter = { filterIdx -> selectedFilter = filterIdx },
                        onCreatePlaylist = {
                            playlistTargetTrack = null
                            showPlaylistSheet = true
                        },
                    )
                }
                if (playlists.isEmpty()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = if (isDark) Color(0xFF181822) else Color(0xFFF8FAFC),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = "No playlists yet. Tap + on any song card or create a new playlist above.",
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(20.dp),
                            )
                        }
                    }
                } else {
                    items(playlists, key = { it.id }) { pl ->
                        PlaylistSummaryCard(
                            playlist = pl,
                            allTracksByPath = allTracksByPath,
                            isDark = isDark,
                            onPlayPlaylist = { tracks ->
                                PenguAudioManager.playCustomPlaylist(tracks, 0)
                                onOpenPlayer(tracks.first().id)
                            },
                            onDeletePlaylist = {
                                playlists = PenguPlaylistStore.deletePlaylist(pl.id)
                            },
                        )
                    }
                }
            } else if (displayedTracks.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = if (isDark) Color(0xFF181822) else Color(0xFFF8FAFC),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                Icons.Rounded.MusicNote,
                                null,
                                tint = Color(0xFF7C3AED),
                                modifier = Modifier.size(44.dp),
                            )
                            Text(
                                text = "No audio tracks found",
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "Download an MP3 or allow Music access to play songs from device storage.",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedButton(onClick = onNavigateToDownloads) {
                                    Text("Downloads")
                                }
                                Button(
                                    onClick = { showEchoSearch = true },
                                    colors =
                                        ButtonDefaults.buttonColors(containerColor = Color(0xFF6366F1)),
                                ) {
                                    Text("Search Online")
                                }
                            }
                        }
                    }
                }
            } else {
                items(displayedTracks, key = { "${it.id}_${it.videoPath}" }) { track ->
                    val isCurrent =
                        playback.mediaInfo?.videoPath == track.videoPath && playback.mediaInfo != null
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color =
                            when {
                                isCurrent && isDark -> Color(0xFF251E38)
                                isCurrent -> Color(0xFFF3E8FF)
                                isDark -> Color(0xFF181822)
                                else -> Color(0xFFF8FAFC)
                            },
                        modifier =
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).combinedClickable(
                                onClick = {
                                    view.slightHapticFeedback()
                                    PenguAudioManager.loadAndPlay(track, preserveQueue = false)
                                    onOpenPlayer(track.id)
                                },
                                onLongClick = {
                                    view.slightHapticFeedback()
                                    actionSheetTrack = track
                                },
                            ),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier =
                                    Modifier.size(48.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(
                                            Brush.linearGradient(
                                                listOf(Color(0xFF6366F1), Color(0xFFD946EF))
                                            )
                                        ),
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
                                    Icon(
                                        imageVector =
                                            if (isCurrent) Icons.Rounded.Equalizer
                                            else Icons.Rounded.MusicNote,
                                        contentDescription = null,
                                        tint = Color.White,
                                    )
                                }
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = track.videoTitle,
                                    fontWeight = if (isCurrent) FontWeight.ExtraBold else FontWeight.SemiBold,
                                    fontSize = 14.sp,
                                    color =
                                        if (isCurrent) Color(0xFF7C3AED)
                                        else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text =
                                        listOfNotNull(
                                                track.videoAuthor.takeIf { it.isNotBlank() && it != "Author" },
                                                track.videoPath.getFileSize().toFileSizeText(),
                                            )
                                            .joinToString(" • "),
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            IconButton(
                                onClick = {
                                    view.slightHapticFeedback()
                                    actionSheetTrack = track
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.MoreVert,
                                    contentDescription = "Track Options",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(19.dp),
                                )
                            }
                            IconButton(
                                onClick = {
                                    view.slightHapticFeedback()
                                    if (isCurrent) {
                                        PenguAudioManager.togglePlayPause()
                                    } else {
                                        PenguAudioManager.loadAndPlay(track, preserveQueue = false)
                                    }
                                }
                            ) {
                                Icon(
                                    imageVector =
                                        if (isCurrent && playback.isPlaying) Icons.Rounded.Pause
                                        else Icons.Rounded.PlayArrow,
                                    contentDescription = "Play",
                                    tint = Color(0xFF7C3AED),
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEchoSearch) {
        EchoSearchOverlay(
            allAudioTracks = allAudioTracks,
            isDark = isDark,
            onClose = { showEchoSearch = false },
            onPlayLocalTrack = { track ->
                PenguAudioManager.loadAndPlay(track, preserveQueue = false)
                onOpenPlayer(track.id)
            },
            onPlayOnlineTrack = { info ->
                PenguAudioManager.loadAndPlay(info, preserveQueue = false)
                onOpenPlayer(info.id)
            },
            onLongPressTrack = { track -> actionSheetTrack = track },
        )
    }

    actionSheetTrack?.let { target ->
        SongActionBottomSheet(
            track = target,
            isDark = isDark,
            onDismiss = { actionSheetTrack = null },
            onAddToPlaylist = {
                playlistTargetTrack = it
                showPlaylistSheet = true
            },
        )
    }

    if (showPlaylistSheet) {
        AddToPlaylistBottomSheet(
            track = playlistTargetTrack,
            playlists = playlists,
            onDismiss = { showPlaylistSheet = false },
            onCreateAndAdd = { name, trackPath ->
                playlists = PenguPlaylistStore.createPlaylist(name, trackPath)
            },
            onAddToExisting = { playlistId, trackPath ->
                playlists = PenguPlaylistStore.addTrackToPlaylist(playlistId, trackPath)
            },
        )
    }
}
