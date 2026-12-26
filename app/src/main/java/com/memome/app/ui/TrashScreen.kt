@file:OptIn(ExperimentalMaterial3Api::class)

package com.memome.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.memome.app.R
import com.memome.app.model.Memo
import com.memome.app.ui.theme.background
import com.memome.app.ui.theme.memoColor
import com.memome.app.ui.theme.text

/**
 * Deleted memos, kept for 30 days. They can be restored or deleted for good.
 * With [archive], the same screen shows finished one-time tasks: they can be brought back or moved to the trash.
 */
@Composable
fun TrashScreen(
    memos: List<Memo>,
    onRestore: (Memo) -> Unit,
    onDeleteForever: (Memo) -> Unit,
    onBack: () -> Unit,
    archive: Boolean = false,
) {
    var confirm by remember { mutableStateOf<Memo?>(null) }
    BackHandler { onBack() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(if (archive) R.string.archive else R.string.trash)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Text(
                    stringResource(if (archive) R.string.archive_hint else R.string.trash_hint),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 14.sp,
                )
            }
            if (memos.isEmpty()) {
                item {
                    Text(
                        stringResource(if (archive) R.string.archive_empty else R.string.trash_empty),
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 48.dp),
                    )
                }
            }
            items(memos, key = { it.id }) { memo ->
                val color = memoColor(memo.color)
                val ink = color.text()
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(color.background())
                        .padding(14.dp),
                ) {
                    val title = memo.title.ifBlank {
                        if (memo.isList) memo.items.joinToString(", ") { it.text } else memo.text
                    }
                    Text(
                        title.ifBlank { "…" },
                        color = ink,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val at = if (archive) memo.archivedAt else memo.deletedAt
                    if (at != null) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            stringResource(if (archive) R.string.done_on else R.string.deleted_on, friendlyTime(at)),
                            color = ink.copy(alpha = 0.7f),
                            fontSize = 13.sp,
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { onRestore(memo) }) {
                            Text(
                                stringResource(if (archive) R.string.not_done else R.string.restore),
                                color = ink,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        TextButton(onClick = { if (archive) onDeleteForever(memo) else confirm = memo }) {
                            Text(
                                stringResource(if (archive) R.string.delete else R.string.delete_forever),
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                }
            }
        }
    }

    val pending = confirm
    if (pending != null) {
        AlertDialog(
            onDismissRequest = { confirm = null },
            title = { Text(stringResource(R.string.delete_forever_confirm)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteForever(pending)
                        confirm = null
                    },
                ) { Text(stringResource(R.string.delete_forever), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { confirm = null }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }
}
