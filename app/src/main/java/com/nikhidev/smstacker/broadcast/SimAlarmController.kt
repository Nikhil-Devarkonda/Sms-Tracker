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
import com.nikhidev.smstacker.data.ActivityLogEntry
import com.nikhidev.smstacker.data.LogCategory
import com.nikhidev.smstacker.data.LogEventTypes
import com.nikhidev.smstacker.data.LogOutcomes
import com.nikhidev.smstacker.data.LogSeverity
import com.nikhidev.smstacker.data.LogTriggerSources
import com.nikhidev.smstacker.data.SqliteActivityLogRepository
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
    private val logScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var mediaPlayer: MediaPlayer? = null
    private var strobeJob: Job? = null
    private var volumeReceiver: BroadcastReceiver? = null
    private var volumeObserver: ContentObserver? = null
    private var torchCameraId: String? = null

    @Volatile
    private var volumeSnapBackLoggedForSession = false

    @Synchronized
    fun startAlarm(
        context: Context,
        alarmUriString: String?,
        flashlightEnabled: Boolean,
        alarmName: String = "System Default",
        simulated: Boolean = false
    ) {
        val appContext = context.applicationContext
        volumeSnapBackLoggedForSession = false
        enforceMaxVolume(appContext, isVolumeSnapBack = false)
        startMediaPlayer(appContext, alarmUriString)
        registerVolumeEnforcement(appContext)

        if (flashlightEnabled) {
            startFlashlightStrobe(appContext)
        } else {
            stopFlashlightStrobe(appContext)
        }

        val notifPosted = postOngoingNotification(appContext)
        _isAlarmActive.value = true

        logAsync(
            appContext,
            ActivityLogEntry(
                timestampMs = System.currentTimeMillis(),
                category = LogCategory.TRIGGER,
                severity = LogSeverity.ALERT,
                eventType = LogEventTypes.ALARM_STARTED,
                title = "SIM Removal Alarm Started",
                summary = "Playing \"$alarmName\" at max volume · Flashlight ${if (flashlightEnabled) "ON" else "OFF"}",
                triggerSource = LogTriggerSources.SIM_REMOVAL,
                outcome = LogOutcomes.SUCCESS,
                deviceContext = if (notifPosted) "Ongoing notification posted" else "Notification permission missing",
                metadataJson = buildMeta(
                    simulated = simulated,
                    "Alarm Sound" to alarmName,
                    "Flashlight" to if (flashlightEnabled) "Enabled" else "Disabled",
                    "Notification" to if (notifPosted) "Posted (ID $NOTIFICATION_ID)" else "Not posted"
                )
            )
        )
    }

    /**
     * Stops the alarm only if the device is unlocked (unless forceAssumeLocked is used by Simulator).
     * Returns true if stopped, false if blocked because the device is still locked.
     */
    @Synchronized
    fun stopAlarm(
        context: Context,
        source: String = LogTriggerSources.USER_IN_APP,
        simulated: Boolean = false,
        forceAssumeLocked: Boolean = false
    ): Boolean {
        val appContext = context.applicationContext
        val keyguardManager = appContext.getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
        if (forceAssumeLocked || keyguardManager.isKeyguardLocked) {
            Log.i(TAG, "Stop requested while locked; ignoring")
            logAsync(
                appContext,
                ActivityLogEntry(
                    timestampMs = System.currentTimeMillis(),
                    category = LogCategory.TRIGGER,
                    severity = LogSeverity.WARNING,
                    eventType = LogEventTypes.ALARM_STOP_BLOCKED,
                    title = "Stop Alarm Blocked",
                    summary = if (forceAssumeLocked) {
                        "Simulated stop requested while phone treated as locked"
                    } else {
                        "Stop requested while phone was still locked"
                    },
                    triggerSource = source,
                    outcome = LogOutcomes.BLOCKED_LOCKED,
                    deviceContext = "Locked · Alarm kept ringing",
                    metadataJson = buildMeta(simulated)
                )
            )
            return false
        }

        stopMediaPlayer()
        unregisterVolumeEnforcement(appContext)
        stopFlashlightStrobe(appContext)
        cancelNotification(appContext)
        _isAlarmActive.value = false
        volumeSnapBackLoggedForSession = false

        logAsync(
            appContext,
            ActivityLogEntry(
                timestampMs = System.currentTimeMillis(),
                category = LogCategory.TRIGGER,
                severity = LogSeverity.INFO,
                eventType = LogEventTypes.ALARM_STOPPED,
                title = "SIM Alarm Stopped",
                summary = if (source == LogTriggerSources.NOTIFICATION) {
                    "Stopped from notification after device unlocked"
                } else {
                    "Stopped from in-app banner after device unlocked"
                },
                triggerSource = source,
                outcome = LogOutcomes.SUCCESS,
                deviceContext = "Unlocked · Torch Off",
                metadataJson = buildMeta(simulated)
            )
        )
        return true
    }

    @Synchronized
    fun previewAlarmSoundOnly(
        context: Context,
        alarmUriString: String?,
        alarmName: String = "System Default",
        simulated: Boolean = true
    ) {
        val appContext = context.applicationContext
        startMediaPlayer(appContext, alarmUriString)
        logAsync(
            appContext,
            ActivityLogEntry(
                timestampMs = System.currentTimeMillis(),
                category = LogCategory.TRIGGER,
                severity = LogSeverity.INFO,
                eventType = LogEventTypes.ALARM_STARTED,
                title = "Alarm Sound Test Started",
                summary = "Previewing \"$alarmName\" (sound only)",
                triggerSource = LogTriggerSources.SIM_REMOVAL,
                outcome = LogOutcomes.SUCCESS,
                metadataJson = buildMeta(simulated, "Component" to "Sound Only", "Alarm Sound" to alarmName)
            )
        )
    }

    @Synchronized
    fun stopAlarmSoundPreview() {
        stopMediaPlayer()
    }

    fun testFlashlightStrobe(
        context: Context,
        durationMs: Long = 3_000L,
        simulated: Boolean = true
    ) {
        val appContext = context.applicationContext
        startFlashlightStrobe(appContext)
        logAsync(
            appContext,
            ActivityLogEntry(
                timestampMs = System.currentTimeMillis(),
                category = LogCategory.TRIGGER,
                severity = LogSeverity.INFO,
                eventType = LogEventTypes.ALARM_STARTED,
                title = "Flashlight Strobe Test",
                summary = "Rear torch strobe for ${durationMs / 1000}s",
                triggerSource = LogTriggerSources.SIM_REMOVAL,
                outcome = LogOutcomes.SUCCESS,
                metadataJson = buildMeta(simulated, "Component" to "Flashlight Strobe", "Duration" to "${durationMs}ms")
            )
        )
        scope.launch {
            delay(durationMs)
            if (!_isAlarmActive.value) {
                stopFlashlightStrobe(appContext)
            }
        }
    }

    fun testOngoingNotification(
        context: Context,
        simulated: Boolean = true
    ): Boolean {
        val appContext = context.applicationContext
        val posted = postOngoingNotification(appContext)
        logAsync(
            appContext,
            ActivityLogEntry(
                timestampMs = System.currentTimeMillis(),
                category = LogCategory.TRIGGER,
                severity = if (posted) LogSeverity.INFO else LogSeverity.WARNING,
                eventType = if (posted) LogEventTypes.ALARM_STARTED else LogEventTypes.ALARM_NOTIFICATION_FAILED,
                title = if (posted) "Alarm Notification Test Posted" else "Alarm Notification Blocked",
                summary = if (posted) "Posted ongoing Stop notification (ID $NOTIFICATION_ID)" else "POST_NOTIFICATIONS permission not granted",
                triggerSource = LogTriggerSources.SIM_REMOVAL,
                outcome = if (posted) LogOutcomes.SUCCESS else LogOutcomes.FAILED_PERMISSION,
                metadataJson = buildMeta(simulated, "Component" to "Notification")
            )
        )
        return posted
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

    private fun enforceMaxVolume(context: Context, isVolumeSnapBack: Boolean) {
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val notificationManager =
            context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        try {
            val maxAlarm = audioManager.getStreamMaxVolume(AudioManager.STREAM_ALARM)
            val currentAlarm = audioManager.getStreamVolume(AudioManager.STREAM_ALARM)
            val maxRing = audioManager.getStreamMaxVolume(AudioManager.STREAM_RING)
            val currentRing = audioManager.getStreamVolume(AudioManager.STREAM_RING)

            if (notificationManager.isNotificationPolicyAccessGranted) {
                audioManager.ringerMode = AudioManager.RINGER_MODE_NORMAL
                audioManager.setStreamVolume(AudioManager.STREAM_RING, maxRing, 0)
            }
            audioManager.setStreamVolume(AudioManager.STREAM_ALARM, maxAlarm, 0)

            val wasLowered = currentAlarm < maxAlarm ||
                (notificationManager.isNotificationPolicyAccessGranted && currentRing < maxRing)
            if (isVolumeSnapBack && wasLowered && !volumeSnapBackLoggedForSession) {
                volumeSnapBackLoggedForSession = true
                logAsync(
                    context,
                    ActivityLogEntry(
                        timestampMs = System.currentTimeMillis(),
                        category = LogCategory.TRIGGER,
                        severity = LogSeverity.WARNING,
                        eventType = LogEventTypes.ALARM_VOLUME_SNAPBACK,
                        title = "Volume Lowering Blocked",
                        summary = "Forced alarm volume back to max (logged once per session)",
                        triggerSource = LogTriggerSources.SYSTEM,
                        outcome = LogOutcomes.SUCCESS,
                        deviceContext = "STREAM_ALARM → $maxAlarm/$maxAlarm",
                        metadataJson = SqliteActivityLogRepository.encodeMetadata(
                            "Policy" to "Once per alarm session",
                            "STREAM_ALARM" to "$maxAlarm/$maxAlarm",
                            "STREAM_RING" to if (notificationManager.isNotificationPolicyAccessGranted) "$maxRing/$maxRing" else "No DND access"
                        )
                    )
                )
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to enforce max volume", e)
        }
    }

    private fun logAsync(context: Context, entry: ActivityLogEntry) {
        val repo = SqliteActivityLogRepository.getInstance(context)
        logScope.launch { repo.log(entry) }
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
                    enforceMaxVolume(context, isVolumeSnapBack = true)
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
                    enforceMaxVolume(context, isVolumeSnapBack = true)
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

    private fun postOngoingNotification(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ActivityCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            Log.w(TAG, "POST_NOTIFICATIONS not granted; cannot post alarm notification")
            logAsync(
                context,
                ActivityLogEntry(
                    timestampMs = System.currentTimeMillis(),
                    category = LogCategory.TRIGGER,
                    severity = LogSeverity.WARNING,
                    eventType = LogEventTypes.ALARM_NOTIFICATION_FAILED,
                    title = "Alarm Notification Blocked",
                    summary = "POST_NOTIFICATIONS permission not granted",
                    triggerSource = LogTriggerSources.SIM_REMOVAL,
                    outcome = LogOutcomes.FAILED_PERMISSION
                )
            )
            return false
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
        return true
    }

    private fun cancelNotification(context: Context) {
        val notificationManager =
            context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.cancel(NOTIFICATION_ID)
    }
}
