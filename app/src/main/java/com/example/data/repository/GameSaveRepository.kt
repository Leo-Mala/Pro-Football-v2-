package com.example.data.repository

import android.content.Context
import android.util.Log
import com.example.data.AppDatabase
import com.example.data.GameRepository
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Repositório responsável pelo gerenciamento centralizado e thread-safe de instâncias
 * dinâmicas do AppDatabase e GameRepository por slot de salvamento.
 */
@Singleton
class GameSaveRepository @Inject constructor(
    private val context: Context
) {
    private val databaseInstances = ConcurrentHashMap<String, AppDatabase>()
    private val lock = Any()

    fun getDatabaseForName(dbName: String): AppDatabase {
        val existing = databaseInstances[dbName]
        if (existing != null && existing.isOpen) {
            return existing
        }

        return synchronized(lock) {
            val doubleCheck = databaseInstances[dbName]
            if (doubleCheck != null && doubleCheck.isOpen) {
                return doubleCheck
            }

            val dbInstance = AppDatabase.getDatabaseWithName(context, dbName)
            databaseInstances[dbName] = dbInstance
            dbInstance
        }
    }

    fun getDatabaseForSlot(slotId: String): AppDatabase {
        val dbName = if (slotId == "1") "brasfut_retro_database" else "brasfut_retro_database_$slotId"
        return getDatabaseForName(dbName)
    }

    fun getRepositoryForSlot(slotId: String): GameRepository {
        val db = getDatabaseForSlot(slotId)
        return GameRepository(db)
    }

    fun closeAndRemoveDatabase(dbName: String) {
        synchronized(lock) {
            val dbInstance = databaseInstances.remove(dbName)
            if (dbInstance != null && dbInstance.isOpen) {
                try {
                    dbInstance.close()
                } catch (e: Exception) {
                    Log.e("GameSaveRepository", "Erro ao fechar o banco de dados $dbName", e)
                }
            }
            AppDatabase.closeAndRemoveDatabase(dbName)
        }
    }

    fun closeAndRemoveSlot(slotId: String) {
        val dbName = if (slotId == "1") "brasfut_retro_database" else "brasfut_retro_database_$slotId"
        closeAndRemoveDatabase(dbName)
    }

    fun closeAllDatabases() {
        synchronized(lock) {
            val keys = databaseInstances.keys().toList()
            for (key in keys) {
                closeAndRemoveDatabase(key)
            }
        }
    }
}
