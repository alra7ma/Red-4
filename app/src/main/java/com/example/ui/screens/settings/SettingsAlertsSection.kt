package com.example.ui.screens.settings

import android.app.TimePickerDialog
import android.text.format.DateFormat
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.MonitorPreferences
import com.example.ui.icons.AppIcons
import com.example.util.QuietHoursHelper

@Composable
fun SettingsAlertsContent(
    prefs: MonitorPreferences,
    onFlashDropAlertChange: (Boolean) -> Unit,
    onAutoVipSnapshotChange: (Boolean) -> Unit,
    onQuietHoursEnabledChange: (Boolean) -> Unit,
    onQuietStartMinutesChange: (Int) -> Unit,
    onQuietEndMinutesChange: (Int) -> Unit,
    onMorningSummaryEnabledChange: (Boolean) -> Unit,
    onTestMorningSummary: () -> Unit,
    onVibrationChange: (Boolean) -> Unit,
    @Suppress("UNUSED_PARAMETER")
    onSelectAlertTone: (uri: String, title: String) -> Unit = { _, _ -> },
    onTestAlert: () -> Unit,
) {
    val context = LocalContext.current

    SettingSwitchRow(
        title = "الفرز التلقائي عند القفزات",
        checked = prefs.autoVipSnapshotOnDropEnabled,
        onCheckedChange = onAutoVipSnapshotChange,
        testTag = "switch_auto_vip_snapshot",
    )

    // Quiet Sleep Hours
    SettingSwitchRow(
        title = "كتم التنبيهات في وقت النوم",
        checked = prefs.quietHoursEnabled,
        onCheckedChange = onQuietHoursEnabledChange,
        testTag = "switch_quiet_hours",
    )

    if (prefs.quietHoursEnabled) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedButton(
                onClick = {
                    TimePickerDialog(
                        context,
                        { _, hour, minute -> onQuietStartMinutesChange(hour * 60 + minute) },
                        prefs.quietStartMinutes / 60,
                        prefs.quietStartMinutes % 60,
                        DateFormat.is24HourFormat(context),
                    ).show()
                },
                shape = MaterialTheme.shapes.medium,
                border = BorderStroke(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
                ),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("quiet_start_time_button"),
            ) {
                Icon(
                    imageVector = AppIcons.Filled.Schedule,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "من ${QuietHoursHelper.formatMinutes12h(prefs.quietStartMinutes)}",
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            OutlinedButton(
                onClick = {
                    TimePickerDialog(
                        context,
                        { _, hour, minute -> onQuietEndMinutesChange(hour * 60 + minute) },
                        prefs.quietEndMinutes / 60,
                        prefs.quietEndMinutes % 60,
                        DateFormat.is24HourFormat(context),
                    ).show()
                },
                shape = MaterialTheme.shapes.medium,
                border = BorderStroke(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
                ),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("quiet_end_time_button"),
            ) {
                Icon(
                    imageVector = AppIcons.Filled.Schedule,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "إلى ${QuietHoursHelper.formatMinutes12h(prefs.quietEndMinutes)}",
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        SettingSwitchRow(
            title = "ملخص ${QuietHoursHelper.formatMinutes12h(prefs.quietEndMinutes)}",
            checked = prefs.morningSummaryEnabled,
            onCheckedChange = onMorningSummaryEnabledChange,
            testTag = "switch_morning_summary",
        )

        FilledTonalButton(
            onClick = onTestMorningSummary,
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("test_morning_summary_button"),
        ) {
            Text("تجربة ملخص الصباح")
        }
    }

    SettingsSubtleDivider(
        modifier = Modifier.testTag("alerts_group_divider"),
    )

    SettingSwitchRow(
        title = "إنذار عند الزيادة",
        checked = prefs.flashDropAlertEnabled,
        onCheckedChange = onFlashDropAlertChange,
        testTag = "switch_flash_drop",
    )
    SettingSwitchRow(
        title = stringResource(R.string.settings_vibration),
        checked = prefs.vibrationEnabled,
        onCheckedChange = onVibrationChange,
        testTag = "switch_vibration",
    )

    Button(
        onClick = onTestAlert,
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .testTag("test_alert_button"),
        shape = MaterialTheme.shapes.medium,
    ) {
        Icon(
            imageVector = AppIcons.Filled.NotificationsActive,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(text = stringResource(R.string.btn_test_alert), maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
