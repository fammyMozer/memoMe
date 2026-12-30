package com.memome.app.ui

import android.app.DatePickerDialog
import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.memome.app.R
import com.memome.app.model.RepeatRule
import java.text.DateFormat
import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Calendar
import java.util.Date
import java.util.Locale

/** Days of the week in Israeli order, Sunday first. */
val WEEK_ORDER: List<DayOfWeek> = listOf(
    DayOfWeek.SUNDAY,
    DayOfWeek.MONDAY,
    DayOfWeek.TUESDAY,
    DayOfWeek.WEDNESDAY,
    DayOfWeek.THURSDAY,
    DayOfWeek.FRIDAY,
    DayOfWeek.SATURDAY,
)

/** Shows the calendar and returns the chosen date. */
fun pickDate(context: Context, initial: LocalDate, onPicked: (LocalDate) -> Unit) {
    DatePickerDialog(
        context,
        { _, year, month, day -> onPicked(LocalDate.of(year, month + 1, day)) },
        initial.year,
        initial.monthValue - 1,
        initial.dayOfMonth,
    ).show()
}

/** Suggested time for a new reminder: today at the default time, or tomorrow if it already passed. */
fun defaultReminderTime(hour: Int, minute: Int): Long {
    val c = Calendar.getInstance()
    c.set(Calendar.HOUR_OF_DAY, hour)
    c.set(Calendar.MINUTE, minute)
    c.set(Calendar.SECOND, 0)
    c.set(Calendar.MILLISECOND, 0)
    if (c.timeInMillis <= System.currentTimeMillis() + 60_000L) c.add(Calendar.DAY_OF_YEAR, 1)
    return c.timeInMillis
}

fun formatDateTime(millis: Long): String =
    DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(millis))

fun twoDigits(n: Int): String = String.format(Locale.US, "%02d", n)

fun dayName(day: DayOfWeek, short: Boolean): String =
    day.getDisplayName(if (short) TextStyle.NARROW else TextStyle.SHORT, Locale.getDefault())

@Composable
fun durationLabel(minutes: Int): String =
    if (minutes >= 60 && minutes % 60 == 0) {
        stringResource(R.string.hours_fmt, minutes / 60)
    } else {
        stringResource(R.string.minutes_fmt, minutes)
    }

/** Human text for a repeat rule, for example "Every 2 weeks · Sun, Thu". */
@Composable
fun repeatSummary(rule: RepeatRule): String {
    val n = rule.interval
    val base = when (rule.freq) {
        RepeatRule.DAILY ->
            if (n == 1) stringResource(R.string.repeat_daily) else stringResource(R.string.every_n_days, n)
        RepeatRule.WEEKLY ->
            if (n == 1) stringResource(R.string.repeat_weekly) else stringResource(R.string.every_n_weeks, n)
        RepeatRule.MONTHLY ->
            if (n == 1) stringResource(R.string.repeat_monthly) else stringResource(R.string.every_n_months, n)
        RepeatRule.YEARLY ->
            if (n == 1) stringResource(R.string.repeat_yearly) else stringResource(R.string.every_n_years, n)
        else -> ""
    }
    if (rule.freq == RepeatRule.WEEKLY) {
        val wanted = rule.weekDays()
        val names = WEEK_ORDER.filter { it.value in wanted }.joinToString(", ") { dayName(it, short = false) }
        return "$base · $names" + untilText(rule)
    }
    return base + untilText(rule)
}

@Composable
private fun untilText(rule: RepeatRule): String {
    val times = rule.count
    if (times != null) return " · " + stringResource(R.string.times_short, times)
    val end = rule.endDate() ?: return ""
    return " · " + stringResource(R.string.until_short, end.format(DateTimeFormatter.ofPattern("d.M.yyyy")))
}

/** "Today 08:00", "Tomorrow 08:00", "Thursday 08:00" or "29.11 08:00". Always 24-hour. */
@Composable
fun friendlyTime(millis: Long): String {
    val zone = ZoneId.systemDefault()
    val dateTime = Instant.ofEpochMilli(millis).atZone(zone)
    val date = dateTime.toLocalDate()
    val time = dateTime.format(DateTimeFormatter.ofPattern("HH:mm"))
    return friendlyDay(date) + " " + time
}

/** "Today", "Tomorrow", a weekday name, or a short date. */
@Composable
fun friendlyDay(date: LocalDate): String {
    val today = LocalDate.now(ZoneId.systemDefault())
    val days = ChronoUnit.DAYS.between(today, date)
    return when {
        days == 0L -> stringResource(R.string.today)
        days == 1L -> stringResource(R.string.tomorrow)
        days == -1L -> stringResource(R.string.yesterday)
        days in 2L..6L -> date.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.getDefault())
        date.year == today.year -> date.format(DateTimeFormatter.ofPattern("d.M"))
        else -> date.format(DateTimeFormatter.ofPattern("d.M.yy"))
    }
}

/**
 * Two-letter initials for the round avatars.
 * Uses the person's name when known ("Ruth Mozer" -> "RM"), otherwise the email ("ruth.mozer@..." -> "RM").
 */
fun initialsOf(name: String?, email: String): String {
    val source = name?.trim().takeUnless { it.isNullOrBlank() } ?: email.substringBefore("@")
    val parts = source.split(' ', '.', '_', '-').filter { it.isNotBlank() && it.first().isLetter() }
    val result = when {
        parts.size >= 2 -> "" + parts[0].first() + parts[1].first()
        parts.size == 1 -> parts[0].take(2)
        else -> source.take(2)
    }
    return result.uppercase().ifBlank { "?" }
}

fun initialOf(email: String): String = initialsOf(null, email)
