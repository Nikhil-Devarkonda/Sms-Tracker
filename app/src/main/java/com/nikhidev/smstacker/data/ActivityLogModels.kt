package com.nikhidev.smstacker.data

enum class LogCategory(val label: String) {
    SETTINGS("Settings"),
    SMS_IN("SMS In"),
    SMS_OUT("SMS Out"),
    TRIGGER("Triggers"),
    SIM_GUARD("SIM Guard")
}

enum class LogSeverity(val label: String) {
    INFO("Info"),
    WARNING("Warn"),
    ALERT("Alert")
}

data class ActivityLogEntry(
    val id: Long = 0L,
    val timestampMs: Long,
    val category: LogCategory,
    val severity: LogSeverity,
    val eventType: String,
    val title: String,
    val summary: String,
    val triggerSource: String? = null,
    val phoneNumber: String? = null,
    val messageText: String? = null,
    val oldValue: String? = null,
    val newValue: String? = null,
    val outcome: String? = null,
    val deviceContext: String? = null,
    val metadataJson: String? = null
)

object LogEventTypes {
    const val SETTING_TOGGLED = "SETTING_TOGGLED"
    const val COMMAND_SAVED = "COMMAND_SAVED"
    const val TRUSTED_CONTACT_SAVED = "TRUSTED_CONTACT_SAVED"
    const val SIM_TRIGGER_CHANGED = "SIM_TRIGGER_CHANGED"
    const val SIM_ALARM_CHANGED = "SIM_ALARM_CHANGED"
    const val WALLPAPER_SAVED = "WALLPAPER_SAVED"
    const val WALLPAPER_SAVE_FAILED = "WALLPAPER_SAVE_FAILED"

    const val SMS_RECEIVED_MATCHED = "SMS_RECEIVED_MATCHED"
    const val SMS_RECEIVED_SKIPPED = "SMS_RECEIVED_SKIPPED"
    const val SMS_SENT = "SMS_SENT"
    const val SMS_SEND_FAILED = "SMS_SEND_FAILED"
    const val SIM_SWAP_SMS_SENT = "SIM_SWAP_SMS_SENT"
    const val SIM_SWAP_SMS_FAILED = "SIM_SWAP_SMS_FAILED"

    const val ACTION_SILENT = "ACTION_SILENT"
    const val ACTION_VOLUME_MAX = "ACTION_VOLUME_MAX"
    const val ACTION_VIBRATE = "ACTION_VIBRATE"
    const val ACTION_LOCATION = "ACTION_LOCATION"
    const val ACTION_WALLPAPER = "ACTION_WALLPAPER"

    const val ALARM_STARTED = "ALARM_STARTED"
    const val ALARM_STOPPED = "ALARM_STOPPED"
    const val ALARM_STOP_BLOCKED = "ALARM_STOP_BLOCKED"
    const val ALARM_VOLUME_SNAPBACK = "ALARM_VOLUME_SNAPBACK"
    const val ALARM_NOTIFICATION_FAILED = "ALARM_NOTIFICATION_FAILED"

    const val SIM_REMOVED_CONFIRMED = "SIM_REMOVED_CONFIRMED"
    const val SIM_REMOVAL_SUPPRESSED = "SIM_REMOVAL_SUPPRESSED"
    const val SIM_SWAP_DETECTED = "SIM_SWAP_DETECTED"
    const val SIM_TRUSTED_READY = "SIM_TRUSTED_READY"
    const val SIM_REARMED = "SIM_REARMED"
}

object LogTriggerSources {
    const val SMS = "SMS"
    const val SIM_REMOVAL = "SIM_REMOVAL"
    const val SIM_SWAP = "SIM_SWAP"
    const val USER_IN_APP = "USER_IN_APP"
    const val NOTIFICATION = "NOTIFICATION"
    const val SYSTEM = "SYSTEM"
}

object LogOutcomes {
    const val SUCCESS = "SUCCESS"
    const val MATCHED = "MATCHED"
    const val SENT = "SENT"
    const val SKIPPED_DISABLED = "SKIPPED_DISABLED"
    const val FAILED_PERMISSION = "FAILED_PERMISSION"
    const val FAILED_NO_PROVIDER = "FAILED_NO_PROVIDER"
    const val FAILED_MISSING_FILE = "FAILED_MISSING_FILE"
    const val FAILED_ERROR = "FAILED_ERROR"
    const val BLOCKED_LOCKED = "BLOCKED_LOCKED"
    const val SUPPRESSED_DEBOUNCE = "SUPPRESSED_DEBOUNCE"
    const val SUPPRESSED_AIRPLANE_MODE = "SUPPRESSED_AIRPLANE_MODE"
    const val SUPPRESSED_LOCK_CONDITION = "SUPPRESSED_LOCK_CONDITION"
    const val SUPPRESSED_FEATURE_DISABLED = "SUPPRESSED_FEATURE_DISABLED"
    const val SUPPRESSED_NO_BASELINE = "SUPPRESSED_NO_BASELINE"
    const val ALERT_TRIGGERED = "ALERT_TRIGGERED"
}
