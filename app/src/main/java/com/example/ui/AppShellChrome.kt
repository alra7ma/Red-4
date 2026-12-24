package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.MonitorPreset
import com.example.ui.navigation.AppTab
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.SignalEmerald
import com.example.util.BackupStorageHelper

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AppShellTopBar(
    monitorPreset: MonitorPreset,
    isLive: Boolean,
    isPausedNoInternet: Boolean,
    activeAccent: Color,
) {
    val topBarTitle = when (monitorPreset) {
        MonitorPreset.VODAFONE_RED -> "عداد أرقام ريد"
        MonitorPreset.VODAFONE_FLEX -> "عداد أرقام فليكس"
    }
    Column {
        Surface(
            color = MaterialTheme.colorScheme.background,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(TopAppBarDefaults.windowInsets)
                    .padding(horizontal = 16.dp, vertical = 2.dp)
                    .padding(bottom = 2.dp),
                contentAlignment = Alignment.Center,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(
                                when {
                                    isPausedNoInternet -> SignalAmber
                                    isLive -> SignalEmerald
                                    else -> activeAccent
                                }
                            ),
                    )
                    Text(
                        text = topBarTitle,
                        style = MaterialTheme.typography.titleLarge.copy(
                            platformStyle = PlatformTextStyle(includeFontPadding = false),
                        ),
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("top_bar_title"),
                    )
                }
            }
        }
        HorizontalDivider(
            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f),
        )
    }
}

@Composable
internal fun AppShellBottomBar(
    currentTab: AppTab,
    onSelectTab: (AppTab) -> Unit,
) {
    NavigationBar(tonalElevation = 2.dp) {
        AppTab.entries.forEach { tab ->
            val selected = currentTab == tab
            NavigationBarItem(
                selected = selected,
                onClick = { onSelectTab(tab) },
                icon = {
                    Icon(
                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                        contentDescription = stringResource(tab.titleRes),
                    )
                },
                label = {
                    Text(
                        text = stringResource(tab.titleRes),
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                modifier = Modifier.testTag(tab.testTag),
            )
        }
    }
}

@Composable
internal fun AppShellNavigationRail(
    currentTab: AppTab,
    onSelectTab: (AppTab) -> Unit,
) {
    NavigationRail(modifier = Modifier.fillMaxHeight()) {
        AppTab.entries.forEach { tab ->
            val selected = currentTab == tab
            NavigationRailItem(
                selected = selected,
                onClick = { onSelectTab(tab) },
                icon = {
                    Icon(
                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                        contentDescription = stringResource(tab.titleRes),
                    )
                },
                label = {
                    Text(
                        text = stringResource(tab.titleRes),
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                modifier = Modifier.testTag(tab.testTag),
            )
        }
    }
}

@Composable
internal fun BackupFolderSetupDialog(
    isImportFlow: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "مجلد النسخ الاحتياطي التلقائي",
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Text(
                text = if (isImportFlow) {
                    "لاستيراد جميع النسخ الاحتياطية تلقائياً من مجلد «${BackupStorageHelper.BACKUP_FOLDER_NAME}» بعد التثبيت، اضغط «متابعة» ثم اختر مجلد «${BackupStorageHelper.BACKUP_FOLDER_NAME}» واضغط «استخدام هذا المجلد» مرة واحدة فقط."
                } else {
                    "سيتم حفظ جميع النسخ تلقائياً داخل مجلد «${BackupStorageHelper.BACKUP_FOLDER_NAME}» في جذر الذاكرة الداخلية. " +
                        "بسبب قيود أندرويد للوصول إلى جذر الذاكرة، اضغط «متابعة» ثم أنشئ أو اختر مجلد «${BackupStorageHelper.BACKUP_FOLDER_NAME}» واضغط «استخدام هذا المجلد» مرة واحدة فقط."
                },
            )
        },
        confirmButton = {
            Button(onClick = onConfirm) {
                Text("متابعة")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("إلغاء")
            }
        },
    )
}

@Composable
internal fun UnusedAppRestrictionsDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(R.string.unused_app_restrictions_dialog_title),
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Text(text = stringResource(R.string.unused_app_restrictions_dialog_message))
        },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                modifier = Modifier.testTag("unused_app_restrictions_dialog_confirm"),
            ) {
                Text(text = stringResource(R.string.unused_app_restrictions_dialog_confirm))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("unused_app_restrictions_dialog_cancel"),
            ) {
                Text(text = stringResource(R.string.unused_app_restrictions_dialog_cancel))
            }
        },
    )
}
