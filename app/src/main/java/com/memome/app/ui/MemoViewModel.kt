package com.memome.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.memome.app.alarm.AlarmScheduler
import com.memome.app.model.Memo
import com.memome.app.model.UserSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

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

    private val _editing = MutableStateFlow<Memo?>(null)
    val editing: StateFlow<Memo?> = _editing.asStateFlow()

    private val _showSettings = MutableStateFlow(false)
    val showSettings: StateFlow<Boolean> = _showSettings.asStateFlow()

    private val authListener = FirebaseAuth.AuthStateListener { a ->
        _user.value = a.currentUser
        listen(a.currentUser)
    }

    init {
        auth.addAuthStateListener(authListener)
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
                AlarmScheduler.sync(context(), list)
            }
        settingsRegistration = db.collection("users").document(u.uid)
            .addSnapshotListener { snapshot, error ->
                if (error != null) return@addSnapshotListener
                _settings.value = UserSettings.fromSnapshot(snapshot)
            }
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

    fun save(memo: Memo) {
        val u = auth.currentUser ?: return
        val email = u.email ?: return
        val now = System.currentTimeMillis()
        val collection = db.collection("memos")
        val ref = if (memo.id.isBlank()) collection.document() else collection.document(memo.id)
        val toSave = memo.copy(
            id = ref.id,
            ownerUid = memo.ownerUid.ifBlank { u.uid },
            members = if (memo.members.isEmpty()) listOf(email) else memo.members,
            createdAt = if (memo.createdAt == 0L) now else memo.createdAt,
            updatedAt = now,
        )
        ref.set(toSave.toMap())
    }

    fun delete(memo: Memo) {
        if (memo.id.isBlank()) return
        AlarmScheduler.cancel(context(), memo.id)
        db.collection("memos").document(memo.id).delete()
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
        AlarmScheduler.cancelAll(context())
    }

    override fun onCleared() {
        auth.removeAuthStateListener(authListener)
        stopListening()
        super.onCleared()
    }
}
