package com.devrayan.pengu.ui.page.settings

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.EnergySavingsLeaf
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.NewReleases
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SettingsApplications
import androidx.compose.material.icons.rounded.SignalCellular4Bar
import androidx.compose.material.icons.rounded.SignalWifi4Bar
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.VideoFile
import androidx.compose.material.icons.rounded.ViewComfy
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.devrayan.pengu.App
import com.devrayan.pengu.R
import com.devrayan.pengu.ui.common.LocalDarkTheme
import com.devrayan.pengu.ui.common.Route
import com.devrayan.pengu.ui.component.BackButton
import com.devrayan.pengu.ui.component.PenguRateManager
import com.devrayan.pengu.ui.component.PreferencesHintCard
import com.devrayan.pengu.util.EXTRACT_AUDIO
import com.devrayan.pengu.util.PreferenceUtil.getBoolean

private data class PenguSettingEntry(
    val title: String,
    val description: String,
    val icon: ImageVector,
    val onClick: () -> Unit,
)

@SuppressLint("BatteryLife")
@Composable
fun SettingsPage(onNavigateBack: () -> Unit, onNavigateTo: (String) -> Unit) {
    val context = LocalContext.current
    val isDark = LocalDarkTheme.current.isDarkTheme()
    val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
    var showBatteryHint by remember {
        mutableStateOf(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                !pm.isIgnoringBatteryOptimizations(context.packageName)
            } else {
                false
            }
        )
    }
    val intent =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            Intent(android.provider.Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                data = Uri.parse("package:${context.packageName}")
            }
        } else {
            Intent()
        }
    val isActivityAvailable: Boolean =
        if (Build.VERSION.SDK_INT < 23) false
        else if (Build.VERSION.SDK_INT < 33)
            context.packageManager
                .queryIntentActivities(intent, PackageManager.MATCH_ALL)
                .isNotEmpty()
        else
            context.packageManager
                .queryIntentActivities(
                    intent,
                    PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_SYSTEM_ONLY.toLong()),
                )
                .isNotEmpty()

    val launcher =
        rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                showBatteryHint = !pm.isIgnoringBatteryOptimizations(context.packageName)
            }
        }

    val navBottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    var searchQuery by rememberSaveable { mutableStateOf("") }
    val searchLower = searchQuery.trim().lowercase()

    val appearanceEntries =
        listOf(
            PenguSettingEntry(
                title = stringResource(id = R.string.look_and_feel),
                description = "Apple/Android style, Liquid Glass, fonts & player slider",
                icon = Icons.Rounded.Palette,
                onClick = { onNavigateTo(Route.APPEARANCE) },
            ),
            PenguSettingEntry(
                title = stringResource(id = R.string.interface_and_interaction),
                description = stringResource(id = R.string.settings_before_download),
                icon = Icons.Rounded.ViewComfy,
                onClick = { onNavigateTo(Route.INTERACTION) },
            ),
        )

    val downloadEntries =
        listOf(
            PenguSettingEntry(
                title = stringResource(id = R.string.general_settings),
                description = stringResource(id = R.string.general_settings_desc),
                icon = Icons.Rounded.SettingsApplications,
                onClick = { onNavigateTo(Route.GENERAL_DOWNLOAD_PREFERENCES) },
            ),
            PenguSettingEntry(
                title = stringResource(id = R.string.format),
                description = stringResource(id = R.string.format_settings_desc),
                icon =
                    if (EXTRACT_AUDIO.getBoolean()) Icons.Rounded.AudioFile
                    else Icons.Rounded.VideoFile,
                onClick = { onNavigateTo(Route.DOWNLOAD_FORMAT) },
            ),
            PenguSettingEntry(
                title = stringResource(id = R.string.download_directory),
                description = stringResource(id = R.string.download_directory_desc),
                icon = Icons.Rounded.Folder,
                onClick = { onNavigateTo(Route.DOWNLOAD_DIRECTORY) },
            ),
            PenguSettingEntry(
                title = stringResource(id = R.string.network),
                description = stringResource(id = R.string.network_settings_desc),
                icon =
                    if (App.connectivityManager.isActiveNetworkMetered)
                        Icons.Rounded.SignalCellular4Bar
                    else Icons.Rounded.SignalWifi4Bar,
                onClick = { onNavigateTo(Route.NETWORK_PREFERENCES) },
            ),
            PenguSettingEntry(
                title = stringResource(id = R.string.custom_command),
                description = stringResource(id = R.string.custom_command_desc),
                icon = Icons.Rounded.Terminal,
                onClick = { onNavigateTo(Route.TEMPLATE) },
            ),
        )

    val systemEntries =
        listOf(
            PenguSettingEntry(
                title = "Pengu Beta Program",
                description = "Early access builds, Open & Closed Beta & verified APKs",
                icon = Icons.Rounded.NewReleases,
                onClick = { onNavigateTo(Route.BETA_PROGRAM) },
            ),
            PenguSettingEntry(
                title = stringResource(R.string.trouble_shooting),
                description = stringResource(R.string.trouble_shooting_desc),
                icon = Icons.Rounded.BugReport,
                onClick = { onNavigateTo(Route.TROUBLESHOOTING) },
            ),
            PenguSettingEntry(
                title = "Changelog",
                description = "View latest release notes & changelogs",
                icon = Icons.Rounded.NewReleases,
                onClick = { onNavigateTo(Route.CHANGELOG) },
            ),
            PenguSettingEntry(
                title = "Star Pengu on GitHub",
                description = "Show support & star the repository directly on GitHub",
                icon = Icons.Rounded.Star,
                onClick = { PenguRateManager.openGitHubForStar(context) },
            ),
            PenguSettingEntry(
                title = stringResource(id = R.string.about),
                description = stringResource(id = R.string.about_page),
                icon = Icons.Rounded.Info,
                onClick = { onNavigateTo(Route.ABOUT) },
            ),
        )

    val groups =
        listOf(
            "Customize" to appearanceEntries,
            "Downloads & Network" to downloadEntries,
            "Pengu & Support" to systemEntries,
        ).mapNotNull { (header, items) ->
            val filtered =
                if (searchLower.isEmpty()) items
                else items.filter {
                    it.title.lowercase().contains(searchLower) ||
                        it.description.lowercase().contains(searchLower)
                }
            if (filtered.isEmpty()) null else header to filtered
        }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
    ) { innerPadding ->
        LazyColumn(
            modifier =
                Modifier.fillMaxSize()
                    .windowInsetsPadding(WindowInsets.statusBars),
            contentPadding =
                PaddingValues(
                    top = innerPadding.calculateTopPadding() + 8.dp,
                    bottom = 112.dp + navBottomInset,
                    start = 16.dp,
                    end = 16.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BackButton(onNavigateBack)
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = stringResource(id = R.string.settings),
                        style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                }
            }

            item {
                Surface(
                    shape = CircleShape,
                    color = if (isDark) Color(0xFF191B23) else Color(0xFFF3F4F6),
                    border = BorderStroke(0.8.dp, Color.White.copy(alpha = if (isDark) 0.08f else 0.0f)),
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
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
                            if (searchQuery.isEmpty()) {
                                Text(
                                    text = "Search settings...",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontSize = 14.5.sp,
                                )
                            }
                            BasicTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                singleLine = true,
                                textStyle =
                                    MaterialTheme.typography.bodyMedium.copy(
                                        color = MaterialTheme.colorScheme.onSurface,
                                        fontSize = 14.5.sp,
                                    ),
                                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        if (searchQuery.isNotEmpty()) {
                            IconButton(
                                onClick = { searchQuery = "" },
                                modifier = Modifier.size(28.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Clear,
                                    contentDescription = "Clear",
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }
                }
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && searchLower.isEmpty()) {
                item {
                    AnimatedVisibility(
                        visible = showBatteryHint && isActivityAvailable,
                        exit = shrinkVertically() + fadeOut(),
                    ) {
                        PreferencesHintCard(
                            title = stringResource(R.string.battery_configuration),
                            icon = Icons.Rounded.EnergySavingsLeaf,
                            description = stringResource(R.string.battery_configuration_desc),
                        ) {
                            launcher.launch(intent)
                            showBatteryHint =
                                !pm.isIgnoringBatteryOptimizations(context.packageName)
                        }
                    }
                }
            }

            groups.forEach { (sectionTitle, entries) ->
                item(key = "sec_$sectionTitle") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = sectionTitle.uppercase(),
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.7.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 6.dp, top = 4.dp),
                        )
                        SettingsGroupCard(entries = entries, isDark = isDark)
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsGroupCard(
    entries: List<PenguSettingEntry>,
    isDark: Boolean,
) {
    val cardColor = if (isDark) Color(0xFF161820) else Color(0xFFF7F8FA)
    val borderColor = if (isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.06f)

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = cardColor,
        border = BorderStroke(0.8.dp, borderColor),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column {
            entries.forEachIndexed { index, entry ->
                Row(
                    modifier =
                        Modifier.fillMaxWidth()
                            .clickable(onClick = entry.onClick)
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = entry.icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp),
                    )
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = entry.title,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 15.sp,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (entry.description.isNotBlank()) {
                            Text(
                                text = entry.description,
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                        modifier = Modifier.size(20.dp),
                    )
                }
                if (index < entries.lastIndex) {
                    HorizontalDivider(
                        color = borderColor,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }
            }
        }
    }
}
