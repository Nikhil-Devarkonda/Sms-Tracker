package com.nikhidev.smstacker.broadcast

import android.Manifest
import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import android.telephony.SubscriptionManager
import android.telephony.TelephonyManager
import android.util.Log
import android.widget.Toast
import androidx.core.app.ActivityCompat
import com.nikhidev.smstacker.data.DataStoreSettingsRepository
import com.nikhidev.smstacker.data.LogTriggerSources
import com.nikhidev.smstacker.data.SqliteActivityLogRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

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
                val settings = repository.settingsFlow.first()
                val input = SimGuardInput(
                    previousStates = settings.simGuard.simBaselineStates,
                    currentStates = readSlotStates(appContext),
                    activeSubscriptionIds = readActiveSubscriptionIds(appContext),
                    isAirplaneModeOn = isAirplaneModeOn(appContext),
                    isDeviceLocked = isDeviceLocked(appContext),
                    debounceMs = SimGuardExecutor.DEFAULT_DEBOUNCE_MS,
                    updateBaseline = true,
                    recheckProvider = {
                        SimGuardInput(
                            previousStates = settings.simGuard.simBaselineStates,
                            currentStates = readSlotStates(appContext),
                            activeSubscriptionIds = readActiveSubscriptionIds(appContext),
                            isAirplaneModeOn = isAirplaneModeOn(appContext),
                            isDeviceLocked = isDeviceLocked(appContext),
                            debounceMs = 0L,
                            updateBaseline = true
                        )
                    }
                )
                SimGuardExecutor.evaluateAndExecute(
                    context = appContext,
                    repository = repository,
                    logRepository = logRepository,
                    input = input,
                    simulated = false,
                    allowOutboundSms = true
                )
            } catch (e: Exception) {
                Log.e(TAG, "Error handling SIM state change", e)
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        private const val TAG = "SimStateReceiver"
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

        fun isAirplaneModeOn(context: Context): Boolean =
            Settings.Global.getInt(context.contentResolver, Settings.Global.AIRPLANE_MODE_ON, 0) != 0

        fun isDeviceLocked(context: Context): Boolean {
            val km = context.getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
            return km.isKeyguardLocked
        }
    }
}
