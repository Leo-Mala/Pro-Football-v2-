package com.example.ui.viewmodel

import androidx.lifecycle.viewModelScope
import com.example.data.*
import com.example.usecase.DatabaseIntegrityUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

fun GameViewModel.startLiveMatch(fixture: Fixture) {
    liveMatchJob?.cancel()
    liveMatchJob = viewModelScope.launch(Dispatchers.IO) {
        val save = repo.getGameSave() ?: return@launch
        val home = repo.getTeam(fixture.homeTeamId) ?: GlobalFootballSystem.getVirtualTeam(fixture.homeTeamId)
        val away = repo.getTeam(fixture.awayTeamId) ?: GlobalFootballSystem.getVirtualTeam(fixture.awayTeamId)

        if (_autoLineupEnabled.value) {
            autoLineup(save.playerTeamId).join()
        } else {
            autoReplaceSuspendedAndInjuredPlayers(save.playerTeamId).join()
        }

        val homePls = repo.getPlayersByTeam(home.id)
        val awayPls = repo.getPlayersByTeam(away.id)
        val homeStarters = getStartingXIForTeam(homePls, home.id, home.rating, home.name, home.country)
        val awayStarters = getStartingXIForTeam(awayPls, away.id, away.rating, away.name, away.country)
        val homeReserves = homePls.filter { it !in homeStarters && it.injuryWeeksRemaining == 0 && it.suspensionWeeksRemaining == 0 }
        val awayReserves = awayPls.filter { it !in awayStarters && it.injuryWeeksRemaining == 0 && it.suspensionWeeksRemaining == 0 }

        liveMatchFixture = fixture
        liveMatchHomeTeam = home
        liveMatchAwayTeam = away
        liveMatchHomePlayers = homeStarters
        liveMatchAwayPlayers = awayStarters

        val isRivalry = (home.rivalTeamId == away.id || away.rivalTeamId == home.id || (home.state == away.state && home.city == away.city))

        val matchEventsList = GameEngine.simulateMatchDetailed(
            homeTeam = home,
            awayTeam = away,
            homePlayers = homeStarters,
            awayPlayers = awayStarters,
            homeTactics = if (home.isPlayerControlled) playerFormation.value else "4-4-2",
            homeStyle = if (home.isPlayerControlled) playerStyle.value else "Equilibrado",
            awayTactics = if (away.isPlayerControlled) playerFormation.value else "4-4-2",
            awayStyle = if (away.isPlayerControlled) playerStyle.value else "Equilibrado",
            isRivalry = isRivalry,
            randomSeed = kotlin.random.Random.nextLong(),
            homeReserves = homeReserves,
            awayReserves = awayReserves
        )

        currentMatchEvents = matchEventsList

        _matchMinute.value = 0
        _matchHomeScore.value = 0
        _matchAwayScore.value = 0
        _matchEvents.value = emptyList()
        _matchState.value = GameViewModel.MatchState.PLAYING

        runMatchSimulationLoop()
    }
}

suspend fun GameViewModel.runMatchSimulationLoop() {
    var m = _matchMinute.value
    while (m < 90 && _matchState.value == GameViewModel.MatchState.PLAYING) {
        m++
        _matchMinute.value = m
        val eventsUpToM = currentMatchEvents.filter { it.minute <= m }
        _matchEvents.value = eventsUpToM
        _matchHomeScore.value = eventsUpToM.count { it.type == "GOAL" && it.isHomeEvent }
        _matchAwayScore.value = eventsUpToM.count { it.type == "GOAL" && !it.isHomeEvent }

        var remainingMs = getDelayForSpeed(liveMatchSpeed.value)
        while (remainingMs > 0 && _matchState.value == GameViewModel.MatchState.PLAYING) {
            val step = 50L.coerceAtMost(remainingMs)
            delay(step)
            val currentTargetDelay = getDelayForSpeed(liveMatchSpeed.value)
            if (currentTargetDelay < remainingMs) {
                remainingMs = currentTargetDelay
            } else {
                remainingMs -= step
            }
        }
    }

    if (m >= 90 && _matchState.value == GameViewModel.MatchState.PLAYING) {
        _matchState.value = GameViewModel.MatchState.FINISHED
        val fix = liveMatchFixture
        if (fix != null) {
            val updatedFixture = fix.copy(
                homeScore = _matchHomeScore.value,
                awayScore = _matchAwayScore.value,
                isPlayed = true
            )
            repo.updateFixture(updatedFixture)
            processMatchEventsAndStats(updatedFixture, currentMatchEvents)
        }
    }
}

fun GameViewModel.pauseLiveMatch() {
    _matchState.value = GameViewModel.MatchState.PAUSED
    liveMatchJob?.cancel()
}

fun GameViewModel.resumeLiveMatch() {
    if (_matchState.value == GameViewModel.MatchState.PAUSED) {
        _matchState.value = GameViewModel.MatchState.PLAYING
        liveMatchJob?.cancel()
        liveMatchJob = viewModelScope.launch(Dispatchers.IO) {
            runMatchSimulationLoop()
        }
    }
}

fun GameViewModel.skipLiveMatch(fixture: Fixture? = null) {
    liveMatchJob?.cancel()
    viewModelScope.launch(Dispatchers.IO) {
        val save = repo.getGameSave() ?: return@launch
        val targetFixture = fixture ?: liveMatchFixture ?: run {
            val weekFixtures = repo.getFixturesForWeek(save.currentSeason, save.currentWeek)
            weekFixtures.find { !it.isPlayed && (it.homeTeamId == save.playerTeamId || it.awayTeamId == save.playerTeamId) }
        }

        if (targetFixture != null && !targetFixture.isPlayed) {
            val updated = simulateSingleUserFixture(targetFixture, save)
            _matchHomeScore.value = updated.homeScore ?: 0
            _matchAwayScore.value = updated.awayScore ?: 0
            _matchMinute.value = 90
            _matchState.value = GameViewModel.MatchState.FINISHED
        } else {
            _matchState.value = GameViewModel.MatchState.FINISHED
        }

        simulateCpuMatchesForCurrentWeek()
        processWeekEndEconomicAndEvolution()
    }
}

fun GameViewModel.processMatchEventsAndStats(fixture: Fixture, events: List<Any>) {
    viewModelScope.launch(Dispatchers.IO) {
        @Suppress("UNCHECKED_CAST")
        val detailEvents = events as? List<GameEngine.MatchEventDetail> ?: return@launch
        val playerIds = detailEvents.mapNotNull { it.playerId }.distinct()
        if (playerIds.isEmpty()) return@launch

        val playersToUpdate = mutableListOf<Player>()
        for (pid in playerIds) {
            val p = repo.getPlayer(pid) ?: continue
            var goals = p.careerGoals
            var yellow = p.yellowCardsAccumulated
            var isSuspended = p.suspensionWeeksRemaining
            var injury = p.injuryWeeksRemaining

            val pEvents = detailEvents.filter { it.playerId == pid || it.scorerId == pid }
            for (ev in pEvents) {
                when (ev.type) {
                    "GOAL" -> if (ev.scorerId == pid) goals += 1
                    "CARD_YELLOW" -> {
                        yellow += 1
                        if (yellow >= 3) {
                            yellow = 0
                            isSuspended = 1
                        }
                    }
                    "CARD_RED" -> {
                        isSuspended = 1
                    }
                    "INJURY" -> {
                        injury = (1..4).random()
                    }
                }
            }
            playersToUpdate.add(
                p.copy(
                    careerGoals = goals,
                    careerApps = p.careerApps + 1,
                    yellowCardsAccumulated = yellow,
                    suspensionWeeksRemaining = isSuspended,
                    injuryWeeksRemaining = injury
                )
            )
        }
        if (playersToUpdate.isNotEmpty()) {
            repo.updatePlayers(playersToUpdate)
        }
    }
}

suspend fun GameViewModel.simulateCpuMatchesForCurrentWeek() {
    val save = repo.getGameSave() ?: return
    simulateWeekUseCase.simulateCpuMatchesForWeek(save.currentSeason, save.currentWeek)
}

suspend fun GameViewModel.processWeekEndEconomicAndEvolution() {
    val save = repo.getGameSave() ?: return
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

suspend fun GameViewModel.advanceToNextSeason(save: GameSave) {
    val nextSeason = save.currentSeason + 1
    repo.withTransaction {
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

        // 3. Purge obsolete fixture logs and transaction history from old seasons
        repo.purgeOldData(nextSeason)

        // 4. Generate fixtures for the new season
        repo.deleteFixtures()
        val newFixtures = generateFixturesForSeason(nextSeason, allTeams, save.playerTeamId)
        repo.saveFixtures(newFixtures)

        // 5. Save updated game save with reset week and incremented season
        val newSave = save.copy(
            currentSeason = nextSeason,
            currentWeek = 1
        )
        repo.saveGameSave(newSave)
    }
}

fun GameViewModel.generateFixturesForSeason(season: Int, teams: List<Team>, userTeamId: Long): List<Fixture> {
    val allFixtures = mutableListOf<Fixture>()
    val groupedTeams = teams.groupBy { Pair(it.country, it.division) }
    for ((_, teamGroup) in groupedTeams) {
        if (teamGroup.size >= 2) {
            val divCode = when (teamGroup.firstOrNull()?.division) {
                1 -> "SERIE_A"
                2 -> "SERIE_B"
                3 -> "SERIE_C"
                else -> "SERIE_D"
            }
            val groupFixtures = generateCalendarUseCase.generateRoundRobinFixtures(season, teamGroup, divCode, 1)
            allFixtures.addAll(groupFixtures)
        }
    }

    // Super Mundial de Clubes Group Stage
    val worldCupFixtures = SuperMundialSystem.generateGroupStageFixtures(season, teams, userTeamId)
    allFixtures.addAll(worldCupFixtures)

    return allFixtures
}
