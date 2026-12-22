@file:OptIn(ExperimentalMaterial3Api::class)

package com.memome.app.ui

import android.app.Activity
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.memome.app.LocaleHelper
import com.memome.app.R
import com.memome.app.alarm.AlarmScheduler
import com.memome.app.alarm.Notifications
import com.memome.app.model.UserSettings

private val SNOOZE_OPTIONS = listOf(5, 10, 15, 30, 60)

@Composable
fun SettingsScreen(
    email: String,
    settings: UserSettings,
    versionName: String,
    update: UpdateState,
    onUpdate: () -> Unit,
    trashCount: Int,
    onOpenTrash: () -> Unit,
    canManageUsers: Boolean,
    onOpenUsers: () -> Unit,
    onCheckUpdate: (((Boolean?) -> Unit)) -> Unit,
    onSave: (UserSettings) -> Unit,
    onBack: () -> Unit,
) {
    val ctx = LocalContext.current
    var timeDialog by remember { mutableStateOf(false) }
    var language by remember { mutableStateOf(LocaleHelper.get(ctx)) }
    var soundName by remember { mutableStateOf(Notifications.soundName(ctx)) }
    var soundSheet by remember { mutableStateOf(false) }
    var previewing by remember { mutableStateOf(false) }
    var vibrate by remember { mutableStateOf(Notifications.vibrate(ctx)) }
    var crescendo by remember { mutableStateOf(Notifications.crescendo(ctx)) }
    var respectSilent by remember { mutableStateOf(Notifications.respectSilent(ctx)) }
    var swipeAction by remember { mutableStateOf(Notifications.swipeAction(ctx)) }

    DisposableEffect(Unit) {
        onDispose { SoundPreview.stop() }
    }

    BackHandler { onBack() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState()),
        ) {
            SectionTitle(stringResource(R.string.settings_language))
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .padding(horizontal = 20.dp, vertical = 8.dp)
                    .horizontalScroll(rememberScrollState()),
            ) {
                val options = listOf(
                    LocaleHelper.SYSTEM to stringResource(R.string.language_system),
                    LocaleHelper.HEBREW to "עברית",
                    LocaleHelper.ENGLISH to "English",
                )
                for ((value, label) in options) {
                    FilterChip(
                        selected = language == value,
                        onClick = {
                            if (language != value) {
                                LocaleHelper.set(ctx, value)
                                language = value
                                Notifications.createChannels(ctx)
                                (ctx as? Activity)?.recreate()
                            }
                        },
                        label = { Text(label) },
                    )
                }
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
            SectionTitle(stringResource(R.string.settings_reminders))

            SettingRow(
                title = stringResource(R.string.settings_default_time),
                value = twoDigits(settings.defaultHour) + ":" + twoDigits(settings.defaultMinute),
                onClick = { timeDialog = true },
            )

            Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
                Text(stringResource(R.string.settings_default_snooze), style = MaterialTheme.typography.bodyLarge)
                Spacer(Modifier.height(8.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                ) {
                    for (minutes in SNOOZE_OPTIONS) {
                        FilterChip(
                            selected = settings.defaultSnooze == minutes,
                            onClick = { onSave(settings.copy(defaultSnooze = minutes)) },
                            label = { Text(durationLabel(minutes)) },
                        )
                    }
                }
            }

            SettingRow(
                title = stringResource(R.string.settings_sound),
                value = soundName.ifBlank { stringResource(R.string.settings_sound_default) },
                onClick = {
                    SoundPreview.stop()
                    previewing = false
                    soundSheet = true
                },
            )

            SettingRow(
                title = stringResource(if (previewing) R.string.preview_stop else R.string.preview_play),
                value = stringResource(R.string.preview_desc),
                onClick = {
                    if (previewing) {
                        SoundPreview.stop()
                        previewing = false
                    } else {
                        SoundPreview.play(ctx, Notifications.soundUri(ctx)) { previewing = false }
                        previewing = true
                    }
                },
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.settings_vibration), style = MaterialTheme.typography.bodyLarge)
                    Text(
                        stringResource(R.string.settings_vibration_desc),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = vibrate,
                    onCheckedChange = {
                        vibrate = it
                        Notifications.setVibrate(ctx, it)
                    },
                )
            }

            SwitchRow(
                title = stringResource(R.string.settings_crescendo),
                description = stringResource(R.string.settings_crescendo_desc),
                checked = crescendo,
                onChange = {
                    crescendo = it
                    Notifications.setCrescendo(ctx, it)
                },
            )

            Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)) {
                Text(stringResource(R.string.settings_swipe), style = MaterialTheme.typography.bodyLarge)
                Text(
                    stringResource(R.string.settings_swipe_desc),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Pill(
                        text = stringResource(R.string.swipe_snooze),
                        selected = swipeAction == Notifications.SWIPE_SNOOZE,
                        onClick = {
                            swipeAction = Notifications.SWIPE_SNOOZE
                            Notifications.setSwipeAction(ctx, Notifications.SWIPE_SNOOZE)
                        },
                    )
                    Pill(
                        text = stringResource(R.string.swipe_done),
                        selected = swipeAction == Notifications.SWIPE_DONE,
                        onClick = {
                            swipeAction = Notifications.SWIPE_DONE
                            Notifications.setSwipeAction(ctx, Notifications.SWIPE_DONE)
                        },
                    )
                }
            }

            SwitchRow(
                title = stringResource(R.string.settings_respect_silent),
                description = stringResource(R.string.settings_respect_silent_desc),
                checked = respectSilent,
                onChange = {
                    respectSilent = it
                    Notifications.setRespectSilent(ctx, it)
                },
            )

            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
            SectionTitle(stringResource(R.string.backup_title))
            BackupSection()
            SettingRow(
                title = stringResource(R.string.trash),
                value = stringResource(R.string.trash_count, trashCount),
                onClick = onOpenTrash,
            )

            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
            SectionTitle(stringResource(R.string.settings_about))
            val msgLatest = stringResource(R.string.update_none)
            val msgFailed = stringResource(R.string.update_check_failed)
            SettingRow(
                title = stringResource(R.string.settings_version, versionName),
                value = stringResource(R.string.settings_check_update),
                onClick = {
                    onCheckUpdate { result ->
                        when (result) {
                            false -> Toast.makeText(ctx, msgLatest, Toast.LENGTH_LONG).show()
                            null -> Toast.makeText(ctx, msgFailed, Toast.LENGTH_LONG).show()
                            true -> {}
                        }
                    }
                },
            )
            if (update.available) {
                Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)) {
                    Button(
                        onClick = onUpdate,
                        enabled = !update.downloading,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(stringResource(R.string.update_to, update.latestName))
                    }
                    if (update.downloading) {
                        Spacer(Modifier.height(8.dp))
                        LinearProgressIndicator(progress = { update.progress }, modifier = Modifier.fillMaxWidth())
                    }
                    if (update.failed) {
                        Text(
                            stringResource(R.string.update_failed),
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
            SectionTitle(stringResource(R.string.settings_account))
            if (canManageUsers) {
                SettingRow(
                    title = stringResource(R.string.users_title),
                    value = stringResource(R.string.users_row_desc),
                    onClick = onOpenUsers,
                )
            }
            SettingRow(title = email, value = null, onClick = null)
        }
    }

    if (soundSheet) {
        SoundPickerSheet(
            current = Notifications.soundUri(ctx),
            onDismiss = { soundSheet = false },
            onPick = { uri, name ->
                if (uri != null) Notifications.setSound(ctx, uri, name)
                soundName = Notifications.soundName(ctx)
                soundSheet = false
            },
        )
    }

    if (timeDialog) {
        var h by remember { mutableStateOf(settings.defaultHour) }
        var m by remember { mutableStateOf(settings.defaultMinute - settings.defaultMinute % 5) }
        AlertDialog(
            onDismissRequest = { timeDialog = false },
            title = { Text(stringResource(R.string.settings_default_time)) },
            text = {
                TimeWheels(hour = h, minute = m, onHour = { h = it }, onMinute = { m = it })
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onSave(settings.copy(defaultHour = h, defaultMinute = m))
                        timeDialog = false
                    },
                ) { Text(stringResource(R.string.save)) }
            },
            dismissButton = {
                TextButton(onClick = { timeDialog = false }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }
}

@Composable
private fun SwitchRow(title: String, description: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 10.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(
                description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 4.dp),
    )
}

@Composable
private fun SettingRow(title: String, value: String?, onClick: (() -> Unit)?) {
    val base = Modifier.fillMaxWidth()
    val modifier = if (onClick != null) base.clickable { onClick() } else base
    Column(modifier = modifier.padding(horizontal = 20.dp, vertical = 14.dp)) {
        Text(title, style = MaterialTheme.typography.bodyLarge)
        if (value != null) {
            Text(value, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
