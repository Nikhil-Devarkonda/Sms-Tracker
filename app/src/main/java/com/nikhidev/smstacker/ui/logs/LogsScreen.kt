package com.nikhidev.smstacker.ui.logs

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.FactCheck
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nikhidev.smstacker.data.ActivityLogEntry
import com.nikhidev.smstacker.data.LogCategory
import com.nikhidev.smstacker.data.LogSeverity
import com.nikhidev.smstacker.data.SqliteActivityLogRepository
import com.nikhidev.smstacker.domain.ActivityLogGroup
import com.nikhidev.smstacker.domain.ActivityLogKpis
import com.nikhidev.smstacker.ui.theme.GuardianAmber
import com.nikhidev.smstacker.ui.theme.GuardianEmerald
import com.nikhidev.smstacker.ui.theme.GuardianSky
import com.nikhidev.smstacker.ui.theme.GuardianTeal
import com.nikhidev.smstacker.ui.theme.SmsTrackerTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val GuardianRose = Color(0xFFF43F5E)
private val GuardianPurple = Color(0xFFA78BFA)

@Composable
fun LogsScreen(
    viewModel: LogsViewModel,
    onBack: () -> Unit,
    isDarkTheme: Boolean = false,
    onToggleTheme: () -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    LogsScreenContent(
        uiState = uiState,
        onBack = onBack,
        onSearchChange = viewModel::onSearchChange,
        onCategorySelected = viewModel::onCategorySelected,
        onSeveritySelected = viewModel::onSeveritySelected,
        onResetFilters = viewModel::resetFilters,
        onClearAll = viewModel::clearAllLogs,
        isDarkTheme = isDarkTheme,
        onToggleTheme = onToggleTheme
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LogsScreenContent(
    uiState: LogsUiState,
    onBack: () -> Unit,
    onSearchChange: (String) -> Unit,
    onCategorySelected: (LogCategory?) -> Unit,
    onSeveritySelected: (LogSeverity?) -> Unit,
    onResetFilters: () -> Unit,
    onClearAll: () -> Unit,
    isDarkTheme: Boolean = false,
    onToggleTheme: () -> Unit = {}
) {
    var showClearDialog by remember { mutableStateOf(false) }
    var expandedIds by remember { mutableStateOf(setOf<Long>()) }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            title = { Text("Clear all activity logs?") },
            text = {
                Text(
                    "This will permanently delete all ${uiState.totalCount} stored log entries from this device. This action cannot be undone."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearDialog = false
                        expandedIds = emptySet()
                        onClearAll()
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = GuardianRose),
                    modifier = Modifier.testTag("confirm_clear_logs_button")
                ) {
                    Text("Delete All", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("logs_back_button")) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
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
                                .background(
                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                                    shape = RoundedCornerShape(10.dp)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.FactCheck,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "Activity Logs",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "GUARDIAN AUDIT",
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
                        onClick = { showClearDialog = true },
                        enabled = uiState.totalCount > 0,
                        modifier = Modifier.testTag("clear_logs_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = "Clear All Logs",
                            tint = if (uiState.totalCount > 0) GuardianRose else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        bottomBar = {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
            ) {
                Text(
                    text = "On-device SQLite log · 5,000 events / 90 days · Only matched command SMS logged",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            // Sticky filter header
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.background)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                KpiSummaryRow(kpis = uiState.kpis)

                OutlinedTextField(
                    value = uiState.searchQuery,
                    onValueChange = onSearchChange,
                    placeholder = {
                        Text(
                            text = "Search logs, sender, command...",
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    trailingIcon = {
                        if (uiState.searchQuery.isNotEmpty()) {
                            IconButton(onClick = { onSearchChange("") }) {
                                Icon(
                                    imageVector = Icons.Default.Clear,
                                    contentDescription = "Clear search",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("logs_search_input")
                )

                // Category filter chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = uiState.selectedCategory == null,
                        onClick = { onCategorySelected(null) },
                        label = { Text("All", fontSize = 12.sp) },
                        modifier = Modifier.testTag("filter_cat_all")
                    )
                    LogCategory.entries.forEach { category ->
                        FilterChip(
                            selected = uiState.selectedCategory == category,
                            onClick = { onCategorySelected(category) },
                            label = { Text(category.label, fontSize = 12.sp) },
                            modifier = Modifier.testTag("filter_cat_${category.name.lowercase()}")
                        )
                    }
                }

                // Severity pills + count
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.horizontalScroll(rememberScrollState())
                    ) {
                        SeverityPill(
                            label = "All",
                            selected = uiState.selectedSeverity == null,
                            onClick = { onSeveritySelected(null) }
                        )
                        LogSeverity.entries.forEach { sev ->
                            SeverityPill(
                                label = sev.label,
                                selected = uiState.selectedSeverity == sev,
                                onClick = { onSeveritySelected(sev) },
                                tag = "filter_sev_${sev.name.lowercase()}"
                            )
                        }
                    }
                    if (uiState.totalCount > 0) {
                        Text(
                            text = "${uiState.filteredCount} of ${uiState.totalCount}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 8.dp)
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))

            when {
                uiState.totalCount == 0 -> EmptyLogsState(modifier = Modifier.weight(1f))
                uiState.filteredCount == 0 -> FilteredEmptyState(
                    onResetFilters = onResetFilters,
                    modifier = Modifier.weight(1f)
                )
                else -> {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .testTag("logs_timeline_list"),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        uiState.groups.forEach { group ->
                            item(key = "header_${group.label}") {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 4.dp, bottom = 2.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = group.label.uppercase(Locale.US),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 0.8.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Surface(
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.surface,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                                    ) {
                                        Text(
                                            text = group.entries.size.toString(),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                            items(
                                items = group.entries,
                                key = { it.id }
                            ) { entry ->
                                val isExpanded = entry.id in expandedIds
                                LogEventCard(
                                    entry = entry,
                                    expanded = isExpanded,
                                    onToggleExpand = {
                                        expandedIds = if (isExpanded) {
                                            expandedIds - entry.id
                                        } else {
                                            expandedIds + entry.id
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun KpiSummaryRow(kpis: ActivityLogKpis) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        KpiCard("Total", kpis.total.toString(), MaterialTheme.colorScheme.onSurface, Modifier.weight(1f), "kpi_total")
        KpiCard("Triggers", kpis.triggers.toString(), GuardianTeal, Modifier.weight(1f), "kpi_triggers")
        KpiCard("SMS", kpis.sms.toString(), GuardianSky, Modifier.weight(1f), "kpi_sms")
        KpiCard("Alerts", kpis.alerts.toString(), GuardianRose, Modifier.weight(1f), "kpi_alerts")
    }
}

@Composable
private fun KpiCard(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier,
    tag: String
) {
    Card(
        modifier = modifier.testTag(tag),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = valueColor
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun SeverityPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    tag: String? = null
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (selected) MaterialTheme.colorScheme.surfaceVariant else Color.Transparent,
        border = BorderStroke(
            width = 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
        ),
        modifier = Modifier
            .then(if (tag != null) Modifier.testTag(tag) else Modifier)
            .clickable(onClick = onClick)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LogEventCard(
    entry: ActivityLogEntry,
    expanded: Boolean,
    onToggleExpand: () -> Unit
) {
    val catColor = categoryColor(entry.category)
    val catIcon = categoryIcon(entry.category)
    val sevColor = severityColor(entry.severity)
    val timeText = remember(entry.timestampMs) {
        SimpleDateFormat("HH:mm:ss", Locale.US).format(Date(entry.timestampMs))
    }
    val fullTimestamp = remember(entry.timestampMs) {
        SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US).format(Date(entry.timestampMs))
    }
    val metadataPairs = remember(entry.metadataJson) {
        SqliteActivityLogRepository.decodeMetadata(entry.metadataJson)
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Top
    ) {
        // Timeline rail icon badge
        Box(
            modifier = Modifier
                .padding(top = 6.dp)
                .size(28.dp)
                .background(catColor.copy(alpha = 0.16f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = catIcon,
                contentDescription = null,
                tint = catColor,
                modifier = Modifier.size(15.dp)
            )
        }

        Card(
            modifier = Modifier
                .weight(1f)
                .testTag("log_card_${entry.id}")
                .clickable(onClick = onToggleExpand),
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(
                width = 1.dp,
                color = if (entry.severity == LogSeverity.ALERT) {
                    GuardianRose.copy(alpha = 0.45f)
                } else {
                    MaterialTheme.colorScheme.outline
                }
            )
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = entry.title,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Surface(
                                shape = RoundedCornerShape(5.dp),
                                color = sevColor.copy(alpha = 0.16f)
                            ) {
                                Text(
                                    text = entry.severity.label.uppercase(Locale.US),
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = sevColor,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = entry.summary,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Column(
                        horizontalAlignment = Alignment.End,
                        modifier = Modifier.padding(start = 8.dp)
                    ) {
                        Text(
                            text = timeText,
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Icon(
                            imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = if (expanded) "Collapse" else "Expand",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    MetaTag(
                        text = entry.category.label,
                        background = MaterialTheme.colorScheme.surfaceVariant,
                        textColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    entry.triggerSource?.let { source ->
                        MetaTag(
                            text = source,
                            background = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                            textColor = MaterialTheme.colorScheme.primary
                        )
                    }
                    entry.outcome?.let { outcome ->
                        MetaTag(
                            text = outcome,
                            background = MaterialTheme.colorScheme.surfaceVariant,
                            textColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            mono = true
                        )
                    }
                }

                AnimatedVisibility(visible = expanded) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))

                        entry.phoneNumber?.let { phone ->
                            DetailRow(
                                label = if (entry.category == LogCategory.SMS_OUT) "Recipient" else "Sender",
                                value = phone,
                                mono = true
                            )
                        }

                        entry.messageText?.let { body ->
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = when (entry.category) {
                                        LogCategory.SMS_OUT -> "Message Sent"
                                        LogCategory.SETTINGS -> "Saved Text"
                                        else -> "Message Received"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.background,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = body,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = FontFamily.Monospace,
                                        modifier = Modifier.padding(8.dp)
                                    )
                                }
                            }
                        }

                        if (!entry.oldValue.isNullOrBlank() || !entry.newValue.isNullOrBlank()) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.background,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                FlowRow(
                                    modifier = Modifier.padding(8.dp),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Text(
                                        text = entry.oldValue ?: "—",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = FontFamily.Monospace,
                                        textDecoration = TextDecoration.LineThrough,
                                        color = GuardianRose
                                    )
                                    Text(
                                        text = "→",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = entry.newValue ?: "—",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        color = GuardianEmerald
                                    )
                                }
                            }
                        }

                        entry.deviceContext?.let { ctx ->
                            DetailRow(label = "Device State", value = ctx)
                        }

                        metadataPairs.forEach { (key, value) ->
                            DetailRow(label = key, value = value, mono = true)
                        }

                        FlowRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 2.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = entry.eventType,
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = fullTimestamp,
                                fontSize = 10.sp,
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
private fun MetaTag(
    text: String,
    background: Color,
    textColor: Color,
    mono: Boolean = false
) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = background
    ) {
        Text(
            text = text,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            fontFamily = if (mono) FontFamily.Monospace else FontFamily.Default,
            color = textColor,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}

@Composable
private fun DetailRow(
    label: String,
    value: String,
    mono: Boolean = false
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.labelSmall,
            fontFamily = if (mono) FontFamily.Monospace else FontFamily.Default,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1f, fill = false)
        )
    }
}

@Composable
private fun EmptyLogsState(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(32.dp)
            .testTag("logs_empty_state"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .background(
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(16.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.FactCheck,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(28.dp)
                )
            }
            Text(
                text = "No activity logged yet",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Feature toggles, saved commands, matched command SMS, triggers, and SIM Guard events will appear here automatically.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun FilteredEmptyState(
    onResetFilters: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(32.dp)
            .testTag("logs_filtered_empty_state"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "No matching events",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Try a different search term or reset your active filters.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            OutlinedButton(
                onClick = onResetFilters,
                modifier = Modifier.testTag("reset_filters_button")
            ) {
                Text("Reset Filters")
            }
        }
    }
}

private fun categoryColor(category: LogCategory): Color = when (category) {
    LogCategory.TRIGGER -> GuardianTeal
    LogCategory.SIM_GUARD -> GuardianRose
    LogCategory.SMS_IN -> GuardianSky
    LogCategory.SMS_OUT -> GuardianEmerald
    LogCategory.SETTINGS -> GuardianPurple
}

private fun severityColor(severity: LogSeverity): Color = when (severity) {
    LogSeverity.ALERT -> GuardianRose
    LogSeverity.WARNING -> GuardianAmber
    LogSeverity.INFO -> GuardianSky
}

private fun categoryIcon(category: LogCategory): ImageVector = when (category) {
    LogCategory.TRIGGER -> Icons.Default.Bolt
    LogCategory.SIM_GUARD -> Icons.Default.Shield
    LogCategory.SMS_IN -> Icons.Default.Sms
    LogCategory.SMS_OUT -> Icons.AutoMirrored.Filled.Send
    LogCategory.SETTINGS -> Icons.Default.Tune
}

@Preview(showBackground = true)
@Composable
private fun LogsScreenDarkPreview() {
    val now = System.currentTimeMillis()
    val sample = listOf(
        ActivityLogEntry(
            id = 1,
            timestampMs = now,
            category = LogCategory.SIM_GUARD,
            severity = LogSeverity.ALERT,
            eventType = "SIM_REMOVED_CONFIRMED",
            title = "SIM Card Removed (Slot 0)",
            summary = "Confirmed after 3s debounce · Locked",
            triggerSource = "SIM_REMOVAL",
            outcome = "SUCCESS",
            deviceContext = "Locked · Airplane Off"
        ),
        ActivityLogEntry(
            id = 2,
            timestampMs = now - 60_000L,
            category = LogCategory.SETTINGS,
            severity = LogSeverity.INFO,
            eventType = "COMMAND_SAVED",
            title = "Find Phone Command Saved",
            summary = "sms#find_phone → locate#99",
            triggerSource = "USER_IN_APP",
            oldValue = "sms#find_phone",
            newValue = "locate#99",
            outcome = "SUCCESS"
        )
    )
    SmsTrackerTheme(darkTheme = true) {
        LogsScreenContent(
            uiState = LogsUiState(
                kpis = ActivityLogKpis(total = 2, triggers = 0, sms = 0, alerts = 1),
                totalCount = 2,
                filteredCount = 2,
                groups = listOf(ActivityLogGroup("Today", sample)),
                isLoading = false
            ),
            onBack = {},
            onSearchChange = {},
            onCategorySelected = {},
            onSeveritySelected = {},
            onResetFilters = {},
            onClearAll = {}
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun LogsScreenLightPreview() {
    val now = System.currentTimeMillis()
    val sample = listOf(
        ActivityLogEntry(
            id = 1,
            timestampMs = now,
            category = LogCategory.SMS_IN,
            severity = LogSeverity.WARNING,
            eventType = "SMS_RECEIVED_SKIPPED",
            title = "SMS Command Skipped (Disabled)",
            summary = "+919811122334 · \"sms#silent\" matched Silent Mode (OFF)",
            triggerSource = "SMS",
            outcome = "SKIPPED_DISABLED"
        )
    )
    SmsTrackerTheme(darkTheme = false) {
        LogsScreenContent(
            uiState = LogsUiState(
                kpis = ActivityLogKpis(total = 1, triggers = 0, sms = 1, alerts = 0),
                totalCount = 1,
                filteredCount = 1,
                groups = listOf(ActivityLogGroup("Today", sample)),
                isLoading = false
            ),
            onBack = {},
            onSearchChange = {},
            onCategorySelected = {},
            onSeveritySelected = {},
            onResetFilters = {},
            onClearAll = {}
        )
    }
}
