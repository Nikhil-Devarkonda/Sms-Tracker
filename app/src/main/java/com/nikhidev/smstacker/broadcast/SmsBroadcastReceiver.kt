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
import com.nikhidev.smstacker.data.DataStoreSettingsRepository
import com.nikhidev.smstacker.domain.CommandAction
import com.nikhidev.smstacker.domain.SmsCommandProcessor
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
        val repository = DataStoreSettingsRepository(context.applicationContext)

        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val settings = repository.settingsFlow.first()
                for (sms in messages) {
                    val sender = sms.displayOriginatingAddress ?: continue
                    val body = sms.displayMessageBody ?: continue
                    val actions = SmsCommandProcessor.evaluate(body, settings)
                    for (action in actions) {
                        executeAction(context.applicationContext, repository, action, sender)
                    }
                    Log.i(TAG, "senderNum: $sender; actions: $actions")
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
        action: CommandAction,
        senderPhone: String
    ) {
        when (action) {
            CommandAction.SetRingerSilent -> {
                val notificationManager =
                    context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                if (!notificationManager.isNotificationPolicyAccessGranted) {
                    Log.w(TAG, "DND policy access not granted; skipping silent mode")
                    return
                }
                val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
                audioManager.ringerMode = AudioManager.RINGER_MODE_SILENT
                showToast(context, "Sms Tracker : Silent")
            }

            CommandAction.SetRingerMaxVolume -> {
                val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
                audioManager.ringerMode = AudioManager.RINGER_MODE_NORMAL
                audioManager.setStreamVolume(
                    AudioManager.STREAM_RING,
                    audioManager.getStreamMaxVolume(AudioManager.STREAM_RING),
                    0
                )
                showToast(context, "Sms Tracker : Ring volume restored")
            }

            CommandAction.SetRingerVibrate -> {
                val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
                audioManager.ringerMode = AudioManager.RINGER_MODE_VIBRATE
                showToast(context, "Sms Tracker : Vibrate")
            }

            CommandAction.SendLocation -> requestSingleLocationAndReply(context, senderPhone)

            CommandAction.SetLockWallpaper -> applyLockScreenWallpaper(context, repository)
        }
    }

    private suspend fun requestSingleLocationAndReply(context: Context, phoneNo: String) {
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
            return
        }

        withContext(Dispatchers.Main) {
            val listener = object : LocationListener {
                override fun onLocationChanged(location: Location) {
                    val mapsUrl =
                        "https://www.google.com/maps/search/?api=1&query=${location.latitude},${location.longitude}"
                    Toast.makeText(context, "$phoneNo Requested Location", Toast.LENGTH_LONG).show()
                    sendSms(context, phoneNo, mapsUrl)
                    locationManager.removeUpdates(this)
                }

                @Deprecated("Deprecated in Java")
                override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit
                override fun onProviderEnabled(provider: String) = Unit
                override fun onProviderDisabled(provider: String) = Unit
            }

            locationManager.requestLocationUpdates(
                provider,
                2000L,
                10f,
                listener,
                Looper.getMainLooper()
            )
        }
    }

    private suspend fun applyLockScreenWallpaper(
        context: Context,
        repository: DataStoreSettingsRepository
    ) {
        val file = repository.getWallpaperFile()
        if (!file.exists()) {
            Log.w(TAG, "Wallpaper file missing: ${file.absolutePath}")
            return
        }
        val bitmap = BitmapFactory.decodeFile(file.absolutePath) ?: return
        val manager = WallpaperManager.getInstance(context)
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                manager.setBitmap(bitmap, null, true, WallpaperManager.FLAG_LOCK)
            } else {
                manager.setBitmap(bitmap)
            }
            showToast(context, "Wallpaper changed")
        } catch (e: Exception) {
            Log.e(TAG, "Failed to set wallpaper", e)
        }
    }

    private fun sendSms(context: Context, phoneNo: String, msg: String) {
        if (ActivityCompat.checkSelfPermission(
                context,
                Manifest.permission.SEND_SMS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            Log.w(TAG, "SEND_SMS permission not granted")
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
        } catch (e: Exception) {
            Log.e(TAG, "Failed to send SMS", e)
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
