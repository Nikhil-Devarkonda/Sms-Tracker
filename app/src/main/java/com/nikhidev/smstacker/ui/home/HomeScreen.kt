package com.nikhidev.smstacker.ui.home

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nikhidev.smstacker.R
import com.nikhidev.smstacker.data.AppSettings
import com.nikhidev.smstacker.data.SoundMode
import com.nikhidev.smstacker.ui.theme.SmsTrackerTheme

@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    onNavigateToSetWallpaper: () -> Unit,
    onNavigateToAbout: () -> Unit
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
    ) { /* User toggles location switch again once granted */ }

    val wallpaperPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { /* User toggles wallpaper switch again once granted */ }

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
            dndSettingsLauncher.launch(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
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

        if (fineGranted && coarseGranted && bgGranted) return true

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && (fineGranted || coarseGranted)) {
            locationPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_BACKGROUND_LOCATION,
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
            Toast.makeText(
                context,
                "Go to App Info -> Permission -> Location -> Allow all the time",
                Toast.LENGTH_LONG
            ).show()
        } else {
            locationPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
            Toast.makeText(
                context,
                "Select Precise Location and Allow all the time",
                Toast.LENGTH_LONG
            ).show()
        }
        return false
    }

    fun ensureWallpaperPermission(): Boolean {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.SET_WALLPAPER
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) {
            Toast.makeText(context, "Wallpaper Permission is required", Toast.LENGTH_SHORT).show()
            wallpaperPermissionLauncher.launch(Manifest.permission.SET_WALLPAPER)
            return false
        }
        return true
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
            } else if (ensureLocationPermissions() && ensureSmsPermissions()) {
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
        onNavigateToSetWallpaper = onNavigateToSetWallpaper,
        onNavigateToAbout = onNavigateToAbout
    )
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
    onNavigateToSetWallpaper: () -> Unit,
    onNavigateToAbout: () -> Unit
) {
    val sound = uiState.settings.soundVibrate
    val findPhone = uiState.settings.findPhone

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(text = stringResource(id = R.string.app_name)) },
                actions = {
                    IconButton(
                        onClick = onNavigateToAbout,
                        modifier = Modifier.testTag("about_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = stringResource(id = R.string.About)
                        )
                    }
                }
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
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Sound & Vibration",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )

                    CommandToggleRow(
                        icon = Icons.Default.NotificationsOff,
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

            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Find My Phone",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )

                    OutlinedTextField(
                        value = findPhone.command,
                        onValueChange = onFindPhoneCommandChange,
                        label = { Text("Trigger SMS Command") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_find_phone")
                    )

                    SimpleToggleRow(
                        icon = Icons.Default.MyLocation,
                        label = "Send Location via SMS",
                        checked = findPhone.locationEnabled,
                        switchTag = "switch_location",
                        onCheckedChange = onLocationToggle
                    )

                    SimpleToggleRow(
                        icon = Icons.Default.Wallpaper,
                        label = "Change Lock Screen Wallpaper",
                        checked = findPhone.wallpaperEnabled,
                        switchTag = "switch_wallpaper",
                        onCheckedChange = onWallpaperToggle
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    Button(
                        onClick = onNavigateToSetWallpaper,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("btn_set_wallpaper")
                    ) {
                        Text("Configure Wallpaper Message")
                    }
                }
            }
        }
    }
}

@Composable
private fun CommandToggleRow(
    icon: ImageVector,
    label: String,
    command: String,
    enabled: Boolean,
    switchTag: String,
    inputTag: String,
    onToggle: (Boolean) -> Unit,
    onCommandChange: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        SimpleToggleRow(
            icon = icon,
            label = label,
            checked = enabled,
            switchTag = switchTag,
            onCheckedChange = onToggle
        )
        OutlinedTextField(
            value = command,
            onValueChange = onCommandChange,
            label = { Text("SMS Command") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag(inputTag)
        )
    }
}

@Composable
private fun SimpleToggleRow(
    icon: ImageVector,
    label: String,
    checked: Boolean,
    switchTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(imageVector = icon, contentDescription = null)
            Text(text = label, style = MaterialTheme.typography.bodyLarge)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(switchTag)
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun HomeScreenPreview() {
    SmsTrackerTheme {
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
