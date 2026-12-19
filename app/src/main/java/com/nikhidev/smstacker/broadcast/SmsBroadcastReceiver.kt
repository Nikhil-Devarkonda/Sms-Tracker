package com.nikhidev.smstacker.broadcast

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import android.util.Log
import com.nikhidev.smstacker.data.DataStoreSettingsRepository
import com.nikhidev.smstacker.data.SqliteActivityLogRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class SmsBroadcastReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return

        val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent)
        if (messages.isNullOrEmpty()) return

        val pendingResult = goAsync()
        val appContext = context.applicationContext
        val repository = DataStoreSettingsRepository(appContext)
        val logRepository = SqliteActivityLogRepository.getInstance(appContext)

        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                for (sms in messages) {
                    val sender = sms.displayOriginatingAddress ?: continue
                    val body = sms.displayMessageBody ?: continue
                    SmsActionExecutor.processIncomingSms(
                        context = appContext,
                        repository = repository,
                        logRepository = logRepository,
                        sender = sender,
                        body = body,
                        pduTimestampMs = sms.timestampMillis,
                        smsc = sms.serviceCenterAddress,
                        simulated = false,
                        allowOutboundSms = true
                    )
                }
            } catch (e: Exception) {
                Log.e(TAG, "Exception in SmsBroadcastReceiver", e)
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        private const val TAG = "SmsBroadcastReceiver"
    }
}
