package com.devrayan.pengu.ui.page.settings.beta

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.NewReleases
import androidx.compose.material.icons.rounded.RadioButtonChecked
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.devrayan.pengu.BuildConfig
import com.devrayan.pengu.R
import com.devrayan.pengu.beta.BetaEnrollmentStatus
import com.devrayan.pengu.beta.BetaEnrollmentType
import com.devrayan.pengu.beta.BetaProgramUiState
import com.devrayan.pengu.beta.BetaProgramViewModel
import com.devrayan.pengu.beta.BetaReleaseItem
import com.devrayan.pengu.beta.ReleaseCategory
import com.devrayan.pengu.ui.common.LocalDarkTheme
import com.devrayan.pengu.ui.common.Route
import com.devrayan.pengu.ui.component.BackButton
import com.devrayan.pengu.ui.component.ReleaseNoteBlocksColumn
import com.devrayan.pengu.ui.component.parseInlineMarkdown
import com.devrayan.pengu.ui.component.parseReleaseMarkdownBlocks
import com.devrayan.pengu.util.PRE_RELEASE
import com.devrayan.pengu.util.STABLE
import com.devrayan.pengu.util.ToastUtil
import com.devrayan.pengu.util.UpdateUtil
import com.devrayan.pengu.util.UpdateUtil.toVersion
import org.koin.androidx.compose.koinViewModel

/**
 * Semantic design tokens harmonized from Better-UI-UX `education-modern` + `gaming-future`
 * palettes (60-30-10 surface hierarchy, WCAG AA/AAA text contrast, desaturated dark neutrals).
 */
private data class BetaPaletteTokens(
    val canvas: Color,
    val card: Color,
    val cardBorder: Color,
    val softTint: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val violet: Color,
    val cyan: Color,
    val emerald: Color,
    val amber: Color,
    val coral: Color,
)

@Composable
private fun rememberBetaTokens(): BetaPaletteTokens {
    val isDark = LocalDarkTheme.current.isDarkTheme()
    return remember(isDark) {
        if (isDark) {
            BetaPaletteTokens(
                canvas = Color(0xFF0B0F19),
                card = Color(0xFF131929),
                cardBorder = Color(0xFF232C43),
                softTint = Color(0xFF1A2238),
                textPrimary = Color(0xFFF8FAFC),
                textSecondary = Color(0xFF94A3B8),
                violet = Color(0xFF8B5CF6),
                cyan = Color(0xFF06B6D4),
                emerald = Color(0xFF10B981),
                amber = Color(0xFFF59E0B),
                coral = Color(0xFFF87171),
            )
        } else {
            BetaPaletteTokens(
                canvas = Color(0xFFF8FAFC),
                card = Color(0xFFFFFFFF),
                cardBorder = Color(0xFFE2E8F0),
                softTint = Color(0xFFF5F3FF),
                textPrimary = Color(0xFF0F172A),
                textSecondary = Color(0xFF475569),
                violet = Color(0xFF6D28D9),
                cyan = Color(0xFF0891B2),
                emerald = Color(0xFF059669),
                amber = Color(0xFFD97706),
                coral = Color(0xFFDC2626),
            )
        }
    }
}

@Composable
fun SemanticBetaBadge(
    label: String,
    color: Color,
    icon: ImageVector? = null,
    filled: Boolean = false,
) {
    Surface(
        shape = CircleShape,
        color = if (filled) color else color.copy(alpha = 0.14f),
        border = if (filled) null else androidx.compose.foundation.BorderStroke(1.dp, color.copy(alpha = 0.35f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (filled) Color.White else color,
                    modifier = Modifier.size(13.dp),
                )
            }
            Text(
                text = label,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.6.sp,
                color = if (filled) Color.White else color,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun BetaCardContainer(
    tokens: BetaPaletteTokens,
    modifier: Modifier = Modifier,
    highlightedBorder: Color? = null,
    content: @Composable () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = tokens.card,
        modifier =
            modifier
                .fillMaxWidth()
                .border(
                    width = if (highlightedBorder != null) 1.5.dp else 1.dp,
                    color = highlightedBorder ?: tokens.cardBorder,
                    shape = RoundedCornerShape(20.dp),
                ),
    ) {
        Box(modifier = Modifier.padding(20.dp)) { content() }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BetaProgramPage(
    onNavigateBack: () -> Unit,
    onNavigateTo: (String) -> Unit,
    viewModel: BetaProgramViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    val overview = state.overview
    val tokens = rememberBetaTokens()
    val isDark = LocalDarkTheme.current.isDarkTheme()

    var showMenu by remember { mutableStateOf(false) }
    var showInviteDialog by rememberSaveable { mutableStateOf(false) }
    var closedInviteCode by rememberSaveable { mutableStateOf("") }

    // Better-UI-UX `dark-deep` + Pengu Ice-Violet 60-30-10 tokens
    val canvasBg = if (isDark) Color(0xFF020617) else Color(0xFFF8FAFC)
    val surfaceCard = if (isDark) Color(0xFF0F172A) else Color(0xFFFFFFFF)
    val surfaceBorder = if (isDark) Color(0xFF1E293B) else Color(0xFFE2E8F0)
    val openCardBrush =
        Brush.linearGradient(
            if (isDark) listOf(Color(0xFF171E3A), Color(0xFF0F172A))
            else listOf(Color(0xFFEEF2FF), Color(0xFFFFFFFF))
        )
    val openCardBorder = if (isDark) Color(0xFF312E81) else Color(0xFFC7D2FE)
    val textPrimary = if (isDark) Color(0xFFF8FAFC) else Color(0xFF0F172A)
    val textSecondary = if (isDark) Color(0xFF94A3B8) else Color(0xFF475569)
    val accentIndigo = if (isDark) Color(0xFF818CF8) else Color(0xFF4F46E5)
    val accentCyan = if (isDark) Color(0xFF22D3EE) else Color(0xFF0891B2)
    val accentEmerald = if (isDark) Color(0xFF34D399) else Color(0xFF059669)

    val isOpenEnrolled =
        overview?.enrollmentType == BetaEnrollmentType.OPEN &&
            overview.enrollmentStatus == BetaEnrollmentStatus.ACTIVE
    val isClosedEnrolled =
        overview?.enrollmentType == BetaEnrollmentType.CLOSED &&
            overview.enrollmentStatus == BetaEnrollmentStatus.ACTIVE
    val openAvailable = overview?.config?.openBetaEnabled != false
    val closedAvailable = overview?.config?.closedBetaEnabled == true
    val remoteBeta = overview?.latestBeta
    val installedVer = overview?.installedVersion ?: BuildConfig.VERSION_NAME

    Scaffold(
        containerColor = canvasBg,
        modifier = Modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = canvasBg),
                title = {
                    Text(
                        "Beta Program",
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp,
                        color = textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = { BackButton { onNavigateBack() } },
                actions = {
                    Box {
                        IconButton(onClick = { showMenu = true }) {
                            Icon(
                                Icons.Rounded.MoreVert,
                                contentDescription = "More options",
                                tint = textPrimary,
                            )
                        }
                        DropdownMenu(
                            expanded = showMenu,
                            onDismissRequest = { showMenu = false },
                        ) {
                            DropdownMenuItem(
                                text = { Text("Refresh status") },
                                onClick = {
                                    showMenu = false
                                    viewModel.refresh()
                                },
                            )
                            if (remoteBeta != null) {
                                DropdownMenuItem(
                                    text = { Text("Release details") },
                                    onClick = {
                                        showMenu = false
                                        viewModel.selectRelease(remoteBeta)
                                        onNavigateTo(Route.BETA_RELEASE_DETAIL)
                                    },
                                )
                            }
                            if (isOpenEnrolled || isClosedEnrolled) {
                                DropdownMenuItem(
                                    text = { Text("Leave beta program") },
                                    onClick = {
                                        showMenu = false
                                        viewModel.leaveBetaAndSwitchToStable()
                                    },
                                )
                            }
                        }
                    }
                },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().background(canvasBg).padding(padding),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 10.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item { StatusBanners(state = state, tokens = tokens, onDismiss = { viewModel.clearMessages() }) }

            // Minimal Pengu Version & Track Strip
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = surfaceCard,
                    border = androidx.compose.foundation.BorderStroke(1.dp, surfaceBorder),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Pengu v$installedVer",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = textPrimary,
                            )
                            Text(
                                text =
                                    when {
                                        isClosedEnrolled -> "Closed Beta active"
                                        isOpenEnrolled -> "Open Beta active"
                                        else -> "Stable release channel"
                                    },
                                fontSize = 12.sp,
                                color = textSecondary,
                            )
                        }
                        Surface(
                            shape = CircleShape,
                            color =
                                (if (isOpenEnrolled || isClosedEnrolled) accentEmerald else accentIndigo)
                                    .copy(alpha = 0.14f),
                        ) {
                            Text(
                                text =
                                    when {
                                        isClosedEnrolled -> "CLOSED BETA"
                                        isOpenEnrolled -> "OPEN BETA"
                                        else -> "STABLE"
                                    },
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.6.sp,
                                color = if (isOpenEnrolled || isClosedEnrolled) accentEmerald else accentIndigo,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                            )
                        }
                    }
                }
            }

            // Card 1: Open Beta
            item {
                Box(
                    modifier =
                        Modifier.fillMaxWidth()
                            .clip(RoundedCornerShape(22.dp))
                            .background(openCardBrush)
                            .border(1.dp, openCardBorder, RoundedCornerShape(22.dp))
                            .padding(20.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Box(
                                    modifier =
                                        Modifier.size(34.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(accentIndigo.copy(alpha = 0.16f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        Icons.Rounded.Science,
                                        contentDescription = null,
                                        tint = accentIndigo,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                                Text(
                                    text = "Open Beta",
                                    fontSize = 19.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = textPrimary,
                                )
                            }
                            Text(
                                text =
                                    when {
                                        isOpenEnrolled -> "Joined"
                                        openAvailable -> "Open"
                                        else -> "Full"
                                    },
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isOpenEnrolled) accentEmerald else accentIndigo,
                            )
                        }

                        Text(
                            text = "Early access to upcoming Pengu features and improvements.",
                            fontSize = 13.5.sp,
                            lineHeight = 19.sp,
                            color = textSecondary,
                        )

                        Button(
                            onClick = {
                                when {
                                    isOpenEnrolled && remoteBeta != null -> {
                                        viewModel.selectRelease(remoteBeta)
                                        onNavigateTo(Route.BETA_RELEASE_DETAIL)
                                    }
                                    openAvailable && !isOpenEnrolled -> viewModel.joinOpenBeta()
                                    else -> viewModel.refresh()
                                }
                            },
                            enabled = !state.isLoading,
                            shape = RoundedCornerShape(12.dp),
                            colors =
                                ButtonDefaults.buttonColors(
                                    containerColor = accentIndigo,
                                    contentColor = Color.White,
                                ),
                            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
                        ) {
                            Text(
                                text =
                                    when {
                                        isOpenEnrolled && remoteBeta != null -> "View Latest Build"
                                        openAvailable && !isOpenEnrolled -> "Join Open Beta"
                                        else -> "Check Again"
                                    },
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                }
            }

            // Card 2: Closed Beta
            item {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = surfaceCard,
                    border = androidx.compose.foundation.BorderStroke(1.dp, surfaceBorder),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Box(
                                    modifier =
                                        Modifier.size(34.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(accentCyan.copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        Icons.Rounded.Lock,
                                        contentDescription = null,
                                        tint = accentCyan,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                                Text(
                                    text = "Closed Beta",
                                    fontSize = 19.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = textPrimary,
                                )
                            }
                            Text(
                                text =
                                    when {
                                        isClosedEnrolled -> "Joined"
                                        closedAvailable -> "Invite Only"
                                        else -> "Closed"
                                    },
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isClosedEnrolled) accentEmerald else textSecondary,
                            )
                        }

                        Text(
                            text = "Private test builds for invited testers.",
                            fontSize = 13.5.sp,
                            lineHeight = 19.sp,
                            color = textSecondary,
                        )

                        OutlinedButton(
                            onClick = {
                                when {
                                    isClosedEnrolled && remoteBeta != null -> {
                                        viewModel.selectRelease(remoteBeta)
                                        onNavigateTo(Route.BETA_RELEASE_DETAIL)
                                    }
                                    closedAvailable && !isClosedEnrolled -> showInviteDialog = true
                                    else -> viewModel.refresh()
                                }
                            },
                            enabled = !state.isLoading,
                            shape = RoundedCornerShape(12.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, surfaceBorder),
                            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
                        ) {
                            Text(
                                text =
                                    when {
                                        isClosedEnrolled && remoteBeta != null -> "View Latest Build"
                                        closedAvailable && !isClosedEnrolled -> "Enter Invite Code"
                                        else -> "Check Again"
                                    },
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = textPrimary,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                }
            }

            // Minimal Changelog link row
            item {
                Surface(
                    onClick = { onNavigateTo(Route.CHANGELOG) },
                    shape = RoundedCornerShape(16.dp),
                    color = surfaceCard,
                    border = androidx.compose.foundation.BorderStroke(1.dp, surfaceBorder),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "Release Notes & Changelog",
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = textPrimary,
                        )
                        Icon(
                            Icons.Rounded.ChevronRight,
                            contentDescription = null,
                            tint = textSecondary,
                        )
                    }
                }
            }
        }
    }

    if (showInviteDialog) {
        AlertDialog(
            onDismissRequest = { showInviteDialog = false },
            title = { Text("Closed Beta") },
            text = {
                OutlinedTextField(
                    value = closedInviteCode,
                    onValueChange = { closedInviteCode = it },
                    label = { Text("Invite code") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showInviteDialog = false
                        viewModel.requestClosedBeta(closedInviteCode)
                    },
                    enabled = closedInviteCode.isNotBlank() && !state.isLoading,
                ) {
                    Text("Apply")
                }
            },
            dismissButton = {
                TextButton(onClick = { showInviteDialog = false }) {
                    Text("Cancel")
                }
            },
        )
    }
}
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MyTestingProgramPage(
    onNavigateBack: () -> Unit,
    viewModel: BetaProgramViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    val overview = state.overview
    val tokens = rememberBetaTokens()
    val clipboard = LocalClipboardManager.current
    var serverInput by remember(overview?.serverUrl) { mutableStateOf(overview?.serverUrl.orEmpty()) }
    val urlError =
        remember(serverInput) {
            val trimmed = serverInput.trim()
            if (trimmed.isNotEmpty() && !UpdateUtil.isHttpsUrl(trimmed)) {
                "Security rule: endpoint URL must begin with https://"
            } else null
        }

    Scaffold(
        containerColor = tokens.canvas,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = tokens.canvas),
                title = { Text("My Testing Program", fontWeight = FontWeight.Bold) },
                navigationIcon = { BackButton { onNavigateBack() } },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier =
                Modifier.fillMaxSize()
                    .background(tokens.canvas)
                    .padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item { StatusBanners(state = state, tokens = tokens, onDismiss = { viewModel.clearMessages() }) }

            // Tester Membership Pass
            item {
                BetaCardContainer(tokens = tokens, highlightedBorder = tokens.violet.copy(alpha = 0.45f)) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text(
                                    "TESTER MEMBERSHIP PASS",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.9.sp,
                                    color = tokens.violet,
                                )
                                Text(
                                    overview?.enrollmentType?.label ?: "Not Enrolled",
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 18.sp,
                                    color = tokens.textPrimary,
                                )
                            }
                            SemanticBetaBadge(
                                label = overview?.enrollmentStatus?.label ?: "Standard",
                                color =
                                    if (overview?.enrollmentStatus == BetaEnrollmentStatus.ACTIVE)
                                        tokens.emerald
                                    else tokens.amber,
                                icon =
                                    if (overview?.enrollmentStatus == BetaEnrollmentStatus.ACTIVE)
                                        Icons.Rounded.CheckCircle
                                    else Icons.Rounded.Schedule,
                            )
                        }

                        HorizontalDivider(color = tokens.cardBorder)

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = tokens.softTint,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                    Text(
                                        "ANONYMOUS TESTER ID",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = tokens.textSecondary,
                                    )
                                    Text(
                                        overview?.testerId ?: "-",
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 13.sp,
                                        color = tokens.textPrimary,
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        overview?.testerId?.let {
                                            clipboard.setText(AnnotatedString(it))
                                            ToastUtil.makeToast("Tester ID copied")
                                        }
                                    }
                                ) {
                                    Icon(
                                        Icons.Rounded.ContentCopy,
                                        contentDescription = "Copy Tester ID",
                                        tint = tokens.violet,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Explicit Channel Switcher
            item {
                BetaCardContainer(tokens = tokens) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            "Release Channel",
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp,
                            color = tokens.textPrimary,
                        )
                        Text(
                            "Separate release channels keep your updates predictable. Background checks never switch your channel automatically.",
                            fontSize = 13.sp,
                            lineHeight = 19.sp,
                            color = tokens.textSecondary,
                        )

                        val isStable = overview?.updateChannel != PRE_RELEASE
                        ChannelOptionRow(
                            tokens = tokens,
                            selected = isStable,
                            title = "Stable Channel",
                            subtitle = "Official production builds verified for daily use",
                            accent = tokens.emerald,
                            onClick = { viewModel.setChannelExplicit(STABLE) },
                        )
                        ChannelOptionRow(
                            tokens = tokens,
                            selected = !isStable,
                            title = "Beta Channel",
                            subtitle = "Experimental pre-release builds with early features",
                            accent = tokens.violet,
                            onClick = { viewModel.setChannelExplicit(PRE_RELEASE) },
                        )

                        if (overview?.enrollmentStatus != BetaEnrollmentStatus.NOT_ENROLLED &&
                            overview != null
                        ) {
                            OutlinedButton(
                                onClick = { viewModel.leaveBetaAndSwitchToStable() },
                                shape = RoundedCornerShape(14.dp),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                            ) {
                                Text(
                                    "Leave Beta Program & Revert to Stable",
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }

            // HTTPS Server URL Card
            item {
                BetaCardContainer(tokens = tokens) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            "Beta Distribution Endpoint",
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp,
                            color = tokens.textPrimary,
                        )
                        Text(
                            "Uses GitHub Releases by default. Optionally specify a custom HTTPS beta server URL.",
                            fontSize = 13.sp,
                            lineHeight = 19.sp,
                            color = tokens.textSecondary,
                        )
                        OutlinedTextField(
                            value = serverInput,
                            onValueChange = { serverInput = it },
                            label = { Text("HTTPS Server URL") },
                            placeholder = { Text("https://beta.example.com") },
                            isError = urlError != null,
                            supportingText = {
                                if (urlError != null) {
                                    Text(urlError, color = tokens.coral, fontSize = 11.sp)
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Button(
                            onClick = { viewModel.saveServerUrl(serverInput) },
                            enabled = urlError == null,
                            colors =
                                ButtonDefaults.buttonColors(
                                    containerColor = tokens.violet,
                                    contentColor = Color.White,
                                ),
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        ) {
                            Text("Save Endpoint", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun BetaReleaseDetailsPage(
    onNavigateBack: () -> Unit,
    viewModel: BetaProgramViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val tokens = rememberBetaTokens()
    val release = state.selectedRelease ?: state.overview?.latestBeta ?: state.overview?.latestStable
    val isDark = LocalDarkTheme.current.isDarkTheme()

    val settingsLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            UpdateUtil.installLatestApk(context)
        }
    val permissionLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) {
                UpdateUtil.installLatestApk(context)
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                !context.packageManager.canRequestPackageInstalls()
            ) {
                settingsLauncher.launch(
                    Intent(
                        Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        Uri.parse("package:${context.packageName}"),
                    )
                )
            } else {
                UpdateUtil.installLatestApk(context)
            }
        }

    var showRollbackDialog by remember { mutableStateOf(false) }
    var savedRollbackPath by remember { mutableStateOf<String?>(null) }
    var rollbackSaveError by remember { mutableStateOf<String?>(null) }
    val rollbackScope = rememberCoroutineScope()

    val confirmInstallApk: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            if (context.packageManager.canRequestPackageInstalls()) {
                UpdateUtil.installLatestApk(context)
            } else {
                permissionLauncher.launch(Manifest.permission.REQUEST_INSTALL_PACKAGES)
            }
        } else {
            UpdateUtil.installLatestApk(context)
        }
        Unit
    }

    Scaffold(
        containerColor = tokens.canvas,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = tokens.canvas),
                title = { Text("Release Details", fontWeight = FontWeight.Bold) },
                navigationIcon = { BackButton { onNavigateBack() } },
            )
        },
    ) { padding ->
        if (release == null) {
            Box(
                modifier = Modifier.fillMaxSize().background(tokens.canvas).padding(padding),
                contentAlignment = Alignment.Center,
            ) {
                Text("Select a release from Release History to inspect details.", color = tokens.textSecondary)
            }
            return@Scaffold
        }

        val isThisDownloading = state.downloadingReleaseId == release.id
        val status = if (isThisDownloading) state.downloadStatus else UpdateUtil.DownloadStatus.NotYet
        val progressPct = (status as? UpdateUtil.DownloadStatus.Progress)?.percent ?: 0
        val animatedProgress by
            animateFloatAsState(
                targetValue = (progressPct / 100f).coerceIn(0f, 1f),
                label = "apkProgress",
            )
        val isProgress = status is UpdateUtil.DownloadStatus.Progress
        val isVerifying = status is UpdateUtil.DownloadStatus.Verifying
        val finished = status as? UpdateUtil.DownloadStatus.Finished

        LazyColumn(
            modifier =
                Modifier.fillMaxSize()
                    .background(tokens.canvas)
                    .padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item { StatusBanners(state = state, tokens = tokens, onDismiss = { viewModel.clearMessages() }) }

            // Metadata Header Card
            item {
                val badgeColor =
                    when (release.category) {
                        ReleaseCategory.BETA -> tokens.violet
                        ReleaseCategory.STABLE -> tokens.emerald
                        ReleaseCategory.ARCHIVED -> Color(0xFF64748B)
                    }
                BetaCardContainer(tokens = tokens) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = release.title.ifBlank { "Pengu v${release.versionName}" },
                                fontSize = 20.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = tokens.textPrimary,
                                modifier = Modifier.weight(1f).padding(end = 8.dp),
                            )
                            SemanticBetaBadge(
                                label = release.channelLabel.uppercase(),
                                color = badgeColor,
                                icon =
                                    if (release.category == ReleaseCategory.BETA) Icons.Rounded.Science
                                    else Icons.Rounded.Shield,
                                filled = true,
                            )
                        }
                        Text(
                            text =
                                "v${release.versionName}  ·  Published ${release.publishedAt.substringBefore("T").ifBlank { "Recent" }}  ·  ${release.downloadCount} downloads",
                            fontSize = 12.sp,
                            fontFamily = FontFamily.Monospace,
                            color = tokens.textSecondary,
                        )

                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            SemanticBetaBadge("HTTPS ONLY", tokens.emerald, Icons.Rounded.Lock)
                            SemanticBetaBadge("CERT GUARD", tokens.cyan, Icons.Rounded.VerifiedUser)
                            if (!release.sha256.isNullOrBlank()) {
                                SemanticBetaBadge("SHA-256 READY", tokens.violet, Icons.Rounded.Security)
                            }
                        }
                    }
                }
            }

            // Download & Verification Card
            item {
                BetaCardContainer(
                    tokens = tokens,
                    highlightedBorder = if (finished != null) tokens.emerald else null,
                ) {
                    val installedVer = (state.overview?.installedVersion ?: BuildConfig.VERSION_NAME).toVersion()
                    val releaseVer = release.versionName.toVersion()
                    val isCurrentVersion = releaseVer == installedVer
                    val isRollbackVersion = releaseVer < installedVer

                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            "Verified APK Installer",
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp,
                            color = tokens.textPrimary,
                        )
                        if (isCurrentVersion) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = tokens.emerald.copy(alpha = 0.14f),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(
                                        Icons.Rounded.CheckCircle,
                                        contentDescription = null,
                                        tint = tokens.emerald,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Text(
                                        text = "You are already on this version.",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = tokens.emerald,
                                    )
                                }
                            }
                        } else if (isRollbackVersion) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = tokens.amber.copy(alpha = 0.14f),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Text(
                                        text = "Rollback Version (Older than v${installedVer.toVersionName()})",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = tokens.amber,
                                    )
                                    Text(
                                        text =
                                            "Download & verify this APK first. Because Android does not allow installing an older version over a newer one, Pengu will save it to Downloads so you can uninstall the current version and install this build safely.",
                                        fontSize = 12.sp,
                                        lineHeight = 17.sp,
                                        color = tokens.textSecondary,
                                    )
                                }
                            }
                        }

                        if (!release.sha256.isNullOrBlank()) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = tokens.softTint,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                        Text(
                                            "EXPECTED SHA-256 DIGEST",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = tokens.textSecondary,
                                        )
                                        Text(
                                            text = release.sha256,
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 11.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            color = tokens.textPrimary,
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            clipboard.setText(AnnotatedString(release.sha256))
                                            ToastUtil.makeToast("SHA-256 copied")
                                        }
                                    ) {
                                        Icon(
                                            Icons.Rounded.ContentCopy,
                                            contentDescription = "Copy SHA-256",
                                            tint = tokens.violet,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            }
                        }

                        if (isProgress) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text("Downloading APK over HTTPS...", fontSize = 12.sp, color = tokens.textSecondary)
                                Text(
                                    "$progressPct%",
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = tokens.violet,
                                )
                            }
                            LinearProgressIndicator(
                                progress = { animatedProgress },
                                color = tokens.violet,
                                trackColor = tokens.softTint,
                                modifier = Modifier.fillMaxWidth().height(8.dp).clip(CircleShape),
                            )
                        } else if (isVerifying) {
                            Text(
                                "Verifying SHA-256 checksum & APK signing certificate...",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = tokens.violet,
                            )
                            LinearProgressIndicator(
                                color = tokens.violet,
                                trackColor = tokens.softTint,
                                modifier = Modifier.fillMaxWidth().height(8.dp).clip(CircleShape),
                            )
                        } else if (finished != null) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = tokens.emerald.copy(alpha = 0.14f),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Icon(
                                        Icons.Rounded.CheckCircle,
                                        contentDescription = null,
                                        tint = tokens.emerald,
                                    )
                                    Column {
                                        Text(
                                            text =
                                                if (finished.certVerified)
                                                    "SHA-256 & Signing Certificate Verified"
                                                else "SHA-256 Verified",
                                            fontWeight = FontWeight.Bold,
                                            color = tokens.emerald,
                                            fontSize = 13.sp,
                                        )
                                        Text(
                                            text = finished.sha256Hex,
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 10.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            color = tokens.textSecondary,
                                        )
                                    }
                                }
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = { viewModel.downloadAndVerifyRelease(release) },
                                enabled =
                                    !isCurrentVersion &&
                                        !release.apkUrl.isNullOrBlank() &&
                                        release.isEnabled &&
                                        !isProgress &&
                                        !isVerifying,
                                colors =
                                    ButtonDefaults.buttonColors(
                                        containerColor = if (isRollbackVersion) tokens.amber else tokens.violet,
                                        contentColor = Color.White,
                                    ),
                                shape = RoundedCornerShape(14.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                                modifier = Modifier.weight(1f).heightIn(min = 50.dp),
                            ) {
                                Text(
                                    text =
                                        when {
                                            isCurrentVersion -> "Already Up to Date"
                                            !release.isEnabled -> "Release Disabled"
                                            release.apkUrl.isNullOrBlank() -> "No APK Asset"
                                            isProgress -> "Downloading $progressPct%"
                                            isVerifying -> "Verifying..."
                                            finished != null -> "Re-Verify"
                                            isRollbackVersion -> "Download Rollback"
                                            else -> "Download & Verify APK"
                                        },
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            if (finished != null && !isCurrentVersion) {
                                Button(
                                    onClick = {
                                        if (isRollbackVersion) {
                                            rollbackSaveError = null
                                            savedRollbackPath = null
                                            showRollbackDialog = true
                                            rollbackScope.launch {
                                                UpdateUtil.saveRollbackApkToDownloads(
                                                        context = context,
                                                        versionName = release.versionName,
                                                    )
                                                    .onSuccess { savedRollbackPath = it }
                                                    .onFailure { rollbackSaveError = it.message }
                                            }
                                        } else {
                                            confirmInstallApk()
                                        }
                                    },
                                    colors =
                                        ButtonDefaults.buttonColors(
                                            containerColor = if (isRollbackVersion) tokens.amber else tokens.emerald,
                                            contentColor = Color.White,
                                        ),
                                    shape = RoundedCornerShape(14.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                                    modifier = Modifier.weight(1f).heightIn(min = 50.dp),
                                ) {
                                    Text(
                                        if (isRollbackVersion) "Install Rollback" else "Install Update",
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }

                        Text(
                            text =
                                "Existing app data and downloads stay preserved. Installation opens Android's standard confirmation sheet — never silent.",
                            fontSize = 12.sp,
                            lineHeight = 18.sp,
                            color = tokens.textSecondary,
                        )
                    }
                }
            }

            if (release.knownBugs.isNotEmpty() || release.experimentalFeatures.isNotEmpty()) {
                item {
                    BetaCardContainer(tokens = tokens) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            if (release.experimentalFeatures.isNotEmpty()) {
                                Text(
                                    "Experimental Highlights",
                                    fontWeight = FontWeight.Bold,
                                    color = tokens.textPrimary,
                                )
                                release.experimentalFeatures.forEach {
                                    ProgramBenefitRow(
                                        icon = Icons.Rounded.Science,
                                        tint = tokens.violet,
                                        text = it,
                                        textColor = tokens.textSecondary,
                                    )
                                }
                            }
                            if (release.knownBugs.isNotEmpty()) {
                                Text(
                                    "Known Bugs",
                                    fontWeight = FontWeight.Bold,
                                    color = tokens.amber,
                                )
                                release.knownBugs.forEach {
                                    ProgramBenefitRow(
                                        icon = Icons.Rounded.ErrorOutline,
                                        tint = tokens.amber,
                                        text = it,
                                        textColor = tokens.textSecondary,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item {
                BetaCardContainer(tokens = tokens) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            "Release Notes",
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp,
                            color = tokens.textPrimary,
                        )
                        val blocks =
                            remember(release.releaseNotes) {
                                parseReleaseMarkdownBlocks(release.releaseNotes)
                            }
                        if (blocks.isEmpty()) {
                            Text("No release notes published.", fontSize = 13.sp, color = tokens.textSecondary)
                        } else {
                            ReleaseNoteBlocksColumn(blocks = blocks, isDark = isDark)
                        }
                    }
                }
            }
        }
    }

    if (showRollbackDialog && release != null) {
        AlertDialog(
            onDismissRequest = { showRollbackDialog = false },
            title = {
                Text(
                    text = "Rollback to v${release.versionName}",
                    fontWeight = FontWeight.Bold,
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text =
                            "Android blocks installing an older version over a newer build. Your Downloads folder stays preserved.",
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                    )
                    when {
                        savedRollbackPath != null -> {
                            Text(
                                text =
                                    "1. Verified APK saved to:\n$savedRollbackPath\n\n2. Tap \"Uninstall Current App\" below, then open the saved APK from Downloads to complete rollback.",
                                fontSize = 13.sp,
                                lineHeight = 18.sp,
                                fontWeight = FontWeight.Medium,
                                color = tokens.emerald,
                            )
                        }
                        rollbackSaveError != null -> {
                            Text(
                                text = "Could not export to Downloads: $rollbackSaveError",
                                fontSize = 12.sp,
                                color = tokens.coral,
                            )
                        }
                        else -> {
                            Text(
                                text = "Saving verified APK to Downloads...",
                                fontSize = 13.sp,
                                color = tokens.textSecondary,
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showRollbackDialog = false
                        UpdateUtil.launchUninstallForRollback(context)
                    },
                    enabled = savedRollbackPath != null,
                    colors = ButtonDefaults.buttonColors(containerColor = tokens.amber),
                ) {
                    Text("Uninstall Current App")
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TextButton(
                        onClick = {
                            showRollbackDialog = false
                            confirmInstallApk()
                        }
                    ) {
                        Text("Try Direct Install")
                    }
                    TextButton(onClick = { showRollbackDialog = false }) {
                        Text("Cancel")
                    }
                }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BetaReleaseHistoryPage(
    onNavigateBack: () -> Unit,
    onNavigateTo: (String) -> Unit,
    viewModel: BetaProgramViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    val tokens = rememberBetaTokens()
    val all = state.overview?.allReleases.orEmpty()
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    val counts =
        remember(all) {
            listOf(
                all.size,
                all.count { it.category == ReleaseCategory.BETA },
                all.count { it.category == ReleaseCategory.STABLE },
                all.count { it.category == ReleaseCategory.ARCHIVED },
            )
        }
    val labels = listOf("All", "Beta", "Stable", "Archived")

    val filtered =
        remember(all, selectedTab) {
            when (selectedTab) {
                1 -> all.filter { it.category == ReleaseCategory.BETA }
                2 -> all.filter { it.category == ReleaseCategory.STABLE }
                3 -> all.filter { it.category == ReleaseCategory.ARCHIVED }
                else -> all
            }
        }

    Scaffold(
        containerColor = tokens.canvas,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = tokens.canvas),
                title = { Text("Release History", fontWeight = FontWeight.Bold) },
                navigationIcon = { BackButton { onNavigateBack() } },
                actions = {
                    IconButton(onClick = { viewModel.refresh() }) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Refresh History")
                    }
                },
            )
        },
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().background(tokens.canvas).padding(padding)) {
            Row(
                modifier =
                    Modifier.fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                labels.forEachIndexed { idx, label ->
                    val active = selectedTab == idx
                    val bg by
                        animateColorAsState(
                            if (active) tokens.violet else tokens.card,
                            label = "filterBg",
                        )
                    Surface(
                        shape = CircleShape,
                        color = bg,
                        modifier =
                            Modifier.height(40.dp)
                                .border(
                                    1.dp,
                                    if (active) tokens.violet else tokens.cardBorder,
                                    CircleShape,
                                )
                                .clickable { selectedTab = idx },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "$label (${counts[idx]})",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (active) Color.White else tokens.textPrimary,
                            )
                        }
                    }
                }
            }

            if (filtered.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        "No builds in ${labels[selectedTab]} category.",
                        color = tokens.textSecondary,
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 104.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(filtered, key = { it.id }) { item ->
                        ReleaseHistoryRowCard(
                            item = item,
                            tokens = tokens,
                            onClick = {
                                viewModel.selectRelease(item)
                                onNavigateTo(Route.BETA_RELEASE_DETAIL)
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SegmentedProgramPill(
    title: String,
    selected: Boolean,
    accent: Color,
    textPrimary: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val bg by animateColorAsState(if (selected) accent else Color.Transparent, label = "pillBg")
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = bg,
        modifier = modifier.heightIn(min = 44.dp).clickable(onClick = onClick),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
        ) {
            Text(
                text = title,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = if (selected) Color.White else textPrimary,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun ProgramBenefitRow(
    icon: ImageVector,
    tint: Color,
    text: String,
    textColor: Color,
) {
    val isDark = LocalDarkTheme.current.isDarkTheme()
    val formattedText =
        remember(text, textColor, isDark) {
            parseInlineMarkdown(
                text = text,
                codeBg = if (isDark) Color(0xFF1F2937) else Color(0xFFE2E8F0),
                codeFg = if (isDark) Color(0xFFF8FAFC) else Color(0xFF0F172A),
                boldColor = if (isDark) Color(0xFFF8FAFC) else Color(0xFF0F172A),
                linkColor = tint,
            )
        }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
        Text(text = formattedText, fontSize = 13.sp, lineHeight = 19.sp, color = textColor)
    }
}

@Composable
private fun BetaNavRowCard(
    tokens: BetaPaletteTokens,
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = tokens.card,
        modifier =
            Modifier.fillMaxWidth()
                .border(1.dp, tokens.cardBorder, RoundedCornerShape(18.dp))
                .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier =
                    Modifier.size(42.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(iconTint.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(21.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = tokens.textPrimary)
                Text(subtitle, fontSize = 12.sp, lineHeight = 17.sp, color = tokens.textSecondary)
            }
            Icon(
                Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = tokens.textSecondary,
            )
        }
    }
}

@Composable
private fun ChannelOptionRow(
    tokens: BetaPaletteTokens,
    selected: Boolean,
    title: String,
    subtitle: String,
    accent: Color,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (selected) accent.copy(alpha = 0.1f) else tokens.softTint,
        modifier =
            Modifier.fillMaxWidth()
                .border(
                    width = if (selected) 1.5.dp else 1.dp,
                    color = if (selected) accent else tokens.cardBorder,
                    shape = RoundedCornerShape(16.dp),
                )
                .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector =
                    if (selected) Icons.Rounded.RadioButtonChecked
                    else Icons.Rounded.RadioButtonUnchecked,
                contentDescription = null,
                tint = if (selected) accent else tokens.textSecondary,
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = tokens.textPrimary)
                Text(subtitle, fontSize = 12.sp, color = tokens.textSecondary)
            }
        }
    }
}

@Composable
private fun ReleaseHistoryRowCard(
    item: BetaReleaseItem,
    tokens: BetaPaletteTokens,
    onClick: () -> Unit,
) {
    val badgeColor =
        when (item.category) {
            ReleaseCategory.BETA -> tokens.violet
            ReleaseCategory.STABLE -> tokens.emerald
            ReleaseCategory.ARCHIVED -> Color(0xFF64748B)
        }
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = tokens.card,
        modifier =
            Modifier.fillMaxWidth()
                .border(1.dp, tokens.cardBorder, RoundedCornerShape(18.dp))
                .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = item.title.ifBlank { "Pengu v${item.versionName}" },
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = tokens.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    SemanticBetaBadge(
                        label = item.channelLabel.uppercase(),
                        color = badgeColor,
                    )
                }
                Text(
                    text =
                        "v${item.versionName}  ·  ${item.publishedAt.substringBefore("T").ifBlank { "Recent" }}  ·  ${item.downloadCount} downloads",
                    style = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 11.sp),
                    color = tokens.textSecondary,
                )
            }
            Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = tokens.textSecondary)
        }
    }
}

@Composable
private fun StatusBanners(
    state: BetaProgramUiState,
    tokens: BetaPaletteTokens,
    onDismiss: () -> Unit,
) {
    state.errorMessage?.let { msg ->
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = tokens.coral.copy(alpha = 0.14f),
            border = androidx.compose.foundation.BorderStroke(1.dp, tokens.coral.copy(alpha = 0.35f)),
            modifier = Modifier.fillMaxWidth().clickable(onClick = onDismiss),
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = tokens.coral)
                Text(msg, fontSize = 13.sp, color = tokens.coral, modifier = Modifier.weight(1f))
            }
        }
    }
    state.actionMessage?.let { msg ->
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = tokens.emerald.copy(alpha = 0.14f),
            border = androidx.compose.foundation.BorderStroke(1.dp, tokens.emerald.copy(alpha = 0.35f)),
            modifier = Modifier.fillMaxWidth().clickable(onClick = onDismiss),
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(Icons.Rounded.Info, contentDescription = null, tint = tokens.emerald)
                Text(msg, fontSize = 13.sp, color = tokens.emerald, modifier = Modifier.weight(1f))
            }
        }
    }
}
