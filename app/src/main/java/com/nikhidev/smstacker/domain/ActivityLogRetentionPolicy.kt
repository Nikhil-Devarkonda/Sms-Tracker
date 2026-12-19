package com.nikhidev.smstacker.domain

import com.nikhidev.smstacker.data.ActivityLogEntry

object ActivityLogRetentionPolicy {
    const val MAX_ENTRIES: Int = 5_000
    const val MAX_AGE_DAYS: Long = 90L
    const val MILLIS_PER_DAY: Long = 24L * 60L * 60L * 1000L
    const val MAX_AGE_MS: Long = MAX_AGE_DAYS * MILLIS_PER_DAY

    fun cutoffTimestampMs(nowMs: Long): Long = nowMs - MAX_AGE_MS

    fun retain(entries: List<ActivityLogEntry>, nowMs: Long): List<ActivityLogEntry> {
        val cutoffMs = cutoffTimestampMs(nowMs)
        return entries
            .filter { it.timestampMs >= cutoffMs }
            .sortedWith(compareByDescending<ActivityLogEntry> { it.timestampMs }.thenByDescending { it.id })
            .take(MAX_ENTRIES)
    }
}
