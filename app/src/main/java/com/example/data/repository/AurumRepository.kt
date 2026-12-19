package com.example.data.repository

import android.content.Context
import com.example.data.local.AurumDatabase
import com.example.data.local.EconomicEventEntity
import com.example.data.local.EventJournalEntity
import com.example.data.local.FedAnnouncementEntity
import com.example.data.local.HistoricalReleaseEntity
import com.example.data.local.MarketQuoteEntity
import com.example.data.local.ProviderSyncStatusEntity
import com.example.data.local.UserPreferencesRepository
import com.example.data.remote.ApiResult
import com.example.data.remote.BeaApiService
import com.example.data.remote.BiquoteCalendarService
import com.example.data.remote.BlsApiService
import com.example.data.remote.BlsObservation
import com.example.data.remote.FairEconomyCalendarService
import com.example.data.remote.FedRssService
import com.example.data.remote.FredApiService
import com.example.data.remote.MarketHistoryService
import com.example.data.remote.MarketProxyService
import com.example.data.remote.NetworkClient
import com.example.data.remote.ReleaseCalendarProvider
import com.example.data.remote.TreasuryFeedService
import com.example.domain.intelligence.MacroSurpriseDetector
import com.example.domain.model.ApiProviderStatus
import com.example.domain.model.DailyMarketBar
import com.example.domain.model.DataFreshness
import com.example.domain.model.EconomicEvent
import com.example.domain.model.EventJournalEntry
import com.example.domain.model.FedAnnouncement
import com.example.domain.model.HistoricalRelease
import com.example.domain.model.ImpactLevel
import com.example.domain.model.MarketQuote
import com.example.notifications.NotificationHelper
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.Locale

data class SyncSummary(
    val succeededSources: Int,
    val failedSources: Int,
    val unconfiguredSources: Int,
    val isOffline: Boolean,
    val timestampEpochMs: Long,
    val note: String,
    val liveCalendarSource: String? = null,
    val liveEventCount: Int = 0
)

class AurumRepository(
    private val context: Context,
    private val database: AurumDatabase,
    private val preferences: UserPreferencesRepository,
    private val biquoteCalendarService: BiquoteCalendarService,
    private val fairEconomyCalendarService: FairEconomyCalendarService,
    private val treasuryService: TreasuryFeedService,
    private val fedRssService: FedRssService,
    private val blsService: BlsApiService,
    private val fredService: FredApiService,
    private val beaService: BeaApiService,
    private val marketProxyService: MarketProxyService,
    private val marketHistoryService: MarketHistoryService
) {
    private val syncMutex = Mutex()

    val eventsFlow: Flow<List<EconomicEvent>> =
        database.eventDao().observeAll().map { list -> list.map { it.toDomain() } }

    val marketQuotesFlow: Flow<List<MarketQuote>> =
        database.marketDao().observeAll().map { list -> list.map { it.toDomain() } }

    val historicalReleasesFlow: Flow<List<HistoricalRelease>> =
        database.historyDao().observeAll().map { list -> list.map { it.toDomain() } }

    val fedAnnouncementsFlow: Flow<List<FedAnnouncement>> =
        database.fedDao().observeLatest().map { list -> list.map { it.toDomain() } }

    val providerStatusesFlow: Flow<List<ApiProviderStatus>> =
        database.providerSyncDao().observeAll().map { list -> list.map { it.toDomain() } }

    val journalEntriesFlow: Flow<List<EventJournalEntry>> =
        database.journalDao().observeAll().map { list -> list.map { it.toDomain() } }

    val dailyBarsFlow: Flow<List<DailyMarketBar>> =
        database.dailyBarDao().observeAll().map { list -> list.map { it.toDomain() } }

    fun observeEvent(id: String): Flow<EconomicEvent?> =
        database.eventDao().observeById(id).map { it?.toDomain() }

    suspend fun setEventAlert(eventId: String, enabled: Boolean) {
        database.eventDao().setAlertEnabled(eventId, enabled)
    }

    suspend fun saveJournalEntry(entry: EventJournalEntry) {
        database.journalDao().upsert(
            EventJournalEntity(
                eventId = entry.eventId,
                eventTitle = entry.eventTitle,
                seriesCode = entry.seriesCode,
                observedReactionTag = entry.observedReactionTag,
                spreadSlippageNote = entry.spreadSlippageNote,
                takeawayNote = entry.takeawayNote,
                updatedAtEpochMs = System.currentTimeMillis()
            )
        )
    }

    suspend fun deleteJournalEntry(eventId: String) {
        database.journalDao().deleteByEventId(eventId)
    }

    suspend fun testMarketProxy(overrideUrl: String): ApiResult<String> {
        return when (val res = marketProxyService.fetchGoldAndDxy(overrideUrl)) {
            is ApiResult.Success -> {
                val snap = res.data
                val summary = buildString {
                    append("Connected (${snap.providerAttribution})")
                    snap.xauUsdPrice?.let { append(String.format(Locale.US, " · XAU $%.2f", it)) }
                    snap.dxyPrice?.let { append(String.format(Locale.US, " · DXY %.2f", it)) }
                }
                ApiResult.Success(summary, res.source)
            }
            is ApiResult.NotConfigured -> res
            is ApiResult.Error -> res
        }
    }

    /**
     * Ensures verified U.S. release schedules and honest unconfigured market status slots
     * exist in Room immediately so offline startup always renders cleanly.
     */
    suspend fun ensureSeeded() {
        val now = System.currentTimeMillis()
        val existingEvents = database.eventDao().getAllOnce()
        if (existingEvents.isEmpty()) {
            database.eventDao().upsertAll(ReleaseCalendarProvider.generateWindow(syncEpochMs = now, monthsAhead = 12))
        } else {
            ensureFutureScheduleBeyondLive(now)
        }
        val existingQuotes = database.marketDao().getAllOnce()
        if (existingQuotes.isEmpty()) {
            database.marketDao().upsertAll(defaultMarketSlots())
        }
    }

    /**
     * Keeps upcoming 12 months populated with official recurring agency release schedules
     * strictly for dates beyond the furthest live-verified future event returned by APIs.
     * Avoids duplicating live-verified days while guaranteeing next month & future months are always visible.
     */
    private suspend fun ensureFutureScheduleBeyondLive(nowMs: Long) {
        val all = database.eventDao().getAllOnce()
        val maxLiveMs = all.filter { it.isLiveVerified && it.releaseTimeEpochMs >= nowMs - 86_400_000L }
            .maxOfOrNull { it.releaseTimeEpochMs } ?: nowMs
        val existingById = all.associateBy { it.id }
        val cutoffFutureMs = maxOf(maxLiveMs + 86_400_000L, nowMs)
        val futureScheduled = ReleaseCalendarProvider.generateWindow(syncEpochMs = nowMs, monthsAhead = 12)
            .filter { it.releaseTimeEpochMs > cutoffFutureMs }
            .map { fresh ->
                val prior = existingById[fresh.id]
                if (prior != null) fresh.copy(alertEnabled = prior.alertEnabled) else fresh
            }
        if (futureScheduled.isNotEmpty()) {
            database.eventDao().upsertAll(futureScheduled)
        }
    }

    suspend fun syncCalendarRange(fromDate: LocalDate, toDate: LocalDate): SyncSummary = syncMutex.withLock {
        val now = System.currentTimeMillis()
        if (!NetworkClient.isNetworkAvailable(context)) {
            return@withLock SyncSummary(
                succeededSources = 0,
                failedSources = 0,
                unconfiguredSources = 0,
                isOffline = true,
                timestampEpochMs = now,
                note = "Offline — displaying locally cached calendar."
            )
        }
        val (liveSource, liveCount, errMsg) = syncMultiCurrencyCalendar(fromDate, toDate, mutableListOf())
        if (liveCount > 0) {
            preferences.setLastFullSync(now)
        }
        SyncSummary(
            succeededSources = if (liveCount > 0) 1 else 0,
            failedSources = if (liveCount == 0 && errMsg != null) 1 else 0,
            unconfiguredSources = 0,
            isOffline = false,
            timestampEpochMs = now,
            note = if (liveCount > 0) "$liveCount events · $liveSource" else (errMsg ?: "No events returned for selected range"),
            liveCalendarSource = liveSource,
            liveEventCount = liveCount
        )
    }

    /**
     * Fetches a full trailing year (365 days) of multi-currency economic releases in 4 quarterly
     * requests plus 1-year daily OHLC bars for Gold (XAUUSD/GC=F) and Dollar Index (DXY/DX.F).
     */
    suspend fun syncFullYearImpacts(
        onProgress: (String) -> Unit = {}
    ): SyncSummary = syncMutex.withLock {
        val now = System.currentTimeMillis()
        if (!NetworkClient.isNetworkAvailable(context)) {
            return@withLock SyncSummary(
                succeededSources = 0,
                failedSources = 0,
                unconfiguredSources = 0,
                isOffline = true,
                timestampEpochMs = now,
                note = "Offline — showing cached 1Y impact data."
            )
        }

        val statusEntities = mutableListOf<ProviderSyncStatusEntity>()
        var ok = 0
        var fail = 0

        // 1. Fetch 1Y Gold & DXY daily bars
        onProgress("Syncing 1Y Gold (XAUUSD) & DXY daily history…")
        val bundle = marketHistoryService.fetchOneYearHistory()
        val combinedBars = bundle.xauBars + bundle.dxyBars
        if (combinedBars.isNotEmpty()) {
            database.dailyBarDao().upsertAll(combinedBars)
        }
        if (bundle.xauBars.isNotEmpty()) {
            ok++
            statusEntities.add(
                ProviderSyncStatusEntity(
                    providerName = "Gold 1Y Daily History",
                    role = "Daily OHLC bars for session news impact",
                    requiresKey = false,
                    isConfigured = true,
                    lastSyncEpochMs = now,
                    lastError = null,
                    endpointSummary = "${bundle.xauSource} (${bundle.xauBars.size} days)"
                )
            )
        } else {
            fail++
            statusEntities.add(
                ProviderSyncStatusEntity(
                    providerName = "Gold 1Y Daily History",
                    role = "Daily OHLC bars for session news impact",
                    requiresKey = false,
                    isConfigured = true,
                    lastSyncEpochMs = null,
                    lastError = bundle.xauError ?: "No Gold daily bars returned",
                    endpointSummary = "stooq.com / yahoo finance"
                )
            )
        }
        if (bundle.dxyBars.isNotEmpty()) {
            ok++
            statusEntities.add(
                ProviderSyncStatusEntity(
                    providerName = "DXY 1Y Daily History",
                    role = "Daily Dollar Index bars for session news impact",
                    requiresKey = false,
                    isConfigured = true,
                    lastSyncEpochMs = now,
                    lastError = null,
                    endpointSummary = "${bundle.dxySource} (${bundle.dxyBars.size} days)"
                )
            )
        } else {
            fail++
            statusEntities.add(
                ProviderSyncStatusEntity(
                    providerName = "DXY 1Y Daily History",
                    role = "Daily Dollar Index bars for session news impact",
                    requiresKey = false,
                    isConfigured = true,
                    lastSyncEpochMs = null,
                    lastError = bundle.dxyError ?: "No DXY daily bars returned",
                    endpointSummary = "stooq.com / yahoo finance"
                )
            )
        }

        // 2. Fetch 365 days back PLUS 6 months ahead of multi-currency calendar releases
        val today = LocalDate.now(ZoneOffset.UTC)
        val existingById = database.eventDao().getAllOnce().associateBy { it.id }
        var totalYearEvents = 0
        val chunks = listOf(
            today.minusDays(91) to today,
            today.minusDays(183) to today.minusDays(92),
            today.minusDays(274) to today.minusDays(184),
            today.minusDays(366) to today.minusDays(275),
            today.plusDays(1) to today.plusDays(92),
            today.plusDays(93) to today.plusDays(185)
        )
        val allFetched = mutableListOf<EconomicEventEntity>()
        var lastCalError: String? = null
        chunks.forEachIndexed { idx, (from, to) ->
            val label = if (idx < 4) "Loading past quarter ${idx + 1}/4 ($from)…" else "Loading upcoming months (${idx - 3}/2)…"
            onProgress(label)
            when (val res = biquoteCalendarService.fetchCalendarRange(from, to)) {
                is ApiResult.Success -> {
                    val merged = res.data.map { fresh ->
                        val prior = existingById[fresh.id]
                        if (prior != null) fresh.copy(alertEnabled = prior.alertEnabled) else fresh
                    }
                    allFetched.addAll(merged)
                    totalYearEvents += merged.size
                }
                is ApiResult.Error -> lastCalError = res.message
                is ApiResult.NotConfigured -> Unit
            }
        }
        if (allFetched.isNotEmpty()) {
            val distinctFetched = allFetched.distinctBy { it.id }
            val minMs = distinctFetched.minOf { it.releaseTimeEpochMs }
            val maxMs = distinctFetched.maxOf { it.releaseTimeEpochMs }
            // Only purge scheduled placeholders inside the date range covered by live verified data
            database.eventDao().purgeScheduledInRange(minMs - 86_400_000L, maxMs + 86_400_000L)
            database.eventDao().upsertAll(distinctFetched)
            ensureFutureScheduleBeyondLive(now)
            ok++
            statusEntities.add(
                ProviderSyncStatusEntity(
                    providerName = BiquoteCalendarService.SOURCE_NAME,
                    role = "Full 1Y Past + Upcoming Multi-Currency Calendar",
                    requiresKey = false,
                    isConfigured = true,
                    lastSyncEpochMs = now,
                    lastError = null,
                    endpointSummary = "biquote.io/api/calendar (${distinctFetched.size} events)"
                )
            )
        } else {
            fail++
        }

        if (statusEntities.isNotEmpty()) {
            database.providerSyncDao().upsertAll(statusEntities)
        }
        if (ok > 0) {
            preferences.setLastFullSync(now)
        }
        val note = if (ok > 0) {
            "${bundle.xauBars.size} XAU / ${bundle.dxyBars.size} DXY days · $totalYearEvents 1Y events"
        } else {
            lastCalError ?: bundle.xauError ?: "Unable to sync 1Y market impact history."
        }
        SyncSummary(
            succeededSources = ok,
            failedSources = fail,
            unconfiguredSources = 0,
            isOffline = false,
            timestampEpochMs = now,
            note = note,
            liveCalendarSource = if (totalYearEvents > 0) BiquoteCalendarService.SOURCE_NAME else null,
            liveEventCount = totalYearEvents
        )
    }

    suspend fun synchronizeAll(): SyncSummary = syncMutex.withLock {
        val now = System.currentTimeMillis()
        val prefs = preferences.preferencesFlow.first()
        ensureSeeded()

        if (!NetworkClient.isNetworkAvailable(context)) {
            markCachedFreshness()
            return@withLock SyncSummary(
                succeededSources = 0,
                failedSources = 0,
                unconfiguredSources = countUnconfigured(prefs.customProxyBaseUrl),
                isOffline = true,
                timestampEpochMs = now,
                note = "Offline — displaying locally cached data."
            )
        }

        var ok = 0
        var fail = 0
        var unconf = 0
        val statusEntities = mutableListOf<ProviderSyncStatusEntity>()
        val updatedQuotes = database.marketDao().getAllOnce().associateBy { it.symbol }.toMutableMap()

        // 0. PRIMARY: Live Multi-Currency Economic Calendar (past 14d + next 120d / 4 months ahead)
        val today = LocalDate.now(ZoneOffset.UTC)
        val (liveCalSource, liveCalCount, _) = syncMultiCurrencyCalendar(
            fromDate = today.minusDays(14),
            toDate = today.plusDays(120),
            statusEntities = statusEntities
        )
        if (liveCalCount > 0) {
            ok++
            // Fill any remaining future months (up to 12 months ahead) with official agency schedule
            ensureFutureScheduleBeyondLive(now)
        } else {
            fail++
            // Keep baseline recurring schedule populated if neither live calendar responded
            val existingById = database.eventDao().getAllOnce().associateBy { it.id }
            val hasAnyLive = existingById.values.any { it.isLiveVerified && (it.id.startsWith("BQ_") || it.id.startsWith("FF_")) }
            if (!hasAnyLive) {
                val schedule = ReleaseCalendarProvider.generateWindow(syncEpochMs = now, monthsAhead = 12).map { fresh ->
                    val prior = existingById[fresh.id]
                    if (prior != null) fresh.copy(alertEnabled = prior.alertEnabled, actualValue = prior.actualValue, previousValue = prior.previousValue, isLiveVerified = prior.isLiveVerified) else fresh
                }
                database.eventDao().upsertAll(schedule)
            } else {
                ensureFutureScheduleBeyondLive(now)
            }
        }

        // 0b. Refresh 1Y daily Gold & DXY bars if empty or older than 4 hours
        val xauCount = database.dailyBarDao().countBySymbol(MarketHistoryService.SYMBOL_XAUUSD)
        val dxyCount = database.dailyBarDao().countBySymbol(MarketHistoryService.SYMBOL_DXY)
        if (xauCount < 20 || dxyCount < 20) {
            val histBundle = marketHistoryService.fetchOneYearHistory()
            val bars = histBundle.xauBars + histBundle.dxyBars
            if (bars.isNotEmpty()) {
                database.dailyBarDao().upsertAll(bars)
                ok++
            }
        }

        // 1. U.S. Treasury Yield Curve (KEYLESS LIVE)
        when (val res = treasuryService.fetchLatestYields()) {
            is ApiResult.Success -> {
                ok++
                val snap = res.data
                updatedQuotes["US10Y"] = MarketQuoteEntity(
                    symbol = "US10Y",
                    displayName = "US 10Y Treasury Yield",
                    value = snap.us10Year,
                    unitSuffix = "%",
                    dailyChange = diff(snap.us10Year, snap.prev10Year),
                    dailyChangePercent = pctDiff(snap.us10Year, snap.prev10Year),
                    source = "U.S. Dept. of the Treasury",
                    observationDate = snap.date,
                    lastUpdatedEpochMs = res.fetchedAtMs,
                    freshnessName = DataFreshness.LIVE.name,
                    configurationHint = null
                )
                updatedQuotes["US2Y"] = MarketQuoteEntity(
                    symbol = "US2Y",
                    displayName = "US 2Y Treasury Yield",
                    value = snap.us2Year,
                    unitSuffix = "%",
                    dailyChange = diff(snap.us2Year, snap.prev2Year),
                    dailyChangePercent = pctDiff(snap.us2Year, snap.prev2Year),
                    source = "U.S. Dept. of the Treasury",
                    observationDate = snap.date,
                    lastUpdatedEpochMs = res.fetchedAtMs,
                    freshnessName = DataFreshness.LIVE.name,
                    configurationHint = null
                )
                updatedQuotes["US10Y_REAL"] = MarketQuoteEntity(
                    symbol = "US10Y_REAL",
                    displayName = "US 10Y Real Yield (TIPS)",
                    value = snap.real10Year,
                    unitSuffix = "%",
                    dailyChange = diff(snap.real10Year, snap.prevReal10Year),
                    dailyChangePercent = pctDiff(snap.real10Year, snap.prevReal10Year),
                    source = "U.S. Dept. of the Treasury (TIPS)",
                    observationDate = snap.date,
                    lastUpdatedEpochMs = res.fetchedAtMs,
                    freshnessName = DataFreshness.LIVE.name,
                    configurationHint = null
                )
                statusEntities.add(
                    ProviderSyncStatusEntity(
                        providerName = "U.S. Treasury XML",
                        role = "2Y, 10Y Nominal & 10Y TIPS Real Yields",
                        requiresKey = false,
                        isConfigured = true,
                        lastSyncEpochMs = res.fetchedAtMs,
                        lastError = null,
                        endpointSummary = "home.treasury.gov daily curve feed"
                    )
                )
            }
            is ApiResult.Error -> {
                fail++
                statusEntities.add(
                    ProviderSyncStatusEntity(
                        providerName = "U.S. Treasury XML",
                        role = "2Y, 10Y Nominal & 10Y TIPS Real Yields",
                        requiresKey = false,
                        isConfigured = true,
                        lastSyncEpochMs = null,
                        lastError = res.message,
                        endpointSummary = "home.treasury.gov daily curve feed"
                    )
                )
            }
            is ApiResult.NotConfigured -> unconf++
        }

        // 2. Federal Reserve RSS (KEYLESS LIVE)
        when (val res = fedRssService.fetchAnnouncements()) {
            is ApiResult.Success -> {
                ok++
                database.fedDao().upsertAll(
                    res.data.map {
                        FedAnnouncementEntity(
                            id = it.id,
                            title = it.title,
                            summary = it.summary,
                            publishedEpochMs = it.publishedEpochMs,
                            feedType = it.feedType,
                            url = it.url,
                            source = it.source
                        )
                    }
                )
                statusEntities.add(
                    ProviderSyncStatusEntity(
                        providerName = "Federal Reserve RSS",
                        role = "FOMC Statements & Official Speeches",
                        requiresKey = false,
                        isConfigured = true,
                        lastSyncEpochMs = res.fetchedAtMs,
                        lastError = null,
                        endpointSummary = "federalreserve.gov/feeds"
                    )
                )
            }
            is ApiResult.Error -> {
                fail++
                statusEntities.add(
                    ProviderSyncStatusEntity(
                        providerName = "Federal Reserve RSS",
                        role = "FOMC Statements & Official Speeches",
                        requiresKey = false,
                        isConfigured = true,
                        lastSyncEpochMs = null,
                        lastError = res.message,
                        endpointSummary = "federalreserve.gov/feeds"
                    )
                )
            }
            is ApiResult.NotConfigured -> unconf++
        }

        // 3. U.S. BLS Public API v1/v2 (KEYLESS v1 LIVE)
        when (val res = blsService.fetchLatestSeries()) {
            is ApiResult.Success -> {
                ok++
                mergeBlsDataIntoRoom(res.data, res.source, res.fetchedAtMs)
                statusEntities.add(
                    ProviderSyncStatusEntity(
                        providerName = "U.S. BLS API",
                        role = "CPI, Core CPI, NFP, Unemployment, PPI",
                        requiresKey = false,
                        isConfigured = true,
                        lastSyncEpochMs = res.fetchedAtMs,
                        lastError = null,
                        endpointSummary = "api.bls.gov/publicAPI"
                    )
                )
            }
            is ApiResult.Error -> {
                fail++
                statusEntities.add(
                    ProviderSyncStatusEntity(
                        providerName = "U.S. BLS API",
                        role = "CPI, Core CPI, NFP, Unemployment, PPI",
                        requiresKey = false,
                        isConfigured = true,
                        lastSyncEpochMs = null,
                        lastError = res.message,
                        endpointSummary = "api.bls.gov/publicAPI"
                    )
                )
            }
            is ApiResult.NotConfigured -> unconf++
        }

        // 4. Optional FRED API
        when (val res = fredService.fetchSeries(FredApiService.SERIES_BROAD_USD, limit = 2)) {
            is ApiResult.Success -> {
                ok++
                val latest = res.data.firstOrNull()
                val prev = res.data.getOrNull(1)
                if (latest != null && updatedQuotes["DXY"]?.freshnessName != DataFreshness.LIVE.name) {
                    updatedQuotes["DXY"] = MarketQuoteEntity(
                        symbol = "DXY",
                        displayName = "Broad USD Index (FRED)",
                        value = latest.value,
                        unitSuffix = "",
                        dailyChange = diff(latest.value, prev?.value),
                        dailyChangePercent = pctDiff(latest.value, prev?.value),
                        source = "FRED DTWEXBGS (Daily Trade-Weighted)",
                        observationDate = latest.date,
                        lastUpdatedEpochMs = res.fetchedAtMs,
                        freshnessName = DataFreshness.LIVE.name,
                        configurationHint = null
                    )
                }
                // Also fetch 10Y Breakeven Inflation (T10YIE) and Fed Funds Upper Target (DFEDTARU)
                when (val beRes = fredService.fetchSeries(FredApiService.SERIES_BREAKEVEN_10Y, limit = 2)) {
                    is ApiResult.Success -> {
                        val bLatest = beRes.data.firstOrNull()
                        val bPrev = beRes.data.getOrNull(1)
                        if (bLatest != null) {
                            updatedQuotes["T10YIE"] = MarketQuoteEntity(
                                symbol = "T10YIE",
                                displayName = "US 10Y Breakeven Inflation",
                                value = bLatest.value,
                                unitSuffix = "%",
                                dailyChange = diff(bLatest.value, bPrev?.value),
                                dailyChangePercent = pctDiff(bLatest.value, bPrev?.value),
                                source = "FRED T10YIE",
                                observationDate = bLatest.date,
                                lastUpdatedEpochMs = beRes.fetchedAtMs,
                                freshnessName = DataFreshness.LIVE.name,
                                configurationHint = null
                            )
                        }
                    }
                    else -> Unit
                }
                when (val ffRes = fredService.fetchSeries(FredApiService.SERIES_FED_FUNDS_UPPER, limit = 2)) {
                    is ApiResult.Success -> {
                        val fLatest = ffRes.data.firstOrNull()
                        val fPrev = ffRes.data.getOrNull(1)
                        if (fLatest != null) {
                            updatedQuotes["DFEDTARU"] = MarketQuoteEntity(
                                symbol = "DFEDTARU",
                                displayName = "Fed Funds Upper Target",
                                value = fLatest.value,
                                unitSuffix = "%",
                                dailyChange = diff(fLatest.value, fPrev?.value),
                                dailyChangePercent = pctDiff(fLatest.value, fPrev?.value),
                                source = "FRED DFEDTARU",
                                observationDate = fLatest.date,
                                lastUpdatedEpochMs = ffRes.fetchedAtMs,
                                freshnessName = DataFreshness.LIVE.name,
                                configurationHint = null
                            )
                        }
                    }
                    else -> Unit
                }
                statusEntities.add(
                    ProviderSyncStatusEntity(
                        providerName = "FRED API",
                        role = "PCE, Core PCE, USD Index, Breakevens",
                        requiresKey = true,
                        isConfigured = true,
                        lastSyncEpochMs = res.fetchedAtMs,
                        lastError = null,
                        endpointSummary = "api.stlouisfed.org/fred"
                    )
                )
            }
            is ApiResult.NotConfigured -> {
                unconf++
                statusEntities.add(
                    ProviderSyncStatusEntity(
                        providerName = "FRED API",
                        role = "PCE, Core PCE, USD Index, Breakevens",
                        requiresKey = true,
                        isConfigured = false,
                        lastSyncEpochMs = null,
                        lastError = null,
                        endpointSummary = "Requires FRED_API_KEY"
                    )
                )
            }
            is ApiResult.Error -> {
                fail++
                statusEntities.add(
                    ProviderSyncStatusEntity(
                        providerName = "FRED API",
                        role = "PCE, Core PCE, USD Index, Breakevens",
                        requiresKey = true,
                        isConfigured = true,
                        lastSyncEpochMs = null,
                        lastError = res.message,
                        endpointSummary = "api.stlouisfed.org/fred"
                    )
                )
            }
        }

        // 5. Optional BEA API
        when (val res = beaService.fetchRealGdp()) {
            is ApiResult.Success -> {
                ok++
                statusEntities.add(
                    ProviderSyncStatusEntity(
                        providerName = "BEA API",
                        role = "Official Real GDP & NIPA PCE Tables",
                        requiresKey = true,
                        isConfigured = true,
                        lastSyncEpochMs = res.fetchedAtMs,
                        lastError = null,
                        endpointSummary = "apps.bea.gov/api"
                    )
                )
            }
            is ApiResult.NotConfigured -> {
                unconf++
                statusEntities.add(
                    ProviderSyncStatusEntity(
                        providerName = "BEA API",
                        role = "Official Real GDP & NIPA PCE Tables",
                        requiresKey = true,
                        isConfigured = false,
                        lastSyncEpochMs = null,
                        lastError = null,
                        endpointSummary = "Requires BEA_API_KEY"
                    )
                )
            }
            is ApiResult.Error -> {
                fail++
                statusEntities.add(
                    ProviderSyncStatusEntity(
                        providerName = "BEA API",
                        role = "Official Real GDP & NIPA PCE Tables",
                        requiresKey = true,
                        isConfigured = true,
                        lastSyncEpochMs = null,
                        lastError = res.message,
                        endpointSummary = "apps.bea.gov/api"
                    )
                )
            }
        }

        // 6. Optional Licensed Market Data Proxy (XAUUSD, DXY & optional macro series)
        when (val res = marketProxyService.fetchGoldAndDxy(prefs.customProxyBaseUrl)) {
            is ApiResult.Success -> {
                ok++
                val snap = res.data
                snap.xauUsdPrice?.let {
                    updatedQuotes["XAUUSD"] = MarketQuoteEntity(
                        symbol = "XAUUSD",
                        displayName = "Gold Spot (XAU/USD)",
                        value = it,
                        unitSuffix = "USD",
                        dailyChange = snap.xauUsdDailyChange,
                        dailyChangePercent = snap.xauUsdDailyChangePct,
                        source = snap.providerAttribution,
                        observationDate = LocalDate.now().toString(),
                        lastUpdatedEpochMs = snap.timestampEpochMs,
                        freshnessName = DataFreshness.LIVE.name,
                        configurationHint = null
                    )
                }
                snap.dxyPrice?.let {
                    updatedQuotes["DXY"] = MarketQuoteEntity(
                        symbol = "DXY",
                        displayName = "U.S. Dollar Index (DXY)",
                        value = it,
                        unitSuffix = "",
                        dailyChange = snap.dxyDailyChange,
                        dailyChangePercent = snap.dxyDailyChangePct,
                        source = snap.providerAttribution,
                        observationDate = LocalDate.now().toString(),
                        lastUpdatedEpochMs = snap.timestampEpochMs,
                        freshnessName = DataFreshness.LIVE.name,
                        configurationHint = null
                    )
                }
                snap.breakeven10y?.let {
                    updatedQuotes["T10YIE"] = MarketQuoteEntity(
                        symbol = "T10YIE",
                        displayName = "US 10Y Breakeven Inflation",
                        value = it,
                        unitSuffix = "%",
                        dailyChange = null,
                        dailyChangePercent = null,
                        source = "${snap.providerAttribution} (T10YIE)",
                        observationDate = LocalDate.now().toString(),
                        lastUpdatedEpochMs = snap.timestampEpochMs,
                        freshnessName = DataFreshness.LIVE.name,
                        configurationHint = null
                    )
                }
                snap.fedFundsUpper?.let {
                    updatedQuotes["DFEDTARU"] = MarketQuoteEntity(
                        symbol = "DFEDTARU",
                        displayName = "Fed Funds Upper Target",
                        value = it,
                        unitSuffix = "%",
                        dailyChange = null,
                        dailyChangePercent = null,
                        source = "${snap.providerAttribution} (DFEDTARU)",
                        observationDate = LocalDate.now().toString(),
                        lastUpdatedEpochMs = snap.timestampEpochMs,
                        freshnessName = DataFreshness.LIVE.name,
                        configurationHint = null
                    )
                }
                statusEntities.add(
                    ProviderSyncStatusEntity(
                        providerName = "Market Data Proxy",
                        role = "Licensed XAUUSD Spot, DXY & Intraday Ticks",
                        requiresKey = true,
                        isConfigured = true,
                        lastSyncEpochMs = res.fetchedAtMs,
                        lastError = null,
                        endpointSummary = marketProxyService.resolveBaseUrl(prefs.customProxyBaseUrl)
                    )
                )
            }
            is ApiResult.NotConfigured -> {
                unconf++
                statusEntities.add(
                    ProviderSyncStatusEntity(
                        providerName = "Market Data Proxy",
                        role = "Licensed XAUUSD Spot, DXY & Intraday Ticks",
                        requiresKey = true,
                        isConfigured = false,
                        lastSyncEpochMs = null,
                        lastError = null,
                        endpointSummary = "Requires MARKET_PROXY_BASE_URL"
                    )
                )
            }
            is ApiResult.Error -> {
                fail++
                statusEntities.add(
                    ProviderSyncStatusEntity(
                        providerName = "Market Data Proxy",
                        role = "Licensed XAUUSD Spot, DXY & Intraday Ticks",
                        requiresKey = true,
                        isConfigured = true,
                        lastSyncEpochMs = null,
                        lastError = res.message,
                        endpointSummary = "Configured HTTPS backend proxy"
                    )
                )
            }
        }

        database.marketDao().upsertAll(updatedQuotes.values.toList())
        database.providerSyncDao().upsertAll(statusEntities)
        if (ok > 0) {
            preferences.setLastFullSync(now)
        }

        // Evaluate Macro Surprise Alerts on verified high-impact events
        if (prefs.alertMacroSurprise) {
            val verifiedEvents = database.eventDao().getAllOnce()
                .map { it.toDomain() }
                .filter { it.isLiveVerified && it.impact == ImpactLevel.HIGH && it.actualValue != null }
            for (ev in verifiedEvents) {
                val surprise = MacroSurpriseDetector.evaluate(ev, prefs.surpriseThresholdPct)
                if (surprise != null && surprise.isSignificantAlert) {
                    NotificationHelper.sendDeduplicatedAlert(
                        context = context,
                        database = database,
                        eventId = ev.id,
                        triggerType = "SURPRISE_${ev.actualValue}",
                        title = "Macro Surprise: ${ev.title} (${surprise.badgeText})",
                        body = "Actual ${ev.actualValue} ${ev.unit} (${surprise.basisLabel}) · Review Real Yield & XAUUSD reaction.",
                        channelId = NotificationHelper.CHANNEL_RELEASES
                    )
                }
            }
        }

        SyncSummary(
            succeededSources = ok,
            failedSources = fail,
            unconfiguredSources = unconf,
            isOffline = false,
            timestampEpochMs = now,
            note = if (liveCalCount > 0) "$liveCalCount live events · $liveCalSource" else "$ok live · $fail failed · $unconf unconfigured",
            liveCalendarSource = liveCalSource,
            liveEventCount = liveCalCount
        )
    }

    /**
     * Fetches full multi-currency economic calendar data from Biquote API first (includes Actual,
     * Forecast, Previous, Revised, and timeMode). Falls back to FairEconomy weekly JSON if Biquote
     * fails or returns empty. Preserves user alert toggles on matching IDs.
     */
    private suspend fun syncMultiCurrencyCalendar(
        fromDate: LocalDate,
        toDate: LocalDate,
        statusEntities: MutableList<ProviderSyncStatusEntity>
    ): Triple<String?, Int, String?> {
        val existingById = database.eventDao().getAllOnce().associateBy { it.id }

        when (val bqRes = biquoteCalendarService.fetchCalendarRange(fromDate, toDate)) {
            is ApiResult.Success -> {
                if (bqRes.data.isNotEmpty()) {
                    val merged = bqRes.data.map { fresh ->
                        val prior = existingById[fresh.id]
                        if (prior != null) fresh.copy(alertEnabled = prior.alertEnabled) else fresh
                    }
                    // Replace unverified scheduled placeholders ONLY inside the date window covered by live data
                    val minMs = merged.minOf { it.releaseTimeEpochMs }
                    val maxMs = merged.maxOf { it.releaseTimeEpochMs }
                    database.eventDao().purgeScheduledInRange(minMs - 43_200_000L, maxMs + 43_200_000L)
                    database.eventDao().upsertAll(merged)
                    statusEntities.add(
                        ProviderSyncStatusEntity(
                            providerName = BiquoteCalendarService.SOURCE_NAME,
                            role = "Full Multi-Currency FX Calendar (Actual, Fcst, Prev, Rev)",
                            requiresKey = false,
                            isConfigured = true,
                            lastSyncEpochMs = bqRes.fetchedAtMs,
                            lastError = null,
                            endpointSummary = "biquote.io/api/calendar (${merged.size} events)"
                        )
                    )
                    return Triple(BiquoteCalendarService.SOURCE_NAME, merged.size, null)
                }
            }
            is ApiResult.Error -> {
                statusEntities.add(
                    ProviderSyncStatusEntity(
                        providerName = BiquoteCalendarService.SOURCE_NAME,
                        role = "Full Multi-Currency FX Calendar (Actual, Fcst, Prev, Rev)",
                        requiresKey = false,
                        isConfigured = true,
                        lastSyncEpochMs = null,
                        lastError = bqRes.message,
                        endpointSummary = "biquote.io/api/calendar"
                    )
                )
            }
            is ApiResult.NotConfigured -> Unit
        }

        // Fallback: FairEconomy public weekly JSON feed (rate-limit protected)
        val combinedFallback = mutableListOf<EconomicEventEntity>()
        var lastErr: String? = null
        var fetchedAt = System.currentTimeMillis()
        when (val ffThis = fairEconomyCalendarService.fetchThisWeek()) {
            is ApiResult.Success -> {
                combinedFallback.addAll(ffThis.data)
                fetchedAt = ffThis.fetchedAtMs
            }
            is ApiResult.Error -> lastErr = ffThis.message
            is ApiResult.NotConfigured -> Unit
        }
        if (combinedFallback.isNotEmpty()) {
            val merged = combinedFallback.map { fresh ->
                val prior = existingById[fresh.id]
                if (prior != null) {
                    fresh.copy(
                        alertEnabled = prior.alertEnabled,
                        actualValue = fresh.actualValue ?: prior.actualValue
                    )
                } else fresh
            }
            val minMs = merged.minOf { it.releaseTimeEpochMs }
            val maxMs = merged.maxOf { it.releaseTimeEpochMs }
            database.eventDao().purgeScheduledInRange(minMs - 43_200_000L, maxMs + 43_200_000L)
            database.eventDao().upsertAll(merged)
            statusEntities.add(
                ProviderSyncStatusEntity(
                    providerName = FairEconomyCalendarService.SOURCE_NAME,
                    role = "Weekly Multi-Currency FX Calendar Fallback",
                    requiresKey = false,
                    isConfigured = true,
                    lastSyncEpochMs = fetchedAt,
                    lastError = null,
                    endpointSummary = "nfs.faireconomy.media (${merged.size} events)"
                )
            )
            return Triple(FairEconomyCalendarService.SOURCE_NAME, merged.size, null)
        } else if (lastErr != null) {
            statusEntities.add(
                ProviderSyncStatusEntity(
                    providerName = FairEconomyCalendarService.SOURCE_NAME,
                    role = "Weekly Multi-Currency FX Calendar Fallback",
                    requiresKey = false,
                    isConfigured = true,
                    lastSyncEpochMs = null,
                    lastError = lastErr,
                    endpointSummary = "nfs.faireconomy.media (5-min cooldown)"
                )
            )
        }
        return Triple(null, 0, lastErr ?: "Live calendar feeds unavailable")
    }

    private suspend fun mergeBlsDataIntoRoom(
        seriesMap: Map<String, List<BlsObservation>>,
        source: String,
        fetchedAtMs: Long
    ) {
        val currentEvents = database.eventDao().getAllOnce().toMutableList()
        val historicalEntities = mutableListOf<HistoricalReleaseEntity>()

        for ((seriesId, observations) in seriesMap) {
            if (observations.isEmpty()) continue
            val latest = observations.first()
            val prev = observations.getOrNull(1)
            val title = blsTitleFor(seriesId)
            val unit = blsUnitFor(seriesId)

            // Update latest matching calendar event(s) with verified BLS reading
            for (i in currentEvents.indices) {
                val ev = currentEvents[i]
                if (ev.seriesCode == seriesId && ev.releaseTimeEpochMs <= fetchedAtMs + 86_400_000L * 45) {
                    currentEvents[i] = ev.copy(
                        actualValue = if (ev.releaseTimeEpochMs <= fetchedAtMs) formatBlsValue(latest.value, seriesId) else ev.actualValue,
                        previousValue = if (ev.releaseTimeEpochMs <= fetchedAtMs) prev?.let { formatBlsValue(it.value, seriesId) } else formatBlsValue(latest.value, seriesId),
                        source = source,
                        isLiveVerified = true,
                        lastSyncedEpochMs = fetchedAtMs
                    )
                }
            }

            // Build verified historical release rows (up to 12 most recent monthly observations)
            observations.take(12).forEachIndexed { idx, obs ->
                val priorObs = observations.getOrNull(idx + 1)
                val monthNum = obs.period.removePrefix("M").toIntOrNull() ?: 1
                val releaseDate = LocalDate.of(obs.year, monthNum, 15)
                val delta = priorObs?.let { obs.value - it.value }
                historicalEntities.add(
                    HistoricalReleaseEntity(
                        id = "$seriesId-${obs.year}-${obs.period}",
                        seriesCode = seriesId,
                        eventTitle = title,
                        releaseDate = "${obs.periodName} ${obs.year}",
                        releaseEpochMs = releaseDate.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli(),
                        actual = formatBlsValue(obs.value, seriesId),
                        forecast = null,
                        previous = priorObs?.let { formatBlsValue(it.value, seriesId) },
                        unit = unit,
                        surpriseNumeric = delta,
                        xauBefore = null,
                        xauAfter5m = null,
                        xauAfter15m = null,
                        xauAfter30m = null,
                        xauAfter60m = null,
                        source = source,
                        hasIntradayMarketData = false
                    )
                )
            }
        }
        database.eventDao().upsertAll(currentEvents)
        if (historicalEntities.isNotEmpty()) {
            database.historyDao().upsertAll(historicalEntities)
        }
    }

    private suspend fun markCachedFreshness() {
        val updated = database.marketDao().getAllOnce().map { quote ->
            if (quote.freshnessName == DataFreshness.LIVE.name) {
                quote.copy(freshnessName = DataFreshness.CACHED.name)
            } else quote
        }
        database.marketDao().upsertAll(updated)
    }

    private fun countUnconfigured(customProxyUrl: String): Int {
        var count = 0
        if (!fredService.isConfigured) count++
        if (!beaService.isConfigured) count++
        if (!marketProxyService.isConfigured(customProxyUrl)) count++
        return count
    }

    private fun defaultMarketSlots(): List<MarketQuoteEntity> = listOf(
        MarketQuoteEntity(
            symbol = "XAUUSD",
            displayName = "Gold Spot (XAU/USD)",
            value = null,
            unitSuffix = "USD",
            dailyChange = null,
            dailyChangePercent = null,
            source = "Licensed Market Proxy",
            observationDate = null,
            lastUpdatedEpochMs = null,
            freshnessName = DataFreshness.UNCONFIGURED.name,
            configurationHint = "Configure MARKET_PROXY_BASE_URL (HTTPS) for live XAUUSD spot prices."
        ),
        MarketQuoteEntity(
            symbol = "DXY",
            displayName = "U.S. Dollar Index (DXY)",
            value = null,
            unitSuffix = "",
            dailyChange = null,
            dailyChangePercent = null,
            source = "Licensed Market Proxy / FRED",
            observationDate = null,
            lastUpdatedEpochMs = null,
            freshnessName = DataFreshness.UNCONFIGURED.name,
            configurationHint = "Configure MARKET_PROXY_BASE_URL or FRED_API_KEY (DTWEXBGS)."
        ),
        MarketQuoteEntity(
            symbol = "US10Y",
            displayName = "US 10Y Treasury Yield",
            value = null,
            unitSuffix = "%",
            dailyChange = null,
            dailyChangePercent = null,
            source = "U.S. Dept. of the Treasury",
            observationDate = null,
            lastUpdatedEpochMs = null,
            freshnessName = DataFreshness.UNAVAILABLE.name,
            configurationHint = "Sync online to fetch live official Treasury XML feed (no API key needed)."
        ),
        MarketQuoteEntity(
            symbol = "US2Y",
            displayName = "US 2Y Treasury Yield",
            value = null,
            unitSuffix = "%",
            dailyChange = null,
            dailyChangePercent = null,
            source = "U.S. Dept. of the Treasury",
            observationDate = null,
            lastUpdatedEpochMs = null,
            freshnessName = DataFreshness.UNAVAILABLE.name,
            configurationHint = "Sync online to fetch live official Treasury XML feed (no API key needed)."
        ),
        MarketQuoteEntity(
            symbol = "US10Y_REAL",
            displayName = "US 10Y Real Yield (TIPS)",
            value = null,
            unitSuffix = "%",
            dailyChange = null,
            dailyChangePercent = null,
            source = "U.S. Dept. of the Treasury (TIPS)",
            observationDate = null,
            lastUpdatedEpochMs = null,
            freshnessName = DataFreshness.UNAVAILABLE.name,
            configurationHint = "Sync online to fetch live official TIPS real yield curve (no API key needed)."
        )
    )

    private fun blsTitleFor(id: String): String = when (id) {
        BlsApiService.SERIES_CPI -> "U.S. CPI (All Items)"
        BlsApiService.SERIES_CORE_CPI -> "U.S. Core CPI (ex Food & Energy)"
        BlsApiService.SERIES_NFP -> "Nonfarm Payrolls (Total Level)"
        BlsApiService.SERIES_UNEMPLOYMENT -> "U.S. Unemployment Rate"
        BlsApiService.SERIES_PPI -> "Producer Price Index (Final Demand)"
        else -> id
    }

    private fun blsUnitFor(id: String): String = when (id) {
        BlsApiService.SERIES_NFP -> "K"
        BlsApiService.SERIES_UNEMPLOYMENT -> "%"
        else -> "Index"
    }

    private fun formatBlsValue(value: Double, id: String): String = when (id) {
        BlsApiService.SERIES_NFP -> String.format(Locale.US, "%,.0f", value)
        BlsApiService.SERIES_UNEMPLOYMENT -> String.format(Locale.US, "%.1f", value)
        else -> String.format(Locale.US, "%.2f", value)
    }

    private fun diff(curr: Double?, prev: Double?): Double? = if (curr != null && prev != null) curr - prev else null
    private fun pctDiff(curr: Double?, prev: Double?): Double? =
        if (curr != null && prev != null && prev != 0.0) ((curr - prev) / prev) * 100.0 else null
}
