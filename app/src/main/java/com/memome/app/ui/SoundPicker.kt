@file:OptIn(ExperimentalMaterial3Api::class)

package com.memome.app.ui

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.memome.app.R
import com.memome.app.alarm.Notifications
import java.io.File

/** Plays a sound for a short preview, at alarm volume. Only one at a time. */
object SoundPreview {
    private var player: MediaPlayer? = null
    var playing: Uri? = null
        private set

    fun play(ctx: Context, uri: Uri?, onEnd: () -> Unit = {}) {
        stop()
        if (uri == null) return
        val mp = MediaPlayer()
        try {
            mp.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build(),
            )
            mp.setDataSource(ctx, uri)
            mp.isLooping = false
            mp.setOnCompletionListener {
                stop()
                onEnd()
            }
            mp.prepare()
            mp.start()
            player = mp
            playing = uri
        } catch (e: Exception) {
            mp.release()
        }
    }

    fun stop() {
        try {
            player?.stop()
        } catch (e: Exception) {
            // Ignore.
        }
        player?.release()
        player = null
        playing = null
    }
}

private data class SoundOption(val title: String, val uri: Uri)

private fun loadSounds(ctx: Context, type: Int): List<SoundOption> {
    val result = ArrayList<SoundOption>()
    try {
        val manager = RingtoneManager(ctx)
        manager.setType(type)
        val cursor = manager.cursor
        while (cursor.moveToNext()) {
            val title = cursor.getString(RingtoneManager.TITLE_COLUMN_INDEX) ?: continue
            val uri = manager.getRingtoneUri(cursor.position) ?: continue
            result.add(SoundOption(title, uri))
        }
    } catch (e: Exception) {
        // Some phones restrict this list; the file option still works.
    }
    return result
}

/** Copies a chosen audio file into the app, so it keeps working even if the original is moved. */
private fun copyToApp(ctx: Context, source: Uri): Pair<Uri, String>? {
    return try {
        var name = "sound"
        ctx.contentResolver.query(source, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) name = c.getString(0) ?: name
        }
        val dir = File(ctx.filesDir, "sounds")
        dir.mkdirs()
        val ext = name.substringAfterLast('.', "mp3")
        val target = File(dir, "custom_" + System.currentTimeMillis() + "." + ext)
        ctx.contentResolver.openInputStream(source)?.use { input ->
            target.outputStream().use { output -> input.copyTo(output) }
        } ?: return null
        Uri.fromFile(target) to name.substringBeforeLast('.')
    } catch (e: Exception) {
        null
    }
}

/**
 * memoMe's own sound picker: the phone's alarm sounds, ringtones and notification sounds,
 * plus any audio file from the phone. Tapping a sound plays it.
 */
@Composable
fun SoundPickerSheet(
    current: Uri?,
    onDismiss: () -> Unit,
    onPick: (Uri?, String) -> Unit,
    allowDefault: Boolean = false,
) {
    val ctx = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val alarms = remember { loadSounds(ctx, RingtoneManager.TYPE_ALARM) }
    val ringtones = remember { loadSounds(ctx, RingtoneManager.TYPE_RINGTONE) }
    val notifications = remember { loadSounds(ctx, RingtoneManager.TYPE_NOTIFICATION) }

    var selected by remember { mutableStateOf(current) }
    var selectedName by remember { mutableStateOf("") }
    var playingUri by remember { mutableStateOf<Uri?>(null) }

    DisposableEffect(Unit) {
        onDispose { SoundPreview.stop() }
    }

    fun choose(uri: Uri, name: String) {
        selected = uri
        selectedName = name
        SoundPreview.play(ctx, uri) { playingUri = null }
        playingUri = uri
    }

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val copied = copyToApp(ctx, uri)
            if (copied != null) choose(copied.first, copied.second)
        }
    }

    ModalBottomSheet(
        onDismissRequest = {
            SoundPreview.stop()
            onDismiss()
        },
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.background,
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp)) {
            Text(
                stringResource(R.string.settings_sound),
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
            Spacer(Modifier.height(12.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer)
                    .clickable { filePicker.launch(arrayOf("audio/*")) }
                    .padding(14.dp),
            ) {
                Icon(Icons.Filled.Add, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(stringResource(R.string.sound_from_file), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                    Text(stringResource(R.string.sound_from_file_desc), fontSize = 13.sp, color = MaterialTheme.colorScheme.onPrimaryContainer)
                }
            }
            if (selectedName.isNotBlank() && alarms.none { it.uri == selected } &&
                ringtones.none { it.uri == selected } && notifications.none { it.uri == selected }
            ) {
                Spacer(Modifier.height(8.dp))
                SoundRow(title = selectedName, isSelected = true, isPlaying = playingUri == selected) {
                    selected?.let { choose(it, selectedName) }
                }
            }
            if (allowDefault) {
                Spacer(Modifier.height(8.dp))
                SoundRow(
                    title = stringResource(R.string.sound_general),
                    isSelected = selected == null,
                    isPlaying = false,
                ) {
                    SoundPreview.play(ctx, Notifications.soundUri(ctx)) { playingUri = null }
                    playingUri = null
                    selected = null
                    selectedName = ""
                }
            }
            Spacer(Modifier.height(8.dp))

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(380.dp),
            ) {
                val sections = listOf(
                    R.string.sounds_alarms to alarms,
                    R.string.sounds_ringtones to ringtones,
                    R.string.sounds_notifications to notifications,
                )
                for ((label, list) in sections) {
                    if (list.isEmpty()) continue
                    item(key = "h$label") {
                        Text(
                            stringResource(label),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 14.dp, bottom = 4.dp),
                        )
                    }
                    items(list) { option ->
                        SoundRow(
                            title = option.title,
                            isSelected = option.uri == selected,
                            isPlaying = option.uri == playingUri,
                        ) { choose(option.uri, option.title) }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            Button(
                onClick = {
                    SoundPreview.stop()
                    val uri = selected
                    if (uri == current) {
                        onDismiss()
                    } else if (uri != null || allowDefault) {
                        onPick(uri, selectedName)
                    } else {
                        onDismiss()
                    }
                },
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
            ) {
                Text(stringResource(R.string.save), fontSize = 17.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun SoundRow(title: String, isSelected: Boolean, isPlaying: Boolean, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(if (isSelected) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.background)
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 12.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(26.dp)
                .clip(CircleShape)
                .background(if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest),
        ) {
            if (isSelected) {
                Icon(Icons.Filled.Check, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(16.dp))
            }
        }
        Text(
            title,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
            modifier = Modifier.weight(1f),
        )
        if (isPlaying) {
            Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary)
        }
    }
}
