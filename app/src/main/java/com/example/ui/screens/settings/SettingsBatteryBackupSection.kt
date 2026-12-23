package com.example.ui.screens.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.icons.AppIcons
import com.example.ui.theme.SignalEmerald
import com.example.util.BackupStorageHelper
import com.example.util.CountFormatter

@Composable
fun SettingsBatteryBackupContent(
    totalSnapshotsCount: Int,
    isIgnoringBatteryOptimizations: Boolean,
    isBackgroundDataUnrestricted: Boolean,
    onRequestIgnoreBatteryOptimizations: () -> Unit,
    onRequestUnrestrictedData: () -> Unit,
    onOpenAppSettings: () -> Unit = {},
    isUnusedAppRestrictionsDisabled: Boolean = true,
    isUnusedAppRestrictionsSupported: Boolean = true,
    onRequestDisableUnusedAppRestrictions: () -> Unit = {},
    onExportLocalBackup: () -> Unit,
    onImportLocalBackup: () -> Unit,
    onImportAllBackupsInFolder: (() -> Unit)? = null,
    backupFolderPath: String = BackupStorageHelper.BACKUP_FOLDER_DISPLAY_PATH,
    backupFolderStatusText: String? = null,
    isBackupFolderLinked: Boolean = false,
    onChangeBackupFolder: (() -> Unit)? = null,
) {
    SettingsSectionHeader(
        icon = AppIcons.Filled.BatteryChargingFull,
        title = stringResource(R.string.settings_background_title),
    )

    val outlinedBorder = BorderStroke(
        width = 1.dp,
        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
    )

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        PermissionStatusRow(
            label = if (isIgnoringBatteryOptimizations) "البطارية غير مقيدة ✓" else "استثناء البطارية",
            icon = AppIcons.Filled.BatteryChargingFull,
            isGranted = isIgnoringBatteryOptimizations,
            onClick = onRequestIgnoreBatteryOptimizations,
            testTag = "settings_battery_button",
        )

        PermissionStatusRow(
            label = if (isBackgroundDataUnrestricted) "بيانات غير مقيدة ✓" else "بيانات غير مقيدة",
            icon = AppIcons.Filled.DataSaverOff,
            isGranted = isBackgroundDataUnrestricted,
            onClick = onRequestUnrestrictedData,
            testTag = "settings_data_unrestricted_button",
        )

        if (isUnusedAppRestrictionsSupported) {
            PermissionStatusRow(
                label = stringResource(
                    if (isUnusedAppRestrictionsDisabled) {
                        R.string.settings_unused_app_restrictions_done
                    } else {
                        R.string.settings_unused_app_restrictions
                    },
                ),
                icon = AppIcons.Filled.WarningAmber,
                isGranted = isUnusedAppRestrictionsDisabled,
                onClick = onRequestDisableUnusedAppRestrictions,
                testTag = "settings_unused_app_restrictions_button",
            )
        }

        TextButton(
            onClick = onOpenAppSettings,
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("settings_open_app_settings_button"),
        ) {
            Icon(
                imageVector = Icons.Outlined.Settings,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.settings_open_app_settings),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }

    SettingsSubtleDivider()

    // Full Local JSON Backup (Readings, Logs, Settings, VIP & Profiles)
    SettingsSectionHeader(
        icon = AppIcons.Filled.Backup,
        title = "النسخ الاحتياطي الشامل",
    )

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        border = BorderStroke(
            width = 1.dp,
            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f),
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = "المتاح حالياً: ${CountFormatter.formatCount(totalSnapshotsCount.toLong())} سجل قراءة",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = "المجلد التلقائي: $backupFolderPath",
                style = MaterialTheme.typography.bodySmall,
                color = if (isBackupFolderLinked) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
            if (!backupFolderStatusText.isNullOrBlank()) {
                Text(
                    text = backupFolderStatusText,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }

    if (onChangeBackupFolder != null) {
        OutlinedButton(
            onClick = onChangeBackupFolder,
            shape = MaterialTheme.shapes.medium,
            border = outlinedBorder,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("change_backup_folder_button"),
        ) {
            Text(
                text = if (isBackupFolderLinked) {
                    "تغيير مجلد النسخ الاحتياطي التلقائي"
                } else {
                    "ربط مجلد «عداد الأرقام» التلقائي"
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FilledTonalButton(
            onClick = onExportLocalBackup,
            shape = MaterialTheme.shapes.medium,
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp)
                .testTag("export_local_backup_button"),
        ) {
            Text(
                text = "تصدير",
                style = MaterialTheme.typography.labelLarge,
                textAlign = TextAlign.Center,
                maxLines = 2,
            )
        }

        OutlinedButton(
            onClick = onImportLocalBackup,
            shape = MaterialTheme.shapes.medium,
            border = outlinedBorder,
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp)
                .testTag("import_local_backup_button"),
        ) {
            Text(
                text = "استيراد",
                style = MaterialTheme.typography.labelLarge,
                textAlign = TextAlign.Center,
                maxLines = 2,
            )
        }
    }

    if (onImportAllBackupsInFolder != null) {
        OutlinedButton(
            onClick = onImportAllBackupsInFolder,
            shape = MaterialTheme.shapes.medium,
            border = outlinedBorder,
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("import_all_folder_backups_button"),
        ) {
            Icon(
                imageVector = AppIcons.Filled.Backup,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.settings_import_all_backups_in_folder),
                style = MaterialTheme.typography.labelLarge,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun PermissionStatusRow(
    label: String,
    icon: ImageVector,
    isGranted: Boolean,
    onClick: () -> Unit,
    testTag: String,
) {
    if (isGranted) {
        Surface(
            onClick = onClick,
            shape = MaterialTheme.shapes.medium,
            color = SignalEmerald.copy(alpha = 0.10f),
            border = BorderStroke(1.dp, SignalEmerald.copy(alpha = 0.35f)),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag(testTag),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = SignalEmerald,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = label,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = SignalEmerald.copy(alpha = 0.16f),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = null,
                            tint = SignalEmerald,
                            modifier = Modifier.size(13.dp),
                        )
                        Text(
                            text = "مفعّل",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = SignalEmerald,
                        )
                    }
                }
            }
        }
    } else {
        FilledTonalButton(
            onClick = onClick,
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag(testTag),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = label,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
