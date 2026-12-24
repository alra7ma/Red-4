package com.example.ui.screens.settings

import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.Ringtone
import android.media.RingtoneManager
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.icons.AppIcons
import java.io.FileInputStream
import kotlinx.coroutines.delay

internal class TonePreviewController {
    private var activeKey: String? = null
    private var ringtone: Ringtone? = null
    private var mediaPlayer: MediaPlayer? = null

    var playingCounterKey by mutableStateOf<String?>(null)
        private set

    fun stop() {
        runCatching { ringtone?.stop() }
        ringtone = null
        mediaPlayer?.let { mp ->
            runCatching { if (mp.isPlaying) mp.stop() }
            runCatching { mp.reset() }
            runCatching { mp.release() }
        }
        mediaPlayer = null
        activeKey = null
        playingCounterKey = null
    }

    fun togglePreview(context: Context, counterKey: String, rawUri: String) {
        if (playingCounterKey == counterKey) {
            stop()
            return
        }
        stop()
        val uri = runCatching {
            if (rawUri.isNotBlank()) {
                Uri.parse(rawUri)
            } else {
                RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            }
        }.getOrNull()
        val filePath = uri?.path
        val started = if (uri != null && uri.scheme.equals("file", ignoreCase = true) && !filePath.isNullOrBlank()) {
            runCatching {
                val mp = MediaPlayer().apply {
                    setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ALARM)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build(),
                    )
                    FileInputStream(filePath).use { fis ->
                        setDataSource(fis.fd)
                    }
                    setOnCompletionListener { stop() }
                    setOnErrorListener { _, _, _ ->
                        stop()
                        true
                    }
                    prepare()
                    start()
                }
                mediaPlayer = mp
                true
            }.getOrElse {
                stop()
                false
            }
        } else {
            runCatching {
                val candidate = uri?.let { RingtoneManager.getRingtone(context, it) }
                ringtone = candidate
                if (candidate != null) {
                    candidate.play()
                    true
                } else {
                    false
                }
            }.getOrElse { false }
        }
        if (started) {
            activeKey = counterKey
            playingCounterKey = counterKey
        }
    }

    fun checkStillPlaying(): Boolean {
        if (activeKey == null) return false
        val stillPlaying = (ringtone != null && runCatching { ringtone?.isPlaying == true }.getOrDefault(false)) ||
            (mediaPlayer != null && runCatching { mediaPlayer?.isPlaying == true }.getOrDefault(false))
        if (!stillPlaying) {
            stop()
        }
        return stillPlaying
    }
}

@Composable
internal fun rememberTonePreviewController(): TonePreviewController {
    val controller = remember { TonePreviewController() }
    LaunchedEffect(controller.playingCounterKey) {
        while (controller.playingCounterKey != null) {
            delay(300L)
            if (!controller.checkStillPlaying()) break
        }
    }
    DisposableEffect(Unit) {
        onDispose { controller.stop() }
    }
    return controller
}

@Composable
internal fun CounterAlertToneRow(
    counterKey: String,
    toneUri: String,
    toneTitle: String,
    accent: Color,
    previewController: TonePreviewController,
    onSelectTone: (uri: String, title: String) -> Unit,
) {
    val context = LocalContext.current
    val isPreviewPlaying = previewController.playingCounterKey == counterKey

    val audioFilePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri != null) {
            if (toneUri.isNotBlank() && toneUri != uri.toString()) {
                runCatching {
                    val prevUri = Uri.parse(toneUri)
                    if (prevUri.scheme == "content") {
                        context.contentResolver.releasePersistableUriPermission(
                            prevUri,
                            Intent.FLAG_GRANT_READ_URI_PERMISSION,
                        )
                    }
                }
            }
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }
            val displayName = resolveToneDisplayName(context, uri) ?: "ملف صوتي مخصص"
            previewController.stop()
            onSelectTone(uri.toString(), displayName)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        HorizontalDivider(color = accent.copy(alpha = 0.16f))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f),
            ) {
                Icon(
                    imageVector = AppIcons.Filled.MusicNote,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = stringResource(R.string.settings_tone_title),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (toneUri.isNotBlank()) {
                TextButton(
                    onClick = {
                        previewController.stop()
                        onSelectTone("", "النغمة الافتراضية")
                    },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("counter_reset_tone_$counterKey"),
                ) {
                    Text(
                        text = "افتراضي",
                        color = accent,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.small,
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
            border = BorderStroke(1.dp, accent.copy(alpha = 0.24f)),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = toneTitle.ifBlank { "النغمة الافتراضية" },
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("counter_tone_title_$counterKey"),
                )
                IconButton(
                    onClick = { previewController.togglePreview(context, counterKey, toneUri) },
                    modifier = Modifier.testTag("counter_preview_tone_$counterKey"),
                ) {
                    Icon(
                        imageVector = if (isPreviewPlaying) AppIcons.Filled.Stop else Icons.Filled.PlayArrow,
                        contentDescription = if (isPreviewPlaying) "إيقاف المعاينة" else "معاينة النغمة",
                        tint = accent,
                    )
                }
            }
        }

        OutlinedButton(
            onClick = {
                previewController.stop()
                runCatching { audioFilePickerLauncher.launch(arrayOf("audio/*")) }
            },
            shape = MaterialTheme.shapes.medium,
            border = BorderStroke(1.dp, accent.copy(alpha = 0.42f)),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("counter_pick_tone_$counterKey"),
        ) {
            Icon(
                imageVector = AppIcons.Filled.AudioFile,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "اختيار ملف صوتي",
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private fun resolveToneDisplayName(context: Context, uri: Uri): String? {
    return runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) cursor.getString(idx) else null
                } else {
                    null
                }
            }
    }.getOrNull() ?: uri.lastPathSegment
}
