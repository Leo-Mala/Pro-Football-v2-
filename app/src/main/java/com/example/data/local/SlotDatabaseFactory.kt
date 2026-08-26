package com.example.data.local

import android.content.Context
import androidx.room.Room
import com.example.data.AppDatabase
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SlotDatabaseFactory @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val databaseCache = ConcurrentHashMap<String, AppDatabase>()

    @Synchronized
    fun getDatabaseForSlot(slotId: String): AppDatabase {
        val existing = databaseCache[slotId]
        if (existing != null && existing.isOpen) {
            return existing
        }

        val dbName = if (slotId == "1") "brasfut_retro_database" else "game_save_slot_$slotId.db"

        val db = Room.databaseBuilder(
            context.applicationContext,
            AppDatabase::class.java,
            dbName
        )
            .addMigrations(
                com.example.data.migrations.MIGRATION_14_15,
                com.example.data.migrations.MIGRATION_15_16,
                com.example.data.migrations.MIGRATION_16_17
            )
            .fallbackToDestructiveMigrationFrom(dropAllTables = true, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13)
            .fallbackToDestructiveMigrationOnDowngrade(dropAllTables = true)
            .build()

        databaseCache[slotId] = db
        return db
    }

    @Synchronized
    fun closeCurrentDatabase() {
        closeAll()
    }

    @Synchronized
    fun closeAndRemoveSlot(slotId: String) {
        databaseCache.remove(slotId)?.let { db ->
            if (db.isOpen) {
                db.close()
            }
        }
    }

    @Synchronized
    fun closeAll() {
        databaseCache.forEach { (_, db) ->
            if (db.isOpen) {
                db.close()
            }
        }
        databaseCache.clear()
    }
}
