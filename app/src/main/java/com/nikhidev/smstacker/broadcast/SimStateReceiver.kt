package com.nikhidev.smstacker.broadcast

import android.Manifest
import android.app.KeyguardManager
import android.app.WallpaperManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.provider.Settings
import android.telephony.SmsManager
import android.telephony.SubscriptionManager
import android.telephony.TelephonyManager
import android.util.Log
import android.widget.Toast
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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class SimStateReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action == SimAlarmController.ACTION_STOP_SIM_ALARM) {
            val stopped = SimAlarmController.stopAlarm(
                context = context.applicationContext,
                source = LogTriggerSources.NOTIFICATION
            )
            if (!stopped) {
                Toast.makeText(
                    context.applicationContext,
                    "Unlock phone to stop alarm",
                    Toast.LENGTH_SHORT
                ).show()
            }
            return
        }

        if (action != ACTION_SIM_CARD_STATE_CHANGED && action != LEGACY_SIM_STATE_CHANGED) {
            return
        }

        val appContext = context.applicationContext
        val pendingResult = goAsync()
        val repository = DataStoreSettingsRepository(appContext)
        val logRepository = SqliteActivityLogRepository.getInstance(appContext)

        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                handleSimStateChange(appContext, repository, logRepository)
            } catch (e: Exception) {
                Log.e(TAG, "Error handling SIM state change", e)
            } finally {
                pendingResult.finish()
            }
        }
    }

    private suspend fun handleSimStateChange(
        context: Context,
        repository: DataStoreSettingsRepository,
        logRepository: SqliteActivityLogRepository
    ) {
        val settings = repository.settingsFlow.first()
        val previousStates = settings.simGuard.simBaselineStates
        val currentStates = readSlotStates(context)

        if (!settings.simGuard.simRemovalEnabled) {
            repository.setSimBaselineStates(currentStates)
            return
        }

        // Log SIM re-arming when a previously absent slot becomes READY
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
                    metadataJson = SqliteActivityLogRepository.encodeMetadata(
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
            val activeSubIds = readActiveSubscriptionIds(context)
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
                        metadataJson = SqliteActivityLogRepository.encodeMetadata(
                            "Trusted Sub IDs" to settings.simGuard.trustedSimSubscriptionIds.joinToString(","),
                            "Active Sub IDs" to activeSubIds.joinToString(",")
                        )
                    )
                )
                sendSimSwapAlertSms(
                    context = context,
                    logRepository = logRepository,
                    trustedNumber = settings.simGuard.trustedContactNumber,
                    lastTamperLog = settings.simGuard.lastTamperLog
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
                        metadataJson = SqliteActivityLogRepository.encodeMetadata(
                            "Active Sub IDs" to activeSubIds.joinToString(",")
                        )
                    )
                )
            }
        }

        val airplaneModeOn = isAirplaneModeOn(context)
        val deviceLocked = isDeviceLocked(context)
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
                        deviceContext = "${if (deviceLocked) "Locked" else "Unlocked"} · Airplane ${if (airplaneModeOn) "On" else "Off"}"
                    )
                )
            }
            repository.setSimBaselineStates(currentStates)
            return
        }

        // 3-second debounce to ignore brief tray bumps
        delay(DEBOUNCE_MS)

        val recheckStates = readSlotStates(context)
        val latestSettings = repository.settingsFlow.first()
        val recheckAirplane = isAirplaneModeOn(context)
        val recheckLocked = isDeviceLocked(context)
        val confirmedResult = SimRemovalEvaluator.evaluate(
            previousSlotStates = latestSettings.simGuard.simBaselineStates,
            currentSlotStates = recheckStates,
            isEnabled = latestSettings.simGuard.simRemovalEnabled,
            isAirplaneModeOn = recheckAirplane,
            isDeviceLocked = recheckLocked,
            triggerCondition = latestSettings.simGuard.simTriggerCondition
        )

        repository.setSimBaselineStates(recheckStates)

        if (!confirmedResult.isRemoved) {
            Log.i(TAG, "SIM removal suppressed after 3s debounce")
            logRepository.log(
                ActivityLogEntry(
                    timestampMs = System.currentTimeMillis(),
                    category = LogCategory.SIM_GUARD,
                    severity = LogSeverity.WARNING,
                    eventType = LogEventTypes.SIM_REMOVAL_SUPPRESSED,
                    title = "SIM Removal Suppressed",
                    summary = "Brief tray bump returned or condition cleared within 3s debounce",
                    triggerSource = LogTriggerSources.SIM_REMOVAL,
                    outcome = LogOutcomes.SUPPRESSED_DEBOUNCE,
                    deviceContext = "${if (recheckLocked) "Locked" else "Unlocked"} · Airplane ${if (recheckAirplane) "On" else "Off"}"
                )
            )
            return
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
                summary = "Confirmed after 3s debounce · $lockText",
                triggerSource = LogTriggerSources.SIM_REMOVAL,
                outcome = LogOutcomes.SUCCESS,
                deviceContext = "$lockText · Airplane Off · Slot(s) $slotsText ABSENT",
                metadataJson = SqliteActivityLogRepository.encodeMetadata(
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
            flashlightEnabled = latestSettings.simGuard.simFlashlightEnabled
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
        lastTamperLog: String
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
                    outcome = LogOutcomes.FAILED_PERMISSION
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
                    outcome = LogOutcomes.SENT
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
                    outcome = LogOutcomes.FAILED_ERROR
                )
            )
        }
    }

    companion object {
        private const val TAG = "SimStateReceiver"
        private const val DEBOUNCE_MS = 3_000L
        const val ACTION_SIM_CARD_STATE_CHANGED = "android.telephony.action.SIM_CARD_STATE_CHANGED"
        const val LEGACY_SIM_STATE_CHANGED = "android.intent.action.SIM_STATE_CHANGED"

        fun readSlotStates(context: Context): Map<Int, Int> {
            val tm = context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
                ?: return emptyMap()
            val slotCount = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                tm.activeModemCount.coerceAtLeast(1)
            } else {
                @Suppress("DEPRECATION")
                tm.phoneCount.coerceAtLeast(1)
            }
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                (0 until slotCount).associateWith { slot -> tm.getSimState(slot) }
            } else {
                mapOf(0 to tm.simState)
            }
        }

        fun readActiveSubscriptionIds(context: Context): Set<Int> {
            if (ActivityCompat.checkSelfPermission(
                    context,
                    Manifest.permission.READ_PHONE_STATE
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                return emptySet()
            }
            val subManager =
                context.getSystemService(Context.TELEPHONY_SUBSCRIPTION_SERVICE) as? SubscriptionManager
                    ?: return emptySet()
            return runCatching {
                subManager.activeSubscriptionInfoList
                    ?.map { it.subscriptionId }
                    ?.toSet()
                    ?: emptySet()
            }.getOrDefault(emptySet())
        }

        private fun isAirplaneModeOn(context: Context): Boolean =
            Settings.Global.getInt(context.contentResolver, Settings.Global.AIRPLANE_MODE_ON, 0) != 0

        private fun isDeviceLocked(context: Context): Boolean {
            val km = context.getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
            return km.isKeyguardLocked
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
    }
}
