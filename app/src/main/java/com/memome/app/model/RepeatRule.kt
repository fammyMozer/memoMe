package com.memome.app.model

import org.json.JSONArray
import org.json.JSONObject
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

/**
 * How a reminder repeats.
 * [anchor] is the first occurrence (start date + time of day).
 * [interval] is "every N" days / weeks / months / years.
 * [days] is used for weekly rules: DayOfWeek values, Monday = 1 ... Sunday = 7.
 * [until] is the last moment the reminder may ring (end of the chosen end date), or null for no end.
 * [count] ends the reminder after that many times, or null for no limit.
 */
data class RepeatRule(
    val freq: String,
    val interval: Int = 1,
    val days: List<Int> = emptyList(),
    val anchor: Long,
    val until: Long? = null,
    val count: Int? = null,
) {
    private fun zone(): ZoneId = ZoneId.systemDefault()

    fun startDate(): LocalDate = Instant.ofEpochMilli(anchor).atZone(zone()).toLocalDate()

    /** Weekly days to use; when none were chosen, the weekday of the start date. */
    fun weekDays(): Set<Int> =
        if (days.isEmpty()) setOf(startDate().dayOfWeek.value) else days.toSet()

    /** The end date, or null when the reminder repeats with no end. */
    fun endDate(): LocalDate? = until?.let { Instant.ofEpochMilli(it).atZone(zone()).toLocalDate() }

    /** The first occurrence strictly after [after], or null when there is none (or the end date has passed). */
    fun nextAfter(after: Long): Long? {
        val t = nextIgnoringEnd(after) ?: return null
        val end = until
        if (end != null && t > end) return null
        val last = lastByCount()
        if (last != null && t > last) return null
        return t
    }

    /** The time of the last ring when the reminder ends after [count] times. */
    fun lastByCount(): Long? {
        val n = count ?: return null
        var t = anchor - 1
        repeat(n.coerceIn(1, 999)) {
            t = nextIgnoringEnd(t) ?: return null
        }
        return t
    }

    private fun nextIgnoringEnd(after: Long): Long? {
        val zone = zone()
        val start = Instant.ofEpochMilli(anchor).atZone(zone).toLocalDateTime()
        val time = start.toLocalTime()
        val startDate = start.toLocalDate()
        val afterDate = Instant.ofEpochMilli(after).atZone(zone).toLocalDate()
        val n = interval.coerceAtLeast(1).toLong()

        fun at(d: LocalDate): Long = d.atTime(time).atZone(zone).toInstant().toEpochMilli()

        when (freq) {
            DAILY -> {
                var k = if (afterDate.isAfter(startDate)) ChronoUnit.DAYS.between(startDate, afterDate) / n else 0L
                repeat(4) {
                    val t = at(startDate.plusDays(k * n))
                    if (t > after) return t
                    k++
                }
            }
            WEEKLY -> {
                val wanted = weekDays()
                val startWeek = startDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.SUNDAY))
                var d = if (afterDate.isAfter(startDate)) afterDate else startDate
                repeat((7 * n + 8).toInt()) {
                    val weekIndex = ChronoUnit.DAYS.between(startWeek, d) / 7
                    if (weekIndex % n == 0L && d.dayOfWeek.value in wanted) {
                        val t = at(d)
                        if (t > after && t >= anchor) return t
                    }
                    d = d.plusDays(1)
                }
            }
            MONTHLY -> {
                val startMonth = YearMonth.from(startDate)
                val afterMonth = YearMonth.from(afterDate)
                var k = if (afterMonth.isAfter(startMonth)) ChronoUnit.MONTHS.between(startMonth, afterMonth) / n else 0L
                repeat(4) {
                    val ym = startMonth.plusMonths(k * n)
                    val day = minOf(startDate.dayOfMonth, ym.lengthOfMonth())
                    val t = at(ym.atDay(day))
                    if (t > after) return t
                    k++
                }
            }
            YEARLY -> {
                var k = if (afterDate.year > startDate.year) ((afterDate.year - startDate.year) / n) else 0L
                repeat(4) {
                    val t = at(startDate.plusYears(k * n))
                    if (t > after) return t
                    k++
                }
            }
        }
        return null
    }

    fun toMap(): Map<String, Any> {
        val m = mutableMapOf<String, Any>(
            "freq" to freq,
            "interval" to interval,
            "days" to days,
            "anchor" to anchor,
        )
        val end = until
        if (end != null) m["until"] = end
        val c = count
        if (c != null) m["count"] = c
        return m
    }

    fun toJson(): JSONObject {
        val o = JSONObject()
        o.put("freq", freq)
        o.put("interval", interval)
        o.put("days", JSONArray(days))
        o.put("anchor", anchor)
        val end = until
        if (end != null) o.put("until", end)
        val c = count
        if (c != null) o.put("count", c)
        return o
    }

    companion object {
        const val DAILY = "daily"
        const val WEEKLY = "weekly"
        const val MONTHLY = "monthly"
        const val YEARLY = "yearly"

        fun fromMap(m: Map<*, *>?): RepeatRule? {
            if (m == null) return null
            val freq = (m["freq"] as? String) ?: return null
            val anchor = (m["anchor"] as? Number)?.toLong() ?: return null
            val interval = ((m["interval"] as? Number)?.toInt() ?: 1).coerceAtLeast(1)
            val days = (m["days"] as? List<*>)?.mapNotNull { (it as? Number)?.toInt() } ?: emptyList()
            val until = (m["until"] as? Number)?.toLong()
            val count = (m["count"] as? Number)?.toInt()?.takeIf { it > 0 }
            return RepeatRule(freq, interval, days, anchor, until, count)
        }

        fun fromJson(o: JSONObject?): RepeatRule? {
            if (o == null) return null
            return try {
                val arr = o.optJSONArray("days")
                val days = ArrayList<Int>()
                if (arr != null) {
                    for (i in 0 until arr.length()) days.add(arr.getInt(i))
                }
                RepeatRule(
                    freq = o.getString("freq"),
                    interval = o.optInt("interval", 1).coerceAtLeast(1),
                    days = days,
                    anchor = o.getLong("anchor"),
                    until = if (o.has("until")) o.getLong("until") else null,
                    count = if (o.has("count")) o.getInt("count").takeIf { it > 0 } else null,
                )
            } catch (e: Exception) {
                null
            }
        }
    }
}
