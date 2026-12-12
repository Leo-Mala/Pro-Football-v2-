package com.example.usecase

import com.example.data.Fixture
import com.example.data.GameRepository
import com.example.data.GameSave
import com.example.data.SuperMundialSystem

internal class CloseWeekUseCase(private val repository: GameRepository) {
    suspend fun advance(
        expected: GameSave,
        afterContracts: suspend (GameSave) -> Unit = {}
    ): Boolean = repository.withTransaction {
        val save = repository.getGameSave() ?: return@withTransaction false
        if (!save.isSameCareerWeek(expected)) return@withTransaction false
        val fixtures = repository.getFixturesForWeek(save.currentSeason, save.currentWeek)
        if (fixtures.any { !it.isPlayed && it.involves(save.playerTeamId) }) return@withTransaction false

        SimulateWeekUseCase(repository).simulateCpuMatchesForWeek(save.currentSeason, save.currentWeek)
        close(save, afterContracts)
    }

    // The fixture results can already exist when this is retried. Cash, contracts,
    // competition progress and the date must commit together.
    suspend fun close(
        expected: GameSave,
        afterContracts: suspend (GameSave) -> Unit = {}
    ): Boolean = repository.withTransaction {
        val save = repository.getGameSave() ?: return@withTransaction false
        if (!save.isSameCareerWeek(expected)) return@withTransaction false

        val fixtures = repository.getFixturesForWeek(save.currentSeason, save.currentWeek)
        val playedAtHome = fixtures.any { it.isPlayed && it.homeTeamId == save.playerTeamId }
        val roster = repository.getPlayersByTeam(save.playerTeamId)
        val updated = FinanceUseCase(repository).processWeeklyFinances(
            save, playedAtHome, roster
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


internal fun GameSave.isSameCareerWeek(other: GameSave): Boolean =
    currentSeason == other.currentSeason && currentWeek == other.currentWeek && playerTeamId == other.playerTeamId

internal fun Fixture.involves(teamId: Long): Boolean =
    homeTeamId == teamId || awayTeamId == teamId

internal fun Fixture.isPlayableIn(save: GameSave): Boolean =
    !isPlayed && season == save.currentSeason && week == save.currentWeek && involves(save.playerTeamId)
