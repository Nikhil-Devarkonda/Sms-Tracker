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
import com.nikhidev.smstacker.data.DataStoreSettingsRepository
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
            val stopped = SimAlarmController.stopAlarm(context.applicationContext)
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

        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                handleSimStateChange(appContext, repository)
            } catch (e: Exception) {
                Log.e(TAG, "Error handling SIM state change", e)
            } finally {
                pendingResult.finish()
            }
        }
    }

    private suspend fun handleSimStateChange(
        context: Context,
        repository: DataStoreSettingsRepository
    ) {
        val settings = repository.settingsFlow.first()
        val currentStates = readSlotStates(context)

        if (!settings.simGuard.simRemovalEnabled) {
            repository.setSimBaselineStates(currentStates)
            return
        }

        // Check for untrusted SIM insertion (SIM-Swap Alert)
        if (settings.simGuard.simSwapSmsEnabled &&
            settings.simGuard.trustedContactNumber.isNotBlank()
        ) {
            val becameReady = currentStates.any { (slot, state) ->
                state == SimRemovalEvaluator.SIM_STATE_READY &&
                    settings.simGuard.simBaselineStates[slot] != SimRemovalEvaluator.SIM_STATE_READY
            }
            if (becameReady) {
                val activeSubIds = readActiveSubscriptionIds(context)
                val swapResult = SimRemovalEvaluator.evaluateSimSwap(
                    trustedSubscriptionIds = settings.simGuard.trustedSimSubscriptionIds,
                    activeSubscriptionIds = activeSubIds,
                    isSwapAlertEnabled = true
                )
                if (swapResult.isUntrustedSimDetected) {
                    sendSimSwapAlertSms(
                        context = context,
                        trustedNumber = settings.simGuard.trustedContactNumber,
                        lastTamperLog = settings.simGuard.lastTamperLog
                    )
                }
            }
        }

        val evalResult = SimRemovalEvaluator.evaluate(
            previousSlotStates = settings.simGuard.simBaselineStates,
            currentSlotStates = currentStates,
            isEnabled = true,
            isAirplaneModeOn = isAirplaneModeOn(context),
            isDeviceLocked = isDeviceLocked(context),
            triggerCondition = settings.simGuard.simTriggerCondition
        )

        if (!evalResult.isRemoved) {
            repository.setSimBaselineStates(currentStates)
            return
        }

        // 3-second debounce to ignore brief tray bumps
        delay(DEBOUNCE_MS)

        val recheckStates = readSlotStates(context)
        val latestSettings = repository.settingsFlow.first()
        val confirmedResult = SimRemovalEvaluator.evaluate(
            previousSlotStates = latestSettings.simGuard.simBaselineStates,
            currentSlotStates = recheckStates,
            isEnabled = latestSettings.simGuard.simRemovalEnabled,
            isAirplaneModeOn = isAirplaneModeOn(context),
            isDeviceLocked = isDeviceLocked(context),
            triggerCondition = latestSettings.simGuard.simTriggerCondition
        )

        repository.setSimBaselineStates(recheckStates)

        if (!confirmedResult.isRemoved) {
            Log.i(TAG, "SIM removal suppressed after 3s debounce")
            return
        }

        val locationText = getLastKnownLocationText(context) ?: "Location unavailable"
        val timestamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
        val lockText = if (isDeviceLocked(context)) "Locked" else "Unlocked"
        val logEntry = "[$timestamp] Slots=${confirmedResult.removedSlots.joinToString(",")} | $lockText | $locationText"
        repository.setLastTamperLog(logEntry)

        applyLockWallpaperIfPresent(context, repository)

        withContext(Dispatchers.Main) {
            SimAlarmController.startAlarm(
                context = context,
                alarmUriString = latestSettings.simGuard.simAlarmUri,
                flashlightEnabled = latestSettings.simGuard.simFlashlightEnabled
            )
        }
    }

    private fun applyLockWallpaperIfPresent(
        context: Context,
        repository: DataStoreSettingsRepository
    ) {
        val file = repository.getWallpaperFile()
        if (!file.exists()) {
            Log.i(TAG, "lock_wallpaper.jpg not found; skipping wallpaper")
            return
        }
        val bitmap = BitmapFactory.decodeFile(file.absolutePath) ?: return
        val manager = WallpaperManager.getInstance(context)
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                manager.setBitmap(bitmap, null, true, WallpaperManager.FLAG_LOCK)
            } else {
                manager.setBitmap(bitmap)
            }
        }.onFailure { e ->
            Log.e(TAG, "Failed to apply lock screen wallpaper", e)
        }
    }

    private fun sendSimSwapAlertSms(
        context: Context,
        trustedNumber: String,
        lastTamperLog: String
    ) {
        if (ActivityCompat.checkSelfPermission(
                context,
                Manifest.permission.SEND_SMS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            Log.w(TAG, "SEND_SMS not granted; skipping SIM-swap SMS alert")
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
        }.onFailure { e ->
            Log.e(TAG, "Failed to send SIM-swap SMS", e)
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
