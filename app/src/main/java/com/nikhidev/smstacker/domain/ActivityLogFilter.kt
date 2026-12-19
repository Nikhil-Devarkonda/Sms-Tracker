package com.nikhidev.smstacker.domain

import com.nikhidev.smstacker.data.ActivityLogEntry
import com.nikhidev.smstacker.data.LogCategory
import com.nikhidev.smstacker.data.LogSeverity
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class ActivityLogKpis(
    val total: Int = 0,
    val triggers: Int = 0,
    val sms: Int = 0,
    val alerts: Int = 0
)

data class ActivityLogGroup(
    val label: String,
    val entries: List<ActivityLogEntry>
)

object ActivityLogFilter {

    fun filter(
        entries: List<ActivityLogEntry>,
        query: String,
        category: LogCategory?,
        severity: LogSeverity?
    ): List<ActivityLogEntry> {
        val normalizedQuery = query.trim().lowercase(Locale.ROOT)
        return entries.filter { entry ->
            if (category != null && entry.category != category) return@filter false
            if (severity != null && entry.severity != severity) return@filter false
            if (normalizedQuery.isEmpty()) return@filter true

            val haystack = listOfNotNull(
                entry.title,
                entry.summary,
                entry.phoneNumber,
                entry.messageText,
                entry.oldValue,
                entry.newValue,
                entry.triggerSource,
                entry.outcome,
                entry.deviceContext,
                entry.eventType
            ).joinToString(" ").lowercase(Locale.ROOT)
            haystack.contains(normalizedQuery)
        }
    }

    fun computeKpis(entries: List<ActivityLogEntry>): ActivityLogKpis {
        return ActivityLogKpis(
            total = entries.size,
            triggers = entries.count { it.category == LogCategory.TRIGGER },
            sms = entries.count { it.category == LogCategory.SMS_IN || it.category == LogCategory.SMS_OUT },
            alerts = entries.count { it.severity == LogSeverity.ALERT }
        )
    }

    fun groupByDate(
        entries: List<ActivityLogEntry>,
        nowMs: Long = System.currentTimeMillis(),
        locale: Locale = Locale.US
    ): List<ActivityLogGroup> {
        if (entries.isEmpty()) return emptyList()

        val sorted = entries.sortedWith(
            compareByDescending<ActivityLogEntry> { it.timestampMs }.thenByDescending { it.id }
        )

        val todayStart = startOfDayMs(nowMs)
        val yesterdayStart = startOfDayMs(nowMs - ActivityLogRetentionPolicy.MILLIS_PER_DAY)
        val dateFormat = SimpleDateFormat("MMM dd, yyyy", locale)

        val groups = LinkedHashMap<String, MutableList<ActivityLogEntry>>()
        for (entry in sorted) {
            val label = when {
                entry.timestampMs >= todayStart -> "Today"
                entry.timestampMs >= yesterdayStart -> "Yesterday"
                else -> dateFormat.format(Date(entry.timestampMs))
            }
            groups.getOrPut(label) { mutableListOf() }.add(entry)
        }
        return groups.map { (label, list) -> ActivityLogGroup(label = label, entries = list) }
    }

    private fun startOfDayMs(timestampMs: Long): Long {
        val cal = Calendar.getInstance()
        cal.timeInMillis = timestampMs
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }
}
