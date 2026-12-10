package com.example.ui.viewmodel

import androidx.lifecycle.viewModelScope
import com.example.data.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.update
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
        val fix = liveMatchFixture
        if (fix != null) {
            val repository = repo
            val updatedFixture = fix.copy(
                homeScore = _matchHomeScore.value,
                awayScore = _matchAwayScore.value,
                isPlayed = true
            )
            repository.withTransaction {
                repository.updateFixture(updatedFixture)
                processMatchEventsAndStats(updatedFixture, currentMatchEvents, repository)
            }
        }
        _matchState.value = GameViewModel.MatchState.FINISHED
    }
}

fun GameViewModel.substitutePlayer(playerOut: Player, playerIn: Player) {
    viewModelScope.launch(Dispatchers.IO) {
        val currentMinute = _matchMinute.value
        val isHome = liveMatchHomeTeam?.isPlayerControlled == true
        if (isHome) {
            val list = liveMatchHomePlayers.toMutableList()
            val idx = list.indexOfFirst { it.id == playerOut.id }
            if (idx != -1) {
                list[idx] = playerIn
                liveMatchHomePlayers = list
                val newEvent = GameEngine.MatchEventDetail(
                    minute = currentMinute,
                    type = "SUBSTITUTION",
                    teamId = liveMatchHomeTeam?.id ?: 0L,
                    description = "Substituição: Sai ${playerOut.name}, Entra ${playerIn.name}",
                    isHomeEvent = true,
                    playerId = playerIn.id
                )
                _matchEvents.value = _matchEvents.value + newEvent
                liveTacticalFeedback.value = "Substituição realizada: ${playerIn.name} em campo!"
            }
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

suspend fun GameViewModel.processMatchEventsAndStats(
    fixture: Fixture,
    events: List<Any>,
    repository: GameRepository = repo
) {
    @Suppress("UNCHECKED_CAST")
    val detailEvents = events as? List<GameEngine.MatchEventDetail> ?: emptyList()
    
    // Todos os jogadores titulares e participantes em campo recebem presença na partida
    val starterIds = (liveMatchHomePlayers.map { it.id } + liveMatchAwayPlayers.map { it.id })
    val eventPlayerIds = detailEvents.mapNotNull { it.playerId } + detailEvents.mapNotNull { it.scorerId }
    val allParticipatingIds = (starterIds + eventPlayerIds).distinct()
    if (allParticipatingIds.isEmpty()) return

    val playersToUpdate = mutableListOf<Player>()
    val playersById = repository.getPlayersByIds(allParticipatingIds).associateBy { it.id }
    for (pid in allParticipatingIds) {
        val p = playersById[pid] ?: continue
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
        repository.updatePlayers(playersToUpdate)
    }
}

suspend fun GameViewModel.simulateCpuMatchesForCurrentWeek() {
    val repository = repo
    val save = repository.getGameSave() ?: return
    com.example.usecase.SimulateWeekUseCase(repository).simulateCpuMatchesForWeek(save.currentSeason, save.currentWeek)
}

private suspend fun weeklyIncomingOffer(repository: GameRepository, save: GameSave): IncomingOffer? {
    val userPlayers = repository.getPlayersByTeam(save.playerTeamId)
    if (userPlayers.size <= 16) return null
    val seed = (save.currentSeason * 1000L + save.currentWeek * 10L + save.playerTeamId)
    val rand = kotlin.random.Random(seed)

    if (rand.nextDouble() < 0.4) {
        val otherTeams = repository.getAllTeams().filter { it.id != save.playerTeamId }
        val candidatePlayer = userPlayers.shuffled(rand).firstOrNull() ?: return null
        val buyerTeam = otherTeams.shuffled(rand).firstOrNull() ?: return null
        val baseVal = candidatePlayer.calculateMarketValue()
        val variation = 0.85 + (rand.nextDouble() * 0.3)
        val price = (baseVal * variation).toLong().coerceAtLeast(50_000L)
        val offerType = if (rand.nextDouble() < 0.25) "EMPRESTIMO" else "COMPRA"
        val loanWeeks = if (offerType == "EMPRESTIMO") 26 else 0

        return IncomingOffer(
            id = com.example.util.TransactionIdGenerator.generateUniqueId(),
            player = candidatePlayer,
            buyerTeamName = buyerTeam.name,
            buyerTeamId = buyerTeam.id,
            offerType = offerType,
            price = price,
            durationWeeks = loanWeeks
        )
    }
    return null
}

suspend fun GameViewModel.processWeekEndEconomicAndEvolution() {
    val repository = repo
    val save = repository.getGameSave() ?: return
    var offer: IncomingOffer? = null
    val closed = com.example.usecase.CloseWeekUseCase(repository).close(save) { closedWeek ->
        offer = weeklyIncomingOffer(repository, closedWeek)
    }
    val incoming = offer
    if (closed && incoming != null && repository === getActiveRepository()) {
        _incomingOffers.update { current ->
            (current.filterNot { it.player.id == incoming.player.id } + incoming).takeLast(5)
        }
    }
}

data class SeasonStandingRow(
    val teamName: String,
    var pts: Int = 0,
    var gp: Int = 0,
    var w: Int = 0,
    var d: Int = 0,
    var l: Int = 0,
    var gf: Int = 0,
    var ga: Int = 0
) {
    val gd: Int get() = gf - ga
}

private fun calculateSeasonStandings(teams: List<Team>, fixtures: List<Fixture>, compType: String): List<Pair<Team, SeasonStandingRow>> {
    val map = teams.associateWith { SeasonStandingRow(it.name) }.toMutableMap()
    val altCompType = when (compType) {
        "SERIE_A" -> "DIV_1"
        "SERIE_B" -> "DIV_2"
        "SERIE_C" -> "DIV_3"
        "SERIE_D" -> "DIV_4"
        "DIV_1" -> "SERIE_A"
        "DIV_2" -> "SERIE_B"
        "DIV_3" -> "SERIE_C"
        "DIV_4" -> "SERIE_D"
        else -> compType
    }
    val relevantFixtures = fixtures.filter { (it.competitionType == compType || it.competitionType == altCompType) && it.isPlayed }

    for (f in relevantFixtures) {
        val homeT = teams.find { it.id == f.homeTeamId }
        val awayT = teams.find { it.id == f.awayTeamId }
        val hG = f.homeScore ?: 0
        val aG = f.awayScore ?: 0

        if (homeT != null && awayT != null) {
            val hRow = map[homeT] ?: continue
            val aRow = map[awayT] ?: continue

            hRow.gf += hG
            hRow.ga += aG
            aRow.gf += aG
            aRow.ga += hG

            hRow.gp += 1
            aRow.gp += 1

            when {
                hG > aG -> {
                    hRow.pts += 3
                    hRow.w += 1
                    aRow.l += 1
                }
                aG > hG -> {
                    aRow.pts += 3
                    aRow.w += 1
                    hRow.l += 1
                }
                else -> {
                    hRow.pts += 1
                    aRow.pts += 1
                    hRow.d += 1
                    aRow.d += 1
                }
            }
        }
    }

    return map.entries.map { Pair(it.key, it.value) }.sortedWith(
        compareByDescending<Pair<Team, SeasonStandingRow>> { it.second.pts }
            .thenByDescending { it.second.w }
            .thenByDescending { it.second.gd }
            .thenByDescending { it.second.gf }
    )
}

fun GameViewModel.generateFixturesForSeason(season: Int, teams: List<Team>, userTeamId: Long): List<Fixture> {
    val userCountry = _selectedCountry.value ?: "BRASIL"
    return generateCalendarUseCase.generateSeasonFixtures(season, teams, userTeamId, userCountry)
}
