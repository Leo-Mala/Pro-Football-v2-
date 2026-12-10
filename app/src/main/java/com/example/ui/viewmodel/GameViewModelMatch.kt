package com.example.ui.viewmodel

import androidx.lifecycle.viewModelScope
import com.example.data.*
import com.example.usecase.CloseWeekUseCase
import com.example.usecase.isPlayableIn
import com.example.usecase.isSameCareerWeek
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

fun GameViewModel.startLiveMatch(fixture: Fixture) {
    if (_matchState.value != GameViewModel.MatchState.IDLE || liveMatchJob?.isActive == true) return
    val slotId = currentSaveId.value ?: return
    val session = getOrCreateSession(slotId)
    val repository = session.repository
    liveMatchJob = viewModelScope.launch(Dispatchers.IO) {
        val save = repository.getGameSave() ?: return@launch
        if (!isCurrentSession(session) || !fixture.isPlayableIn(save)) return@launch
        val liveFixture = repository.getFixturesForWeek(save.currentSeason, save.currentWeek)
            .firstOrNull { it.id == fixture.id && it.isPlayableIn(save) } ?: return@launch
        val home = repository.getTeam(liveFixture.homeTeamId) ?: GlobalFootballSystem.getVirtualTeam(liveFixture.homeTeamId)
        val away = repository.getTeam(liveFixture.awayTeamId) ?: GlobalFootballSystem.getVirtualTeam(liveFixture.awayTeamId)

        if (_autoLineupEnabled.value) {
            autoLineup(save.playerTeamId, repository = repository).join()
        } else {
            autoReplaceSuspendedAndInjuredPlayers(save.playerTeamId, repository).join()
        }

        val homePls = repository.getPlayersByTeam(home.id)
        val awayPls = repository.getPlayersByTeam(away.id)
        val homeStarters = getStartingXIForTeam(homePls, home.id, home.rating, home.name, home.country)
        val awayStarters = getStartingXIForTeam(awayPls, away.id, away.rating, away.name, away.country)
        val homeReserves = homePls.filter { it !in homeStarters && it.injuryWeeksRemaining == 0 && it.suspensionWeeksRemaining == 0 }
        val awayReserves = awayPls.filter { it !in awayStarters && it.injuryWeeksRemaining == 0 && it.suspensionWeeksRemaining == 0 }

        if (!isCurrentSession(session)) return@launch
        liveMatchSession = session
        liveMatchWeek = save
        liveMatchFixture = liveFixture
        liveMatchHomeTeam = home
        liveMatchAwayTeam = away
        liveMatchHomePlayers = homeStarters
        liveMatchAwayPlayers = awayStarters

        liveHomeFormation.value = if (home.id == save.playerTeamId) save.playerFormation else "4-4-2"
        liveHomeStyle.value = if (home.id == save.playerTeamId) save.playerStyle else "Equilibrado"
        liveAwayFormation.value = if (away.id == save.playerTeamId) save.playerFormation else "4-4-2"
        liveAwayStyle.value = if (away.id == save.playerTeamId) save.playerStyle else "Equilibrado"
        val isRivalry = (home.rivalTeamId == away.id || away.rivalTeamId == home.id || (home.state == away.state && home.city == away.city))

        val matchEventsList = GameEngine.simulateMatchDetailed(
            homeTeam = home,
            awayTeam = away,
            homePlayers = homeStarters,
            awayPlayers = awayStarters,
            homeTactics = liveHomeFormation.value,
            homeStyle = liveHomeStyle.value,
            awayTactics = liveAwayFormation.value,
            awayStyle = liveAwayStyle.value,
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
    val session = liveMatchSession ?: return
    val expected = liveMatchWeek ?: return
    var m = _matchMinute.value
    while (m < 90 && isCurrentSession(session) && _matchState.value == GameViewModel.MatchState.PLAYING) {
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

    if (m >= 90 && isCurrentSession(session) && _matchState.value == GameViewModel.MatchState.PLAYING) {
        val fixture = liveMatchFixture ?: return
        try {
            completeLiveMatch(session, expected, fixture)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            if (isCurrentSession(session)) {
                _matchState.value = GameViewModel.MatchState.PAUSED
                _toastMessage.emit("Não foi possível concluir a partida. Tente novamente.")
            }
        }
    }
}

private suspend fun GameViewModel.completeLiveMatch(session: SaveSession, expected: GameSave, fixture: Fixture) {
    val events = currentMatchEvents.filter { it.minute <= 90 }
    val participants = liveMatchHomePlayers + liveMatchAwayPlayers
    val repository = session.repository
    val result = repository.withTransaction {
        val save = repository.getGameSave() ?: return@withTransaction null
        if (!save.isSameCareerWeek(expected)) return@withTransaction null
        val fresh = repository.getFixturesForWeek(save.currentSeason, save.currentWeek)
            .firstOrNull { it.id == fixture.id } ?: return@withTransaction null
        if (fresh.isPlayed) return@withTransaction fresh
        val updated = fresh.copy(
            homeScore = events.count { it.type == "GOAL" && it.isHomeEvent },
            awayScore = events.count { it.type == "GOAL" && !it.isHomeEvent },
            isPlayed = true
        )
        repository.updateFixture(updated)
        processMatchEventsAndStats(events, repository, participants)
        updated
    }
    if (result != null && isCurrentSession(session)) {
        _matchEvents.value = events
        _matchHomeScore.value = result.homeScore ?: 0
        _matchAwayScore.value = result.awayScore ?: 0
        _matchMinute.value = 90
        _matchState.value = GameViewModel.MatchState.FINISHED
    }
}

fun GameViewModel.substitutePlayer(playerOut: Player, playerIn: Player) {
    val userTeamId = liveMatchWeek?.playerTeamId ?: return
    val isHome = liveMatchHomeTeam?.id == userTeamId
    if (playerOut.teamId != userTeamId || playerIn.teamId != userTeamId) return
    val players = if (isHome) liveMatchHomePlayers else liveMatchAwayPlayers
    if (playerIn in players || players.none { it.id == playerOut.id }) return
    val updated = players.map { if (it.id == playerOut.id) playerIn else it }
    if (isHome) liveMatchHomePlayers = updated else liveMatchAwayPlayers = updated
    val event = GameEngine.MatchEventDetail(
        minute = _matchMinute.value,
        type = "SUBSTITUTION",
        teamId = userTeamId,
        description = "Substituição: Sai ${playerOut.name}, Entra ${playerIn.name}",
        isHomeEvent = isHome,
        playerId = playerIn.id
    )
    currentMatchEvents = (currentMatchEvents + event).sortedBy { it.minute }
    _matchEvents.value = _matchEvents.value + event
    liveTacticalFeedback.value = "Substituição realizada: ${playerIn.name} em campo!"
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

fun GameViewModel.skipLiveMatch() {
    val session = liveMatchSession ?: return
    val expected = liveMatchWeek ?: return
    val target = liveMatchFixture ?: return
    if (_matchState.value == GameViewModel.MatchState.FINISHED) return
    val previousJob = liveMatchJob
    liveMatchJob = viewModelScope.launch(Dispatchers.IO) {
        try {
            previousJob?.cancelAndJoin()
            if (!isCurrentSession(session)) return@launch
            completeLiveMatch(session, expected, target)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            if (isCurrentSession(session)) {
                _matchState.value = GameViewModel.MatchState.PAUSED
                _toastMessage.emit("Não foi possível concluir a partida. Tente novamente.")
            }
        }
    }
}

internal suspend fun processMatchEventsAndStats(
    detailEvents: List<GameEngine.MatchEventDetail>,
    repository: GameRepository,
    participants: List<Player>
) {
    val starterIds = participants.map { it.id }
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

internal suspend fun GameViewModel.finishCalendarWeek(repository: GameRepository, save: GameSave): Boolean {
    var offer: IncomingOffer? = null
    val closed = CloseWeekUseCase(repository).advance(save) { closedWeek ->
        offer = weeklyIncomingOffer(repository, closedWeek)
    }
    val incoming = offer
    if (closed && incoming != null && repository === getActiveRepository()) {
        _incomingOffers.update { current ->
            (current.filterNot { it.player.id == incoming.player.id } + incoming).takeLast(5)
        }
    }
    return closed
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
