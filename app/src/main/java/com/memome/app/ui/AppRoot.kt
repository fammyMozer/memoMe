package com.memome.app.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.memome.app.R
import com.memome.app.alarm.Notifications
import com.memome.app.auth.AuthHelper
import com.memome.app.update.Updater
import kotlinx.coroutines.launch

@Composable
fun AppRoot(vm: MemoViewModel) {
    val user by vm.user.collectAsState()
    val editing by vm.editing.collectAsState()
    val memos by vm.memos.collectAsState()
    val settings by vm.settings.collectAsState()
    val showSettings by vm.showSettings.collectAsState()
    val update by vm.update.collectAsState()
    val names by vm.names.collectAsState()
    val showTrash by vm.showTrash.collectAsState()
    val showArchive by vm.showArchive.collectAsState()
    val access by vm.access.collectAsState()
    val invites by vm.invites.collectAsState()
    val showUsers by vm.showUsers.collectAsState()
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()

    val currentUser = user
    if (currentUser == null) {
        SignInScreen()
        return
    }

    when (access) {
        Access.CHECKING -> {
            CheckingScreen()
            return
        }
        Access.DENIED -> {
            NotInvitedScreen(email = currentUser.email ?: "") {
                vm.onSigningOut()
                scope.launch { AuthHelper.signOut(ctx) }
            }
            return
        }
        else -> {}
    }
    val canInvite = access == Access.SUPER || access == Access.ADMIN

    val memo = editing
    val active = memos.filter { !it.isDeleted && !it.isArchived }
    val archive = memos.filter { it.isArchived && !it.isDeleted }.sortedByDescending { it.archivedAt }
    val trash = memos.filter { it.isDeleted && it.isOwner(currentUser.uid) }
    if (showUsers && canInvite) {
        UsersScreen(
            access = access,
            myEmail = currentUser.email ?: "",
            invites = invites,
            names = names,
            onInvite = { email, role -> vm.invite(email, role) },
            onRemove = { vm.removeInvite(it) },
            onBack = { vm.closeUsers() },
        )
    } else if (showTrash) {
        TrashScreen(
            memos = trash,
            onRestore = { vm.restore(it) },
            onDeleteForever = { vm.deleteForever(it) },
            onBack = { vm.closeTrash() },
        )
    } else if (showArchive) {
        TrashScreen(
            memos = archive,
            onRestore = { vm.unarchive(it) },
            onDeleteForever = { if (it.isOwner(currentUser.uid)) vm.delete(it) else vm.leave(it) },
            onBack = { vm.closeArchive() },
            archive = true,
        )
    } else if (showSettings) {
        SettingsScreen(
            email = currentUser.email ?: "",
            settings = settings,
            versionName = remember { Updater.versionName(ctx) },
            update = update,
            onUpdate = { vm.startUpdate(ctx) },
            trashCount = trash.size,
            onOpenTrash = { vm.openTrash() },
            canManageUsers = canInvite,
            onOpenUsers = { vm.openUsers() },
            onCheckUpdate = { onResult -> vm.checkForUpdate(onResult) },
            onSave = { vm.saveSettings(it) },
            onBack = { vm.closeSettings() },
        )
    } else if (memo != null) {
        EditMemoScreen(
            initial = memo,
            settings = settings,
            myEmail = currentUser.email ?: "",
            myUid = currentUser.uid,
            names = names,
            contacts = vm.contacts(memos, settings),
            canInvite = canInvite,
            isInvited = { vm.isInvited(it) },
            onClose = { result, sound ->
                val id = if (result != null) vm.save(result) else memo.id
                if (sound != null && !id.isNullOrBlank()) {
                    Notifications.setMemoSound(ctx, id, sound.uri, sound.name)
                }
                vm.closeEditor()
            },
            onDelete = { toDelete ->
                vm.delete(toDelete)
                vm.closeEditor()
            },
            onComplete = { done ->
                vm.complete(done)
                vm.closeEditor()
            },
            onLeave = { toLeave ->
                vm.leave(toLeave)
                vm.closeEditor()
            },
        )
    } else {
        MemoListScreen(
            email = currentUser.email ?: "",
            name = currentUser.displayName,
            memos = active,
            onOpen = { vm.open(it) },
            onNew = { type -> vm.newMemo(type) },
            onToggleItem = { m, itemId -> vm.toggleItem(m, itemId) },
            onDelete = { vm.delete(it) },
            onLeave = { vm.leave(it) },
            myUid = currentUser.uid,
            names = names,
            onOpenTrash = { vm.openTrash() },
            onOpenArchive = { vm.openArchive() },
            onComplete = { vm.complete(it) },
            pinned = settings.pinned.toSet(),
            compact = settings.compact,
            onTogglePin = { vm.togglePin(it) },
            onToggleCompact = { vm.setCompact(!settings.compact) },
            onOpenSettings = { vm.openSettings() },
            update = update,
            onUpdate = { vm.startUpdate(ctx) },
            onSignOut = {
                vm.onSigningOut()
                scope.launch { AuthHelper.signOut(ctx) }
            },
        )
    }
}

@Composable
fun SignInScreen() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(120.dp)
                    .clip(RoundedCornerShape(32.dp))
                    .background(Color(0xFFE2475B)),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    painter = painterResource(R.drawable.ic_launcher_foreground),
                    contentDescription = null,
                    modifier = Modifier.size(120.dp),
                )
            }
            Spacer(Modifier.height(24.dp))
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.displaySmall,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.tagline),
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(40.dp))
            Button(
                enabled = !busy,
                onClick = {
                    scope.launch {
                        busy = true
                        error = null
                        try {
                            AuthHelper.signIn(ctx)
                        } catch (e: GetCredentialCancellationException) {
                            // The user closed the account picker.
                        } catch (e: Exception) {
                            error = e.message ?: e.javaClass.simpleName
                        }
                        busy = false
                    }
                },
                modifier = Modifier.fillMaxWidth().height(56.dp),
            ) {
                Text(stringResource(R.string.sign_in_google), style = MaterialTheme.typography.titleMedium)
            }
            if (busy) {
                Spacer(Modifier.height(16.dp))
                CircularProgressIndicator()
            }
            val message = error
            if (message != null) {
                Spacer(Modifier.height(16.dp))
                Text(
                    text = stringResource(R.string.sign_in_error) + "\n" + message,
                    color = MaterialTheme.colorScheme.error,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}
