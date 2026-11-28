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
    val members: List<String> = emptyList(),
    val type: String = TYPE_NOTE,
    val title: String = "",
    val text: String = "",
    val items: List<ChecklistItem> = emptyList(),
    val reminderAt: Long? = null,
    val repeat: RepeatRule? = null,
    val snoozeMinutes: Int = DEFAULT_SNOOZE,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
) {
    val isList: Boolean
        get() = type == TYPE_LIST

    fun isBlank(): Boolean =
        title.isBlank() && text.isBlank() && items.all { it.text.isBlank() }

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
        map["members"] = members
        map["type"] = type
        map["title"] = title
        map["text"] = text
        map["items"] = items.map { mapOf("id" to it.id, "text" to it.text, "done" to it.done) }
        map["reminderAt"] = reminderAt
        map["repeat"] = repeat?.toMap()
        map["snoozeMinutes"] = snoozeMinutes
        map["createdAt"] = createdAt
        map["updatedAt"] = updatedAt
        return map
    }

    companion object {
        const val TYPE_NOTE = "note"
        const val TYPE_LIST = "list"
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
            return Memo(
                id = doc.id,
                ownerUid = doc.getString("ownerUid") ?: "",
                members = members,
                type = doc.getString("type") ?: TYPE_NOTE,
                title = doc.getString("title") ?: "",
                text = doc.getString("text") ?: "",
                items = items,
                reminderAt = doc.getLong("reminderAt"),
                repeat = RepeatRule.fromMap(doc.get("repeat") as? Map<*, *>),
                snoozeMinutes = (doc.getLong("snoozeMinutes") ?: DEFAULT_SNOOZE.toLong()).toInt(),
                createdAt = doc.getLong("createdAt") ?: 0L,
                updatedAt = doc.getLong("updatedAt") ?: 0L,
            )
        }
    }
}
