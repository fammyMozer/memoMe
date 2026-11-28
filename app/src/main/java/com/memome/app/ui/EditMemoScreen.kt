@file:OptIn(ExperimentalMaterial3Api::class)

package com.memome.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldColors
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.memome.app.R
import com.memome.app.model.ChecklistItem
import com.memome.app.model.Memo
import com.memome.app.model.UserSettings

private val SNOOZE_CHOICES = listOf(5, 10, 15, 30, 60)

@Composable
private fun plainFieldColors(): TextFieldColors = TextFieldDefaults.colors(
    focusedContainerColor = Color.Transparent,
    unfocusedContainerColor = Color.Transparent,
    disabledContainerColor = Color.Transparent,
    focusedIndicatorColor = Color.Transparent,
    unfocusedIndicatorColor = Color.Transparent,
)

@Composable
fun EditMemoScreen(
    initial: Memo,
    settings: UserSettings,
    onClose: (Memo?) -> Unit,
    onDelete: (Memo) -> Unit,
) {
    val ctx = LocalContext.current
    var title by remember { mutableStateOf(initial.title) }
    var text by remember { mutableStateOf(initial.text) }
    val items = remember { mutableStateListOf<ChecklistItem>().apply { addAll(initial.items) } }
    var reminderAt by remember { mutableStateOf(initial.reminderAt) }
    var repeat by remember { mutableStateOf(initial.repeat) }
    var reminderDialog by remember { mutableStateOf(false) }
    var snooze by remember { mutableStateOf(initial.snoozeMinutes) }
    var focusId by remember { mutableStateOf<String?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }
    var snoozeMenuOpen by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (initial.isList && items.isEmpty()) {
            val first = ChecklistItem()
            items.add(first)
            focusId = first.id
        }
    }

    fun indexOfItem(id: String): Int = items.indexOfFirst { it.id == id }

    fun finish() {
        val result = initial.copy(
            title = title.trim(),
            text = text,
            items = items.filter { it.text.isNotBlank() },
            reminderAt = reminderAt,
            repeat = if (reminderAt == null) null else repeat,
            snoozeMinutes = snooze,
        )
        val unchanged = result.title == initial.title &&
            result.text == initial.text &&
            result.items == initial.items &&
            result.reminderAt == initial.reminderAt &&
            result.repeat == initial.repeat &&
            result.snoozeMinutes == initial.snoozeMinutes
        if (unchanged || (result.id.isBlank() && result.isBlank())) {
            onClose(null)
        } else {
            onClose(result)
        }
    }

    BackHandler { finish() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {},
                navigationIcon = {
                    IconButton(onClick = { finish() }) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.back),
                        )
                    }
                },
                actions = {
                    if (initial.id.isNotBlank()) {
                        IconButton(onClick = { confirmDelete = true }) {
                            Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.delete))
                        }
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 8.dp),
        ) {
            TextField(
                value = title,
                onValueChange = { title = it },
                placeholder = { Text(stringResource(R.string.title_hint)) },
                textStyle = MaterialTheme.typography.titleLarge,
                colors = plainFieldColors(),
                modifier = Modifier.fillMaxWidth(),
            )

            if (!initial.isList) {
                TextField(
                    value = text,
                    onValueChange = { text = it },
                    placeholder = { Text(stringResource(R.string.note_hint)) },
                    colors = plainFieldColors(),
                    minLines = 5,
                    modifier = Modifier.fillMaxWidth(),
                )
            } else {
                for (item in items.toList()) {
                    key(item.id) {
                        val focusRequester = remember { FocusRequester() }
                        LaunchedEffect(focusId) {
                            if (focusId == item.id) {
                                try {
                                    focusRequester.requestFocus()
                                } catch (e: Exception) {
                                    // Field not ready yet.
                                }
                                focusId = null
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = item.done,
                                onCheckedChange = { checked ->
                                    val i = indexOfItem(item.id)
                                    if (i >= 0) items[i] = items[i].copy(done = checked)
                                },
                            )
                            TextField(
                                value = item.text,
                                onValueChange = { value ->
                                    val i = indexOfItem(item.id)
                                    if (i >= 0) items[i] = items[i].copy(text = value)
                                },
                                placeholder = { Text(stringResource(R.string.item_hint)) },
                                textStyle = LocalTextStyle.current.copy(
                                    textDecoration = if (item.done) TextDecoration.LineThrough else TextDecoration.None,
                                ),
                                colors = plainFieldColors(),
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                                keyboardActions = KeyboardActions(
                                    onNext = {
                                        val i = indexOfItem(item.id)
                                        val next = ChecklistItem()
                                        items.add(if (i >= 0) i + 1 else items.size, next)
                                        focusId = next.id
                                    },
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .focusRequester(focusRequester),
                            )
                            IconButton(onClick = { items.removeAll { it.id == item.id } }) {
                                Icon(Icons.Filled.Close, contentDescription = null)
                            }
                        }
                    }
                }
                TextButton(
                    onClick = {
                        val next = ChecklistItem()
                        items.add(next)
                        focusId = next.id
                    },
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.add_item))
                }
            }

            Spacer(Modifier.height(12.dp))
            HorizontalDivider()
            Spacer(Modifier.height(8.dp))

            // Reminder
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 8.dp),
            ) {
                Icon(Icons.Filled.Notifications, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                val current = reminderAt
                if (current == null) {
                    TextButton(onClick = { reminderDialog = true }) {
                        Text(stringResource(R.string.add_reminder))
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clickable { reminderDialog = true }
                            .padding(vertical = 8.dp),
                    ) {
                        Text(formatDateTime(current), color = MaterialTheme.colorScheme.primary)
                        val rule = repeat
                        if (rule != null) {
                            Text(repeatSummary(rule), style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    IconButton(onClick = { reminderAt = null; repeat = null }) {
                        Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.remove_reminder))
                    }
                }
            }
            val current = reminderAt
            if (current != null && repeat == null && current < System.currentTimeMillis()) {
                Text(
                    text = stringResource(R.string.reminder_past),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }

            // Default snooze
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 16.dp),
            ) {
                Text(stringResource(R.string.snooze_default))
                Box {
                    TextButton(onClick = { snoozeMenuOpen = true }) {
                        Text(durationLabel(snooze))
                    }
                    DropdownMenu(expanded = snoozeMenuOpen, onDismissRequest = { snoozeMenuOpen = false }) {
                        for (minutes in SNOOZE_CHOICES) {
                            DropdownMenuItem(
                                text = { Text(durationLabel(minutes)) },
                                onClick = {
                                    snooze = minutes
                                    snoozeMenuOpen = false
                                },
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(32.dp))
        }
    }

    if (reminderDialog) {
        ReminderDialog(
            initialTime = reminderAt ?: defaultReminderTime(settings.defaultHour, settings.defaultMinute),
            initialRepeat = repeat,
            allowRepeat = true,
            onDismiss = { reminderDialog = false },
            onConfirm = { time, rule ->
                reminderAt = time
                repeat = rule
                reminderDialog = false
            },
            onRemove = if (reminderAt != null) {
                {
                    reminderAt = null
                    repeat = null
                    reminderDialog = false
                }
            } else {
                null
            },
        )
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.delete_confirm)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmDelete = false
                        onDelete(initial)
                    },
                ) { Text(stringResource(R.string.delete)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }
}
