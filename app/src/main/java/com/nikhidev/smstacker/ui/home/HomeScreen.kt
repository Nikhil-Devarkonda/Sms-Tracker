package com.nikhidev.smstacker.ui.home

import android.Manifest
import android.app.Activity
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FactCheck
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SimCardAlert
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nikhidev.smstacker.R
import com.nikhidev.smstacker.broadcast.SimAlarmController
import com.nikhidev.smstacker.broadcast.SimStateReceiver
import com.nikhidev.smstacker.data.AppSettings
import com.nikhidev.smstacker.data.SimGuardSettings
import com.nikhidev.smstacker.data.SimTriggerCondition
import com.nikhidev.smstacker.data.SoundMode
import com.nikhidev.smstacker.ui.theme.GuardianAmber
import com.nikhidev.smstacker.ui.theme.GuardianEmerald
import com.nikhidev.smstacker.ui.theme.GuardianSky
import com.nikhidev.smstacker.ui.theme.GuardianTeal
import com.nikhidev.smstacker.ui.theme.SmsTrackerTheme

@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    onNavigateToSetWallpaper: () -> Unit,
    onNavigateToAbout: () -> Unit,
    onNavigateToLogs: () -> Unit = {},
    onNavigateToSimulator: () -> Unit = {},
    isDarkTheme: Boolean = false,
    onToggleTheme: () -> Unit = {}
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is HomeEvent.ShowMessage ->
                    Toast.makeText(context, event.message, Toast.LENGTH_SHORT).show()
            }
        }
    }

    val smsPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { /* User toggles switch again once granted */ }

    val dndSettingsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { /* User toggles silent switch again once granted */ }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        val fineGranted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarseGranted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val bgGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_BACKGROUND_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        when {
            (fineGranted || coarseGranted) && bgGranted -> {
                viewModel.setLocationEnabled(true)
            }
            (fineGranted || coarseGranted) && !bgGranted -> {
                Toast.makeText(
                    context,
                    "Please select 'Allow all the time' for location access",
                    Toast.LENGTH_LONG
                ).show()
            }
            else -> {
                Toast.makeText(
                    context,
                    "Location permission is required to enable Location SMS",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    val wallpaperPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { /* User toggles wallpaper switch again once granted */ }

    val simPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { /* User toggles SIM Guard switch again once granted */ }

    val ringtonePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            @Suppress("DEPRECATION")
            val uri = result.data?.getParcelableExtra<Uri>(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
            if (uri != null) {
                val title = runCatching {
                    RingtoneManager.getRingtone(context, uri)?.getTitle(context)
                }.getOrNull()?.takeIf { it.isNotBlank() } ?: "System Alarm"
                viewModel.setSimAlarm(uri.toString(), title)
            } else {
                viewModel.setSimAlarm(null, SimGuardSettings.DEFAULT_ALARM_NAME)
            }
        }
    }

    val audioDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            val displayName = resolveDisplayName(context, uri) ?: "Custom Audio"
            viewModel.setSimAlarm(uri.toString(), displayName)
        }
    }

    fun ensureSmsPermissions(): Boolean {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_SMS
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) {
            Toast.makeText(
                context,
                "SMS Read/Write permission is required to activate commands",
                Toast.LENGTH_SHORT
            ).show()
            smsPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.READ_SMS,
                    Manifest.permission.SEND_SMS,
                    Manifest.permission.RECEIVE_SMS
                )
            )
            return false
        }
        return true
    }

    fun ensureDndPermission(): Boolean {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (!nm.isNotificationPolicyAccessGranted) {
            Toast.makeText(context, "Please allow Do Not Disturb access", Toast.LENGTH_SHORT).show()
            runCatching {
                dndSettingsLauncher.launch(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
            }.onFailure {
                Toast.makeText(context, "Unable to open Do Not Disturb settings", Toast.LENGTH_SHORT).show()
            }
            return false
        }
        return true
    }

    fun ensureLocationPermissions(): Boolean {
        val fineGranted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarseGranted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val bgGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_BACKGROUND_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }

        if ((fineGranted || coarseGranted) && bgGranted) return true

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && (fineGranted || coarseGranted)) {
            Toast.makeText(
                context,
                "Please select 'Allow all the time' for background location",
                Toast.LENGTH_LONG
            ).show()
            locationPermissionLauncher.launch(
                arrayOf(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
            )
        } else {
            locationPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        }
        return false
    }

    fun ensureWallpaperPermission(): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            return true
        }
        val storageGranted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.WRITE_EXTERNAL_STORAGE
        ) == PackageManager.PERMISSION_GRANTED
        if (!storageGranted) {
            wallpaperPermissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
            return false
        }
        return true
    }

    fun ensureSimGuardPermissions(): Boolean {
        val phoneGranted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_PHONE_STATE
        ) == PackageManager.PERMISSION_GRANTED
        val notifGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        if (!phoneGranted || !notifGranted) {
            val missing = buildList {
                if (!phoneGranted) add(Manifest.permission.READ_PHONE_STATE)
                if (!notifGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    add(Manifest.permission.POST_NOTIFICATIONS)
                }
            }
            Toast.makeText(
                context,
                "Phone state & notification permissions are required for SIM Guard",
                Toast.LENGTH_SHORT
            ).show()
            simPermissionLauncher.launch(missing.toTypedArray())
            return false
        }
        return ensureDndPermission()
    }

    HomeScreenContent(
        uiState = uiState,
        onSoundToggle = { mode, enabled ->
            if (!enabled) {
                viewModel.setSoundEnabled(mode, false)
            } else {
                val smsOk = ensureSmsPermissions()
                val dndOk = if (mode == SoundMode.SILENT) ensureDndPermission() else true
                if (smsOk && dndOk) {
                    viewModel.setSoundEnabled(mode, true)
                }
            }
        },
        onSoundCommandChange = viewModel::updateSoundCommand,
        onLocationToggle = { enabled ->
            if (!enabled) {
                viewModel.setLocationEnabled(false)
            } else if (ensureSmsPermissions() && ensureLocationPermissions()) {
                viewModel.setLocationEnabled(true)
            }
        },
        onWallpaperToggle = { enabled ->
            if (!enabled) {
                viewModel.setWallpaperEnabled(false)
            } else if (ensureSmsPermissions() && ensureWallpaperPermission()) {
                viewModel.setWallpaperEnabled(true)
            }
        },
        onFindPhoneCommandChange = viewModel::updateFindPhoneCommand,
        onSimRemovalToggle = { enabled ->
            if (!enabled) {
                viewModel.setSimRemovalEnabled(false)
            } else if (ensureSimGuardPermissions()) {
                val baseline = SimStateReceiver.readSlotStates(context)
                val trustedIds = SimStateReceiver.readActiveSubscriptionIds(context)
                viewModel.setSimRemovalEnabled(
                    enabled = true,
                    baselineStates = baseline,
                    trustedSubscriptionIds = trustedIds
                )
            }
        },
        onSimTriggerConditionChange = viewModel::setSimTriggerCondition,
        onPickSystemAlarm = {
            val intent = Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
                putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALARM)
                putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
                putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
                uiState.settings.simGuard.simAlarmUri?.let { raw ->
                    putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, Uri.parse(raw))
                }
            }
            runCatching {
                ringtonePickerLauncher.launch(intent)
            }.onFailure {
                Toast.makeText(context, "No alarm sound picker available", Toast.LENGTH_SHORT).show()
            }
        },
        onPickCustomAudio = {
            runCatching {
                audioDocumentLauncher.launch(arrayOf("audio/*"))
            }.onFailure {
                Toast.makeText(context, "No file picker available", Toast.LENGTH_SHORT).show()
            }
        },
        onResetAlarmDefault = {
            viewModel.setSimAlarm(null, SimGuardSettings.DEFAULT_ALARM_NAME)
        },
        onSimFlashlightToggle = viewModel::setSimFlashlightEnabled,
        onSimSwapSmsToggle = { enabled ->
            if (!enabled) {
                viewModel.setSimSwapSmsEnabled(false)
            } else if (ensureSmsPermissions() && ensureLocationPermissions() && ensureSimGuardPermissions()) {
                val trustedIds = SimStateReceiver.readActiveSubscriptionIds(context)
                viewModel.setSimSwapSmsEnabled(true, trustedIds)
            }
        },
        onTrustedContactChange = viewModel::setTrustedContactNumber,
        onStopSimAlarm = {
            viewModel.stopSimAlarm { SimAlarmController.stopAlarm(context) }
        },
        onNavigateToSetWallpaper = onNavigateToSetWallpaper,
        onNavigateToAbout = onNavigateToAbout,
        onNavigateToLogs = onNavigateToLogs,
        onNavigateToSimulator = onNavigateToSimulator,
        isDarkTheme = isDarkTheme,
        onToggleTheme = onToggleTheme
    )
}

private fun resolveDisplayName(context: Context, uri: Uri): String? {
    return runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) cursor.getString(idx) else null
                } else {
                    null
                }
            }
    }.getOrNull()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreenContent(
    uiState: HomeUiState,
    onSoundToggle: (SoundMode, Boolean) -> Unit,
    onSoundCommandChange: (SoundMode, String) -> Unit,
    onLocationToggle: (Boolean) -> Unit,
    onWallpaperToggle: (Boolean) -> Unit,
    onFindPhoneCommandChange: (String) -> Unit,
    onSimRemovalToggle: (Boolean) -> Unit = {},
    onSimTriggerConditionChange: (SimTriggerCondition) -> Unit = {},
    onPickSystemAlarm: () -> Unit = {},
    onPickCustomAudio: () -> Unit = {},
    onResetAlarmDefault: () -> Unit = {},
    onSimFlashlightToggle: (Boolean) -> Unit = {},
    onSimSwapSmsToggle: (Boolean) -> Unit = {},
    onTrustedContactChange: (String) -> Unit = {},
    onStopSimAlarm: () -> Unit = {},
    onNavigateToSetWallpaper: () -> Unit,
    onNavigateToAbout: () -> Unit,
    onNavigateToLogs: () -> Unit = {},
    onNavigateToSimulator: () -> Unit = {},
    isDarkTheme: Boolean = false,
    onToggleTheme: () -> Unit = {}
) {
    val sound = uiState.settings.soundVibrate
    val findPhone = uiState.settings.findPhone
    val simGuard = uiState.settings.simGuard
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    var selectedTab by remember { mutableIntStateOf(0) }

    val activeCommands = buildList {
        if (sound.silentEnabled) add("Silent: ${sound.silentCommand}")
        if (sound.volumeEnabled) add("Max Vol: ${sound.volumeCommand}")
        if (sound.vibrateEnabled) add("Vibrate: ${sound.vibrateCommand}")
        if (findPhone.locationEnabled) add("Location: ${findPhone.command}")
        if (findPhone.wallpaperEnabled) add("Wallpaper: ${findPhone.command}")
    }

    fun copyCommands() {
        val payload = if (activeCommands.isEmpty()) {
            "No active SMS commands"
        } else {
            activeCommands.joinToString("\n")
        }
        clipboardManager.setText(AnnotatedString(payload))
        Toast.makeText(context, "Active commands copied", Toast.LENGTH_SHORT).show()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .background(
                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                                    shape = RoundedCornerShape(10.dp)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Shield,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Column {
                            Text(
                                text = stringResource(id = R.string.app_name),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "GUARDIAN",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.sp,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                },
                actions = {
                    IconButton(
                        onClick = onToggleTheme,
                        modifier = Modifier.testTag("theme_toggle_button")
                    ) {
                        Icon(
                            imageVector = if (isDarkTheme) Icons.Default.LightMode else Icons.Default.DarkMode,
                            contentDescription = if (isDarkTheme) "Switch to Light Mode" else "Switch to Dark Mode"
                        )
                    }
                    IconButton(
                        onClick = onNavigateToSimulator,
                        modifier = Modifier.testTag("simulator_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Science,
                            contentDescription = "Simulator",
                            tint = GuardianAmber
                        )
                    }
                    IconButton(
                        onClick = onNavigateToLogs,
                        modifier = Modifier.testTag("logs_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.FactCheck,
                            contentDescription = "Activity Logs",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(
                        onClick = onNavigateToAbout,
                        modifier = Modifier.testTag("about_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = stringResource(id = R.string.About)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (uiState.isSimAlarmActive) {
                SimAlarmActiveBanner(onStopClick = onStopSimAlarm)
            }

            GuardianStatusHeader(
                activeCount = activeCommands.size,
                onCopyClick = ::copyCommands
            )

            PrimaryTabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("Audio", maxLines = 1) },
                    modifier = Modifier.testTag("tab_audio_alerts")
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("Recovery", maxLines = 1) },
                    modifier = Modifier.testTag("tab_recovery")
                )
                Tab(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    text = { Text("SIM Guard", maxLines = 1) },
                    modifier = Modifier.testTag("tab_sim_guard")
                )
            }

            when (selectedTab) {
                0 -> {
                    // Audio Alerts / Sound & Vibration Card
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CategoryHeader(
                                title = "Sound & Vibration",
                                badgeText = "AUDIO ALERTS",
                                accentColor = GuardianAmber
                            )

                            CommandToggleRow(
                                icon = Icons.Default.NotificationsOff,
                                iconTint = GuardianAmber,
                                label = "Silent Mode",
                                command = sound.silentCommand,
                                enabled = sound.silentEnabled,
                                switchTag = "switch_silent",
                                inputTag = "input_silent",
                                onToggle = { onSoundToggle(SoundMode.SILENT, it) },
                                onCommandChange = { onSoundCommandChange(SoundMode.SILENT, it) }
                            )

                            CommandToggleRow(
                                icon = Icons.AutoMirrored.Filled.VolumeUp,
                                iconTint = GuardianSky,
                                label = "Max Ring Volume",
                                command = sound.volumeCommand,
                                enabled = sound.volumeEnabled,
                                switchTag = "switch_volume",
                                inputTag = "input_volume",
                                onToggle = { onSoundToggle(SoundMode.VOLUME, it) },
                                onCommandChange = { onSoundCommandChange(SoundMode.VOLUME, it) }
                            )

                            CommandToggleRow(
                                icon = Icons.Default.Vibration,
                                iconTint = GuardianAmber,
                                label = "Vibrate Mode",
                                command = sound.vibrateCommand,
                                enabled = sound.vibrateEnabled,
                                switchTag = "switch_vibrate",
                                inputTag = "input_vibrate",
                                onToggle = { onSoundToggle(SoundMode.VIBRATE, it) },
                                onCommandChange = { onSoundCommandChange(SoundMode.VIBRATE, it) }
                            )
                        }
                    }

                    CommandCheatSheetCard(
                        activeCommands = activeCommands,
                        onCopyClick = ::copyCommands
                    )

                    HowItWorksCard(
                        tag = "how_it_works_audio",
                        bullets = listOf(
                            "Send your configured secret SMS code from any phone to switch ringer mode remotely.",
                            "Silent Mode requires Do Not Disturb access so the app can mute your phone.",
                            "Max Ring Volume forces the ringtone to full volume—even if your phone was on silent or vibrate.",
                            "Messages longer than 20 characters are ignored so normal conversations never trigger commands."
                        )
                    )
                }

                1 -> {
                    // Device Recovery / Find My Phone Card
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CategoryHeader(
                                title = "Find My Phone",
                                badgeText = "DEVICE RECOVERY",
                                accentColor = GuardianEmerald
                            )

                            DraftSaveField(
                                savedValue = findPhone.command,
                                label = "Trigger SMS Command",
                                inputTag = "input_find_phone",
                                saveTag = "save_find_phone",
                                allowEmpty = false,
                                onSave = onFindPhoneCommandChange
                            )

                            SimpleToggleRow(
                                icon = Icons.Default.MyLocation,
                                iconTint = GuardianEmerald,
                                label = "Send Location via SMS",
                                checked = findPhone.locationEnabled,
                                switchTag = "switch_location",
                                onCheckedChange = onLocationToggle
                            )

                            SimpleToggleRow(
                                icon = Icons.Default.Wallpaper,
                                iconTint = GuardianTeal,
                                label = "Change Lock Screen Wallpaper",
                                checked = findPhone.wallpaperEnabled,
                                switchTag = "switch_wallpaper",
                                onCheckedChange = onWallpaperToggle
                            )

                            Spacer(modifier = Modifier.height(2.dp))

                            Button(
                                onClick = onNavigateToSetWallpaper,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("btn_set_wallpaper")
                            ) {
                                Text(
                                    text = "Configure Wallpaper Message",
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }

                    CommandCheatSheetCard(
                        activeCommands = activeCommands,
                        onCopyClick = ::copyCommands
                    )

                    HowItWorksCard(
                        tag = "how_it_works_recovery",
                        bullets = listOf(
                            "Send your Find My Phone SMS command to trigger enabled recovery actions.",
                            "Send Location via SMS replies to the sender with a Google Maps link of your phone's GPS/network coordinates.",
                            "Change Lock Screen Wallpaper applies your custom lost-phone message to the lock screen so a finder knows who to call."
                        )
                    )
                }

                else -> {
                    SimGuardCard(
                        simGuard = simGuard,
                        onSimRemovalToggle = onSimRemovalToggle,
                        onSimTriggerConditionChange = onSimTriggerConditionChange,
                        onPickSystemAlarm = onPickSystemAlarm,
                        onPickCustomAudio = onPickCustomAudio,
                        onResetAlarmDefault = onResetAlarmDefault,
                        onSimFlashlightToggle = onSimFlashlightToggle,
                        onSimSwapSmsToggle = onSimSwapSmsToggle,
                        onTrustedContactChange = onTrustedContactChange,
                        onNavigateToLogs = onNavigateToLogs
                    )

                    HowItWorksCard(
                        tag = "how_it_works_sim",
                        bullets = listOf(
                            "Checks whether the physical SIM card is seated in the tray, separate from mobile signal.",
                            "Losing network (e.g., in an elevator) or turning on Airplane Mode will NOT trigger the alarm.",
                            "Waits 3 seconds to ignore quick tray bumps before acting.",
                            "When triggered, it applies your saved lock screen wallpaper (if set), plays a loud alarm, flashes the rear flashlight (if enabled), saves the last location, and shows a persistent notification with a Stop button.",
                            "To stop the alarm, you must unlock your phone first, then tap Stop on the notification or Stop Alarm at the top of the Home screen. Once stopped, it won't ring again until you put a SIM card back in and remove it again later.",
                            "SIM-Swap Alert (optional): If someone puts a different SIM card into your phone, it can automatically text your trusted contact with the phone's location.",
                            "Security Tip: In your phone's Settings -> Security / Lock screen, enable 'Require unlock for Airplane mode / Quick Settings / Power off' (if your phone supports it) so a thief can't toggle them from the lock screen.",
                            "Note: Turning a SIM off in phone Settings or popping the tray out slightly may still count as removal on some devices."
                        )
                    )
                }
            }
        }
    }
}

@Composable
private fun GuardianStatusHeader(
    activeCount: Int,
    onCopyClick: () -> Unit
) {
    val isArmed = activeCount > 0
    val accent = if (isArmed) MaterialTheme.colorScheme.primary else GuardianAmber
    val dotColor = if (isArmed) GuardianEmerald else GuardianAmber

    val infiniteTransition = rememberInfiniteTransition(label = "status_pulse")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.28f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1100),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_scale"
    )

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.4f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            accent.copy(alpha = 0.18f),
                            GuardianSky.copy(alpha = 0.08f)
                        )
                    )
                )
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier.size(44.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (isArmed) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .scale(pulseScale)
                                .background(accent.copy(alpha = 0.22f), CircleShape)
                        )
                    }
                    Surface(
                        modifier = Modifier.size(36.dp),
                        shape = CircleShape,
                        color = accent
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.VerifiedUser,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .background(dotColor, CircleShape)
                        )
                        Text(
                            text = if (isArmed) "ARMED • SMS Active" else "PAUSED • All Off",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                    Text(
                        text = "$activeCount of 5 triggers active",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            OutlinedButton(
                onClick = onCopyClick,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, accent.copy(alpha = 0.45f))
            ) {
                Text(
                    text = "Copy",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = accent
                )
            }
        }
    }
}

@Composable
private fun CategoryHeader(
    title: String,
    badgeText: String,
    accentColor: Color
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .background(accentColor, CircleShape)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
        }
        Surface(
            shape = RoundedCornerShape(50),
            color = accentColor.copy(alpha = 0.14f)
        ) {
            Text(
                text = badgeText,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = accentColor
            )
        }
    }
}

@Composable
private fun CommandToggleRow(
    icon: ImageVector,
    iconTint: Color,
    label: String,
    command: String,
    enabled: Boolean,
    switchTag: String,
    inputTag: String,
    onToggle: (Boolean) -> Unit,
    onCommandChange: (String) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .background(iconTint.copy(alpha = 0.15f), RoundedCornerShape(9.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = iconTint,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Text(
                        text = label,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium
                    )
                }
                Switch(
                    checked = enabled,
                    onCheckedChange = onToggle,
                    modifier = Modifier.testTag(switchTag)
                )
            }
            DraftSaveField(
                savedValue = command,
                label = "SMS Command",
                inputTag = inputTag,
                saveTag = "save_${inputTag.removePrefix("input_")}",
                allowEmpty = false,
                onSave = onCommandChange
            )
        }
    }
}

@Composable
private fun SimpleToggleRow(
    icon: ImageVector,
    iconTint: Color,
    label: String,
    checked: Boolean,
    switchTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .background(iconTint.copy(alpha = 0.15f), RoundedCornerShape(9.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium
                )
            }
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                modifier = Modifier.testTag(switchTag)
            )
        }
    }
}

@Composable
private fun CommandCheatSheetCard(
    activeCommands: List<String>,
    onCopyClick: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "COMMAND CHEAT-SHEET",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                TextButton(onClick = onCopyClick) {
                    Icon(
                        imageVector = Icons.Default.ContentCopy,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.size(6.dp))
                    Text("Copy All")
                }
            }
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.background,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (activeCommands.isEmpty()) {
                        Text(
                            text = "Enable at least one command to generate your cheat-sheet.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        activeCommands.forEach { line ->
                            Text(
                                text = "• $line",
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = FontFamily.Monospace,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SimAlarmActiveBanner(onStopClick: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("banner_sim_alarm_active"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.NotificationsActive,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error
                )
                Text(
                    text = "SIM Removal Alarm Active",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
            }
            Button(
                onClick = onStopClick,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                ),
                modifier = Modifier.testTag("btn_stop_sim_alarm")
            ) {
                Text("Stop Alarm")
            }
        }
    }
}

@Composable
private fun SimGuardCard(
    simGuard: SimGuardSettings,
    onSimRemovalToggle: (Boolean) -> Unit,
    onSimTriggerConditionChange: (SimTriggerCondition) -> Unit,
    onPickSystemAlarm: () -> Unit,
    onPickCustomAudio: () -> Unit,
    onResetAlarmDefault: () -> Unit,
    onSimFlashlightToggle: (Boolean) -> Unit,
    onSimSwapSmsToggle: (Boolean) -> Unit,
    onTrustedContactChange: (String) -> Unit,
    onNavigateToLogs: () -> Unit = {}
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            CategoryHeader(
                title = "SIM Removal Detection",
                badgeText = "SIM GUARD",
                accentColor = GuardianSky
            )

            SimpleToggleRow(
                icon = Icons.Default.SimCardAlert,
                iconTint = GuardianSky,
                label = "SIM Removal Alarm",
                checked = simGuard.simRemovalEnabled,
                switchTag = "switch_sim_removal",
                onCheckedChange = onSimRemovalToggle
            )

            Text(
                text = "Trigger when",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val options = listOf(
                    SimTriggerCondition.LOCKED_ONLY to "Locked only",
                    SimTriggerCondition.UNLOCKED_ONLY to "Unlocked only",
                    SimTriggerCondition.BOTH to "Both"
                )
                options.forEach { (condition, label) ->
                    FilterChip(
                        selected = simGuard.simTriggerCondition == condition,
                        onClick = { onSimTriggerConditionChange(condition) },
                        label = { Text(label, maxLines = 1) },
                        modifier = Modifier.testTag("chip_trigger_${condition.name.lowercase()}")
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Alarm sound: ${simGuard.simAlarmName}",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.testTag("text_alarm_sound_name")
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onPickSystemAlarm,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("btn_pick_system_alarm")
                        ) {
                            Text("System Alarms", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = onPickCustomAudio,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("btn_pick_custom_audio")
                        ) {
                            Text("Device / Gallery", maxLines = 1)
                        }
                    }
                    TextButton(
                        onClick = onResetAlarmDefault,
                        modifier = Modifier.testTag("btn_reset_alarm_default")
                    ) {
                        Text("Reset to System Default")
                    }
                }
            }

            SimpleToggleRow(
                icon = Icons.Default.FlashlightOn,
                iconTint = GuardianAmber,
                label = "Flashlight Strobe",
                checked = simGuard.simFlashlightEnabled,
                switchTag = "switch_sim_flashlight",
                onCheckedChange = onSimFlashlightToggle
            )

            SimpleToggleRow(
                icon = Icons.Default.Sms,
                iconTint = GuardianEmerald,
                label = "SIM-Swap Trusted Contact SMS",
                checked = simGuard.simSwapSmsEnabled,
                switchTag = "switch_sim_swap_sms",
                onCheckedChange = onSimSwapSmsToggle
            )

            DraftSaveField(
                savedValue = simGuard.trustedContactNumber,
                label = "Trusted Contact Number",
                inputTag = "input_trusted_contact",
                saveTag = "save_trusted_contact",
                allowEmpty = true,
                onSave = onTrustedContactChange
            )

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Last Tamper Event",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        TextButton(
                            onClick = onNavigateToLogs,
                            modifier = Modifier.testTag("view_all_logs_button")
                        ) {
                            Text(
                                text = "View all in Activity Logs",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    if (simGuard.lastTamperLog.isNotBlank()) {
                        Text(
                            text = simGuard.lastTamperLog,
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    } else {
                        Text(
                            text = "No tamper events recorded yet.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DraftSaveField(
    savedValue: String,
    label: String,
    inputTag: String,
    saveTag: String,
    allowEmpty: Boolean,
    onSave: (String) -> Unit
) {
    var draft by remember(savedValue) { mutableStateOf(savedValue) }
    val isDirty = draft != savedValue
    val isValid = allowEmpty || draft.isNotEmpty()

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        OutlinedTextField(
            value = draft,
            onValueChange = { draft = it },
            label = { Text(label) },
            singleLine = true,
            textStyle = TextStyle(fontFamily = FontFamily.Monospace),
            modifier = Modifier
                .weight(1f)
                .testTag(inputTag)
        )
        Button(
            onClick = { onSave(draft) },
            enabled = isDirty && isValid,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.testTag(saveTag)
        ) {
            Text("Save", fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun HowItWorksCard(
    tag: String,
    bullets: List<String>
) {
    var expanded by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(tag),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "How it works",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                IconButton(
                    onClick = { expanded = !expanded },
                    modifier = Modifier.testTag("${tag}_toggle")
                ) {
                    Icon(
                        imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = if (expanded) "Collapse" else "Expand"
                    )
                }
            }
            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier.padding(top = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    bullets.forEach { bullet ->
                        Text(
                            text = "• $bullet",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun HomeScreenPreview() {
    SmsTrackerTheme(darkTheme = true) {
        HomeScreenContent(
            uiState = HomeUiState(settings = AppSettings(), wallpaperExists = false),
            onSoundToggle = { _, _ -> },
            onSoundCommandChange = { _, _ -> },
            onLocationToggle = {},
            onWallpaperToggle = {},
            onFindPhoneCommandChange = {},
            onNavigateToSetWallpaper = {},
            onNavigateToAbout = {}
        )
    }
}
