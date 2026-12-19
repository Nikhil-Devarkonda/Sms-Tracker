package com.nikhidev.smstacker.data

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.util.Log
import com.nikhidev.smstacker.domain.ActivityLogRetentionPolicy
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import org.json.JSONObject

class SqliteActivityLogRepository private constructor(
    context: Context,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : ActivityLogRepository {

    private val dbHelper = ActivityLogDbHelper(context.applicationContext)
    private val revision = MutableStateFlow(0L)

    override val logsFlow: Flow<List<ActivityLogEntry>> =
        revision.map {
            withContext(ioDispatcher) { queryAll() }
        }

    override suspend fun log(entry: ActivityLogEntry) {
        withContext(ioDispatcher) {
            runCatching {
                val db = dbHelper.writableDatabase
                db.beginTransaction()
                try {
                    val values = ContentValues().apply {
                        put(ActivityLogDbHelper.COL_TIMESTAMP_MS, entry.timestampMs)
                        put(ActivityLogDbHelper.COL_CATEGORY, entry.category.name)
                        put(ActivityLogDbHelper.COL_SEVERITY, entry.severity.name)
                        put(ActivityLogDbHelper.COL_EVENT_TYPE, entry.eventType)
                        put(ActivityLogDbHelper.COL_TITLE, entry.title)
                        put(ActivityLogDbHelper.COL_SUMMARY, entry.summary)
                        put(ActivityLogDbHelper.COL_TRIGGER_SOURCE, entry.triggerSource)
                        put(ActivityLogDbHelper.COL_PHONE_NUMBER, entry.phoneNumber)
                        put(ActivityLogDbHelper.COL_MESSAGE_TEXT, entry.messageText)
                        put(ActivityLogDbHelper.COL_OLD_VALUE, entry.oldValue)
                        put(ActivityLogDbHelper.COL_NEW_VALUE, entry.newValue)
                        put(ActivityLogDbHelper.COL_OUTCOME, entry.outcome)
                        put(ActivityLogDbHelper.COL_DEVICE_CONTEXT, entry.deviceContext)
                        put(ActivityLogDbHelper.COL_METADATA_JSON, entry.metadataJson)
                    }
                    db.insert(ActivityLogDbHelper.TABLE_LOGS, null, values)

                    val cutoffMs = ActivityLogRetentionPolicy.cutoffTimestampMs(
                        nowMs = maxOf(System.currentTimeMillis(), entry.timestampMs)
                    )
                    db.delete(
                        ActivityLogDbHelper.TABLE_LOGS,
                        "${ActivityLogDbHelper.COL_TIMESTAMP_MS} < ?",
                        arrayOf(cutoffMs.toString())
                    )
                    db.execSQL(
                        """
                        DELETE FROM ${ActivityLogDbHelper.TABLE_LOGS}
                        WHERE ${ActivityLogDbHelper.COL_ID} NOT IN (
                            SELECT ${ActivityLogDbHelper.COL_ID}
                            FROM ${ActivityLogDbHelper.TABLE_LOGS}
                            ORDER BY ${ActivityLogDbHelper.COL_TIMESTAMP_MS} DESC, ${ActivityLogDbHelper.COL_ID} DESC
                            LIMIT ${ActivityLogRetentionPolicy.MAX_ENTRIES}
                        )
                        """.trimIndent()
                    )
                    db.setTransactionSuccessful()
                } finally {
                    db.endTransaction()
                }
                revision.update { it + 1L }
            }.onFailure { e ->
                Log.e(TAG, "Failed to persist activity log entry: ${entry.eventType}", e)
            }
        }
    }

    override suspend fun clearAll() {
        withContext(ioDispatcher) {
            runCatching {
                dbHelper.writableDatabase.delete(ActivityLogDbHelper.TABLE_LOGS, null, null)
                revision.update { it + 1L }
            }.onFailure { e ->
                Log.e(TAG, "Failed to clear activity logs", e)
            }
        }
    }

    override suspend fun count(): Int = withContext(ioDispatcher) {
        runCatching {
            dbHelper.readableDatabase.rawQuery(
                "SELECT COUNT(*) FROM ${ActivityLogDbHelper.TABLE_LOGS}",
                null
            ).use { cursor ->
                if (cursor.moveToFirst()) cursor.getInt(0) else 0
            }
        }.getOrDefault(0)
    }

    private fun queryAll(): List<ActivityLogEntry> {
        return runCatching {
            val db = dbHelper.readableDatabase
            db.query(
                ActivityLogDbHelper.TABLE_LOGS,
                null,
                null,
                null,
                null,
                null,
                "${ActivityLogDbHelper.COL_TIMESTAMP_MS} DESC, ${ActivityLogDbHelper.COL_ID} DESC",
                ActivityLogRetentionPolicy.MAX_ENTRIES.toString()
            ).use { cursor ->
                buildList {
                    while (cursor.moveToNext()) {
                        add(cursor.toEntry())
                    }
                }
            }
        }.getOrElse { e ->
            Log.e(TAG, "Failed to read activity logs", e)
            emptyList()
        }
    }

    private fun Cursor.toEntry(): ActivityLogEntry {
        val categoryRaw = getString(getColumnIndexOrThrow(ActivityLogDbHelper.COL_CATEGORY))
        val severityRaw = getString(getColumnIndexOrThrow(ActivityLogDbHelper.COL_SEVERITY))
        return ActivityLogEntry(
            id = getLong(getColumnIndexOrThrow(ActivityLogDbHelper.COL_ID)),
            timestampMs = getLong(getColumnIndexOrThrow(ActivityLogDbHelper.COL_TIMESTAMP_MS)),
            category = runCatching { LogCategory.valueOf(categoryRaw) }.getOrDefault(LogCategory.SETTINGS),
            severity = runCatching { LogSeverity.valueOf(severityRaw) }.getOrDefault(LogSeverity.INFO),
            eventType = getString(getColumnIndexOrThrow(ActivityLogDbHelper.COL_EVENT_TYPE)),
            title = getString(getColumnIndexOrThrow(ActivityLogDbHelper.COL_TITLE)),
            summary = getString(getColumnIndexOrThrow(ActivityLogDbHelper.COL_SUMMARY)),
            triggerSource = getNullableString(ActivityLogDbHelper.COL_TRIGGER_SOURCE),
            phoneNumber = getNullableString(ActivityLogDbHelper.COL_PHONE_NUMBER),
            messageText = getNullableString(ActivityLogDbHelper.COL_MESSAGE_TEXT),
            oldValue = getNullableString(ActivityLogDbHelper.COL_OLD_VALUE),
            newValue = getNullableString(ActivityLogDbHelper.COL_NEW_VALUE),
            outcome = getNullableString(ActivityLogDbHelper.COL_OUTCOME),
            deviceContext = getNullableString(ActivityLogDbHelper.COL_DEVICE_CONTEXT),
            metadataJson = getNullableString(ActivityLogDbHelper.COL_METADATA_JSON)
        )
    }

    private fun Cursor.getNullableString(columnName: String): String? {
        val index = getColumnIndexOrThrow(columnName)
        return if (isNull(index)) null else getString(index)
    }

    companion object {
        private const val TAG = "SqliteActivityLogRepo"

        @Volatile
        private var instance: SqliteActivityLogRepository? = null

        fun getInstance(context: Context): SqliteActivityLogRepository {
            return instance ?: synchronized(this) {
                instance ?: SqliteActivityLogRepository(context.applicationContext).also {
                    instance = it
                }
            }
        }

        internal fun resetForTests() {
            synchronized(this) {
                runCatching { instance?.dbHelper?.close() }
                instance = null
            }
        }

        fun encodeMetadata(vararg pairs: Pair<String, String?>): String? {
            val nonNull = pairs.filter { !it.second.isNullOrBlank() }
            if (nonNull.isEmpty()) return null
            val json = JSONObject()
            for ((k, v) in nonNull) {
                json.put(k, v)
            }
            return json.toString()
        }

        fun decodeMetadata(jsonString: String?): List<Pair<String, String>> {
            if (jsonString.isNullOrBlank()) return emptyList()
            return runCatching {
                val obj = JSONObject(jsonString)
                val keys = obj.keys()
                buildList {
                    while (keys.hasNext()) {
                        val key = keys.next()
                        add(key to obj.optString(key, ""))
                    }
                }
            }.getOrDefault(emptyList())
        }
    }
}
