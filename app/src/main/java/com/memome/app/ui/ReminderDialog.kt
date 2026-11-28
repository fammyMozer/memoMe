@file:OptIn(ExperimentalMaterial3Api::class)

package com.memome.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.memome.app.R
import com.memome.app.model.RepeatRule
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

private const val FREQ_NONE = "none"
private val QUICK_TIMES = listOf(7 to 0, 8 to 0, 12 to 0, 16 to 0, 18 to 0, 20 to 0, 21 to 0)
private val QUICK_MINUTES = listOf(0, 15, 30, 45)

/**
 * Picks a date, a 24-hour time and (optionally) a repeat rule.
 * [onConfirm] gets the next ring time and the rule (null for a one-time reminder).
 */
@Composable
fun ReminderDialog(
    initialTime: Long,
    initialRepeat: RepeatRule?,
    allowRepeat: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (Long, RepeatRule?) -> Unit,
    onRemove: (() -> Unit)? = null,
) {
    val ctx = LocalContext.current
    val zone = ZoneId.systemDefault()
    val startDateTime = Instant.ofEpochMilli(initialRepeat?.anchor ?: initialTime).atZone(zone).toLocalDateTime()

    var date by remember { mutableStateOf(startDateTime.toLocalDate()) }
    var hourText by remember { mutableStateOf(twoDigits(startDateTime.hour)) }
    var minuteText by remember { mutableStateOf(twoDigits(startDateTime.minute)) }
    var freq by remember { mutableStateOf(initialRepeat?.freq ?: FREQ_NONE) }
    var interval by remember { mutableStateOf(initialRepeat?.interval ?: 1) }
    var days by remember { mutableStateOf(initialRepeat?.weekDays() ?: setOf(date.dayOfWeek.value)) }
    var showError by remember { mutableStateOf(false) }

    val hour = hourText.toIntOrNull()
    val minute = minuteText.toIntOrNull()
    val timeValid = hour != null && hour in 0..23 && minute != null && minute in 0..59

    fun buildRule(): RepeatRule? {
        if (freq == FREQ_NONE || !timeValid) return null
        val anchor = date.atTime(LocalTime.of(hour ?: 0, minute ?: 0)).atZone(zone).toInstant().toEpochMilli()
        return RepeatRule(
            freq = freq,
            interval = interval,
            days = if (freq == RepeatRule.WEEKLY) days.sorted() else emptyList(),
            anchor = anchor,
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.reminder_title)) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                // Date
                Text(
                    stringResource(if (freq == FREQ_NONE) R.string.date_label else R.string.start_date_label),
                    style = MaterialTheme.typography.labelLarge,
                )
                Spacer(Modifier.height(4.dp))
                OutlinedButton(
                    onClick = {
                        pickDate(ctx, date) { picked ->
                            if (freq == RepeatRule.WEEKLY && days == setOf(date.dayOfWeek.value)) {
                                days = setOf(picked.dayOfWeek.value)
                            }
                            date = picked
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL).withLocale(Locale.getDefault())))
                }

                // Time (always left-to-right: HH:MM)
                Spacer(Modifier.height(16.dp))
                Text(stringResource(R.string.time_label), style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(4.dp))
                TimeInputSection(
                    hourText = hourText,
                    minuteText = minuteText,
                    onHour = { hourText = it; showError = false },
                    onMinute = { minuteText = it; showError = false },
                )
                if (showError && !timeValid) {
                    Text(
                        stringResource(R.string.time_invalid),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }

                if (allowRepeat) {
                    // Repeat
                    Spacer(Modifier.height(16.dp))
                    Text(stringResource(R.string.repeat_label), style = MaterialTheme.typography.labelLarge)
                    Spacer(Modifier.height(4.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                    ) {
                        val options = listOf(
                            FREQ_NONE to R.string.repeat_none,
                            RepeatRule.DAILY to R.string.freq_day,
                            RepeatRule.WEEKLY to R.string.freq_week,
                            RepeatRule.MONTHLY to R.string.freq_month,
                            RepeatRule.YEARLY to R.string.freq_year,
                        )
                        for ((value, label) in options) {
                            FilterChip(
                                selected = freq == value,
                                onClick = {
                                    freq = value
                                    if (value == RepeatRule.WEEKLY && days.isEmpty()) {
                                        days = setOf(date.dayOfWeek.value)
                                    }
                                },
                                label = { Text(stringResource(label)) },
                            )
                        }
                    }

                    if (freq != FREQ_NONE) {
                        Spacer(Modifier.height(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(stringResource(R.string.every_label))
                            TextButton(onClick = { if (interval > 1) interval-- }) {
                                Text("−", fontSize = 22.sp)
                            }
                            Text(
                                interval.toString(),
                                style = MaterialTheme.typography.titleMedium,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.width(32.dp),
                            )
                            TextButton(onClick = { if (interval < 99) interval++ }) {
                                Text("+", fontSize = 22.sp)
                            }
                            Text(unitLabel(freq, interval))
                        }

                        if (freq == RepeatRule.WEEKLY) {
                            Spacer(Modifier.height(4.dp))
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                for (day in WEEK_ORDER) {
                                    val selected = day.value in days
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(36.dp)
                                            .background(
                                                if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                                                CircleShape,
                                            )
                                            .border(1.dp, MaterialTheme.colorScheme.primary, CircleShape)
                                            .clickable {
                                                val updated = if (selected) days - day.value else days + day.value
                                                if (updated.isNotEmpty()) days = updated
                                            },
                                    ) {
                                        Text(
                                            dayName(day, short = true),
                                            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary,
                                            style = TextStyle(fontWeight = FontWeight.Bold, fontSize = 13.sp),
                                        )
                                    }
                                }
                            }
                        }

                        val preview = buildRule()
                        if (preview != null) {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                repeatSummary(preview),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }

                if (onRemove != null) {
                    Spacer(Modifier.height(12.dp))
                    TextButton(onClick = onRemove) {
                        Text(stringResource(R.string.remove_reminder), color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (!timeValid) {
                        showError = true
                    } else {
                        val anchor = date.atTime(LocalTime.of(hour ?: 0, minute ?: 0))
                            .atZone(zone).toInstant().toEpochMilli()
                        val rule = buildRule()
                        if (rule == null) {
                            onConfirm(anchor, null)
                        } else {
                            val first = rule.nextAfter(maxOf(System.currentTimeMillis(), anchor - 1)) ?: anchor
                            onConfirm(first, rule)
                        }
                    }
                },
            ) { Text(stringResource(R.string.save)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        },
    )
}

/** HH:MM fields (24-hour) with quick-pick chips. Always laid out left-to-right. */
@Composable
fun TimeInputSection(
    hourText: String,
    minuteText: String,
    onHour: (String) -> Unit,
    onMinute: (String) -> Unit,
) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Column {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier.fillMaxWidth(),
            ) {
                TimeField(value = hourText, onChange = onHour)
                Text(
                    ":",
                    style = MaterialTheme.typography.headlineMedium,
                    modifier = Modifier.padding(horizontal = 8.dp),
                )
                TimeField(value = minuteText, onChange = onMinute)
            }
            Spacer(Modifier.height(8.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState()),
            ) {
                for ((h, m) in QUICK_TIMES) {
                    SuggestionChip(
                        onClick = {
                            onHour(twoDigits(h))
                            onMinute(twoDigits(m))
                        },
                        label = { Text(twoDigits(h) + ":" + twoDigits(m)) },
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for (m in QUICK_MINUTES) {
                    SuggestionChip(
                        onClick = { onMinute(twoDigits(m)) },
                        label = { Text(":" + twoDigits(m)) },
                    )
                }
            }
        }
    }
}

@Composable
private fun TimeField(value: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = { v -> onChange(v.filter { it.isDigit() }.take(2)) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        textStyle = MaterialTheme.typography.headlineMedium.copy(textAlign = TextAlign.Center),
        modifier = Modifier.width(88.dp),
    )
}

@Composable
private fun unitLabel(freq: String, n: Int): String {
    val one = n == 1
    return when (freq) {
        RepeatRule.DAILY -> stringResource(if (one) R.string.unit_day else R.string.unit_days)
        RepeatRule.WEEKLY -> stringResource(if (one) R.string.unit_week else R.string.unit_weeks)
        RepeatRule.MONTHLY -> stringResource(if (one) R.string.unit_month else R.string.unit_months)
        RepeatRule.YEARLY -> stringResource(if (one) R.string.unit_year else R.string.unit_years)
        else -> ""
    }
}
