package com.example.ui

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.AurumApplication
import com.example.core.time.TimezoneUtils
import com.example.data.remote.ApiResult
import com.example.data.remote.NetworkClient
import com.example.data.repository.SyncSummary
import com.example.data.sync.AlertScheduler
import com.example.domain.intelligence.AiMacroBrief
import com.example.domain.intelligence.GoldIntelligenceEngine
import com.example.domain.intelligence.NewsImpactReasonEngine
import com.example.domain.model.ApiProviderStatus
import com.example.domain.model.AppLanguage
import com.example.domain.model.AppThemeMode
import com.example.domain.model.AppTimezone
import com.example.domain.model.CalendarViewMode
import com.example.domain.model.DailyMarketBar
import com.example.domain.model.EconomicEvent
import com.example.domain.model.EventCategory
import com.example.domain.model.EventJournalEntry
import com.example.domain.model.FedAnnouncement
import com.example.domain.model.GoldImpactAnalysis
import com.example.domain.model.HistoricalRelease
import com.example.domain.model.ImpactDirectionFilter
import com.example.domain.model.ImpactLevel
import com.example.domain.model.ImpactSortMode
import com.example.domain.model.MarketQuote
import com.example.domain.model.NewsImpactRecord
import com.example.domain.model.UserPreferencesState
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

sealed interface AiBriefUiState {
    data object Idle : AiBriefUiState
    data object Loading : AiBriefUiState
    data class Success(val brief: AiMacroBrief) : AiBriefUiState
    data class Error(val message: String) : AiBriefUiState
}

sealed interface ProxyTestUiState {
    data object Idle : ProxyTestUiState
    data object Testing : ProxyTestUiState
    data class Success(val message: String) : ProxyTestUiState
    data class Error(val message: String) : ProxyTestUiState
}

data class CalendarFilterState(
    val viewMode: CalendarViewMode = CalendarViewMode.WEEKLY,
    val anchorDate: LocalDate = LocalDate.now(TimezoneUtils.NEW_YORK),
    val searchQuery: String = "",
    val selectedCategory: EventCategory? = null,
    val selectedImpacts: Set<ImpactLevel> = emptySet(),
    val selectedCurrencies: Set<String> = emptySet()
)

data class NewsImpactFilterState(
    val selectedMonthKey: String? = null, // "YYYY-MM" or null for full 1Y
    val directionFilter: ImpactDirectionFilter = ImpactDirectionFilter.ALL,
    val selectedCategory: EventCategory? = null,
    val sortMode: ImpactSortMode = ImpactSortMode.NEWEST,
    val searchQuery: String = ""
)

class AurumViewModel(application: Application) : AndroidViewModel(application) {
    private val container = (application as AurumApplication).container
    private val repo = container.repository
    private val prefsRepo = container.preferences
    private val aiService = container.aiCommentaryService

    val events: StateFlow<List<EconomicEvent>> = repo.eventsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val quotes: StateFlow<List<MarketQuote>> = repo.marketQuotesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val historicalReleases: StateFlow<List<HistoricalRelease>> = repo.historicalReleasesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val fedAnnouncements: StateFlow<List<FedAnnouncement>> = repo.fedAnnouncementsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val providerStatuses: StateFlow<List<ApiProviderStatus>> = repo.providerStatusesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val journalEntries: StateFlow<List<EventJournalEntry>> = repo.journalEntriesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val dailyBars: StateFlow<List<DailyMarketBar>> = repo.dailyBarsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val newsImpactRecords: StateFlow<List<NewsImpactRecord>> =
        combine(events, dailyBars) { evList, bars ->
            NewsImpactReasonEngine.buildRecords(evList, bars)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val preferences: StateFlow<UserPreferencesState> = prefsRepo.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UserPreferencesState())

    val lastFullSyncMs: StateFlow<Long?> = prefsRepo.lastFullSyncFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _proxyTestState = MutableStateFlow<ProxyTestUiState>(ProxyTestUiState.Idle)
    val proxyTestState: StateFlow<ProxyTestUiState> = _proxyTestState.asStateFlow()

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    private val _isOffline = MutableStateFlow(!NetworkClient.isNetworkAvailable(application))
    val isOffline: StateFlow<Boolean> = _isOffline.asStateFlow()

    private val _lastSyncSummary = MutableStateFlow<SyncSummary?>(null)
    val lastSyncSummary: StateFlow<SyncSummary?> = _lastSyncSummary.asStateFlow()

    private val _calendarFilter = MutableStateFlow(CalendarFilterState())
    val calendarFilter: StateFlow<CalendarFilterState> = _calendarFilter.asStateFlow()

    private val _selectedIntelEventId = MutableStateFlow<String?>(null)
    val selectedIntelEventId: StateFlow<String?> = _selectedIntelEventId.asStateFlow()

    private val _selectedHistorySeries = MutableStateFlow("CUUR0000SA0")
    val selectedHistorySeries: StateFlow<String> = _selectedHistorySeries.asStateFlow()

    private val _detailEventId = MutableStateFlow<String?>(null)
    val detailEventId: StateFlow<String?> = _detailEventId.asStateFlow()

    private val _aiStateMap = MutableStateFlow<Map<String, AiBriefUiState>>(emptyMap())
    val aiStateMap: StateFlow<Map<String, AiBriefUiState>> = _aiStateMap.asStateFlow()

    private val _nowEpochMs = MutableStateFlow(System.currentTimeMillis())
    val nowEpochMs: StateFlow<Long> = _nowEpochMs.asStateFlow()

    private val _impactFilter = MutableStateFlow(NewsImpactFilterState())
    val impactFilter: StateFlow<NewsImpactFilterState> = _impactFilter.asStateFlow()

    private val _isSyncingFullYear = MutableStateFlow(false)
    val isSyncingFullYear: StateFlow<Boolean> = _isSyncingFullYear.asStateFlow()

    private val _fullYearSyncStatus = MutableStateFlow<String?>(null)
    val fullYearSyncStatus: StateFlow<String?> = _fullYearSyncStatus.asStateFlow()

    init {
        viewModelScope.launch {
            repo.ensureSeeded()
            syncNow()
        }
        viewModelScope.launch {
            while (true) {
                delay(1_000L)
                _nowEpochMs.value = System.currentTimeMillis()
            }
        }
    }

    fun syncNow() {
        if (_isSyncing.value) return
        viewModelScope.launch {
            _isSyncing.value = true
            _isOffline.value = !NetworkClient.isNetworkAvailable(getApplication())
            try {
                val summary = repo.synchronizeAll()
                _lastSyncSummary.value = summary
                _isOffline.value = summary.isOffline
                val currentPrefs = prefsRepo.preferencesFlow.first()
                val currentEvents = events.value
                if (currentEvents.isNotEmpty()) {
                    AlertScheduler.scheduleUpcomingAlerts(getApplication(), currentEvents, currentPrefs)
                }
            } finally {
                _isSyncing.value = false
            }
        }
    }

    fun syncFullYearImpacts() {
        if (_isSyncingFullYear.value) return
        viewModelScope.launch {
            _isSyncingFullYear.value = true
            _fullYearSyncStatus.value = "Preparing 1Y news & Gold/DXY sync…"
            try {
                val summary = repo.syncFullYearImpacts { msg ->
                    _fullYearSyncStatus.value = msg
                }
                _lastSyncSummary.value = summary
                _isOffline.value = summary.isOffline
                _fullYearSyncStatus.value = summary.note
            } finally {
                _isSyncingFullYear.value = false
            }
        }
    }

    fun updateImpactMonth(monthKey: String?) {
        _impactFilter.value = _impactFilter.value.copy(selectedMonthKey = monthKey)
    }

    fun updateImpactDirection(direction: ImpactDirectionFilter) {
        _impactFilter.value = _impactFilter.value.copy(directionFilter = direction)
    }

    fun updateImpactCategory(category: EventCategory?) {
        _impactFilter.value = _impactFilter.value.copy(selectedCategory = category)
    }

    fun updateImpactSort(sort: ImpactSortMode) {
        _impactFilter.value = _impactFilter.value.copy(sortMode = sort)
    }

    fun updateImpactSearch(query: String) {
        _impactFilter.value = _impactFilter.value.copy(searchQuery = query)
    }

    fun resetImpactFilters() {
        _impactFilter.value = NewsImpactFilterState()
    }

    fun impactForEvent(event: EconomicEvent): NewsImpactRecord {
        return NewsImpactReasonEngine.buildForEvent(event, events.value, dailyBars.value)
    }

    fun analyzeEvent(event: EconomicEvent): GoldImpactAnalysis {
        return GoldIntelligenceEngine.analyze(event, quotes.value)
    }

    fun generateAiCommentary(event: EconomicEvent) {
        val currentState = _aiStateMap.value[event.id]
        if (currentState is AiBriefUiState.Loading) return

        val analysis = analyzeEvent(event)
        val lang = preferences.value.language
        _aiStateMap.value = _aiStateMap.value + (event.id to AiBriefUiState.Loading)

        viewModelScope.launch {
            val result = aiService.generateBrief(event, analysis, lang)
            val newState = result.fold(
                onSuccess = { AiBriefUiState.Success(it) },
                onFailure = {
                    AiBriefUiState.Error(it.localizedMessage ?: "Failed to generate AI commentary.")
                }
            )
            _aiStateMap.value = _aiStateMap.value + (event.id to newState)
        }
    }

    fun openEventDetail(eventId: String) {
        _detailEventId.value = eventId
    }

    fun closeEventDetail() {
        _detailEventId.value = null
    }

    fun selectIntelEvent(eventId: String) {
        _selectedIntelEventId.value = eventId
    }

    fun selectHistorySeries(seriesCode: String) {
        _selectedHistorySeries.value = seriesCode
    }

    fun toggleEventAlert(event: EconomicEvent, enabled: Boolean) {
        viewModelScope.launch {
            repo.setEventAlert(event.id, enabled)
            if (enabled) {
                AlertScheduler.scheduleUpcomingAlerts(
                    getApplication(),
                    listOf(event.copy(alertEnabled = true)),
                    preferences.value
                )
            }
        }
    }

    fun updateViewMode(mode: CalendarViewMode) {
        val next = _calendarFilter.value.copy(viewMode = mode)
        _calendarFilter.value = next
        if (mode == CalendarViewMode.MONTHLY || mode == CalendarViewMode.ALL) {
            val (from, to) = rangeFor(next.anchorDate, mode)
            syncDateRangeIfNeeded(from, to)
        }
    }

    fun shiftCalendarPeriod(delta: Int) {
        val current = _calendarFilter.value
        val nextAnchor = when (current.viewMode) {
            CalendarViewMode.DAILY -> current.anchorDate.plusDays(delta.toLong())
            CalendarViewMode.WEEKLY -> current.anchorDate.plusWeeks(delta.toLong())
            CalendarViewMode.MONTHLY -> current.anchorDate.plusMonths(delta.toLong())
            CalendarViewMode.ALL -> current.anchorDate.plusWeeks(delta.toLong())
        }
        _calendarFilter.value = current.copy(anchorDate = nextAnchor)
        val (from, to) = rangeFor(nextAnchor, current.viewMode)
        syncDateRangeIfNeeded(from, to)
    }

    fun jumpToToday() {
        val today = LocalDate.now(TimezoneUtils.resolveZoneId(preferences.value.timezone))
        _calendarFilter.value = _calendarFilter.value.copy(anchorDate = today)
    }

    private fun rangeFor(anchor: LocalDate, mode: CalendarViewMode): Pair<LocalDate, LocalDate> {
        return when (mode) {
            CalendarViewMode.DAILY -> anchor.minusDays(1) to anchor.plusDays(1)
            CalendarViewMode.WEEKLY -> {
                val sun = anchor.with(TemporalAdjusters.previousOrSame(DayOfWeek.SUNDAY))
                sun to sun.plusDays(6)
            }
            CalendarViewMode.MONTHLY -> anchor.withDayOfMonth(1) to anchor.withDayOfMonth(anchor.lengthOfMonth())
            CalendarViewMode.ALL -> anchor.minusDays(30) to anchor.plusDays(180)
        }
    }

    private fun syncDateRangeIfNeeded(from: LocalDate, to: LocalDate) {
        if (_isSyncing.value) return
        viewModelScope.launch {
            _isSyncing.value = true
            try {
                val summary = repo.syncCalendarRange(from, to)
                _lastSyncSummary.value = summary
                _isOffline.value = summary.isOffline
            } finally {
                _isSyncing.value = false
            }
        }
    }

    fun updateSearch(query: String) {
        _calendarFilter.value = _calendarFilter.value.copy(searchQuery = query)
    }

    fun updateCategoryFilter(category: EventCategory?) {
        _calendarFilter.value = _calendarFilter.value.copy(selectedCategory = category)
    }

    fun toggleImpactFilter(impact: ImpactLevel) {
        val cur = _calendarFilter.value.selectedImpacts
        val next = if (impact in cur) cur - impact else cur + impact
        _calendarFilter.value = _calendarFilter.value.copy(selectedImpacts = next)
    }

    fun setImpactFilters(impacts: Set<ImpactLevel>) {
        _calendarFilter.value = _calendarFilter.value.copy(selectedImpacts = impacts)
    }

    fun toggleCurrencyFilter(currency: String) {
        val code = currency.uppercase()
        val cur = _calendarFilter.value.selectedCurrencies
        val next = if (code in cur) cur - code else cur + code
        _calendarFilter.value = _calendarFilter.value.copy(selectedCurrencies = next)
    }

    fun setCurrencyFilters(currencies: Set<String>) {
        _calendarFilter.value = _calendarFilter.value.copy(selectedCurrencies = currencies.map { it.uppercase() }.toSet())
    }

    fun resetFilters() {
        val cur = _calendarFilter.value
        _calendarFilter.value = CalendarFilterState(
            viewMode = cur.viewMode,
            anchorDate = cur.anchorDate
        )
    }

    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch { prefsRepo.setLanguage(language) }
    }

    fun setTimezone(timezone: AppTimezone) {
        viewModelScope.launch { prefsRepo.setTimezone(timezone) }
    }

    fun setThemeMode(mode: AppThemeMode) {
        viewModelScope.launch { prefsRepo.setThemeMode(mode) }
    }

    fun setDefaultImpact(impact: ImpactLevel) {
        viewModelScope.launch {
            prefsRepo.setDefaultImpact(impact)
            _calendarFilter.value = _calendarFilter.value.copy(selectedImpacts = setOf(impact))
        }
    }

    fun updateBooleanPref(key: String, value: Boolean) {
        viewModelScope.launch {
            prefsRepo.updateBoolean(key, value)
            val updatedPrefs = prefsRepo.preferencesFlow.first()
            AlertScheduler.scheduleUpcomingAlerts(getApplication(), events.value, updatedPrefs)
        }
    }

    fun setSyncInterval(hours: Int, context: Context) {
        viewModelScope.launch {
            prefsRepo.setSyncIntervalHours(hours)
            AlertScheduler.configurePeriodicSync(context, hours)
        }
    }

    fun setSurpriseThreshold(threshold: Double) {
        viewModelScope.launch {
            prefsRepo.setSurpriseThresholdPct(threshold)
        }
    }

    fun saveCustomProxyBaseUrl(url: String) {
        val cleaned = url.trim().trimEnd('/')
        if (cleaned.isNotEmpty() && !cleaned.startsWith("https://")) {
            _proxyTestState.value = ProxyTestUiState.Error("Proxy URL must start with https://")
            return
        }
        viewModelScope.launch {
            prefsRepo.setCustomProxyBaseUrl(cleaned)
            _proxyTestState.value = if (cleaned.isEmpty()) {
                ProxyTestUiState.Idle
            } else {
                ProxyTestUiState.Success("Saved proxy endpoint. Tap Test Connection or Sync.")
            }
        }
    }

    fun testProxyConnection(url: String) {
        val cleaned = url.trim().trimEnd('/')
        if (cleaned.isNotEmpty() && !cleaned.startsWith("https://")) {
            _proxyTestState.value = ProxyTestUiState.Error("Proxy URL must start with https://")
            return
        }
        if (_proxyTestState.value is ProxyTestUiState.Testing) return
        _proxyTestState.value = ProxyTestUiState.Testing
        viewModelScope.launch {
            _proxyTestState.value = when (val res = repo.testMarketProxy(cleaned)) {
                is ApiResult.Success -> ProxyTestUiState.Success(res.data)
                is ApiResult.NotConfigured -> ProxyTestUiState.Error(res.guide)
                is ApiResult.Error -> ProxyTestUiState.Error(res.message)
            }
        }
    }

    fun clearProxyTestState() {
        _proxyTestState.value = ProxyTestUiState.Idle
    }

    fun saveJournalEntry(
        event: EconomicEvent,
        reactionTag: String,
        spreadSlippageNote: String,
        takeawayNote: String
    ) {
        viewModelScope.launch {
            repo.saveJournalEntry(
                EventJournalEntry(
                    eventId = event.id,
                    eventTitle = event.title,
                    seriesCode = event.seriesCode,
                    observedReactionTag = reactionTag.trim(),
                    spreadSlippageNote = spreadSlippageNote.trim(),
                    takeawayNote = takeawayNote.trim(),
                    updatedAtEpochMs = System.currentTimeMillis()
                )
            )
        }
    }

    fun deleteJournalEntry(eventId: String) {
        viewModelScope.launch {
            repo.deleteJournalEntry(eventId)
        }
    }
}
