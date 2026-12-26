@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)

package com.memome.app.ui

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationManager
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridScope
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.IconButton
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FabPosition
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.memome.app.R
import com.memome.app.model.Memo
import com.memome.app.ui.theme.background
import com.memome.app.ui.theme.header
import com.memome.app.ui.theme.memoColor
import com.memome.app.ui.theme.text
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun MemoListScreen(
    email: String,
    name: String?,
    memos: List<Memo>,
    onOpen: (Memo) -> Unit,
    onNew: (String) -> Unit,
    onToggleItem: (Memo, String) -> Unit,
    onDelete: (Memo) -> Unit,
    onLeave: (Memo) -> Unit,
    myUid: String,
    names: Map<String, String>,
    onOpenTrash: () -> Unit,
    onOpenArchive: () -> Unit,
    onComplete: (Memo) -> Unit,
    pinned: Set<String>,
    compact: Boolean,
    onTogglePin: (Memo) -> Unit,
    onToggleCompact: () -> Unit,
    onOpenSettings: () -> Unit,
    update: UpdateState,
    onUpdate: () -> Unit,
    onSignOut: () -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    var toRemove by remember { mutableStateOf<Memo?>(null) }
    var searchOpen by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    val q = query.trim()
    val shown = if (q.isEmpty()) {
        memos
    } else {
        memos.filter { m ->
            m.title.contains(q, ignoreCase = true) ||
                m.text.contains(q, ignoreCase = true) ||
                m.items.any { it.text.contains(q, ignoreCase = true) }
        }
    }
    val pinnedMemos = shown.filter { it.id in pinned }
    val otherMemos = shown.filter { it.id !in pinned }
    val today = LocalDate.now(ZoneId.systemDefault())
    val zone = ZoneId.systemDefault()
    val todayCount = memos.count { m ->
        val at = m.reminderAt
        at != null && java.time.Instant.ofEpochMilli(at).atZone(zone).toLocalDate() == today
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButtonPosition = FabPosition.Center,
        floatingActionButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                NewButton(
                    label = stringResource(R.string.new_list),
                    width = 112.dp,
                    icon = { Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(20.dp)) },
                    container = MaterialTheme.colorScheme.primaryContainer,
                    content = MaterialTheme.colorScheme.onPrimaryContainer,
                    onClick = { onNew(Memo.TYPE_LIST) },
                )
                NewButton(
                    label = stringResource(R.string.new_note),
                    width = 112.dp,
                    icon = { Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(20.dp)) },
                    container = MaterialTheme.colorScheme.primary,
                    content = MaterialTheme.colorScheme.onPrimary,
                    onClick = { onNew(Memo.TYPE_NOTE) },
                )
                NewButton(
                    label = stringResource(R.string.new_task),
                    width = 112.dp,
                    icon = { TaskCircle(done = false, color = Color.White, size = 18) },
                    container = Color(0xFFE2475B),
                    content = Color.White,
                    onClick = { onNew(Memo.TYPE_TASK) },
                )
            }
        },
    ) { padding ->
        LazyVerticalStaggeredGrid(
            columns = StaggeredGridCells.Fixed(2),
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 120.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalItemSpacing = 10.dp,
        ) {
            item(span = StaggeredGridItemSpan.FullLine) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 4.dp, end = 4.dp, top = 12.dp, bottom = 6.dp),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            stringResource(R.string.app_name),
                            fontSize = 34.sp,
                            fontWeight = FontWeight.Black,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        val dateText = today.format(DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.getDefault()))
                        val countText = if (todayCount > 0) " · " + stringResource(R.string.reminders_today, todayCount) else ""
                        Text(
                            dateText + countText,
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    HeaderButton(
                        icon = Icons.Filled.Search,
                        active = searchOpen,
                        description = stringResource(R.string.search),
                    ) {
                        searchOpen = !searchOpen
                        if (!searchOpen) query = ""
                    }
                    Spacer(Modifier.width(6.dp))
                    HeaderButton(
                        icon = Icons.Filled.List,
                        active = compact,
                        description = stringResource(R.string.titles_only),
                        onClick = onToggleCompact,
                    )
                    Spacer(Modifier.width(8.dp))
                    Box {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer)
                                .clickable { menuOpen = true },
                        ) {
                            Text(
                                initialsOf(name, email),
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                            DropdownMenuItem(
                                text = { Text(if (name.isNullOrBlank()) email else name + "\n" + email) },
                                onClick = {},
                                enabled = false,
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.archive)) },
                                onClick = {
                                    menuOpen = false
                                    onOpenArchive()
                                },
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.trash)) },
                                onClick = {
                                    menuOpen = false
                                    onOpenTrash()
                                },
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.settings)) },
                                onClick = {
                                    menuOpen = false
                                    onOpenSettings()
                                },
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.sign_out)) },
                                onClick = {
                                    menuOpen = false
                                    onSignOut()
                                },
                            )
                        }
                    }
                }
            }

            if (searchOpen) {
                item(span = StaggeredGridItemSpan.FullLine) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainer),
                    ) {
                        Icon(
                            Icons.Filled.Search,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 12.dp, end = 12.dp),
                        )
                        NativeTextField(
                            value = query,
                            onValueChange = { query = it },
                            hint = stringResource(R.string.search_hint),
                            textColor = MaterialTheme.colorScheme.onSurface,
                            textSizeSp = 17f,
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(onClick = {
                            query = ""
                            searchOpen = false
                        }) {
                            Icon(Icons.Filled.Close, contentDescription = null)
                        }
                    }
                }
            }

            if (update.available) {
                item(span = StaggeredGridItemSpan.FullLine) { UpdateBanner(update, onUpdate) }
            }
            item(span = StaggeredGridItemSpan.FullLine) { PermissionBanners() }

            if (memos.isEmpty()) {
                item(span = StaggeredGridItemSpan.FullLine) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 60.dp, start = 32.dp, end = 32.dp),
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(96.dp)
                                .clip(RoundedCornerShape(28.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer),
                        ) {
                            Icon(
                                Icons.Filled.Notifications,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(48.dp),
                            )
                        }
                        Spacer(Modifier.height(16.dp))
                        Text(
                            stringResource(R.string.empty_title),
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            stringResource(R.string.empty_list),
                            textAlign = TextAlign.Center,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            if (memos.isNotEmpty() && shown.isEmpty()) {
                item(span = StaggeredGridItemSpan.FullLine) {
                    Text(
                        stringResource(R.string.search_none),
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(32.dp),
                    )
                }
            }

            fun LazyStaggeredGridScope.memoSection(list: List<Memo>) {
                items(
                    list,
                    key = { it.id },
                    span = if (compact) ({ _: Memo -> StaggeredGridItemSpan.FullLine }) else null,
                ) { memo ->
                    if (compact) {
                        CompactRow(
                            memo = memo,
                            myEmail = email,
                            isOwner = memo.isOwner(myUid),
                            isPinned = memo.id in pinned,
                            onClick = { onOpen(memo) },
                            onTogglePin = { onTogglePin(memo) },
                            onRemove = { toRemove = memo },
                            onComplete = { onComplete(memo) },
                        )
                    } else {
                        MemoCard(
                            memo = memo,
                            myEmail = email,
                            isOwner = memo.isOwner(myUid),
                            isPinned = memo.id in pinned,
                            names = names,
                            onClick = { onOpen(memo) },
                            onToggleItem = { itemId -> onToggleItem(memo, itemId) },
                            onTogglePin = { onTogglePin(memo) },
                            onRemove = { toRemove = memo },
                            onComplete = { onComplete(memo) },
                        )
                    }
                }
            }

            if (pinnedMemos.isNotEmpty()) {
                item(key = "label_pinned", span = StaggeredGridItemSpan.FullLine) {
                    SectionLabelRow(stringResource(R.string.pinned))
                }
                memoSection(pinnedMemos)
                if (otherMemos.isNotEmpty()) {
                    item(key = "label_others", span = StaggeredGridItemSpan.FullLine) {
                        SectionLabelRow(stringResource(R.string.others))
                    }
                }
            }
            memoSection(otherMemos)
        }
    }

    val removing = toRemove
    if (removing != null) {
        val owner = removing.isOwner(myUid)
        AlertDialog(
            onDismissRequest = { toRemove = null },
            title = { Text(stringResource(if (owner) R.string.delete_confirm else R.string.leave_confirm)) },
            text = {
                val name = removing.title.ifBlank { removing.text.take(40) }
                if (name.isNotBlank()) Text(name)
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (owner) onDelete(removing) else onLeave(removing)
                        toRemove = null
                    },
                ) {
                    Text(
                        stringResource(if (owner) R.string.delete else R.string.leave_memo),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { toRemove = null }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }
}

@Composable
private fun NewButton(
    label: String,
    width: androidx.compose.ui.unit.Dp = 150.dp,
    icon: @Composable () -> Unit,
    container: Color,
    content: Color,
    onClick: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        modifier = Modifier
            .width(width)
            .clip(RoundedCornerShape(20.dp))
            .background(container)
            .clickable { onClick() }
            .padding(vertical = 14.dp),
    ) {
        androidx.compose.runtime.CompositionLocalProvider(
            androidx.compose.material3.LocalContentColor provides content,
        ) {
            icon()
            Spacer(Modifier.width(6.dp))
            Text(label, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = content, maxLines = 1)
        }
    }
}

@Composable
private fun MemoCard(
    memo: Memo,
    myEmail: String,
    isOwner: Boolean,
    isPinned: Boolean,
    names: Map<String, String>,
    onClick: () -> Unit,
    onToggleItem: (String) -> Unit,
    onTogglePin: () -> Unit,
    onRemove: () -> Unit,
    onComplete: () -> Unit,
) {
    var cardMenu by remember { mutableStateOf(false) }
    val color = memoColor(memo.color)
    val bg = color.background()
    val ink = color.text()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(bg)
            .border(1.dp, color.deep.copy(alpha = 0.18f), RoundedCornerShape(22.dp))
            .combinedClickable(onClick = onClick, onLongClick = { cardMenu = true }),
    ) {
        MemoMenu(
            expanded = cardMenu,
            onDismiss = { cardMenu = false },
            isOwner = isOwner,
            isPinned = isPinned,
            onTogglePin = onTogglePin,
            onRemove = onRemove,
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .background(color.header())
                .padding(start = 14.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
        ) {
            if (memo.isTask) {
                TaskCheck(color = Color.White, onClick = onComplete)
                Spacer(Modifier.width(8.dp))
            }
            Text(
                memo.title,
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                lineHeight = 21.sp,
                modifier = Modifier
                    .weight(1f)
                    .padding(vertical = 6.dp),
            )
            PinToggle(
                pinned = isPinned,
                onColor = PIN_ON_DARK,
                offColor = Color.White.copy(alpha = 0.35f),
                onClick = onTogglePin,
            )
        }
        Column(modifier = Modifier.padding(14.dp)) {
        if (memo.isList) {
            for (item in memo.items.take(6)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onToggleItem(item.id) }
                        .padding(vertical = 3.dp),
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(18.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(if (item.done) ink else Color.Transparent)
                            .border(1.5.dp, ink.copy(alpha = 0.7f), RoundedCornerShape(5.dp)),
                    ) {
                        if (item.done) Icon(Icons.Filled.Check, contentDescription = null, tint = bg, modifier = Modifier.size(14.dp))
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(
                        item.text,
                        color = if (item.done) ink.copy(alpha = 0.5f) else ink,
                        fontSize = 14.sp,
                        textDecoration = if (item.done) TextDecoration.LineThrough else TextDecoration.None,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (memo.items.size > 6) {
                Text(stringResource(R.string.more_items, memo.items.size - 6), color = ink.copy(alpha = 0.7f), fontSize = 13.sp)
            }
        } else if (memo.text.isNotBlank()) {
            Text(
                memo.text,
                color = ink.copy(alpha = 0.85f),
                fontSize = 14.sp,
                lineHeight = 20.sp,
                maxLines = 10,
                overflow = TextOverflow.Ellipsis,
            )
        }

        val reminder = memo.reminderAt
        val others = memo.others(myEmail)
        if (reminder != null || others.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
        }
        if (reminder != null) {
            val mine = memo.ringFor == null || memo.ringFor.any { it.equals(myEmail, ignoreCase = true) }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(if (mine) color.deep else ink.copy(alpha = 0.1f))
                    .padding(horizontal = 10.dp, vertical = 5.dp),
            ) {
                val pillText = if (mine) Color.White else ink
                Icon(Icons.Filled.Notifications, contentDescription = null, tint = pillText, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(4.dp))
                Text(friendlyTime(reminder), color = pillText, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                if (memo.repeat != null) {
                    Spacer(Modifier.width(4.dp))
                    Icon(Icons.Filled.Refresh, contentDescription = null, tint = pillText, modifier = Modifier.size(13.dp))
                }
            }
        }
        if (others.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Row {
                others.take(4).forEachIndexed { index, person ->
                    Box(modifier = Modifier.offset(x = (-8 * index).dp)) {
                        Avatar(email = person, ink = color.deep, bg = bg, size = 26, name = names[person.lowercase()])
                    }
                }
            }
        }
        }
    }
}

@Composable
private fun HeaderButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    active: Boolean,
    description: String,
    onClick: () -> Unit,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(if (active) MaterialTheme.colorScheme.primary else Color.Transparent)
            .clickable { onClick() },
    ) {
        Icon(
            icon,
            contentDescription = description,
            tint = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private val PIN_ON_DARK = Color(0xFFFFD54F)

/** Pin button: grey when off, colored when on. Tapping it pins or unpins without opening the memo. */
@Composable
private fun PinToggle(pinned: Boolean, onColor: Color, offColor: Color, onClick: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(36.dp)
            .clip(CircleShape)
            .clickable { onClick() },
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_pin),
            contentDescription = stringResource(if (pinned) R.string.unpin else R.string.pin),
            tint = if (pinned) onColor else offColor,
            modifier = Modifier
                .size(20.dp)
                .rotate(if (pinned) 0f else 30f),
        )
    }
}

@Composable
private fun SectionLabelRow(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 6.dp, end = 6.dp, top = 6.dp),
    )
}

/** Long-press menu of a memo: pin / unpin, delete (or leave). */
@Composable
private fun MemoMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    isOwner: Boolean,
    isPinned: Boolean,
    onTogglePin: () -> Unit,
    onRemove: () -> Unit,
) {
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        DropdownMenuItem(
            text = { Text(stringResource(if (isOwner) R.string.delete else R.string.leave_memo)) },
            leadingIcon = { Icon(Icons.Filled.Delete, contentDescription = null) },
            onClick = {
                onDismiss()
                onRemove()
            },
        )
    }
}

/** One-line version of a memo for the titles-only view. */
@Composable
private fun CompactRow(
    memo: Memo,
    myEmail: String,
    isOwner: Boolean,
    isPinned: Boolean,
    onClick: () -> Unit,
    onTogglePin: () -> Unit,
    onRemove: () -> Unit,
    onComplete: () -> Unit,
) {
    var rowMenu by remember { mutableStateOf(false) }
    val color = memoColor(memo.color)
    val bg = color.background()
    val ink = color.text()
    val label = memo.title.ifBlank {
        if (memo.isList) memo.items.firstOrNull { it.text.isNotBlank() }?.text ?: "" else memo.text.lineSequence().firstOrNull() ?: ""
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(bg)
            .border(1.dp, color.deep.copy(alpha = 0.18f), RoundedCornerShape(16.dp))
            .combinedClickable(onClick = onClick, onLongClick = { rowMenu = true })
            .padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
    ) {
        MemoMenu(
            expanded = rowMenu,
            onDismiss = { rowMenu = false },
            isOwner = isOwner,
            isPinned = isPinned,
            onTogglePin = onTogglePin,
            onRemove = onRemove,
        )
        if (memo.isTask) {
            TaskCheck(color = color.deep, onClick = onComplete)
            Spacer(Modifier.width(6.dp))
        } else {
            Box(
                Modifier
                    .size(12.dp)
                    .clip(CircleShape)
                    .background(color.deep),
            )
            Spacer(Modifier.width(10.dp))
        }
        Text(
            label.ifBlank { "…" },
            color = ink,
            fontWeight = FontWeight.Bold,
            fontSize = 16.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        val reminder = memo.reminderAt
        if (reminder != null) {
            val mine = memo.ringFor == null || memo.ringFor.any { it.equals(myEmail, ignoreCase = true) }
            Spacer(Modifier.width(8.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(if (mine) color.deep else ink.copy(alpha = 0.1f))
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            ) {
                val pillText = if (mine) Color.White else ink
                Icon(Icons.Filled.Notifications, contentDescription = null, tint = pillText, modifier = Modifier.size(13.dp))
                Spacer(Modifier.width(3.dp))
                Text(friendlyTime(reminder), color = pillText, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            }
        }
        Spacer(Modifier.width(4.dp))
        PinToggle(
            pinned = isPinned,
            onColor = color.deep,
            offColor = ink.copy(alpha = 0.22f),
            onClick = onTogglePin,
        )
    }
}

/** Warns when a permission that the reminders need is missing, with a button to fix it. */
@Composable
private fun PermissionBanners() {
    val ctx = LocalContext.current
    var notificationsOk by remember { mutableStateOf(true) }
    var exactOk by remember { mutableStateOf(true) }
    var fullScreenOk by remember { mutableStateOf(true) }

    fun refresh() {
        notificationsOk = Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        exactOk = if (Build.VERSION.SDK_INT >= 31) {
            ctx.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()
        } else {
            true
        }
        fullScreenOk = if (Build.VERSION.SDK_INT >= 34) {
            ctx.getSystemService(NotificationManager::class.java).canUseFullScreenIntent()
        } else {
            true
        }
    }

    fun open(intent: Intent) {
        try {
            ctx.startActivity(intent)
        } catch (e: Exception) {
            // Settings screen not available on this phone.
        }
    }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        refresh()
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { refresh() }

    LaunchedEffect(Unit) {
        refresh()
        if (!notificationsOk && Build.VERSION.SDK_INT >= 33) {
            launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (!notificationsOk) {
            Banner(stringResource(R.string.perm_notifications)) {
                open(
                    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                        .putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName),
                )
            }
        }
        if (!exactOk && Build.VERSION.SDK_INT >= 31) {
            Banner(stringResource(R.string.perm_exact)) {
                open(
                    Intent(
                        Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                        Uri.parse("package:" + ctx.packageName),
                    ),
                )
            }
        }
        if (!fullScreenOk && Build.VERSION.SDK_INT >= 34) {
            Banner(stringResource(R.string.perm_fullscreen)) {
                open(
                    Intent(
                        Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT,
                        Uri.parse("package:" + ctx.packageName),
                    ),
                )
            }
        }
    }
}

@Composable
private fun UpdateBanner(update: UpdateState, onUpdate: () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(R.string.update_available, update.latestName),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
                Button(onClick = onUpdate, enabled = !update.downloading) {
                    Text(stringResource(R.string.update_now))
                }
            }
            if (update.downloading) {
                Spacer(Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { update.progress },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (update.failed) {
                Spacer(Modifier.height(4.dp))
                Text(
                    stringResource(R.string.update_failed),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}

@Composable
private fun Banner(text: String, onFix: () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = text,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onErrorContainer,
            )
            TextButton(onClick = onFix) { Text(stringResource(R.string.perm_fix)) }
        }
    }
}

/** Empty circle of a one-time task; tapping it marks the task done. */
@Composable
private fun TaskCheck(color: Color, onClick: () -> Unit) {
    var done by remember { mutableStateOf(false) }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(36.dp)
            .clip(CircleShape)
            .clickable(enabled = !done) {
                done = true
                onClick()
            },
    ) {
        TaskCircle(done = done, color = color, size = 22)
    }
}

@Composable
private fun TaskCircle(done: Boolean, color: Color, size: Int) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(size.dp)
            .clip(CircleShape)
            .background(if (done) color else Color.Transparent)
            .border(2.dp, color, CircleShape),
    ) {
        if (done) Icon(Icons.Filled.Check, contentDescription = null, tint = Color.Black.copy(alpha = 0.6f), modifier = Modifier.size((size - 6).dp))
    }
}
