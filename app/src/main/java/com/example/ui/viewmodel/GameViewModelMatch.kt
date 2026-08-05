package com.example.ui.viewmodel

import androidx.lifecycle.viewModelScope
import com.example.data.*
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
        val nextWeekSave = updatedSave.copy(currentWeek = updatedSave.currentWeek + 1)
        repo.saveGameSave(nextWeekSave)
    }
}

fun GameViewModel.generateFixturesForSeason(season: Int, teams: List<Team>, userTeamId: Long): List<Fixture> {
    return generateCalendarUseCase.generateRoundRobinFixtures(season, teams, "NACIONAL", 1)
}
