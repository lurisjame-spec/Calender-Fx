package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface EconomicEventDao {
    @Query("SELECT * FROM economic_events ORDER BY releaseTimeEpochMs ASC")
    fun observeAll(): Flow<List<EconomicEventEntity>>

    @Query("SELECT * FROM economic_events ORDER BY releaseTimeEpochMs ASC")
    suspend fun getAllOnce(): List<EconomicEventEntity>

    @Query("SELECT * FROM economic_events WHERE id = :id LIMIT 1")
    fun observeById(id: String): Flow<EconomicEventEntity?>

    @Query("SELECT * FROM economic_events WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): EconomicEventEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(events: List<EconomicEventEntity>)

    @Query("UPDATE economic_events SET alertEnabled = :enabled WHERE id = :eventId")
    suspend fun setAlertEnabled(eventId: String, enabled: Boolean)

    @Query("SELECT alertEnabled FROM economic_events WHERE id = :eventId LIMIT 1")
    suspend fun getAlertFlag(eventId: String): Boolean?

    @Query("DELETE FROM economic_events WHERE releaseTimeEpochMs < :olderThanMs AND isLiveVerified = 0")
    suspend fun purgeStaleScheduled(olderThanMs: Long)

    @Query("DELETE FROM economic_events WHERE releaseTimeEpochMs BETWEEN :fromMs AND :toMs AND isLiveVerified = 0")
    suspend fun purgeScheduledInRange(fromMs: Long, toMs: Long)
}

@Dao
interface MarketQuoteDao {
    @Query("SELECT * FROM market_quotes ORDER BY symbol ASC")
    fun observeAll(): Flow<List<MarketQuoteEntity>>

    @Query("SELECT * FROM market_quotes ORDER BY symbol ASC")
    suspend fun getAllOnce(): List<MarketQuoteEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(quotes: List<MarketQuoteEntity>)
}

@Dao
interface HistoricalReleaseDao {
    @Query("SELECT * FROM historical_releases ORDER BY releaseEpochMs DESC")
    fun observeAll(): Flow<List<HistoricalReleaseEntity>>

    @Query("SELECT * FROM historical_releases WHERE seriesCode = :seriesCode ORDER BY releaseEpochMs DESC")
    fun observeBySeries(seriesCode: String): Flow<List<HistoricalReleaseEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<HistoricalReleaseEntity>)
}

@Dao
interface FedAnnouncementDao {
    @Query("SELECT * FROM fed_announcements ORDER BY publishedEpochMs DESC LIMIT 30")
    fun observeLatest(): Flow<List<FedAnnouncementEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<FedAnnouncementEntity>)
}

@Dao
interface ProviderSyncDao {
    @Query("SELECT * FROM provider_sync_status ORDER BY requiresKey ASC, providerName ASC")
    fun observeAll(): Flow<List<ProviderSyncStatusEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<ProviderSyncStatusEntity>)
}

@Dao
interface NotificationLogDao {
    @Query("SELECT COUNT(*) FROM notification_logs WHERE dedupeKey = :key")
    suspend fun countByKey(key: String): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertLog(log: NotificationLogEntity): Long

    @Query("DELETE FROM notification_logs WHERE sentAtEpochMs < :cutoffMs")
    suspend fun pruneOld(cutoffMs: Long)
}

@Dao
interface EventJournalDao {
    @Query("SELECT * FROM event_journal ORDER BY updatedAtEpochMs DESC")
    fun observeAll(): Flow<List<EventJournalEntity>>

    @Query("SELECT * FROM event_journal WHERE eventId = :eventId LIMIT 1")
    fun observeByEventId(eventId: String): Flow<EventJournalEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: EventJournalEntity)

    @Query("DELETE FROM event_journal WHERE eventId = :eventId")
    suspend fun deleteByEventId(eventId: String)
}

@Dao
interface DailyMarketBarDao {
    @Query("SELECT * FROM daily_market_bars ORDER BY dateIso ASC")
    fun observeAll(): Flow<List<DailyMarketBarEntity>>

    @Query("SELECT * FROM daily_market_bars WHERE symbol = :symbol ORDER BY dateIso ASC")
    suspend fun getBySymbolOnce(symbol: String): List<DailyMarketBarEntity>

    @Query("SELECT COUNT(*) FROM daily_market_bars WHERE symbol = :symbol")
    suspend fun countBySymbol(symbol: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(bars: List<DailyMarketBarEntity>)
}

