package com.memome.app.alarm

import android.content.Context
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.memome.app.LocaleHelper
import com.memome.app.R
import com.memome.app.ui.ReminderDialog
import com.memome.app.ui.durationLabel
import com.memome.app.ui.theme.Brand
import com.memome.app.ui.theme.MemoTheme
import java.time.LocalTime
import java.time.format.DateTimeFormatter

/** Full-screen "alarm clock" view that appears when a reminder rings. */
class AlarmActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(newBase)
        val config = LocaleHelper.overrideConfiguration(newBase)
        if (config != null) applyOverrideConfiguration(config)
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
    val now = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"))

    val transition = rememberInfiniteTransition(label = "bell")
    val angle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = keyframes {
                durationMillis = 1400
                0f at 0
                -18f at 100
                16f at 200
                -12f at 300
                8f at 400
                0f at 500
                0f at 1400
            },
            repeatMode = RepeatMode.Restart,
        ),
        label = "bellAngle",
    )
    val pulse by transition.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(animation = tween(700), repeatMode = RepeatMode.Reverse),
        label = "pulse",
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brand.Red),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(now, fontSize = 64.sp, fontWeight = FontWeight.Black, color = Color.White)
            Spacer(Modifier.height(16.dp))
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size((110 * pulse).dp)
                    .clip(CircleShape)
                    .background(Brand.Ink),
            ) {
                Icon(
                    Icons.Filled.Notifications,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier
                        .size(56.dp)
                        .rotate(angle),
                )
            }
            Spacer(Modifier.height(24.dp))
            Text(
                text = entry.title.ifBlank { stringResource(R.string.app_name) },
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                textAlign = TextAlign.Center,
                lineHeight = 34.sp,
            )
            if (entry.body.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                Text(entry.body, fontSize = 17.sp, color = Brand.Blush, textAlign = TextAlign.Center)
            }

            Spacer(Modifier.height(36.dp))
            BigButton(
                text = stringResource(R.string.action_done),
                container = Brand.Ink,
                content = Color.White,
                onClick = onDone,
            )
            Spacer(Modifier.height(12.dp))
            BigButton(
                text = stringResource(R.string.action_snooze_n, entry.snoozeMinutes),
                container = Color.White,
                content = Brand.Ink,
                onClick = { onSnooze(System.currentTimeMillis() + entry.snoozeMinutes * 60_000L) },
            )

            Spacer(Modifier.height(20.dp))
            Text(stringResource(R.string.alarm_snooze_title), color = Brand.Blush, fontSize = 14.sp)
            Spacer(Modifier.height(8.dp))
            for (row in others.chunked(3)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    for (minutes in row) {
                        SmallChoice(text = durationLabel(minutes), modifier = Modifier.weight(1f)) {
                            onSnooze(System.currentTimeMillis() + minutes * 60_000L)
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                SmallChoice(text = stringResource(R.string.snooze_tomorrow), modifier = Modifier.weight(1f)) {
                    onSnooze(System.currentTimeMillis() + 24 * 60 * 60_000L)
                }
                SmallChoice(text = stringResource(R.string.snooze_custom), modifier = Modifier.weight(1f)) {
                    customOpen = true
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

@Composable
private fun BigButton(text: String, container: Color, content: Color, onClick: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxWidth()
            .height(64.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(container)
            .clickable { onClick() },
    ) {
        Text(text, color = content, fontSize = 20.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun SmallChoice(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .height(46.dp)
            .clip(RoundedCornerShape(16.dp))
            .border(1.5.dp, Color.White.copy(alpha = 0.6f), RoundedCornerShape(16.dp))
            .clickable { onClick() },
    ) {
        Text(text, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
    }
}
