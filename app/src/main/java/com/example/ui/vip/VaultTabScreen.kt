package com.example.ui.vip

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.icons.AppIcons
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.SignalEmerald
import com.example.util.copyPlainTextToClipboard
import com.example.vip.SpecAnalyzer
import com.example.vip.VipAnalysisResult
import com.example.vip.VipVaultEntry
import com.example.vip.isFlexVipSource
import kotlinx.coroutines.delay

private enum class VaultAvailabilityFilter(val label: String) {
    ALL("الكل"),
    AVAILABLE("متاح الآن"),
    UNAVAILABLE("غير متاح"),
}

@Composable
fun VaultTabScreen(
    vaultEntries: List<VipVaultEntry>,
    analysisResult: VipAnalysisResult?,
    onUpdateNote: (number: String, note: String) -> Unit,
    onRemoveEntry: (String) -> Unit,
    onClearVault: () -> Unit = {},
    onReserveNumber: (number: String, sourceUrl: String) -> Unit = { _, _ -> },
    onCopied: (String) -> Unit,
) {
    val context = LocalContext.current
    var pendingRemoveEntry by remember { mutableStateOf<VipVaultEntry?>(null) }
    var editingNoteEntry by remember { mutableStateOf<VipVaultEntry?>(null) }
    var showConfirmRemoveUnavailable by remember { mutableStateOf(false) }
    var showConfirmClearAll by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var availabilityFilter by remember { mutableStateOf(VaultAvailabilityFilter.ALL) }
    var lastCopiedNumber by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(lastCopiedNumber) {
        if (lastCopiedNumber != null) {
            delay(1_800L)
            lastCopiedNumber = null
        }
    }

    val analyzedMap = remember(analysisResult) {
        analysisResult?.analyzedNumbers?.associateBy { it.number }.orEmpty()
    }
    val hasLivePool = analysisResult != null && analysisResult.analyzedNumbers.isNotEmpty()
    val liveAvailableCount = remember(vaultEntries, analyzedMap) {
        vaultEntries.count { it.number in analyzedMap }
    }
    val unavailableEntries = remember(vaultEntries, analyzedMap, hasLivePool) {
        if (!hasLivePool) emptyList()
        else vaultEntries.filter { it.number !in analyzedMap }
    }

    val filteredEntries = remember(vaultEntries, searchQuery, availabilityFilter, analyzedMap, hasLivePool) {
        val q = searchQuery.trim()
        vaultEntries.filter { entry ->
            val matchesFilter = when {
                !hasLivePool -> true
                availabilityFilter == VaultAvailabilityFilter.ALL -> true
                availabilityFilter == VaultAvailabilityFilter.AVAILABLE -> entry.number in analyzedMap
                else -> entry.number !in analyzedMap
            }
            val matchesQuery = q.isEmpty() ||
                entry.number.contains(q, ignoreCase = true) ||
                entry.note.contains(q, ignoreCase = true)
            matchesFilter && matchesQuery
        }
    }

    val shareVaultList = {
        val sourceList = if (filteredEntries.isNotEmpty()) filteredEntries else vaultEntries
        if (sourceList.isNotEmpty()) {
            val shareText = buildString {
                appendLine("خزنة الأرقام المفضلة (${sourceList.size}):")
                sourceList.forEach { item ->
                    val statusSuffix = if (hasLivePool) {
                        if (item.number in analyzedMap) " [متاح]" else " [غير متاح]"
                    } else {
                        ""
                    }
                    val noteSuffix = if (item.note.isNotBlank()) " — ${item.note}" else ""
                    appendLine("• ${item.number}$statusSuffix$noteSuffix")
                }
            }.trimEnd()
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, shareText)
            }
            runCatching {
                context.startActivity(Intent.createChooser(intent, "مشاركة قائمة الخزنة"))
            }
        }
    }

    editingNoteEntry?.let { target ->
        var noteDraft by remember(target.number, target.note) { mutableStateOf(target.note) }
        AlertDialog(
            onDismissRequest = { editingNoteEntry = null },
            title = {
                Text(
                    text = if (target.note.isBlank()) "إضافة ملاحظة" else "تعديل الملاحظة",
                    fontWeight = FontWeight.Bold,
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Text(
                            text = target.number,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    OutlinedTextField(
                        value = noteDraft,
                        onValueChange = { noteDraft = it.take(120) },
                        label = { Text("الملاحظة") },
                        placeholder = { Text("مثال: مناسب لشخص محدد أو أولوية عالية") },
                        maxLines = 3,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("vault_note_input"),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateNote(target.number, noteDraft.trim())
                        editingNoteEntry = null
                    },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("vault_save_note_btn"),
                ) {
                    Text("حفظ")
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (target.note.isNotBlank()) {
                        TextButton(
                            onClick = {
                                onUpdateNote(target.number, "")
                                editingNoteEntry = null
                            },
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Text("مسح", color = MaterialTheme.colorScheme.error)
                        }
                    }
                    TextButton(
                        onClick = { editingNoteEntry = null },
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text("إلغاء")
                    }
                }
            },
        )
    }

    pendingRemoveEntry?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingRemoveEntry = null },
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
                    onClick = {
                        onRemoveEntry(target.number)
                        onCopied("تمت إزالة ${target.number} من الخزنة")
                        pendingRemoveEntry = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                    ),
                    modifier = Modifier.testTag("vault_confirm_delete_btn"),
                ) {
                    Text("حذف")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingRemoveEntry = null }) {
                    Text("إلغاء")
                }
            },
        )
    }

    if (showConfirmRemoveUnavailable && unavailableEntries.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = { showConfirmRemoveUnavailable = false },
            title = {
                Text(
                    text = "حذف الأرقام التي لم تعد متوفرة",
                    fontWeight = FontWeight.Bold,
                )
            },
            text = {
                Text("هل تريد حذف ${unavailableEntries.size} رقم لم يعد متوفراً من الخزنة نهائياً؟")
            },
            confirmButton = {
                Button(
                    onClick = {
                        val targets = unavailableEntries.map { it.number }
                        targets.forEach { onRemoveEntry(it) }
                        showConfirmRemoveUnavailable = false
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                    ),
                    modifier = Modifier.testTag("vault_confirm_remove_unavailable_btn"),
                ) {
                    Text("حذف الكل")
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmRemoveUnavailable = false }) {
                    Text("إلغاء")
                }
            },
        )
    }

    if (showConfirmClearAll && vaultEntries.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = { showConfirmClearAll = false },
            title = {
                Text(
                    text = "حذف كل الخزنة",
                    fontWeight = FontWeight.Bold,
                )
            },
            text = {
                Text("سيقوم التطبيق بحذف جميع الأرقام الموجودة في الخزنة (${vaultEntries.size} رقم) نهائياً. هل توافق على المتابعة؟")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onClearVault()
                        showConfirmClearAll = false
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                    ),
                    modifier = Modifier.testTag("vault_confirm_clear_all_btn"),
                ) {
                    Text("حذف الكل")
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmClearAll = false }) {
                    Text("إلغاء")
                }
            },
        )
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "vault_header_card") {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, SignalAmber.copy(alpha = 0.45f)),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 14.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(
                                imageVector = AppIcons.Filled.BookmarkAdded,
                                contentDescription = null,
                                tint = SignalAmber,
                            )
                            Column {
                                Text(
                                    text = "خزنة الأرقام المفضلة (${vaultEntries.size})",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = if (hasLivePool) {
                                        "متاح الآن في الفرز الحالي: $liveAvailableCount رقم"
                                    } else {
                                        "محفوظة بشكل دائم لمتابعة توافرها بسهولة"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (hasLivePool && liveAvailableCount > 0) SignalEmerald
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        if (vaultEntries.isNotEmpty()) {
                            IconButton(
                                onClick = shareVaultList,
                                modifier = Modifier.testTag("vault_share_list_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Share,
                                    contentDescription = "مشاركة قائمة الخزنة",
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    }
                }
            }

            if (vaultEntries.isNotEmpty()) {
                item(key = "vault_search_and_filter") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            singleLine = true,
                            placeholder = { Text("ابحث بالرقم أو الملاحظة…") },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Filled.Search,
                                    contentDescription = null,
                                )
                            },
                            trailingIcon = {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(
                                        onClick = { searchQuery = "" },
                                        modifier = Modifier.testTag("vault_clear_search_btn"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Close,
                                            contentDescription = "مسح البحث",
                                        )
                                    }
                                }
                            },
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("vault_search_input"),
                        )
                        if (hasLivePool) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                VaultAvailabilityFilter.entries.forEach { filter ->
                                    val count = when (filter) {
                                        VaultAvailabilityFilter.ALL -> vaultEntries.size
                                        VaultAvailabilityFilter.AVAILABLE -> liveAvailableCount
                                        VaultAvailabilityFilter.UNAVAILABLE -> unavailableEntries.size
                                    }
                                    FilterChip(
                                        selected = availabilityFilter == filter,
                                        onClick = { availabilityFilter = filter },
                                        label = {
                                            Text(
                                                text = "${filter.label} ($count)",
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        },
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("vault_filter_${filter.name}"),
                                    )
                                }
                            }
                        }
                    }
                }

                item(key = "vault_clear_all_button") {
                    OutlinedButton(
                        onClick = { showConfirmClearAll = true },
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error,
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.6f)),
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("vault_clear_all_btn"),
                    ) {
                        Icon(
                            imageVector = AppIcons.Filled.DeleteOutline,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "حذف كل الأرقام من الخزنة",
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }

            if (unavailableEntries.isNotEmpty()) {
                item(key = "vault_remove_unavailable_button") {
                    Button(
                        onClick = { showConfirmRemoveUnavailable = true },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = MaterialTheme.colorScheme.onError,
                        ),
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("vault_remove_unavailable_btn"),
                    ) {
                        Icon(
                            imageVector = AppIcons.Filled.DeleteOutline,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "حذف الأرقام التي لم تعد متوفرة",
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }

            if (vaultEntries.isEmpty()) {
                item(key = "vault_empty_card") {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Star,
                                contentDescription = null,
                                tint = SignalAmber,
                                modifier = Modifier.size(38.dp),
                            )
                            Text(
                                text = "الخزنة فارغة حالياً",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "اضغط أيقونة النجمة بجانب أي رقم في السجل لحفظه هنا بشكل دائم.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            } else if (filteredEntries.isEmpty()) {
                item(key = "vault_no_filter_matches") {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("vault_no_matches_notice"),
                    ) {
                        Text(
                            text = "لا توجد أرقام مطابقة للبحث أو التصفية الحالية.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp),
                        )
                    }
                }
            } else {
                items(filteredEntries, key = { "${it.sourceUrl}|${it.number}" }) { entry ->
                    val isLiveAvailable = entry.number in analyzedMap
                    val isUnavailable = hasLivePool && !isLiveAvailable
                    val isCopiedNow = lastCopiedNumber == entry.number
                    val cardContainerColor = if (isUnavailable) {
                        MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.38f)
                    } else {
                        MaterialTheme.colorScheme.surface
                    }
                    val cardBorderColor = when {
                        isUnavailable -> MaterialTheme.colorScheme.error.copy(alpha = 0.55f)
                        isLiveAvailable -> SignalEmerald.copy(alpha = 0.65f)
                        else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
                    }
                    val numberTextColor = if (isUnavailable) {
                        MaterialTheme.colorScheme.onErrorContainer
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    }
                    val analyzedItem = remember(entry.number, entry.sourceUrl, analyzedMap) {
                        analyzedMap[entry.number] ?: SpecAnalyzer.analyzeSingleNumber(
                            rawInput = entry.number,
                            includeExtendedPartitions = isFlexVipSource(entry.sourceUrl),
                        )
                    }
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("vault_card_${entry.number}"),
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(containerColor = cardContainerColor),
                        border = BorderStroke(
                            width = if (isUnavailable) 1.2.dp else 1.dp,
                            color = cardBorderColor,
                        ),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 10.dp, end = 6.dp, top = 8.dp, bottom = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            val numberFontScale = LocalVipNumberFontScale.current
                            val isExpandedNumberRow = numberFontScale > 1.08f
                            val numberContent: @Composable () -> Unit = {
                                if (analyzedItem != null) {
                                    VisualNumberAnatomyRow(item = analyzedItem, compact = true)
                                } else {
                                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                        Text(
                                            text = entry.number,
                                            color = numberTextColor,
                                            maxLines = 1,
                                            softWrap = false,
                                            style = MaterialTheme.typography.titleMedium.copy(
                                                fontFamily = JetBrainsMonoFamily,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = (16f * numberFontScale).sp,
                                            ),
                                        )
                                    }
                                }
                            }
                            if (isExpandedNumberRow) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(end = 4.dp, top = 2.dp, bottom = 2.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    numberContent()
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    if (entry.note.isNotBlank()) {
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = SignalAmber.copy(alpha = 0.14f),
                                            modifier = Modifier.weight(1f, fill = false),
                                        ) {
                                            Text(
                                                text = entry.note,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color = SignalAmber,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                            )
                                        }
                                    } else {
                                        Spacer(modifier = Modifier.width(1.dp))
                                    }
                                    if (!isUnavailable) {
                                        ReserveNumberChipButton(
                                            number = entry.number,
                                            onClick = { onReserveNumber(entry.number, entry.sourceUrl) },
                                            tag = "vault_reserve_btn_${entry.number}",
                                        )
                                    }
                                }
                            } else {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        numberContent()

                                        if (entry.note.isNotBlank()) {
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = SignalAmber.copy(alpha = 0.14f),
                                            ) {
                                                Text(
                                                    text = entry.note,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = SignalAmber,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                                )
                                            }
                                        }
                                    }

                                    if (!isUnavailable) {
                                        ReserveNumberChipButton(
                                            number = entry.number,
                                            onClick = { onReserveNumber(entry.number, entry.sourceUrl) },
                                            tag = "vault_reserve_btn_${entry.number}",
                                        )
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                TextButton(
                                    onClick = { editingNoteEntry = entry },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("vault_edit_note_btn_${entry.number}"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Edit,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = if (entry.note.isBlank()) "ملاحظة" else "تعديل الملاحظة",
                                        style = MaterialTheme.typography.labelMedium,
                                    )
                                }

                                IconButton(
                                    onClick = {
                                        context.copyPlainTextToClipboard(entry.number)
                                        lastCopiedNumber = entry.number
                                        onCopied("تم نسخ ${entry.number}")
                                    },
                                    modifier = Modifier.testTag("vault_copy_btn_${entry.number}"),
                                ) {
                                    Icon(
                                        imageVector = if (isCopiedNow) Icons.Filled.Check else AppIcons.Filled.ContentCopy,
                                        contentDescription = "نسخ الرقم",
                                        tint = if (isCopiedNow) SignalEmerald else MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(19.dp),
                                    )
                                }

                                IconButton(
                                    onClick = { pendingRemoveEntry = entry },
                                    modifier = Modifier.testTag("vault_delete_btn_${entry.number}"),
                                ) {
                                    Icon(
                                        imageVector = AppIcons.Filled.DeleteOutline,
                                        contentDescription = "إزالة من الخزنة",
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item(key = "vault_bottom_spacer") { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }
}
