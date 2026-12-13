package com.memome.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.memome.app.alarm.AlarmScheduler
import com.memome.app.model.Memo
import com.memome.app.model.UserSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import android.content.Context
import androidx.lifecycle.viewModelScope
import com.memome.app.update.Updater
import com.memome.app.sync.SyncWorker

/** State of the in-app update: newest version on GitHub and download progress. */
data class UpdateState(
    val current: Long = 0L,
    val latest: Long? = null,
    val latestName: String = "",
    val downloading: Boolean = false,
    val progress: Float = 0f,
    val failed: Boolean = false,
) {
    val available: Boolean
        get() = latest != null && latest > current
}

class MemoViewModel(app: Application) : AndroidViewModel(app) {
    private val auth = FirebaseAuth.getInstance()
    private val db = FirebaseFirestore.getInstance()
    private var memosRegistration: ListenerRegistration? = null
    private var settingsRegistration: ListenerRegistration? = null
    private var listeningEmail: String? = null

    private val _user = MutableStateFlow(auth.currentUser)
    val user: StateFlow<FirebaseUser?> = _user.asStateFlow()

    private val _memos = MutableStateFlow<List<Memo>>(emptyList())
    val memos: StateFlow<List<Memo>> = _memos.asStateFlow()

    private val _settings = MutableStateFlow(UserSettings())
    val settings: StateFlow<UserSettings> = _settings.asStateFlow()

    /** Real names of people, by lowercase email (from the shared "profiles" list). */
    private val _names = MutableStateFlow<Map<String, String>>(emptyMap())
    val names: StateFlow<Map<String, String>> = _names.asStateFlow()
    private val requestedNames = HashSet<String>()
    private var purged = false

    private val _showTrash = MutableStateFlow(false)
    val showTrash: StateFlow<Boolean> = _showTrash.asStateFlow()

    private val _editing = MutableStateFlow<Memo?>(null)
    val editing: StateFlow<Memo?> = _editing.asStateFlow()

    private val _showSettings = MutableStateFlow(false)
    val showSettings: StateFlow<Boolean> = _showSettings.asStateFlow()

    private val authListener = FirebaseAuth.AuthStateListener { a ->
        _user.value = a.currentUser
        listen(a.currentUser)
    }

    private val _update = MutableStateFlow(UpdateState(current = Updater.currentVersion(app)))
    val update: StateFlow<UpdateState> = _update.asStateFlow()

    init {
        auth.addAuthStateListener(authListener)
        checkForUpdate(null)
    }

    /** Asks GitHub for the newest version. [onResult] gets true / false, or null if the check failed. */
    fun checkForUpdate(onResult: ((Boolean?) -> Unit)?) {
        viewModelScope.launch {
            val latest = Updater.latestVersion()
            if (latest != null) _update.value = _update.value.copy(latest = latest.build, latestName = latest.name)
            onResult?.invoke(if (latest == null) null else _update.value.available)
        }
    }

    /** Downloads the new version and opens the installer. Needs an Activity context. */
    fun startUpdate(activityContext: Context) {
        if (_update.value.downloading) return
        if (!Updater.canInstall(activityContext)) {
            Updater.openInstallPermission(activityContext)
            return
        }
        _update.value = _update.value.copy(downloading = true, progress = 0f, failed = false)
        viewModelScope.launch {
            val file = Updater.download(activityContext.applicationContext) { p ->
                _update.value = _update.value.copy(progress = p)
            }
            _update.value = _update.value.copy(downloading = false, failed = file == null)
            if (file != null) {
                try {
                    Updater.install(activityContext, file)
                } catch (e: Exception) {
                    _update.value = _update.value.copy(failed = true)
                }
            }
        }
    }

    private fun context(): Application = getApplication<Application>()

    private fun stopListening() {
        memosRegistration?.remove()
        memosRegistration = null
        settingsRegistration?.remove()
        settingsRegistration = null
    }

    private fun listen(u: FirebaseUser?) {
        val email = u?.email
        if (email != null && email == listeningEmail && memosRegistration != null) return
        stopListening()
        listeningEmail = email
        if (u == null || email == null) {
            _memos.value = emptyList()
            _settings.value = UserSettings()
            return
        }
        memosRegistration = db.collection("memos")
            .whereArrayContains("members", email)
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null) return@addSnapshotListener
                val list = snapshot.documents
                    .map { Memo.fromSnapshot(it) }
                    .sortedByDescending { it.updatedAt }
                _memos.value = list
                AlarmScheduler.sync(context(), list, email, u.uid)
                loadNames(list)
                purgeOldTrash(list, u.uid)
            }
        SyncWorker.schedule(context())
        saveMyProfile(u)
        settingsRegistration = db.collection("users").document(u.uid)
            .addSnapshotListener { snapshot, error ->
                if (error != null) return@addSnapshotListener
                _settings.value = UserSettings.fromSnapshot(snapshot)
            }
    }

    private fun saveMyProfile(u: FirebaseUser) {
        val email = u.email?.lowercase() ?: return
        val name = u.displayName ?: ""
        if (name.isBlank()) return
        db.collection("profiles").document(email).set(mapOf("name" to name, "email" to email))
        _names.value = _names.value + (email to name)
    }

    private fun loadNames(list: List<Memo>) {
        val emails = list.flatMap { it.members }.map { it.lowercase() }.toSet()
        for (email in emails) {
            if (!requestedNames.add(email)) continue
            db.collection("profiles").document(email).get()
                .addOnSuccessListener { doc ->
                    val name = doc.getString("name")
                    if (!name.isNullOrBlank()) _names.value = _names.value + (email to name)
                }
        }
    }

    /** Memos in the trash for more than 30 days are deleted for good. */
    private fun purgeOldTrash(list: List<Memo>, uid: String) {
        if (purged) return
        purged = true
        val limit = System.currentTimeMillis() - 30L * 24 * 60 * 60 * 1000
        for (memo in list) {
            val at = memo.deletedAt ?: continue
            if (at < limit && memo.isOwner(uid)) db.collection("memos").document(memo.id).delete()
        }
    }

    fun togglePin(memo: Memo) {
        val current = _settings.value
        val pinned = if (memo.id in current.pinned) current.pinned - memo.id else current.pinned + memo.id
        saveSettings(current.copy(pinned = pinned))
    }

    fun setCompact(on: Boolean) {
        saveSettings(_settings.value.copy(compact = on))
    }

    fun openTrash() {
        _showTrash.value = true
    }

    fun closeTrash() {
        _showTrash.value = false
    }

    /** Moves a memo back from the trash. */
    fun restore(memo: Memo) {
        db.collection("memos").document(memo.id)
            .update("deletedAt", FieldValue.delete(), "updatedAt", System.currentTimeMillis())
    }

    /** Deletes a memo for good (from the trash). */
    fun deleteForever(memo: Memo) {
        if (memo.id.isBlank()) return
        AlarmScheduler.cancel(context(), memo.id)
        db.collection("memos").document(memo.id).delete()
    }

    fun open(memo: Memo) {
        _editing.value = memo
    }

    fun newMemo(type: String) {
        _editing.value = Memo(type = type, snoozeMinutes = _settings.value.defaultSnooze)
    }

    fun closeEditor() {
        _editing.value = null
    }

    fun openSettings() {
        _showSettings.value = true
    }

    fun closeSettings() {
        _showSettings.value = false
    }

    fun saveSettings(settings: UserSettings) {
        val u = auth.currentUser ?: return
        _settings.value = settings
        db.collection("users").document(u.uid).set(settings.toMap())
    }

    fun myEmail(): String = auth.currentUser?.email ?: ""

    /** Everyone I shared with, or who shared with me (not me). */
    fun contacts(memos: List<Memo>, settings: UserSettings): List<String> {
        val me = myEmail().lowercase()
        val all = settings.contacts.map { it.lowercase() } + memos.flatMap { it.members }.map { it.lowercase() }
        return all.filter { it.isNotBlank() && it != me }.distinct()
    }

    /** Saves new people from a memo's members to my contacts (kept in the cloud). */
    private fun rememberContacts(members: List<String>) {
        val me = myEmail().lowercase()
        val current = _settings.value
        val known = current.contacts.map { it.lowercase() }.toSet()
        val added = members.map { it.lowercase() }.filter { it != me && it !in known }
        if (added.isEmpty()) return
        saveSettings(current.copy(contacts = current.contacts + added))
    }

    /** Saves the memo and returns its id. */
    fun save(memo: Memo): String? {
        val u = auth.currentUser ?: return null
        val email = u.email ?: return null
        val now = System.currentTimeMillis()
        val collection = db.collection("memos")
        val ref = if (memo.id.isBlank()) collection.document() else collection.document(memo.id)
        val ownerEmail = memo.ownerEmail.ifBlank { if (memo.ownerUid.isBlank() || memo.ownerUid == u.uid) email else "" }
        val members = if (memo.members.isEmpty()) listOf(email) else memo.members
        val ringFor = memo.ringFor ?: listOf(ownerEmail.ifBlank { email })
        val toSave = memo.copy(
            id = ref.id,
            ownerUid = memo.ownerUid.ifBlank { u.uid },
            ownerEmail = ownerEmail,
            members = members,
            ringFor = ringFor.filter { r -> members.any { it.equals(r, ignoreCase = true) } },
            createdAt = if (memo.createdAt == 0L) now else memo.createdAt,
            updatedAt = now,
        )
        ref.set(toSave.toMap())
        rememberContacts(toSave.members)
        return ref.id
    }

    /** Moves a memo to the trash (kept for 30 days). */
    fun delete(memo: Memo) {
        if (memo.id.isBlank()) return
        AlarmScheduler.cancel(context(), memo.id)
        db.collection("memos").document(memo.id)
            .update("deletedAt", System.currentTimeMillis(), "updatedAt", System.currentTimeMillis())
    }

    /** Removes me from a memo someone else shared with me. */
    fun leave(memo: Memo) {
        val email = myEmail()
        if (memo.id.isBlank() || email.isBlank()) return
        AlarmScheduler.cancel(context(), memo.id)
        val members = memo.members.filter { !it.equals(email, ignoreCase = true) }
        val ringFor = (memo.ringFor ?: emptyList()).filter { !it.equals(email, ignoreCase = true) }
        db.collection("memos").document(memo.id).update(
            "members", members,
            "ringFor", ringFor,
            "updatedAt", System.currentTimeMillis(),
        )
    }

    fun toggleItem(memo: Memo, itemId: String) {
        val items = memo.items.map { if (it.id == itemId) it.copy(done = !it.done) else it }
        save(memo.copy(items = items))
    }

    /** Call before signing out: stops listening and removes this account's alarms from the phone. */
    fun onSigningOut() {
        stopListening()
        listeningEmail = null
        _memos.value = emptyList()
        _editing.value = null
        _showSettings.value = false
        _showTrash.value = false
        purged = false
        AlarmScheduler.cancelAll(context())
    }

    override fun onCleared() {
        auth.removeAuthStateListener(authListener)
        stopListening()
        super.onCleared()
    }
}
