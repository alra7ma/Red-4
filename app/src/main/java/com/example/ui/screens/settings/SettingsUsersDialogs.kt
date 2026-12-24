package com.example.ui.screens.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
internal fun ReserveUserEditDialog(
    initialUser: ReserveUserProfile?,
    onDismiss: () -> Unit,
    onSave: (ReserveUserProfile) -> Unit,
) {
    var nationalId by remember(initialUser) { mutableStateOf(initialUser?.nationalId.orEmpty()) }
    var firstName by remember(initialUser) { mutableStateOf(initialUser?.firstName.orEmpty()) }
    var lastName by remember(initialUser) { mutableStateOf(initialUser?.lastName.orEmpty()) }
    var paymentProofOption by remember(initialUser) {
        mutableStateOf(initialUser?.paymentProofOption ?: PaymentProofOption.DOCUMENTS)
    }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(securePolicy = SecureFlagPolicy.SecureOff),
        title = {
            Text(if (initialUser == null) "إضافة مستخدم" else "تعديل بيانات المستخدم")
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = nationalId,
                    onValueChange = { raw ->
                        nationalId = raw.filter { it.isDigit() }.take(ReserveUsersStore.NATIONAL_ID_LENGTH)
                        errorText = null
                    },
                    label = { Text("الرقم القومي (14 رقم)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("user_national_id_input"),
                )
                OutlinedTextField(
                    value = firstName,
                    onValueChange = {
                        firstName = it
                        errorText = null
                    },
                    label = { Text("الاسم الأول") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("user_first_name_input"),
                )
                OutlinedTextField(
                    value = lastName,
                    onValueChange = {
                        lastName = it
                        errorText = null
                    },
                    label = { Text("الاسم الأخير") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("user_last_name_input"),
                )
                Spacer(modifier = Modifier.padding(top = 2.dp))
                Text(
                    text = "بيانات دعم الدفع",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                PaymentProofOption.entries.forEach { option ->
                    val selected = paymentProofOption == option
                    Surface(
                        onClick = { paymentProofOption = option },
                        shape = MaterialTheme.shapes.small,
                        color = if (selected) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                        },
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (selected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
                            },
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("user_payment_option_${option.name}"),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(
                                selected = selected,
                                onClick = { paymentProofOption = option },
                            )
                            Text(
                                text = option.label,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
                errorText?.let { msg ->
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanId = nationalId.filter { it.isDigit() }
                    val cleanFirst = firstName.trim()
                    val cleanLast = lastName.trim()
                    when {
                        !ReserveUsersStore.isValidNationalId(cleanId) -> {
                            errorText = "الرقم القومي يجب أن يتكون من 14 رقماً"
                        }
                        cleanFirst.isEmpty() -> {
                            errorText = "أدخل الاسم الأول"
                        }
                        cleanLast.isEmpty() -> {
                            errorText = "أدخل الاسم الأخير"
                        }
                        else -> onSave(
                            ReserveUserProfile(
                                id = initialUser?.id ?: java.util.UUID.randomUUID().toString(),
                                nationalId = cleanId,
                                firstName = cleanFirst,
                                lastName = cleanLast,
                                paymentProofOption = paymentProofOption,
                            ),
                        )
                    }
                },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("user_save_button"),
            ) {
                Text("حفظ")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text("إلغاء")
            }
        },
    )
}

@Composable
internal fun ChangeUsersPinDialog(
    store: ReserveUsersStore,
    onDismiss: () -> Unit,
    onChanged: () -> Unit,
) {
    var currentPin by remember { mutableStateOf("") }
    var newPin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(securePolicy = SecureFlagPolicy.SecureOff),
        title = { Text("تغيير الرقم السري") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PinOutlinedTextField(
                    value = currentPin,
                    onValueChange = {
                        currentPin = it.filter { ch -> ch.isDigit() }.take(ReserveUsersStore.MAX_PIN_LENGTH)
                        errorText = null
                    },
                    label = "الرقم السري الحالي",
                    testTag = "users_change_current_pin_input",
                )
                PinOutlinedTextField(
                    value = newPin,
                    onValueChange = {
                        newPin = it.filter { ch -> ch.isDigit() }.take(ReserveUsersStore.MAX_PIN_LENGTH)
                        errorText = null
                    },
                    label = "الرقم السري الجديد",
                    testTag = "users_change_new_pin_input",
                )
                PinOutlinedTextField(
                    value = confirmPin,
                    onValueChange = {
                        confirmPin = it.filter { ch -> ch.isDigit() }.take(ReserveUsersStore.MAX_PIN_LENGTH)
                        errorText = null
                    },
                    label = "تأكيد الرقم السري الجديد",
                    testTag = "users_change_confirm_pin_input",
                )
                errorText?.let { msg ->
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    when {
                        !ReserveUsersStore.isValidPin(newPin) -> {
                            errorText = "الرقم السري الجديد يجب أن يكون 4 إلى 8 أرقام"
                        }
                        newPin != confirmPin -> {
                            errorText = "الرقمان غير متطابقين"
                        }
                        !store.changePin(currentPin, newPin) -> {
                            errorText = "الرقم السري الحالي غير صحيح"
                        }
                        else -> onChanged()
                    }
                },
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text("حفظ")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text("إلغاء")
            }
        },
    )
}

@Composable
internal fun PinOutlinedTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    testTag: String,
    isError: Boolean = false,
    supportingText: String? = null,
    imeAction: ImeAction = ImeAction.Done,
    onDone: (() -> Unit)? = null,
) {
    var visible by remember { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        singleLine = true,
        visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
        // Use Number (not NumberPassword) so system IME does not block screenshots with FLAG_SECURE;
        // characters remain visually masked by PasswordVisualTransformation.
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Number,
            imeAction = imeAction,
        ),
        keyboardActions = KeyboardActions(
            onDone = {
                if (onDone != null) {
                    onDone()
                } else {
                    focusManager.clearFocus(force = true)
                    keyboardController?.hide()
                }
            },
        ),
        isError = isError,
        supportingText = supportingText?.let { msg -> { Text(msg) } },
        trailingIcon = {
            IconButton(
                onClick = { visible = !visible },
                modifier = Modifier.testTag("${testTag}_visibility_toggle"),
            ) {
                Icon(
                    imageVector = if (visible) AppIcons.Filled.VisibilityOff else AppIcons.Filled.Visibility,
                    contentDescription = if (visible) "إخفاء الرقم السري" else "إظهار الرقم السري",
                )
            }
        },
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag),
    )
}
