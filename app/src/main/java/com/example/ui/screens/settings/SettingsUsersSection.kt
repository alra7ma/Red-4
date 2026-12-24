package com.example.ui.screens.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.SecureFlagPolicy
import com.example.ui.icons.AppIcons
import com.example.util.PaymentProofOption
import com.example.util.ReserveUserProfile
import com.example.util.ReserveUsersStore

@Composable
fun SettingsUsersContent() {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val store = remember(context) { ReserveUsersStore(context.applicationContext) }

    val dismissKeyboard = {
        focusManager.clearFocus(force = true)
        keyboardController?.hide()
    }

    var hasPin by remember { mutableStateOf(store.hasPin()) }
    var isUnlocked by remember { mutableStateOf(false) }
    var users by remember { mutableStateOf(store.loadUsers()) }

    // Refresh when a backup import updates stored users/PIN and auto re-lock on leaving Settings
    DisposableEffect(store) {
        val listener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
            hasPin = store.hasPin()
            users = store.loadUsers()
        }
        store.registerChangeListener(listener)
        onDispose {
            store.unregisterChangeListener(listener)
            isUnlocked = false
        }
    }

    val triggerAutoBackup = {
        (context.applicationContext as? com.example.RedCounterApp)?.scheduleAutoBackup(immediate = false)
    }

    var pinEntry by remember { mutableStateOf("") }
    var confirmPinEntry by remember { mutableStateOf("") }
    var pinError by remember { mutableStateOf<String?>(null) }

    var editingUser by remember { mutableStateOf<ReserveUserProfile?>(null) }
    var showUserDialog by remember { mutableStateOf(false) }
    var showChangePinDialog by remember { mutableStateOf(false) }
    var pendingDeleteUser by remember { mutableStateOf<ReserveUserProfile?>(null) }
    var revealedUserIds by remember { mutableStateOf<Set<String>>(emptySet()) }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            SettingsSectionHeader(
                icon = Icons.Filled.Person,
                title = "المستخدمون",
                modifier = Modifier.weight(1f),
            )
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = if (isUnlocked) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceVariant
                },
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        imageVector = if (isUnlocked) AppIcons.Filled.LockOpen else Icons.Filled.Lock,
                        contentDescription = null,
                        tint = if (isUnlocked) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = when {
                            !hasPin -> "إعداد قفل"
                            isUnlocked -> "مفتوح"
                            else -> "مقفول"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (isUnlocked) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                }
            }
        }

        if (!hasPin) {
            Text(
                text = "أنشئ رقماً سرياً (4 إلى 8 أرقام) لقفل بيانات المستخدمين (الرقم القومي والاسم الأول والأخير).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            val submitSetupPin = {
                when {
                    !ReserveUsersStore.isValidPin(pinEntry) -> {
                        pinError = "أدخل رقماً سرياً من 4 إلى 8 أرقام"
                    }
                    pinEntry != confirmPinEntry -> {
                        pinError = "الرقمان غير متطابقين"
                    }
                    store.setPin(pinEntry) -> {
                        dismissKeyboard()
                        hasPin = true
                        isUnlocked = true
                        pinEntry = ""
                        confirmPinEntry = ""
                        pinError = null
                        users = store.loadUsers()
                        triggerAutoBackup()
                    }
                }
            }
            PinOutlinedTextField(
                value = pinEntry,
                onValueChange = { raw ->
                    pinEntry = raw.filter { it.isDigit() }.take(ReserveUsersStore.MAX_PIN_LENGTH)
                    pinError = null
                },
                label = "الرقم السري الجديد",
                testTag = "users_setup_pin_input",
                imeAction = ImeAction.Next,
            )
            PinOutlinedTextField(
                value = confirmPinEntry,
                onValueChange = { raw ->
                    confirmPinEntry = raw.filter { it.isDigit() }.take(ReserveUsersStore.MAX_PIN_LENGTH)
                    pinError = null
                },
                label = "تأكيد الرقم السري",
                isError = pinError != null,
                supportingText = pinError,
                testTag = "users_setup_pin_confirm_input",
                imeAction = ImeAction.Done,
                onDone = submitSetupPin,
            )
            Button(
                onClick = submitSetupPin,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("users_setup_pin_button"),
            ) {
                Icon(imageVector = Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("تعيين الرقم السري وفتح القسم")
            }
        } else if (!isUnlocked) {
            val submitUnlockPin = {
                if (store.verifyPin(pinEntry)) {
                    dismissKeyboard()
                    isUnlocked = true
                    pinEntry = ""
                    pinError = null
                    users = store.loadUsers()
                } else {
                    pinError = "الرقم السري غير صحيح"
                }
            }
            Text(
                text = "هذا القسم محمي برقم سري • عدد المستخدمين المحفوظين: ${users.size}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            PinOutlinedTextField(
                value = pinEntry,
                onValueChange = { raw ->
                    pinEntry = raw.filter { it.isDigit() }.take(ReserveUsersStore.MAX_PIN_LENGTH)
                    pinError = null
                },
                label = "أدخل الرقم السري",
                isError = pinError != null,
                supportingText = pinError,
                testTag = "users_pin_input",
                imeAction = ImeAction.Done,
                onDone = submitUnlockPin,
            )
            Button(
                onClick = submitUnlockPin,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("users_unlock_button"),
            ) {
                Icon(imageVector = Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("فتح قسم المستخدمين")
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = { showChangePinDialog = true },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("users_change_pin_button"),
                ) {
                    Text("تغيير الرقم السري")
                }
                OutlinedButton(
                    onClick = {
                        dismissKeyboard()
                        isUnlocked = false
                        revealedUserIds = emptySet()
                    },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("users_lock_button"),
                ) {
                    Icon(imageVector = Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("قفل")
                }
            }

            if (users.isEmpty()) {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "لا يوجد مستخدمون محفوظون بعد. اضغط «إضافة مستخدم» لإضافة الرقم القومي والاسم الأول والأخير.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            } else {
                users.forEach { user ->
                    val isRevealed = user.id in revealedUserIds
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("reserve_user_card_${user.id}"),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = user.fullName,
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                TextButton(
                                    onClick = {
                                        revealedUserIds = if (isRevealed) {
                                            revealedUserIds - user.id
                                        } else {
                                            revealedUserIds + user.id
                                        }
                                    },
                                    modifier = Modifier.heightIn(min = 48.dp),
                                ) {
                                    Text(
                                        text = if (isRevealed) user.nationalId else user.maskedNationalId(),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                                Text(
                                    text = "إثبات الدفع: ${user.paymentProofOption.label}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.testTag("reserve_user_payment_option_${user.id}"),
                                )
                            }
                            IconButton(
                                onClick = {
                                    editingUser = user
                                    showUserDialog = true
                                },
                                modifier = Modifier.testTag("reserve_user_edit_${user.id}"),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Edit,
                                    contentDescription = "تعديل المستخدم",
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            }
                            IconButton(
                                onClick = { pendingDeleteUser = user },
                                modifier = Modifier.testTag("reserve_user_delete_${user.id}"),
                            ) {
                                Icon(
                                    imageVector = AppIcons.Filled.DeleteOutline,
                                    contentDescription = "حذف المستخدم",
                                    tint = MaterialTheme.colorScheme.error,
                                )
                            }
                        }
                    }
                }
            }

            Button(
                onClick = {
                    editingUser = null
                    showUserDialog = true
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("users_add_button"),
            ) {
                Icon(imageVector = Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("إضافة مستخدم")
            }
        }
    }

    if (showUserDialog) {
        ReserveUserEditDialog(
            initialUser = editingUser,
            onDismiss = {
                showUserDialog = false
                editingUser = null
            },
            onSave = { profile ->
                users = store.upsertUser(profile)
                showUserDialog = false
                editingUser = null
                triggerAutoBackup()
            },
        )
    }

    if (showChangePinDialog) {
        ChangeUsersPinDialog(
            store = store,
            onDismiss = { showChangePinDialog = false },
            onChanged = {
                showChangePinDialog = false
                triggerAutoBackup()
            },
        )
    }

    pendingDeleteUser?.let { targetUser ->
        AlertDialog(
            onDismissRequest = { pendingDeleteUser = null },
            properties = DialogProperties(securePolicy = SecureFlagPolicy.SecureOff),
            title = { Text("حذف المستخدم نهائياً", fontWeight = FontWeight.Bold) },
            text = {
                Text("هل تريد حذف بيانات «${targetUser.fullName}» نهائياً؟ لا يمكن التراجع عن هذا الإجراء.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        users = store.deleteUser(targetUser.id)
                        revealedUserIds = revealedUserIds - targetUser.id
                        pendingDeleteUser = null
                        triggerAutoBackup()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("reserve_user_confirm_delete_button"),
                ) {
                    Text("حذف")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { pendingDeleteUser = null },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text("إلغاء")
                }
            },
        )
    }
}

