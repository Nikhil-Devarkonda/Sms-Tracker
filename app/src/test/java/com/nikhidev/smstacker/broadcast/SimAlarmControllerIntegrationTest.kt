package com.nikhidev.smstacker.broadcast

import android.app.KeyguardManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.nikhidev.smstacker.data.LogCategory
import com.nikhidev.smstacker.data.LogEventTypes
import com.nikhidev.smstacker.data.LogOutcomes
import com.nikhidev.smstacker.data.LogTriggerSources
import com.nikhidev.smstacker.data.SqliteActivityLogRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class SimAlarmControllerIntegrationTest {

    private lateinit var context: Context
    private lateinit var logRepository: SqliteActivityLogRepository

    @Before
    fun setUp() {
        SqliteActivityLogRepository.resetForTests()
        context = ApplicationProvider.getApplicationContext()
        logRepository = SqliteActivityLogRepository.getInstance(context)
        runBlocking { logRepository.clearAll() }
    }

    @After
    fun tearDown() {
        SqliteActivityLogRepository.resetForTests()
    }

    @Test
    fun stopAlarmBlockedWhileLockedLogsWarningAndKeepsLockedGuard() = runBlocking {
        val keyguard = context.getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
        shadowOf(keyguard).setKeyguardLocked(true)

        val stopped = SimAlarmController.stopAlarm(context, source = LogTriggerSources.NOTIFICATION)
        assertFalse(stopped)

        val entries = awaitLogCount(expected = 1)
        assertEquals(LogCategory.TRIGGER, entries.first().category)
        assertEquals(LogEventTypes.ALARM_STOP_BLOCKED, entries.first().eventType)
        assertEquals(LogOutcomes.BLOCKED_LOCKED, entries.first().outcome)
    }

    @Test
    fun stopAlarmWhileUnlockedSucceedsAndLogsStopped() = runBlocking {
        val keyguard = context.getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
        shadowOf(keyguard).setKeyguardLocked(false)

        val stopped = SimAlarmController.stopAlarm(context, source = LogTriggerSources.USER_IN_APP)
        assertTrue(stopped)
        assertFalse(SimAlarmController.isAlarmActive.value)

        val entries = awaitLogCount(expected = 1)
        assertEquals(LogCategory.TRIGGER, entries.first().category)
        assertEquals(LogEventTypes.ALARM_STOPPED, entries.first().eventType)
        assertEquals(LogOutcomes.SUCCESS, entries.first().outcome)
        assertEquals(LogTriggerSources.USER_IN_APP, entries.first().triggerSource)
    }

    private suspend fun awaitLogCount(expected: Int) = run {
        var attempt = 0
        while (logRepository.count() < expected && attempt < 50) {
            Thread.sleep(25)
            attempt++
        }
        logRepository.logsFlow.first()
    }
}
