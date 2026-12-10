package com.example.ui.viewmodel

import android.content.Context
import android.util.Log
import com.example.data.local.SlotDatabaseFactory
import com.example.data.model.SaveSlotMetadata
import com.example.data.repository.GameSaveRepository
import kotlinx.coroutines.CancellationException

internal suspend fun listCareerSlots(
    context: Context,
    repositories: GameSaveRepository,
    metadata: List<SaveSlotMetadata>
): List<SaveSlot> = metadata.map { entry ->
    val cached = SaveSlot(
        entry.id, entry.exists, entry.coachName, entry.teamName, entry.season, entry.week, entry.balance
    )
    if (!context.getDatabasePath(SlotDatabaseFactory.databaseName(entry.id)).isFile) return@map cached

    try {
        val repository = repositories.getRepositoryForSlot(entry.id)
        repository.withTransaction {
            val save = repository.getGameSave()
            if (save == null) {
                cached.copy(exists = repository.containsCareerProgress())
            } else {
                SaveSlot(
                    entry.id, true, save.coachName, repository.getTeam(save.playerTeamId)?.name.orEmpty(),
                    save.currentSeason, save.currentWeek, save.bankBalance
                )
            }
        }
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (failure: Exception) {
        Log.e("SaveSlotListing", "Não foi possível consultar o slot ${entry.id}", failure)
        // Um arquivo antigo ou ilegível ainda deve aparecer como ocupado.
        cached.copy(exists = true)
    }
}
