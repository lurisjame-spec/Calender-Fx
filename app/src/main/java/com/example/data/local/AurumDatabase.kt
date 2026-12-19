package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        EconomicEventEntity::class,
        MarketQuoteEntity::class,
        HistoricalReleaseEntity::class,
        FedAnnouncementEntity::class,
        ProviderSyncStatusEntity::class,
        NotificationLogEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class AurumDatabase : RoomDatabase() {
    abstract fun eventDao(): EconomicEventDao
    abstract fun marketDao(): MarketQuoteDao
    abstract fun historyDao(): HistoricalReleaseDao
    abstract fun fedDao(): FedAnnouncementDao
    abstract fun providerSyncDao(): ProviderSyncDao
    abstract fun notificationLogDao(): NotificationLogDao

    companion object {
        @Volatile
        private var INSTANCE: AurumDatabase? = null

        fun getInstance(context: Context): AurumDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AurumDatabase::class.java,
                    "aurum_intelligence.db"
                ).fallbackToDestructiveMigration(dropAllTables = true).build().also { INSTANCE = it }
            }
        }
    }
}
