package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.AppCategory
import com.example.data.model.AppUsageRecord
import com.example.domain.BalanceAnalytics
import com.example.ui.components.BalanceCard
import com.example.ui.components.CategoryPill
import com.example.ui.components.PageHeader
import com.example.ui.components.UsagePermissionBanner
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import com.example.blocking.AppLimitRule
import com.example.blocking.BlockingConfig
import com.example.ui.components.AppIconImage
import com.example.ui.theme.BalanceTheme
import com.example.ui.viewmodel.DependencyUiState
import com.example.usage.UsageStatsCollector

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AppUsageScreen(
    state: DependencyUiState,
    onOpenPermissionSetup: () -> Unit,
    onDateRangeSelected: (String, String) -> Unit,
    onUpdateCategory: (packageName: String, appName: String, category: AppCategory) -> Unit,
    onAddManualEntry: (appName: String, minutes: Int, category: AppCategory, dateKey: String) -> Unit,
    onDeleteEntry: (String) -> Unit,
    blockingConfig: BlockingConfig = BlockingConfig(),
    onUpsertAppLimit: (AppLimitRule) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val ext = BalanceTheme.extended
    var selectedCategoryFilter by rememberSaveable { mutableStateOf<AppCategory?>(null) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var sortMode by rememberSaveable { mutableStateOf(0) } // 0 = usage, 1 = launches, 2 = name
    var editingApp by remember { mutableStateOf<AppUsageRecord?>(null) }
    var editingLimitApp by remember { mutableStateOf<AppUsageRecord?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }
    var showRangeDialog by remember { mutableStateOf(false) }

    val rangeApps = remember(state.allUsage, state.reportStartDate, state.reportEndDate, selectedCategoryFilter, searchQuery, sortMode) {
        val base = state.allUsage
            .filter { it.dateKey in state.reportStartDate..state.reportEndDate }
            .filter { selectedCategoryFilter == null || it.resolvedCategory() == selectedCategoryFilter }
            .filter { searchQuery.isBlank() || it.appName.contains(searchQuery.trim(), ignoreCase = true) }
        when (sortMode) {
            1 -> base.sortedByDescending { it.launchCount }
            2 -> base.sortedBy { it.appName.lowercase() }
            else -> base.sortedWith(compareByDescending<AppUsageRecord> { it.dateKey }.thenByDescending { it.minutes })
        }
    }
    val totalRangeMinutes = remember(rangeApps) { rangeApps.sumOf { it.minutes.toInt() }.coerceAtLeast(1) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddDialog = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("apps_add_manual_fab")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Add manual usage entry")
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            item {
                PageHeader(
                    eyebrow = "APP USAGE DETAILS",
                    title = "Apps & categories",
                    subtitle = "Tap any app to manually correct its category.",
                    modifier = Modifier.widthIn(max = 680.dp)
                )
            }

            if (!state.hasUsagePermission) {
                item {
                    UsagePermissionBanner(
                        onGrantClick = onOpenPermissionSetup,
                        modifier = Modifier.widthIn(max = 680.dp)
                    )
                }
            }

            // Date range selector
            item {
                OutlinedButton(
                    onClick = { showRangeDialog = true },
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 680.dp)
                        .testTag("apps_date_range_button")
                ) {
                    Icon(Icons.Rounded.CalendarToday, contentDescription = null)
                    Spacer(Modifier.padding(start = 8.dp))
                    Text("${state.reportStartDate}  →  ${state.reportEndDate}")
                }
            }

            // Search & sort controls
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 680.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search apps...") },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("apps_search_input")
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = sortMode == 0,
                            onClick = { sortMode = 0 },
                            label = { Text("Most used") }
                        )
                        FilterChip(
                            selected = sortMode == 1,
                            onClick = { sortMode = 1 },
                            label = { Text("Most opens") }
                        )
                        FilterChip(
                            selected = sortMode == 2,
                            onClick = { sortMode = 2 },
                            label = { Text("A–Z") }
                        )
                    }
                }
            }

            // 6-category filter chips
            item {
                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 680.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = selectedCategoryFilter == null,
                        onClick = { selectedCategoryFilter = null },
                        label = { Text("All") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ext.softPanelBg,
                            selectedLabelColor = MaterialTheme.colorScheme.primary
                        )
                    )
                    AppCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = selectedCategoryFilter == cat,
                            onClick = {
                                selectedCategoryFilter = if (selectedCategoryFilter == cat) null else cat
                            },
                            label = { Text(cat.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ext.softPanelBg,
                                selectedLabelColor = MaterialTheme.colorScheme.primary
                            )
                        )
                    }
                }
            }

            if (rangeApps.isEmpty()) {
                item {
                    BalanceCard(modifier = Modifier.widthIn(max = 680.dp)) {
                        Text(
                            text = "No usage records in this range yet. Enable Usage Access or tap + to add an activity manually.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                items(rangeApps, key = { "${it.id}_${it.dateKey}_${it.packageName}" }) { app ->
                    val sharePct = ((app.minutes.toFloat() / totalRangeMinutes.toFloat()) * 100f).coerceIn(0f, 100f)
                    val limitRule = blockingConfig.appLimits[app.packageName]
                    BalanceCard(
                        modifier = Modifier
                            .widthIn(max = 680.dp)
                            .clickable { editingApp = app }
                            .testTag("app_item_${app.id}"),
                        contentPadding = 14.dp
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                AppIconImage(
                                    packageName = app.packageName,
                                    appName = app.appName,
                                    size = 42.dp
                                )
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = app.appName,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        CategoryPill(app.resolvedCategory())
                                        Text(
                                            text = "${sharePct.toInt()}% share",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        if (limitRule != null && (limitRule.dailyLimitMinutes > 0 || limitRule.blockCompletely)) {
                                            Icon(
                                                imageVector = Icons.Rounded.Shield,
                                                contentDescription = "Limit active",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.padding(start = 2.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = "${app.launchCount} open(s) · Longest ${app.longestSessionMinutes}m · ${app.dateKey}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = BalanceAnalytics.formatMinutes(app.minutes.toInt()),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    if (!app.manual) {
                                        TextButton(
                                            onClick = { editingLimitApp = app },
                                            modifier = Modifier.testTag("app_limit_btn_${app.id}")
                                        ) {
                                            Text(
                                                text = if ((limitRule?.dailyLimitMinutes ?: 0) > 0) "${limitRule?.dailyLimitMinutes}m lim" else "Limit",
                                                style = MaterialTheme.typography.labelSmall
                                            )
                                        }
                                    }
                                }
                            }
                            LinearProgressIndicator(
                                progress = { sharePct / 100f },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(999.dp))
                            )
                        }
                    }
                }
            }
        }
    }

    editingLimitApp?.let { app ->
        val existing = blockingConfig.appLimits[app.packageName] ?: AppLimitRule(
            packageName = app.packageName,
            appName = app.appName
        )
        AppLimitEditorDialog(
            appName = app.appName,
            initialRule = existing,
            onDismiss = { editingLimitApp = null },
            onSave = { updated ->
                onUpsertAppLimit(updated)
                editingLimitApp = null
            }
        )
    }

    // Category correction & session detail dialog
    editingApp?.let { app ->
        val appSessions = remember(state.todaySessions, app) {
            if (app.dateKey == BalanceAnalytics.todayKey()) {
                state.todaySessions.filter { it.packageName == app.packageName }
            } else emptyList()
        }
        AlertDialog(
            onDismissRequest = { editingApp = null },
            title = { Text(app.appName) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Choose the category that best describes this app. Your override applies across days.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    AppCategory.entries.forEach { cat ->
                        val selected = app.resolvedCategory() == cat
                        FilterChip(
                            selected = selected,
                            onClick = {
                                onUpdateCategory(app.packageName, app.appName, cat)
                                editingApp = null
                            },
                            label = { Text("${cat.label} — ${cat.tagline}") },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    if (appSessions.isNotEmpty()) {
                        Spacer(Modifier.height(4.dp))
                        HorizontalDivider()
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Recorded sessions today (${appSessions.size})",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        appSessions.take(8).forEach { session ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${UsageStatsCollector.formatTimeOfDay(session.startMillis)} → ${UsageStatsCollector.formatTimeOfDay(session.endMillis)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        if (session.ongoing) {
                                            Text(
                                                text = "Ongoing during last sync",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                    Text(
                                        text = "${session.durationMinutes}m",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    } else if (state.allDailyMeta[app.dateKey]?.usedFallbackPackages?.contains(app.packageName) == true) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Per-session timestamps weren't available for this app, so duration uses Android aggregate stats.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { editingApp = null }) { Text("Done") }
            }
        )
    }

    // Manual entry dialog
    if (showAddDialog) {
        var name by remember { mutableStateOf("") }
        var mins by remember { mutableStateOf("") }
        var cat by remember { mutableStateOf(AppCategory.EDUCATIONAL) }
        var err by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("Add manual activity") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { if (it.length <= 50) name = it; err = null },
                        label = { Text("App or activity name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("manual_app_name_input")
                    )
                    OutlinedTextField(
                        value = mins,
                        onValueChange = { if (it.all(Char::isDigit) && it.length <= 4) { mins = it; err = null } },
                        label = { Text("Duration (minutes)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("manual_duration_input")
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        AppCategory.entries.forEach { c ->
                            FilterChip(
                                selected = cat == c,
                                onClick = { cat = c },
                                label = { Text(c.label) }
                            )
                        }
                    }
                    if (err != null) {
                        Text(err ?: "", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val m = mins.toIntOrNull()
                        if (name.trim().isEmpty() || m == null || m !in 1..1440) {
                            err = "Enter an app name and duration (1–1440 min)."
                        } else {
                            onAddManualEntry(name.trim(), m, cat, BalanceAnalytics.todayKey())
                            showAddDialog = false
                        }
                    },
                    modifier = Modifier.testTag("manual_save_button")
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showRangeDialog) {
        val pickerState = rememberDateRangePickerState()
        AlertDialog(
            onDismissRequest = { showRangeDialog = false },
            title = { Text("Select date range") },
            text = {
                Column(modifier = Modifier.height(360.dp)) {
                    DateRangePicker(state = pickerState, showModeToggle = false)
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val s = pickerState.selectedStartDateMillis?.let { BalanceAnalytics.formatDateFromMillis(it) }
                        val e = pickerState.selectedEndDateMillis?.let { BalanceAnalytics.formatDateFromMillis(it) }
                        if (s != null && e != null) onDateRangeSelected(s, e)
                        showRangeDialog = false
                    }
                ) { Text("Apply") }
            },
            dismissButton = {
                TextButton(onClick = { showRangeDialog = false }) { Text("Cancel") }
            }
        )
    }
}
