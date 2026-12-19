package com.example.ui.navigation

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.core.i18n.stringsFor
import com.example.domain.model.AppLanguage
import com.example.domain.model.AppThemeMode
import com.example.ui.AurumViewModel
import com.example.ui.calendar.CalendarScreen
import com.example.ui.detail.EventDetailSheet
import com.example.ui.settings.SettingsScreen
import com.example.ui.theme.AurumIntelligenceTheme

private const val ROUTE_CALENDAR = "calendar"
private const val ROUTE_SETTINGS = "settings"

@Composable
fun AurumApp(
    viewModel: AurumViewModel,
    initialEventId: String? = null
) {
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val events by viewModel.events.collectAsStateWithLifecycle()
    val providerStatuses by viewModel.providerStatuses.collectAsStateWithLifecycle()
    val filter by viewModel.calendarFilter.collectAsStateWithLifecycle()
    val detailEventId by viewModel.detailEventId.collectAsStateWithLifecycle()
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

        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing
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
            EventDetailSheet(
                event = detailEvent,
                strings = strings,
                language = prefs.language,
                timezone = prefs.timezone,
                nowEpochMs = nowEpochMs,
                onDismiss = { viewModel.closeEventDetail() },
                onToggleAlert = { enabled -> viewModel.toggleEventAlert(detailEvent, enabled) }
            )
        }
    }
}
