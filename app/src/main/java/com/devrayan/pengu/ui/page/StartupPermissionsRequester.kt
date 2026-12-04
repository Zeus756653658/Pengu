package com.devrayan.pengu.ui.page

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import com.devrayan.pengu.util.NOTIFICATION_PERMISSION_ASKED
import com.devrayan.pengu.util.PreferenceUtil.getBoolean
import com.devrayan.pengu.util.PreferenceUtil.updateBoolean
import com.devrayan.pengu.util.STORAGE_PERMISSION_ASKED
import kotlinx.coroutines.delay

/**
 * Prompts for Notifications, Photos/Videos & Audio (Android 13+), and Storage access
 * on fresh app launch right after the splash overlay clears.
 */
@Composable
fun StartupPermissionsRequester(showSplash: Boolean) {
    val context = LocalContext.current
    var showAllFilesDialog by rememberSaveable { mutableStateOf(false) }
    var checkedThisSession by rememberSaveable { mutableStateOf(false) }

    val legacyStorageLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { _ ->
            STORAGE_PERMISSION_ASKED.updateBoolean(true)
        }

    fun triggerStoragePermissionIfNeeded() {
        if (STORAGE_PERMISSION_ASKED.getBoolean()) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            if (!Environment.isExternalStorageManager()) {
                showAllFilesDialog = true
            } else {
                STORAGE_PERMISSION_ASKED.updateBoolean(true)
            }
        } else {
            val granted =
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.WRITE_EXTERNAL_STORAGE,
                ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                legacyStorageLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
            } else {
                STORAGE_PERMISSION_ASKED.updateBoolean(true)
            }
        }
    }

    val mediaAndNotificationLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { _ ->
            NOTIFICATION_PERMISSION_ASKED.updateBoolean(true)
            triggerStoragePermissionIfNeeded()
        }

    LaunchedEffect(showSplash) {
        if (showSplash || checkedThisSession) return@LaunchedEffect
        checkedThisSession = true
        delay(350)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val permissionsToRequest = buildList {
                add(Manifest.permission.POST_NOTIFICATIONS)
                add(Manifest.permission.READ_MEDIA_IMAGES)
                add(Manifest.permission.READ_MEDIA_VIDEO)
                add(Manifest.permission.READ_MEDIA_AUDIO)
            }.filter { perm ->
                ContextCompat.checkSelfPermission(context, perm) != PackageManager.PERMISSION_GRANTED
            }

            if (permissionsToRequest.isNotEmpty() && !NOTIFICATION_PERMISSION_ASKED.getBoolean()) {
                mediaAndNotificationLauncher.launch(permissionsToRequest.toTypedArray())
            } else {
                NOTIFICATION_PERMISSION_ASKED.updateBoolean(true)
                triggerStoragePermissionIfNeeded()
            }
        } else {
            triggerStoragePermissionIfNeeded()
        }
    }

    if (showAllFilesDialog && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        AlertDialog(
            onDismissRequest = {
                STORAGE_PERMISSION_ASKED.updateBoolean(true)
                showAllFilesDialog = false
            },
            icon = { Icon(Icons.Outlined.FolderOpen, contentDescription = null) },
            title = { Text("Storage Access Permission") },
            text = {
                Text(
                    "Pengu needs storage access to save downloaded videos and MP3s directly to your Downloads folder and manage your media library."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        STORAGE_PERMISSION_ASKED.updateBoolean(true)
                        showAllFilesDialog = false
                        runCatching {
                            context.startActivity(
                                Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION).apply {
                                    data = Uri.parse("package:${context.packageName}")
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                }
                            )
                        }.onFailure {
                            runCatching {
                                context.startActivity(
                                    Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION).apply {
                                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    }
                                )
                            }
                        }
                    }
                ) {
                    Text("Allow Access")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        STORAGE_PERMISSION_ASKED.updateBoolean(true)
                        showAllFilesDialog = false
                    }
                ) {
                    Text("Not Now")
                }
            },
        )
    }
}
