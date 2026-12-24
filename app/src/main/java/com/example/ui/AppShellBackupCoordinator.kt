package com.example.ui

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.RedCounterApp
import com.example.util.BackupStorageHelper
import com.example.util.SystemSettingsHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal class AppShellBackupState(
    val backupTreeUri: Uri?,
    val canWriteBackupDirectly: Boolean,
    val checkedDirectBackupAccess: Boolean,
    val freshInstallImportCheckCompleted: Boolean,
    val initialAutoRestoreCompleted: Boolean,
    val pendingFolderPickerForImport: Boolean,
    val pendingImportAllAfterFolderPick: Boolean,
    val isImportingAllBackups: Boolean,
    val showBackupFolderSetupDialog: Boolean,
    val triggerImportAllOnBackupDialogConfirm: Boolean,
    val backupFolderStatusText: String,
    val triggerExportBackup: () -> Unit,
    val triggerImportAllBackupsFromFolder: () -> Unit,
    val launchImportBackup: () -> Unit,
    val openBackupFolderSetup: (forImport: Boolean) -> Unit,
    val dismissBackupFolderSetup: () -> Unit,
    val confirmBackupFolderSetup: () -> Unit,
    val formatBackupFolderPath: () -> String,
) {
    val isBackupFolderLinked: Boolean
        get() = backupTreeUri != null || canWriteBackupDirectly
}

@Composable
internal fun rememberAppShellBackupCoordinator(
    context: Context,
    viewModel: MonitorViewModel,
    pendingExportBackup: MutableStateFlow<Boolean>?,
    onClearPendingExportBackup: () -> Unit,
): AppShellBackupState {
    val coroutineScope = rememberCoroutineScope()

    var backupTreeUri by remember { mutableStateOf(BackupStorageHelper.readBackupTreeUri(context)) }
    var canWriteBackupDirectly by remember { mutableStateOf(false) }
    var checkedDirectBackupAccess by remember { mutableStateOf(false) }
    var freshInstallImportCheckCompleted by remember { mutableStateOf(false) }
    var pendingFolderPickerForImport by remember { mutableStateOf(false) }
    var isImportingAllBackups by remember { mutableStateOf(false) }
    var showBackupFolderSetupDialog by remember { mutableStateOf(false) }
    var triggerExportOnBackupDialogConfirm by remember { mutableStateOf(false) }
    var triggerImportAllOnBackupDialogConfirm by remember { mutableStateOf(false) }
    var pendingExportAfterFolderPick by remember { mutableStateOf(false) }
    var pendingImportAllAfterFolderPick by remember { mutableStateOf(false) }

    val appInstance = context.applicationContext as? RedCounterApp
    val initialAutoRestoreCompleted by (appInstance?.initialAutoRestoreCompleted
        ?: remember { MutableStateFlow(true) }).collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        val writable = withContext(Dispatchers.IO) {
            BackupStorageHelper.canWriteDirectlyToInternalRoot()
        }
        canWriteBackupDirectly = writable
        checkedDirectBackupAccess = true
    }

    LaunchedEffect(initialAutoRestoreCompleted, checkedDirectBackupAccess, backupTreeUri, canWriteBackupDirectly) {
        if (!initialAutoRestoreCompleted || !checkedDirectBackupAccess) return@LaunchedEffect
        if (backupTreeUri != null || canWriteBackupDirectly || BackupStorageHelper.hasPromptedFreshInstallImport(context)) {
            freshInstallImportCheckCompleted = true
            return@LaunchedEffect
        }
        val hasData = viewModel.hasExistingUserData()
        if (!hasData) {
            BackupStorageHelper.markFreshInstallImportPrompted(context)
            triggerExportOnBackupDialogConfirm = false
            triggerImportAllOnBackupDialogConfirm = true
            showBackupFolderSetupDialog = true
        }
        freshInstallImportCheckCompleted = true
    }

    var backupFolderStatusText by remember {
        val lastMeta = BackupStorageHelper.readLastBackupMeta(context)
        mutableStateOf(
            when {
                lastMeta != null -> "آخر نسخة: ${lastMeta.first}"
                backupTreeUri != null -> "المجلد التلقائي جاهز للحفظ المباشر"
                else -> "يُحفظ تلقائياً داخل «${BackupStorageHelper.BACKUP_FOLDER_NAME}» بعد ربطه مرة واحدة"
            },
        )
    }

    lateinit var pickBackupFolderLauncher: androidx.activity.result.ActivityResultLauncher<Uri?>

    fun saveBackupToTree(treeUri: Uri) {
        coroutineScope.launch {
            backupFolderStatusText = "جاري حفظ النسخة الاحتياطية…"
            val json = viewModel.exportLocalBackupJson()
            val fileName = BackupStorageHelper.buildBackupFileName()
            val result = withContext(Dispatchers.IO) {
                BackupStorageHelper.saveJsonBackupToTree(
                    context = context,
                    treeUri = treeUri,
                    fileName = fileName,
                    jsonContent = json,
                )
            }
            if (result.success) {
                backupTreeUri = treeUri
                backupFolderStatusText = "تم الحفظ: ${result.fileName}"
            } else {
                BackupStorageHelper.clearBackupTreeUri(context)
                backupTreeUri = null
                backupFolderStatusText = result.errorMessage ?: "أعد اختيار مجلد «${BackupStorageHelper.BACKUP_FOLDER_NAME}»"
                pendingExportAfterFolderPick = true
                pickBackupFolderLauncher.launch(BackupStorageHelper.buildInitialBackupFolderUri())
            }
        }
    }

    fun prepareFolderBackupsPreview(
        files: List<Pair<String, String>>,
        replaceExisting: Boolean = false,
    ) {
        isImportingAllBackups = true
        backupFolderStatusText = "جاري استيراد ${files.size} نسخ احتياطية…"
        viewModel.mergeMultipleBackupImportsDirectly(
            files = files,
            replaceExisting = replaceExisting,
        ) { importedCount, invalidCount, uniqueSnapshotsCount ->
            if (importedCount == 0) {
                backupFolderStatusText = "لا توجد ملفات نسخ احتياطية صالحة في المجلد"
            } else {
                val skippedSuffix = if (invalidCount > 0) " (تم تجاهل $invalidCount غير صالحة)" else ""
                backupFolderStatusText = "تم استيراد $importedCount نسخ ($uniqueSnapshotsCount قراءة)$skippedSuffix"
            }
            isImportingAllBackups = false
        }
    }

    fun importAllBackupsFromTree(treeUri: Uri) {
        isImportingAllBackups = true
        coroutineScope.launch {
            backupFolderStatusText = "جاري قراءة جميع النسخ من المجلد…"
            val hasData = viewModel.hasExistingUserData()
            val files = withContext(Dispatchers.IO) {
                BackupStorageHelper.readAllBackupJsonFilesFromTree(context, treeUri)
            }
            if (files.isEmpty()) {
                backupFolderStatusText = "لا توجد ملفات نسخ احتياطية في المجلد"
                isImportingAllBackups = false
            } else {
                prepareFolderBackupsPreview(files, replaceExisting = !hasData)
            }
        }
    }

    pickBackupFolderLauncher = rememberLauncherForActivityResult(
        contract = BackupStorageHelper.OpenBackupFolderContract(),
    ) { uri ->
        pendingFolderPickerForImport = false
        if (uri == null) {
            pendingExportAfterFolderPick = false
            pendingImportAllAfterFolderPick = false
            isImportingAllBackups = false
            return@rememberLauncherForActivityResult
        }
        BackupStorageHelper.saveBackupTreeUri(context, uri)
        backupTreeUri = uri
        if (pendingExportAfterFolderPick) {
            pendingExportAfterFolderPick = false
            pendingImportAllAfterFolderPick = false
            saveBackupToTree(uri)
        } else if (pendingImportAllAfterFolderPick) {
            pendingImportAllAfterFolderPick = false
            importAllBackupsFromTree(uri)
        } else {
            isImportingAllBackups = true
            coroutineScope.launch {
                val hasData = viewModel.hasExistingUserData()
                if (!hasData) {
                    val allFiles = withContext(Dispatchers.IO) {
                        BackupStorageHelper.readAllBackupJsonFilesFromTree(context, uri)
                    }
                    if (allFiles.isNotEmpty()) {
                        prepareFolderBackupsPreview(allFiles, replaceExisting = true)
                        return@launch
                    }
                } else {
                    (context.applicationContext as? RedCounterApp)
                        ?.scheduleAutoBackup(immediate = true)
                }
                backupFolderStatusText = "المجلد مرتبط وجاهز للحفظ المباشر"
                isImportingAllBackups = false
            }
        }
    }

    fun triggerExportBackup() {
        val currentUri = BackupStorageHelper.readBackupTreeUri(context)
        if (currentUri != null) {
            saveBackupToTree(currentUri)
            return
        }
        coroutineScope.launch {
            backupFolderStatusText = "جاري حفظ النسخة الاحتياطية…"
            val json = viewModel.exportLocalBackupJson()
            val fileName = BackupStorageHelper.buildBackupFileName()
            val directResult = withContext(Dispatchers.IO) {
                BackupStorageHelper.trySaveDirectlyToInternalRoot(
                    context = context,
                    fileName = fileName,
                    jsonContent = json,
                )
            }
            if (directResult != null && directResult.success) {
                backupFolderStatusText = "تم الحفظ تلقائياً: ${directResult.fileName}"
            } else {
                backupFolderStatusText = "يلزم ربط مجلد «${BackupStorageHelper.BACKUP_FOLDER_NAME}» مرة واحدة"
                triggerExportOnBackupDialogConfirm = true
                triggerImportAllOnBackupDialogConfirm = false
                showBackupFolderSetupDialog = true
            }
        }
    }

    fun triggerImportAllBackupsFromFolder() {
        isImportingAllBackups = true
        coroutineScope.launch {
            backupFolderStatusText = "جاري البحث عن النسخ الاحتياطية في المجلد…"
            val hasData = viewModel.hasExistingUserData()
            val files = withContext(Dispatchers.IO) {
                BackupStorageHelper.loadAllBackupFilesFromFolder(context)
            }
            if (files.isNotEmpty()) {
                prepareFolderBackupsPreview(files, replaceExisting = !hasData)
            } else if (BackupStorageHelper.readBackupTreeUri(context) != null || canWriteBackupDirectly) {
                backupFolderStatusText = "لا توجد ملفات نسخ احتياطية في المجلد"
                isImportingAllBackups = false
            } else {
                backupFolderStatusText = "يلزم ربط مجلد «${BackupStorageHelper.BACKUP_FOLDER_NAME}» مرة واحدة"
                triggerExportOnBackupDialogConfirm = false
                triggerImportAllOnBackupDialogConfirm = true
                showBackupFolderSetupDialog = true
                isImportingAllBackups = false
            }
        }
    }

    if (pendingExportBackup != null) {
        val shouldExportBackup by pendingExportBackup.collectAsStateWithLifecycle()
        LaunchedEffect(shouldExportBackup) {
            if (shouldExportBackup) {
                onClearPendingExportBackup()
                triggerExportBackup()
            }
        }
    }

    fun handleBackupUris(uris: List<Uri>, preferSinglePreview: Boolean) {
        if (uris.isEmpty()) return
        coroutineScope.launch {
            if (preferSinglePreview && uris.size == 1) {
                val jsonText = withContext(Dispatchers.IO) {
                    SystemSettingsHelper.readUriUtf8Text(context, uris.first())
                }
                if (jsonText != null) {
                    viewModel.prepareBackupImport(jsonText)
                }
            } else {
                val loaded = withContext(Dispatchers.IO) {
                    SystemSettingsHelper.loadBackupFilesFromUris(context, uris)
                }
                if (loaded.isNotEmpty()) {
                    viewModel.prepareMultipleBackupImports(loaded)
                }
            }
        }
    }

    val importBackupContract = remember(context) {
        BackupStorageHelper.OpenBackupFilesContract {
            BackupStorageHelper.buildImportInitialUri(context)
        }
    }
    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = importBackupContract,
    ) { uris -> handleBackupUris(uris, preferSinglePreview = true) }

    val formattedPath = remember(backupTreeUri) {
        BackupStorageHelper.formatTreeDisplayPath(context, backupTreeUri)
    }

    return AppShellBackupState(
        backupTreeUri = backupTreeUri,
        canWriteBackupDirectly = canWriteBackupDirectly,
        checkedDirectBackupAccess = checkedDirectBackupAccess,
        freshInstallImportCheckCompleted = freshInstallImportCheckCompleted,
        initialAutoRestoreCompleted = initialAutoRestoreCompleted,
        pendingFolderPickerForImport = pendingFolderPickerForImport,
        pendingImportAllAfterFolderPick = pendingImportAllAfterFolderPick,
        isImportingAllBackups = isImportingAllBackups,
        showBackupFolderSetupDialog = showBackupFolderSetupDialog,
        triggerImportAllOnBackupDialogConfirm = triggerImportAllOnBackupDialogConfirm,
        backupFolderStatusText = backupFolderStatusText,
        triggerExportBackup = ::triggerExportBackup,
        triggerImportAllBackupsFromFolder = ::triggerImportAllBackupsFromFolder,
        launchImportBackup = { importBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
        openBackupFolderSetup = { forImport ->
            triggerExportOnBackupDialogConfirm = false
            triggerImportAllOnBackupDialogConfirm = forImport
            showBackupFolderSetupDialog = true
        },
        dismissBackupFolderSetup = { showBackupFolderSetupDialog = false },
        confirmBackupFolderSetup = {
            val isImportFlow = triggerImportAllOnBackupDialogConfirm
            showBackupFolderSetupDialog = false
            pendingExportAfterFolderPick = triggerExportOnBackupDialogConfirm
            pendingImportAllAfterFolderPick = isImportFlow
            pendingFolderPickerForImport = isImportFlow
            triggerExportOnBackupDialogConfirm = false
            triggerImportAllOnBackupDialogConfirm = false
            pickBackupFolderLauncher.launch(BackupStorageHelper.buildInitialBackupFolderUri())
        },
        formatBackupFolderPath = { formattedPath },
    )
}
