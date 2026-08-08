package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

@Database(
    entities = [
        GameSave::class,
        Team::class,
        Player::class,
        Fixture::class,
        ClubLegend::class,
        HistoricalRecord::class,
        CoachOffer::class,
        TransactionRecord::class,
        TransferOrder::class,
        HistoricoEvolucao::class,
        TransferInstallment::class,
        PlayerLoan::class
    ],
    version = 17,
    exportSchema = false
)
@TypeConverters(AtributosConverter::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun gameSaveDao(): GameSaveDao
    abstract fun teamDao(): TeamDao
    abstract fun playerDao(): PlayerDao
    abstract fun fixtureDao(): FixtureDao
    abstract fun clubLegendDao(): ClubLegendDao
    abstract fun historicalRecordDao(): HistoricalRecordDao
    abstract fun coachOfferDao(): CoachOfferDao
    abstract fun transactionRecordDao(): TransactionRecordDao
    abstract fun transferOrderDao(): TransferOrderDao
    abstract fun historicoEvolucaoDao(): HistoricoEvolucaoDao
    abstract fun transferInstallmentDao(): TransferInstallmentDao
    abstract fun playerLoanDao(): PlayerLoanDao

    companion object {
        private val INSTANCES = java.util.concurrent.ConcurrentHashMap<String, AppDatabase>()
        private val lock = Any()

        fun fixCursorWindowSize() {
            try {
                val field = android.database.CursorWindow::class.java.getDeclaredField("sCursorWindowSize")
                field.isAccessible = true
                field.set(null, 100 * 1024 * 1024) // 100 MB
            } catch (_: Throwable) {
                // Ignore if field doesn't exist on specific Android version
            }
        }

        fun getDatabaseWithName(context: Context, name: String): AppDatabase {
            fixCursorWindowSize()
            val existing = INSTANCES[name]
            if (existing != null) return existing

            synchronized(lock) {
                val doubleCheck = INSTANCES[name]
                if (doubleCheck != null) return doubleCheck

                val newInstance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    name
                )
                .addMigrations(
                    com.example.data.migrations.MIGRATION_14_15,
                    com.example.data.migrations.MIGRATION_15_16,
                    com.example.data.migrations.MIGRATION_16_17
                )
                .fallbackToDestructiveMigrationOnDowngrade()
                .build()


                INSTANCES[name] = newInstance
                return newInstance
            }
        }

        fun getDatabase(context: Context): AppDatabase {
            return getDatabaseWithName(context, "brasfut_retro_database")
        }

        fun closeAndRemoveDatabase(name: String) {
            synchronized(lock) {
                val instance = INSTANCES.remove(name)
                if (instance != null && instance.isOpen) {
                    try {
                        instance.close()
                    } catch (_: Throwable) {
                        // Ignore close error if already closed
                    }
                }
            }
        }
    }
}
