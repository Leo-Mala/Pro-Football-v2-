package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.*
import com.example.usecase.ProcessTransfersUseCase
import com.example.usecase.GenerateCalendarUseCase
import com.example.usecase.DatabaseIntegrityUseCase
import com.example.usecase.involves
import android.util.Log
import com.example.ui.state.DashboardUiState
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.yield
import org.json.JSONArray
import org.json.JSONObject
import kotlin.random.Random
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.State
import com.example.data.repository.GameSaveRepository
import com.example.util.DispatcherProvider

data class IncomingOffer(
    val id: Long,
    val player: Player,
    val buyerTeamName: String,
    val buyerTeamId: Long = 0L,
    val offerType: String, // "COMPRA" ou "EMPRESTIMO"
    val price: Long,
    val durationWeeks: Int = 0 // For loan, 0 for buy
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class GameViewModel @Inject constructor(
    application: Application,
    private val saveRepository: GameSaveRepository,
    internal val preferencesRepo: GamePreferencesRepository,
    internal val youthAcademyUseCase: com.example.usecase.YouthAcademyUseCase,
    internal val tacticsUseCase: com.example.usecase.TacticsUseCase,
    internal val dispatchers: DispatcherProvider
) : AndroidViewModel(application) {

    data class IAOfferResult(
        val status: String,
        val counterPrice: Long = 0L,
        val message: String
    )

    data class AcademyProspect(
        val name: String,
        val age: Int,
        val position: String,
        val force: Int,
        val potential: Int
    )
    private val saveCheckpointStore = SaveCheckpointStore.forApplication(application)

    // MULTI-SAVE & SESSION SUPPORT
    internal val _currentSaveId = MutableStateFlow<String?>(null)
    val currentSaveId = _currentSaveId.asStateFlow()

    private val sessionGeneration = java.util.concurrent.atomic.AtomicLong(0L)
    private val _activeSaveSession = MutableStateFlow<SaveSession?>(null)
    val activeSaveSession = _activeSaveSession.asStateFlow()

    @Synchronized
    fun getOrCreateSession(saveId: String): SaveSession {
        val current = _activeSaveSession.value
        if (current != null && current.slotId == saveId) {
            return current
        }
        val gen = sessionGeneration.incrementAndGet()
        val repository = saveRepository.getRepositoryForSlot(saveId)
        val session = SaveSession(saveId, repository, gen)
        _activeSaveSession.value = session
        return session
    }

    internal val _toastMessage = MutableSharedFlow<String>(
        extraBufferCapacity = 8,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )
    val toastMessage = _toastMessage.asSharedFlow()

    val saveSlots = MutableStateFlow<List<SaveSlot>>(emptyList())

    private val activeSessionFlow = _currentSaveId.map { saveId ->
        saveId?.let(::getOrCreateSession)
    }.shareIn(viewModelScope, SharingStarted.Eagerly, replay = 1)

    internal val activeRepositoryFlow: Flow<GameRepository?> = activeSessionFlow.map { it?.repository }

    fun getActiveRepository(): GameRepository? {
        val saveId = _currentSaveId.value ?: return null
        return getOrCreateSession(saveId).repository
    }

    internal val repo: GameRepository
        get() = getActiveRepository() ?: throw IllegalStateException("Nenhum save ativo selecionado.")

    // Flow states
    val gameSave: StateFlow<GameSave?> = activeRepositoryFlow.flatMapLatest { r ->
        r?.gameSaveFlow ?: flowOf(null)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val allTeams: StateFlow<List<Team>> = activeRepositoryFlow.flatMapLatest { r ->
        r?.allTeamsFlow ?: flowOf(emptyList())
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allPlayers: StateFlow<List<Player>> = activeRepositoryFlow.flatMapLatest { r ->
        r?.allPlayersFlow ?: flowOf(emptyList())
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allFixtures: StateFlow<List<Fixture>> = activeRepositoryFlow.flatMapLatest { r ->
        r?.allFixturesFlow ?: flowOf(emptyList())
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val historicalRecords: StateFlow<List<HistoricalRecord>> = activeRepositoryFlow.flatMapLatest { r ->
        r?.allRecordsFlow ?: flowOf(emptyList())
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val clubLegends: StateFlow<List<ClubLegend>> = activeRepositoryFlow.flatMapLatest { r ->
        if (r == null) {
            flowOf(emptyList())
        } else {
            r.gameSaveFlow.flatMapLatest { save ->
                val teamId = save?.playerTeamId ?: 0L
                r.getLegendsForTeamFlow(teamId)
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val coachOffers: StateFlow<List<CoachOffer>> = activeRepositoryFlow.flatMapLatest { r ->
        r?.coachOffersFlow ?: flowOf(emptyList())
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val transactionHistory: StateFlow<List<TransactionRecord>> = activeRepositoryFlow.flatMapLatest { r ->
        r?.allTransactionsFlow ?: flowOf(emptyList())
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val transferOrders: StateFlow<List<TransferOrder>> = activeRepositoryFlow.flatMapLatest { r ->
        r?.allOrdersFlow ?: flowOf(emptyList())
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun getStartingXIForTeam(
        players: List<Player>,
        teamId: Long = 0L,
        teamRating: Int = 70,
        teamName: String = "Time",
        country: String = "Brasil"
    ): List<Player> {
        val available = players.filter { it.injuryWeeksRemaining == 0 && it.suspensionWeeksRemaining == 0 }.toMutableList()
        if (available.isEmpty()) {
            val generated = DefaultData.generateRosterForTeam(teamId, teamRating, teamName, country)
            available.addAll(generated)
        }
        val chosenStarters = available.filter { it.isStarter }
        val startingXI = chosenStarters.take(11).toMutableList()
        if (startingXI.size < 11) {
            val remaining = available.filter { it !in startingXI }.sortedByDescending { it.force }.take(11 - startingXI.size)
            startingXI.addAll(remaining)
        }
        return startingXI
    }

    fun setPlayerStarter(playerId: Long, isStarter: Boolean) {
        viewModelScope.launch(dispatchers.io) {
            try {
                repo.withTransaction {
                    val player = repo.getPlayer(playerId) ?: return@withTransaction
                    val roster = repo.getPlayersByTeam(player.teamId)
                    
                    if (isStarter) {
                        val currentStarters = roster.filter { it.isStarter }
                        if (player.position == "GOL") {
                            val currentGK = currentStarters.find { it.position == "GOL" }
                            if (currentGK != null) {
                                repo.updatePlayer(currentGK.copy(isStarter = false))
                                _toastMessage.emit("Goleiro titular alterado!")
                            } else {
                                if (currentStarters.size >= 11) {
                                    val lowestField = currentStarters.filter { it.position != "GOL" }.minByOrNull { it.force }
                                    if (lowestField != null) {
                                        repo.updatePlayer(lowestField.copy(isStarter = false))
                                    }
                                }
                                _toastMessage.emit("${player.name} escalado como goleiro titular!")
                            }
                        } else {
                            val currentFieldStarters = currentStarters.filter { it.position != "GOL" }
                            if (currentFieldStarters.size >= 10) {
                                val lowestField = currentFieldStarters.minByOrNull { it.force }
                                if (lowestField != null) {
                                    repo.updatePlayer(lowestField.copy(isStarter = false))
                                    _toastMessage.emit("${player.name} escalado! ${lowestField.name} foi para o banco.")
                                }
                            } else if (currentStarters.size >= 11) {
                                val lowest = currentStarters.minByOrNull { it.force }
                                if (lowest != null) {
                                    repo.updatePlayer(lowest.copy(isStarter = false))
                                }
                                _toastMessage.emit("${player.name} escalado!")
                            } else {
                                _toastMessage.emit("${player.name} escalado!")
                            }
                        }
                    } else {
                        if (player.position == "GOL") {
                            val startingGKs = roster.count { it.isStarter && it.position == "GOL" }
                            if (startingGKs <= 1) {
                                _toastMessage.emit("O time deve jogar com exatamente 1 goleiro titular!")
                                return@withTransaction
                            }
                        }
                        _toastMessage.emit("${player.name} foi para o banco.")
                    }
                    repo.updatePlayer(player.copy(isStarter = isStarter))
                }
            } catch (e: Exception) {
                Log.e("GameViewModel", "Erro ao alterar titularidade de jogador", e)
            }
        }
    }

    fun swapPlayers(starterId: Long, benchId: Long) {
        viewModelScope.launch(dispatchers.io) {
            try {
                val repository = repo
                repository.withTransaction {
                    val starter = repository.getPlayer(starterId)
                    val bench = repository.getPlayer(benchId)
                    if (starter != null && bench != null) {
                        val playersToUpdate = mutableListOf<Player>()
                        if (bench.position == "GOL") {
                            val roster = repository.getPlayersByTeam(bench.teamId)
                            val otherGK = roster.find { it.isStarter && it.id != starter.id && it.position == "GOL" }
                            if (otherGK != null) {
                                playersToUpdate.add(otherGK.copy(isStarter = false))
                            }
                            _toastMessage.emit("Goleiro titular alterado!")
                        } else if (starter.position == "GOL" && bench.position != "GOL") {
                            val roster = repository.getPlayersByTeam(bench.teamId)
                            val otherGK = roster.find { it.isStarter && it.id != starter.id && it.position == "GOL" }
                            if (otherGK == null) {
                                _toastMessage.emit("Não é permitido jogar sem um goleiro titular!")
                                return@withTransaction
                            }
                            _toastMessage.emit("Substituição realizada!")
                        } else {
                            _toastMessage.emit("Substituição realizada!")
                        }

                        playersToUpdate.add(starter.copy(isStarter = false))
                        playersToUpdate.add(bench.copy(isStarter = true))
                        repository.updatePlayers(playersToUpdate)
                    }
                }
            } catch (e: Exception) {
                Log.e("GameViewModel", "Erro ao alternar jogadores na escalação", e)
            }
        }
    }

    fun autoReplaceSuspendedAndInjuredPlayers(teamId: Long, repository: GameRepository = repo): kotlinx.coroutines.Job {
        return viewModelScope.launch(dispatchers.io) {
            val players = repository.getPlayersByTeam(teamId)
            val starters = players.filter { it.isStarter }
            val reserves = players.filter { !it.isStarter }
            val updatedPlayers = mutableListOf<Player>()
            val takenReserves = mutableSetOf<Long>()

            for (starter in starters) {
                if (starter.suspensionWeeksRemaining > 0 || starter.injuryWeeksRemaining > 0) {
                    // Find a replacement from the reserves of the SAME position, who is not injured or suspended
                    val candidate = reserves
                        .filter { it.position == starter.position && it.injuryWeeksRemaining == 0 && it.suspensionWeeksRemaining == 0 && it.id !in takenReserves }
                        .maxByOrNull { it.force }
                    
                    if (candidate != null) {
                        updatedPlayers.add(starter.copy(isStarter = false))
                        updatedPlayers.add(candidate.copy(isStarter = true))
                        takenReserves.add(candidate.id)
                    } else {
                        // If no one of the exact same position is available, find ANY reserve who is available
                        val anyCandidate = reserves
                            .filter { it.injuryWeeksRemaining == 0 && it.suspensionWeeksRemaining == 0 && it.id !in takenReserves }
                            .maxByOrNull { it.force }
                        if (anyCandidate != null) {
                            updatedPlayers.add(starter.copy(isStarter = false))
                            updatedPlayers.add(anyCandidate.copy(isStarter = true))
                            takenReserves.add(anyCandidate.id)
                        }
                    }
                }
            }

            if (updatedPlayers.isNotEmpty()) {
                repository.updatePlayers(updatedPlayers)
            }
        }
    }

    // UI state derivations
    internal val _selectedTeamId = MutableStateFlow<Long?>(null)
    val selectedTeamId: StateFlow<Long?> = _selectedTeamId.asStateFlow()

    val playerTeam: StateFlow<Team?> = combine(gameSave, allTeams) { save, teams ->
        save?.let { s -> teams.find { it.id == s.playerTeamId } }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val playerRoster: StateFlow<List<Player>> = activeRepositoryFlow.flatMapLatest { r ->
        if (r == null) {
            flowOf(emptyList())
        } else {
            playerTeam.flatMapLatest { team ->
                if (team != null) {
                    r.getPlayersForTeamFlow(team.id)
                } else {
                    flowOf(emptyList())
                }
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val currentWeekFixtures: StateFlow<List<Fixture>> = activeRepositoryFlow.flatMapLatest { repository ->
        if (repository == null) flowOf(emptyList()) else repository.gameSaveFlow.flatMapLatest { save ->
            if (save == null) flowOf(emptyList())
            else repository.getFixturesForWeekFlow(save.currentSeason, save.currentWeek)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val currentSeasonFixtures: StateFlow<List<Fixture>> = activeRepositoryFlow.flatMapLatest { repository ->
        if (repository == null) flowOf(emptyList()) else repository.gameSaveFlow
            .map { it?.currentSeason }.distinctUntilChanged().flatMapLatest { season ->
                if (season == null) flowOf(emptyList()) else repository.getFixturesForSeasonFlow(season)
            }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val playerNextFixture: StateFlow<Fixture?> = activeRepositoryFlow.flatMapLatest { repository ->
        if (repository == null) flowOf(null) else repository.gameSaveFlow.flatMapLatest { save ->
            if (save == null) flowOf(null)
            else repository.getNextFixtureFlow(save.currentSeason, save.currentWeek, save.playerTeamId)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    // Domain UseCases Composition
    val processTransfersUseCase: ProcessTransfersUseCase get() = ProcessTransfersUseCase(repo)
    val generateCalendarUseCase: GenerateCalendarUseCase get() = GenerateCalendarUseCase(repo)
    val financeUseCase: com.example.usecase.FinanceUseCase get() = com.example.usecase.FinanceUseCase(repo)
    val scoutingUseCase: com.example.usecase.ScoutingUseCase get() = com.example.usecase.ScoutingUseCase(repo)
    val playerEvolutionUseCase: com.example.usecase.PlayerEvolutionUseCase get() = com.example.usecase.PlayerEvolutionUseCase(repo)

    // Match Engine UI states
    internal val _matchState = MutableStateFlow(MatchState.IDLE)
    val matchState: StateFlow<MatchState> = _matchState.asStateFlow()

    internal val _matchMinute = MutableStateFlow(0)
    val matchMinute: StateFlow<Int> = _matchMinute.asStateFlow()

    internal val _matchHomeScore = MutableStateFlow(0)
    val matchHomeScore: StateFlow<Int> = _matchHomeScore.asStateFlow()

    internal val _matchAwayScore = MutableStateFlow(0)
    val matchAwayScore: StateFlow<Int> = _matchAwayScore.asStateFlow()

    internal val _matchEvents = MutableStateFlow<List<GameEngine.MatchEventDetail>>(emptyList())
    val matchEvents: StateFlow<List<GameEngine.MatchEventDetail>> = _matchEvents.asStateFlow()

    // Temporary storage for live match details
    var liveMatchFixture: Fixture? = null
    var liveMatchHomeTeam: Team? = null
    var liveMatchAwayTeam: Team? = null
    var liveMatchHomePlayers: List<Player> = emptyList()
    var liveMatchAwayPlayers: List<Player> = emptyList()
    internal var currentMatchEvents: List<GameEngine.MatchEventDetail> = emptyList()
    internal var liveMatchSession: SaveSession? = null
    internal var liveMatchWeek: GameSave? = null
    internal var liveMatchJob: kotlinx.coroutines.Job? = null
    private val simulationMutex = Mutex()
    val isStartingNewGame = MutableStateFlow(false)
    val _isStartingNewGame = isStartingNewGame
    val isProcessingAction = MutableStateFlow(false)
    val isProcessingActionFlow: StateFlow<Boolean> = isProcessingAction.asStateFlow()

    val liveHomeFormation = MutableStateFlow("4-4-2")
    val liveHomeStyle = MutableStateFlow("Equilibrada")
    val liveAwayFormation = MutableStateFlow("4-4-2")
    val liveAwayStyle = MutableStateFlow("Equilibrada")
    val liveMatchSpeed = MutableStateFlow("Tempo Real")
    val liveTacticalFeedback = MutableStateFlow<String?>(null)

    internal fun isUserPlayingAtHome(): Boolean = liveMatchWeek?.playerTeamId == liveMatchHomeTeam?.id

    fun changeLiveHomeFormation(newFormation: String) {
        (if (isUserPlayingAtHome()) liveHomeFormation else liveAwayFormation).value = newFormation
        triggerTacticalFeedback("Formação alterada para $newFormation!")
        recalculateRemainingEvents()
    }

    fun changeLiveHomeStyle(newStyle: String) {
        (if (isUserPlayingAtHome()) liveHomeStyle else liveAwayStyle).value = newStyle
        triggerTacticalFeedback("Mentalidade alterada para $newStyle!")
        recalculateRemainingEvents()
    }

    fun changeLiveMatchSpeed(newSpeed: String) {
        liveMatchSpeed.value = newSpeed
    }

    // Monthly Evolution Summary State
    internal val _monthlyEvolutionSummary = MutableStateFlow<List<PlayerEvolutionResult>?>(null)
    val monthlyEvolutionSummary: StateFlow<List<PlayerEvolutionResult>?> = _monthlyEvolutionSummary.asStateFlow()

    fun updatePlayerTrainingFocus(player: Player, focus: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val updated = player.copy(focoTreino = focus)
            repo.updatePlayer(updated)
            _toastMessage.emit("Foco de treino de ${player.name} alterado para $focus!")
        }
    }

    fun upgradeTrainingCenter() {
        viewModelScope.launch(dispatchers.io) {
            val repository = repo
            val save = repository.getGameSave() ?: return@launch
            when (val result = com.example.usecase.FinanceUseCase(repository).upgradeTrainingCenter(save)) {
                is com.example.usecase.FinanceUseCase.FinanceResult.Success -> _toastMessage.emit(result.message)
                is com.example.usecase.FinanceUseCase.FinanceResult.Error -> _toastMessage.emit(result.reason)
            }
        }
    }

    fun advanceMonthAndRunEvolution() {
        viewModelScope.launch(Dispatchers.IO) {
            val allPlayers = repo.getAllPlayers()
            val allTeams = repo.getAllTeams().associateBy { it.id }
            val save = repo.getGameSave()
            val periodDate = "${save?.currentSeason ?: 2026}-${save?.currentWeek ?: 1}"

            val results = PlayerEvolutionSystem.processMonthlyEvolution(allPlayers, allTeams, periodDate)

            // Atualiza jogadores no banco de dados
            val updatedPlayers = results.map { it.player }
            repo.updatePlayers(updatedPlayers)

            // Salva histórico de evolução
            val allLogs = results.flatMap { it.historyLogs }
            if (allLogs.isNotEmpty()) {
                repo.saveHistoricoEvolucaoList(allLogs)
            }

            // Exibe modal de resumo do time do usuário
            _monthlyEvolutionSummary.value = results.filter { it.player.teamId == save?.playerTeamId }
            _toastMessage.emit("Evolução mensal processada para todo o elenco!")
        }
    }

    fun dismissMonthlyEvolutionSummary() {
        _monthlyEvolutionSummary.value = null
    }

    internal val _gameSpeed = mutableStateOf(1)
    val gameSpeed: State<Int> = _gameSpeed
    fun setGameSpeed(speed: Int) { _gameSpeed.value = speed.coerceIn(1, 3) }

    internal fun triggerTacticalFeedback(message: String) {
        liveTacticalFeedback.value = message
        viewModelScope.launch {
            delay(3000)
            if (liveTacticalFeedback.value == message) {
                liveTacticalFeedback.value = null
            }
        }
    }

    fun recalculateRemainingEvents() {
        val fixture = liveMatchFixture ?: return
        val home = liveMatchHomeTeam ?: return
        val away = liveMatchAwayTeam ?: return
        val homeStarters = liveMatchHomePlayers
        val awayStarters = liveMatchAwayPlayers
        
        val currentMin = _matchMinute.value
        
        // Filter played events
        val playedEvents = currentMatchEvents.filter { it.minute <= currentMin }
        
        viewModelScope.launch(Dispatchers.Default) {
            val isRivalry = (home.rivalTeamId == away.id || away.rivalTeamId == home.id || (home.state == away.state && home.city == away.city))
            val newAllEvents = GameEngine.simulateMatchDetailed(
                homeTeam = home,
                awayTeam = away,
                homePlayers = homeStarters,
                awayPlayers = awayStarters,
                homeTactics = liveHomeFormation.value,
                homeStyle = liveHomeStyle.value,
                awayTactics = liveAwayFormation.value,
                awayStyle = liveAwayStyle.value,
                isRivalry = isRivalry,
                randomSeed = Random.nextLong()
            )
            
            // Keep new events with minute > currentMin
            val remainingEvents = newAllEvents.filter { it.minute > currentMin }
            
            // Merge
            currentMatchEvents = playedEvents + remainingEvents
        }
    }

    fun getDelayForSpeed(speed: String): Long {
        return when (speed) {
            "Tempo Real", "1x", "TR" -> 1600L
            "1.5x" -> 1100L
            "2x" -> 800L
            "4x" -> 350L
            "8x" -> 150L
            "10x", "MAX" -> 50L
            else -> 1600L
        }
    }

    fun exitLiveMatch() {
        val session = liveMatchSession
        val week = liveMatchWeek
        liveMatchJob?.cancel()
        _matchState.value = MatchState.IDLE
        liveMatchFixture = null
        liveMatchHomeTeam = null
        liveMatchAwayTeam = null
        liveMatchHomePlayers = emptyList()
        liveMatchAwayPlayers = emptyList()
        liveMatchSession = null
        liveMatchWeek = null
        if (session != null && week != null) advanceCalendar(week, session)
    }

    fun advanceCalendar(expected: GameSave) {
        val slotId = _currentSaveId.value ?: return
        advanceCalendar(expected, getOrCreateSession(slotId))
    }

    private fun advanceCalendar(expected: GameSave, session: SaveSession) {
        viewModelScope.launch(dispatchers.io) {
            simulationMutex.withLock {
                if (!isCurrentSession(session)) return@withLock
                try {
                    finishCalendarWeek(session.repository, expected)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (failure: Exception) {
                    Log.e("GameViewModel", "Erro ao avançar o calendário", failure)
                    if (isCurrentSession(session)) {
                        _toastMessage.emit("Não foi possível avançar a semana. Tente novamente.")
                    }
                }
            }
        }
    }

    internal fun isCurrentSession(session: SaveSession): Boolean =
        _currentSaveId.value == session.slotId && _activeSaveSession.value === session

    // Watchlist StateFlow
    internal val _watchlist = MutableStateFlow<Set<Long>>(emptySet())
    val watchlist: StateFlow<Set<Long>> = _watchlist.asStateFlow()

    internal fun loadWatchlist() {
        viewModelScope.launch(Dispatchers.IO) {
            preferencesRepo.watchlistPlayers.collect { set ->
                _watchlist.value = set
            }
        }
    }

    fun toggleWatchlistPlayer(playerId: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            val updated = preferencesRepo.toggleWatchlistPlayer(playerId)
            _watchlist.value = updated
        }
    }

    // Tactical defaults inside the VM mapping directly from gameSave flow for database persistence
    val playerFormation: StateFlow<String> = gameSave.map { it?.playerFormation ?: "4-4-2" }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "4-4-2")

    val playerStyle: StateFlow<String> = gameSave.map { it?.playerStyle ?: "Equilibrado" }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "Equilibrado")

    // Transfer search query state
    internal val _transferSearchPos = MutableStateFlow("TODOS")
    val transferSearchPos: StateFlow<String> = _transferSearchPos.asStateFlow()

    internal val _transferSearchMinForce = MutableStateFlow(40)
    val transferSearchMinForce: StateFlow<Int> = _transferSearchMinForce.asStateFlow()

    internal val _transferSearchMaxAge = MutableStateFlow(40)
    val transferSearchMaxAge: StateFlow<Int> = _transferSearchMaxAge.asStateFlow()

    internal val _transferSearchMaxPrice = MutableStateFlow(500000000L)
    val transferSearchMaxPrice: StateFlow<Long> = _transferSearchMaxPrice.asStateFlow()

    internal val _transferSearchSortBy = MutableStateFlow("FORCA_DESC")
    val transferSearchSortBy: StateFlow<String> = _transferSearchSortBy.asStateFlow()

    // State for transfer offers received for the player's squad
    internal val _incomingOffers = MutableStateFlow<List<IncomingOffer>>(emptyList())
    val incomingOffers: StateFlow<List<IncomingOffer>> = _incomingOffers.asStateFlow()

    internal val _selectedCountry = MutableStateFlow("Brasil")
    val selectedCountry: StateFlow<String> = _selectedCountry.asStateFlow()

    // Autosave config State
    internal val _autoSaveEnabled = MutableStateFlow(true)
    val autoSaveEnabled: StateFlow<Boolean> = _autoSaveEnabled.asStateFlow()

    // Infinite stamina cheat/setting State
    internal val _infiniteStaminaEnabled = MutableStateFlow(false)
    val infiniteStaminaEnabled: StateFlow<Boolean> = _infiniteStaminaEnabled.asStateFlow()

    // Auto lineup setting State
    internal val _autoLineupEnabled = MutableStateFlow(false)
    val autoLineupEnabled: StateFlow<Boolean> = _autoLineupEnabled.asStateFlow()

    // Season simulation States
    internal val _isSimulatingSeason = MutableStateFlow(false)
    val isSimulatingSeason: StateFlow<Boolean> = _isSimulatingSeason.asStateFlow()

    internal val _simulationCurrentWeek = MutableStateFlow(0)
    val simulationCurrentWeek: StateFlow<Int> = _simulationCurrentWeek.asStateFlow()

    internal val _simulationCompetitionName = MutableStateFlow("")
    val simulationCompetitionName: StateFlow<String> = _simulationCompetitionName.asStateFlow()

    internal val _simulationMatchInfo = MutableStateFlow("")
    val simulationMatchInfo: StateFlow<String> = _simulationMatchInfo.asStateFlow()

    internal val _simulationLogs = MutableStateFlow<List<String>>(emptyList())
    val simulationLogs: StateFlow<List<String>> = _simulationLogs.asStateFlow()

    val dashboardUiState: StateFlow<DashboardUiState> = combine(
        gameSave,
        playerTeam,
        playerNextFixture,
        playerRoster,
        _isSimulatingSeason,
        _simulationCurrentWeek,
        _simulationCompetitionName,
        _simulationMatchInfo,
        isStartingNewGame
    ) { args ->
        val save = args[0] as? GameSave
        val team = args[1] as? Team
        val nextFix = args[2] as? Fixture
        @Suppress("UNCHECKED_CAST")
        val roster = (args[3] as? List<Player>) ?: emptyList()
        val isSim = (args[4] as? Boolean) ?: false
        val simWeek = (args[5] as? Int) ?: 1
        val simComp = (args[6] as? String) ?: ""
        val simMatch = (args[7] as? String) ?: ""
        val isStartingNew = (args[8] as? Boolean) ?: false

        DashboardUiState(
            save = save,
            playerTeam = team,
            nextFixture = nextFix,
            squadPlayers = roster,
            isSimulating = isSim,
            isLoading = isSim || isStartingNew,
            simulationWeek = simWeek,
            simulationCompName = simComp,
            simulationMatchInfo = simMatch
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DashboardUiState())

    // Save status discrete feedback message
    internal val _saveStatus = MutableStateFlow<String?>(null)
    val saveStatus: StateFlow<String?> = _saveStatus.asStateFlow()

    // Database validation state
    private val _validationResult = MutableStateFlow<DatabaseIntegrityUseCase.IntegrityCheckReport?>(null)
    val validationResult = _validationResult.asStateFlow()
    private val _savingAndExiting = MutableStateFlow(false)
    val savingAndExiting = _savingAndExiting.asStateFlow()

    // Tactical roles states mapping from gameSave flow
    val captainPlayerId: StateFlow<Long?> = gameSave.map { it?.captainPlayerId }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val penaltyPlayerId: StateFlow<Long?> = gameSave.map { it?.penaltyPlayerId }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val freekickPlayerId: StateFlow<Long?> = gameSave.map { it?.freekickPlayerId }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val cornerPlayerId: StateFlow<Long?> = gameSave.map { it?.cornerPlayerId }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    fun setTacticalRole(role: String, playerId: Long?) {
        viewModelScope.launch(Dispatchers.IO) {
            val save = repo.getGameSave() ?: return@launch
            val updatedSave = when (role) {
                "CAPTAIN" -> save.copy(captainPlayerId = playerId)
                "PENALTY" -> save.copy(penaltyPlayerId = playerId)
                "FREEKICK" -> save.copy(freekickPlayerId = playerId)
                "CORNER" -> save.copy(cornerPlayerId = playerId)
                else -> save
            }
            repo.saveGameSave(updatedSave)
        }
    }

    fun setAutoSaveEnabled(enabled: Boolean) {
        _autoSaveEnabled.value = enabled
        viewModelScope.launch(Dispatchers.IO) {
            preferencesRepo.setAutoSaveEnabled(enabled)
        }
    }

    fun setInfiniteStaminaEnabled(enabled: Boolean) {
        _infiniteStaminaEnabled.value = enabled
        viewModelScope.launch(Dispatchers.IO) {
            preferencesRepo.setInfiniteStaminaEnabled(enabled)
            if (enabled) {
                val save = repo.getGameSave()
                if (save != null) {
                    val allPls = repo.getAllPlayers()
                    val myPlayers = allPls.filter { it.teamId == save.playerTeamId }
                    if (myPlayers.isNotEmpty()) {
                        val fullyRestored = myPlayers.map { it.copy(energy = 100) }
                        repo.updatePlayers(fullyRestored)
                    }
                }
            }
        }
    }

    fun setAutoLineupEnabled(enabled: Boolean) {
        _autoLineupEnabled.value = enabled
        viewModelScope.launch(Dispatchers.IO) {
            preferencesRepo.setAutoLineupEnabled(enabled)
        }
    }

    internal fun getFormationRoles(formation: String): List<String> {
        return tacticsUseCase.getFormationRoles(formation)
    }

    fun autoLineup(teamId: Long, showToast: Boolean = false, repository: GameRepository = repo): kotlinx.coroutines.Job {
        return viewModelScope.launch(Dispatchers.IO) {
            val save = repository.getGameSave() ?: return@launch
            val formation = save.playerFormation
            val roster = repository.getPlayersByTeam(teamId)
            
            // Filter uninjured and unsuspended players
            val available = roster.filter { it.injuryWeeksRemaining == 0 && it.suspensionWeeksRemaining == 0 }
            if (available.size < 11) {
                if (showToast) {
                    _toastMessage.emit("Aviso: Elenco muito reduzido para fazer a escalação automática!")
                }
                return@launch
            }
            
            val selectedStarters = mutableSetOf<Player>()
            
            // 1. Select Goalkeeper (GOL) - best by force * (energy / 100)
            val bestGk = available.filter { it.position == "GOL" }
                .maxByOrNull { it.force.toDouble() * (it.energy.toDouble() / 100.0) }
            if (bestGk != null) {
                selectedStarters.add(bestGk)
            }
            
            // 2. Select field players according to formation roles
            val roles = getFormationRoles(formation)
            for (role in roles) {
                val candidate = available.filter { it !in selectedStarters && it.position == role }
                    .maxByOrNull { it.force.toDouble() * (it.energy.toDouble() / 100.0) }
                if (candidate != null) {
                    selectedStarters.add(candidate)
                }
            }
            
            // 3. Fallback: if we still don't have 11 players, fill with remaining field players
            if (selectedStarters.size < 11) {
                val remainingField = available.filter { it !in selectedStarters && it.position != "GOL" }
                    .sortedByDescending { it.force.toDouble() * (it.energy.toDouble() / 100.0) }
                for (player in remainingField) {
                    if (selectedStarters.size >= 11) break
                    selectedStarters.add(player)
                }
            }
            
            // 4. Fallback 2: if still < 11, fill with any remaining goalkeeper
            if (selectedStarters.size < 11) {
                val remainingAll = available.filter { it !in selectedStarters }
                    .sortedByDescending { it.force.toDouble() * (it.energy.toDouble() / 100.0) }
                for (player in remainingAll) {
                    if (selectedStarters.size >= 11) break
                    selectedStarters.add(player)
                }
            }
            
            // 5. Update database: all unselected players in roster are bench (isStarter = false), selected are starters
            val updatedPlayers = mutableListOf<Player>()
            for (player in roster) {
                val shouldBeStarter = player in selectedStarters
                if (player.isStarter != shouldBeStarter) {
                    updatedPlayers.add(player.copy(isStarter = shouldBeStarter))
                }
            }
            
            if (updatedPlayers.isNotEmpty()) {
                repository.updatePlayers(updatedPlayers)
            }
            if (showToast) {
                _toastMessage.emit("Escalação automática concluída com base na tática $formation!")
            }
        }
    }

    internal suspend fun simulateSingleUserFixture(
        userFixture: Fixture,
        save: GameSave,
        repository: GameRepository = repo
    ): Fixture {
        val home = repository.getTeam(userFixture.homeTeamId) ?: GlobalFootballSystem.getVirtualTeam(userFixture.homeTeamId)
        val away = repository.getTeam(userFixture.awayTeamId) ?: GlobalFootballSystem.getVirtualTeam(userFixture.awayTeamId)
        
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
        
        val isRivalry = (home.rivalTeamId == away.id || away.rivalTeamId == home.id || (home.state == away.state && home.city == away.city))
        
        val matchEvents = GameEngine.simulateMatchDetailed(
            homeTeam = home,
            awayTeam = away,
            homePlayers = homeStarters,
            awayPlayers = awayStarters,
            homeTactics = if (home.id == save.playerTeamId) save.playerFormation else "4-4-2",
            homeStyle = if (home.id == save.playerTeamId) save.playerStyle else "Equilibrado",
            awayTactics = if (away.id == save.playerTeamId) save.playerFormation else "4-4-2",
            awayStyle = if (away.id == save.playerTeamId) save.playerStyle else "Equilibrado",
            isRivalry = isRivalry,
            randomSeed = Random.nextLong(),
            homeReserves = homeReserves,
            awayReserves = awayReserves
        )
        
        val hGoals = matchEvents.count { it.type == "GOAL" && it.isHomeEvent }
        val aGoals = matchEvents.count { it.type == "GOAL" && !it.isHomeEvent }
        
        val updatedFixture = userFixture.copy(homeScore = hGoals, awayScore = aGoals, isPlayed = true)
        return repository.withTransaction {
            val fresh = repository.getFixturesForWeek(save.currentSeason, save.currentWeek)
                .firstOrNull { it.id == userFixture.id } ?: error("Partida indisponível.")
            if (fresh.isPlayed) return@withTransaction fresh
            repository.updateFixture(updatedFixture)
            processMatchEventsAndStats(matchEvents, repository, homeStarters + awayStarters)
            updatedFixture
        }
    }

    private suspend fun GameRepository.cleanupDuplicateUnplayedFixtures(season: Int) = withTransaction {
        val seen = mutableSetOf<Fixture>()
        val duplicates = getFixturesForSeason(season).filter { !it.isPlayed }
            .filterNot { seen.add(it.copy(id = 0L)) }
        if (duplicates.isNotEmpty()) {
            duplicates.map { it.id }.chunked(500).forEach { deleteFixturesByIds(it) }
        }
    }

    suspend fun simulateOneWeek() {
        val slotId = _currentSaveId.value ?: return
        val session = getOrCreateSession(slotId)
        simulationMutex.withLock {
            if (!isCurrentSession(session)) return@withLock
            val repository = session.repository
            val save = repository.getGameSave() ?: return@withLock
            repository.cleanupDuplicateUnplayedFixtures(save.currentSeason)
            val userFixtures = repository.getFixturesForWeek(save.currentSeason, save.currentWeek)
                .filter { !it.isPlayed && it.involves(save.playerTeamId) }
            for (fixture in userFixtures) {
                if (!isCurrentSession(session)) return@withLock
                simulateSingleUserFixture(fixture, save, repository)
            }
            if (isCurrentSession(session)) finishCalendarWeek(repository, save)
        }
    }

    fun startSeasonSimulation() {
        if (_isSimulatingSeason.value) return
        val slotId = _currentSaveId.value ?: return
        val session = getOrCreateSession(slotId)
        val repository = session.repository
        _isSimulatingSeason.value = true
        _simulationLogs.value = emptyList()
        _simulationCompetitionName.value = "Iniciando simulação..."
        _simulationMatchInfo.value = "Processando rodada..."
        gameSave.value?.let { _simulationCurrentWeek.value = it.currentWeek }
        
        viewModelScope.launch(Dispatchers.IO) {
            try {
                simulationMutex.withLock {
                    try {
                        val initialSave = repository.getGameSave()
                        if (initialSave != null) {
                            repository.cleanupDuplicateUnplayedFixtures(initialSave.currentSeason)
                        }
                        while (_isSimulatingSeason.value && isCurrentSession(session)) {
                            val save = repository.getGameSave()
                            if (save == null) {
                                _isSimulatingSeason.value = false
                                break
                            }
                            
                            // Auto-generate season fixtures if missing
                            if (!repository.hasFixturesForSeason(save.currentSeason)) {
                                val allTeams = repository.getAllTeams()
                                if (allTeams.isNotEmpty()) {
                                    val newFixtures = generateFixturesForSeason(save.currentSeason, allTeams, save.playerTeamId)
                                    repository.saveFixtures(newFixtures)
                                }
                            }
                            
                            val currentWeekNum = save.currentWeek
                            _simulationCurrentWeek.value = currentWeekNum
                            
                            val weekFixtures = repository.getFixturesForWeek(save.currentSeason, currentWeekNum)
                            val userUnplayedFixtures = weekFixtures.filter { !it.isPlayed && (it.homeTeamId == save.playerTeamId || it.awayTeamId == save.playerTeamId) }
                            
                            if (userUnplayedFixtures.isNotEmpty()) {
                                for (uf in userUnplayedFixtures) {
                                    if (!_isSimulatingSeason.value || !isCurrentSession(session)) break
                                    
                                    val compName = DefaultData.getCompetitionName(uf.competitionType, _selectedCountry.value)
                                    _simulationCompetitionName.value = compName
                                    
                                    val updatedFixture = simulateSingleUserFixture(uf, save, repository)
                                    
                                    val homeTeam = repository.getTeam(updatedFixture.homeTeamId) ?: GlobalFootballSystem.getVirtualTeam(updatedFixture.homeTeamId)
                                    val awayTeam = repository.getTeam(updatedFixture.awayTeamId) ?: GlobalFootballSystem.getVirtualTeam(updatedFixture.awayTeamId)
                                    val resText = "${homeTeam.name} ${updatedFixture.homeScore} - ${updatedFixture.awayScore} ${awayTeam.name}"
                                    
                                    _simulationMatchInfo.value = resText
                                    val logItem = "Temp. ${save.currentSeason} | Sem. $currentWeekNum | $compName: $resText"
                                    _simulationLogs.value = (listOf(logItem) + _simulationLogs.value).take(25)
                                    
                                    yield()
                                }
                            } else {
                                _simulationCompetitionName.value = "Sem Jogo / Descanso"
                                _simulationMatchInfo.value = "Seu clube esteve de folga."
                                val logItem = "Temp. ${save.currentSeason} | Sem. $currentWeekNum | Descanso"
                                _simulationLogs.value = (listOf(logItem) + _simulationLogs.value).take(25)
                                yield()
                            }
                            
                            if (!_isSimulatingSeason.value || !isCurrentSession(session)) break
                            
                            if (!finishCalendarWeek(repository, save)) break
                            
                            val updatedSave = repository.getGameSave() ?: break
                            if (updatedSave.currentWeek == 1 && currentWeekNum >= 38) {
                                val nextLog = "🏆 Temporada ${save.currentSeason} finalizada com sucesso! Iniciando Temporada ${updatedSave.currentSeason}..."
                                _simulationLogs.value = (listOf(nextLog) + _simulationLogs.value).take(25)
                                yield()
                            }
                        }
                    } catch (e: Exception) {
                        if (com.example.BuildConfig.DEBUG) {
                            android.util.Log.e("GameViewModel", "Erro durante a simulação de temporada", e)
                        }
                        _simulationLogs.value = listOf("Erro na simulação: ${e.localizedMessage ?: "Erro desconhecido"}") + _simulationLogs.value
                    } finally {
                        _isSimulatingSeason.value = false
                        if (_autoSaveEnabled.value) {
                            performSaveGameInternal(slotId, manual = false)
                        }
                    }
                }
            } finally {
                _isSimulatingSeason.value = false
            }
        }
    }

    fun stopSeasonSimulation() {
        _isSimulatingSeason.value = false
    }

    fun triggerAutoSave(eventType: String) {
        if (_isSimulatingSeason.value) return
        if (eventType != "fim_temporada") return
        if (_autoSaveEnabled.value) {
            saveGame(manual = false)
        }
    }

    private suspend fun performSaveGameInternal(
        slotId: String?,
        manual: Boolean,
        onComplete: (() -> Unit)? = null
    ) {
        try {
            val saveId = checkNotNull(slotId) { "Nenhum save ativo selecionado." }
            val slotRepository = saveRepository.getRepositoryForSlot(saveId)
            val checkpoint = try {
                saveCheckpointStore.capture(saveId, slotRepository)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                Log.e("GameViewModel", "Erro ao criar a cópia local do slot $saveId", error)
                null
            }

            if (onComplete != null && checkpoint?.save == null) {
                _toastMessage.emit("A cópia de segurança falhou. A carreira continua aberta.")
                return
            }
            val save = checkpoint?.save ?: slotRepository.getGameSave()
            if (save != null) {
                val team = checkpoint?.teams?.firstOrNull { it.id == save.playerTeamId }
                    ?: slotRepository.getTeam(save.playerTeamId)
                updateSlotMetadata(
                    saveId = saveId,
                    coachName = save.coachName,
                    teamName = team?.name ?: "Sem Clube",
                    season = save.currentSeason,
                    week = save.currentWeek,
                    balance = save.bankBalance
                )
                if (onComplete != null) {
                    withContext(dispatchers.main) { onComplete() }
                    return
                }
                val message = when {
                    checkpoint == null -> "Jogo salvo. Falha ao criar a cópia de segurança."
                    manual -> "Jogo salvo manualmente com sucesso!"
                    else -> "Jogo salvo automaticamente..."
                }
                withContext(Dispatchers.Main) { _saveStatus.value = message }
                delay(3000)
                withContext(Dispatchers.Main) {
                    if (_saveStatus.value == message) _saveStatus.value = null
                }
            }
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            Log.e("GameViewModel", "Erro ao salvar o jogo", error)
            if (onComplete != null) _toastMessage.emit("Não foi possível salvar e sair. A carreira continua aberta.")
            withContext(Dispatchers.Main) {
                _saveStatus.value = "Erro ao salvar o jogo."
            }
        }
    }

    fun saveGame(manual: Boolean) {
        val slotId = _currentSaveId.value
        viewModelScope.launch(Dispatchers.IO) {
            simulationMutex.withLock {
                performSaveGameInternal(slotId, manual)
            }
        }
    }

    fun saveAndExit() {
        val slotId = currentSaveId.value ?: return
        val session = getOrCreateSession(slotId)
        if (!_savingAndExiting.compareAndSet(false, true)) return
        viewModelScope.launch(dispatchers.io) {
            try {
                simulationMutex.withLock {
                    if (!isCurrentSession(session)) return@withLock
                    performSaveGameInternal(slotId, manual = true) {
                        if (isCurrentSession(session)) exitToSavesMenu()
                    }
                }
            } finally {
                _savingAndExiting.value = false
            }
        }
    }

    fun validateDatabase() {
        val session = _activeSaveSession.value ?: return
        viewModelScope.launch(dispatchers.io) {
            try {
                val repository = session.repository
                val report = repository.withTransaction { DatabaseIntegrityUseCase(repository).validateDatabase() }
                if (isCurrentSession(session)) _validationResult.value = report
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                Log.e("GameViewModel", "Erro ao validar banco de dados", failure)
                if (isCurrentSession(session)) _toastMessage.emit("Não foi possível verificar a integridade.")
            }
        }
    }

    fun repairAfterCheckpoint() {
        val session = _activeSaveSession.value ?: return
        viewModelScope.launch(dispatchers.io) {
            simulationMutex.withLock {
                if (!isCurrentSession(session)) return@withLock
                try {
                    val repository = session.repository
                    val integrity = DatabaseIntegrityUseCase(repository)
                    checkNotNull(saveCheckpointStore.capture(session.slotId, repository)) {
                        "Não foi possível criar a cópia anterior ao reparo."
                    }
                    if (!isCurrentSession(session)) return@withLock
                    val report = integrity.repairDatabase()
                    if (isCurrentSession(session)) {
                        _validationResult.value = repository.withTransaction { integrity.validateDatabase() }
                        _toastMessage.emit("Elencos reparados: ${report.teamsRepaired}. Atletas adicionados: ${report.playersAddedCount}.")
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (failure: Exception) {
                    Log.e("GameViewModel", "Erro ao reparar banco de dados", failure)
                    if (isCurrentSession(session)) _toastMessage.emit("Não foi possível concluir o reparo com cópia de segurança.")
                }
            }
        }
    }

    init {
        loadWatchlist()
        viewModelScope.launch(Dispatchers.IO) {
            preferencesRepo.autoSaveEnabled.collect { _autoSaveEnabled.value = it }
        }
        viewModelScope.launch(Dispatchers.IO) {
            preferencesRepo.infiniteStaminaEnabled.collect { _infiniteStaminaEnabled.value = it }
        }
        viewModelScope.launch(Dispatchers.IO) {
            preferencesRepo.autoLineupEnabled.collect { _autoLineupEnabled.value = it }
        }

        viewModelScope.launch(dispatchers.io) {
            activeSessionFlow.collectLatest { session ->
                if (session == null) return@collectLatest
                try {
                    session.repository.gameSaveFlow.filterNotNull().collect { save ->
                        val team = session.repository.getTeam(save.playerTeamId)
                        withContext(dispatchers.main) {
                            if (_activeSaveSession.value === session && _currentSaveId.value == session.slotId) {
                                if (_selectedTeamId.value == null) _selectedTeamId.value = save.playerTeamId
                                if (team != null) _selectedCountry.value = team.country
                            }
                        }
                        preferencesRepo.updateSlotMetadata(
                            session.slotId, save.coachName, team?.name ?: "Sem Clube",
                            save.currentSeason, save.currentWeek, save.bankBalance
                        )
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (failure: Exception) {
                    Log.e("GameViewModel", "Erro ao observar a carreira do slot ${session.slotId}", failure)
                    if (_currentSaveId.value == session.slotId) {
                        _toastMessage.emit("Não foi possível ler a carreira. Os dados do slot foram preservados.")
                    }
                }
            }
        }

        // 4. Migrate database from old version to Slot 1 if it exists
        val context = application.applicationContext
        val legacyPrefs = application.getSharedPreferences("brasfut_retro_saves", android.content.Context.MODE_PRIVATE)
        val slot1Exists = legacyPrefs.getBoolean("slot_1_exists", false)
        val dbFile = context.getDatabasePath("brasfut_retro_database")
        if (!slot1Exists && dbFile.exists()) {
            viewModelScope.launch(Dispatchers.IO) {
                try {
                    val dbTemp = AppDatabase.getDatabaseWithName(context, "brasfut_retro_database")
                    val tempRepo = GameRepository(dbTemp)
                    val save = tempRepo.getGameSave()
                    if (save != null) {
                        val team = tempRepo.getTeam(save.playerTeamId)
                        withContext(Dispatchers.Main) {
                            updateSlotMetadata(
                                saveId = "1",
                                coachName = save.coachName,
                                teamName = team?.name ?: "Sem Clube",
                                season = save.currentSeason,
                                week = save.currentWeek,
                                balance = save.bankBalance
                            )
                        }
                    }
                } catch (e: Exception) {
                    Log.e("GameViewModel", "Erro ao migrar banco legado para o slot 1", e)
                }
            }
        }

        loadSaveSlots()
    }

    fun loadSaveSlots() {
        viewModelScope.launch(Dispatchers.IO) {
            saveSlots.value = listCareerSlots(
                getApplication<Application>(), saveRepository, preferencesRepo.loadSaveSlots()
            )
        }
    }

    fun updateSlotMetadata(
        saveId: String,
        coachName: String,
        teamName: String,
        season: Int,
        week: Int,
        balance: Long
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            preferencesRepo.updateSlotMetadata(saveId, coachName, teamName, season, week, balance)
            loadSaveSlots()
        }
    }

    fun removeSlotMetadata(saveId: String) {
        viewModelScope.launch(Dispatchers.IO) {
            preferencesRepo.removeSlotMetadata(saveId)
            loadSaveSlots()
        }
    }

    fun selectSaveSlot(saveId: String) {
        val gen = sessionGeneration.incrementAndGet()
        val repository = saveRepository.getRepositoryForSlot(saveId)
        val session = SaveSession(saveId, repository, gen)
        _activeSaveSession.value = session
        _currentSaveId.value = saveId
        _selectedTeamId.value = null
        _selectedCountry.value = "Brasil"

        viewModelScope.launch(Dispatchers.IO) {
            try {
                if (_currentSaveId.value != session.slotId || session.generation != sessionGeneration.get()) return@launch
                val targetRepo = session.repository

                targetRepo.prepareCareerSelection()
                if (_currentSaveId.value != session.slotId || session.generation != sessionGeneration.get()) return@launch

                val save = targetRepo.getGameSave() ?: return@launch
                val targetTeam = targetRepo.getTeam(save.playerTeamId)
                if (targetTeam != null) {
                    withContext(Dispatchers.Main) {
                        if (_currentSaveId.value == session.slotId && session.generation == sessionGeneration.get()) _selectedCountry.value = targetTeam.country
                    }
                }

                if (_currentSaveId.value == session.slotId && session.generation == sessionGeneration.get()) {
                    repairRostersIfNecessarySync(session)
                    if (_currentSaveId.value != session.slotId || session.generation != sessionGeneration.get()) return@launch
                    targetRepo.withTransaction {
                        if (!targetRepo.hasFixturesForSeason(save.currentSeason)) {
                            val teams = targetRepo.getAllTeams()
                            if (teams.isNotEmpty()) {
                                val country = targetTeam?.country ?: "Brasil"
                                val newFixtures = GenerateCalendarUseCase(targetRepo)
                                    .generateSeasonFixtures(save.currentSeason, teams, save.playerTeamId, country)
                                targetRepo.saveFixtures(newFixtures)
                            }
                        }
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                Log.e("GameViewModel", "Erro ao abrir a carreira do slot $saveId", failure)
                if (_activeSaveSession.value === session && _currentSaveId.value == saveId) {
                    _toastMessage.emit("Não foi possível abrir a carreira. Os dados do slot foram preservados.")
                }
            }
        }
    }

    fun repairRostersIfNecessary() {
        val session = _activeSaveSession.value ?: return
        viewModelScope.launch(Dispatchers.IO) {
            repairRostersIfNecessarySync(session)
        }
    }

    suspend fun repairRostersIfNecessarySync(session: SaveSession) {
        if (session.hasSelfHealed) return
        session.hasSelfHealed = true
        try {
            val targetRepo = session.repository
            val integrityUseCase = DatabaseIntegrityUseCase(targetRepo)
            integrityUseCase.repairDatabase()
        } catch (e: Exception) {
            Log.e("GameViewModel", "Erro no autorreparo de elencos", e)
        }
    }

    fun getAnnualSponsorForTeam(name: String, rating: Int, division: Int): Long {
        return when (division) {
            1 -> {
                when {
                    rating >= 85 -> 120000000L + (rating - 85) * 20000000L // Flamengo, Palmeiras, São Paulo scale
                    rating >= 78 -> 50000000L + (rating - 78) * 10000000L  // Grêmio, Inter, Bahia scale
                    else -> 15000000L + (rating - 70) * 3000000L         // Rest of Serie A
                }
            }
            2 -> 4000000L + (rating - 60) * 800000L                        // Serie B standard (R$ 4M to R$ 15M)
            3 -> 1200000L + (rating - 50) * 200000L                        // Serie C standard (R$ 1.2M to R$ 4M)
            else -> 400000L + (rating - 30) * 50000L                       // Serie D standard (R$ 400k to R$ 1.5M)
        }
    }

    fun getInitialBalanceForTeam(rating: Int, division: Int): Long {
        return when (division) {
            1 -> 25000000L + (rating - 60).coerceAtLeast(0) * 3500000L
            2 -> 8000000L + (rating - 50).coerceAtLeast(0) * 500000L
            3 -> 2500000L + (rating - 40).coerceAtLeast(0) * 150000L
            else -> 800000L + (rating - 30).coerceAtLeast(0) * 40000L
        }
    }

    fun exitToSavesMenu() {
        _validationResult.value = null
        _currentSaveId.value = null
        _selectedTeamId.value = null
        _matchState.value = MatchState.IDLE
    }

    fun deleteSaveSlot(saveId: String) {
        removeSlotMetadata(saveId)
        viewModelScope.launch(Dispatchers.IO) {
            saveRepository.closeAndRemoveSlot(saveId)
            val dbName = if (saveId == "1") "brasfut_retro_database" else "brasfut_retro_database_$saveId"
            getApplication<Application>().deleteDatabase(dbName)
        }
    }

    fun restartCurrentSeason() {
        val slotId = _currentSaveId.value ?: return
        val session = getOrCreateSession(slotId)
        viewModelScope.launch(dispatchers.io) {
            simulationMutex.withLock {
                try {
                    if (_activeSaveSession.value !== session || _currentSaveId.value != slotId) return@withLock
                    val repository = session.repository
                    val save = checkNotNull(repository.getGameSave()) { "Carreira indisponível." }
                    val restart = com.example.usecase.RestartSeasonUseCase(repository)
                    restart.checkCanRestart(save)
                    val checkpoint = checkNotNull(saveCheckpointStore.capture(slotId, repository)) {
                        "Não foi possível criar a cópia de segurança."
                    }
                    if (_activeSaveSession.value !== session || _currentSaveId.value != slotId) return@withLock
                    restart.restart(checkpoint.save ?: error("Cópia de segurança sem carreira."))
                    if (_activeSaveSession.value === session && _currentSaveId.value == slotId) {
                        _toastMessage.emit("Calendário reiniciado. Cópia anterior disponível na recuperação.")
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (failure: Exception) {
                    Log.e("GameViewModel", "Erro ao reiniciar a temporada", failure)
                    if (_activeSaveSession.value === session && _currentSaveId.value == slotId) {
                        _toastMessage.emit(failure.message ?: "Não foi possível recomeçar a temporada.")
                    }
                }
            }
        }
    }

    fun selectCountry(country: String) {
        _selectedCountry.value = country
        _selectedTeamId.value = null
    }

    enum class MatchState {
        IDLE, PLAYING, PAUSED, FINISHED
    }

    fun setTactics(formation: String, style: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val save = repo.getGameSave() ?: return@launch
            repo.saveGameSave(save.copy(playerFormation = formation, playerStyle = style))
        }
    }

    fun setTransferSearch(pos: String, minForce: Int) {
        _transferSearchPos.value = pos
        _transferSearchMinForce.value = minForce
    }

    fun setTransferFilters(pos: String, minForce: Int, maxAge: Int, maxPrice: Long, sortBy: String) {
        _transferSearchPos.value = pos
        _transferSearchMinForce.value = minForce
        _transferSearchMaxAge.value = maxAge
        _transferSearchMaxPrice.value = maxPrice
        _transferSearchSortBy.value = sortBy
    }

    fun selectTeamForNewGame(teamId: Long) {
        _selectedTeamId.value = teamId
    }

    fun generateInitialProspects(country: String): String {
        return youthAcademyUseCase.generateInitialProspects(country)
    }

    private suspend fun performStartNewGameInternal(
        repository: GameRepository,
        coachName: String,
        teamId: Long
    ) = repository.initializeCareer(teamId) { team, teams ->
        val season = 2026
        val fixtures = GenerateCalendarUseCase(repository).generateSeasonFixtures(season, teams, teamId, team.country)
        val save = GameSave(
            coachName = coachName,
            coachReputation = 30,
            currentWeek = 1,
            currentSeason = season,
            playerTeamId = teamId,
            bankBalance = getInitialBalanceForTeam(team.rating, team.division),
            stadiumCapacity = DefaultData.getStadiumCapacityForTeam(team.name, team.rating),
            ticketPrice = 20.0,
            sponsorWeekly = getAnnualSponsorForTeam(team.name, team.rating, team.division) / 10,
            academyProspects = generateInitialProspects(team.country),
            socioTorcedoresCount = team.rating * 400
        )
        saveFixtures(fixtures)
        saveGameSave(save)
    }

    fun startNewGame(selectedTeamId: Long, coachName: String = "Técnico") {
        val session = _currentSaveId.value?.let(::getOrCreateSession) ?: return
        if (!_isStartingNewGame.compareAndSet(expect = false, update = true)) return
        viewModelScope.launch(Dispatchers.IO) {
            try {
                simulationMutex.withLock {
                    if (_currentSaveId.value != session.slotId || sessionGeneration.get() != session.generation) {
                        return@withLock
                    }
                    performStartNewGameInternal(session.repository, coachName, selectedTeamId)
                    if (_currentSaveId.value == session.slotId && sessionGeneration.get() == session.generation) {
                        _selectedTeamId.value = selectedTeamId
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("GameViewModel", "Erro ao iniciar nova carreira no slot ${session.slotId}", e)
                _toastMessage.emit(e.localizedMessage ?: "Erro ao iniciar nova carreira.")
            } finally {
                _isStartingNewGame.value = false
            }
        }
    }

    fun startNewGame(coachName: String, teamId: Long) {
        startNewGame(selectedTeamId = teamId, coachName = coachName)
    }
}
