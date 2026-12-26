package com.memome.app.model

import com.google.firebase.firestore.DocumentSnapshot
import java.util.UUID

data class ChecklistItem(
    val id: String = UUID.randomUUID().toString(),
    val text: String = "",
    val done: Boolean = false,
)

data class Memo(
    val id: String = "",
    val ownerUid: String = "",
    val ownerEmail: String = "",
    val members: List<String> = emptyList(),
    val type: String = TYPE_NOTE,
    val title: String = "",
    val text: String = "",
    val items: List<ChecklistItem> = emptyList(),
    val color: String = "default",
    val reminderAt: Long? = null,
    val repeat: RepeatRule? = null,
    /** Emails of the people whose phones ring for this reminder. Null in memos saved before sharing existed. */
    val ringFor: List<String>? = null,
    val snoozeMinutes: Int = DEFAULT_SNOOZE,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    /** When the memo was moved to the trash, or null if it is not deleted. */
    val deletedAt: Long? = null,
    /** When a one-time task was marked done and moved to the archive, or null. */
    val archivedAt: Long? = null,
) {
    val isArchived: Boolean
        get() = archivedAt != null

    /** A one-time task: marking it done moves it to the archive. */
    val isTask: Boolean
        get() = type == TYPE_TASK

    val isDeleted: Boolean
        get() = deletedAt != null

    val isList: Boolean
        get() = type == TYPE_LIST

    fun isBlank(): Boolean =
        title.isBlank() && text.isBlank() && items.all { it.text.isBlank() }

    fun isOwner(uid: String): Boolean = ownerUid.isBlank() || ownerUid == uid

    /** Whether the reminder should ring on the phone of this user. */
    fun ringsFor(email: String, uid: String): Boolean {
        val list = ringFor ?: return ownerUid == uid
        return list.any { it.equals(email, ignoreCase = true) }
    }

    /** Other people this memo is shared with (everyone but [myEmail]). */
    fun others(myEmail: String): List<String> =
        members.filter { !it.equals(myEmail, ignoreCase = true) }

    /** Short text shown in the reminder notification. */
    fun reminderBody(): String =
        if (isList) {
            items.filter { !it.done && it.text.isNotBlank() }.joinToString(", ") { it.text }
        } else {
            text
        }

    fun toMap(): Map<String, Any?> {
        val map = HashMap<String, Any?>()
        map["ownerUid"] = ownerUid
        map["ownerEmail"] = ownerEmail
        map["members"] = members
        map["type"] = type
        map["title"] = title
        map["text"] = text
        map["items"] = items.map { mapOf("id" to it.id, "text" to it.text, "done" to it.done) }
        map["color"] = color
        map["reminderAt"] = reminderAt
        map["repeat"] = repeat?.toMap()
        map["ringFor"] = ringFor
        map["snoozeMinutes"] = snoozeMinutes
        map["createdAt"] = createdAt
        map["updatedAt"] = updatedAt
        map["deletedAt"] = deletedAt
        map["archivedAt"] = archivedAt
        return map
    }

    companion object {
        const val TYPE_NOTE = "note"
        const val TYPE_LIST = "list"
        const val TYPE_TASK = "task"
        const val DEFAULT_SNOOZE = 10

        fun fromSnapshot(doc: DocumentSnapshot): Memo {
            val rawItems: List<*> = (doc.get("items") as? List<*>) ?: emptyList<Any>()
            val items = rawItems.mapNotNull { raw ->
                val m = raw as? Map<*, *>
                if (m == null) {
                    null
                } else {
                    ChecklistItem(
                        id = (m["id"] as? String) ?: UUID.randomUUID().toString(),
                        text = (m["text"] as? String) ?: "",
                        done = (m["done"] as? Boolean) ?: false,
                    )
                }
            }
            val members = (doc.get("members") as? List<*>)?.filterIsInstance<String>() ?: emptyList()
            val ringFor = (doc.get("ringFor") as? List<*>)?.filterIsInstance<String>()
            return Memo(
                id = doc.id,
                ownerUid = doc.getString("ownerUid") ?: "",
                ownerEmail = doc.getString("ownerEmail") ?: "",
                members = members,
                type = doc.getString("type") ?: TYPE_NOTE,
                title = doc.getString("title") ?: "",
                text = doc.getString("text") ?: "",
                items = items,
                color = doc.getString("color") ?: "default",
                reminderAt = doc.getLong("reminderAt"),
                repeat = RepeatRule.fromMap(doc.get("repeat") as? Map<*, *>),
                ringFor = ringFor,
                snoozeMinutes = (doc.getLong("snoozeMinutes") ?: DEFAULT_SNOOZE.toLong()).toInt(),
                createdAt = doc.getLong("createdAt") ?: 0L,
                updatedAt = doc.getLong("updatedAt") ?: 0L,
                deletedAt = doc.getLong("deletedAt"),
                archivedAt = doc.getLong("archivedAt"),
            )
        }
    }
}
