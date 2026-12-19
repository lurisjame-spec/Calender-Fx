package com.example.data.repository

import com.example.data.local.DailyMarketBarEntity
import com.example.data.local.EconomicEventEntity
import com.example.data.local.EventJournalEntity
import com.example.data.local.FedAnnouncementEntity
import com.example.data.local.HistoricalReleaseEntity
import com.example.data.local.MarketQuoteEntity
import com.example.data.local.ProviderSyncStatusEntity
import com.example.domain.model.ApiProviderStatus
import com.example.domain.model.DailyMarketBar
import com.example.domain.model.DataFreshness
import com.example.domain.model.EconomicEvent
import com.example.domain.model.EventCategory
import com.example.domain.model.EventJournalEntry
import com.example.domain.model.FedAnnouncement
import com.example.domain.model.HistoricalRelease
import com.example.domain.model.ImpactLevel
import com.example.domain.model.MarketQuote

fun EconomicEventEntity.toDomain(): EconomicEvent = EconomicEvent(
    id = id,
    seriesCode = seriesCode,
    title = title,
    titleMy = titleMy,
    country = country,
    countryCode = countryCode,
    currency = currency,
    category = EventCategory.entries.find { it.name == categoryName } ?: EventCategory.ECONOMIC_GROWTH,
    impact = ImpactLevel.entries.find { it.name == impactName } ?: ImpactLevel.MEDIUM,
    releaseTimeEpochMs = releaseTimeEpochMs,
    actualValue = actualValue,
    forecastValue = forecastValue,
    previousValue = previousValue,
    previousRevisedValue = previousRevisedValue,
    unit = unit,
    descriptionEn = descriptionEn,
    descriptionMy = descriptionMy,
    source = source,
    isLiveVerified = isLiveVerified,
    observedXauReaction = observedXauReaction,
    observedDxyReaction = observedDxyReaction,
    observedUs10yReaction = observedUs10yReaction,
    observedRealYieldReaction = observedRealYieldReaction,
    lastSyncedEpochMs = lastSyncedEpochMs,
    alertEnabled = alertEnabled,
    timeMode = timeMode,
    eventType = eventType
)

fun MarketQuoteEntity.toDomain(): MarketQuote = MarketQuote(
    symbol = symbol,
    displayName = displayName,
    value = value,
    unitSuffix = unitSuffix,
    dailyChange = dailyChange,
    dailyChangePercent = dailyChangePercent,
    source = source,
    observationDate = observationDate,
    lastUpdatedEpochMs = lastUpdatedEpochMs,
    freshness = DataFreshness.entries.find { it.name == freshnessName } ?: DataFreshness.UNAVAILABLE,
    configurationHint = configurationHint
)

fun HistoricalReleaseEntity.toDomain(): HistoricalRelease = HistoricalRelease(
    id = id,
    seriesCode = seriesCode,
    eventTitle = eventTitle,
    releaseDate = releaseDate,
    releaseEpochMs = releaseEpochMs,
    actual = actual,
    forecast = forecast,
    previous = previous,
    unit = unit,
    surpriseNumeric = surpriseNumeric,
    xauBefore = xauBefore,
    xauAfter5m = xauAfter5m,
    xauAfter15m = xauAfter15m,
    xauAfter30m = xauAfter30m,
    xauAfter60m = xauAfter60m,
    source = source,
    hasIntradayMarketData = hasIntradayMarketData
)

fun FedAnnouncementEntity.toDomain(): FedAnnouncement = FedAnnouncement(
    id = id,
    title = title,
    summary = summary,
    publishedEpochMs = publishedEpochMs,
    feedType = feedType,
    url = url,
    source = source
)

fun ProviderSyncStatusEntity.toDomain(): ApiProviderStatus = ApiProviderStatus(
    name = providerName,
    role = role,
    requiresKey = requiresKey,
    isConfigured = isConfigured,
    lastSyncEpochMs = lastSyncEpochMs,
    lastError = lastError,
    endpointSummary = endpointSummary
)

fun EventJournalEntity.toDomain(): EventJournalEntry = EventJournalEntry(
    eventId = eventId,
    eventTitle = eventTitle,
    seriesCode = seriesCode,
    observedReactionTag = observedReactionTag,
    spreadSlippageNote = spreadSlippageNote,
    takeawayNote = takeawayNote,
    updatedAtEpochMs = updatedAtEpochMs
)

fun DailyMarketBarEntity.toDomain(): DailyMarketBar = DailyMarketBar(
    id = id,
    symbol = symbol,
    dateIso = dateIso,
    open = open,
    high = high,
    low = low,
    close = close,
    dailyChange = dailyChange,
    dailyChangePct = dailyChangePct,
    source = source,
    fetchedAtEpochMs = fetchedAtEpochMs
)

