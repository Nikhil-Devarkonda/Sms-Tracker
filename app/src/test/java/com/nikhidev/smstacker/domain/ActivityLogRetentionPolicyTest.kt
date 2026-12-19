package com.nikhidev.smstacker.domain

import com.nikhidev.smstacker.data.ActivityLogEntry
import com.nikhidev.smstacker.data.LogCategory
import com.nikhidev.smstacker.data.LogSeverity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ActivityLogRetentionPolicyTest {

    private fun entry(id: Long, timestampMs: Long) = ActivityLogEntry(
        id = id,
        timestampMs = timestampMs,
        category = LogCategory.SETTINGS,
        severity = LogSeverity.INFO,
        eventType = "TEST",
        title = "Event $id",
        summary = "Summary $id"
    )

    @Test
    fun `drops entries older than 90 days`() {
        val now = 200L * ActivityLogRetentionPolicy.MILLIS_PER_DAY
        val cutoff = ActivityLogRetentionPolicy.cutoffTimestampMs(now)

        val entries = listOf(
            entry(1, cutoff - 1L),
            entry(2, cutoff),
            entry(3, now)
        )

        val retained = ActivityLogRetentionPolicy.retain(entries, now)
        assertEquals(listOf(3L, 2L), retained.map { it.id })
    }

    @Test
    fun `caps retained entries at 5000 keeping newest`() {
        val now = 100L * ActivityLogRetentionPolicy.MILLIS_PER_DAY
        val entries = (1..5_050).map { idx ->
            entry(idx.toLong(), now - (5_050 - idx) * 1_000L)
        }

        val retained = ActivityLogRetentionPolicy.retain(entries, now)
        assertEquals(ActivityLogRetentionPolicy.MAX_ENTRIES, retained.size)
        assertEquals(5_050L, retained.first().id)
        assertEquals(51L, retained.last().id)
        assertTrue(retained.none { it.id <= 50L })
    }
}
