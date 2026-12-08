package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

const val SAVE_DATABASE_VERSION = 18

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
    version = SAVE_DATABASE_VERSION,
    exportSchema = true
)
@TypeConverters(AtributosConverter::class, Converters::class)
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
        fun buildDatabaseWithName(context: Context, name: String): AppDatabase {
            return Room.databaseBuilder(
                context.applicationContext,
                AppDatabase::class.java,
                name
            )
            .addMigrations(
                com.example.data.migrations.MIGRATION_14_15,
                com.example.data.migrations.MIGRATION_15_16,
                com.example.data.migrations.MIGRATION_16_17,
                com.example.data.migrations.MIGRATION_17_18
            )
            .build()
        }

        fun getDatabaseWithName(context: Context, name: String): AppDatabase {
            return buildDatabaseWithName(context, name)
        }

        fun getDatabase(context: Context): AppDatabase {
            return buildDatabaseWithName(context, "brasfut_retro_database")
        }
    }
}
