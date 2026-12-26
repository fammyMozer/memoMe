package com.memome.app.alarm

import android.content.Context
import com.memome.app.model.RepeatRule
import org.json.JSONObject

/**
 * One alarm slot on this phone.
 * Each memo can have two slots:
 *  - the scheduled slot (key = memoId): the next time the reminder should ring;
 *  - the active slot (key = memoId#active): a reminder that rang and may be snoozed.
 * [sourceAt] is the reminder time saved in the memo that this slot belongs to.
 */
data class AlarmEntry(
    val key: String,
    val memoId: String,
    val time: Long,
    val sourceAt: Long,
    val title: String,
    val body: String,
    val snoozeMinutes: Int,
    val repeat: RepeatRule? = null,
    /** A one-time task: "Done" moves it to the archive. */
    val task: Boolean = false,
) {
    fun toJson(): String {
        val o = JSONObject()
        o.put("key", key)
        o.put("memoId", memoId)
        o.put("time", time)
        o.put("sourceAt", sourceAt)
        o.put("title", title)
        o.put("body", body)
        o.put("snooze", snoozeMinutes)
        val r = repeat
        if (r != null) o.put("repeat", r.toJson())
        o.put("task", task)
        return o.toString()
    }

    companion object {
        fun fromJson(s: String?): AlarmEntry? {
            if (s == null) return null
            return try {
                val o = JSONObject(s)
                val memoId = o.getString("memoId")
                AlarmEntry(
                    key = o.optString("key", memoId),
                    memoId = memoId,
                    time = o.getLong("time"),
                    sourceAt = o.getLong("sourceAt"),
                    title = o.optString("title", ""),
                    body = o.optString("body", ""),
                    snoozeMinutes = o.optInt("snooze", 10),
                    repeat = RepeatRule.fromJson(o.optJSONObject("repeat")),
                    task = o.optBoolean("task", false),
                )
            } catch (e: Exception) {
                null
            }
        }
    }
}

/** Keeps the alarm slots on the phone, so they survive restarts without internet. */
object AlarmStore {
    private const val PREFS = "memome_alarms"

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun all(ctx: Context): Map<String, AlarmEntry> {
        val result = HashMap<String, AlarmEntry>()
        for ((key, value) in prefs(ctx).all) {
            val entry = AlarmEntry.fromJson(value as? String)
            if (entry != null) result[key] = entry
        }
        return result
    }

    fun get(ctx: Context, key: String): AlarmEntry? =
        AlarmEntry.fromJson(prefs(ctx).getString(key, null))

    fun put(ctx: Context, entry: AlarmEntry) {
        prefs(ctx).edit().putString(entry.key, entry.toJson()).commit()
    }

    fun remove(ctx: Context, key: String) {
        prefs(ctx).edit().remove(key).commit()
    }
}
