package com.memome.app.alarm

import android.os.Build
import android.content.Context
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.memome.app.LocaleHelper
import com.memome.app.R
import com.memome.app.ui.durationLabel
import com.memome.app.ui.ReminderDialog
import com.memome.app.ui.theme.MemoTheme

/** Full-screen "alarm clock" view that appears when a reminder rings. */
class AlarmActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LocaleHelper.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON,
            )
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        enableEdgeToEdge()

        val memoId = intent.getStringExtra(AlarmScheduler.EXTRA_MEMO_ID)
        val entry = if (memoId != null) AlarmStore.get(this, AlarmScheduler.activeKey(memoId)) else null
        if (memoId == null || entry == null) {
            finish()
            return
        }

        setContent {
            MemoTheme {
                AlarmScreen(
                    entry = entry,
                    onDone = {
                        AlarmScheduler.done(this, memoId)
                        finish()
                    },
                    onSnooze = { at ->
                        AlarmScheduler.snooze(this, memoId, at)
                        finish()
                    },
                )
            }
        }
    }
}

@Composable
private fun AlarmScreen(entry: AlarmEntry, onDone: () -> Unit, onSnooze: (Long) -> Unit) {
    var customOpen by remember { mutableStateOf(false) }
    val others = listOf(5, 10, 30, 60, 180).filter { it != entry.snoozeMinutes }

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(
                Icons.Filled.Notifications,
                contentDescription = null,
                modifier = Modifier.size(72.dp),
                tint = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.height(16.dp))
            Text(
                text = entry.title.ifBlank { stringResource(R.string.app_name) },
                style = MaterialTheme.typography.headlineMedium,
                textAlign = TextAlign.Center,
            )
            if (entry.body.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = entry.body,
                    style = MaterialTheme.typography.bodyLarge,
                    textAlign = TextAlign.Center,
                )
            }

            Spacer(Modifier.height(32.dp))
            Button(
                onClick = onDone,
                modifier = Modifier.fillMaxWidth().height(64.dp),
            ) {
                Text(stringResource(R.string.action_done), style = MaterialTheme.typography.titleLarge)
            }

            Spacer(Modifier.height(28.dp))
            Text(stringResource(R.string.alarm_snooze_title), style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            FilledTonalButton(
                onClick = { onSnooze(System.currentTimeMillis() + entry.snoozeMinutes * 60_000L) },
                modifier = Modifier.fillMaxWidth().height(56.dp),
            ) {
                Text(durationLabel(entry.snoozeMinutes), style = MaterialTheme.typography.titleMedium)
            }

            for (row in others.chunked(3)) {
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    for (minutes in row) {
                        OutlinedButton(
                            onClick = { onSnooze(System.currentTimeMillis() + minutes * 60_000L) },
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(durationLabel(minutes))
                        }
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = { onSnooze(System.currentTimeMillis() + 24 * 60 * 60_000L) },
                    modifier = Modifier.weight(1f),
                ) {
                    Text(stringResource(R.string.snooze_tomorrow))
                }
                OutlinedButton(
                    onClick = { customOpen = true },
                    modifier = Modifier.weight(1f),
                ) {
                    Text(stringResource(R.string.snooze_custom))
                }
            }
        }
    }
    if (customOpen) {
        ReminderDialog(
            initialTime = System.currentTimeMillis() + 60 * 60_000L,
            initialRepeat = null,
            allowRepeat = false,
            onDismiss = { customOpen = false },
            onConfirm = { at, _ ->
                customOpen = false
                onSnooze(at)
            },
        )
    }
}
