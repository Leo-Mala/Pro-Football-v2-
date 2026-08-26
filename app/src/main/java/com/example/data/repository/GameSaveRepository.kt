package com.example.data.repository

import android.content.Context
import com.example.data.AppDatabase
import com.example.data.GameRepository
import com.example.data.local.SlotDatabaseFactory
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Repositório responsável pelo gerenciamento centralizado e thread-safe de instâncias
 * dinâmicas do AppDatabase e GameRepository por slot de salvamento.
 */
@Singleton
class GameSaveRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val databaseFactory: SlotDatabaseFactory
) {
    private val repositoryCache = ConcurrentHashMap<String, GameRepository>()

    fun getDatabaseForSlot(slotId: String): AppDatabase {
        return databaseFactory.getDatabaseForSlot(slotId)
    }

    fun getRepositoryForSlot(slotId: String): GameRepository {
        return repositoryCache.computeIfAbsent(slotId) { id ->
            val db = databaseFactory.getDatabaseForSlot(id)
            GameRepository(db)
        }
    }

    fun closeAndRemoveSlot(slotId: String) {
        repositoryCache.remove(slotId)
        databaseFactory.closeAndRemoveSlot(slotId)
    }

    fun closeAllDatabases() {
        repositoryCache.clear()
        databaseFactory.closeCurrentDatabase()
    }
}
