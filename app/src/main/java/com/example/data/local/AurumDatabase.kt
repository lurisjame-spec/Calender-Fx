package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        EconomicEventEntity::class,
        MarketQuoteEntity::class,
        HistoricalReleaseEntity::class,
        FedAnnouncementEntity::class,
        ProviderSyncStatusEntity::class,
        NotificationLogEntity::class,
        EventJournalEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class AurumDatabase : RoomDatabase() {
    abstract fun eventDao(): EconomicEventDao
    abstract fun marketDao(): MarketQuoteDao
    abstract fun historyDao(): HistoricalReleaseDao
    abstract fun fedDao(): FedAnnouncementDao
    abstract fun providerSyncDao(): ProviderSyncDao
    abstract fun notificationLogDao(): NotificationLogDao
    abstract fun journalDao(): EventJournalDao

    companion object {
        @Volatile
        private var INSTANCE: AurumDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `event_journal` (
                        `eventId` TEXT NOT NULL,
                        `eventTitle` TEXT NOT NULL,
                        `seriesCode` TEXT NOT NULL,
                        `observedReactionTag` TEXT NOT NULL,
                        `spreadSlippageNote` TEXT NOT NULL,
                        `takeawayNote` TEXT NOT NULL,
                        `updatedAtEpochMs` INTEGER NOT NULL,
                        PRIMARY KEY(`eventId`)
                    )
                    """.trimIndent()
                )
            }
        }

        fun getInstance(context: Context): AurumDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AurumDatabase::class.java,
                    "aurum_intelligence.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
