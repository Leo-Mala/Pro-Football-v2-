package com.example.data.local

import android.content.Context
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

        val db = AppDatabase.buildDatabaseWithName(context, dbName)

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
