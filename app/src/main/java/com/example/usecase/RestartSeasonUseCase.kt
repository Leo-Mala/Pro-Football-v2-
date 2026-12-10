package com.example.usecase

import com.example.data.GameRepository
import com.example.data.GameSave

internal class RestartSeasonUseCase(private val repository: GameRepository) {
    suspend fun restart(expected: GameSave) = repository.withTransaction {
        val save = checkNotNull(repository.getGameSave()) { "Carreira indisponível." }
        check(save == expected) { "A carreira mudou. Abra novamente a confirmação." }
        checkCanRestart(save)
        val teams = repository.getAllTeams()
        check(teams.any { it.id == save.playerTeamId }) { "O clube da carreira não está disponível." }
        val fixtures = GenerateCalendarUseCase(repository)
            .generateSeasonFixtures(save.currentSeason, teams, save.playerTeamId)
        check(fixtures.isNotEmpty()) { "Não foi possível gerar o calendário da temporada." }

        repository.deleteFixturesForSeason(save.currentSeason)
        repository.saveFixtures(fixtures)
        repository.resetPlayersForSeasonStart()
        repository.saveGameSave(save.copy(isGameOver = false))
    }

    suspend fun checkCanRestart(save: GameSave) {
        check(save.currentWeek == 1 && !repository.hasPlayedFixturesForSeason(save.currentSeason) &&
            !repository.hasWeeklyFinanceEntries(save.currentSeason)
        ) {
            "Só é possível recomeçar antes da primeira partida ou do fechamento de uma semana."
        }
    }
}
