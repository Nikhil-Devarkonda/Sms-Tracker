package com.nikhidev.smstacker.data

import android.content.ContentValues
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.nikhidev.smstacker.domain.ActivityLogRetentionPolicy
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class SqliteActivityLogRepositoryTest {

    private lateinit var context: Context
    private lateinit var repository: SqliteActivityLogRepository

    @Before
    fun setUp() {
        SqliteActivityLogRepository.resetForTests()
        context = ApplicationProvider.getApplicationContext()
        repository = SqliteActivityLogRepository.getInstance(context)
        runBlocking { repository.clearAll() }
    }

    @After
    fun tearDown() {
        SqliteActivityLogRepository.resetForTests()
    }

    @Test
    fun insertsEntriesInNewestFirstOrderAndClearsAll() = runBlocking {
        val base = System.currentTimeMillis()
        repository.log(
            ActivityLogEntry(
                timestampMs = base - 10_000L,
                category = LogCategory.SETTINGS,
                severity = LogSeverity.INFO,
                eventType = LogEventTypes.SETTING_TOGGLED,
                title = "Older Toggle",
                summary = "Disabled → Enabled",
                oldValue = "Disabled",
                newValue = "Enabled"
            )
        )
        repository.log(
            ActivityLogEntry(
                timestampMs = base,
                category = LogCategory.SMS_IN,
                severity = LogSeverity.WARNING,
                eventType = LogEventTypes.SMS_RECEIVED_SKIPPED,
                title = "SMS Command Skipped",
                summary = "+919811122334 · sms#silent",
                phoneNumber = "+919811122334",
                messageText = "sms#silent",
                outcome = LogOutcomes.SKIPPED_DISABLED
            )
        )

        val entries = repository.logsFlow.first()
        assertEquals(2, entries.size)
        assertEquals(2, repository.count())
        assertEquals("SMS Command Skipped", entries[0].title)
        assertEquals("Older Toggle", entries[1].title)

        repository.clearAll()
        assertEquals(0, repository.count())
        assertTrue(repository.logsFlow.first().isEmpty())
    }

    @Test
    fun prunesEntriesOlderThan90DaysOnInsert() = runBlocking {
        val now = System.currentTimeMillis()
        val stale = now - ActivityLogRetentionPolicy.MAX_AGE_MS - 60_000L

        repository.log(
            ActivityLogEntry(
                timestampMs = stale,
                category = LogCategory.SETTINGS,
                severity = LogSeverity.INFO,
                eventType = LogEventTypes.SETTING_TOGGLED,
                title = "Stale Event",
                summary = "Should be pruned"
            )
        )
        repository.log(
            ActivityLogEntry(
                timestampMs = now,
                category = LogCategory.SETTINGS,
                severity = LogSeverity.INFO,
                eventType = LogEventTypes.SETTING_TOGGLED,
                title = "Fresh Event",
                summary = "Should remain"
            )
        )

        val entries = repository.logsFlow.first()
        assertEquals(1, entries.size)
        assertEquals("Fresh Event", entries[0].title)
    }

    @Test
    fun capsDatabaseAt5000EntriesOnInsert() = runBlocking {
        val now = System.currentTimeMillis()
        val helper = ActivityLogDbHelper(context)
        val db = helper.writableDatabase
        db.beginTransaction()
        try {
            for (i in 1..5_005) {
                val values = ContentValues().apply {
                    put(ActivityLogDbHelper.COL_TIMESTAMP_MS, now - (5_005 - i) * 10L)
                    put(ActivityLogDbHelper.COL_CATEGORY, LogCategory.SETTINGS.name)
                    put(ActivityLogDbHelper.COL_SEVERITY, LogSeverity.INFO.name)
                    put(ActivityLogDbHelper.COL_EVENT_TYPE, "BULK")
                    put(ActivityLogDbHelper.COL_TITLE, "Event $i")
                    put(ActivityLogDbHelper.COL_SUMMARY, "Summary $i")
                }
                db.insert(ActivityLogDbHelper.TABLE_LOGS, null, values)
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
            helper.close()
        }

        // Trigger pruning via repository.log(...)
        repository.log(
            ActivityLogEntry(
                timestampMs = now + 1_000L,
                category = LogCategory.TRIGGER,
                severity = LogSeverity.ALERT,
                eventType = LogEventTypes.ALARM_STARTED,
                title = "Newest Entry",
                summary = "Triggers cap"
            )
        )

        assertEquals(ActivityLogRetentionPolicy.MAX_ENTRIES, repository.count())
        val first = repository.logsFlow.first().first()
        assertEquals("Newest Entry", first.title)
    }

    @Test
    fun decodeMetadataHandlesValidAndMalformedJsonSafely() {
        val encoded = SqliteActivityLogRepository.encodeMetadata(
            "Length" to "10 / 20 chars",
            "Empty" to null,
            "Blank" to "   "
        )
        val decoded = SqliteActivityLogRepository.decodeMetadata(encoded)
        assertEquals(listOf("Length" to "10 / 20 chars"), decoded)

        assertTrue(SqliteActivityLogRepository.decodeMetadata("{not valid json").isEmpty())
        assertTrue(SqliteActivityLogRepository.decodeMetadata(null).isEmpty())
    }
}
