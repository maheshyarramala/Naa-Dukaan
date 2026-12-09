package com.example.ui.screens.settings

import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddToDrive
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.LocaleHelper
import com.example.data.local.entity.BackupMetadataEntity
import com.example.data.local.model.BackupStatus
import com.example.data.repository.FailureReason
import com.example.data.repository.OperationResult
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.KiranaCard
import com.example.ui.components.KiranaTopBar
import com.example.ui.components.StatusBadge
import com.example.ui.theme.LocalKiranaColors
import com.example.ui.viewmodel.BackupUiState
import kotlinx.coroutines.launch

@Composable
fun BackupRestoreScreen(
    uiState: BackupUiState,
    languageCode: String,
    onExportToUri: (Uri, (OperationResult<BackupMetadataEntity>) -> Unit) -> Unit,
    onInspectUri: (Uri, (FailureReason) -> Unit) -> Unit,
    onDismissPendingRestore: () -> Unit,
    onConfirmRestorePending: ((OperationResult<BackupMetadataEntity>) -> Unit) -> Unit,
    onAttemptCloudUpload: ((OperationResult<Unit>) -> Unit) -> Unit,
    onAttemptCloudRestore: ((OperationResult<BackupMetadataEntity>) -> Unit) -> Unit,
    onRestoreLatestSafetySnapshot: ((OperationResult<BackupMetadataEntity>) -> Unit) -> Unit = {},
    onCreateSafetySnapshot: ((Boolean) -> Unit) -> Unit = {},
    onRefreshIntegrityCheck: () -> Unit = {},
    nightlyAutoBackupEnabled: Boolean = true,
    lastAutoBackupTimestamp: Long = 0L,
    onToggleNightlyAutoBackup: (Boolean) -> Unit = {},
    onShareLatestSnapshot: () -> Boolean = { false },
    googleDriveBackupUri: String = "",
    googleDriveBackupName: String = "",
    lastDriveBackupTimestamp: Long = 0L,
    onLinkDriveBackupTarget: (Uri, String) -> Unit = { _, _ -> },
    onClearDriveBackupTarget: () -> Unit = {},
    onMarkDriveBackupCompleted: () -> Unit = {},
    onSendSnapshotToGoogleDriveApp: ((Boolean) -> Unit) -> Unit = {},
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val semantic = LocalKiranaColors.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var cloudNotice by remember { mutableStateOf<String?>(null) }
    var showSafetyRestoreConfirm by remember { mutableStateOf(false) }

    val snapshotCreatedMsg = stringResource(R.string.p6_backup_snapshot_created)
    val snapshotFailedMsg = stringResource(R.string.backup_error_generic)

    val registryOwner = LocalActivityResultRegistryOwner.current
    val exportLauncher = if (registryOwner != null) {
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.CreateDocument("application/json"),
        ) { uri ->
            if (uri != null) {
                onExportToUri(uri) { res ->
                    scope.launch {
                        val msg = when (res) {
                            is OperationResult.Success ->
                                context.getString(R.string.backup_export_success, res.data.recordCount)
                            is OperationResult.Error ->
                                context.getString(R.string.backup_error_generic)
                        }
                        snackbarHostState.showSnackbar(msg)
                    }
                }
            }
        }
    } else null

    val importLauncher = if (registryOwner != null) {
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.OpenDocument(),
        ) { uri ->
            if (uri != null) {
                onInspectUri(uri) { reason ->
                    scope.launch {
                        val msg = when (reason) {
                            is FailureReason.UnsupportedBackupVersion ->
                                context.getString(R.string.backup_error_version, reason.foundVersion)
                            is FailureReason.InvalidBackupFile ->
                                context.getString(R.string.backup_error_invalid, reason.detail)
                            else -> context.getString(R.string.backup_error_generic)
                        }
                        snackbarHostState.showSnackbar(msg)
                    }
                }
            }
        }
    } else null

    val linkDriveLauncher = if (registryOwner != null) {
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.CreateDocument("application/json"),
        ) { uri ->
            if (uri != null) {
                try {
                    context.contentResolver.takePersistableUriPermission(
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                    )
                } catch (_: Exception) {
                    // Some providers grant temporary write access only
                }
                val displayName = resolveDocumentDisplayName(context, uri)
                    ?: "NaaDukaan_GoogleDrive_Backup.json"
                onLinkDriveBackupTarget(uri, displayName)
                onExportToUri(uri) { res ->
                    if (res is OperationResult.Success) {
                        onMarkDriveBackupCompleted()
                    }
                    scope.launch {
                        val msg = when (res) {
                            is OperationResult.Success ->
                                context.getString(R.string.backup_drive_linked_success, res.data.recordCount)
                            is OperationResult.Error ->
                                context.getString(R.string.backup_error_generic)
                        }
                        snackbarHostState.showSnackbar(msg)
                    }
                }
            }
        }
    } else null

    Scaffold(
        modifier = modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            KiranaTopBar(
                title = stringResource(R.string.backup_screen_title),
                subtitle = stringResource(R.string.p6_backup_subtitle),
                onBack = onBack,
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .testTag("backup_list"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Phase 6D: Live SQLite Integrity & Health Card
            item {
                val report = uiState.integrityReport
                KiranaCard(
                    containerColor = if (report?.isHealthy != false) semantic.creditBg else semantic.debitBg,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("backup_integrity_card"),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.VerifiedUser,
                                    contentDescription = null,
                                    tint = if (report?.isHealthy != false) semantic.creditFg else semantic.debitFg,
                                )
                                Text(
                                    text = stringResource(R.string.p6_data_integrity_title),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            IconButton(
                                onClick = onRefreshIntegrityCheck,
                                modifier = Modifier.testTag("backup_integrity_refresh_btn"),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = stringResource(R.string.p6_data_integrity_recheck),
                                )
                            }
                        }
                        if (report != null) {
                            val sizeKb = (report.databaseFileSizeBytes / 1024L).coerceAtLeast(1L)
                            Text(
                                text = stringResource(
                                    if (report.isHealthy) R.string.p6_data_integrity_ok else R.string.p6_data_integrity_issue,
                                    report.schemaVersion,
                                    report.totalCoreRecords,
                                    sizeKb,
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = if (report.isHealthy) semantic.creditFg else semantic.debitFg,
                            )
                            Text(
                                text = stringResource(
                                    R.string.p6_data_integrity_breakdown,
                                    report.customersCount,
                                    report.productsCount,
                                    report.salesCount,
                                    report.purchasesCount,
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            Text(
                                text = stringResource(R.string.p6_data_integrity_checking),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            // Local Privacy & Checksum Assurance Card (opaque container prevents shadow bleed)
            item {
                KiranaCard(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            Icons.Default.Security,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = stringResource(R.string.backup_privacy_title),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                            Text(
                                text = stringResource(R.string.backup_privacy_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f),
                            )
                        }
                    }
                }
            }

            // User's Own Google Drive Backup & Restore Card (Zero Developer Access)
            item {
                val isDriveLinked = googleDriveBackupUri.isNotBlank()
                KiranaCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("backup_user_google_drive_card"),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(
                                    imageVector = if (isDriveLinked) Icons.Default.CloudDone else Icons.Default.AddToDrive,
                                    contentDescription = null,
                                    tint = if (isDriveLinked) semantic.creditFg else MaterialTheme.colorScheme.primary,
                                )
                                Text(
                                    text = stringResource(R.string.backup_user_drive_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            StatusBadge(
                                text = stringResource(
                                    if (isDriveLinked) R.string.backup_drive_status_connected
                                    else R.string.backup_drive_status_user_owned
                                ),
                                backgroundColor = if (isDriveLinked) semantic.creditBg else MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = if (isDriveLinked) semantic.creditFg else MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                        }

                        Text(
                            text = stringResource(R.string.backup_user_drive_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )

                        if (isDriveLinked) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = semantic.creditBg,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Text(
                                        text = stringResource(
                                            R.string.backup_drive_linked_file,
                                            googleDriveBackupName.ifBlank { "NaaDukaan_GoogleDrive_Backup.json" },
                                        ),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = semantic.creditFg,
                                    )
                                    if (lastDriveBackupTimestamp > 0L) {
                                        Text(
                                            text = stringResource(
                                                R.string.backup_drive_last_synced,
                                                LocaleHelper.formatDateTime(lastDriveBackupTimestamp, languageCode),
                                            ),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }

                            Button(
                                onClick = {
                                    val targetUri = Uri.parse(googleDriveBackupUri)
                                    onExportToUri(targetUri) { res ->
                                        if (res is OperationResult.Success) {
                                            onMarkDriveBackupCompleted()
                                        }
                                        scope.launch {
                                            val msg = when (res) {
                                                is OperationResult.Success ->
                                                    context.getString(R.string.backup_drive_sync_success, res.data.recordCount)
                                                is OperationResult.Error ->
                                                    context.getString(R.string.backup_drive_relink_needed)
                                            }
                                            snackbarHostState.showSnackbar(msg)
                                        }
                                    }
                                },
                                enabled = !uiState.isBusy,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("backup_drive_now_button"),
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(stringResource(R.string.backup_drive_backup_now_cta))
                            }

                            OutlinedButton(
                                onClick = {
                                    val targetUri = Uri.parse(googleDriveBackupUri)
                                    onInspectUri(targetUri) { reason ->
                                        scope.launch {
                                            val msg = when (reason) {
                                                is FailureReason.UnsupportedBackupVersion ->
                                                    context.getString(R.string.backup_error_version, reason.foundVersion)
                                                is FailureReason.InvalidBackupFile ->
                                                    context.getString(R.string.backup_error_invalid, reason.detail)
                                                else -> context.getString(R.string.backup_drive_relink_needed)
                                            }
                                            snackbarHostState.showSnackbar(msg)
                                        }
                                    }
                                },
                                enabled = !uiState.isBusy,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("backup_drive_restore_linked_button"),
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Icon(Icons.Default.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(stringResource(R.string.backup_drive_restore_linked_cta))
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                TextButton(
                                    onClick = {
                                        linkDriveLauncher?.launch("NaaDukaan_GoogleDrive_Backup.json")
                                    },
                                    enabled = !uiState.isBusy,
                                ) {
                                    Text(stringResource(R.string.backup_drive_change_file_cta))
                                }
                                TextButton(
                                    onClick = {
                                        onClearDriveBackupTarget()
                                        scope.launch {
                                            snackbarHostState.showSnackbar(
                                                context.getString(R.string.backup_drive_disconnected_msg)
                                            )
                                        }
                                    },
                                    enabled = !uiState.isBusy,
                                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                ) {
                                    Icon(Icons.Default.LinkOff, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(stringResource(R.string.backup_drive_disconnect_cta))
                                }
                            }
                        } else {
                            Button(
                                onClick = {
                                    linkDriveLauncher?.launch("NaaDukaan_GoogleDrive_Backup.json")
                                },
                                enabled = !uiState.isBusy,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("backup_drive_connect_button"),
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Icon(Icons.Default.AddToDrive, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(stringResource(R.string.backup_drive_connect_cta))
                            }
                        }

                        OutlinedButton(
                            onClick = {
                                onSendSnapshotToGoogleDriveApp { ok ->
                                    if (!ok) {
                                        scope.launch { snackbarHostState.showSnackbar(snapshotFailedMsg) }
                                    }
                                }
                            },
                            enabled = !uiState.isBusy,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("backup_send_to_drive_app_button"),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.backup_drive_upload_app_cta))
                        }

                        OutlinedButton(
                            onClick = {
                                importLauncher?.launch(arrayOf("application/json", "*/*"))
                            },
                            enabled = !uiState.isBusy,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("backup_restore_from_drive_picker_button"),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Icon(Icons.Default.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.backup_drive_pick_restore_cta))
                        }
                    }
                }
            }

            // Nightly 9:00 PM Auto-Backup Card
            item {
                KiranaCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Schedule,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = stringResource(R.string.backup_auto_nightly_title),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        text = stringResource(R.string.backup_auto_nightly_desc),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Switch(
                                checked = nightlyAutoBackupEnabled,
                                onCheckedChange = onToggleNightlyAutoBackup,
                                modifier = Modifier.testTag("backup_nightly_auto_switch"),
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            StatusBadge(
                                text = stringResource(
                                    if (nightlyAutoBackupEnabled) R.string.backup_auto_schedule_badge
                                    else R.string.backup_auto_paused_badge
                                ),
                                backgroundColor = if (nightlyAutoBackupEnabled) semantic.creditBg else MaterialTheme.colorScheme.surfaceVariant,
                                contentColor = if (nightlyAutoBackupEnabled) semantic.creditFg else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (lastAutoBackupTimestamp > 0L) {
                                Text(
                                    text = stringResource(
                                        R.string.backup_auto_last_run,
                                        LocaleHelper.formatDateTime(lastAutoBackupTimestamp, languageCode),
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }

            // Local SAF Export, Safety Snapshot & Restore Actions
            item {
                KiranaCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.backup_local_section_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Button(
                            onClick = {
                                exportLauncher?.launch("NaaDukaan_Backup_${System.currentTimeMillis()}.json")
                            },
                            enabled = !uiState.isBusy,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("backup_export_button"),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.backup_export_cta))
                        }
                        OutlinedButton(
                            onClick = {
                                onCreateSafetySnapshot { ok ->
                                    scope.launch {
                                        snackbarHostState.showSnackbar(if (ok) snapshotCreatedMsg else snapshotFailedMsg)
                                    }
                                }
                            },
                            enabled = !uiState.isBusy,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("backup_create_snapshot_btn"),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Icon(Icons.Default.Save, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.p6_backup_create_snapshot_cta))
                        }
                        OutlinedButton(
                            onClick = {
                                importLauncher?.launch(arrayOf("application/json", "*/*"))
                            },
                            enabled = !uiState.isBusy,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("backup_import_button"),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Icon(Icons.Default.UploadFile, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.backup_restore_cta))
                        }
                        if (uiState.latestSafetySnapshotTimestamp != null) {
                            OutlinedButton(
                                onClick = { showSafetyRestoreConfirm = true },
                                enabled = !uiState.isBusy,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("backup_restore_safety_button"),
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Icon(Icons.Default.History, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(stringResource(R.string.backup_restore_safety_cta))
                            }
                            OutlinedButton(
                                onClick = {
                                    val shared = onShareLatestSnapshot()
                                    if (!shared) {
                                        scope.launch { snackbarHostState.showSnackbar(snapshotFailedMsg) }
                                    }
                                },
                                enabled = !uiState.isBusy,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("backup_share_snapshot_button"),
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Icon(Icons.Default.Share, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(stringResource(R.string.backup_share_latest_cta))
                            }
                            Text(
                                text = stringResource(
                                    R.string.backup_restore_safety_subtitle,
                                    LocaleHelper.formatDateTime(uiState.latestSafetySnapshotTimestamp, languageCode),
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            // Cloud Backup Connector (Honest Configuration Status)
            item {
                KiranaCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.CloudOff, contentDescription = null, tint = semantic.warningFg)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = uiState.cloudProviderName.ifBlank {
                                        stringResource(R.string.backup_cloud_title)
                                    },
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            StatusBadge(
                                text = stringResource(
                                    if (uiState.isCloudConfigured) R.string.backup_cloud_ready
                                    else R.string.backup_cloud_not_configured
                                ),
                                backgroundColor = if (uiState.isCloudConfigured) semantic.creditBg else semantic.warningBg,
                                contentColor = if (uiState.isCloudConfigured) semantic.creditFg else semantic.warningFg,
                            )
                        }
                        Text(
                            text = stringResource(R.string.backup_cloud_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (cloudNotice != null) {
                            Text(
                                text = cloudNotice!!,
                                style = MaterialTheme.typography.bodySmall,
                                color = semantic.warningFg,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.testTag("backup_cloud_status_banner"),
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedButton(
                                onClick = {
                                    onAttemptCloudUpload { res ->
                                        cloudNotice = when (res) {
                                            is OperationResult.Success -> context.getString(R.string.backup_cloud_upload_ok)
                                            is OperationResult.Error -> if (res.reason == FailureReason.CloudBackupNotConfigured) {
                                                context.getString(R.string.backup_cloud_not_configured_msg)
                                            } else context.getString(R.string.backup_error_generic)
                                        }
                                    }
                                },
                                enabled = !uiState.isBusy,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("backup_cloud_upload_button"),
                            ) {
                                Text(stringResource(R.string.backup_cloud_upload_cta))
                            }
                            OutlinedButton(
                                onClick = {
                                    onAttemptCloudRestore { res ->
                                        cloudNotice = when (res) {
                                            is OperationResult.Success -> context.getString(R.string.backup_restore_success)
                                            is OperationResult.Error -> if (res.reason == FailureReason.CloudBackupNotConfigured) {
                                                context.getString(R.string.backup_cloud_not_configured_msg)
                                            } else context.getString(R.string.backup_error_generic)
                                        }
                                    }
                                },
                                enabled = !uiState.isBusy,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("backup_cloud_restore_button"),
                            ) {
                                Text(stringResource(R.string.backup_cloud_restore_cta))
                            }
                        }
                    }
                }
            }

            // Backup History
            item {
                Text(
                    text = stringResource(R.string.backup_history_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
            }
            if (uiState.history.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Default.History,
                        title = stringResource(R.string.backup_history_empty),
                        description = "",
                    )
                }
            } else {
                items(uiState.history, key = { it.id }) { item ->
                    val (bg, fg) = when (item.status) {
                        BackupStatus.SUCCESS, BackupStatus.VERIFIED_RESTORE -> semantic.creditBg to semantic.creditFg
                        BackupStatus.FAILED -> semantic.debitBg to semantic.debitFg
                    }
                    KiranaCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = stringResource(item.backupType.labelRes),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                )
                                StatusBadge(
                                    text = stringResource(item.status.labelRes),
                                    backgroundColor = bg,
                                    contentColor = fg,
                                )
                            }
                            Text(
                                text = stringResource(
                                    R.string.backup_meta_summary,
                                    item.recordCount,
                                    item.checksumSha256.take(12),
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = LocaleHelper.formatDateTime(item.createdAt, languageCode),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }

    // Verified Restore Preview Confirmation Dialog (Phase 6D Metadata + Overwrite Warning + Backup-First CTA)
    uiState.pendingPreview?.let { preview ->
        AlertDialog(
            onDismissRequest = onDismissPendingRestore,
            title = { Text(stringResource(R.string.backup_restore_preview_title), fontWeight = FontWeight.Bold) },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.testTag("backup_restore_preview_dialog"),
                ) {
                    Text(
                        text = stringResource(
                            R.string.p6_backup_preview_meta,
                            LocaleHelper.formatDateTime(preview.createdAt, languageCode),
                            preview.appVersionName,
                            preview.schemaVersion,
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = stringResource(
                            R.string.backup_restore_preview_stats,
                            preview.recordCount,
                            preview.customersCount,
                            preview.productsCount,
                            preview.salesCount,
                            preview.purchasesCount,
                            preview.suppliersCount,
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text(
                        text = "SHA-256: ${preview.checksumSha256.take(16)}...",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Surface(
                        color = semantic.warningBg,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Icon(
                                imageVector = Icons.Default.WarningAmber,
                                contentDescription = null,
                                tint = semantic.warningFg,
                            )
                            Text(
                                text = stringResource(R.string.backup_restore_safety_note),
                                style = MaterialTheme.typography.bodySmall,
                                color = semantic.warningFg,
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            onCreateSafetySnapshot { ok ->
                                scope.launch {
                                    snackbarHostState.showSnackbar(if (ok) snapshotCreatedMsg else snapshotFailedMsg)
                                }
                            }
                        },
                        enabled = !uiState.isBusy,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("backup_preview_backup_first_btn"),
                    ) {
                        Icon(Icons.Default.Save, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.p6_backup_first_cta))
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onConfirmRestorePending { res ->
                            scope.launch {
                                val msg = when (res) {
                                    is OperationResult.Success -> context.getString(R.string.backup_restore_success)
                                    is OperationResult.Error -> context.getString(R.string.backup_error_generic)
                                }
                                snackbarHostState.showSnackbar(msg)
                            }
                        }
                    },
                    enabled = !uiState.isBusy,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                    modifier = Modifier.testTag("backup_restore_confirm_button"),
                ) {
                    Text(stringResource(R.string.backup_restore_confirm_cta))
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissPendingRestore) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }

    if (showSafetyRestoreConfirm) {
        AlertDialog(
            onDismissRequest = { showSafetyRestoreConfirm = false },
            title = { Text(stringResource(R.string.backup_restore_safety_dialog_title)) },
            text = { Text(stringResource(R.string.backup_restore_safety_dialog_desc)) },
            confirmButton = {
                Button(
                    onClick = {
                        showSafetyRestoreConfirm = false
                        onRestoreLatestSafetySnapshot { res ->
                            scope.launch {
                                val msg = when (res) {
                                    is OperationResult.Success -> context.getString(R.string.backup_restore_success)
                                    is OperationResult.Error -> context.getString(R.string.backup_error_generic)
                                }
                                snackbarHostState.showSnackbar(msg)
                            }
                        }
                    },
                    enabled = !uiState.isBusy,
                    modifier = Modifier.testTag("backup_restore_safety_confirm_button"),
                ) {
                    Text(stringResource(R.string.backup_restore_confirm_cta))
                }
            },
            dismissButton = {
                TextButton(onClick = { showSafetyRestoreConfirm = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}

private fun resolveDocumentDisplayName(context: android.content.Context, uri: Uri): String? {
    return try {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0 && cursor.moveToFirst()) cursor.getString(idx) else null
        }
    } catch (_: Exception) {
        null
    }
}
