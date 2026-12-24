package com.example.ui.vip

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import com.example.vip.VipVaultEntry

@Composable
internal fun VaultConfirmDeleteEntryDialog(
    target: VipVaultEntry,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "حذف من الخزنة نهائياً",
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Text("هل تريد الحذف نهائياً؟ سيتم حذف الرقم ${target.number} من الخزنة.")
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                ),
                modifier = Modifier.testTag("vault_confirm_delete_btn"),
            ) {
                Text("حذف")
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
internal fun VaultConfirmRemoveUnavailableDialog(
    unavailableCount: Int,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "حذف الأرقام التي لم تعد متوفرة",
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Text("هل تريد حذف $unavailableCount رقم لم يعد متوفراً من الخزنة نهائياً؟")
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                ),
                modifier = Modifier.testTag("vault_confirm_remove_unavailable_btn"),
            ) {
                Text("حذف الكل")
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
internal fun VaultConfirmClearAllDialog(
    totalCount: Int,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "حذف كل الخزنة",
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Text("سيقوم التطبيق بحذف جميع الأرقام الموجودة في الخزنة ($totalCount رقم) نهائياً. هل توافق على المتابعة؟")
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                ),
                modifier = Modifier.testTag("vault_confirm_clear_all_btn"),
            ) {
                Text("حذف الكل")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("إلغاء")
            }
        },
    )
}
