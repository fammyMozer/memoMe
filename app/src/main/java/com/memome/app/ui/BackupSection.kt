package com.memome.app.ui

import android.app.Activity
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.google.android.gms.auth.api.identity.Identity
import com.memome.app.R
import com.memome.app.backup.BackupFile
import com.memome.app.backup.DriveBackup
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** Settings section: backup to the user's own Google Drive, and restore. */
@Composable
fun BackupSection() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var frequency by remember { mutableStateOf(DriveBackup.frequency(ctx)) }
    var last by remember { mutableStateOf(DriveBackup.lastBackup(ctx)) }
    var busy by remember { mutableStateOf(false) }
    var backups by remember { mutableStateOf<List<BackupFile>?>(null) }
    var token by remember { mutableStateOf<String?>(null) }
    var toRestore by remember { mutableStateOf<BackupFile?>(null) }
    var pending by remember { mutableStateOf<((String) -> Unit)?>(null) }

    val msgDone = stringResource(R.string.backup_done)
    val msgFailed = stringResource(R.string.backup_failed)
    val msgNoBackups = stringResource(R.string.backup_none_found)
    val msgRestored = stringResource(R.string.restore_done)

    fun toast(text: String) = Toast.makeText(ctx, text, Toast.LENGTH_LONG).show()

    val consent = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        val action = pending
        pending = null
        if (result.resultCode == Activity.RESULT_OK && action != null) {
            try {
                val auth = Identity.getAuthorizationClient(ctx).getAuthorizationResultFromIntent(result.data)
                val t = auth.accessToken
                if (t != null) action(t) else toast(msgFailed)
            } catch (e: Exception) {
                toast(msgFailed)
            }
        }
    }

    /** Gets Drive access (asking the user the first time), then runs [action] with the token. */
    fun withDrive(action: (String) -> Unit) {
        scope.launch {
            try {
                val auth = DriveBackup.authorize(ctx)
                val intent = auth.pendingIntent
                if (auth.hasResolution() && intent != null) {
                    pending = action
                    consent.launch(IntentSenderRequest.Builder(intent.intentSender).build())
                } else {
                    val t = auth.accessToken
                    if (t != null) action(t) else toast(msgFailed)
                }
            } catch (e: Exception) {
                toast(msgFailed)
            }
        }
    }

    Column {
        Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)) {
            Text(stringResource(R.string.backup_frequency), style = MaterialTheme.typography.bodyLarge)
            Spacer(Modifier.height(8.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState()),
            ) {
                val options = listOf(
                    DriveBackup.FREQ_DAILY to R.string.backup_daily,
                    DriveBackup.FREQ_WEEKLY to R.string.backup_weekly,
                    DriveBackup.FREQ_OFF to R.string.backup_off,
                )
                for ((value, label) in options) {
                    Pill(
                        text = stringResource(label),
                        selected = frequency == value,
                        onClick = {
                            frequency = value
                            DriveBackup.setFrequency(ctx, value)
                        },
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                if (last == 0L) stringResource(R.string.backup_never) else stringResource(R.string.backup_last, friendlyTime(last)),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                stringResource(R.string.backup_wifi_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        if (busy) {
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
            )
        }

        ActionRow(stringResource(R.string.backup_now)) {
            if (busy) return@ActionRow
            withDrive { t ->
                busy = true
                scope.launch {
                    val ok = DriveBackup.backupNow(ctx, t)
                    busy = false
                    last = DriveBackup.lastBackup(ctx)
                    toast(if (ok) msgDone else msgFailed)
                }
            }
        }

        ActionRow(stringResource(R.string.restore_from_backup)) {
            if (busy) return@ActionRow
            withDrive { t ->
                busy = true
                scope.launch {
                    val list = DriveBackup.list(t)
                    busy = false
                    if (list.isEmpty()) {
                        toast(msgNoBackups)
                    } else {
                        token = t
                        backups = list
                    }
                }
            }
        }
    }

    val list = backups
    if (list != null) {
        AlertDialog(
            onDismissRequest = { backups = null },
            title = { Text(stringResource(R.string.restore_pick)) },
            text = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    for (file in list.take(10)) {
                        Text(
                            backupLabel(file),
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    toRestore = file
                                    backups = null
                                }
                                .padding(vertical = 12.dp),
                        )
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { backups = null }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }

    val chosen = toRestore
    val t = token
    if (chosen != null && t != null) {
        AlertDialog(
            onDismissRequest = { toRestore = null },
            title = { Text(stringResource(R.string.restore_confirm, backupLabel(chosen))) },
            text = { Text(stringResource(R.string.restore_explain)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        toRestore = null
                        busy = true
                        scope.launch {
                            val count = DriveBackup.restore(t, chosen.id)
                            busy = false
                            toast(if (count < 0) msgFailed else String.format(msgRestored, count))
                        }
                    },
                ) { Text(stringResource(R.string.restore)) }
            },
            dismissButton = {
                TextButton(onClick = { toRestore = null }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }
}

private fun backupLabel(file: BackupFile): String =
    try {
        Instant.parse(file.createdTime)
            .atZone(ZoneId.systemDefault())
            .format(DateTimeFormatter.ofPattern("d.M.yyyy  HH:mm"))
    } catch (e: Exception) {
        file.name
    }

@Composable
private fun ActionRow(title: String, onClick: () -> Unit) {
    Text(
        title,
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.Bold,
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(horizontal = 20.dp, vertical = 14.dp),
    )
}
