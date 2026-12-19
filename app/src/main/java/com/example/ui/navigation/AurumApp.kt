package com.example.ui.navigation

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.core.i18n.AurumStrings
import com.example.core.i18n.stringsFor
import com.example.domain.model.AppLanguage
import com.example.domain.model.AppThemeMode
import com.example.ui.AurumViewModel
import com.example.ui.calendar.CalendarScreen
import com.example.ui.dashboard.DashboardScreen
import com.example.ui.detail.EventDetailSheet
import com.example.ui.history.HistoryScreen
import com.example.ui.intelligence.IntelligenceScreen
import com.example.ui.settings.SettingsScreen
import com.example.ui.theme.AurumIntelligenceTheme
import com.example.ui.theme.AurumTheme

private enum class TerminalRoute(
    val route: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val labelOf: (AurumStrings) -> String
) {
    Dashboard("dashboard", Icons.Rounded.Dashboard, Icons.Outlined.Dashboard, { it.navDashboard }),
    Calendar("calendar", Icons.Rounded.CalendarMonth, Icons.Outlined.CalendarMonth, { it.navCalendar }),
    Intelligence("intelligence", Icons.Rounded.AutoAwesome, Icons.Outlined.AutoAwesome, { it.navIntelligence }),
    History("history", Icons.Rounded.History, Icons.Outlined.History, { it.navHistory }),
    Settings("settings", Icons.Rounded.Settings, Icons.Outlined.Settings, { it.navSettings });

    companion object {
        val all: List<TerminalRoute>
            get() = entries
    }
}

@Composable
fun AurumApp(
    viewModel: AurumViewModel,
    initialEventId: String? = null
) {
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val events by viewModel.events.collectAsStateWithLifecycle()
    val quotes by viewModel.quotes.collectAsStateWithLifecycle()
    val history by viewModel.historicalReleases.collectAsStateWithLifecycle()
    val fedAnnouncements by viewModel.fedAnnouncements.collectAsStateWithLifecycle()
    val providerStatuses by viewModel.providerStatuses.collectAsStateWithLifecycle()
    val journalEntries by viewModel.journalEntries.collectAsStateWithLifecycle()
    val filter by viewModel.calendarFilter.collectAsStateWithLifecycle()
    val selectedIntelEventId by viewModel.selectedIntelEventId.collectAsStateWithLifecycle()
    val selectedHistorySeries by viewModel.selectedHistorySeries.collectAsStateWithLifecycle()
    val detailEventId by viewModel.detailEventId.collectAsStateWithLifecycle()
    val aiStateMap by viewModel.aiStateMap.collectAsStateWithLifecycle()
    val proxyTestState by viewModel.proxyTestState.collectAsStateWithLifecycle()
    val isSyncing by viewModel.isSyncing.collectAsStateWithLifecycle()
    val isOffline by viewModel.isOffline.collectAsStateWithLifecycle()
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
        val navBackStackEntry by navController.currentBackStackEntryAsState()
        val currentRoute = navBackStackEntry?.destination?.route ?: TerminalRoute.Dashboard.route

        val navigateTopLevel: (TerminalRoute) -> Unit = { dest ->
            navController.navigate(dest.route) {
                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        }

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 720.dp

            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets.safeDrawing,
                bottomBar = {
                    if (!useRail) {
                        ColumnBarContainer(
                            currentRoute = currentRoute,
                            strings = strings,
                            onSelect = navigateTopLevel
                        )
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (useRail) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surface,
                            contentColor = MaterialTheme.colorScheme.onSurface
                        ) {
                            TerminalRoute.all.forEach { dest ->
                                val selected = currentRoute == dest.route
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { navigateTopLevel(dest) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = dest.labelOf(strings)
                                        )
                                    },
                                    label = { Text(dest.labelOf(strings), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                    colors = NavigationRailItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.primary,
                                        selectedTextColor = MaterialTheme.colorScheme.primary,
                                        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                        unselectedIconColor = AurumTheme.colors.textMuted,
                                        unselectedTextColor = AurumTheme.colors.textMuted
                                    ),
                                    modifier = Modifier.testTag("nav_${dest.route}")
                                )
                            }
                        }
                    }

                    NavHost(
                        navController = navController,
                        startDestination = TerminalRoute.Dashboard.route,
                        modifier = Modifier.weight(1f)
                    ) {
                        composable(TerminalRoute.Dashboard.route) {
                            DashboardScreen(
                                strings = strings,
                                language = prefs.language,
                                timezone = prefs.timezone,
                                surpriseThresholdPct = prefs.surpriseThresholdPct,
                                quotes = quotes,
                                events = events,
                                fedAnnouncements = fedAnnouncements,
                                isSyncing = isSyncing,
                                isOffline = isOffline,
                                lastFullSyncMs = lastFullSyncMs,
                                nowEpochMs = nowEpochMs,
                                onSyncClick = { viewModel.syncNow() },
                                onEventClick = { viewModel.openEventDetail(it.id) },
                                onAnalyzeClick = { ev ->
                                    viewModel.selectIntelEvent(ev.id)
                                    navigateTopLevel(TerminalRoute.Intelligence)
                                },
                                onOpenSettingsClick = { navigateTopLevel(TerminalRoute.Settings) }
                            )
                        }
                        composable(TerminalRoute.Calendar.route) {
                            CalendarScreen(
                                strings = strings,
                                language = prefs.language,
                                timezone = prefs.timezone,
                                surpriseThresholdPct = prefs.surpriseThresholdPct,
                                events = events,
                                filter = filter,
                                nowEpochMs = nowEpochMs,
                                onViewModeChange = viewModel::updateViewMode,
                                onSearchChange = viewModel::updateSearch,
                                onCategoryChange = viewModel::updateCategoryFilter,
                                onImpactChange = viewModel::updateImpactFilter,
                                onResetFilters = viewModel::resetFilters,
                                onEventClick = { viewModel.openEventDetail(it.id) }
                            )
                        }
                        composable(TerminalRoute.Intelligence.route) {
                            IntelligenceScreen(
                                strings = strings,
                                language = prefs.language,
                                timezone = prefs.timezone,
                                surpriseThresholdPct = prefs.surpriseThresholdPct,
                                events = events,
                                quotes = quotes,
                                selectedEventId = selectedIntelEventId,
                                aiStateMap = aiStateMap,
                                onSelectEvent = viewModel::selectIntelEvent,
                                onGenerateAi = viewModel::generateAiCommentary
                            )
                        }
                        composable(TerminalRoute.History.route) {
                            HistoryScreen(
                                strings = strings,
                                timezone = prefs.timezone,
                                allReleases = history,
                                journalEntries = journalEntries,
                                selectedSeries = selectedHistorySeries,
                                onSelectSeries = viewModel::selectHistorySeries,
                                onOpenEventDetail = { eventId -> viewModel.openEventDetail(eventId) },
                                onDeleteJournalEntry = viewModel::deleteJournalEntry
                            )
                        }
                        composable(TerminalRoute.Settings.route) {
                            SettingsScreen(
                                strings = strings,
                                prefs = prefs,
                                providerStatuses = providerStatuses,
                                proxyTestState = proxyTestState,
                                lastFullSyncMs = lastFullSyncMs,
                                nowEpochMs = nowEpochMs,
                                onLanguageChange = viewModel::setLanguage,
                                onTimezoneChange = viewModel::setTimezone,
                                onThemeChange = viewModel::setThemeMode,
                                onTogglePref = viewModel::updateBooleanPref,
                                onSurpriseThresholdChange = viewModel::setSurpriseThreshold,
                                onSaveProxyUrl = viewModel::saveCustomProxyBaseUrl,
                                onTestProxyUrl = viewModel::testProxyConnection,
                                onClearProxyTestState = viewModel::clearProxyTestState,
                                onSyncIntervalChange = { hrs -> viewModel.setSyncInterval(hrs, context) },
                                onManualSync = { viewModel.syncNow() }
                            )
                        }
                    }
                }
            }
        }

        val detailEvent = events.find { it.id == detailEventId }
        if (detailEvent != null) {
            val existingJournal = journalEntries.find { it.eventId == detailEvent.id }
            EventDetailSheet(
                event = detailEvent,
                quotes = quotes,
                journalEntry = existingJournal,
                surpriseThresholdPct = prefs.surpriseThresholdPct,
                strings = strings,
                language = prefs.language,
                timezone = prefs.timezone,
                nowEpochMs = nowEpochMs,
                onDismiss = { viewModel.closeEventDetail() },
                onToggleAlert = { enabled -> viewModel.toggleEventAlert(detailEvent, enabled) },
                onSaveJournal = { tag, spread, takeaway ->
                    viewModel.saveJournalEntry(detailEvent, tag, spread, takeaway)
                },
                onDeleteJournal = { viewModel.deleteJournalEntry(detailEvent.id) },
                onOpenInIntelligence = {
                    viewModel.closeEventDetail()
                    viewModel.selectIntelEvent(detailEvent.id)
                    navigateTopLevel(TerminalRoute.Intelligence)
                }
            )
        }
    }
}

@Composable
private fun ColumnBarContainer(
    currentRoute: String,
    strings: AurumStrings,
    onSelect: (TerminalRoute) -> Unit
) {
    androidx.compose.foundation.layout.Column {
        HorizontalDivider(color = AurumTheme.colors.borderSubtle, thickness = 0.75.dp)
        NavigationBar(
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface,
            tonalElevation = 0.dp,
            modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
        ) {
            TerminalRoute.all.forEach { dest ->
                val selected = currentRoute == dest.route
                NavigationBarItem(
                    selected = selected,
                    onClick = { onSelect(dest) },
                    icon = {
                        Icon(
                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                            contentDescription = dest.labelOf(strings)
                        )
                    },
                    label = {
                        Text(
                            text = dest.labelOf(strings),
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = MaterialTheme.colorScheme.primary,
                        selectedTextColor = MaterialTheme.colorScheme.primary,
                        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                        unselectedIconColor = AurumTheme.colors.textMuted,
                        unselectedTextColor = AurumTheme.colors.textMuted
                    ),
                    modifier = Modifier.testTag("nav_${dest.route}")
                )
            }
        }
    }
}
