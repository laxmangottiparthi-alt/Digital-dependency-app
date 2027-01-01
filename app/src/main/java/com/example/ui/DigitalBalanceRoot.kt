package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.CenterFocusStrong
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.Diamond
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.R
import com.example.ai.WellnessAiViewModel
import com.example.blocking.BlockingStore
import com.example.blocking.DistractionBlockerService
import com.example.data.local.LocalUsageStore
import com.example.data.model.CloudState
import com.example.data.model.ThemeMode
import com.example.data.remote.FirestoreRepository
import com.example.domain.BalanceAnalytics
import com.example.ui.auth.performSignOut
import com.example.ui.components.BalanceCard
import com.example.ui.screens.AnalyticsHubScreen
import com.example.ui.screens.AppUsageScreen
import com.example.ui.screens.BlockCenterScreen
import com.example.ui.screens.FocusHubScreen
import com.example.ui.screens.FocusLockOverlay
import com.example.ui.screens.NewDashboardScreen
import com.example.ui.screens.OnboardingAuthScreen
import com.example.ui.screens.PermissionSetupDialog
import com.example.ui.screens.ReportsScreen
import com.example.alerts.SmartAlertsStore
import com.example.alerts.UsageMonitorWorker
import com.example.ui.screens.SettingsPrivacyScreen
import com.example.ui.screens.SmartAlertsHubScreen
import com.example.ui.screens.SmartAlertsTab
import com.example.ui.theme.BrandPurple
import com.example.ui.theme.BrandPurpleGlow
import com.example.ui.theme.DigitalBalanceTheme
import com.example.ui.viewmodel.AppDestination
import com.example.ui.viewmodel.DependencyViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

private data class AppNavItem(
    val destination: AppDestination,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val APP_NAV_ITEMS = listOf(
    AppNavItem(AppDestination.DASHBOARD, "Home", Icons.Rounded.Home, Icons.Outlined.Home),
    AppNavItem(AppDestination.APPS, "Apps", Icons.Rounded.Apps, Icons.Outlined.Apps),
    AppNavItem(AppDestination.ANALYSIS, "Analytics", Icons.Rounded.Analytics, Icons.Outlined.Analytics),
    AppNavItem(AppDestination.BLOCK, "Block", Icons.Rounded.Shield, Icons.Outlined.Shield),
    AppNavItem(AppDestination.FOCUS, "Focus", Icons.Rounded.CenterFocusStrong, Icons.Outlined.CenterFocusStrong)
)

@Composable
fun AppContent() {
    val auth = remember { Firebase.auth }
    var currentUser by remember { mutableStateOf(auth.currentUser) }

    DisposableEffect(auth) {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            currentUser = firebaseAuth.currentUser
        }
        auth.addAuthStateListener(listener)
        onDispose { auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        DigitalBalanceTheme(themeMode = ThemeMode.SYSTEM) {
            OnboardingAuthScreen(
                onAuthSuccess = { currentUser = auth.currentUser }
            )
        }
    } else {
        key(user.uid) {
            val context = LocalContext.current
            val repository = remember(user.uid) {
                FirestoreRepository(context.applicationContext)
            }
            val localStore = remember(user.uid) {
                LocalUsageStore(context.applicationContext)
            }
            val viewModel: DependencyViewModel = viewModel(
                key = user.uid,
                factory = DependencyViewModel.Factory(repository, localStore, user.uid)
            )
            val aiViewModel: WellnessAiViewModel = viewModel(key = "ai_${user.uid}")
            val cloudState by viewModel.uiState.collectAsStateWithLifecycle()
            val themeMode = (cloudState as? CloudState.Success)?.data?.themeMode ?: ThemeMode.SYSTEM

            DigitalBalanceTheme(themeMode = themeMode) {
                AuthenticatedAppShell(
                    viewModel = viewModel,
                    aiViewModel = aiViewModel,
                    cloudState = cloudState
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AuthenticatedAppShell(
    viewModel: DependencyViewModel,
    aiViewModel: WellnessAiViewModel,
    cloudState: CloudState<com.example.ui.viewmodel.DependencyUiState>
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }

    val destination by viewModel.activeDestination.collectAsStateWithLifecycle()
    val analysisSubTab by viewModel.analysisSubTab.collectAsStateWithLifecycle()
    val focusState by viewModel.focusState.collectAsStateWithLifecycle()
    val selectedFocusMode by viewModel.selectedFocusMode.collectAsStateWithLifecycle()
    val showPermissionDialog by viewModel.showPermissionDialog.collectAsStateWithLifecycle()
    val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()
    val aiPlanState by aiViewModel.planState.collectAsStateWithLifecycle()
    val aiMessages by aiViewModel.messages.collectAsStateWithLifecycle()
    val aiChatStatus by aiViewModel.chatStatus.collectAsStateWithLifecycle()
    val blockingConfig by BlockingStore.configFlow.collectAsStateWithLifecycle()
    val restrictionEvents by BlockingStore.eventsFlow.collectAsStateWithLifecycle()
    val focusHistory by BlockingStore.focusHistoryFlow.collectAsStateWithLifecycle()
    val alertsConfig by SmartAlertsStore.configFlow.collectAsStateWithLifecycle()
    val routines by SmartAlertsStore.routinesFlow.collectAsStateWithLifecycle()
    val alertHistory by SmartAlertsStore.historyFlow.collectAsStateWithLifecycle()
    val smartAlertsTab by viewModel.smartAlertsTab.collectAsStateWithLifecycle()
    var accessibilityEnabled by remember { mutableStateOf(DistractionBlockerService.isServiceEnabled(context)) }
    val snackbarHostState = remember { SnackbarHostState() }
    val unreadAlertsCount = remember(alertHistory) { alertHistory.count { !it.isRead } }

    LaunchedEffect(Unit) {
        BlockingStore.ensureLoaded(context)
        SmartAlertsStore.ensureLoaded(context)
    }

    LaunchedEffect(snackbarMessage) {
        snackbarMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearSnackbar()
        }
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.refreshUsageAccessAndSync(context)
        viewModel.refreshFocusLockStatus(context)
        BlockingStore.refreshFromDisk(context)
        SmartAlertsStore.refreshFromDisk(context)
        accessibilityEnabled = DistractionBlockerService.isServiceEnabled(context)
    }

    val todayKey = BalanceAnalytics.todayKey()
    val focusMinutesToday = remember(focusHistory, todayKey) {
        focusHistory.filter { it.dateKey == todayKey }.sumOf { it.durationMinutes }
    }
    val distractionsBlockedToday = remember(restrictionEvents, todayKey) {
        restrictionEvents.count { it.dateKey == todayKey }
    }

    BackHandler(enabled = destination != AppDestination.DASHBOARD && !focusState.isLocked) {
        viewModel.navigateTo(AppDestination.DASHBOARD)
    }

    val onSignOutAction: () -> Unit = {
        performSignOut(
            credentialManager = credentialManager,
            scope = scope
        )
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 700.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                TopAppBar(
                    windowInsets = WindowInsets.statusBars,
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f)
                    ),
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(
                                        Brush.linearGradient(listOf(BrandPurple, BrandPurpleGlow))
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Diamond,
                                    contentDescription = stringResource(R.string.app_name),
                                    tint = Color.White,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    },
                    actions = {
                        if (cloudState is CloudState.Success) {
                            IconButton(
                                onClick = {
                                    viewModel.openSmartAlerts(
                                        if (unreadAlertsCount > 0) SmartAlertsTab.HISTORY else SmartAlertsTab.OVERVIEW
                                    )
                                },
                                modifier = Modifier.testTag("topbar_alerts_button")
                            ) {
                                BadgedBox(
                                    badge = {
                                        if (unreadAlertsCount > 0) {
                                            Badge { Text(unreadAlertsCount.coerceAtMost(99).toString()) }
                                        }
                                    }
                                ) {
                                    Icon(
                                        imageVector = if (destination == AppDestination.SMART_ALERTS) Icons.Rounded.Notifications else Icons.Outlined.Notifications,
                                        contentDescription = "Smart Alerts & History"
                                    )
                                }
                            }
                            IconButton(
                                onClick = {
                                    viewModel.navigateTo(
                                        if (destination == AppDestination.SETTINGS) AppDestination.DASHBOARD else AppDestination.SETTINGS
                                    )
                                },
                                modifier = Modifier.testTag("topbar_settings_button")
                            ) {
                                Icon(
                                    imageVector = if (destination == AppDestination.SETTINGS) Icons.Rounded.Settings else Icons.Outlined.Settings,
                                    contentDescription = "Settings"
                                )
                            }
                        }
                    }
                )
            },
            bottomBar = {
                if (!useRail && cloudState is CloudState.Success) {
                    NavigationBar(
                        windowInsets = WindowInsets.navigationBars,
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        APP_NAV_ITEMS.forEach { item ->
                            val selected = destination == item.destination ||
                                (item.destination == AppDestination.ANALYSIS && destination == AppDestination.REPORTS)
                            val isFocusTab = item.destination == AppDestination.FOCUS
                            NavigationBarItem(
                                selected = selected,
                                onClick = { viewModel.navigateTo(item.destination) },
                                icon = {
                                    if (isFocusTab) {
                                        Box(
                                            modifier = Modifier
                                                .size(if (selected) 36.dp else 32.dp)
                                                .clip(RoundedCornerShape(11.dp))
                                                .background(
                                                    Brush.linearGradient(
                                                        listOf(Color(0xFF6D28D9), Color(0xFF2563EB))
                                                    )
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = item.selectedIcon,
                                                contentDescription = item.label,
                                                tint = Color.White,
                                                modifier = Modifier.size(19.dp)
                                            )
                                        }
                                    } else {
                                        Icon(
                                            imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                            contentDescription = item.label
                                        )
                                    }
                                },
                                label = { Text(item.label, maxLines = 1) },
                                modifier = Modifier.testTag("nav_${item.destination.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            when (cloudState) {
                CloudState.Loading -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator()
                            Text(
                                text = "Loading your wellness dashboard...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                is CloudState.Error -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        BalanceCard(modifier = Modifier.widthIn(max = 460.dp)) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ErrorOutline,
                                    contentDescription = "Error",
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(36.dp)
                                )
                                Text(
                                    text = "Unable to sync your data",
                                    style = MaterialTheme.typography.headlineMedium,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = cloudState.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    OutlinedButton(onClick = onSignOutAction) {
                                        Text("Sign out")
                                    }
                                    Button(onClick = { viewModel.refreshUsageAccessAndSync(context, forceToast = true) }) {
                                        Text("Retry")
                                    }
                                }
                            }
                        }
                    }
                }

                is CloudState.Success -> {
                    val data = cloudState.data
                    LaunchedEffect(data.todayApps) {
                        BlockingStore.updateTodayUsageCache(
                            context,
                            data.todayApps.associate { it.packageName to it.minutes.toInt() }
                        )
                        val longestRecent = data.todaySessions
                            .filter { System.currentTimeMillis() - it.endMillis <= 30 * 60_000L }
                            .maxOfOrNull { it.durationMinutes } ?: 0
                        UsageMonitorWorker.evaluateAndNotify(
                            context = context,
                            todayApps = data.todayApps,
                            yesterdayTotalMinutes = data.yesterdayTotalMinutes,
                            recentContinuousMinutes = longestRecent
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        if (useRail) {
                            NavigationRail(
                                modifier = Modifier.fillMaxHeight(),
                                containerColor = MaterialTheme.colorScheme.surface
                            ) {
                                Spacer(Modifier.width(4.dp))
                                APP_NAV_ITEMS.forEach { item ->
                                    val selected = destination == item.destination
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = { viewModel.navigateTo(item.destination) },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                                contentDescription = item.label
                                            )
                                        },
                                        label = { Text(item.label, maxLines = 1) },
                                        modifier = Modifier.testTag("rail_${item.destination.name.lowercase()}")
                                    )
                                }
                            }
                        }

                        Crossfade(
                            targetState = destination,
                            label = "app_screen_crossfade",
                            modifier = Modifier.weight(1f)
                        ) { target ->
                            when (target) {
                                AppDestination.DASHBOARD -> NewDashboardScreen(
                                    state = data,
                                    onRefreshUsage = {
                                        viewModel.refreshUsageAccessAndSync(context, forceToast = true, forceSync = true)
                                        viewModel.syncTodayUsageToBlocker(context)
                                    },
                                    onOpenPermissionSetup = { viewModel.setPermissionDialogVisible(true) },
                                    onNavigate = viewModel::navigateTo,
                                    onOpenAnalysis = viewModel::openAnalysis,
                                    focusMinutesToday = focusMinutesToday,
                                    distractionsBlockedToday = distractionsBlockedToday,
                                    activeRoutinesCount = routines.count { it.enabled },
                                    unreadAlertsCount = unreadAlertsCount,
                                    onOpenSmartAlerts = { tab -> viewModel.openSmartAlerts(tab) }
                                )

                                AppDestination.APPS -> AppUsageScreen(
                                    state = data,
                                    onOpenPermissionSetup = { viewModel.setPermissionDialogVisible(true) },
                                    onDateRangeSelected = viewModel::setDateRange,
                                    onUpdateCategory = viewModel::updateAppCategory,
                                    onAddManualEntry = viewModel::addManualUsage,
                                    onDeleteEntry = viewModel::deleteUsageEntry,
                                    blockingConfig = blockingConfig,
                                    onUpsertAppLimit = { rule ->
                                        viewModel.upsertAppLimit(context, rule)
                                        viewModel.syncTodayUsageToBlocker(context)
                                    }
                                )

                                AppDestination.ANALYSIS -> AnalyticsHubScreen(
                                    state = data,
                                    activeTab = analysisSubTab,
                                    onSelectTab = viewModel::setAnalysisSubTab,
                                    onDateRangeSelected = viewModel::setDateRange,
                                    onSaveSnapshot = viewModel::saveCurrentReportSnapshot,
                                    onSaveFeedbackNote = { title, body ->
                                        viewModel.saveFeedbackNote(title, body)
                                    },
                                    onToggleHabit = viewModel::toggleHabit,
                                    onSaveAssessment = viewModel::saveAssessment,
                                    aiPlanState = aiPlanState,
                                    aiMessages = aiMessages,
                                    aiChatStatus = aiChatStatus,
                                    onGenerateAiPlan = { aiViewModel.generateActionPlan(data) },
                                    onSendAiMessage = { text -> aiViewModel.sendMessage(text, data) },
                                    onClearAiChat = aiViewModel::clearChat
                                )

                                AppDestination.BLOCK -> BlockCenterScreen(
                                    state = data,
                                    config = blockingConfig,
                                    events = restrictionEvents,
                                    accessibilityEnabled = accessibilityEnabled,
                                    onToggleRule = { rule, enabled -> viewModel.toggleContentRule(context, rule, enabled) },
                                    onUpsertAppLimit = { rule ->
                                        viewModel.upsertAppLimit(context, rule)
                                        viewModel.syncTodayUsageToBlocker(context)
                                    },
                                    onUpdateSchedule = { enabled, s, e -> viewModel.updateBlockingSchedule(context, enabled, s, e) },
                                    onPauseRestrictions = { mins -> viewModel.pauseRestrictions(context, mins) },
                                    onRefreshAccessibility = { accessibilityEnabled = DistractionBlockerService.isServiceEnabled(context) }
                                )

                                AppDestination.FOCUS -> FocusHubScreen(
                                    focusState = focusState,
                                    selectedMode = selectedFocusMode,
                                    blockingConfig = blockingConfig,
                                    focusHistory = focusHistory,
                                    restrictionEvents = restrictionEvents,
                                    onSelectMode = viewModel::selectFocusMode,
                                    onSelectDuration = viewModel::selectFocusDuration,
                                    onStartFocus = { viewModel.startFocusTimer(context) },
                                    onPauseFocus = { viewModel.pauseFocusTimer(context) },
                                    onResetFocus = { viewModel.resetFocusTimer(context) },
                                    onToggleAutoLock = { enabled -> viewModel.setAutoLockEnabled(context, enabled) },
                                    onRefreshLockStatus = { viewModel.refreshFocusLockStatus(context) },
                                    onToggleModeRule = { rule, enabled -> viewModel.toggleContentRule(context, rule, enabled) }
                                )

                                AppDestination.SMART_ALERTS -> SmartAlertsHubScreen(
                                    state = data,
                                    alertsConfig = alertsConfig,
                                    routines = routines,
                                    history = alertHistory,
                                    blockingConfig = blockingConfig,
                                    initialTab = smartAlertsTab,
                                    onBack = { viewModel.navigateTo(AppDestination.DASHBOARD) },
                                    onUpsertAppLimit = { rule ->
                                        viewModel.upsertAppLimit(context, rule)
                                        viewModel.syncTodayUsageToBlocker(context)
                                    },
                                    onOpenPermissionSetup = { viewModel.setPermissionDialogVisible(true) },
                                    onShowMessage = { msg -> viewModel.showSnackbar(msg) }
                                )

                                AppDestination.REPORTS -> ReportsScreen(
                                    state = data,
                                    onDateRangeSelected = viewModel::setDateRange,
                                    onSaveSnapshot = viewModel::saveCurrentReportSnapshot
                                )

                                AppDestination.SETTINGS -> SettingsPrivacyScreen(
                                    state = data,
                                    onOpenPermissionSetup = { viewModel.setPermissionDialogVisible(true) },
                                    onOpenSmartAlerts = { viewModel.openSmartAlerts(SmartAlertsTab.SETTINGS) },
                                    onUpdateGoalHours = { hours ->
                                        viewModel.updatePreferences(context = context, dailyGoalHours = hours)
                                    },
                                    onUpdateSchedule = { start, end, bed ->
                                        viewModel.updatePreferences(
                                            context = context,
                                            focusStartHour = start,
                                            focusEndHour = end,
                                            bedtimeHour = bed
                                        )
                                    },
                                    onUpdateNotifications = { nf, nb, ng, nbed ->
                                        viewModel.updatePreferences(
                                            context = context,
                                            notifyFocus = nf,
                                            notifyBreaks = nb,
                                            notifyGoals = ng,
                                            notifyBedtime = nbed
                                        )
                                    },
                                    onThemeModeChange = { mode ->
                                        viewModel.updatePreferences(context = context, themeMode = mode)
                                    },
                                    onToggleCloudSync = viewModel::setCloudSyncEnabled,
                                    onSignOut = onSignOutAction,
                                    onDeleteAllData = { viewModel.deleteAllCloudData(context) }
                                )
                            }
                        }
                    }

                    if (showPermissionDialog) {
                        PermissionSetupDialog(
                            hasPermission = data.hasUsagePermission,
                            onDismiss = { viewModel.setPermissionDialogVisible(false) },
                            onRefreshCheck = {
                                viewModel.refreshUsageAccessAndSync(context, forceToast = true, forceSync = true)
                                viewModel.setPermissionDialogVisible(false)
                            }
                        )
                    }
                }
            }
        }

        if (focusState.isLocked && focusState.isRunning) {
            FocusLockOverlay(
                focusState = focusState,
                onUnlockedEarly = { viewModel.unlockFocusWithConfirmation(context) }
            )
        }
    }
}
