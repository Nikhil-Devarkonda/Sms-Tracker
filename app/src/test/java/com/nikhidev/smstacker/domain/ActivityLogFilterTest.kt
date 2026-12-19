package com.nikhidev.smstacker.domain

import com.nikhidev.smstacker.data.ActivityLogEntry
import com.nikhidev.smstacker.data.LogCategory
import com.nikhidev.smstacker.data.LogSeverity
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Calendar

class ActivityLogFilterTest {

    private val now = Calendar.getInstance().apply {
        set(2026, Calendar.DECEMBER, 19, 15, 0, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    private val sample = listOf(
        ActivityLogEntry(
            id = 1,
            timestampMs = now,
            category = LogCategory.SIM_GUARD,
            severity = LogSeverity.ALERT,
            eventType = "SIM_REMOVED_CONFIRMED",
            title = "SIM Card Removed",
            summary = "Slot 0 absent",
            triggerSource = "SIM_REMOVAL",
            outcome = "SUCCESS"
        ),
        ActivityLogEntry(
            id = 2,
            timestampMs = now - ActivityLogRetentionPolicy.MILLIS_PER_DAY,
            category = LogCategory.SMS_IN,
            severity = LogSeverity.WARNING,
            eventType = "SMS_RECEIVED_SKIPPED",
            title = "SMS Command Skipped",
            summary = "sms#silent disabled",
            phoneNumber = "+919876543210",
            messageText = "sms#silent",
            outcome = "SKIPPED_DISABLED"
        ),
        ActivityLogEntry(
            id = 3,
            timestampMs = now - 3L * ActivityLogRetentionPolicy.MILLIS_PER_DAY,
            category = LogCategory.SMS_OUT,
            severity = LogSeverity.INFO,
            eventType = "SMS_SENT",
            title = "Location SMS Reply Sent",
            summary = "Maps URL delivered",
            phoneNumber = "+919811122233",
            outcome = "SENT"
        ),
        ActivityLogEntry(
            id = 4,
            timestampMs = now - 500L,
            category = LogCategory.TRIGGER,
            severity = LogSeverity.ALERT,
            eventType = "ALARM_STARTED",
            title = "Alarm Started",
            summary = "Playing Siren",
            outcome = "SUCCESS"
        )
    )

    @Test
    fun `filters by category, severity, and search query`() {
        assertEquals(
            listOf(2L),
            ActivityLogFilter.filter(sample, "9876543210", null, null).map { it.id }
        )
        assertEquals(
            listOf(1L),
            ActivityLogFilter.filter(sample, "", LogCategory.SIM_GUARD, LogSeverity.ALERT).map { it.id }
        )
        assertEquals(
            listOf(2L),
            ActivityLogFilter.filter(sample, "SKIPPED_DISABLED", null, null).map { it.id }
        )
    }

    @Test
    fun `computes KPI counts accurately`() {
        val kpis = ActivityLogFilter.computeKpis(sample)
        assertEquals(4, kpis.total)
        assertEquals(1, kpis.triggers)
        assertEquals(2, kpis.sms)
        assertEquals(2, kpis.alerts)
    }

    @Test
    fun `groups entries into Today, Yesterday, and formatted older dates`() {
        val groups = ActivityLogFilter.groupByDate(sample, nowMs = now)
        assertEquals(listOf("Today", "Yesterday", "Dec 16, 2026"), groups.map { it.label })
        assertEquals(2, groups[0].entries.size)
        assertEquals(1, groups[1].entries.size)
        assertEquals(1, groups[2].entries.size)
    }
}
