package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "economic_events")
data class EconomicEventEntity(
    @PrimaryKey val id: String,
    val seriesCode: String,
    val title: String,
    val titleMy: String,
    val country: String,
    val countryCode: String,
    val currency: String,
    val categoryName: String,
    val impactName: String,
    val releaseTimeEpochMs: Long,
    val actualValue: String?,
    val forecastValue: String?,
    val previousValue: String?,
    val previousRevisedValue: String?,
    val unit: String,
    val descriptionEn: String,
    val descriptionMy: String,
    val source: String,
    val isLiveVerified: Boolean,
    val observedXauReaction: String?,
    val observedDxyReaction: String?,
    val observedUs10yReaction: String?,
    val observedRealYieldReaction: String?,
    val lastSyncedEpochMs: Long,
    val alertEnabled: Boolean = false,
    val timeMode: String = "exact",
    val eventType: String = "indicator"
)

@Entity(tableName = "market_quotes")
data class MarketQuoteEntity(
    @PrimaryKey val symbol: String,
    val displayName: String,
    val value: Double?,
    val unitSuffix: String,
    val dailyChange: Double?,
    val dailyChangePercent: Double?,
    val source: String,
    val observationDate: String?,
    val lastUpdatedEpochMs: Long?,
    val freshnessName: String,
    val configurationHint: String?
)

@Entity(tableName = "historical_releases")
data class HistoricalReleaseEntity(
    @PrimaryKey val id: String,
    val seriesCode: String,
    val eventTitle: String,
    val releaseDate: String,
    val releaseEpochMs: Long,
    val actual: String?,
    val forecast: String?,
    val previous: String?,
    val unit: String,
    val surpriseNumeric: Double?,
    val xauBefore: Double?,
    val xauAfter5m: Double?,
    val xauAfter15m: Double?,
    val xauAfter30m: Double?,
    val xauAfter60m: Double?,
    val source: String,
    val hasIntradayMarketData: Boolean
)

@Entity(tableName = "fed_announcements")
data class FedAnnouncementEntity(
    @PrimaryKey val id: String,
    val title: String,
    val summary: String,
    val publishedEpochMs: Long,
    val feedType: String,
    val url: String,
    val source: String
)

@Entity(tableName = "provider_sync_status")
data class ProviderSyncStatusEntity(
    @PrimaryKey val providerName: String,
    val role: String,
    val requiresKey: Boolean,
    val isConfigured: Boolean,
    val lastSyncEpochMs: Long?,
    val lastError: String?,
    val endpointSummary: String
)

@Entity(tableName = "notification_logs")
data class NotificationLogEntity(
    @PrimaryKey val dedupeKey: String,
    val eventId: String,
    val triggerType: String,
    val sentAtEpochMs: Long
)

@Entity(tableName = "event_journal")
data class EventJournalEntity(
    @PrimaryKey val eventId: String,
    val eventTitle: String,
    val seriesCode: String,
    val observedReactionTag: String,
    val spreadSlippageNote: String,
    val takeawayNote: String,
    val updatedAtEpochMs: Long
)

@Entity(tableName = "daily_market_bars")
data class DailyMarketBarEntity(
    @PrimaryKey val id: String,
    val symbol: String,
    val dateIso: String,
    val open: Double,
    val high: Double,
    val low: Double,
    val close: Double,
    val dailyChange: Double?,
    val dailyChangePct: Double?,
    val source: String,
    val fetchedAtEpochMs: Long
)

