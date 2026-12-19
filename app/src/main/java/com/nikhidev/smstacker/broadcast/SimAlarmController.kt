package com.nikhidev.smstacker.broadcast

import android.Manifest
import android.app.KeyguardManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.Log
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.nikhidev.smstacker.MainActivity
import com.nikhidev.smstacker.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Manages the SIM removal alarm: looping MediaPlayer playback on USAGE_ALARM,
 * max-volume enforcement against volume-down attempts, optional rear flashlight strobe,
 * and an ongoing notification with an unlock-guarded Stop action.
 */
object SimAlarmController {

    private const val TAG = "SimAlarmController"
    const val ACTION_STOP_SIM_ALARM = "com.nikhidev.smstacker.ACTION_STOP_SIM_ALARM"
    private const val CHANNEL_ID = "sim_removal_alarm_channel"
    private const val NOTIFICATION_ID = 4004
    private const val VOLUME_CHANGED_ACTION = "android.media.VOLUME_CHANGED_ACTION"

    private val _isAlarmActive = MutableStateFlow(false)
    val isAlarmActive: StateFlow<Boolean> = _isAlarmActive.asStateFlow()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var mediaPlayer: MediaPlayer? = null
    private var strobeJob: Job? = null
    private var volumeReceiver: BroadcastReceiver? = null
    private var volumeObserver: ContentObserver? = null
    private var torchCameraId: String? = null

    @Synchronized
    fun startAlarm(
        context: Context,
        alarmUriString: String?,
        flashlightEnabled: Boolean
    ) {
        val appContext = context.applicationContext
        enforceMaxVolume(appContext)
        startMediaPlayer(appContext, alarmUriString)
        registerVolumeEnforcement(appContext)

        if (flashlightEnabled) {
            startFlashlightStrobe(appContext)
        } else {
            stopFlashlightStrobe(appContext)
        }

        postOngoingNotification(appContext)
        _isAlarmActive.value = true
    }

    /**
     * Stops the alarm only if the device is unlocked.
     * Returns true if stopped, false if blocked because the device is still locked.
     */
    @Synchronized
    fun stopAlarm(context: Context): Boolean {
        val appContext = context.applicationContext
        val keyguardManager = appContext.getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
        if (keyguardManager.isKeyguardLocked) {
            Log.i(TAG, "Stop requested while locked; ignoring")
            return false
        }

        stopMediaPlayer()
        unregisterVolumeEnforcement(appContext)
        stopFlashlightStrobe(appContext)
        cancelNotification(appContext)
        _isAlarmActive.value = false
        return true
    }

    private fun enforceMaxVolume(context: Context) {
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val notificationManager =
            context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        try {
            if (notificationManager.isNotificationPolicyAccessGranted) {
                audioManager.ringerMode = AudioManager.RINGER_MODE_NORMAL
                audioManager.setStreamVolume(
                    AudioManager.STREAM_RING,
                    audioManager.getStreamMaxVolume(AudioManager.STREAM_RING),
                    0
                )
            }
            audioManager.setStreamVolume(
                AudioManager.STREAM_ALARM,
                audioManager.getStreamMaxVolume(AudioManager.STREAM_ALARM),
                0
            )
        } catch (e: Exception) {
            Log.e(TAG, "Failed to enforce max volume", e)
        }
    }

    private fun startMediaPlayer(context: Context, alarmUriString: String?) {
        stopMediaPlayer()
        val candidates = buildList {
            if (!alarmUriString.isNullOrBlank()) {
                runCatching { Uri.parse(alarmUriString) }.getOrNull()?.let { add(it) }
            }
            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)?.let { add(it) }
            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)?.let { add(it) }
        }

        for (uri in candidates) {
            val player = MediaPlayer()
            try {
                player.setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                player.setDataSource(context, uri)
                player.isLooping = true
                player.prepare()
                player.start()
                mediaPlayer = player
                return
            } catch (e: Exception) {
                Log.w(TAG, "Failed to play alarm URI $uri, trying fallback", e)
                runCatching { player.release() }
            }
        }
    }

    private fun stopMediaPlayer() {
        mediaPlayer?.let { player ->
            runCatching {
                if (player.isPlaying) player.stop()
            }
            runCatching { player.release() }
        }
        mediaPlayer = null
    }

    private fun registerVolumeEnforcement(context: Context) {
        unregisterVolumeEnforcement(context)

        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                if (_isAlarmActive.value) {
                    enforceMaxVolume(context)
                }
            }
        }
        runCatching {
            ContextCompat.registerReceiver(
                context,
                receiver,
                IntentFilter(VOLUME_CHANGED_ACTION),
                ContextCompat.RECEIVER_EXPORTED
            )
            volumeReceiver = receiver
        }

        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                if (_isAlarmActive.value) {
                    enforceMaxVolume(context)
                }
            }
        }
        runCatching {
            context.contentResolver.registerContentObserver(
                Settings.System.CONTENT_URI,
                true,
                observer
            )
            volumeObserver = observer
        }
    }

    private fun unregisterVolumeEnforcement(context: Context) {
        volumeReceiver?.let { receiver ->
            runCatching { context.unregisterReceiver(receiver) }
        }
        volumeReceiver = null

        volumeObserver?.let { observer ->
            runCatching { context.contentResolver.unregisterContentObserver(observer) }
        }
        volumeObserver = null
    }

    private fun startFlashlightStrobe(context: Context) {
        stopFlashlightStrobe(context)
        val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager ?: return
        val cameraId = runCatching {
            cameraManager.cameraIdList.firstOrNull { id ->
                val chars = cameraManager.getCameraCharacteristics(id)
                val hasFlash = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                val isBack = chars.get(CameraCharacteristics.LENS_FACING) ==
                    CameraCharacteristics.LENS_FACING_BACK
                hasFlash && isBack
            } ?: cameraManager.cameraIdList.firstOrNull { id ->
                cameraManager.getCameraCharacteristics(id)
                    .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
        }.getOrNull() ?: return

        torchCameraId = cameraId
        strobeJob = scope.launch(Dispatchers.Default) {
            var torchOn = false
            while (isActive) {
                torchOn = !torchOn
                runCatching { cameraManager.setTorchMode(cameraId, torchOn) }
                delay(300L)
            }
        }
    }

    private fun stopFlashlightStrobe(context: Context) {
        strobeJob?.cancel()
        strobeJob = null
        val cameraId = torchCameraId
        torchCameraId = null
        if (cameraId != null) {
            val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
            runCatching { cameraManager?.setTorchMode(cameraId, false) }
        }
    }

    private fun postOngoingNotification(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ActivityCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            Log.w(TAG, "POST_NOTIFICATIONS not granted; cannot post alarm notification")
            return
        }

        val notificationManager =
            context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "SIM Removal Alarm",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Persistent alert when physical SIM card removal is detected"
            }
            notificationManager.createNotificationChannel(channel)
        }

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openAppPendingIntent = PendingIntent.getActivity(
            context,
            0,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(context, SimStateReceiver::class.java).apply {
            action = ACTION_STOP_SIM_ALARM
        }
        val stopPendingIntent = PendingIntent.getBroadcast(
            context,
            1,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_baseline_phonelink_lock_24)
            .setContentTitle("SIM Card Removed!")
            .setContentText("Unlock your phone and tap Stop to silence the alarm.")
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setOngoing(true)
            .setAutoCancel(false)
            .setContentIntent(openAppPendingIntent)
            .addAction(0, "Stop", stopPendingIntent)
            .build()

        notificationManager.notify(NOTIFICATION_ID, notification)
    }

    private fun cancelNotification(context: Context) {
        val notificationManager =
            context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.cancel(NOTIFICATION_ID)
    }
}
