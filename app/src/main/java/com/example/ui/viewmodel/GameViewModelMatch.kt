package com.example.ui.viewmodel

import androidx.lifecycle.viewModelScope
import com.example.data.*
import com.example.usecase.DatabaseIntegrityUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

fun GameViewModel.startLiveMatch(fixture: Fixture) {
    viewModelScope.launch(Dispatchers.IO) {
        // Start live match
    }
}

fun GameViewModel.pauseLiveMatch() {
    // Pause match
}

fun GameViewModel.resumeLiveMatch() {
    // Resume match
}

fun GameViewModel.skipLiveMatch(fixture: Fixture? = null) {
    viewModelScope.launch(Dispatchers.IO) {
        val save = repo.getGameSave() ?: return@launch
        if (fixture != null) {
            simulateSingleUserFixture(fixture, save)
        } else {
            val weekFixtures = repo.getFixturesForWeek(save.currentSeason, save.currentWeek)
            val uf = weekFixtures.find { !it.isPlayed && (it.homeTeamId == save.playerTeamId || it.awayTeamId == save.playerTeamId) }
            if (uf != null) {
                simulateSingleUserFixture(uf, save)
            }
        }
    }
}

fun GameViewModel.processMatchEventsAndStats(fixture: Fixture, events: List<Any>) {
    viewModelScope.launch(Dispatchers.IO) {
        // Process stats
    }
}

fun GameViewModel.simulateCpuMatchesForCurrentWeek() {
    viewModelScope.launch(Dispatchers.IO) {
        val save = repo.getGameSave() ?: return@launch
        simulateWeekUseCase.simulateCpuMatchesForWeek(save.currentSeason, save.currentWeek)
    }
}

fun GameViewModel.processWeekEndEconomicAndEvolution() {
    viewModelScope.launch(Dispatchers.IO) {
        val save = repo.getGameSave() ?: return@launch
        val updatedSave = financeUseCase.processWeeklyFinances(save, true)
        playerEvolutionUseCase.executeMonthlyEvolution(save, "S${save.currentSeason}_W${save.currentWeek}")

        // Progress Super Mundial de Clubes knockouts / champion recording
        SuperMundialSystem.processProgression(save.currentSeason, save.currentWeek, repo)

        if (updatedSave.currentWeek >= 40) {
            advanceToNextSeason(updatedSave)
        } else {
            val nextWeekSave = updatedSave.copy(currentWeek = updatedSave.currentWeek + 1)
            repo.saveGameSave(nextWeekSave)
        }
    }
}

suspend fun GameViewModel.advanceToNextSeason(save: GameSave) {
    val nextSeason = save.currentSeason + 1
    val allTeams = repo.getAllTeams()
    val allPlayers = repo.getAllPlayers()

    // 1. Increment player ages and reset seasonal match status
    val updatedPlayers = allPlayers.map { p ->
        p.copy(
            age = p.age + 1,
            energy = 100,
            moral = 80,
            injuryWeeksRemaining = 0,
            suspensionWeeksRemaining = 0,
            yellowCardsAccumulated = 0
        )
    }
    repo.updatePlayers(updatedPlayers)

    // 2. Validate roster size and repair depleted rosters
    val integrityUseCase = DatabaseIntegrityUseCase(repo)
    integrityUseCase.validateAndRepairDatabase()

    // 3. Generate fixtures for the new season
    repo.deleteFixtures()
    val newFixtures = generateFixturesForSeason(nextSeason, allTeams, save.playerTeamId)
    repo.saveFixtures(newFixtures)

    // 4. Save updated game save with reset week and incremented season
    val newSave = save.copy(
        currentSeason = nextSeason,
        currentWeek = 1
    )
    repo.saveGameSave(newSave)
}

fun GameViewModel.generateFixturesForSeason(season: Int, teams: List<Team>, userTeamId: Long): List<Fixture> {
    val allFixtures = mutableListOf<Fixture>()
    val groupedTeams = teams.groupBy { Pair(it.country, it.division) }
    for ((_, teamGroup) in groupedTeams) {
        if (teamGroup.size >= 2) {
            val groupFixtures = generateCalendarUseCase.generateRoundRobinFixtures(season, teamGroup, "NACIONAL", 1)
            allFixtures.addAll(groupFixtures)
        }
    }

    // Super Mundial de Clubes Group Stage
    val worldCupFixtures = SuperMundialSystem.generateGroupStageFixtures(season, teams, userTeamId)
    allFixtures.addAll(worldCupFixtures)

    return allFixtures
}
