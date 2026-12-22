@file:OptIn(ExperimentalMaterial3Api::class)

package com.memome.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.memome.app.R

/** Shown to an account that was not invited. */
@Composable
fun NotInvitedScreen(email: String, onSignOut: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(32.dp),
    ) {
        Text(
            stringResource(R.string.not_invited_title),
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(12.dp))
        Text(
            stringResource(R.string.not_invited_text, email),
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(28.dp))
        Button(onClick = onSignOut) { Text(stringResource(R.string.sign_out)) }
    }
}

/** Shown while checking whether the account was invited. */
@Composable
fun CheckingScreen() {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        CircularProgressIndicator()
    }
}

/** Invited people. Admins add and remove users; the super admin also manages admins. */
@Composable
fun UsersScreen(
    access: Access,
    myEmail: String,
    invites: Map<String, Invite>,
    names: Map<String, String>,
    onInvite: (String, String) -> Unit,
    onRemove: (String) -> Unit,
    onBack: () -> Unit,
) {
    var adding by remember { mutableStateOf(false) }
    var toRemove by remember { mutableStateOf<String?>(null) }
    val isSuper = access == Access.SUPER
    val list = invites.values.sortedWith(compareBy({ it.role != "admin" }, { it.email }))

    BackHandler { onBack() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.users_title)) },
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
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                Text(
                    stringResource(if (isSuper) R.string.users_hint_super else R.string.users_hint_admin),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 14.sp,
                )
                Spacer(Modifier.height(8.dp))
                Button(onClick = { adding = true }, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.users_invite))
                }
            }
            item {
                PersonRow(
                    email = SUPER_ADMIN,
                    name = names[SUPER_ADMIN],
                    roleLabel = stringResource(R.string.role_super),
                    canRemove = false,
                    onRemove = {},
                )
            }
            items(list, key = { it.email }) { invite ->
                val canRemove = invite.email != myEmail.lowercase() && (isSuper || invite.role == "user")
                PersonRow(
                    email = invite.email,
                    name = names[invite.email],
                    roleLabel = stringResource(if (invite.role == "admin") R.string.role_admin else R.string.role_user),
                    canRemove = canRemove,
                    onRemove = { toRemove = invite.email },
                    onToggleRole = if (isSuper) {
                        { onInvite(invite.email, if (invite.role == "admin") "user" else "admin") }
                    } else {
                        null
                    },
                    toggleLabel = stringResource(if (invite.role == "admin") R.string.make_user else R.string.make_admin),
                )
            }
        }
    }

    if (adding) {
        InviteDialog(
            allowAdmin = isSuper,
            onDismiss = { adding = false },
            onInvite = { email, role ->
                onInvite(email, role)
                adding = false
            },
        )
    }

    val removing = toRemove
    if (removing != null) {
        AlertDialog(
            onDismissRequest = { toRemove = null },
            title = { Text(stringResource(R.string.users_remove_confirm, removing)) },
            text = { Text(stringResource(R.string.users_remove_explain)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        onRemove(removing)
                        toRemove = null
                    },
                ) { Text(stringResource(R.string.users_remove), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { toRemove = null }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }
}

@Composable
private fun PersonRow(
    email: String,
    name: String?,
    roleLabel: String,
    canRemove: Boolean,
    onRemove: () -> Unit,
    onToggleRole: (() -> Unit)? = null,
    toggleLabel: String = "",
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Avatar(email = email, ink = MaterialTheme.colorScheme.primary, bg = Color.White, size = 36, name = name)
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            if (!name.isNullOrBlank()) Text(name, fontWeight = FontWeight.Bold, maxLines = 1)
            Text(email, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer)
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                ) {
                    Text(roleLabel, fontSize = 12.sp, color = MaterialTheme.colorScheme.onPrimaryContainer)
                }
                if (onToggleRole != null) {
                    TextButton(onClick = onToggleRole) { Text(toggleLabel, fontSize = 13.sp) }
                }
            }
        }
        if (canRemove) {
            IconButton(onClick = onRemove) {
                Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.users_remove))
            }
        }
    }
}

@Composable
private fun InviteDialog(allowAdmin: Boolean, onDismiss: () -> Unit, onInvite: (String, String) -> Unit) {
    var email by remember { mutableStateOf("") }
    var role by remember { mutableStateOf("user") }
    var error by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.users_invite)) },
        text = {
            Column {
                NativeTextField(
                    value = email,
                    onValueChange = {
                        email = it.trim()
                        error = false
                    },
                    hint = "name@gmail.com",
                    textColor = MaterialTheme.colorScheme.onSurface,
                    textSizeSp = 17f,
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainer),
                )
                if (error) {
                    Text(stringResource(R.string.share_invalid), color = MaterialTheme.colorScheme.error, fontSize = 13.sp)
                }
                if (allowAdmin) {
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Pill(text = stringResource(R.string.role_user), selected = role == "user", onClick = { role = "user" })
                        Pill(text = stringResource(R.string.role_admin), selected = role == "admin", onClick = { role = "admin" })
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val clean = email.lowercase()
                    if (clean.contains("@") && clean.substringAfter("@").contains(".")) {
                        onInvite(clean, role)
                    } else {
                        error = true
                    }
                },
            ) { Text(stringResource(R.string.share_add)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        },
    )
}
