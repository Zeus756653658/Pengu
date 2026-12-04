package com.devrayan.pengu.ui.page.settings.about

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.devrayan.pengu.BuildConfig
import com.devrayan.pengu.ui.common.HapticFeedback.slightHapticFeedback
import com.devrayan.pengu.ui.common.LocalDarkTheme
import com.devrayan.pengu.ui.component.BackButton
import com.devrayan.pengu.ui.component.ChangelogFilterMode
import com.devrayan.pengu.ui.component.ReleaseNoteBlocksColumn
import com.devrayan.pengu.ui.component.filterMarkdownBlocksBySection
import com.devrayan.pengu.ui.component.parseReleaseMarkdownBlocks
import com.devrayan.pengu.ui.page.UpdateDialog
import com.devrayan.pengu.util.UpdateUtil
import com.devrayan.pengu.util.UpdateUtil.resolvedVersion
import com.devrayan.pengu.util.UpdateUtil.toVersion
import kotlinx.coroutines.launch

/**
 * Live GitHub-backed Changelog Viewer. Fetches all releases and `Version_Release_Notes`
 * markdown files directly from GitHub (`Zeus756653658/Pengu`) with zero local changelog data.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ChangelogPage(
    onNavigateBack: () -> Unit,
    initialMode: ChangelogFilterMode = ChangelogFilterMode.ONLINE,
) {
    val view = LocalView.current
    val isDark = LocalDarkTheme.current.isDarkTheme()
    val scope = rememberCoroutineScope()
    val navBottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    val ghBg = if (isDark) Color(0xFF0D1117) else Color(0xFFFFFFFF)
    val ghHeaderBg = if (isDark) Color(0xFF161B22) else Color(0xFFF6F8FA)
    val ghBorder = if (isDark) Color(0xFF30363D) else Color(0xFFD0D7DE)
    val ghMuted = if (isDark) Color(0xFF8B949E) else Color(0xFF656D76)
    val ghText = if (isDark) Color(0xFFE6EDF3) else Color(0xFF1F2328)
    val ghAccent = Color(0xFF1F6FEB)

    var selectedMode by remember { mutableStateOf(initialMode) }
    var onlineReleases by remember { mutableStateOf<List<UpdateUtil.Release>>(emptyList()) }
    var onlineLoading by remember { mutableStateOf(false) }
    var onlineError by remember { mutableStateOf<String?>(null) }
    var selectedReleaseTag by remember { mutableStateOf<String?>(null) }
    var updateCandidate by remember { mutableStateOf<UpdateUtil.Release?>(null) }

    var repoFiles by remember { mutableStateOf<List<UpdateUtil.GitHubRepoFile>>(emptyList()) }
    var selectedRepoFile by remember { mutableStateOf<UpdateUtil.GitHubRepoFile?>(null) }
    var repoMdText by remember { mutableStateOf("") }
    var repoLoading by remember { mutableStateOf(false) }
    var repoError by remember { mutableStateOf<String?>(null) }

    fun loadOnlineReleases() {
        if (onlineLoading) return
        onlineLoading = true
        onlineError = null
        scope.launch {
            val result = UpdateUtil.fetchAllReleases()
            onlineLoading = false
            result
                .onSuccess { list -> onlineReleases = list }
                .onFailure { err ->
                    onlineError = err.message ?: "Unable to fetch GitHub releases"
                }
        }
    }

    fun loadRepoNotes() {
        if (repoLoading) return
        repoLoading = true
        repoError = null
        scope.launch {
            UpdateUtil.fetchGitHubVersionNoteFiles()
                .onSuccess { files ->
                    repoFiles = files
                    val target =
                        selectedRepoFile
                            ?: files.firstOrNull {
                                it.name.equals("v${BuildConfig.VERSION_NAME.removePrefix("v")}.md", true)
                            }
                            ?: files.firstOrNull()
                    selectedRepoFile = target
                    val url = target?.downloadUrl
                    if (url != null) {
                        UpdateUtil.fetchGitHubRawMarkdown(url)
                            .onSuccess { md -> repoMdText = md }
                            .onFailure { err -> repoError = err.message }
                    }
                    repoLoading = false
                }
                .onFailure { err ->
                    repoLoading = false
                    repoError = err.message ?: "Unable to fetch GitHub release notes"
                }
        }
    }

    fun selectRepoFile(file: UpdateUtil.GitHubRepoFile) {
        selectedRepoFile = file
        val url = file.downloadUrl ?: return
        repoLoading = true
        repoError = null
        scope.launch {
            UpdateUtil.fetchGitHubRawMarkdown(url)
                .onSuccess { md ->
                    repoMdText = md
                    repoLoading = false
                }
                .onFailure { err ->
                    repoLoading = false
                    repoError = err.message ?: "Unable to load ${file.name} from GitHub"
                }
        }
    }

    LaunchedEffect(selectedMode) {
        if (
            (selectedMode == ChangelogFilterMode.ONLINE || selectedMode == ChangelogFilterMode.ADDED_FIXED) &&
                onlineReleases.isEmpty() &&
                onlineError == null
        ) {
            loadOnlineReleases()
        }
        if (selectedMode == ChangelogFilterMode.HISTORY && repoFiles.isEmpty() && repoError == null) {
            loadRepoNotes()
        }
    }

    val filteredReleases =
        remember(onlineReleases, selectedReleaseTag) {
            if (selectedReleaseTag == null) onlineReleases
            else onlineReleases.filter { it.tagName == selectedReleaseTag }
        }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = if (isDark) Color(0xFF010409) else Color(0xFFF6F8FA),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Changelog",
                            fontWeight = FontWeight.Bold,
                            fontSize = 19.sp,
                        )
                        Text(
                            text = "Pengu v${BuildConfig.VERSION_NAME} • Live from GitHub",
                            fontSize = 11.sp,
                            color = ghMuted,
                        )
                    }
                },
                navigationIcon = { BackButton(onNavigateBack) },
                actions = {
                    IconButton(
                        onClick = {
                            if (selectedMode == ChangelogFilterMode.HISTORY) loadRepoNotes()
                            else loadOnlineReleases()
                        }
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Refresh from GitHub")
                    }
                },
                colors =
                    TopAppBarDefaults.topAppBarColors(
                        containerColor = ghHeaderBg,
                        scrolledContainerColor = ghHeaderBg,
                    ),
                windowInsets = WindowInsets.statusBars,
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding =
                PaddingValues(
                    top = innerPadding.calculateTopPadding() + 10.dp,
                    bottom = navBottomInset + 24.dp,
                    start = 12.dp,
                    end = 12.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Mode tabs (FlowRow prevents any stacking or right-edge clipping)
            item {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ChangelogFilterMode.entries.forEach { mode ->
                        val active = selectedMode == mode
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (active) ghAccent else ghHeaderBg,
                            modifier =
                                Modifier.border(
                                        1.dp,
                                        if (active) ghAccent else ghBorder,
                                        RoundedCornerShape(8.dp),
                                    )
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable {
                                        view.slightHapticFeedback()
                                        selectedMode = mode
                                    },
                        ) {
                            Text(
                                text = mode.label,
                                fontSize = 12.sp,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                color = if (active) Color.White else ghText,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            )
                        }
                    }
                }
            }

            if (selectedMode == ChangelogFilterMode.HISTORY) {
                if (repoFiles.isNotEmpty()) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            repoFiles.forEach { file ->
                                val label = file.name.removeSuffix(".md")
                                val active = selectedRepoFile?.name == file.name
                                Surface(
                                    shape = CircleShape,
                                    color = if (active) ghAccent.copy(alpha = 0.16f) else ghHeaderBg,
                                    modifier =
                                        Modifier.border(
                                                1.dp,
                                                if (active) ghAccent else ghBorder,
                                                CircleShape,
                                            )
                                            .clip(CircleShape)
                                            .clickable {
                                                view.slightHapticFeedback()
                                                selectRepoFile(file)
                                            },
                                ) {
                                    Text(
                                        text = label,
                                        fontSize = 11.sp,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                        color = if (active) ghAccent else ghMuted,
                                        maxLines = 1,
                                        softWrap = false,
                                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp),
                                    )
                                }
                            }
                        }
                    }
                }

                when {
                    repoLoading -> {
                        item {
                            GitHubLoadingBlock("Fetching Version Notes from GitHub...", ghAccent, ghMuted)
                        }
                    }
                    repoError != null -> {
                        item {
                            GitHubErrorBlock(
                                title = "Unable to load notes from GitHub",
                                error = repoError.orEmpty(),
                                onRetry = { loadRepoNotes() },
                                ghBg = ghBg,
                                ghBorder = ghBorder,
                                ghText = ghText,
                                ghMuted = ghMuted,
                                ghAccent = ghAccent,
                            )
                        }
                    }
                    else -> {
                        item {
                            val blocks = remember(repoMdText) { parseReleaseMarkdownBlocks(repoMdText) }
                            val fileNameLabel =
                                selectedRepoFile?.let { "GitHub • Version_Release_Notes/${it.name}" }
                                    ?: "GitHub • Version_Release_Notes"
                            Column(
                                modifier =
                                    Modifier.fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(ghBg)
                                        .border(1.dp, ghBorder, RoundedCornerShape(8.dp)),
                            ) {
                                Row(
                                    modifier =
                                        Modifier.fillMaxWidth()
                                            .background(ghHeaderBg)
                                            .padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Row(
                                        modifier = Modifier.weight(1f),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Description,
                                            contentDescription = null,
                                            tint = ghMuted,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = fileNameLabel,
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = ghText,
                                        )
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = ghBg,
                                        modifier = Modifier.border(1.dp, ghBorder, RoundedCornerShape(6.dp)),
                                    ) {
                                        Text(
                                            text = "GitHub",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = ghMuted,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                        )
                                    }
                                }
                                HorizontalDivider(thickness = 1.dp, color = ghBorder)
                                Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                                    if (blocks.isEmpty()) {
                                        Text("No release notes found on GitHub.", color = ghMuted)
                                    } else {
                                        ReleaseNoteBlocksColumn(blocks = blocks, isDark = isDark)
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                if (onlineReleases.isNotEmpty()) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            val tags = listOf<String?>(null) + onlineReleases.mapNotNull { it.tagName }
                            tags.forEach { tag ->
                                val active = selectedReleaseTag == tag
                                Surface(
                                    shape = CircleShape,
                                    color = if (active) ghAccent.copy(alpha = 0.16f) else ghHeaderBg,
                                    modifier =
                                        Modifier.border(
                                                1.dp,
                                                if (active) ghAccent else ghBorder,
                                                CircleShape,
                                            )
                                            .clip(CircleShape)
                                            .clickable {
                                                view.slightHapticFeedback()
                                                selectedReleaseTag = tag
                                            },
                                ) {
                                    Text(
                                        text = tag ?: "All (${onlineReleases.size})",
                                        fontSize = 11.sp,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                        color = if (active) ghAccent else ghMuted,
                                        maxLines = 1,
                                        softWrap = false,
                                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp),
                                    )
                                }
                            }
                        }
                    }
                }

                when {
                    onlineLoading -> {
                        item {
                            GitHubLoadingBlock("Fetching GitHub Releases...", ghAccent, ghMuted)
                        }
                    }
                    onlineError != null && onlineReleases.isEmpty() -> {
                        item {
                            GitHubErrorBlock(
                                title = "Unable to reach GitHub Releases",
                                error = onlineError.orEmpty(),
                                onRetry = { loadOnlineReleases() },
                                ghBg = ghBg,
                                ghBorder = ghBorder,
                                ghText = ghText,
                                ghMuted = ghMuted,
                                ghAccent = ghAccent,
                            )
                        }
                    }
                    filteredReleases.isEmpty() -> {
                        item {
                            Box(
                                modifier =
                                    Modifier.fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(ghBg)
                                        .border(1.dp, ghBorder, RoundedCornerShape(8.dp))
                                        .padding(18.dp),
                            ) {
                                Text(
                                    text = "No published GitHub Releases found yet.",
                                    color = ghMuted,
                                )
                            }
                        }
                    }
                    else -> {
                        items(filteredReleases, key = { it.id ?: it.tagName.orEmpty() }) { rel ->
                            val currentVer = BuildConfig.VERSION_NAME.toVersion()
                            val relVer = rel.resolvedVersion()
                            val isNewer = relVer > currentVer
                            val rawBlocks = remember(rel.body) { parseReleaseMarkdownBlocks(rel.body.orEmpty()) }
                            val relBlocks =
                                remember(rawBlocks, selectedMode) {
                                    filterMarkdownBlocksBySection(rawBlocks, selectedMode)
                                        .ifEmpty { rawBlocks }
                                }
                            Column(
                                modifier =
                                    Modifier.fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(ghBg)
                                        .border(1.dp, ghBorder, RoundedCornerShape(8.dp)),
                            ) {
                                Row(
                                    modifier =
                                        Modifier.fillMaxWidth()
                                            .background(ghHeaderBg)
                                            .padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = rel.name?.ifBlank { rel.tagName.orEmpty() } ?: rel.tagName.orEmpty(),
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 15.sp,
                                            color = ghText,
                                        )
                                        rel.publishedAt?.take(10)?.let { date ->
                                            Text(
                                                text = "Published $date",
                                                fontSize = 11.sp,
                                                color = ghMuted,
                                            )
                                        }
                                    }
                                    Surface(
                                        shape = CircleShape,
                                        color =
                                            if (isNewer) Color(0xFF238636).copy(alpha = 0.18f)
                                            else ghAccent.copy(alpha = 0.16f),
                                        modifier =
                                            Modifier.border(
                                                1.dp,
                                                if (isNewer) Color(0xFF2EA043) else ghAccent,
                                                CircleShape,
                                            ),
                                    ) {
                                        Text(
                                            text = if (isNewer) "Latest" else rel.tagName.orEmpty(),
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (isNewer) Color(0xFF3FB950) else ghAccent,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                                        )
                                    }
                                }
                                HorizontalDivider(thickness = 1.dp, color = ghBorder)
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    if (relBlocks.isNotEmpty()) {
                                        ReleaseNoteBlocksColumn(blocks = relBlocks, isDark = isDark)
                                    }
                                    if (isNewer) {
                                        Button(
                                            onClick = { updateCandidate = rel },
                                            modifier = Modifier.fillMaxWidth(),
                                            shape = RoundedCornerShape(8.dp),
                                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF238636)),
                                        ) {
                                            Text("Install ${rel.tagName.orEmpty()}", color = Color.White)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    updateCandidate?.let { rel ->
        UpdateDialog(onDismissRequest = { updateCandidate = null }, release = rel)
    }
}

@Composable
private fun GitHubLoadingBlock(label: String, accent: Color, muted: Color) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = 36.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        CircularProgressIndicator(color = accent)
        Text(text = label, fontSize = 13.sp, color = muted)
    }
}

@Composable
private fun GitHubErrorBlock(
    title: String,
    error: String,
    onRetry: () -> Unit,
    ghBg: Color,
    ghBorder: Color,
    ghText: Color,
    ghMuted: Color,
    ghAccent: Color,
) {
    Box(
        modifier =
            Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(ghBg)
                .border(1.dp, ghBorder, RoundedCornerShape(8.dp))
                .padding(16.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(text = title, fontWeight = FontWeight.Bold, color = ghText)
            Text(text = error, fontSize = 12.sp, color = ghMuted)
            Button(
                onClick = onRetry,
                colors = ButtonDefaults.buttonColors(containerColor = ghAccent),
                shape = RoundedCornerShape(8.dp),
            ) {
                Text("Retry")
            }
        }
    }
}
