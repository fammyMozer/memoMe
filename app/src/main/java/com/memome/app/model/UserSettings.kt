package com.memome.app.model

import com.google.firebase.firestore.DocumentSnapshot

/** Personal preferences, saved in the cloud under users/{uid} so they follow the user to a new phone. */
data class UserSettings(
    val defaultHour: Int = 9,
    val defaultMinute: Int = 0,
    val defaultSnooze: Int = Memo.DEFAULT_SNOOZE,
    /** People this user shared with (emails), shown as quick choices when sharing. */
    val contacts: List<String> = emptyList(),
    /** Memos this user pinned to the top (personal, also for shared memos). */
    val pinned: List<String> = emptyList(),
    /** Titles-only view on the main screen. */
    val compact: Boolean = false,
) {
    fun toMap(): Map<String, Any> = mapOf(
        "defaultHour" to defaultHour,
        "defaultMinute" to defaultMinute,
        "defaultSnooze" to defaultSnooze,
        "contacts" to contacts,
        "pinned" to pinned,
        "compact" to compact,
    )

    companion object {
        fun fromSnapshot(doc: DocumentSnapshot?): UserSettings {
            if (doc == null || !doc.exists()) return UserSettings()
            return UserSettings(
                defaultHour = (doc.getLong("defaultHour") ?: 9L).toInt().coerceIn(0, 23),
                defaultMinute = (doc.getLong("defaultMinute") ?: 0L).toInt().coerceIn(0, 59),
                defaultSnooze = (doc.getLong("defaultSnooze") ?: Memo.DEFAULT_SNOOZE.toLong()).toInt(),
                contacts = (doc.get("contacts") as? List<*>)?.filterIsInstance<String>() ?: emptyList(),
                pinned = (doc.get("pinned") as? List<*>)?.filterIsInstance<String>() ?: emptyList(),
                compact = doc.getBoolean("compact") ?: false,
            )
        }
    }
}
