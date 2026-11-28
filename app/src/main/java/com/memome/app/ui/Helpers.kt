package com.memome.app.ui

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.memome.app.R
import java.text.DateFormat
import java.util.Calendar
import java.util.Date

/** Asks for a date, then a time, and returns the chosen moment in milliseconds. */
fun pickDateTime(context: Context, initial: Long, onPicked: (Long) -> Unit) {
    val start = Calendar.getInstance()
    start.timeInMillis = initial
    DatePickerDialog(
        context,
        { _, year, month, day ->
            TimePickerDialog(
                context,
                { _, hour, minute ->
                    val c = Calendar.getInstance()
                    c.set(year, month, day, hour, minute, 0)
                    c.set(Calendar.MILLISECOND, 0)
                    onPicked(c.timeInMillis)
                },
                start.get(Calendar.HOUR_OF_DAY),
                start.get(Calendar.MINUTE),
                android.text.format.DateFormat.is24HourFormat(context),
            ).show()
        },
        start.get(Calendar.YEAR),
        start.get(Calendar.MONTH),
        start.get(Calendar.DAY_OF_MONTH),
    ).show()
}

/** Next round hour, used as the suggested reminder time. */
fun defaultReminderTime(): Long {
    val c = Calendar.getInstance()
    c.add(Calendar.HOUR_OF_DAY, 1)
    c.set(Calendar.MINUTE, 0)
    c.set(Calendar.SECOND, 0)
    c.set(Calendar.MILLISECOND, 0)
    return c.timeInMillis
}

fun formatDateTime(millis: Long): String =
    DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(millis))

@Composable
fun durationLabel(minutes: Int): String =
    if (minutes >= 60 && minutes % 60 == 0) {
        stringResource(R.string.hours_fmt, minutes / 60)
    } else {
        stringResource(R.string.minutes_fmt, minutes)
    }
