package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.web.WebViewThemeSpec
import com.example.ui.icons.AppIcons
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.LocalOledProMode
import com.example.util.ReserveUserProfile

@Composable
internal fun rememberLiveWebViewThemeSpec(): WebViewThemeSpec {
    val isDarkTheme = LocalIsDarkTheme.current
    val isOledMode = LocalOledProMode.current
    val colorScheme = MaterialTheme.colorScheme
    return remember(
        isDarkTheme,
        isOledMode,
        colorScheme.background,
        colorScheme.surface,
        colorScheme.surfaceVariant,
        colorScheme.outline,
        colorScheme.onBackground,
        colorScheme.onSurfaceVariant,
        colorScheme.primary,
    ) {
        WebViewThemeSpec.from(
            isDark = isDarkTheme,
            isOled = isOledMode,
            background = colorScheme.background,
            surface = colorScheme.surface,
            surfaceVariant = colorScheme.surfaceVariant,
            outline = colorScheme.outline,
            onBackground = colorScheme.onBackground,
            onSurfaceVariant = colorScheme.onSurfaceVariant,
            primary = colorScheme.primary,
        )
    }
}

@Composable
internal fun BoxScope.LiveWebViewOverlays(
    isLoading: Boolean,
    loadProgress: Int,
    showChooseMyselfPrompt: Boolean,
    myselfScreenTapCount: Int = 0,
    showNoUsersBanner: Boolean,
    reserveStatusText: String?,
    pickerUsers: List<ReserveUserProfile>?,
    mainFrameError: String?,
    onDismissMyselfPrompt: () -> Unit,
    onContinueMyselfPrompt: () -> Unit,
    onDismissNoUsers: () -> Unit,
    onAddUser: () -> Unit,
    onSelectUser: (ReserveUserProfile) -> Unit,
    onDismissPicker: () -> Unit,
    onReloadError: () -> Unit,
) {
    if (isLoading) {
        LinearProgressIndicator(
            progress = { if (loadProgress in 1..99) loadProgress / 100f else 0.2f },
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .statusBarsPadding(),
        )
    }

    if (showChooseMyselfPrompt) {
        ChooseMyselfPromptCard(
            screenTapCount = myselfScreenTapCount,
            onDismiss = onDismissMyselfPrompt,
            onContinueNow = onContinueMyselfPrompt,
            modifier = Modifier.align(Alignment.TopCenter),
        )
    } else if (showNoUsersBanner) {
        NoUsersSavedBanner(
            onDismiss = onDismissNoUsers,
            onAddUser = onAddUser,
            modifier = Modifier.align(Alignment.TopCenter),
        )
    } else {
        reserveStatusText?.let { statusMsg ->
            ReserveStatusBadge(
                statusMessage = statusMsg,
                modifier = Modifier.align(Alignment.TopCenter),
            )
        }
    }

    pickerUsers?.let { candidates ->
        ReserveUserPickerDialog(
            candidates = candidates,
            onSelectUser = onSelectUser,
            onDismiss = onDismissPicker,
        )
    }

    mainFrameError?.let { errorMsg ->
        LiveWebViewErrorCard(
            errorMessage = errorMsg,
            onReload = onReloadError,
            modifier = Modifier.align(Alignment.Center),
        )
    }
}

@Composable
internal fun ChooseMyselfPromptCard(
    screenTapCount: Int = 0,
    onDismiss: () -> Unit,
    onContinueNow: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ElevatedCard(
        modifier = modifier
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .widthIn(max = 520.dp)
            .fillMaxWidth()
            .testTag("choose_myself_prompt_card"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        ),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "اختر «لنفسي» لإكمال الحجز",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("choose_myself_dismiss_button"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "إغلاق",
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            Text(
                text = "بانتظار الضغط على الشاشة مرتين لإكمال الإجراءات تلقائياً (${screenTapCount.coerceIn(0, MyselfStepTapTracker.REQUIRED_TAPS)}/${MyselfStepTapTracker.REQUIRED_TAPS})، أو اضغط متابعة الآن.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                horizontalArrangement = Arrangement.End,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Button(
                    onClick = onContinueNow,
                    modifier = Modifier.testTag("choose_myself_continue_button"),
                ) {
                    Text("متابعة الآن")
                }
            }
        }
    }
}

@Composable
internal fun NoUsersSavedBanner(
    onDismiss: () -> Unit,
    onAddUser: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ElevatedCard(
        modifier = modifier
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .widthIn(max = 520.dp)
            .fillMaxWidth()
            .testTag("no_users_saved_banner"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer,
        ),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "لا توجد بيانات مستخدم محفوظة",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                )
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("no_users_dismiss_button"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "إغلاق",
                        tint = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            Text(
                text = "أضف بيانات مستخدم واحد على الأقل من الإعدادات لتعبئة نموذج الحجز تلقائياً.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer,
            )
            Row(
                horizontalArrangement = Arrangement.End,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Button(
                    onClick = onAddUser,
                    modifier = Modifier.testTag("no_users_add_button"),
                ) {
                    Text("إضافة مستخدم")
                }
            }
        }
    }
}

@Composable
internal fun ReserveStatusBadge(
    statusMessage: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .widthIn(max = 520.dp)
            .testTag("reserve_status_badge"),
        shape = RoundedCornerShape(999.dp),
        color = MaterialTheme.colorScheme.inverseSurface.copy(alpha = 0.94f),
        shadowElevation = 4.dp,
    ) {
        Text(
            text = statusMessage,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.inverseOnSurface,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
        )
    }
}

@Composable
internal fun ReserveUserPickerDialog(
    candidates: List<ReserveUserProfile>,
    onSelectUser: (ReserveUserProfile) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "اختر المستخدم للحجز",
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                candidates.forEachIndexed { index, user ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectUser(user) }
                            .padding(vertical = 12.dp, horizontal = 8.dp)
                            .testTag("reserve_user_picker_item_${user.id}"),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = user.fullName.ifBlank { "مستخدم بدون اسم" },
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "الرقم القومي: ${user.maskedNationalId()}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (index < candidates.lastIndex) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("reserve_user_picker_cancel"),
            ) {
                Text("إلغاء")
            }
        },
    )
}

@Composable
internal fun LiveWebViewErrorCard(
    errorMessage: String,
    onReload: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ElevatedCard(
        modifier = modifier
            .padding(24.dp)
            .widthIn(max = 420.dp)
            .fillMaxWidth()
            .testTag("live_webview_error_card"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        ),
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = AppIcons.Filled.WarningAmber,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(32.dp),
            )
            Text(
                text = errorMessage,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )
            Button(
                onClick = onReload,
                modifier = Modifier.testTag("live_webview_reload_button"),
            ) {
                Text("إعادة التحميل")
            }
        }
    }
}
