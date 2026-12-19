package com.nikhidev.smstacker.broadcast

import android.Manifest
import android.app.WallpaperManager
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.telephony.SmsManager
import android.util.Log
import androidx.core.app.ActivityCompat
import com.nikhidev.smstacker.data.ActivityLogEntry
import com.nikhidev.smstacker.data.DataStoreSettingsRepository
import com.nikhidev.smstacker.data.LogCategory
import com.nikhidev.smstacker.data.LogEventTypes
import com.nikhidev.smstacker.data.LogOutcomes
import com.nikhidev.smstacker.data.LogSeverity
import com.nikhidev.smstacker.data.LogTriggerSources
import com.nikhidev.smstacker.data.SqliteActivityLogRepository
import com.nikhidev.smstacker.domain.SimRemovalEvaluator
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class SimGuardInput(
    val previousStates: Map<Int, Int>,
    val currentStates: Map<Int, Int>,
    val activeSubscriptionIds: Set<Int>,
    val isAirplaneModeOn: Boolean,
    val isDeviceLocked: Boolean,
    val debounceMs: Long = SimGuardExecutor.DEFAULT_DEBOUNCE_MS,
    val updateBaseline: Boolean = true,
    val recheckProvider: (() -> SimGuardInput)? = null
)

data class SimSimulationSummary(
    val outcome: String,
    val title: String,
    val detail: String,
    val triggerSource: String
)

/**
 * Shared executor for SIM removal evaluation, brief tray-bump debounce,
 * untrusted SIM-swap detection, wallpaper application, alarm activation,
 * and Activity Log recording. Reused by SimStateReceiver and SimulatorScreen.
 */
object SimGuardExecutor {

    private const val TAG = "SimGuardExecutor"
    const val DEFAULT_DEBOUNCE_MS = 3_000L

    suspend fun evaluateAndExecute(
        context: Context,
        repository: DataStoreSettingsRepository,
        logRepository: SqliteActivityLogRepository,
        input: SimGuardInput,
        simulated: Boolean = false,
        allowOutboundSms: Boolean = true
    ): SimSimulationSummary {
        val settings = repository.settingsFlow.first()
        val previousStates = input.previousStates
        val currentStates = input.currentStates

        if (!settings.simGuard.simRemovalEnabled) {
            if (input.updateBaseline) {
                repository.setSimBaselineStates(currentStates)
            }
            return SimSimulationSummary(
                outcome = LogOutcomes.SUPPRESSED_FEATURE_DISABLED,
                title = "SIM Guard Disabled",
                detail = "SIM Removal Detection toggle is OFF on HomeScreen",
                triggerSource = LogTriggerSources.SIM_REMOVAL
            )
        }

        val becameReadySlots = currentStates.filter { (slot, state) ->
            state == SimRemovalEvaluator.SIM_STATE_READY &&
                previousStates[slot] != null &&
                previousStates[slot] != SimRemovalEvaluator.SIM_STATE_READY
        }.keys

        if (becameReadySlots.isNotEmpty()) {
            logRepository.log(
                ActivityLogEntry(
                    timestampMs = System.currentTimeMillis(),
                    category = LogCategory.SIM_GUARD,
                    severity = LogSeverity.INFO,
                    eventType = LogEventTypes.SIM_REARMED,
                    title = "SIM Guard Rearmed",
                    summary = "Slot(s) ${becameReadySlots.joinToString(",")} returned to READY",
                    triggerSource = LogTriggerSources.SYSTEM,
                    outcome = LogOutcomes.SUCCESS,
                    metadataJson = buildMeta(
                        simulated = simulated,
                        "Slots" to becameReadySlots.joinToString(",")
                    )
                )
            )
        }

        // Check for untrusted SIM insertion (SIM-Swap Alert)
        if (settings.simGuard.simSwapSmsEnabled &&
            settings.simGuard.trustedContactNumber.isNotBlank() &&
            becameReadySlots.isNotEmpty()
        ) {
            val activeSubIds = input.activeSubscriptionIds
            val swapResult = SimRemovalEvaluator.evaluateSimSwap(
                trustedSubscriptionIds = settings.simGuard.trustedSimSubscriptionIds,
                activeSubscriptionIds = activeSubIds,
                isSwapAlertEnabled = true
            )
            if (swapResult.isUntrustedSimDetected) {
                logRepository.log(
                    ActivityLogEntry(
                        timestampMs = System.currentTimeMillis(),
                        category = LogCategory.SIM_GUARD,
                        severity = LogSeverity.ALERT,
                        eventType = LogEventTypes.SIM_SWAP_DETECTED,
                        title = "Untrusted SIM Detected",
                        summary = "Active Sub IDs ${activeSubIds.joinToString(",")} not in trusted list",
                        triggerSource = LogTriggerSources.SIM_SWAP,
                        outcome = LogOutcomes.ALERT_TRIGGERED,
                        deviceContext = "Slot(s) ${becameReadySlots.joinToString(",")} READY",
                        metadataJson = buildMeta(
                            simulated = simulated,
                            "Trusted Sub IDs" to settings.simGuard.trustedSimSubscriptionIds.joinToString(","),
                            "Active Sub IDs" to activeSubIds.joinToString(",")
                        )
                    )
                )
                if (allowOutboundSms) {
                    sendSimSwapAlertSms(
                        context = context,
                        logRepository = logRepository,
                        trustedNumber = settings.simGuard.trustedContactNumber,
                        lastTamperLog = settings.simGuard.lastTamperLog,
                        simulated = simulated
                    )
                }
                return SimSimulationSummary(
                    outcome = LogOutcomes.ALERT_TRIGGERED,
                    title = "Untrusted SIM Detected",
                    detail = if (allowOutboundSms) {
                        "Alert SMS triggered for ${settings.simGuard.trustedContactNumber}"
                    } else {
                        "Awaiting SMS confirmation for ${settings.simGuard.trustedContactNumber}"
                    },
                    triggerSource = LogTriggerSources.SIM_SWAP
                )
            } else {
                logRepository.log(
                    ActivityLogEntry(
                        timestampMs = System.currentTimeMillis(),
                        category = LogCategory.SIM_GUARD,
                        severity = LogSeverity.INFO,
                        eventType = LogEventTypes.SIM_TRUSTED_READY,
                        title = "Trusted SIM Ready",
                        summary = "Active SIM matches trusted list; no alert sent",
                        triggerSource = LogTriggerSources.SYSTEM,
                        outcome = LogOutcomes.SUCCESS,
                        metadataJson = buildMeta(
                            simulated = simulated,
                            "Active Sub IDs" to activeSubIds.joinToString(",")
                        )
                    )
                )
                if (currentStates.none { it.value == SimRemovalEvaluator.SIM_STATE_ABSENT }) {
                    if (input.updateBaseline) {
                        repository.setSimBaselineStates(currentStates)
                    }
                    return SimSimulationSummary(
                        outcome = LogOutcomes.SUCCESS,
                        title = "SIM Guard Rearmed",
                        detail = "Slot(s) ${becameReadySlots.joinToString(",")} READY · Trusted SIM",
                        triggerSource = LogTriggerSources.SYSTEM
                    )
                }
            }
        } else if (becameReadySlots.isNotEmpty() &&
            currentStates.none { it.value == SimRemovalEvaluator.SIM_STATE_ABSENT }
        ) {
            if (input.updateBaseline) {
                repository.setSimBaselineStates(currentStates)
            }
            return SimSimulationSummary(
                outcome = LogOutcomes.SUCCESS,
                title = "SIM Guard Rearmed",
                detail = "Slot(s) ${becameReadySlots.joinToString(",")} returned to READY",
                triggerSource = LogTriggerSources.SYSTEM
            )
        }

        val airplaneModeOn = input.isAirplaneModeOn
        val deviceLocked = input.isDeviceLocked
        val evalResult = SimRemovalEvaluator.evaluate(
            previousSlotStates = previousStates,
            currentSlotStates = currentStates,
            isEnabled = true,
            isAirplaneModeOn = airplaneModeOn,
            isDeviceLocked = deviceLocked,
            triggerCondition = settings.simGuard.simTriggerCondition
        )

        if (!evalResult.isRemoved) {
            val droppedToAbsent = currentStates.any { (slot, state) ->
                state == SimRemovalEvaluator.SIM_STATE_ABSENT &&
                    previousStates[slot] == SimRemovalEvaluator.SIM_STATE_READY
            }
            if (droppedToAbsent) {
                val (outcome, reason) = when {
                    airplaneModeOn -> LogOutcomes.SUPPRESSED_AIRPLANE_MODE to "Airplane Mode is ON"
                    previousStates.isEmpty() -> LogOutcomes.SUPPRESSED_NO_BASELINE to "No baseline recorded yet"
                    else -> LogOutcomes.SUPPRESSED_LOCK_CONDITION to
                        "Lock state (${if (deviceLocked) "Locked" else "Unlocked"}) did not match ${settings.simGuard.simTriggerCondition.name}"
                }
                logRepository.log(
                    ActivityLogEntry(
                        timestampMs = System.currentTimeMillis(),
                        category = LogCategory.SIM_GUARD,
                        severity = LogSeverity.WARNING,
                        eventType = LogEventTypes.SIM_REMOVAL_SUPPRESSED,
                        title = "SIM Removal Suppressed",
                        summary = reason,
                        triggerSource = LogTriggerSources.SIM_REMOVAL,
                        outcome = outcome,
                        deviceContext = "${if (deviceLocked) "Locked" else "Unlocked"} · Airplane ${if (airplaneModeOn) "On" else "Off"}",
                        metadataJson = buildMeta(simulated)
                    )
                )
                if (input.updateBaseline) {
                    repository.setSimBaselineStates(currentStates)
                }
                return SimSimulationSummary(
                    outcome = outcome,
                    title = "SIM Removal Suppressed",
                    detail = reason,
                    triggerSource = LogTriggerSources.SIM_REMOVAL
                )
            }
            if (input.updateBaseline) {
                repository.setSimBaselineStates(currentStates)
            }
            return SimSimulationSummary(
                outcome = LogOutcomes.SUCCESS,
                title = "No SIM Removal Detected",
                detail = "Slot state transition did not meet removal criteria",
                triggerSource = LogTriggerSources.SIM_REMOVAL
            )
        }

        // Debounce to ignore brief tray bumps
        if (input.debounceMs > 0L) {
            delay(input.debounceMs)
        }

        val recheckInput = input.recheckProvider?.invoke() ?: input
        val latestSettings = repository.settingsFlow.first()
        val recheckPrevious = if (input.updateBaseline) {
            latestSettings.simGuard.simBaselineStates
        } else {
            recheckInput.previousStates
        }
        val recheckStates = recheckInput.currentStates
        val recheckAirplane = recheckInput.isAirplaneModeOn
        val recheckLocked = recheckInput.isDeviceLocked

        val confirmedResult = SimRemovalEvaluator.evaluate(
            previousSlotStates = recheckPrevious,
            currentSlotStates = recheckStates,
            isEnabled = latestSettings.simGuard.simRemovalEnabled,
            isAirplaneModeOn = recheckAirplane,
            isDeviceLocked = recheckLocked,
            triggerCondition = latestSettings.simGuard.simTriggerCondition
        )

        if (input.updateBaseline) {
            repository.setSimBaselineStates(recheckStates)
        }

        if (!confirmedResult.isRemoved) {
            Log.i(TAG, "SIM removal suppressed after debounce")
            logRepository.log(
                ActivityLogEntry(
                    timestampMs = System.currentTimeMillis(),
                    category = LogCategory.SIM_GUARD,
                    severity = LogSeverity.WARNING,
                    eventType = LogEventTypes.SIM_REMOVAL_SUPPRESSED,
                    title = "SIM Removal Suppressed",
                    summary = "Brief tray bump returned or condition cleared within debounce",
                    triggerSource = LogTriggerSources.SIM_REMOVAL,
                    outcome = LogOutcomes.SUPPRESSED_DEBOUNCE,
                    deviceContext = "${if (recheckLocked) "Locked" else "Unlocked"} · Airplane ${if (recheckAirplane) "On" else "Off"}",
                    metadataJson = buildMeta(simulated)
                )
            )
            return SimSimulationSummary(
                outcome = LogOutcomes.SUPPRESSED_DEBOUNCE,
                title = "SIM Removal Suppressed",
                detail = "Brief tray bump returned or condition cleared within debounce",
                triggerSource = LogTriggerSources.SIM_REMOVAL
            )
        }

        val locationText = getLastKnownLocationText(context) ?: "Location unavailable"
        val timestamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
        val lockText = if (recheckLocked) "Locked" else "Unlocked"
        val slotsText = confirmedResult.removedSlots.joinToString(",")
        val logEntry = "[$timestamp] Slots=$slotsText | $lockText | $locationText"
        repository.setLastTamperLog(logEntry)

        val wallpaperStatus = applyLockWallpaperIfPresent(context, repository)

        logRepository.log(
            ActivityLogEntry(
                timestampMs = System.currentTimeMillis(),
                category = LogCategory.SIM_GUARD,
                severity = LogSeverity.ALERT,
                eventType = LogEventTypes.SIM_REMOVED_CONFIRMED,
                title = "SIM Card Removed (Slot $slotsText)",
                summary = "Confirmed (${input.debounceMs / 1000}s debounce) · $lockText",
                triggerSource = LogTriggerSources.SIM_REMOVAL,
                outcome = LogOutcomes.SUCCESS,
                deviceContext = "$lockText · Airplane Off · Slot(s) $slotsText ABSENT",
                metadataJson = buildMeta(
                    simulated = simulated,
                    "Slots" to slotsText,
                    "Wallpaper" to wallpaperStatus,
                    "Location" to locationText,
                    "Trigger Mode" to latestSettings.simGuard.simTriggerCondition.name
                )
            )
        )

        SimAlarmController.startAlarm(
            context = context,
            alarmUriString = latestSettings.simGuard.simAlarmUri,
            alarmName = latestSettings.simGuard.simAlarmName,
            flashlightEnabled = latestSettings.simGuard.simFlashlightEnabled,
            simulated = simulated
        )

        return SimSimulationSummary(
            outcome = LogOutcomes.ALERT_TRIGGERED,
            title = "SIM Card Removed (Slot $slotsText)",
            detail = "Alarm started · Wallpaper: $wallpaperStatus",
            triggerSource = LogTriggerSources.SIM_REMOVAL
        )
    }

    private fun applyLockWallpaperIfPresent(
        context: Context,
        repository: DataStoreSettingsRepository
    ): String {
        val file = repository.getWallpaperFile()
        if (!file.exists()) {
            Log.i(TAG, "lock_wallpaper.jpg not found; skipping wallpaper")
            return "Skipped (missing file)"
        }
        val bitmap = try {
            BitmapFactory.decodeFile(file.absolutePath)
        } catch (e: OutOfMemoryError) {
            Log.e(TAG, "Out of memory decoding lock screen wallpaper", e)
            return "Failed (out of memory)"
        } ?: return "Skipped (decode error)"
        val manager = WallpaperManager.getInstance(context)
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                manager.setBitmap(bitmap, null, true, WallpaperManager.FLAG_LOCK)
            } else {
                manager.setBitmap(bitmap)
            }
            "Applied"
        }.getOrElse { e ->
            Log.e(TAG, "Failed to apply lock screen wallpaper", e)
            "Failed (${e.message ?: "error"})"
        }
    }

    private suspend fun sendSimSwapAlertSms(
        context: Context,
        logRepository: SqliteActivityLogRepository,
        trustedNumber: String,
        lastTamperLog: String,
        simulated: Boolean
    ) {
        if (ActivityCompat.checkSelfPermission(
                context,
                Manifest.permission.SEND_SMS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            Log.w(TAG, "SEND_SMS not granted; skipping SIM-swap SMS alert")
            logRepository.log(
                ActivityLogEntry(
                    timestampMs = System.currentTimeMillis(),
                    category = LogCategory.SMS_OUT,
                    severity = LogSeverity.WARNING,
                    eventType = LogEventTypes.SIM_SWAP_SMS_FAILED,
                    title = "SIM-Swap Alert SMS Blocked",
                    summary = "SEND_SMS permission not granted for $trustedNumber",
                    triggerSource = LogTriggerSources.SIM_SWAP,
                    phoneNumber = trustedNumber,
                    outcome = LogOutcomes.FAILED_PERMISSION,
                    metadataJson = buildMeta(simulated)
                )
            )
            return
        }

        val loc = getLastKnownLocationText(context) ?: lastTamperLog.ifBlank { "Location unavailable" }
        val message = "Sms-Tracker Alert: An untrusted SIM card was inserted into your phone. $loc"

        runCatching {
            val smsManager = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                context.getSystemService(SmsManager::class.java)
            } else {
                @Suppress("DEPRECATION")
                SmsManager.getDefault()
            }
            smsManager?.sendTextMessage(trustedNumber, null, message, null, null)
        }.onSuccess {
            logRepository.log(
                ActivityLogEntry(
                    timestampMs = System.currentTimeMillis(),
                    category = LogCategory.SMS_OUT,
                    severity = LogSeverity.ALERT,
                    eventType = LogEventTypes.SIM_SWAP_SMS_SENT,
                    title = "SIM-Swap Alert SMS Sent",
                    summary = "To $trustedNumber · Untrusted SIM alert sent",
                    triggerSource = LogTriggerSources.SIM_SWAP,
                    phoneNumber = trustedNumber,
                    messageText = message,
                    outcome = LogOutcomes.SENT,
                    metadataJson = buildMeta(simulated)
                )
            )
        }.onFailure { e ->
            Log.e(TAG, "Failed to send SIM-swap SMS", e)
            logRepository.log(
                ActivityLogEntry(
                    timestampMs = System.currentTimeMillis(),
                    category = LogCategory.SMS_OUT,
                    severity = LogSeverity.ALERT,
                    eventType = LogEventTypes.SIM_SWAP_SMS_FAILED,
                    title = "SIM-Swap Alert SMS Failed",
                    summary = e.message ?: "Failed to send SIM-swap SMS",
                    triggerSource = LogTriggerSources.SIM_SWAP,
                    phoneNumber = trustedNumber,
                    messageText = message,
                    outcome = LogOutcomes.FAILED_ERROR,
                    metadataJson = buildMeta(simulated)
                )
            )
        }
    }

    private fun getLastKnownLocationText(context: Context): String? {
        val fineGranted = ActivityCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarseGranted = ActivityCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        if (!fineGranted && !coarseGranted) return null

        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
        val providers = listOf(
            LocationManager.GPS_PROVIDER,
            LocationManager.NETWORK_PROVIDER,
            LocationManager.PASSIVE_PROVIDER
        )
        var best: Location? = null
        for (provider in providers) {
            val loc = runCatching { lm.getLastKnownLocation(provider) }.getOrNull() ?: continue
            if (best == null || loc.time > best.time) {
                best = loc
            }
        }
        return best?.let {
            "https://www.google.com/maps/search/?api=1&query=${it.latitude},${it.longitude}"
        }
    }

    private fun buildMeta(
        simulated: Boolean,
        vararg pairs: Pair<String, String?>
    ): String? {
        val allPairs = if (simulated) {
            arrayOf(*pairs, "Simulated" to "true")
        } else {
            pairs
        }
        return SqliteActivityLogRepository.encodeMetadata(*allPairs)
    }
}
