package com.nikhidev.smstacker.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

class ActivityLogDbHelper(context: Context) : SQLiteOpenHelper(
    context.applicationContext,
    DATABASE_NAME,
    null,
    DATABASE_VERSION
) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE $TABLE_LOGS (
                $COL_ID INTEGER PRIMARY KEY AUTOINCREMENT,
                $COL_TIMESTAMP_MS INTEGER NOT NULL,
                $COL_CATEGORY TEXT NOT NULL,
                $COL_SEVERITY TEXT NOT NULL,
                $COL_EVENT_TYPE TEXT NOT NULL,
                $COL_TITLE TEXT NOT NULL,
                $COL_SUMMARY TEXT NOT NULL,
                $COL_TRIGGER_SOURCE TEXT,
                $COL_PHONE_NUMBER TEXT,
                $COL_MESSAGE_TEXT TEXT,
                $COL_OLD_VALUE TEXT,
                $COL_NEW_VALUE TEXT,
                $COL_OUTCOME TEXT,
                $COL_DEVICE_CONTEXT TEXT,
                $COL_METADATA_JSON TEXT
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX $IDX_TIMESTAMP ON $TABLE_LOGS($COL_TIMESTAMP_MS DESC)")
        db.execSQL("CREATE INDEX $IDX_CATEGORY ON $TABLE_LOGS($COL_CATEGORY)")
        db.execSQL("CREATE INDEX $IDX_SEVERITY ON $TABLE_LOGS($COL_SEVERITY)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        db.execSQL("DROP TABLE IF EXISTS $TABLE_LOGS")
        onCreate(db)
    }

    companion object {
        const val DATABASE_NAME = "activity_logs.db"
        const val DATABASE_VERSION = 1
        const val TABLE_LOGS = "activity_logs"

        const val COL_ID = "id"
        const val COL_TIMESTAMP_MS = "timestamp_ms"
        const val COL_CATEGORY = "category"
        const val COL_SEVERITY = "severity"
        const val COL_EVENT_TYPE = "event_type"
        const val COL_TITLE = "title"
        const val COL_SUMMARY = "summary"
        const val COL_TRIGGER_SOURCE = "trigger_source"
        const val COL_PHONE_NUMBER = "phone_number"
        const val COL_MESSAGE_TEXT = "message_text"
        const val COL_OLD_VALUE = "old_value"
        const val COL_NEW_VALUE = "new_value"
        const val COL_OUTCOME = "outcome"
        const val COL_DEVICE_CONTEXT = "device_context"
        const val COL_METADATA_JSON = "metadata_json"

        private const val IDX_TIMESTAMP = "idx_logs_timestamp"
        private const val IDX_CATEGORY = "idx_logs_category"
        private const val IDX_SEVERITY = "idx_logs_severity"
    }
}
