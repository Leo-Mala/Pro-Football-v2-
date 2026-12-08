package com.example.usecase

import com.example.data.GameRepository
import com.example.data.GameSave
import com.example.data.SuperMundialSystem

internal class CloseWeekUseCase(private val repository: GameRepository) {
    // The fixture results can already exist when this is retried. Cash, contracts,
    // competition progress and the date must commit together.
    suspend fun close(
        expected: GameSave,
        afterContracts: suspend (GameSave) -> Unit = {}
    ): Boolean = repository.withTransaction {
        val save = repository.getGameSave() ?: return@withTransaction false
        if (save.currentSeason != expected.currentSeason || save.currentWeek != expected.currentWeek ||
            save.playerTeamId != expected.playerTeamId
        ) {
            return@withTransaction false
        }

        val fixtures = repository.getFixturesForWeek(save.currentSeason, save.currentWeek)
        val userFixture = fixtures.firstOrNull {
            it.homeTeamId == save.playerTeamId || it.awayTeamId == save.playerTeamId
        }
        val roster = repository.getPlayersByTeam(save.playerTeamId)
        val updated = FinanceUseCase(repository).processWeeklyFinances(
            save, userFixture?.homeTeamId == save.playerTeamId, roster
        )
        ProcessTransfersUseCase(repository).processWeeklyContractsAndLoans()
        afterContracts(save)

        if (save.currentWeek % 4 == 0) {
            PlayerEvolutionUseCase(repository).executeMonthlyEvolution(save, "S${save.currentSeason}_W${save.currentWeek}")
        }
        SuperMundialSystem.processProgression(save.currentSeason, save.currentWeek, repository)

        if (updated.currentWeek >= FinanceUseCase.CANONICAL_SEASON_WEEKS) {
            SeasonTransitionUseCase(
                repository, GenerateCalendarUseCase(repository), DatabaseIntegrityUseCase(repository)
            ).advanceToNextSeason(updated)
        } else {
            repository.saveGameSave(updated.copy(currentWeek = updated.currentWeek + 1))
        }
        true
    }
}
