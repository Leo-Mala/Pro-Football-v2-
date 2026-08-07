package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.*
import com.example.usecase.SimulateWeekUseCase
import com.example.usecase.ProcessTransfersUseCase
import com.example.usecase.GenerateCalendarUseCase
import com.example.ui.state.DashboardUiState
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import kotlin.random.Random
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.State

data class IncomingOffer(
    val id: Long,
    val player: Player,
    val buyerTeamName: String,
    val offerType: String, // "COMPRA" ou "EMPRESTIMO"
    val price: Long,
    val durationWeeks: Int = 0 // For loan, 0 for buy
)

@HiltViewModel
class GameViewModel @Inject constructor(application: Application) : AndroidViewModel(application) {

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
    // MULTI-SAVE SUPPORT
    internal val _currentSaveId = MutableStateFlow<String?>(null)
    val currentSaveId = _currentSaveId.asStateFlow()

    internal val _toastMessage = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val toastMessage = _toastMessage.asSharedFlow()

    data class SaveSlot(
        val id: String,
        val exists: Boolean,
        val coachName: String = "",
        val teamName: String = "",
        val season: Int = 2026,
        val week: Int = 1,
        val balance: Long = 0L
    )

    val saveSlots = MutableStateFlow<List<SaveSlot>>(emptyList())

    // Active repository flow
    internal val activeRepositoryFlow: Flow<GameRepository?> = _currentSaveId.map { saveId ->
        if (saveId == null) {
            null
        } else {
            val dbName = if (saveId == "1") "brasfut_retro_database" else "brasfut_retro_database_$saveId"
            val dbInstance = AppDatabase.getDatabaseWithName(application, dbName)
            GameRepository(dbInstance)
        }
    }.shareIn(viewModelScope, SharingStarted.Eagerly, replay = 1)

    @Volatile
    internal var currentRepo: GameRepository? = null

    // Helper property for non-reactive repository accesses safely fallback if no save loaded
    internal val repo: GameRepository
        get() = currentRepo ?: GameRepository(AppDatabase.getDatabase(getApplication()))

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
        viewModelScope.launch(Dispatchers.IO) {
            val player = repo.getPlayer(playerId) ?: return@launch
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
                        return@launch
                    }
                }
                _toastMessage.emit("${player.name} foi para o banco.")
            }
            repo.updatePlayer(player.copy(isStarter = isStarter))
        }
    }

    fun swapPlayers(starterId: Long, benchId: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            val starter = repo.getPlayer(starterId)
            val bench = repo.getPlayer(benchId)
            if (starter != null && bench != null) {
                if (bench.position == "GOL") {
                    val roster = repo.getPlayersByTeam(bench.teamId)
                    val otherGK = roster.find { it.isStarter && it.id != starter.id && it.position == "GOL" }
                    if (otherGK != null) {
                        repo.updatePlayer(otherGK.copy(isStarter = false))
                    }
                    _toastMessage.emit("Goleiro titular alterado!")
                } else if (starter.position == "GOL" && bench.position != "GOL") {
                    val roster = repo.getPlayersByTeam(bench.teamId)
                    val otherGK = roster.find { it.isStarter && it.id != starter.id && it.position == "GOL" }
                    if (otherGK == null) {
                        _toastMessage.emit("Não é permitido jogar sem um goleiro titular!")
                        return@launch
                    }
                } else {
                    _toastMessage.emit("Substituição realizada!")
                }
                
                val updatedStarter = starter.copy(isStarter = false)
                val updatedBench = bench.copy(isStarter = true)
                repo.updatePlayers(listOf(updatedStarter, updatedBench))
            }
        }
    }

    fun autoReplaceSuspendedAndInjuredPlayers(teamId: Long): kotlinx.coroutines.Job {
        return viewModelScope.launch(Dispatchers.IO) {
            val players = repo.getPlayersByTeam(teamId)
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
                repo.updatePlayers(updatedPlayers)
            }
        }
    }

    // UI state derivations
    internal val _selectedTeamId = MutableStateFlow<Long?>(null)
    val selectedTeamId: StateFlow<Long?> = _selectedTeamId.asStateFlow()

    val playerTeam: StateFlow<Team?> = combine(gameSave, allTeams) { save, teams ->
        save?.let { s -> teams.find { it.id == s.playerTeamId } }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val playerRoster: StateFlow<List<Player>> = playerTeam.flatMapLatest { team ->
        val currentRepository = currentRepo
        if (team != null && currentRepository != null) {
            currentRepository.getPlayersForTeamFlow(team.id)
        } else {
            flowOf(emptyList())
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val currentWeekFixtures: StateFlow<List<Fixture>> = combine(gameSave, allFixtures) { save, fixtures ->
        save?.let { s -> fixtures.filter { it.season == s.currentSeason && it.week == s.currentWeek } } ?: emptyList()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val playerNextFixture: StateFlow<Fixture?> = combine(gameSave, currentWeekFixtures) { save, fixtures ->
        save?.let { s ->
            fixtures.find { !it.isPlayed && (it.homeTeamId == s.playerTeamId || it.awayTeamId == s.playerTeamId) }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    // Domain UseCases Composition
    val simulateWeekUseCase by lazy { SimulateWeekUseCase(repo) }
    val processTransfersUseCase by lazy { ProcessTransfersUseCase(repo) }
    val generateCalendarUseCase by lazy { GenerateCalendarUseCase(repo) }
    val financeUseCase by lazy { com.example.usecase.FinanceUseCase(repo) }
    val scoutingUseCase by lazy { com.example.usecase.ScoutingUseCase(repo) }
    val playerEvolutionUseCase by lazy { com.example.usecase.PlayerEvolutionUseCase(repo) }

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
    internal var liveMatchJob: kotlinx.coroutines.Job? = null
    internal var hasSelfHealedThisSave = false
    private val simulationMutex = Mutex()
    val isStartingNewGame = MutableStateFlow(false)

    val liveHomeFormation = MutableStateFlow("4-4-2")
    val liveHomeStyle = MutableStateFlow("Equilibrada")
    val liveAwayFormation = MutableStateFlow("4-4-2")
    val liveAwayStyle = MutableStateFlow("Equilibrada")
    val liveMatchSpeed = MutableStateFlow("Tempo Real")
    val liveTacticalFeedback = MutableStateFlow<String?>(null)

    fun changeLiveHomeFormation(newFormation: String) {
        liveHomeFormation.value = newFormation
        triggerTacticalFeedback("Formação alterada para $newFormation!")
        recalculateRemainingEvents()
    }

    fun changeLiveHomeStyle(newStyle: String) {
        liveHomeStyle.value = newStyle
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
        viewModelScope.launch(Dispatchers.IO) {
            val save = repo.getGameSave() ?: return@launch
            val team = repo.getTeam(save.playerTeamId) ?: return@launch
            val cost = 2_000_000L * team.trainingCenterLevel
            if (save.bankBalance >= cost && team.trainingCenterLevel < 5) {
                val updatedTeam = team.copy(trainingCenterLevel = team.trainingCenterLevel + 1)
                val updatedSave = save.copy(bankBalance = save.bankBalance - cost)
                repo.updateTeam(updatedTeam)
                repo.saveGameSave(updatedSave)
                _toastMessage.emit("Centro de Treinamento evoluído para Nível ${updatedTeam.trainingCenterLevel}!")
            } else {
                _toastMessage.emit("Saldo insuficiente ou nível máximo atingido.")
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

    internal val _isSyncing = mutableStateOf(false)
    val isSyncing: State<Boolean> = _isSyncing

    internal val _syncProgress = mutableStateOf<String?>(null)
    val syncProgress: State<String?> = _syncProgress

    enum class ImportDestinationMode {
        GLOBAL_DATABASE,
        MY_TEAM
    }

    fun importSelectedData(
        selectedPlayers: List<Player>,
        selectedTeams: List<Team> = emptyList(),
        destinationMode: ImportDestinationMode = ImportDestinationMode.GLOBAL_DATABASE,
        replaceExistingRoster: Boolean = false,
        targetTeamId: Long? = null,
        onResult: (Boolean, Int, String) -> Unit = { _, _, _ -> }
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                if (selectedPlayers.isEmpty() && selectedTeams.isEmpty()) {
                    val err = "Nenhum jogador ou time selecionado para importação."
                    _toastMessage.emit(err)
                    withContext(Dispatchers.Main) { onResult(false, 0, err) }
                    return@launch
                }

                val currentSave = runCatching { repo.getGameSave() }.getOrNull()
                val myTeamId = targetTeamId ?: currentSave?.playerTeamId ?: 1L

                if (selectedTeams.isNotEmpty()) {
                    repo.saveTeams(selectedTeams)
                }

                val processedPlayers = selectedPlayers.map { p ->
                    val finalTeamId = when (destinationMode) {
                        ImportDestinationMode.MY_TEAM -> myTeamId
                        ImportDestinationMode.GLOBAL_DATABASE -> p.teamId
                    }
                    val mapped = p.copy(teamId = finalTeamId)
                    if (mapped.market_value <= 0L) {
                        mapped.copy(market_value = mapped.calculateMarketValue())
                    } else {
                        mapped
                    }
                }

                if (destinationMode == ImportDestinationMode.MY_TEAM && replaceExistingRoster) {
                    val teamPlayers = repo.getPlayersByTeam(myTeamId)
                    teamPlayers.forEach { repo.deletePlayer(it.id) }
                }

                repo.savePlayers(processedPlayers)

                val destLabel = if (destinationMode == ImportDestinationMode.MY_TEAM) "no seu elenco" else "no banco de dados global"
                val msg = "${processedPlayers.size} jogador(es) importado(s) $destLabel com sucesso!"
                _toastMessage.emit(msg)
                withContext(Dispatchers.Main) {
                    onResult(true, processedPlayers.size, msg)
                }
            } catch (_: Exception) {
                val err = "Erro ao salvar importação"
                _toastMessage.emit(err)
                withContext(Dispatchers.Main) {
                    onResult(false, 0, err)
                }
            }
        }
    }

    fun importPlayersFromJson(
        jsonContent: String,
        replaceExisting: Boolean = false,
        targetTeamId: Long? = null,
        onResult: (Boolean, Int, String) -> Unit = { _, _, _ -> }
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val parser = PlayerDataParser()
                val parsedResult = parser.parseFullDatabase(jsonContent)
                val players = parsedResult.players
                val teams = parsedResult.teams

                if (players.isEmpty() && teams.isEmpty()) {
                    val err = "Nenhum jogador ou time válido encontrado no JSON."
                    _toastMessage.emit(err)
                    withContext(Dispatchers.Main) {
                        onResult(false, 0, err)
                    }
                    return@launch
                }

                val currentSave = runCatching { repo.getGameSave() }.getOrNull()
                val effectiveTeamId = targetTeamId ?: currentSave?.playerTeamId ?: 1L

                val destMode = if (targetTeamId != null) ImportDestinationMode.MY_TEAM else ImportDestinationMode.GLOBAL_DATABASE

                importSelectedData(
                    selectedPlayers = players,
                    selectedTeams = teams,
                    destinationMode = destMode,
                    replaceExistingRoster = replaceExisting,
                    targetTeamId = effectiveTeamId,
                    onResult = onResult
                )
            } catch (_: Exception) {
                val err = "Erro ao processar JSON"
                _toastMessage.emit(err)
                withContext(Dispatchers.Main) {
                    onResult(false, 0, err)
                }
            }
        }
    }

    fun importPlayersFromUri(
        context: android.content.Context,
        uri: android.net.Uri,
        replaceExisting: Boolean = false,
        targetTeamId: Long? = null,
        onResult: (Boolean, Int, String) -> Unit = { _, _, _ -> }
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val parser = PlayerDataParser()
                val parsedResult = context.contentResolver.openInputStream(uri)?.use { inputStream ->
                    parser.parseFullDatabaseStream(inputStream)
                } ?: ParsedJsonResult()

                val players = parsedResult.players
                val teams = parsedResult.teams

                if (players.isEmpty() && teams.isEmpty()) {
                    val err = "Nenhum jogador ou time válido encontrado no arquivo selecionado."
                    _toastMessage.emit(err)
                    withContext(Dispatchers.Main) {
                        onResult(false, 0, err)
                    }
                    return@launch
                }

                val currentSave = runCatching { repo.getGameSave() }.getOrNull()
                val effectiveTeamId = targetTeamId ?: currentSave?.playerTeamId ?: 1L
                val destMode = if (targetTeamId != null) ImportDestinationMode.MY_TEAM else ImportDestinationMode.GLOBAL_DATABASE

                importSelectedData(
                    selectedPlayers = players,
                    selectedTeams = teams,
                    destinationMode = destMode,
                    replaceExistingRoster = replaceExisting,
                    targetTeamId = effectiveTeamId,
                    onResult = onResult
                )
            } catch (_: Exception) {
                val err = "Erro ao abrir arquivo"
                _toastMessage.emit(err)
                withContext(Dispatchers.Main) {
                    onResult(false, 0, err)
                }
            }
        }
    }

    fun syncRealPlayers(leagueName: String, shouldClearFirst: Boolean = true, onComplete: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            try {
                _isSyncing.value = true
                _syncProgress.value = "Buscando liga $leagueName..."
                
                if (shouldClearFirst) {
                    withContext(Dispatchers.IO) {
                        repo.deletePlayers()
                    }
                }
                
                val success = performSyncLeague(leagueName)
                
                if (shouldClearFirst) {
                    populateMissingTeams()
                }
                
                onComplete(success)
            } catch (_: Exception) {
                onComplete(false)
            } finally {
                _isSyncing.value = false
                _syncProgress.value = null
            }
        }
    }

    fun syncMultipleLeagues(selectedLeagues: List<String>? = null, onComplete: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            try {
                _isSyncing.value = true
                
                _syncProgress.value = "Limpando tabela de jogadores..."
                withContext(Dispatchers.IO) {
                    repo.deletePlayers()
                }
                
                val leaguesToSync = selectedLeagues ?: com.example.data.LeaguesRepository(com.example.data.TheSportsDbService.create(), getApplication<Application>().dataStore).getSelectedLeagues()
                
                var allSuccess = true
                val teamsWithRealPlayers = mutableSetOf<Long>()
                val totalLeagues = leaguesToSync.size
                
                leaguesToSync.forEachIndexed { index, leagueName ->
                    val stepNum = index + 1
                    
                    _syncProgress.value = "Baixando $leagueName ($stepNum/$totalLeagues)..."
                    
                    val success = performSyncLeague(leagueName, teamsWithRealPlayers)
                    if (!success) {
                        allSuccess = false
                    }
                    
                    delay(1000L)
                }
                
                _syncProgress.value = "Finalizando bancos de dados..."
                populateMissingTeams(teamsWithRealPlayers)
                
                onComplete(allSuccess)
            } catch (_: Exception) {
                onComplete(false)
            } finally {
                _isSyncing.value = false
                _syncProgress.value = null
            }
        }
    }

    internal suspend fun performSyncLeague(standardLeagueName: String, teamsWithRealPlayers: MutableSet<Long> = mutableSetOf()): Boolean {
        return withContext(Dispatchers.IO) {
            try {
                val encodedLeague = java.net.URLEncoder.encode(standardLeagueName, "UTF-8")
                val url = "https://www.thesportsdb.com/api/v1/json/3/search_all_teams.php?l=$encodedLeague"
                val jsonStr = makeApiCall(url) ?: return@withContext false
                val jsonObj = JSONObject(jsonStr)
                val teamsArray = jsonObj.optJSONArray("teams") ?: return@withContext false
                
                val allTeams = repo.getAllTeams()
                val div1Teams = allTeams.filter { it.division == 1 }.sortedBy { it.id }
                val div2Teams = allTeams.filter { it.division == 2 }.sortedBy { it.id }
                val div3Teams = allTeams.filter { it.division == 3 }.sortedBy { it.id }
                val div4Teams = allTeams.filter { it.division == 4 }.sortedBy { it.id }
                
                val dbTeamsToUse = when (standardLeagueName) {
                    "English Premier League" -> div1Teams
                    "Spanish La Liga" -> div2Teams
                    "Italian Serie A" -> div3Teams
                    "German Bundesliga" -> div4Teams.take(18)
                    "French Ligue 1" -> div4Teams.drop(18).take(18)
                    else -> div1Teams
                }
                
                val playersToInsert = mutableListOf<Player>()
                
                for (i in 0 until teamsArray.length()) {
                    if (i >= dbTeamsToUse.size) break
                    val apiTeam = teamsArray.getJSONObject(i)
                    val dbTeam = dbTeamsToUse[i]
                    
                    val apiTeamId = apiTeam.getString("idTeam")
                    val apiTeamName = apiTeam.getString("strTeam")
                    val apiTeamBadge = apiTeam.optString("strTeamBadge")
                    val apiStadium = apiTeam.optString("strStadium")
                    
                    val updatedTeam = dbTeam.copy(
                        name = apiTeamName,
                        stadiumName = if (apiStadium.isNullOrBlank()) dbTeam.stadiumName else apiStadium,
                        logoUrl = if (apiTeamBadge.isNullOrBlank()) dbTeam.logoUrl else apiTeamBadge,
                        rating = when (dbTeam.division) {
                            1 -> (80..92).random()
                            2 -> (72..82).random()
                            3 -> (64..74).random()
                            else -> (50..66).random()
                        }
                    )
                    repo.updateTeam(updatedTeam)
                    teamsWithRealPlayers.add(updatedTeam.id)
                    
                    delay(100L)
                    
                    val playersUrl = "https://www.thesportsdb.com/api/v1/json/3/lookup_all_players.php?id=$apiTeamId"
                    val playersJsonStr = makeApiCall(playersUrl)
                    if (playersJsonStr != null) {
                        val playersObj = JSONObject(playersJsonStr)
                        val playersArray = playersObj.optJSONArray("player")
                        if (playersArray != null) {
                            for (j in 0 until playersArray.length()) {
                                val apiPlayer = playersArray.getJSONObject(j)
                                val playerName = apiPlayer.getString("strPlayer")
                                val apiPosition = apiPlayer.optString("strPosition")
                                val nationality = apiPlayer.optString("strNationality", "Estrangeiro")
                                val imageUrl = apiPlayer.optString("strThumb")
                                
                                val mappedPosition = when {
                                    apiPosition.contains("Goalkeeper", ignoreCase = true) || apiPosition.contains("GK", ignoreCase = true) -> "GOL"
                                    apiPosition.contains("Back", ignoreCase = true) || apiPosition.contains("Full", ignoreCase = true) || apiPosition.contains("Lateral", ignoreCase = true) -> {
                                        if (apiPosition.contains("Right", ignoreCase = true) || apiPosition.contains("Left", ignoreCase = true)) "LAT" else "ZAG"
                                    }
                                    apiPosition.contains("Centre-Back", ignoreCase = true) || apiPosition.contains("Central", ignoreCase = true) || apiPosition.contains("Defender", ignoreCase = true) -> "ZAG"
                                    apiPosition.contains("Defensive", ignoreCase = true) || apiPosition.contains("DM", ignoreCase = true) -> "VOL"
                                    apiPosition.contains("Midfielder", ignoreCase = true) || apiPosition.contains("Central Midfielder", ignoreCase = true) || apiPosition.contains("AM", ignoreCase = true) -> "MEI"
                                    apiPosition.contains("Winger", ignoreCase = true) || apiPosition.contains("Right Midfielder", ignoreCase = true) || apiPosition.contains("Left Midfielder", ignoreCase = true) -> "MEI"
                                    apiPosition.contains("Forward", ignoreCase = true) || apiPosition.contains("Striker", ignoreCase = true) || apiPosition.contains("Centre-Forward", ignoreCase = true) || apiPosition.contains("Attacker", ignoreCase = true) -> "ATA"
                                    else -> "MEI"
                                }
                                
                                val birthYear = try {
                                    apiPlayer.optString("dateBorn")?.split("-")?.firstOrNull()?.toIntOrNull()
                                } catch (e: Exception) {
                                    null
                                }
                                val age = if (birthYear != null && birthYear in 1970..2015) {
                                    2026 - birthYear
                                } else {
                                    (18..35).random()
                                }
                                
                                val baseForce = when (updatedTeam.division) {
                                    1 -> (72..90).random()
                                    2 -> (64..78).random()
                                    3 -> (56..70).random()
                                    else -> (48..62).random()
                                }
                                val force = baseForce.coerceIn(30, 99)
                                
                                val p = Player(
                                    teamId = updatedTeam.id,
                                    name = playerName,
                                    age = age,
                                    nationality = nationality,
                                    position = mappedPosition,
                                    force = force,
                                    imageUrl = if (imageUrl.isNullOrBlank()) null else imageUrl,
                                    salary = 10000L,
                                    contractDurationWeeks = (52..156).random()
                                )
                                val finalPlayer = p.copy(salary = p.calculateSalary(updatedTeam.rating.toDouble()))
                                playersToInsert.add(finalPlayer)
                            }
                        }
                    }
                }
                
                if (playersToInsert.isNotEmpty()) {
                    repo.savePlayers(playersToInsert)
                }
                true
            } catch (_: Exception) {
                false
            }
        }
    }

    internal suspend fun populateMissingTeams(teamsWithRealPlayers: Set<Long> = emptySet()) {
        withContext(Dispatchers.IO) {
            val allTeams = repo.getAllTeams()
            val defaultPlayers = mutableListOf<Player>()
            for (team in allTeams) {
                if (!teamsWithRealPlayers.contains(team.id)) {
                    val roster = DefaultData.generateRosterForTeam(team.id, team.rating, team.name, team.country)
                    defaultPlayers.addAll(roster)
                }
            }
            if (defaultPlayers.isNotEmpty()) {
                repo.savePlayers(defaultPlayers)
            }
        }
    }

    internal fun makeApiCall(urlString: String): String? {
        return try {
            val url = java.net.URL(urlString)
            val connection = url.openConnection() as java.net.HttpURLConnection
            connection.requestMethod = "GET"
            connection.connectTimeout = 15000
            connection.readTimeout = 15000
            connection.setRequestProperty("User-Agent", "Mozilla/5.0")
            connection.inputStream.bufferedReader().use { it.readText() }
        } catch (_: Exception) {
            null
        }
    }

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
        liveMatchJob?.cancel()
        _matchState.value = MatchState.IDLE
        liveMatchFixture = null
        liveMatchHomeTeam = null
        liveMatchAwayTeam = null
        liveMatchHomePlayers = emptyList()
        liveMatchAwayPlayers = emptyList()
        viewModelScope.launch(Dispatchers.IO) {
            val save = repo.getGameSave() ?: return@launch
            val weekFixtures = repo.getFixturesForWeek(save.currentSeason, save.currentWeek)
            val userFixture = weekFixtures.find { it.homeTeamId == save.playerTeamId || it.awayTeamId == save.playerTeamId }
            if (userFixture == null || userFixture.isPlayed) {
                simulateCpuMatchesForCurrentWeek()
                processWeekEndEconomicAndEvolution()
            }
        }
    }

    // Watchlist StateFlow
    internal val _watchlist = MutableStateFlow<Set<Long>>(emptySet())
    val watchlist: StateFlow<Set<Long>> = _watchlist.asStateFlow()

    internal fun loadWatchlist() {
        val prefs = getApplication<Application>().getSharedPreferences("brasfut_retro_saves", android.content.Context.MODE_PRIVATE)
        val set = prefs.getStringSet("watchlist_players", emptySet()) ?: emptySet()
        _watchlist.value = set.mapNotNull { it.toLongOrNull() }.toSet()
    }

    fun toggleWatchlistPlayer(playerId: Long) {
        val current = _watchlist.value.toMutableSet()
        if (current.contains(playerId)) {
            current.remove(playerId)
        } else {
            current.add(playerId)
        }
        _watchlist.value = current
        val prefs = getApplication<Application>().getSharedPreferences("brasfut_retro_saves", android.content.Context.MODE_PRIVATE)
        prefs.edit().putStringSet("watchlist_players", current.map { it.toString() }.toSet()).apply()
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
    internal val _validationResult = MutableStateFlow<DatabaseValidationResult?>(null)
    val validationResult: StateFlow<DatabaseValidationResult?> = _validationResult.asStateFlow()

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
            val prefs = getApplication<Application>().getSharedPreferences("brasfut_retro_saves", android.content.Context.MODE_PRIVATE)
            prefs.edit().putBoolean("autosave_enabled", enabled).apply()
        }
    }

    fun setInfiniteStaminaEnabled(enabled: Boolean) {
        _infiniteStaminaEnabled.value = enabled
        viewModelScope.launch(Dispatchers.IO) {
            val prefs = getApplication<Application>().getSharedPreferences("brasfut_retro_saves", android.content.Context.MODE_PRIVATE)
            prefs.edit().putBoolean("infinite_stamina_enabled", enabled).apply()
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
            val prefs = getApplication<Application>().getSharedPreferences("brasfut_retro_saves", android.content.Context.MODE_PRIVATE)
            prefs.edit().putBoolean("autolineup_enabled", enabled).apply()
        }
    }

    internal fun getFormationRoles(formation: String): List<String> {
        return when (formation) {
            "4-4-2" -> listOf("LAT", "ZAG", "ZAG", "LAT", "MEI", "VOL", "VOL", "MEI", "ATA", "ATA")
            "4-4-1-1" -> listOf("LAT", "ZAG", "ZAG", "LAT", "MEI", "VOL", "VOL", "MEI", "MEI", "ATA")
            "4-5-1" -> listOf("LAT", "ZAG", "ZAG", "LAT", "MEI", "VOL", "VOL", "VOL", "MEI", "ATA")
            "4-3-3" -> listOf("LAT", "ZAG", "ZAG", "LAT", "VOL", "VOL", "VOL", "ATA", "ATA", "ATA")
            "4-3-2-1" -> listOf("LAT", "ZAG", "ZAG", "LAT", "VOL", "VOL", "VOL", "MEI", "MEI", "ATA")
            "4-1-3-2" -> listOf("LAT", "ZAG", "ZAG", "LAT", "VOL", "MEI", "MEI", "MEI", "ATA", "ATA")
            "5-4-1" -> listOf("LAT", "ZAG", "ZAG", "ZAG", "LAT", "MEI", "VOL", "VOL", "MEI", "ATA")
            "4-1-2-1-2 Diamond" -> listOf("LAT", "ZAG", "ZAG", "LAT", "VOL", "VOL", "VOL", "MEI", "ATA", "ATA")
            "3-5-2" -> listOf("ZAG", "ZAG", "ZAG", "LAT", "VOL", "VOL", "VOL", "LAT", "ATA", "ATA")
            "5-3-2" -> listOf("LAT", "ZAG", "ZAG", "ZAG", "LAT", "VOL", "VOL", "VOL", "ATA", "ATA")
            "4-2-3-1" -> listOf("LAT", "ZAG", "ZAG", "LAT", "VOL", "VOL", "MEI", "MEI", "MEI", "ATA")
            "3-4-3" -> listOf("ZAG", "ZAG", "ZAG", "MEI", "VOL", "VOL", "MEI", "ATA", "ATA", "ATA")
            "3-2-4-1" -> listOf("ZAG", "ZAG", "ZAG", "VOL", "VOL", "MEI", "MEI", "MEI", "MEI", "ATA")
            "3-2-5", "3-2-5 (W-M)" -> listOf("ZAG", "ZAG", "ZAG", "VOL", "VOL", "MEI", "MEI", "ATA", "ATA", "ATA")
            "2-3-2-3" -> listOf("ZAG", "ZAG", "LAT", "VOL", "LAT", "MEI", "MEI", "ATA", "ATA", "ATA")
            "4-2-4" -> listOf("LAT", "ZAG", "ZAG", "LAT", "VOL", "VOL", "ATA", "ATA", "ATA", "ATA")
            else -> listOf("LAT", "ZAG", "ZAG", "LAT", "MEI", "VOL", "VOL", "MEI", "ATA", "ATA")
        }
    }

    fun autoLineup(teamId: Long, showToast: Boolean = false): kotlinx.coroutines.Job {
        return viewModelScope.launch(Dispatchers.IO) {
            val save = repo.getGameSave() ?: return@launch
            val formation = save.playerFormation
            val roster = repo.getPlayersByTeam(teamId)
            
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
                repo.updatePlayers(updatedPlayers)
            }
            if (showToast) {
                _toastMessage.emit("Escalação automática concluída com base na tática $formation!")
            }
        }
    }

    internal suspend fun simulateSingleUserFixture(userFixture: Fixture, save: GameSave): Fixture {
        val home = repo.getTeam(userFixture.homeTeamId) ?: GlobalFootballSystem.getVirtualTeam(userFixture.homeTeamId)
        val away = repo.getTeam(userFixture.awayTeamId) ?: GlobalFootballSystem.getVirtualTeam(userFixture.awayTeamId)
        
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
        
        val isRivalry = (home.rivalTeamId == away.id || away.rivalTeamId == home.id || (home.state == away.state && home.city == away.city))
        
        val matchEvents = GameEngine.simulateMatchDetailed(
            homeTeam = home,
            awayTeam = away,
            homePlayers = homeStarters,
            awayPlayers = awayStarters,
            homeTactics = if (home.isPlayerControlled) playerFormation.value else "4-4-2",
            homeStyle = if (home.isPlayerControlled) playerStyle.value else "Equilibrado",
            awayTactics = if (away.isPlayerControlled) playerFormation.value else "4-4-2",
            awayStyle = if (away.isPlayerControlled) playerStyle.value else "Equilibrado",
            isRivalry = isRivalry,
            randomSeed = Random.nextLong(),
            homeReserves = homeReserves,
            awayReserves = awayReserves
        )
        
        val hGoals = matchEvents.count { it.type == "GOAL" && it.isHomeEvent }
        val aGoals = matchEvents.count { it.type == "GOAL" && !it.isHomeEvent }
        
        val updatedFixture = userFixture.copy(homeScore = hGoals, awayScore = aGoals, isPlayed = true)
        repo.updateFixture(updatedFixture)
        processMatchEventsAndStats(updatedFixture, matchEvents)
        return updatedFixture
    }

    internal suspend fun cleanupDuplicateUnplayedFixtures(season: Int) {
        try {
            val allFixtures = repo.getAllFixtures().filter { it.season == season && !it.isPlayed }
            val idsToDelete = mutableListOf<Long>()
            
            // 1. Exact duplicates (same week, homeTeamId, awayTeamId, competitionType)
            val seenKeys = mutableSetOf<String>()
            for (f in allFixtures) {
                val key = "${f.week}_${f.homeTeamId}_${f.awayTeamId}_${f.competitionType}"
                if (!seenKeys.add(key)) {
                    idsToDelete.add(f.id)
                }
            }
            
            // 2. Duplicate group stage entries: if a team has >1 group stage match in the same week for continental comps
            val teamWeekCompCount = mutableMapOf<String, MutableList<Fixture>>()
            for (f in allFixtures) {
                if (f.id in idsToDelete) continue
                if (f.competitionType.startsWith("CONTINENTAL_")) {
                    val cat = f.competitionType.substringBefore("_GP_")
                    val homeKey = "${f.week}_${f.homeTeamId}_$cat"
                    val awayKey = "${f.week}_${f.awayTeamId}_$cat"
                    
                    teamWeekCompCount.getOrPut(homeKey) { mutableListOf() }.add(f)
                    teamWeekCompCount.getOrPut(awayKey) { mutableListOf() }.add(f)
                }
            }
            
            for ((_, fixtures) in teamWeekCompCount) {
                if (fixtures.size > 1) {
                    for (i in 1 until fixtures.size) {
                        idsToDelete.add(fixtures[i].id)
                    }
                }
            }
            
            if (idsToDelete.isNotEmpty()) {
                repo.deleteFixturesByIds(idsToDelete.distinct())
            }
        } catch (_: Exception) {
        }
    }

    private suspend fun performSimulateOneWeekInternal() {
        val save = repo.getGameSave() ?: return
        cleanupDuplicateUnplayedFixtures(save.currentSeason)
        var weekFixtures = repo.getFixturesForWeek(save.currentSeason, save.currentWeek)
        var userFixture = weekFixtures.find { !it.isPlayed && (it.homeTeamId == save.playerTeamId || it.awayTeamId == save.playerTeamId) }
        
        while (userFixture != null) {
            simulateSingleUserFixture(userFixture, save)
            weekFixtures = repo.getFixturesForWeek(save.currentSeason, save.currentWeek)
            userFixture = weekFixtures.find { !it.isPlayed && (it.homeTeamId == save.playerTeamId || it.awayTeamId == save.playerTeamId) }
        }
        
        simulateCpuMatchesForCurrentWeek()
        processWeekEndEconomicAndEvolution()
    }

    suspend fun simulateOneWeek() = simulationMutex.withLock {
        performSimulateOneWeekInternal()
    }

    fun startSeasonSimulation() {
        if (_isSimulatingSeason.value) return
        _isSimulatingSeason.value = true
        _simulationLogs.value = emptyList()
        _simulationCompetitionName.value = "Iniciando simulação..."
        _simulationMatchInfo.value = "Processando rodada..."
        gameSave.value?.let { _simulationCurrentWeek.value = it.currentWeek }
        
        viewModelScope.launch(Dispatchers.IO) {
            try {
                simulationMutex.withLock {
                    try {
                        val initialSave = repo.getGameSave()
                        if (initialSave != null) {
                            cleanupDuplicateUnplayedFixtures(initialSave.currentSeason)
                        }
                        while (_isSimulatingSeason.value) {
                            val save = repo.getGameSave()
                            if (save == null) {
                                _isSimulatingSeason.value = false
                                break
                            }
                            
                            // Auto-generate season fixtures if missing
                            val seasonFixtures = repo.getAllFixtures().filter { it.season == save.currentSeason }
                            if (seasonFixtures.isEmpty()) {
                                val allTeams = repo.getAllTeams()
                                if (allTeams.isNotEmpty()) {
                                    val newFixtures = generateFixturesForSeason(save.currentSeason, allTeams, save.playerTeamId)
                                    repo.saveFixtures(newFixtures)
                                }
                            }
                            
                            val currentWeekNum = save.currentWeek
                            _simulationCurrentWeek.value = currentWeekNum
                            
                            val weekFixtures = repo.getFixturesForWeek(save.currentSeason, currentWeekNum)
                            val userUnplayedFixtures = weekFixtures.filter { !it.isPlayed && (it.homeTeamId == save.playerTeamId || it.awayTeamId == save.playerTeamId) }
                            
                            if (userUnplayedFixtures.isNotEmpty()) {
                                for (uf in userUnplayedFixtures) {
                                    if (!_isSimulatingSeason.value) break
                                    
                                    val compName = DefaultData.getCompetitionName(uf.competitionType, _selectedCountry.value)
                                    _simulationCompetitionName.value = compName
                                    
                                    val updatedFixture = simulateSingleUserFixture(uf, save)
                                    
                                    val homeTeam = repo.getTeam(updatedFixture.homeTeamId) ?: GlobalFootballSystem.getVirtualTeam(updatedFixture.homeTeamId)
                                    val awayTeam = repo.getTeam(updatedFixture.awayTeamId) ?: GlobalFootballSystem.getVirtualTeam(updatedFixture.awayTeamId)
                                    val resText = "${homeTeam.name} ${updatedFixture.homeScore} - ${updatedFixture.awayScore} ${awayTeam.name}"
                                    
                                    _simulationMatchInfo.value = resText
                                    val logItem = "Temp. ${save.currentSeason} | Sem. $currentWeekNum | $compName: $resText"
                                    _simulationLogs.value = (listOf(logItem) + _simulationLogs.value).take(25)
                                    
                                    delay(1200)
                                }
                            } else {
                                _simulationCompetitionName.value = "Sem Jogo / Descanso"
                                _simulationMatchInfo.value = "Seu clube esteve de folga."
                                val logItem = "Temp. ${save.currentSeason} | Sem. $currentWeekNum | Descanso"
                                _simulationLogs.value = (listOf(logItem) + _simulationLogs.value).take(25)
                                delay(600)
                            }
                            
                            if (!_isSimulatingSeason.value) break
                            
                            simulateCpuMatchesForCurrentWeek()
                            processWeekEndEconomicAndEvolution()
                            
                            val updatedSave = repo.getGameSave() ?: break
                            if (updatedSave.currentWeek == 1 && currentWeekNum >= 38) {
                                val nextLog = "🏆 Temporada ${save.currentSeason} finalizada com sucesso! Iniciando Temporada ${updatedSave.currentSeason}..."
                                _simulationLogs.value = (listOf(nextLog) + _simulationLogs.value).take(25)
                                delay(1500)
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
                            performSaveGameInternal(manual = false)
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

    fun backupCurrentDatabase() {
        val saveId = _currentSaveId.value ?: return
        val context = getApplication<Application>().applicationContext
        val dbName = if (saveId == "1") "brasfut_retro_database" else "brasfut_retro_database_$saveId"
        val dbFile = context.getDatabasePath(dbName)
        if (dbFile.exists()) {
            val backupFile = context.getDatabasePath("${dbName}_backup")
            try {
                dbFile.inputStream().use { input ->
                    backupFile.outputStream().use { output ->
                        input.copyTo(output)
                    }
                }
            } catch (_: Exception) {
            }
        }
    }

    private suspend fun performSaveGameInternal(manual: Boolean, onComplete: (() -> Unit)? = null) {
        try {
            backupCurrentDatabase()
            val save = repo.getGameSave()
            if (save != null) {
                val team = repo.getTeam(save.playerTeamId)
                updateSlotMetadata(
                    saveId = _currentSaveId.value ?: "1",
                    coachName = save.coachName,
                    teamName = team?.name ?: "Sem Clube",
                    season = save.currentSeason,
                    week = save.currentWeek,
                    balance = save.bankBalance
                )
                withContext(Dispatchers.Main) {
                    _saveStatus.value = if (manual) "Jogo salvo manualmente com sucesso!" else "Jogo salvo automaticamente..."
                }
                delay(3000)
                withContext(Dispatchers.Main) {
                    if (_saveStatus.value == (if (manual) "Jogo salvo manualmente com sucesso!" else "Jogo salvo automaticamente...")) {
                        _saveStatus.value = null
                    }
                }
            }
            withContext(Dispatchers.Main) {
                onComplete?.invoke()
            }
        } catch (_: Exception) {
            withContext(Dispatchers.Main) {
                _saveStatus.value = "Erro ao salvar o jogo."
            }
        }
    }

    fun saveGame(manual: Boolean, onComplete: (() -> Unit)? = null) {
        viewModelScope.launch(Dispatchers.IO) {
            simulationMutex.withLock {
                performSaveGameInternal(manual, onComplete)
            }
        }
    }

    fun validateDatabase(silently: Boolean = false) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                var teams = repo.getAllTeams()
                var players = repo.allPlayersFlow.first()
                val rand = java.util.Random()
                
                // 0. Auto-population of international top teams for global transfer market
                val activeConf = GlobalFootballSystem.countries.find { it.name == _selectedCountry.value }?.confederation ?: "CONMEBOL"
                val keyCountries = GlobalFootballSystem.countries
                    .filter { it.name != _selectedCountry.value && it.confederation == activeConf }
                    .map { it.name }
                    .take(3)
                val externalPlayersList = mutableListOf<Player>()
                for (country in keyCountries) {
                    val countryTeams = DefaultData.countriesMap[country]?.teams ?: continue
                    val topTeams = countryTeams.filter { it.division == 1 }.sortedByDescending { it.rating }.take(2)
                    for (t in topTeams) {
                        val globalId = GlobalFootballSystem.getGlobalId(country, t.name)
                        val hasRoster = players.any { it.teamId == globalId }
                        if (!hasRoster) {
                            val roster = DefaultData.generateRosterForTeam(globalId, t.rating, t.name, country)
                            externalPlayersList.addAll(roster)
                        }
                    }
                }
                if (externalPlayersList.isNotEmpty()) {
                    repo.savePlayers(externalPlayersList)
                    players = repo.allPlayersFlow.first()
                }

                var repairedCount = 0
                val positions = listOf("GOL", "ZAG", "LAT", "VOL", "MEI", "ATA")
                
                // 1. Auto-repair rosters with < 11 players
                for (t in teams) {
                    val roster = players.filter { it.teamId == t.id }
                    if (roster.size < 11) {
                        val needed = 11 - roster.size
                        val country = t.country ?: _selectedCountry.value
                        val countryData = DefaultData.countriesMap[country] ?: DefaultData.countriesMap["Brasil"]!!
                        val firstNames = countryData.firstNames
                        val lastNames = countryData.lastNames
                        
                        val newPlayers = mutableListOf<Player>()
                        for (i in 0 until needed) {
                            val firstName = firstNames[rand.nextInt(firstNames.size)]
                            val lastName = lastNames[rand.nextInt(lastNames.size)]
                            val name = "$firstName $lastName"
                            val pos = positions[rand.nextInt(positions.size)]
                            
                            // Generate young backup player with realistic skills relative to team rating
                            val force = (t.rating + rand.nextInt(-5, 4)).coerceIn(30, 95)
                            val age = rand.nextInt(17, 24) // Youth promotion / backup
                            val salary = (force * rand.nextInt(1000, 2000)).toLong().coerceAtLeast(1000L)
                            
                            newPlayers.add(
                                Player(
                                    teamId = t.id,
                                    name = name,
                                    age = age,
                                    nationality = country,
                                    position = pos,
                                    force = force,
                                    energy = 100,
                                    moral = rand.nextInt(80, 95),
                                    salary = salary,
                                    contractDurationWeeks = rand.nextInt(52, 156),
                                    isStarter = false
                                )
                            )
                            repairedCount++
                        }
                        repo.savePlayers(newPlayers)
                    }
                }
                
                // If any player was added, reload data
                if (repairedCount > 0) {
                    players = repo.allPlayersFlow.first()
                    teams = repo.getAllTeams()
                }
                
                // 2. Auto-repair invalid player stats or orphan players
                val activeTeamIds = teams.map { it.id }.toSet()
                val modifiedPlayers = mutableListOf<Player>()
                for (p in players) {
                    var modified = false
                    var updatedP = p
                    if (p.force <= 0) {
                        updatedP = updatedP.copy(force = rand.nextInt(45, 75))
                        modified = true
                    }
                    val isExternalTeam = p.teamId == -1L || GlobalFootballSystem.getTeamByGlobalId(p.teamId) != null
                    if (p.teamId == 0L || (!activeTeamIds.contains(p.teamId) && !isExternalTeam)) {
                        val randomTeam = teams.randomOrNull()
                        if (randomTeam != null) {
                            updatedP = updatedP.copy(teamId = randomTeam.id)
                            modified = true
                        }
                    }
                    if (modified) {
                        modifiedPlayers.add(updatedP)
                    }
                }
                if (modifiedPlayers.isNotEmpty()) {
                    repo.savePlayers(modifiedPlayers)
                }
                
                // 2.5 Clean up bloated squads back to proper roster sizes (max 28-30 players)
                // and restore incorrectly moved external players back to their home countries
                val freshPlayers = repo.allPlayersFlow.first()
                val playerSaveObj = repo.getGameSave()
                val movedPlayers = mutableListOf<Player>()
                for (t in teams) {
                    if (playerSaveObj != null && t.id == playerSaveObj.playerTeamId) continue // Protect user team
                    val teamPlayers = freshPlayers.filter { it.teamId == t.id }
                    if (teamPlayers.size > 30) {
                        val nonNationals = teamPlayers.filter { it.nationality != t.country && !it.isFromAcademy }
                        var playersToRemoveCount = teamPlayers.size - 28
                        for (p in nonNationals) {
                            if (playersToRemoveCount <= 0) break
                            val homeCountry = p.nationality
                            val homeTeams = DefaultData.countriesMap[homeCountry]?.teams
                            if (homeTeams != null && homeTeams.isNotEmpty()) {
                                val randomHomeTeam = homeTeams.random()
                                val targetGlobalId = GlobalFootballSystem.getGlobalId(homeCountry, randomHomeTeam.name)
                                movedPlayers.add(p.copy(teamId = targetGlobalId, isStarter = false))
                                playersToRemoveCount--
                            }
                        }
                    }
                }
                if (movedPlayers.isNotEmpty()) {
                    repo.savePlayers(movedPlayers)
                }

                // 2.6 Auto-repair teams with more than 11 starters
                val freshPlayersForStarters = repo.allPlayersFlow.first()
                val allStartersByTeam = freshPlayersForStarters.groupBy { it.teamId }
                val nonStartersToSave = mutableListOf<Player>()
                for ((teamId, teamPlayers) in allStartersByTeam) {
                    val teamStarters = teamPlayers.filter { it.isStarter }
                    if (teamStarters.size > 11) {
                        val sortedStarters = teamStarters.sortedByDescending { it.force }
                        val keepStarters = sortedStarters.take(11).toSet()
                        for (p in teamStarters) {
                            if (p !in keepStarters) {
                                nonStartersToSave.add(p.copy(isStarter = false))
                            }
                        }
                    }
                }
                if (nonStartersToSave.isNotEmpty()) {
                    repo.savePlayers(nonStartersToSave)
                }
                
                // 3. Auto-repair missing team stadiums
                for (t in teams) {
                    if (t.stadiumName.isNullOrBlank()) {
                        repo.updateTeam(t.copy(stadiumName = "Estádio de ${t.name}"))
                    }
                }
                
                // Reload final data after all automatic repairs
                teams = repo.getAllTeams()
                players = repo.allPlayersFlow.first()
                
                // Build validation results for any remaining issues (should be 0)
                val teamsWithoutCompleteRoster = mutableListOf<String>()
                val playersWithoutForce = mutableListOf<String>()
                val playersWithoutTeam = mutableListOf<String>()
                val teamsWithoutStadium = mutableListOf<String>()
                val teamsWithoutCityOrCountry = mutableListOf<String>()
                val teamsWithInvalidShields = mutableListOf<String>()
                
                val teamIds = teams.map { it.id }.toSet()
                for (t in teams) {
                    val roster = players.filter { it.teamId == t.id }
                    if (roster.size < 11) {
                        teamsWithoutCompleteRoster.add("${t.name} (${roster.size}/11)")
                    }
                    if (t.stadiumName.isNullOrBlank()) {
                        teamsWithoutStadium.add(t.name)
                    }
                    if (t.city.isNullOrBlank() || t.country.isNullOrBlank()) {
                        teamsWithoutCityOrCountry.add(t.name)
                    }
                    if (t.logoUrl.isNullOrBlank() || (!t.logoUrl.startsWith("http://") && !t.logoUrl.startsWith("https://"))) {
                        teamsWithInvalidShields.add(t.name)
                    }
                }
                
                for (p in players) {
                    if (p.force <= 0) {
                        playersWithoutForce.add("${p.name} (${p.position})")
                    }
                    val isExternalTeam = GlobalFootballSystem.getTeamByGlobalId(p.teamId) != null
                    if (p.teamId == 0L || (!teamIds.contains(p.teamId) && !isExternalTeam)) {
                        playersWithoutTeam.add(p.name)
                    }
                }
                
                val result = DatabaseValidationResult(
                    teamsWithoutCompleteRoster = teamsWithoutCompleteRoster,
                    playersWithoutForce = playersWithoutForce,
                    playersWithoutTeam = playersWithoutTeam,
                    teamsWithoutStadium = teamsWithoutStadium,
                    teamsWithoutCityOrCountry = teamsWithoutCityOrCountry,
                    teamsWithInvalidShields = teamsWithInvalidShields,
                    checkedAt = System.currentTimeMillis()
                )
                
                withContext(Dispatchers.Main) {
                    _validationResult.value = result
                    if (!silently) {
                        if (repairedCount > 0) {
                            _saveStatus.value = "Corretor Dinâmico: $repairedCount atleta(s) contratado(s) para completar elencos!"
                        } else {
                            _saveStatus.value = "Banco de dados íntegro e verificado!"
                        }
                        // Clear the message after 3 seconds
                        viewModelScope.launch(Dispatchers.Main) {
                            delay(3000)
                            if (_saveStatus.value != null && (_saveStatus.value!!.startsWith("Banco de dados") || _saveStatus.value!!.startsWith("Corretor Dinâmico"))) {
                                _saveStatus.value = null
                            }
                        }
                    }
                }
            } catch (_: Exception) {
            }
        }
    }

    init {
        loadWatchlist()
        val prefs = application.getSharedPreferences("brasfut_retro_saves", android.content.Context.MODE_PRIVATE)
        _autoSaveEnabled.value = prefs.getBoolean("autosave_enabled", true)
        _infiniteStaminaEnabled.value = prefs.getBoolean("infinite_stamina_enabled", false)
        _autoLineupEnabled.value = prefs.getBoolean("autolineup_enabled", false)

        // 1. Maintain volatile currentRepo reference
        viewModelScope.launch {
            activeRepositoryFlow.collect {
                currentRepo = it
            }
        }

        // 2. Automatically set selected team and country from save once loaded
        viewModelScope.launch {
            gameSave.collect { save ->
                if (save != null) {
                    if (_selectedTeamId.value == null) {
                        _selectedTeamId.value = save.playerTeamId
                    }
                    // Load team and set selected country to match the loaded save's team
                    withContext(Dispatchers.IO) {
                        try {
                            val currentRepository = currentRepo ?: return@withContext
                            val team = currentRepository.getTeam(save.playerTeamId)
                            if (team != null) {
                                val resolvedCountry = DefaultData.getCountryForTeam(team.name)
                                withContext(Dispatchers.Main) {
                                    if (_selectedCountry.value != resolvedCountry) {
                                        _selectedCountry.value = resolvedCountry
                                    }
                                }
                            }
                            
                            // Self-healing: Clean duplicate players and enforce exactly 11 starters
                            if (!hasSelfHealedThisSave) {
                                hasSelfHealedThisSave = true
                                val allPlayers = currentRepository.allPlayersFlow.first()
                                val duplicatesGrouped = allPlayers.groupBy { Pair(it.teamId, it.name) }
                                val idsToDelete = mutableListOf<Long>()
                                for ((key, group) in duplicatesGrouped) {
                                    if (group.size > 1) {
                                        // Keep the first, delete others
                                        val toDelete = group.drop(1).map { it.id }
                                        idsToDelete.addAll(toDelete)
                                    }
                                }
                                if (idsToDelete.isNotEmpty()) {
                                    for (id in idsToDelete) {
                                        currentRepository.deletePlayer(id)
                                    }
                                }
                                
                                val teams = currentRepository.getAllTeams()
                                for (t in teams) {
                                    if (t.isPlayerControlled) continue
                                    val roster = currentRepository.getPlayersByTeam(t.id)
                                    val startersCount = roster.count { it.isStarter }
                                    if (startersCount != 11 && roster.isNotEmpty()) {
                                        val goly = roster.filter { it.position == "GOL" }.maxByOrNull { it.force }
                                        val remaining = roster.filter { it != goly }
                                        val bestOutfield = remaining.sortedByDescending { it.force }.take(10)
                                        
                                        val updatedPlayers = roster.map { p ->
                                            val shouldBeStarter = p == goly || bestOutfield.contains(p)
                                            p.copy(isStarter = shouldBeStarter)
                                        }
                                        currentRepository.updatePlayers(updatedPlayers)
                                    }
                                }
                            }
                        } catch (_: Exception) {
                        }
                    }
                } else {
                    hasSelfHealedThisSave = false
                }
            }
        }

        // 3. Collect gameSave to update SharedPreferences metadata automatically
        viewModelScope.launch {
            gameSave.collect { save ->
                val saveId = _currentSaveId.value
                if (saveId != null && save != null) {
                    val currentRepository = currentRepo
                    if (currentRepository != null) {
                        try {
                            val team = currentRepository.getTeam(save.playerTeamId)
                            updateSlotMetadata(
                                saveId = saveId,
                                coachName = save.coachName,
                                teamName = team?.name ?: "Sem Clube",
                                season = save.currentSeason,
                                week = save.currentWeek,
                                balance = save.bankBalance
                            )
                        } catch (_: Exception) {
                        }
                    }
                }
            }
        }

        // 4. Migrate database from old version to Slot 1 if it exists
        val context = application.applicationContext
        val slot1Exists = prefs.getBoolean("slot_1_exists", false)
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
                } catch (_: Exception) {
                }
            }
        }

        loadSaveSlots()
    }

    fun loadSaveSlots() {
        val prefs = getApplication<Application>().getSharedPreferences("brasfut_retro_saves", android.content.Context.MODE_PRIVATE)
        val list = (1..5).map { i ->
            val id = i.toString()
            val exists = prefs.getBoolean("slot_${id}_exists", false)
            if (exists) {
                SaveSlot(
                    id = id,
                    exists = true,
                    coachName = prefs.getString("slot_${id}_coach_name", "") ?: "",
                    teamName = prefs.getString("slot_${id}_team_name", "") ?: "",
                    season = prefs.getInt("slot_${id}_season", 2026),
                    week = prefs.getInt("slot_${id}_week", 1),
                    balance = prefs.getLong("slot_${id}_balance", 0L)
                )
            } else {
                SaveSlot(id = id, exists = false)
            }
        }
        saveSlots.value = list
    }

    fun updateSlotMetadata(
        saveId: String,
        coachName: String,
        teamName: String,
        season: Int,
        week: Int,
        balance: Long
    ) {
        val prefs = getApplication<Application>().getSharedPreferences("brasfut_retro_saves", android.content.Context.MODE_PRIVATE)
        prefs.edit()
            .putBoolean("slot_${saveId}_exists", true)
            .putString("slot_${saveId}_coach_name", coachName)
            .putString("slot_${saveId}_team_name", teamName)
            .putInt("slot_${saveId}_season", season)
            .putInt("slot_${saveId}_week", week)
            .putLong("slot_${saveId}_balance", balance)
            .apply()
        loadSaveSlots()
    }

    fun removeSlotMetadata(saveId: String) {
        val prefs = getApplication<Application>().getSharedPreferences("brasfut_retro_saves", android.content.Context.MODE_PRIVATE)
        prefs.edit()
            .remove("slot_${saveId}_exists")
            .remove("slot_${saveId}_coach_name")
            .remove("slot_${saveId}_team_name")
            .remove("slot_${saveId}_season")
            .remove("slot_${saveId}_week")
            .remove("slot_${saveId}_balance")
            .apply()
        loadSaveSlots()
    }

    internal suspend fun seedAllDefaultTeams() {
        val existingTeams = repo.getAllTeams()
        val existingGlobalIds = existingTeams.map { it.id }.toSet()
        val newTeamsToSeed = mutableListOf<Team>()
        val newPlayersToSeed = mutableListOf<Player>()
        val activeCountry = _selectedCountry.value

        for (countryKey in GlobalFootballSystem.keys) {
            val templates = DefaultData.getTeamsForCountry(countryKey)
            for (t in templates) {
                val globalId = GlobalFootballSystem.getGlobalId(countryKey, t.name)
                if (!existingGlobalIds.contains(globalId)) {
                    val team = Team(
                        id = globalId,
                        name = t.name,
                        city = t.city,
                        state = t.state,
                        country = countryKey,
                        division = t.division,
                        rating = t.rating,
                        stadiumName = t.stadium,
                        logoUrl = DefaultData.getLogoForTeam(t.name, countryKey),
                        isPlayerControlled = false
                    )
                    newTeamsToSeed.add(team)
                }
            }
        }
        if (newTeamsToSeed.isNotEmpty()) {
            repo.saveTeams(newTeamsToSeed)
        }

        // Ensure rosters exist for teams in active country
        val allPlayers = repo.getAllPlayers()
        val activeTeams = repo.getAllTeams().filter { it.country == activeCountry }
        for (team in activeTeams) {
            val hasPlayers = allPlayers.any { it.teamId == team.id }
            if (!hasPlayers) {
                val roster = DefaultData.generateRosterForTeam(team.id, team.rating, team.name, activeCountry)
                newPlayersToSeed.addAll(roster)
            }
        }
        if (newPlayersToSeed.isNotEmpty()) {
            repo.savePlayers(newPlayersToSeed)
        }
    }

    fun selectSaveSlot(saveId: String) {
        currentRepo = null
        _currentSaveId.value = saveId
        viewModelScope.launch(Dispatchers.IO) {
            // Wait for activeRepositoryFlow to emit and currentRepo to be set
            while (currentRepo == null) {
                delay(10)
            }
            // Seed default teams for all countries if database is empty or missing countries
            seedAllDefaultTeams()

            val teams = repo.getAllTeams()
            val save = repo.getGameSave()
            if (save != null) {
                val targetTeam = repo.getTeam(save.playerTeamId)
                if (targetTeam != null) {
                    val resolvedCountry = DefaultData.getCountryForTeam(targetTeam.name)
                    withContext(Dispatchers.Main) {
                        _selectedCountry.value = resolvedCountry
                    }
                }
            } else {
                withContext(Dispatchers.Main) {
                    _selectedCountry.value = "Brasil"
                }
            }
            // Always run robust roster repair to guarantee complete rosters for all clubs
            repairRostersIfNecessary()

            // Auto-heal missing season fixtures
            if (save != null) {
                val seasonFixtures = repo.getAllFixtures().filter { it.season == save.currentSeason }
                if (seasonFixtures.isEmpty() && teams.isNotEmpty()) {
                    val newFixtures = generateFixturesForSeason(save.currentSeason, teams, save.playerTeamId)
                    repo.saveFixtures(newFixtures)
                }
            }
        }
    }

    fun repairRostersIfNecessary() {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val teams = repo.getAllTeams()
                val allPlayersList = repo.getAllPlayers()
                val playersByTeam = allPlayersList.groupBy { it.teamId }

                val newPlayersToSave = mutableListOf<Player>()
                val updatedPlayersToSave = mutableListOf<Player>()

                for (t in teams) {
                    val roster = playersByTeam[t.id] ?: emptyList()
                    if (roster.size < 25) {
                        if (roster.isEmpty()) {
                            val fullRoster = DefaultData.generateRosterForTeam(t.id, t.rating, t.name, t.country)
                            newPlayersToSave.addAll(fullRoster)
                        } else {
                            val neededCount = 25 - roster.size
                            if (neededCount > 0) {
                                val allRequiredPositions = listOf(
                                    "GOL", "GOL", "GOL",
                                    "ZAG", "ZAG", "ZAG", "ZAG", "ZAG",
                                    "LAT", "LAT", "LAT", "LAT",
                                    "VOL", "VOL", "VOL", "VOL", "VOL",
                                    "MEI", "MEI", "MEI", "MEI",
                                    "ATA", "ATA", "ATA", "ATA"
                                )
                                val missingPositions = mutableListOf<String>()
                                val currentPosCount = roster.groupingBy { it.position }.eachCount().toMutableMap()
                                val requiredPosCount = allRequiredPositions.groupingBy { it }.eachCount()
                                for ((pos, reqCount) in requiredPosCount) {
                                    val currCount = currentPosCount[pos] ?: 0
                                    if (currCount < reqCount) {
                                        repeat(reqCount - currCount) {
                                            missingPositions.add(pos)
                                        }
                                    }
                                }
                                while (missingPositions.size < neededCount) {
                                    missingPositions.add(listOf("GOL", "ZAG", "LAT", "VOL", "MEI", "ATA").random())
                                }

                                val country = t.country
                                val countryData = DefaultData.countriesMap[country] ?: DefaultData.countriesMap["Brasil"]!!
                                val firstNames = countryData.firstNames
                                val lastNames = countryData.lastNames
                                val rand = Random(t.id + t.rating * 31L + roster.size)

                                for (pos in missingPositions.take(neededCount)) {
                                    val firstName = firstNames[rand.nextInt(firstNames.size)]
                                    val lastName = lastNames[rand.nextInt(lastNames.size)]
                                    val name = "$firstName $lastName"
                                    var force = t.rating + rand.nextInt(-5, 6)
                                    force = force.coerceIn(15, 95)

                                    val age = when (rand.nextDouble()) {
                                        in 0.0..0.2 -> rand.nextInt(17, 21)
                                        in 0.2..0.7 -> rand.nextInt(21, 29)
                                        else -> rand.nextInt(29, 36)
                                    }

                                    val contractWeeks = rand.nextInt(26, 156)

                                    val dummyPlayer = Player(
                                        teamId = t.id,
                                        name = name,
                                        age = age,
                                        nationality = country,
                                        position = pos,
                                        force = force,
                                        energy = 100,
                                        moral = rand.nextInt(75, 95),
                                        salary = 0L,
                                        contractDurationWeeks = contractWeeks,
                                        isStarter = false
                                    )

                                    newPlayersToSave.add(dummyPlayer.copy(salary = dummyPlayer.calculateSalary(t.rating.toDouble())))
                                }
                            }
                        }
                    }
                }

                // Auto-repair starters if starter count is not exactly 11 for any team
                for (t in teams) {
                    if (t.isPlayerControlled) continue
                    val roster = (playersByTeam[t.id] ?: emptyList()) + newPlayersToSave.filter { it.teamId == t.id }
                    val startersCount = roster.count { it.isStarter }
                    if (startersCount != 11 && roster.isNotEmpty()) {
                        val goly = roster.filter { it.position == "GOL" }.maxByOrNull { it.force }
                        val remaining = roster.filter { it != goly }
                        val bestOutfield = remaining.sortedByDescending { it.force }.take(10)

                        for (p in roster) {
                            val shouldBeStarter = p == goly || bestOutfield.contains(p)
                            if (p.isStarter != shouldBeStarter && p.id > 0) {
                                updatedPlayersToSave.add(p.copy(isStarter = shouldBeStarter))
                            }
                        }
                    }
                }

                // Write all repairs in a single transaction
                repo.withTransaction {
                    if (newPlayersToSave.isNotEmpty()) {
                        repo.savePlayers(newPlayersToSave)
                    }
                    if (updatedPlayersToSave.isNotEmpty()) {
                        repo.updatePlayers(updatedPlayersToSave)
                    }

                    val save = repo.getGameSave()
                    if (save != null) {
                        val playerSelectedTeam = teams.find { it.id == save.playerTeamId }
                        if (playerSelectedTeam != null) {
                            val correctCapacity = DefaultData.getStadiumCapacityForTeam(playerSelectedTeam.name, playerSelectedTeam.rating)
                            if (save.stadiumCapacity != correctCapacity && (save.stadiumCapacity < 30000 && correctCapacity > 35000)) {
                                val updatedSave = save.copy(stadiumCapacity = correctCapacity)
                                repo.saveGameSave(updatedSave)
                            }
                        }
                    }
                }
            } catch (_: Exception) {
            }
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
        _currentSaveId.value = null
        _selectedTeamId.value = null
        _matchState.value = MatchState.IDLE
    }

    fun deleteSaveSlot(saveId: String) {
        removeSlotMetadata(saveId)
        viewModelScope.launch(Dispatchers.IO) {
            val dbName = if (saveId == "1") "brasfut_retro_database" else "brasfut_retro_database_$saveId"
            getApplication<Application>().deleteDatabase(dbName)
        }
    }

    fun restartCurrentSeason() {
        viewModelScope.launch(Dispatchers.IO) {
            val save = repo.getGameSave() ?: return@launch
            
            // 1. Reset week to 1
            val updatedSave = save.copy(currentWeek = 1, isGameOver = false)
            repo.saveGameSave(updatedSave)
            
            // 2. Clear and regenerate all fixtures for the current season
            repo.deleteFixtures()
            
            val currentTeams = repo.getAllTeams()
            val allGeneratedFixtures = generateFixturesForSeason(save.currentSeason, currentTeams, save.playerTeamId)
            repo.saveFixtures(allGeneratedFixtures)
            
            // 3. Reset player stats (energy to 100, cards to 0, injuries/suspensions to 0, goals in season to 0)
            val allPlayers = repo.allPlayersFlow.first()
            val resetPlayers = allPlayers.map { p ->
                p.copy(
                    energy = 100,
                    moral = 75,
                    injuryWeeksRemaining = 0,
                    suspensionWeeksRemaining = 0,
                    yellowCardsAccumulated = 0,
                    careerGoals = 0
                )
            }
            repo.updatePlayers(resetPlayers)
            
            // 4. Delete coach offers
            repo.deleteOffers()
        }
    }

    fun selectCountry(country: String) {
        _selectedCountry.value = country
        viewModelScope.launch(Dispatchers.IO) {
            repo.deleteSave()
            repo.deleteFixtures()
            repo.deleteOffers()
            _selectedTeamId.value = null

            seedAllDefaultTeams()
        }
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
        return try {
            val countryInfo = DefaultData.getCountryInfo(country)
            val positions = listOf("GOL", "ZAG", "LAT", "VOL", "MEI", "ATA")
            
            val p1Name = "${countryInfo.firstNames.random()} ${countryInfo.lastNames.random()}"
            val p1Pos = positions.random()
            val p1Age = Random.nextInt(15, 17)
            val p1Force = Random.nextInt(38, 48)
            val p1Pot = Random.nextInt(68, 78)
            
            val p2Name = "${countryInfo.firstNames.random()} ${countryInfo.lastNames.random()}"
            val p2Pos = positions.random()
            val p2Age = Random.nextInt(15, 17)
            val p2Force = Random.nextInt(40, 50)
            val p2Pot = Random.nextInt(72, 82)
            
            "$p1Name;$p1Age;$p1Pos;$p1Force;$p1Pot|$p2Name;$p2Age;$p2Pos;$p2Force;$p2Pot"
        } catch (e: Exception) {
            "Bruno Mendes;15;ZAG;40;75|Rodrigo Silva;16;ATA;44;82"
        }
    }

    private suspend fun performStartNewGameInternal(coachName: String, teamId: Long) {
        val activeCountry = _selectedCountry.value

        repo.withTransaction {
            // 1. Reset old save data & fixtures
            repo.deleteSave()
            repo.deletePlayers()
            repo.deleteFixtures()
            repo.deleteOffers()
            repo.deleteOrders()
            repo.deleteTransactions()

            // 2. Fetch or seed default teams across all countries
            var dbTeams = repo.getAllTeams()
            if (dbTeams.isEmpty() || dbTeams.size < 100) {
                val newTeamsToSeed = mutableListOf<Team>()
                for (countryKey in GlobalFootballSystem.keys) {
                    val templates = DefaultData.getTeamsForCountry(countryKey)
                    for (t in templates) {
                        val globalId = GlobalFootballSystem.getGlobalId(countryKey, t.name)
                        newTeamsToSeed.add(
                            Team(
                                id = globalId,
                                name = t.name,
                                city = t.city,
                                state = t.state,
                                country = countryKey,
                                division = t.division,
                                rating = t.rating,
                                stadiumName = t.stadium,
                                logoUrl = DefaultData.getLogoForTeam(t.name, countryKey),
                                isPlayerControlled = (globalId == teamId)
                            )
                        )
                    }
                }
                repo.saveTeams(newTeamsToSeed)
                dbTeams = repo.getAllTeams()
            } else {
                val finalTeams = dbTeams.map { t ->
                    t.copy(isPlayerControlled = (t.id == teamId))
                }
                repo.saveTeams(finalTeams)
                dbTeams = finalTeams
            }

            // 3. Generate fresh, procedurally aligned players for active country clubs
            val allPlayersToSave = mutableListOf<Player>()
            for (t in dbTeams) {
                if (t.country == activeCountry || t.id == teamId) {
                    val roster = DefaultData.generateRosterForTeam(t.id, t.rating, t.name, t.country)
                    allPlayersToSave.addAll(roster)
                }
            }
            repo.savePlayers(allPlayersToSave)

            // 4. Generate Fixtures!
            val season = 2026
            val allGeneratedFixtures = generateFixturesForSeason(season, dbTeams, teamId)
            repo.saveFixtures(allGeneratedFixtures)

            // 5. Create GameSave metadata POR ÚLTIMO (navega na UI/emite somente quando tudo estiver pronto)
            val playerSelectedTeam = dbTeams.find { it.id == teamId }
            val initialAcademyProspects = generateInitialProspects(activeCountry)
            val initialSocioTorcedores = (playerSelectedTeam?.rating ?: 50) * 400

            val initBal = getInitialBalanceForTeam(playerSelectedTeam?.rating ?: 50, playerSelectedTeam?.division ?: 1)
            val initSponsWeekly = getAnnualSponsorForTeam(playerSelectedTeam?.name ?: "", playerSelectedTeam?.rating ?: 50, playerSelectedTeam?.division ?: 1) / 10

            val save = GameSave(
                coachName = coachName,
                coachReputation = 30,
                currentWeek = 1,
                currentSeason = season,
                playerTeamId = teamId,
                bankBalance = initBal,
                stadiumCapacity = DefaultData.getStadiumCapacityForTeam(playerSelectedTeam?.name ?: "", playerSelectedTeam?.rating ?: 50),
                ticketPrice = 20.0,
                sponsorWeekly = initSponsWeekly,
                academyProspects = initialAcademyProspects,
                socioTorcedoresCount = initialSocioTorcedores
            )
            repo.saveGameSave(save)
        }

        _selectedTeamId.value = teamId
    }

    /**
     * Initializes a brand-new save game, pre-populating standard clubs and players,
     * and setting up all division fixtures, Cup, and State Cup schedules.
     */
    fun startNewGame(coachName: String, teamId: Long) {
        if (isStartingNewGame.value) return
        isStartingNewGame.value = true
        viewModelScope.launch(Dispatchers.IO) {
            try {
                simulationMutex.withLock {
                    performStartNewGameInternal(coachName, teamId)
                }
            } catch (e: Exception) {
                e.printStackTrace()
            } finally {
                isStartingNewGame.value = false
            }
        }
    }
}
