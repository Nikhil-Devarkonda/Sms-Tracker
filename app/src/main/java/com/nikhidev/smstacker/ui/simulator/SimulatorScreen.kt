package com.nikhidev.smstacker.ui.simulator

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.LocationManager
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.FactCheck
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nikhidev.smstacker.data.ActivityLogEntry
import com.nikhidev.smstacker.data.DataStoreSettingsRepository
import com.nikhidev.smstacker.data.LogSeverity
import com.nikhidev.smstacker.domain.ReadinessSnapshot
import com.nikhidev.smstacker.domain.SmokeStatus
import com.nikhidev.smstacker.domain.SmsCommandProcessor
import com.nikhidev.smstacker.ui.theme.GuardianAmber
import com.nikhidev.smstacker.ui.theme.GuardianEmerald
import com.nikhidev.smstacker.ui.theme.GuardianSky
import com.nikhidev.smstacker.ui.theme.GuardianTeal
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val GuardianRose = Color(0xFFF43F5E)

fun readDeviceReadiness(context: Context, repository: DataStoreSettingsRepository): ReadinessSnapshot {
    val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
    val receiveSms = ContextCompat.checkSelfPermission(context, Manifest.permission.RECEIVE_SMS) == PackageManager.PERMISSION_GRANTED
    val readSms = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_SMS) == PackageManager.PERMISSION_GRANTED
    val sendSms = ContextCompat.checkSelfPermission(context, Manifest.permission.SEND_SMS) == PackageManager.PERMISSION_GRANTED
    val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
    val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
    val providerEnabled = lm != null && (
        runCatching { lm.isProviderEnabled(LocationManager.GPS_PROVIDER) }.getOrDefault(false) ||
            runCatching { lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER) }.getOrDefault(false)
        )
    val readPhone = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_PHONE_STATE) == PackageManager.PERMISSION_GRANTED
    val postNotif = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
    } else {
        true
    }
    return ReadinessSnapshot(
        dndGranted = nm.isNotificationPolicyAccessGranted,
        receiveSmsGranted = receiveSms,
        readSmsGranted = readSms,
        sendSmsGranted = sendSms,
        locationPermissionGranted = fine || coarse,
        locationProviderEnabled = providerEnabled,
        readPhoneStateGranted = readPhone,
        postNotificationsGranted = postNotif,
        wallpaperFileExists = repository.getWallpaperFile().exists()
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SimulatorScreen(
    viewModel: SimulatorViewModel,
    onBack: () -> Unit,
    onNavigateToLogs: () -> Unit,
    onNavigateToSetWallpaper: () -> Unit,
    isDarkTheme: Boolean = false,
    onToggleTheme: () -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshReadiness()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { viewModel.refreshReadiness() }

    fun openFix(itemKey: String) {
        when (itemKey) {
            "dnd" -> runCatching { context.startActivity(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)) }
            "sms_rx" -> permissionLauncher.launch(arrayOf(Manifest.permission.RECEIVE_SMS, Manifest.permission.READ_SMS))
            "sms_tx" -> permissionLauncher.launch(arrayOf(Manifest.permission.SEND_SMS))
            "loc_perm" -> permissionLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
            "loc_prov" -> runCatching { context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)) }
            "phone" -> permissionLauncher.launch(arrayOf(Manifest.permission.READ_PHONE_STATE))
            "notif" -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                permissionLauncher.launch(arrayOf(Manifest.permission.POST_NOTIFICATIONS))
            }
            "wallpaper" -> onNavigateToSetWallpaper()
        }
    }

    // Confirmation dialog for real outbound SMS
    uiState.pendingSmsConfirmation?.let { pending ->
        AlertDialog(
            onDismissRequest = viewModel::dismissPendingSms,
            icon = {
                Icon(Icons.Default.Sms, contentDescription = null, tint = GuardianAmber)
            },
            title = { Text("Send real SMS?", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "This calls the real Android SmsManager and may incur carrier SMS charges.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "To: ${pending.recipient}",
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Action: ${pending.actionDescription}",
                                style = MaterialTheme.typography.bodySmall
                            )
                            pending.locationPreview?.let { preview ->
                                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                                Text(
                                    text = "Location Preview (${preview.provider}${preview.accuracyMeters?.let { " · ~${it}m" } ?: ""})",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = GuardianEmerald,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${preview.latitude}, ${preview.longitude}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = FontFamily.Monospace
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = preview.mapsUrl,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = GuardianSky,
                                        modifier = Modifier.weight(1f),
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    IconButton(
                                        onClick = {
                                            clipboard.setText(AnnotatedString(preview.mapsUrl))
                                            Toast.makeText(context, "Maps link copied", Toast.LENGTH_SHORT).show()
                                        },
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(Icons.Default.ContentCopy, contentDescription = "Copy link", modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = viewModel::confirmPendingSms,
                    colors = ButtonDefaults.buttonColors(containerColor = GuardianTeal)
                ) {
                    Text("Send Real SMS")
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::dismissPendingSms) {
                    Text("Cancel")
                }
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .background(GuardianAmber.copy(alpha = 0.16f), RoundedCornerShape(10.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Science, contentDescription = null, tint = GuardianAmber, modifier = Modifier.size(18.dp))
                        }
                        Column {
                            Text("Simulator", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                "REAL ACTIONS",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.sp,
                                color = GuardianAmber
                            )
                        }
                    }
                },
                actions = {
                    IconButton(onClick = viewModel::runSmokeCheck, modifier = Modifier.testTag("smoke_check_button")) {
                        Icon(Icons.Default.CheckCircle, contentDescription = "Run Smoke Check", tint = GuardianEmerald)
                    }
                    IconButton(onClick = onToggleTheme) {
                        Icon(
                            imageVector = if (isDarkTheme) Icons.Default.LightMode else Icons.Default.DarkMode,
                            contentDescription = "Toggle theme"
                        )
                    }
                    IconButton(onClick = onNavigateToLogs, modifier = Modifier.testTag("simulator_logs_button")) {
                        Icon(Icons.AutoMirrored.Filled.FactCheck, contentDescription = "Activity Logs", tint = MaterialTheme.colorScheme.primary)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
            )
        },
        bottomBar = {
            ResultAndMiniLogBar(
                lastResult = uiState.lastResult,
                recentLogs = uiState.recentLogs,
                expanded = uiState.isMiniLogExpanded,
                onToggleExpand = viewModel::toggleMiniLogExpanded,
                onViewLogs = onNavigateToLogs
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            // Warning Strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(GuardianAmber.copy(alpha = 0.12f))
                    .padding(horizontal = 14.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Default.Warning, contentDescription = null, tint = GuardianAmber, modifier = Modifier.size(16.dp))
                Text(
                    "Real device actions & real DB logging · Respects HomeScreen toggles",
                    style = MaterialTheme.typography.labelSmall,
                    color = GuardianAmber,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Active Alarm Banner
            AnimatedVisibility(visible = uiState.isAlarmActive) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(GuardianRose.copy(alpha = 0.18f))
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("SIM Removal Alarm Ringing", style = MaterialTheme.typography.labelLarge, color = GuardianRose, fontWeight = FontWeight.Bold)
                        Text("Max volume · Torch strobe active", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Button(
                        onClick = viewModel::stopActiveAlarm,
                        colors = ButtonDefaults.buttonColors(containerColor = GuardianRose),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Stop Alarm", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    }
                }
            }

            // Active Countdown Bar
            uiState.activeCountdown?.let { cd ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(GuardianSky.copy(alpha = 0.16f))
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        "${cd.label} in ${cd.remainingSeconds}s…",
                        style = MaterialTheme.typography.labelLarge,
                        color = GuardianSky,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    OutlinedButton(
                        onClick = viewModel::cancelCountdown,
                        border = BorderStroke(1.dp, GuardianSky),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text("Cancel", color = GuardianSky, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    }
                }
            }

            if (uiState.isRunning) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.primary)
            }

            // Readiness Checklist
            ReadinessChecklistCard(
                snapshot = uiState.readiness,
                expanded = uiState.isReadinessExpanded,
                onToggle = viewModel::toggleReadinessExpanded,
                onFix = ::openFix
            )

            // Smoke Check Result
            uiState.smokeReport?.let { report ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Smoke Check Summary", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                            Text(
                                "Dismiss",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.clickable(onClick = viewModel::dismissSmokeReport)
                            )
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            report.allTabs.forEach { tab ->
                                val tone = when (tab.status) {
                                    SmokeStatus.PASS -> GuardianEmerald
                                    SmokeStatus.WARN -> GuardianAmber
                                    SmokeStatus.FAIL -> GuardianRose
                                }
                                Surface(
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(10.dp),
                                    color = tone.copy(alpha = 0.12f),
                                    border = BorderStroke(1.dp, tone.copy(alpha = 0.35f))
                                ) {
                                    Column(
                                        modifier = Modifier.padding(vertical = 6.dp, horizontal = 4.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text(tab.tabName.substringBefore(" "), style = MaterialTheme.typography.labelSmall, maxLines = 1)
                                        Text(tab.status.name, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = tone)
                                    }
                                }
                            }
                        }
                        val allIssues = report.allTabs.flatMap { t -> t.issues.map { "${t.tabName}: $it" } }
                        if (allIssues.isEmpty()) {
                            Text("All checks passed — no conflicts or missing prerequisites.", style = MaterialTheme.typography.labelSmall, color = GuardianEmerald)
                        } else {
                            allIssues.take(4).forEach { issue ->
                                Text("• $issue", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }

            // 3 Tabs
            val tabs = listOf("Sound & Vibrate", "Find My Phone", "SIM Guard")
            PrimaryTabRow(selectedTabIndex = uiState.selectedTab) {
                tabs.forEachIndexed { idx, title ->
                    Tab(
                        selected = uiState.selectedTab == idx,
                        onClick = { viewModel.selectTab(idx) },
                        text = {
                            Text(
                                title,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (uiState.selectedTab == idx) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    )
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                when (uiState.selectedTab) {
                    0 -> SoundVibrateSimulatorTab(uiState, viewModel)
                    1 -> FindPhoneSimulatorTab(uiState, viewModel)
                    else -> SimGuardSimulatorTab(uiState, viewModel)
                }
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}

@Composable
private fun ReadinessChecklistCard(
    snapshot: ReadinessSnapshot,
    expanded: Boolean,
    onToggle: () -> Unit,
    onFix: (String) -> Unit
) {
    val allOk = snapshot.readyCount == snapshot.totalCount
    val accent = if (allOk) GuardianEmerald else GuardianAmber
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onToggle)
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Readiness Checklist", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                StatusPill("${snapshot.readyCount}/${snapshot.totalCount} Ready", accent)
            }
            Icon(
                if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
        }
        AnimatedVisibility(visible = expanded) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp).padding(bottom = 10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                val items = listOf(
                    Triple("dnd", "DND Policy Access", snapshot.dndGranted),
                    Triple("sms_rx", "RECEIVE_SMS / READ_SMS", snapshot.receiveSmsGranted && snapshot.readSmsGranted),
                    Triple("sms_tx", "SEND_SMS", snapshot.sendSmsGranted),
                    Triple("loc_perm", "Location Permission", snapshot.locationPermissionGranted),
                    Triple("loc_prov", "GPS / Network Provider", snapshot.locationProviderEnabled),
                    Triple("phone", "READ_PHONE_STATE", snapshot.readPhoneStateGranted),
                    Triple("notif", "POST_NOTIFICATIONS", snapshot.postNotificationsGranted),
                    Triple("wallpaper", "lock_wallpaper.jpg", snapshot.wallpaperFileExists)
                )
                items.forEach { (key, label, ok) ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = !ok) { onFix(key) }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .background(if (ok) GuardianEmerald else GuardianRose, CircleShape)
                                )
                                Text(label, style = MaterialTheme.typography.bodySmall)
                            }
                            Text(
                                if (ok) "READY" else "FIX →",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (ok) GuardianEmerald else GuardianAmber
                            )
                        }
                    }
                }
            }
        }
    }
    HorizontalDivider()
}

@Composable
private fun SmsComposerCard(
    uiState: SimulatorUiState,
    viewModel: SimulatorViewModel,
    requirePhoneHint: Boolean
) {
    val len = uiState.smsBody.length
    val tooLong = len > SmsCommandProcessor.MAX_COMMAND_LENGTH
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Simulated Incoming SMS", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf(0, 5, 15).forEach { sec ->
                        FilterChip(
                            selected = uiState.smsDelaySeconds == sec,
                            onClick = { viewModel.setSmsDelaySeconds(sec) },
                            label = { Text(if (sec == 0) "Now" else "${sec}s", style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    if (requirePhoneHint) "Sender Phone Number *" else "Sender Phone Number",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (requirePhoneHint) GuardianAmber else MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (uiState.settings.simGuard.trustedContactNumber.isNotBlank()) {
                    Text(
                        "Use Trusted",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.clickable(onClick = viewModel::useTrustedContact)
                    )
                }
            }
            OutlinedTextField(
                value = uiState.senderPhone,
                onValueChange = viewModel::updateSenderPhone,
                placeholder = { Text("+919876543210") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                modifier = Modifier.fillMaxWidth()
            )

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Message Body", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    "$len / ${SmsCommandProcessor.MAX_COMMAND_LENGTH}",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    color = if (tooLong) GuardianRose else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            OutlinedTextField(
                value = uiState.smsBody,
                onValueChange = viewModel::updateSmsBody,
                singleLine = true,
                isError = tooLong,
                modifier = Modifier.fillMaxWidth()
            )

            Button(
                onClick = { viewModel.triggerSmsCommand() },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(
                    if (uiState.smsDelaySeconds == 0) "Send Simulated SMS"
                    else "Send SMS in ${uiState.smsDelaySeconds}s (Switch App)",
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun SoundVibrateSimulatorTab(uiState: SimulatorUiState, viewModel: SimulatorViewModel) {
    val s = uiState.settings.soundVibrate
    SmsComposerCard(uiState, viewModel, requirePhoneHint = false)

    Text("SOUND & VIBRATE TRIGGERS", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
    QuickTriggerCard("Silent Mode", s.silentCommand, s.silentEnabled, if (!uiState.readiness.dndGranted) "No DND" else "DND OK") {
        viewModel.triggerSmsCommand(s.silentCommand)
    }
    QuickTriggerCard("Max Ring Volume", s.volumeCommand, s.volumeEnabled, null) {
        viewModel.triggerSmsCommand(s.volumeCommand)
    }
    QuickTriggerCard("Vibrate Mode", s.vibrateCommand, s.vibrateEnabled, if (!s.vibrateEnabled) "Will Skip" else null) {
        viewModel.triggerSmsCommand(s.vibrateCommand)
    }

    Text("EDGE-CASE TESTS", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = { viewModel.triggerSmsCommand("hello world") }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp)) {
            Text("Unmatched SMS", style = MaterialTheme.typography.labelSmall)
        }
        OutlinedButton(onClick = { viewModel.triggerSmsCommand("this_command_is_way_too_long") }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp)) {
            Text("Too Long (>20)", style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
private fun FindPhoneSimulatorTab(uiState: SimulatorUiState, viewModel: SimulatorViewModel) {
    val f = uiState.settings.findPhone
    SmsComposerCard(uiState, viewModel, requirePhoneHint = true)

    Text("FIND MY PHONE ACTIONS", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
    QuickTriggerCard("Location Reply (Real SMS)", f.command, f.locationEnabled, "Previews GPS") {
        viewModel.triggerSmsCommand(f.command)
    }
    QuickTriggerCard("Lock Screen Wallpaper", f.command, f.wallpaperEnabled, if (uiState.readiness.wallpaperFileExists) "JPG Ready" else "Missing File") {
        viewModel.triggerWallpaperOnly()
    }
}

@Composable
private fun SimGuardSimulatorTab(uiState: SimulatorUiState, viewModel: SimulatorViewModel) {
    val sim = uiState.settings.simGuard
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Simulated Device State", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                StatusPill(sim.simTriggerCondition.name, GuardianSky)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = uiState.simSlot == 0, onClick = { viewModel.setSimSlot(0) }, label = { Text("Slot 0") }, modifier = Modifier.weight(1f))
                FilterChip(selected = uiState.simSlot == 1, onClick = { viewModel.setSimSlot(1) }, label = { Text("Slot 1") }, modifier = Modifier.weight(1f))
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = uiState.simulatedDeviceLocked, onClick = { viewModel.setSimulatedDeviceLocked(true) }, label = { Text("Locked") }, modifier = Modifier.weight(1f))
                FilterChip(selected = !uiState.simulatedDeviceLocked, onClick = { viewModel.setSimulatedDeviceLocked(false) }, label = { Text("Unlocked") }, modifier = Modifier.weight(1f))
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = !uiState.simulatedAirplaneMode, onClick = { viewModel.setSimulatedAirplaneMode(false) }, label = { Text("Airplane OFF") }, modifier = Modifier.weight(1f))
                FilterChip(selected = uiState.simulatedAirplaneMode, onClick = { viewModel.setSimulatedAirplaneMode(true) }, label = { Text("Airplane ON") }, modifier = Modifier.weight(1f))
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = uiState.useRealDebounce, onClick = { viewModel.setUseRealDebounce(true) }, label = { Text("3s Debounce") }, modifier = Modifier.weight(1f))
                FilterChip(selected = !uiState.useRealDebounce, onClick = { viewModel.setUseRealDebounce(false) }, label = { Text("0s Instant") }, modifier = Modifier.weight(1f))
            }
            Text("Start Delay (lock phone before firing)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(0, 5, 10).forEach { sec ->
                    FilterChip(
                        selected = uiState.simRemovalDelaySeconds == sec,
                        onClick = { viewModel.setSimRemovalDelaySeconds(sec) },
                        label = { Text(if (sec == 0) "Now" else "${sec}s") }
                    )
                }
            }
        }
    }

    Text("SIM SCENARIOS", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Button(
        onClick = viewModel::triggerSimRemoval,
        modifier = Modifier.fillMaxWidth(),
        colors = ButtonDefaults.buttonColors(containerColor = GuardianRose),
        shape = RoundedCornerShape(12.dp)
    ) {
        Text(
            if (uiState.simRemovalDelaySeconds == 0) "Trigger SIM Removal (Alarm + Torch)"
            else "Trigger SIM Removal in ${uiState.simRemovalDelaySeconds}s",
            fontWeight = FontWeight.Bold
        )
    }
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(
            onClick = viewModel::triggerBriefTrayBump,
            modifier = Modifier.weight(1f),
            border = BorderStroke(1.dp, GuardianAmber),
            shape = RoundedCornerShape(12.dp)
        ) {
            Text("Brief Tray Bump", color = GuardianAmber, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
        }
        OutlinedButton(
            onClick = viewModel::triggerSimRearmed,
            modifier = Modifier.weight(1f),
            border = BorderStroke(1.dp, GuardianEmerald),
            shape = RoundedCornerShape(12.dp)
        ) {
            Text("SIM Rearmed", color = GuardianEmerald, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
        }
    }
    OutlinedButton(
        onClick = viewModel::requestSimSwapAlert,
        modifier = Modifier.fillMaxWidth(),
        border = BorderStroke(1.dp, GuardianAmber),
        shape = RoundedCornerShape(12.dp)
    ) {
        Text("Untrusted SIM Swap (Real Alert SMS)", color = GuardianAmber, fontWeight = FontWeight.Bold)
    }

    Text("INDIVIDUAL ALARM COMPONENT TESTS", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = viewModel::toggleSoundPreview, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp)) {
            Icon(if (uiState.isSoundPreviewPlaying) Icons.Default.Stop else Icons.Default.VolumeUp, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text(if (uiState.isSoundPreviewPlaying) "Stop Sound" else "Sound Only", style = MaterialTheme.typography.labelSmall)
        }
        OutlinedButton(onClick = viewModel::testFlashlightStrobe, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp)) {
            Icon(Icons.Default.FlashlightOn, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text("Strobe (3s)", style = MaterialTheme.typography.labelSmall)
        }
    }
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = viewModel::testNotification, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp)) {
            Icon(Icons.Default.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text("Notification", style = MaterialTheme.typography.labelSmall)
        }
        OutlinedButton(onClick = viewModel::testStopWhileLocked, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp)) {
            Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(16.dp), tint = GuardianAmber)
            Spacer(Modifier.width(4.dp))
            Text("Stop Locked", color = GuardianAmber, style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
private fun QuickTriggerCard(
    title: String,
    command: String,
    enabled: Boolean,
    extraBadge: String?,
    onRun: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shape = RoundedCornerShape(14.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                    StatusPill(if (enabled) "ON" else "OFF", if (enabled) GuardianEmerald else MaterialTheme.colorScheme.onSurfaceVariant)
                    extraBadge?.let { StatusPill(it, GuardianAmber) }
                }
                Text(command, style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            OutlinedButton(
                onClick = onRun,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text("Run", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun ResultAndMiniLogBar(
    lastResult: SimulationResultBanner?,
    recentLogs: List<ActivityLogEntry>,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    onViewLogs: () -> Unit
) {
    val timeFormat = SimpleDateFormat("HH:mm:ss", Locale.US)
    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 3.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column {
            HorizontalDivider()
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggleExpand)
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val tone = when (lastResult?.tone) {
                            ResultTone.OK -> GuardianEmerald
                            ResultTone.WARN -> GuardianAmber
                            ResultTone.ERROR -> GuardianRose
                            ResultTone.INFO -> GuardianSky
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        }
                        StatusPill(lastResult?.chip ?: "READY", tone)
                        Text(
                            lastResult?.title ?: "No trigger run yet",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        "Logs (${recentLogs.size}) ${if (expanded) "▼" else "▲"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    lastResult?.detail ?: "Tap a trigger to run real actions & log Simulated: true.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.background)
                        .heightIn(max = 170.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (recentLogs.isEmpty()) {
                        Text(
                            "No activity logs yet.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        recentLogs.forEach { entry ->
                            val sevColor = when (entry.severity) {
                                LogSeverity.ALERT -> GuardianRose
                                LogSeverity.WARNING -> GuardianAmber
                                LogSeverity.INFO -> GuardianEmerald
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    "${timeFormat.format(Date(entry.timestampMs))}  ${entry.title}",
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                StatusPill(entry.outcome ?: entry.category.name, sevColor)
                            }
                        }
                    }
                }
            }
            HorizontalDivider()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    "source=${lastResult?.triggerSource ?: "—"} · Simulated=true",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    "View in Logs →",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.clickable(onClick = onViewLogs)
                )
            }
        }
    }
}

@Composable
private fun StatusPill(text: String, color: Color) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = color.copy(alpha = 0.16f)
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = color,
            maxLines = 1
        )
    }
}
