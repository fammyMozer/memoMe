package com.memome.app.alarm

import android.content.Context
import org.json.JSONObject

/**
 * A reminder that is scheduled on this phone.
 * [time] is when it rings next (changes on snooze); [sourceAt] is the reminder time saved in the memo.
 */
data class AlarmEntry(
    val memoId: String,
    val time: Long,
    val sourceAt: Long,
    val title: String,
    val body: String,
    val snoozeMinutes: Int,
) {
    fun toJson(): String {
        val o = JSONObject()
        o.put("memoId", memoId)
        o.put("time", time)
        o.put("sourceAt", sourceAt)
        o.put("title", title)
        o.put("body", body)
        o.put("snooze", snoozeMinutes)
        return o.toString()
    }

    companion object {
        fun fromJson(s: String?): AlarmEntry? {
            if (s == null) return null
            return try {
                val o = JSONObject(s)
                AlarmEntry(
                    memoId = o.getString("memoId"),
                    time = o.getLong("time"),
                    sourceAt = o.getLong("sourceAt"),
                    title = o.optString("title", ""),
                    body = o.optString("body", ""),
                    snoozeMinutes = o.optInt("snooze", 10),
                )
            } catch (e: Exception) {
                null
            }
        }
    }
}

/** Keeps the scheduled reminders on the phone, so they survive restarts without internet. */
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

    fun get(ctx: Context, memoId: String): AlarmEntry? =
        AlarmEntry.fromJson(prefs(ctx).getString(memoId, null))

    fun put(ctx: Context, entry: AlarmEntry) {
        prefs(ctx).edit().putString(entry.memoId, entry.toJson()).commit()
    }

    fun remove(ctx: Context, memoId: String) {
        prefs(ctx).edit().remove(memoId).commit()
    }
}
