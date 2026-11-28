@file:OptIn(ExperimentalMaterial3Api::class)

package com.memome.app.ui

import android.content.Intent
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.BackHandler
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
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.memome.app.R
import com.memome.app.alarm.AlarmScheduler
import com.memome.app.alarm.Notifications
import com.memome.app.model.UserSettings

private val SNOOZE_OPTIONS = listOf(5, 10, 15, 30, 60)

@Composable
fun SettingsScreen(
    email: String,
    settings: UserSettings,
    currentVersion: Long,
    onCheckUpdate: (((Boolean?) -> Unit)) -> Unit,
    onSave: (UserSettings) -> Unit,
    onBack: () -> Unit,
) {
    val ctx = LocalContext.current
    var timeDialog by remember { mutableStateOf(false) }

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
                value = stringResource(R.string.settings_sound_desc),
                onClick = {
                    try {
                        ctx.startActivity(
                            Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
                                .putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName)
                                .putExtra(Settings.EXTRA_CHANNEL_ID, Notifications.CHANNEL_ALARMS),
                        )
                    } catch (e: Exception) {
                        // Settings screen not available.
                    }
                },
            )

            val testTitle = stringResource(R.string.test_title)
            val testBody = stringResource(R.string.test_body)
            val testToast = stringResource(R.string.test_scheduled)
            SettingRow(
                title = stringResource(R.string.settings_test),
                value = stringResource(R.string.settings_test_desc),
                onClick = {
                    AlarmScheduler.scheduleTest(ctx, testTitle, testBody, settings.defaultSnooze)
                    Toast.makeText(ctx, testToast, Toast.LENGTH_SHORT).show()
                },
            )

            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
            SectionTitle(stringResource(R.string.settings_about))
            val msgAvailable = stringResource(R.string.update_found)
            val msgLatest = stringResource(R.string.update_none)
            val msgFailed = stringResource(R.string.update_check_failed)
            SettingRow(
                title = stringResource(R.string.settings_version, currentVersion.toInt()),
                value = stringResource(R.string.settings_check_update),
                onClick = {
                    onCheckUpdate { result ->
                        val msg = when (result) {
                            true -> msgAvailable
                            false -> msgLatest
                            null -> msgFailed
                        }
                        Toast.makeText(ctx, msg, Toast.LENGTH_LONG).show()
                    }
                },
            )

            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
            SectionTitle(stringResource(R.string.settings_account))
            SettingRow(title = email, value = null, onClick = null)
        }
    }

    if (timeDialog) {
        var hourText by remember { mutableStateOf(twoDigits(settings.defaultHour)) }
        var minuteText by remember { mutableStateOf(twoDigits(settings.defaultMinute)) }
        val h = hourText.toIntOrNull()
        val m = minuteText.toIntOrNull()
        val valid = h != null && h in 0..23 && m != null && m in 0..59
        AlertDialog(
            onDismissRequest = { timeDialog = false },
            title = { Text(stringResource(R.string.settings_default_time)) },
            text = {
                TimeInputSection(
                    hourText = hourText,
                    minuteText = minuteText,
                    onHour = { hourText = it },
                    onMinute = { minuteText = it },
                )
            },
            confirmButton = {
                TextButton(
                    enabled = valid,
                    onClick = {
                        if (h != null && m != null) onSave(settings.copy(defaultHour = h, defaultMinute = m))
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
