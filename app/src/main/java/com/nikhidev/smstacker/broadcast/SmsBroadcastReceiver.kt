package com.nikhidev.smstacker.broadcast

import android.Manifest
import android.app.NotificationManager
import android.app.WallpaperManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.os.Looper
import android.provider.Telephony
import android.telephony.SmsManager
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
import com.nikhidev.smstacker.domain.CommandAction
import com.nikhidev.smstacker.domain.SmsCommandProcessor
import com.nikhidev.smstacker.domain.SmsMatchStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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
                val settings = repository.settingsFlow.first()
                for (sms in messages) {
                    val sender = sms.displayOriginatingAddress ?: continue
                    val body = sms.displayMessageBody ?: continue
                    val eval = SmsCommandProcessor.evaluateDetailed(body, settings)

                    when (eval.status) {
                        SmsMatchStatus.MATCHED -> {
                            logRepository.log(
                                ActivityLogEntry(
                                    timestampMs = System.currentTimeMillis(),
                                    category = LogCategory.SMS_IN,
                                    severity = LogSeverity.INFO,
                                    eventType = LogEventTypes.SMS_RECEIVED_MATCHED,
                                    title = "SMS Command Matched",
                                    summary = "$sender · \"${body}\" (${body.length} chars)",
                                    triggerSource = LogTriggerSources.SMS,
                                    phoneNumber = sender,
                                    messageText = body,
                                    outcome = LogOutcomes.MATCHED,
                                    deviceContext = eval.matchedFeatures.joinToString(", "),
                                    metadataJson = SqliteActivityLogRepository.encodeMetadata(
                                        "Length" to "${body.length} / ${SmsCommandProcessor.MAX_COMMAND_LENGTH} chars",
                                        "Matched" to eval.matchedFeatures.joinToString(", "),
                                        "PDU Timestamp" to sms.timestampMillis.toString(),
                                        "SMSC" to sms.serviceCenterAddress
                                    )
                                )
                            )
                        }

                        SmsMatchStatus.DISABLED_SKIP -> {
                            val skipped = eval.skippedDisabledFeatures.joinToString(", ")
                            logRepository.log(
                                ActivityLogEntry(
                                    timestampMs = System.currentTimeMillis(),
                                    category = LogCategory.SMS_IN,
                                    severity = LogSeverity.WARNING,
                                    eventType = LogEventTypes.SMS_RECEIVED_SKIPPED,
                                    title = "SMS Command Skipped (Disabled)",
                                    summary = "$sender · \"$body\" matched $skipped (OFF)",
                                    triggerSource = LogTriggerSources.SMS,
                                    phoneNumber = sender,
                                    messageText = body,
                                    outcome = LogOutcomes.SKIPPED_DISABLED,
                                    deviceContext = "Feature toggle is OFF",
                                    metadataJson = SqliteActivityLogRepository.encodeMetadata(
                                        "Length" to "${body.length} / ${SmsCommandProcessor.MAX_COMMAND_LENGTH} chars",
                                        "Skipped Features" to skipped,
                                        "PDU Timestamp" to sms.timestampMillis.toString()
                                    )
                                )
                            )
                        }

                        SmsMatchStatus.TOO_LONG, SmsMatchStatus.UNMATCHED -> Unit
                    }

                    for (action in eval.actions) {
                        executeAction(appContext, repository, logRepository, action, sender)
                    }
                    Log.i(TAG, "senderNum: $sender; actions: ${eval.actions}")
                }
            } catch (e: Exception) {
                Log.e(TAG, "Exception in SmsBroadcastReceiver", e)
            } finally {
                pendingResult.finish()
            }
        }
    }

    private suspend fun executeAction(
        context: Context,
        repository: DataStoreSettingsRepository,
        logRepository: SqliteActivityLogRepository,
        action: CommandAction,
        senderPhone: String
    ) {
        when (action) {
            CommandAction.SetRingerSilent -> {
                val notificationManager =
                    context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                if (!notificationManager.isNotificationPolicyAccessGranted) {
                    Log.w(TAG, "DND policy access not granted; skipping silent mode")
                    logRepository.log(
                        ActivityLogEntry(
                            timestampMs = System.currentTimeMillis(),
                            category = LogCategory.TRIGGER,
                            severity = LogSeverity.WARNING,
                            eventType = LogEventTypes.ACTION_SILENT,
                            title = "Silent Mode Failed",
                            summary = "DND policy access not granted",
                            triggerSource = LogTriggerSources.SMS,
                            phoneNumber = senderPhone,
                            outcome = LogOutcomes.FAILED_PERMISSION
                        )
                    )
                    return
                }
                val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
                audioManager.ringerMode = AudioManager.RINGER_MODE_SILENT
                showToast(context, "Sms Tracker : Silent")
                logRepository.log(
                    ActivityLogEntry(
                        timestampMs = System.currentTimeMillis(),
                        category = LogCategory.TRIGGER,
                        severity = LogSeverity.INFO,
                        eventType = LogEventTypes.ACTION_SILENT,
                        title = "Silent Mode Activated",
                        summary = "Triggered by SMS from $senderPhone",
                        triggerSource = LogTriggerSources.SMS,
                        phoneNumber = senderPhone,
                        outcome = LogOutcomes.SUCCESS
                    )
                )
            }

            CommandAction.SetRingerMaxVolume -> {
                val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
                audioManager.ringerMode = AudioManager.RINGER_MODE_NORMAL
                val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_RING)
                audioManager.setStreamVolume(AudioManager.STREAM_RING, maxVol, 0)
                showToast(context, "Sms Tracker : Ring volume restored")
                logRepository.log(
                    ActivityLogEntry(
                        timestampMs = System.currentTimeMillis(),
                        category = LogCategory.TRIGGER,
                        severity = LogSeverity.INFO,
                        eventType = LogEventTypes.ACTION_VOLUME_MAX,
                        title = "Max Ring Volume Activated",
                        summary = "Triggered by SMS from $senderPhone",
                        triggerSource = LogTriggerSources.SMS,
                        phoneNumber = senderPhone,
                        outcome = LogOutcomes.SUCCESS,
                        metadataJson = SqliteActivityLogRepository.encodeMetadata(
                            "STREAM_RING" to "$maxVol / $maxVol"
                        )
                    )
                )
            }

            CommandAction.SetRingerVibrate -> {
                val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
                audioManager.ringerMode = AudioManager.RINGER_MODE_VIBRATE
                showToast(context, "Sms Tracker : Vibrate")
                logRepository.log(
                    ActivityLogEntry(
                        timestampMs = System.currentTimeMillis(),
                        category = LogCategory.TRIGGER,
                        severity = LogSeverity.INFO,
                        eventType = LogEventTypes.ACTION_VIBRATE,
                        title = "Vibrate Mode Activated",
                        summary = "Triggered by SMS from $senderPhone",
                        triggerSource = LogTriggerSources.SMS,
                        phoneNumber = senderPhone,
                        outcome = LogOutcomes.SUCCESS
                    )
                )
            }

            CommandAction.SendLocation -> requestSingleLocationAndReply(context, logRepository, senderPhone)

            CommandAction.SetLockWallpaper -> applyLockScreenWallpaper(context, repository, logRepository, senderPhone)
        }
    }

    private suspend fun requestSingleLocationAndReply(
        context: Context,
        logRepository: SqliteActivityLogRepository,
        phoneNo: String
    ) {
        val fineGranted = ActivityCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarseGranted = ActivityCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        if (!fineGranted && !coarseGranted) {
            Log.i(TAG, "Location permission not granted")
            logRepository.log(
                ActivityLogEntry(
                    timestampMs = System.currentTimeMillis(),
                    category = LogCategory.TRIGGER,
                    severity = LogSeverity.WARNING,
                    eventType = LogEventTypes.ACTION_LOCATION,
                    title = "Location Request Failed",
                    summary = "Location permission not granted",
                    triggerSource = LogTriggerSources.SMS,
                    phoneNumber = phoneNo,
                    outcome = LogOutcomes.FAILED_PERMISSION
                )
            )
            return
        }

        val locationManager =
            context.getSystemService(Context.LOCATION_SERVICE) as LocationManager

        val provider = when {
            locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER) ->
                LocationManager.NETWORK_PROVIDER
            locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER) ->
                LocationManager.GPS_PROVIDER
            else -> null
        }
        if (provider == null) {
            Log.w(TAG, "No enabled location provider available")
            logRepository.log(
                ActivityLogEntry(
                    timestampMs = System.currentTimeMillis(),
                    category = LogCategory.TRIGGER,
                    severity = LogSeverity.WARNING,
                    eventType = LogEventTypes.ACTION_LOCATION,
                    title = "Location Request Failed",
                    summary = "No enabled location provider (GPS / Network)",
                    triggerSource = LogTriggerSources.SMS,
                    phoneNumber = phoneNo,
                    outcome = LogOutcomes.FAILED_NO_PROVIDER
                )
            )
            return
        }

        withContext(Dispatchers.Main) {
            val listener = object : LocationListener {
                override fun onLocationChanged(location: Location) {
                    val mapsUrl =
                        "https://www.google.com/maps/search/?api=1&query=${location.latitude},${location.longitude}"
                    Toast.makeText(context, "$phoneNo Requested Location", Toast.LENGTH_LONG).show()
                    val smsScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
                    smsScope.launch {
                        logRepository.log(
                            ActivityLogEntry(
                                timestampMs = System.currentTimeMillis(),
                                category = LogCategory.TRIGGER,
                                severity = LogSeverity.INFO,
                                eventType = LogEventTypes.ACTION_LOCATION,
                                title = "Location Captured",
                                summary = "Provider: $provider · Replying to $phoneNo",
                                triggerSource = LogTriggerSources.SMS,
                                phoneNumber = phoneNo,
                                outcome = LogOutcomes.SUCCESS,
                                metadataJson = SqliteActivityLogRepository.encodeMetadata(
                                    "Provider" to provider,
                                    "Latitude" to location.latitude.toString(),
                                    "Longitude" to location.longitude.toString(),
                                    "Accuracy" to if (location.hasAccuracy()) "${location.accuracy.toInt()}m" else null
                                )
                            )
                        )
                        sendSms(context, logRepository, phoneNo, mapsUrl)
                    }
                    runCatching { locationManager.removeUpdates(this) }
                }

                @Deprecated("Deprecated in Java")
                override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit
                override fun onProviderEnabled(provider: String) = Unit
                override fun onProviderDisabled(provider: String) = Unit
            }

            try {
                locationManager.requestLocationUpdates(
                    provider,
                    2000L,
                    10f,
                    listener,
                    Looper.getMainLooper()
                )
            } catch (e: SecurityException) {
                Log.w(TAG, "Location permission revoked before requestLocationUpdates", e)
                CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                    logRepository.log(
                        ActivityLogEntry(
                            timestampMs = System.currentTimeMillis(),
                            category = LogCategory.TRIGGER,
                            severity = LogSeverity.WARNING,
                            eventType = LogEventTypes.ACTION_LOCATION,
                            title = "Location Request Failed",
                            summary = "Location permission revoked",
                            triggerSource = LogTriggerSources.SMS,
                            phoneNumber = phoneNo,
                            outcome = LogOutcomes.FAILED_PERMISSION
                        )
                    )
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to request location updates", e)
                CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                    logRepository.log(
                        ActivityLogEntry(
                            timestampMs = System.currentTimeMillis(),
                            category = LogCategory.TRIGGER,
                            severity = LogSeverity.WARNING,
                            eventType = LogEventTypes.ACTION_LOCATION,
                            title = "Location Request Failed",
                            summary = e.message ?: "Location provider error",
                            triggerSource = LogTriggerSources.SMS,
                            phoneNumber = phoneNo,
                            outcome = LogOutcomes.FAILED_ERROR
                        )
                    )
                }
            }
        }
    }

    private suspend fun applyLockScreenWallpaper(
        context: Context,
        repository: DataStoreSettingsRepository,
        logRepository: SqliteActivityLogRepository,
        senderPhone: String
    ) {
        val file = repository.getWallpaperFile()
        if (!file.exists()) {
            Log.w(TAG, "Wallpaper file missing: ${file.absolutePath}")
            logRepository.log(
                ActivityLogEntry(
                    timestampMs = System.currentTimeMillis(),
                    category = LogCategory.TRIGGER,
                    severity = LogSeverity.WARNING,
                    eventType = LogEventTypes.ACTION_WALLPAPER,
                    title = "Lock Screen Wallpaper Failed",
                    summary = "Wallpaper image not generated yet",
                    triggerSource = LogTriggerSources.SMS,
                    phoneNumber = senderPhone,
                    outcome = LogOutcomes.FAILED_MISSING_FILE
                )
            )
            return
        }
        val bitmap = try {
            BitmapFactory.decodeFile(file.absolutePath)
        } catch (e: OutOfMemoryError) {
            Log.e(TAG, "Out of memory decoding wallpaper", e)
            logRepository.log(
                ActivityLogEntry(
                    timestampMs = System.currentTimeMillis(),
                    category = LogCategory.TRIGGER,
                    severity = LogSeverity.ALERT,
                    eventType = LogEventTypes.ACTION_WALLPAPER,
                    title = "Lock Screen Wallpaper Error",
                    summary = "Out of memory decoding wallpaper image",
                    triggerSource = LogTriggerSources.SMS,
                    phoneNumber = senderPhone,
                    outcome = LogOutcomes.FAILED_ERROR
                )
            )
            return
        } ?: return
        val manager = WallpaperManager.getInstance(context)
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                manager.setBitmap(bitmap, null, true, WallpaperManager.FLAG_LOCK)
            } else {
                manager.setBitmap(bitmap)
            }
            showToast(context, "Wallpaper changed")
            logRepository.log(
                ActivityLogEntry(
                    timestampMs = System.currentTimeMillis(),
                    category = LogCategory.TRIGGER,
                    severity = LogSeverity.INFO,
                    eventType = LogEventTypes.ACTION_WALLPAPER,
                    title = "Lock Screen Wallpaper Applied",
                    summary = "Triggered by SMS from $senderPhone",
                    triggerSource = LogTriggerSources.SMS,
                    phoneNumber = senderPhone,
                    outcome = LogOutcomes.SUCCESS,
                    metadataJson = SqliteActivityLogRepository.encodeMetadata(
                        "File" to file.name,
                        "Flag" to if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) "FLAG_LOCK" else "DEFAULT"
                    )
                )
            )
        } catch (e: Exception) {
            Log.e(TAG, "Failed to set wallpaper", e)
            logRepository.log(
                ActivityLogEntry(
                    timestampMs = System.currentTimeMillis(),
                    category = LogCategory.TRIGGER,
                    severity = LogSeverity.ALERT,
                    eventType = LogEventTypes.ACTION_WALLPAPER,
                    title = "Lock Screen Wallpaper Error",
                    summary = e.message ?: "Unexpected wallpaper error",
                    triggerSource = LogTriggerSources.SMS,
                    phoneNumber = senderPhone,
                    outcome = LogOutcomes.FAILED_ERROR
                )
            )
        }
    }

    private suspend fun sendSms(
        context: Context,
        logRepository: SqliteActivityLogRepository,
        phoneNo: String,
        msg: String
    ) {
        if (ActivityCompat.checkSelfPermission(
                context,
                Manifest.permission.SEND_SMS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            Log.w(TAG, "SEND_SMS permission not granted")
            logRepository.log(
                ActivityLogEntry(
                    timestampMs = System.currentTimeMillis(),
                    category = LogCategory.SMS_OUT,
                    severity = LogSeverity.WARNING,
                    eventType = LogEventTypes.SMS_SEND_FAILED,
                    title = "Location SMS Reply Blocked",
                    summary = "SEND_SMS permission not granted for $phoneNo",
                    triggerSource = LogTriggerSources.SMS,
                    phoneNumber = phoneNo,
                    messageText = msg,
                    outcome = LogOutcomes.FAILED_PERMISSION
                )
            )
            return
        }
        try {
            val smsManager = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                context.getSystemService(SmsManager::class.java)
            } else {
                @Suppress("DEPRECATION")
                SmsManager.getDefault()
            }
            smsManager?.sendTextMessage(phoneNo, null, msg, null, null)
            logRepository.log(
                ActivityLogEntry(
                    timestampMs = System.currentTimeMillis(),
                    category = LogCategory.SMS_OUT,
                    severity = LogSeverity.INFO,
                    eventType = LogEventTypes.SMS_SENT,
                    title = "Location SMS Reply Sent",
                    summary = "To $phoneNo · Google Maps link sent",
                    triggerSource = LogTriggerSources.SMS,
                    phoneNumber = phoneNo,
                    messageText = msg,
                    outcome = LogOutcomes.SENT
                )
            )
        } catch (e: Exception) {
            Log.e(TAG, "Failed to send SMS", e)
            logRepository.log(
                ActivityLogEntry(
                    timestampMs = System.currentTimeMillis(),
                    category = LogCategory.SMS_OUT,
                    severity = LogSeverity.ALERT,
                    eventType = LogEventTypes.SMS_SEND_FAILED,
                    title = "Location SMS Reply Failed",
                    summary = e.message ?: "Failed to send SMS to $phoneNo",
                    triggerSource = LogTriggerSources.SMS,
                    phoneNumber = phoneNo,
                    messageText = msg,
                    outcome = LogOutcomes.FAILED_ERROR
                )
            )
        }
    }

    private suspend fun showToast(context: Context, message: String) {
        withContext(Dispatchers.Main) {
            Toast.makeText(context, message, Toast.LENGTH_LONG).show()
        }
    }

    companion object {
        private const val TAG = "SmsBroadcastReceiver"
    }
}
