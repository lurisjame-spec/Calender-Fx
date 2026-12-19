package com.example.ui.navigation

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ShowChart
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.core.i18n.stringsFor
import com.example.domain.model.AppLanguage
import com.example.domain.model.AppThemeMode
import com.example.ui.AiBriefUiState
import com.example.ui.AurumViewModel
import com.example.ui.calendar.CalendarScreen
import com.example.ui.detail.EventDetailSheet
import com.example.ui.impact.NewsImpactScreen
import com.example.ui.settings.SettingsScreen
import com.example.ui.theme.AurumTheme
import com.example.ui.theme.AurumIntelligenceTheme

private const val ROUTE_CALENDAR = "calendar"
private const val ROUTE_IMPACT = "impact"
private const val ROUTE_SETTINGS = "settings"

@Composable
fun AurumApp(
    viewModel: AurumViewModel,
    initialEventId: String? = null
) {
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val events by viewModel.events.collectAsStateWithLifecycle()
    val dailyBars by viewModel.dailyBars.collectAsStateWithLifecycle()
    val impactRecords by viewModel.newsImpactRecords.collectAsStateWithLifecycle()
    val impactFilter by viewModel.impactFilter.collectAsStateWithLifecycle()
    val isSyncingFullYear by viewModel.isSyncingFullYear.collectAsStateWithLifecycle()
    val fullYearSyncStatus by viewModel.fullYearSyncStatus.collectAsStateWithLifecycle()
    val providerStatuses by viewModel.providerStatuses.collectAsStateWithLifecycle()
    val filter by viewModel.calendarFilter.collectAsStateWithLifecycle()
    val detailEventId by viewModel.detailEventId.collectAsStateWithLifecycle()
    val aiStateMap by viewModel.aiStateMap.collectAsStateWithLifecycle()
    val isSyncing by viewModel.isSyncing.collectAsStateWithLifecycle()
    val isOffline by viewModel.isOffline.collectAsStateWithLifecycle()
    val lastSyncSummary by viewModel.lastSyncSummary.collectAsStateWithLifecycle()
    val lastFullSyncMs by viewModel.lastFullSyncMs.collectAsStateWithLifecycle()
    val nowEpochMs by viewModel.nowEpochMs.collectAsStateWithLifecycle()

    LaunchedEffect(initialEventId) {
        if (!initialEventId.isNullOrBlank()) {
            viewModel.openEventDetail(initialEventId)
        }
    }

    val isMyanmar = prefs.language == AppLanguage.MYANMAR
    val strings = stringsFor(prefs.language)
    val darkTheme = prefs.themeMode == AppThemeMode.AMOLED_DARK
    val context = LocalContext.current

    AurumIntelligenceTheme(darkTheme = darkTheme, isMyanmar = isMyanmar) {
        val navController = rememberNavController()
        val backStackEntry by navController.currentBackStackEntryAsState()
        val currentRoute = backStackEntry?.destination?.route ?: ROUTE_CALENDAR
        val showBottomBar = currentRoute == ROUTE_CALENDAR || currentRoute == ROUTE_IMPACT

        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (showBottomBar) {
                    androidx.compose.foundation.layout.Column {
                        HorizontalDivider(color = AurumTheme.colors.borderSubtle, thickness = 0.75.dp)
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            tonalElevation = 0.dp
                        ) {
                            NavigationBarItem(
                                selected = currentRoute == ROUTE_CALENDAR,
                                onClick = {
                                    navController.navigate(ROUTE_CALENDAR) {
                                        popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = { Icon(Icons.Rounded.CalendarMonth, contentDescription = strings.navCalendar) },
                                label = { Text(if (isMyanmar) "ပြက္ခဒိန်" else "FX Calendar") },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier.testTag("nav_tab_calendar")
                            )
                            NavigationBarItem(
                                selected = currentRoute == ROUTE_IMPACT,
                                onClick = {
                                    navController.navigate(ROUTE_IMPACT) {
                                        popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = { Icon(Icons.Rounded.ShowChart, contentDescription = "1Y News Impact") },
                                label = { Text(if (isMyanmar) "၁နှစ် Impact" else "1Y Impact") },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier.testTag("nav_tab_impact")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            NavHost(
                navController = navController,
                startDestination = ROUTE_CALENDAR,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                composable(ROUTE_CALENDAR) {
                    CalendarScreen(
                        strings = strings,
                        language = prefs.language,
                        timezone = prefs.timezone,
                        events = events,
                        filter = filter,
                        isSyncing = isSyncing,
                        isOffline = isOffline,
                        syncStatusNote = lastSyncSummary?.note,
                        lastFullSyncMs = lastFullSyncMs,
                        nowEpochMs = nowEpochMs,
                        onViewModeChange = viewModel::updateViewMode,
                        onShiftPeriod = viewModel::shiftCalendarPeriod,
                        onJumpToday = viewModel::jumpToToday,
                        onSearchChange = viewModel::updateSearch,
                        onToggleCurrency = viewModel::toggleCurrencyFilter,
                        onSetCurrencies = viewModel::setCurrencyFilters,
                        onToggleImpact = viewModel::toggleImpactFilter,
                        onSetImpacts = viewModel::setImpactFilters,
                        onCategoryChange = viewModel::updateCategoryFilter,
                        onResetFilters = viewModel::resetFilters,
                        onSyncClick = { viewModel.syncNow() },
                        onOpenSettings = {
                            navController.navigate(ROUTE_SETTINGS) { launchSingleTop = true }
                        },
                        onEventClick = { viewModel.openEventDetail(it.id) }
                    )
                }

                composable(ROUTE_IMPACT) {
                    NewsImpactScreen(
                        strings = strings,
                        language = prefs.language,
                        timezone = prefs.timezone,
                        records = impactRecords,
                        dailyBars = dailyBars,
                        filter = impactFilter,
                        isSyncingFullYear = isSyncingFullYear,
                        syncStatusMessage = fullYearSyncStatus,
                        isOffline = isOffline,
                        onMonthChange = viewModel::updateImpactMonth,
                        onDirectionChange = viewModel::updateImpactDirection,
                        onCategoryChange = viewModel::updateImpactCategory,
                        onSortChange = viewModel::updateImpactSort,
                        onSearchChange = viewModel::updateImpactSearch,
                        onResetFilters = viewModel::resetImpactFilters,
                        onSyncFullYear = { viewModel.syncFullYearImpacts() },
                        onOpenSettings = {
                            navController.navigate(ROUTE_SETTINGS) { launchSingleTop = true }
                        },
                        onEventClick = { viewModel.openEventDetail(it.id) }
                    )
                }

                composable(ROUTE_SETTINGS) {
                    SettingsScreen(
                        strings = strings,
                        prefs = prefs,
                        providerStatuses = providerStatuses,
                        lastFullSyncMs = lastFullSyncMs,
                        nowEpochMs = nowEpochMs,
                        onBack = { navController.popBackStack() },
                        onLanguageChange = viewModel::setLanguage,
                        onTimezoneChange = viewModel::setTimezone,
                        onThemeChange = viewModel::setThemeMode,
                        onTogglePref = viewModel::updateBooleanPref,
                        onSurpriseThresholdChange = viewModel::setSurpriseThreshold,
                        onSyncIntervalChange = { hrs -> viewModel.setSyncInterval(hrs, context) },
                        onManualSync = { viewModel.syncNow() }
                    )
                }
            }
        }

        val detailEvent = events.find { it.id == detailEventId }
        if (detailEvent != null) {
            val detailImpact = remember(detailEvent.id, events, dailyBars) {
                viewModel.impactForEvent(detailEvent)
            }
            val aiState = aiStateMap[detailEvent.id] ?: AiBriefUiState.Idle
            EventDetailSheet(
                event = detailEvent,
                impactRecord = detailImpact,
                aiState = aiState,
                strings = strings,
                language = prefs.language,
                timezone = prefs.timezone,
                nowEpochMs = nowEpochMs,
                onDismiss = { viewModel.closeEventDetail() },
                onToggleAlert = { enabled -> viewModel.toggleEventAlert(detailEvent, enabled) },
                onGenerateAiBrief = { viewModel.generateAiCommentary(detailEvent) }
            )
        }
    }
}
