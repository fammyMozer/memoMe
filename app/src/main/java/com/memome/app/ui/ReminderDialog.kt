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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.memome.app.R
import com.memome.app.model.RepeatRule
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

private const val FREQ_NONE = "none"
private val QUICK_TIMES = listOf(7 to 0, 8 to 0, 12 to 0, 16 to 0, 18 to 0, 20 to 0, 21 to 0)

/** A rounded "pill" chip used across the reminder sheet. */
@Composable
fun Pill(text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val bg = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerLowest
    val fg = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(bg)
            .border(1.dp, if (selected) Color.Transparent else MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(50))
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = fg, fontSize = 14.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal)
    }
}

/**
 * Bottom sheet for picking a date, a 24-hour time and (optionally) a repeat rule.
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
    val start = Instant.ofEpochMilli(initialRepeat?.anchor ?: initialTime).atZone(zone).toLocalDateTime()
    val today = LocalDate.now(zone)

    var date by remember { mutableStateOf(start.toLocalDate()) }
    var hour by remember { mutableStateOf(start.hour) }
    var minute by remember { mutableStateOf(start.minute - start.minute % 5) }
    var freq by remember { mutableStateOf(initialRepeat?.freq ?: FREQ_NONE) }
    var interval by remember { mutableStateOf(initialRepeat?.interval ?: 1) }
    var days by remember { mutableStateOf(initialRepeat?.weekDays() ?: setOf(start.dayOfWeek.value)) }
    var endDate by remember { mutableStateOf(initialRepeat?.endDate()) }
    var endCount by remember { mutableStateOf(initialRepeat?.count) }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    fun anchorMillis(): Long =
        date.atTime(LocalTime.of(hour, minute)).atZone(zone).toInstant().toEpochMilli()

    /** The last moment of the end date. */
    fun untilMillis(): Long? = endDate?.let {
        val end = if (it.isBefore(date)) date else it
        end.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli() - 1
    }

    fun buildRule(): RepeatRule? {
        if (freq == FREQ_NONE) return null
        return RepeatRule(
            freq = freq,
            interval = interval,
            days = if (freq == RepeatRule.WEEKLY) days.sorted() else emptyList(),
            anchor = anchorMillis(),
            until = if (endCount == null) untilMillis() else null,
            count = endCount,
        )
    }

    fun changeDate(picked: LocalDate) {
        if (freq == RepeatRule.WEEKLY && days == setOf(date.dayOfWeek.value)) {
            days = setOf(picked.dayOfWeek.value)
        }
        date = picked
        val end = endDate
        if (end != null && end.isBefore(picked)) endDate = picked
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.background,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding(),
        ) {
            // Header: chosen day in words (or the weekly pattern)
            val weeklyRule = if (freq == RepeatRule.WEEKLY) buildRule() else null
            Text(
                text = if (weeklyRule != null) {
                    repeatSummary(weeklyRule)
                } else {
                    friendlyDay(date) + " · " + date.format(DateTimeFormatter.ofPattern("d.M.yyyy"))
                },
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(4.dp))

            TimeWheels(hour = hour, minute = minute, onHour = { hour = it }, onMinute = { minute = it })

            Spacer(Modifier.height(6.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState()),
            ) {
                for ((h, m) in QUICK_TIMES) {
                    Pill(
                        text = twoDigits(h) + ":" + twoDigits(m),
                        selected = hour == h && minute == m,
                        onClick = {
                            hour = h
                            minute = m
                        },
                    )
                }
            }

            // Date (for repeating reminders: the start date)
            run {
            Spacer(Modifier.height(10.dp))
            SectionLabel(stringResource(if (freq == FREQ_NONE) R.string.date_label else R.string.start_date_label))
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.horizontalScroll(rememberScrollState()),
            ) {
                for (offset in 0L..6L) {
                    val d = today.plusDays(offset)
                    val label = when (offset) {
                        0L -> stringResource(R.string.today)
                        1L -> stringResource(R.string.tomorrow)
                        else -> d.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault())
                    }
                    Pill(text = label, selected = date == d, onClick = { changeDate(d) })
                }
                val outside = date.isBefore(today) || date.isAfter(today.plusDays(6))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(if (outside) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerLowest)
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(50))
                        .clickable { pickDate(ctx, date) { changeDate(it) } }
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Filled.DateRange,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = if (outside) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            if (outside) date.format(DateTimeFormatter.ofPattern("d.M")) else stringResource(R.string.pick_date),
                            fontSize = 14.sp,
                            color = if (outside) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }

            }

            // Repeat
            if (allowRepeat) {
                Spacer(Modifier.height(10.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainer)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.repeat_label), fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.height(10.dp))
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
                            Pill(
                                text = stringResource(label),
                                selected = freq == value,
                                onClick = {
                                    freq = value
                                    if (value == RepeatRule.WEEKLY && days.isEmpty()) days = setOf(date.dayOfWeek.value)
                                },
                            )
                        }
                    }

                    if (freq != FREQ_NONE) {
                        Spacer(Modifier.height(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(stringResource(R.string.every_label), fontSize = 16.sp)
                            Spacer(Modifier.width(8.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(MaterialTheme.colorScheme.surfaceContainerLowest),
                            ) {
                                StepButton("−") { if (interval > 1) interval-- }
                                Text(
                                    interval.toString(),
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.width(30.dp),
                                )
                                StepButton("+") { if (interval < 99) interval++ }
                            }
                            Spacer(Modifier.width(8.dp))
                            Text(unitLabel(freq, interval), fontSize = 16.sp)
                        }

                        if (freq == RepeatRule.WEEKLY) {
                            Spacer(Modifier.height(8.dp))
                            Row(
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                for (day in WEEK_ORDER) {
                                    val selected = day.value in days
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (selected) MaterialTheme.colorScheme.primary
                                                else MaterialTheme.colorScheme.surfaceContainerLowest,
                                            )
                                            .clickable {
                                                val updated = if (selected) days - day.value else days + day.value
                                                if (updated.isNotEmpty()) days = updated
                                            },
                                    ) {
                                        Text(
                                            dayName(day, short = true),
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp,
                                            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                        )
                                    }
                                }
                            }
                        }

                        // End date
                        Spacer(Modifier.height(8.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                        ) {
                            Text(stringResource(R.string.end_label), fontSize = 16.sp)
                            Pill(
                                text = stringResource(R.string.no_end),
                                selected = endDate == null && endCount == null,
                                onClick = {
                                    endDate = null
                                    endCount = null
                                },
                            )
                            val end = endDate
                            Pill(
                                text = if (end != null && endCount == null) {
                                    stringResource(R.string.until_short, end.format(DateTimeFormatter.ofPattern("d.M.yyyy")))
                                } else {
                                    stringResource(R.string.pick_end_date)
                                },
                                selected = end != null && endCount == null,
                                onClick = {
                                    val suggest = end ?: date.plusMonths(3)
                                    pickDate(ctx, suggest) { picked ->
                                        endDate = if (picked.isBefore(date)) date else picked
                                        endCount = null
                                    }
                                },
                            )
                            Pill(
                                text = stringResource(R.string.after_times),
                                selected = endCount != null,
                                onClick = { if (endCount == null) endCount = 7 },
                            )
                        }
                        val times = endCount
                        if (times != null) {
                            Spacer(Modifier.height(10.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .background(MaterialTheme.colorScheme.surfaceContainerLowest),
                                ) {
                                    StepButton("−") { if (times > 1) endCount = times - 1 }
                                    Text(
                                        times.toString(),
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.Bold,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.width(36.dp),
                                    )
                                    StepButton("+") { if (times < 999) endCount = times + 1 }
                                }
                                Spacer(Modifier.width(8.dp))
                                Text(stringResource(R.string.times_unit), fontSize = 16.sp)
                            }
                        }

                        val preview = buildRule()
                        if (preview != null) {
                            Spacer(Modifier.height(12.dp))
                            Text(
                                repeatSummary(preview) + " · " +
                                    stringResource(R.string.starting_short, date.format(DateTimeFormatter.ofPattern("d.M.yyyy"))),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 14.sp,
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            Button(
                onClick = {
                    val anchor = anchorMillis()
                    val rule = buildRule()
                    if (rule == null) {
                        onConfirm(anchor, null)
                    } else {
                        val first = rule.nextAfter(maxOf(System.currentTimeMillis(), anchor - 1)) ?: anchor
                        onConfirm(first, rule)
                    }
                },
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
            ) {
                Text(stringResource(R.string.save), fontSize = 17.sp, fontWeight = FontWeight.Bold)
            }
            if (onRemove != null) {
                TextButton(onClick = onRemove, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.remove_reminder), color = MaterialTheme.colorScheme.error)
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
fun SectionLabel(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(bottom = 8.dp),
    )
}

@Composable
private fun StepButton(symbol: String, onClick: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(32.dp)
            .clip(CircleShape)
            .clickable { onClick() },
    ) {
        Text(symbol, fontSize = 20.sp, fontWeight = FontWeight.Bold)
    }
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
