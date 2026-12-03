@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.memome.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldColors
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.net.Uri
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import com.memome.app.R
import kotlinx.coroutines.delay
import com.memome.app.alarm.Notifications
import com.memome.app.model.ChecklistItem
import com.memome.app.model.Memo
import com.memome.app.model.UserSettings
import com.memome.app.ui.theme.MEMO_COLORS
import com.memome.app.ui.theme.background
import com.memome.app.ui.theme.memoColor
import com.memome.app.ui.theme.text

private val SNOOZE_CHOICES = listOf(5, 10, 15, 30, 60)

/** Keeps the list rows when the screen is rebuilt (for example by the keyboard). */
private val ItemsSaver = listSaver<SnapshotStateList<ChecklistItem>, String>(
    save = { list -> list.flatMap { listOf(it.id, it.text, it.done.toString()) } },
    restore = { flat ->
        mutableStateListOf<ChecklistItem>().apply {
            flat.chunked(3).forEach { if (it.size == 3) add(ChecklistItem(it[0], it[1], it[2] == "true")) }
        }
    },
)

/** A sound picked for one memo in the editor. [uri] null means "use the general sound". */
data class SoundChoice(val uri: Uri?, val name: String)

@Composable
private fun plainFieldColors(ink: Color): TextFieldColors = TextFieldDefaults.colors(
    focusedContainerColor = Color.Transparent,
    unfocusedContainerColor = Color.Transparent,
    disabledContainerColor = Color.Transparent,
    focusedIndicatorColor = Color.Transparent,
    unfocusedIndicatorColor = Color.Transparent,
    focusedTextColor = ink,
    unfocusedTextColor = ink,
    cursorColor = ink,
    focusedPlaceholderColor = ink.copy(alpha = 0.45f),
    unfocusedPlaceholderColor = ink.copy(alpha = 0.45f),
)

@Composable
fun EditMemoScreen(
    initial: Memo,
    settings: UserSettings,
    myEmail: String,
    myUid: String,
    onClose: (Memo?, SoundChoice?) -> Unit,
    onDelete: (Memo) -> Unit,
    onLeave: (Memo) -> Unit,
) {
    val ctx = LocalContext.current
    val initialSound = remember { Notifications.memoSound(ctx, initial.id) }
    var soundChoice by remember { mutableStateOf<SoundChoice?>(null) }
    var soundSheet by remember { mutableStateOf(false) }
    val generalLabel = stringResource(R.string.sound_general)
    val choice = soundChoice
    val soundLabel = when {
        choice != null -> if (choice.uri == null) generalLabel else choice.name.ifBlank { generalLabel }
        initialSound != null -> initialSound.second.ifBlank { generalLabel }
        else -> generalLabel
    }
    val soundUriNow: Uri? = if (choice != null) choice.uri else initialSound?.first
    var title by rememberSaveable { mutableStateOf(initial.title) }
    var text by rememberSaveable { mutableStateOf(initial.text) }
    val items = rememberSaveable(saver = ItemsSaver) { mutableStateListOf<ChecklistItem>().apply { addAll(initial.items) } }
    var colorKey by rememberSaveable { mutableStateOf(initial.color) }
    var reminderAt by remember { mutableStateOf(initial.reminderAt) }
    var repeat by remember { mutableStateOf(initial.repeat) }
    var snooze by rememberSaveable { mutableStateOf(initial.snoozeMinutes) }
    val members = remember {
        mutableStateListOf<String>().apply { addAll(initial.members.ifEmpty { listOf(myEmail) }) }
    }
    val initialRingMe = initial.id.isBlank() || initial.ringsFor(myEmail, myUid)
    var ringMe by rememberSaveable { mutableStateOf(initialRingMe) }

    var focusId by remember { mutableStateOf<String?>(null) }
    var reminderSheet by remember { mutableStateOf(false) }
    var shareDialog by remember { mutableStateOf(false) }
    var paletteOpen by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var confirmLeave by remember { mutableStateOf(false) }
    var snoozeMenuOpen by remember { mutableStateOf(false) }

    val isOwner = initial.isOwner(myUid)
    val color = memoColor(colorKey)
    val bg = color.background()
    val ink = color.text()

    LaunchedEffect(Unit) {
        if (initial.isList && items.isEmpty()) items.add(ChecklistItem())
    }

    // One focus requester per list row; focus moves only after "Next" or "Add item".
    val requesters = remember { HashMap<String, FocusRequester>() }
    LaunchedEffect(focusId) {
        val id = focusId ?: return@LaunchedEffect
        delay(80)
        try {
            requesters[id]?.requestFocus()
        } catch (e: Exception) {
            // Row not ready.
        }
        focusId = null
    }

    fun indexOfItem(id: String): Int = items.indexOfFirst { it.id == id }

    fun finish() {
        val baseRing = (initial.ringFor ?: if (isOwner) listOf(myEmail) else emptyList())
            .filter { !it.equals(myEmail, ignoreCase = true) }
        val ringFor = if (ringMe) baseRing + myEmail else baseRing
        val result = initial.copy(
            title = title.trim(),
            text = text,
            items = items.filter { it.text.isNotBlank() },
            color = colorKey,
            reminderAt = reminderAt,
            repeat = if (reminderAt == null) null else repeat,
            snoozeMinutes = snooze,
            members = members.toList(),
            ringFor = ringFor,
        )
        val unchanged = result.title == initial.title &&
            result.text == initial.text &&
            result.items == initial.items &&
            result.color == initial.color &&
            result.reminderAt == initial.reminderAt &&
            result.repeat == initial.repeat &&
            result.snoozeMinutes == initial.snoozeMinutes &&
            result.members == initial.members.ifEmpty { listOf(myEmail) } &&
            ringMe == initialRingMe
        if (unchanged || (result.id.isBlank() && result.isBlank())) {
            onClose(null, soundChoice)
        } else {
            onClose(result, soundChoice)
        }
    }

    BackHandler { finish() }

    val keyboardOpen = WindowInsets.isImeVisible

    Scaffold(
        containerColor = bg,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = bg,
                    navigationIconContentColor = ink,
                    actionIconContentColor = ink,
                ),
                title = {},
                navigationIcon = {
                    IconButton(onClick = { finish() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                },
                actions = {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .padding(end = 4.dp)
                            .clip(RoundedCornerShape(50))
                            .background(ink)
                            .clickable { finish() }
                            .padding(horizontal = 18.dp, vertical = 8.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Check, contentDescription = null, tint = bg, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.save), color = bg, fontWeight = FontWeight.Bold)
                        }
                    }
                    if (initial.id.isNotBlank()) {
                        if (isOwner) {
                            IconButton(onClick = { confirmDelete = true }) {
                                Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.delete))
                            }
                        } else {
                            TextButton(onClick = { confirmLeave = true }) {
                                Text(stringResource(R.string.leave_memo), color = ink)
                            }
                        }
                    }
                },
            )
        },
        bottomBar = {
            if (!keyboardOpen) Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(bg)
                    .navigationBarsPadding(),
            ) {
                if (paletteOpen) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                    ) {
                        for (c in MEMO_COLORS) {
                            val selected = c.key == colorKey
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(c.background())
                                    .border(
                                        if (selected) 3.dp else 1.dp,
                                        if (selected) ink else ink.copy(alpha = 0.25f),
                                        CircleShape,
                                    )
                                    .clickable { colorKey = c.key },
                            ) {
                                if (selected) {
                                    Icon(Icons.Filled.Check, contentDescription = null, tint = c.text(), modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                ) {
                    BarButton(
                        label = stringResource(R.string.color),
                        ink = ink,
                        onClick = { paletteOpen = !paletteOpen },
                        icon = {
                            Box(
                                Modifier
                                    .size(18.dp)
                                    .clip(CircleShape)
                                    .background(bg)
                                    .border(2.dp, ink, CircleShape),
                            )
                        },
                    )
                    BarButton(
                        label = stringResource(if (reminderAt == null) R.string.add_reminder else R.string.reminder_title),
                        ink = ink,
                        onClick = { reminderSheet = true },
                        icon = { Icon(Icons.Filled.Notifications, contentDescription = null, tint = ink, modifier = Modifier.size(18.dp)) },
                    )
                    BarButton(
                        label = stringResource(R.string.share),
                        ink = ink,
                        onClick = { shareDialog = true },
                        icon = { Icon(Icons.Filled.Share, contentDescription = null, tint = ink, modifier = Modifier.size(18.dp)) },
                    )
                }
            }
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .consumeWindowInsets(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 8.dp),
        ) {
            TextField(
                value = title,
                onValueChange = { title = it },
                placeholder = { Text(stringResource(R.string.title_hint), fontSize = 26.sp, fontWeight = FontWeight.Bold) },
                textStyle = LocalTextStyle.current.copy(fontSize = 26.sp, fontWeight = FontWeight.Bold),
                colors = plainFieldColors(ink),
                modifier = Modifier.fillMaxWidth(),
            )

            if (!initial.isList) {
                TextField(
                    value = text,
                    onValueChange = { text = it },
                    placeholder = { Text(stringResource(R.string.note_hint), fontSize = 18.sp) },
                    textStyle = LocalTextStyle.current.copy(fontSize = 18.sp, lineHeight = 27.sp),
                    colors = plainFieldColors(ink),
                    minLines = 4,
                    modifier = Modifier.fillMaxWidth(),
                )
            } else {
                for (item in items.toList()) {
                    key(item.id) {
                        val focusRequester = remember { FocusRequester() }
                        DisposableEffect(item.id) {
                            requesters[item.id] = focusRequester
                            onDispose { requesters.remove(item.id) }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = item.done,
                                onCheckedChange = { checked ->
                                    val i = indexOfItem(item.id)
                                    if (i >= 0) items[i] = items[i].copy(done = checked)
                                },
                                colors = CheckboxDefaults.colors(
                                    checkedColor = ink,
                                    uncheckedColor = ink.copy(alpha = 0.6f),
                                    checkmarkColor = bg,
                                ),
                            )
                            TextField(
                                value = item.text,
                                onValueChange = { value ->
                                    val i = indexOfItem(item.id)
                                    if (i >= 0) items[i] = items[i].copy(text = value)
                                },
                                placeholder = { Text(stringResource(R.string.item_hint)) },
                                textStyle = LocalTextStyle.current.copy(
                                    fontSize = 17.sp,
                                    textDecoration = if (item.done) TextDecoration.LineThrough else TextDecoration.None,
                                ),
                                colors = plainFieldColors(if (item.done) ink.copy(alpha = 0.55f) else ink),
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
                                Icon(Icons.Filled.Close, contentDescription = null, tint = ink.copy(alpha = 0.6f))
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
                    Icon(Icons.Filled.Add, contentDescription = null, tint = ink)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.add_item), color = ink)
                }
            }

            Spacer(Modifier.height(16.dp))

            // Reminder card
            val current = reminderAt
            if (current != null) {
                InfoCard(ink = ink) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { reminderSheet = true },
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(ink),
                        ) {
                            Icon(Icons.Filled.Notifications, contentDescription = null, tint = bg, modifier = Modifier.size(20.dp))
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(friendlyTime(current), color = ink, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                            val rule = repeat
                            if (rule != null) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Filled.Refresh, contentDescription = null, tint = ink.copy(alpha = 0.7f), modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(repeatSummary(rule), color = ink.copy(alpha = 0.75f), fontSize = 14.sp)
                                }
                            }
                            if (repeat == null && current < System.currentTimeMillis()) {
                                Text(stringResource(R.string.reminder_past), color = MaterialTheme.colorScheme.error, fontSize = 13.sp)
                            }
                        }
                        IconButton(onClick = { reminderAt = null; repeat = null }) {
                            Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.remove_reminder), tint = ink)
                        }
                    }

                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(stringResource(R.string.remind_me), color = ink, fontWeight = FontWeight.Bold)
                            Text(
                                stringResource(if (ringMe) R.string.remind_me_on else R.string.remind_me_off),
                                color = ink.copy(alpha = 0.7f),
                                fontSize = 13.sp,
                            )
                        }
                        Switch(checked = ringMe, onCheckedChange = { ringMe = it })
                    }

                    if (ringMe) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { soundSheet = true }
                                .padding(vertical = 8.dp),
                        ) {
                            Text(stringResource(R.string.sound_label), color = ink)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                soundLabel,
                                color = ink,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(stringResource(R.string.snooze_default), color = ink)
                            Box {
                                TextButton(onClick = { snoozeMenuOpen = true }) {
                                    Text(durationLabel(snooze), color = ink, fontWeight = FontWeight.Bold)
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
                    }
                }
                Spacer(Modifier.height(10.dp))
            }

            // Sharing card
            val others = members.filter { !it.equals(myEmail, ignoreCase = true) }
            if (others.isNotEmpty()) {
                InfoCard(ink = ink) {
                    Text(stringResource(R.string.shared_with), color = ink, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    for (email in others) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 4.dp)) {
                            Avatar(email = email, ink = ink, bg = bg)
                            Spacer(Modifier.width(10.dp))
                            Text(
                                email,
                                color = ink,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            if (isOwner) {
                                IconButton(onClick = { members.removeAll { it.equals(email, ignoreCase = true) } }) {
                                    Icon(Icons.Filled.Close, contentDescription = null, tint = ink.copy(alpha = 0.7f))
                                }
                            }
                        }
                    }
                    Text(stringResource(R.string.shared_hint), color = ink.copy(alpha = 0.7f), fontSize = 13.sp)
                }
            }
            Spacer(Modifier.height(32.dp))
        }
    }

    if (reminderSheet) {
        ReminderDialog(
            initialTime = reminderAt ?: defaultReminderTime(settings.defaultHour, settings.defaultMinute),
            initialRepeat = repeat,
            allowRepeat = true,
            onDismiss = { reminderSheet = false },
            onConfirm = { time, rule ->
                reminderAt = time
                repeat = rule
                reminderSheet = false
            },
            onRemove = if (reminderAt != null) {
                {
                    reminderAt = null
                    repeat = null
                    reminderSheet = false
                }
            } else {
                null
            },
        )
    }

    if (soundSheet) {
        SoundPickerSheet(
            current = soundUriNow,
            allowDefault = true,
            onDismiss = { soundSheet = false },
            onPick = { uri, name ->
                soundChoice = SoundChoice(uri, name)
                soundSheet = false
            },
        )
    }

    if (shareDialog) {
        var email by remember { mutableStateOf("") }
        var error by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { shareDialog = false },
            icon = { Icon(Icons.Filled.Person, contentDescription = null) },
            title = { Text(stringResource(R.string.share_title)) },
            text = {
                Column {
                    Text(stringResource(R.string.share_explain), fontSize = 14.sp)
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = email,
                        onValueChange = {
                            email = it.trim()
                            error = false
                        },
                        singleLine = true,
                        placeholder = { Text("name@gmail.com") },
                        isError = error,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (error) {
                        Text(stringResource(R.string.share_invalid), color = MaterialTheme.colorScheme.error, fontSize = 13.sp)
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val clean = email.lowercase()
                        val valid = clean.contains("@") && clean.substringAfter("@").contains(".")
                        if (!valid) {
                            error = true
                        } else {
                            if (members.none { it.equals(clean, ignoreCase = true) }) members.add(clean)
                            shareDialog = false
                        }
                    },
                ) { Text(stringResource(R.string.share_add)) }
            },
            dismissButton = {
                TextButton(onClick = { shareDialog = false }) { Text(stringResource(R.string.cancel)) }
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

    if (confirmLeave) {
        AlertDialog(
            onDismissRequest = { confirmLeave = false },
            title = { Text(stringResource(R.string.leave_confirm)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmLeave = false
                        onLeave(initial)
                    },
                ) { Text(stringResource(R.string.leave_memo)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmLeave = false }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }
}

@Composable
private fun BarButton(label: String, ink: Color, onClick: () -> Unit, icon: @Composable () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .border(1.dp, ink.copy(alpha = 0.3f), RoundedCornerShape(50))
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        icon()
        Spacer(Modifier.width(6.dp))
        Text(label, color = ink, fontSize = 14.sp, maxLines = 1)
    }
}

@Composable
private fun InfoCard(ink: Color, content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(ink.copy(alpha = 0.07f))
            .padding(14.dp),
    ) {
        content()
    }
}

/** Small round avatar with the first letter of an email. */
@Composable
fun Avatar(email: String, ink: Color, bg: Color, size: Int = 32) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(size.dp)
            .clip(CircleShape)
            .background(ink)
            .border(2.dp, bg, CircleShape),
    ) {
        // Fixed size inside the circle, even when the phone uses a large font.
        val fontScale = LocalDensity.current.fontScale
        val textSize = (size * 0.36f / fontScale).sp
        Text(
            initialOf(email),
            color = bg,
            fontWeight = FontWeight.Bold,
            fontSize = textSize,
            lineHeight = textSize,
            maxLines = 1,
        )
    }
}
