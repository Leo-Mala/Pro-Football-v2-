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
    // MULTI-SAVE SUPPORT
    private val _currentSaveId = MutableStateFlow<String?>(null)
    val currentSaveId = _currentSaveId.asStateFlow()

    private val _toastMessage = MutableSharedFlow<String>(extraBufferCapacity = 1)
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
    private val activeRepositoryFlow: Flow<GameRepository?> = _currentSaveId.map { saveId ->
        if (saveId == null) {
            null
        } else {
            val dbName = if (saveId == "1") "brasfut_retro_database" else "brasfut_retro_database_$saveId"
            val dbInstance = AppDatabase.getDatabaseWithName(application, dbName)
            GameRepository(dbInstance)
        }
    }.shareIn(viewModelScope, SharingStarted.Eagerly, replay = 1)

    @Volatile
    private var currentRepo: GameRepository? = null

    // Helper property for non-reactive repository accesses safely fallback if no save loaded
    private val repo: GameRepository
        get() = currentRepo ?: GameRepository(AppDatabase.getDatabase(getApplication()))

    // Flow states
    val gameSave: StateFlow<GameSave?> = activeRepositoryFlow.flatMapLatest { r ->
        r?.gameSaveFlow ?: flowOf(null)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val allTeams: StateFlow<List<Team>> = activeRepositoryFlow.flatMapLatest { r ->
        r?.allTeamsFlow ?: flowOf(emptyList())
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Evita manter Flow ativo escutando getAllPlayersFlow() (18.000+ jogadores) para impedir re-queries pesadas no Room.
    val allPlayers: StateFlow<List<Player>> = activeRepositoryFlow.flatMapLatest {
        flowOf(emptyList<Player>())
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
    private val _selectedTeamId = MutableStateFlow<Long?>(null)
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

    // Match Engine UI states
    private val _matchState = MutableStateFlow(MatchState.IDLE)
    val matchState: StateFlow<MatchState> = _matchState.asStateFlow()

    private val _matchMinute = MutableStateFlow(0)
    val matchMinute: StateFlow<Int> = _matchMinute.asStateFlow()

    private val _matchHomeScore = MutableStateFlow(0)
    val matchHomeScore: StateFlow<Int> = _matchHomeScore.asStateFlow()

    private val _matchAwayScore = MutableStateFlow(0)
    val matchAwayScore: StateFlow<Int> = _matchAwayScore.asStateFlow()

    private val _matchEvents = MutableStateFlow<List<GameEngine.MatchEventDetail>>(emptyList())
    val matchEvents: StateFlow<List<GameEngine.MatchEventDetail>> = _matchEvents.asStateFlow()

    // Temporary storage for live match details
    var liveMatchFixture: Fixture? = null
    var liveMatchHomeTeam: Team? = null
    var liveMatchAwayTeam: Team? = null
    var liveMatchHomePlayers: List<Player> = emptyList()
    var liveMatchAwayPlayers: List<Player> = emptyList()
    private var currentMatchEvents: List<GameEngine.MatchEventDetail> = emptyList()
    private var liveMatchJob: kotlinx.coroutines.Job? = null
    private var hasSelfHealedThisSave = false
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
    private val _monthlyEvolutionSummary = MutableStateFlow<List<PlayerEvolutionResult>?>(null)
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

    private val _gameSpeed = mutableStateOf(1)
    val gameSpeed: State<Int> = _gameSpeed
    fun setGameSpeed(speed: Int) { _gameSpeed.value = speed.coerceIn(1, 3) }

    private val _isSyncing = mutableStateOf(false)
    val isSyncing: State<Boolean> = _isSyncing

    private val _syncProgress = mutableStateOf<String?>(null)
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

    private suspend fun performSyncLeague(standardLeagueName: String, teamsWithRealPlayers: MutableSet<Long> = mutableSetOf()): Boolean {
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

    private suspend fun populateMissingTeams(teamsWithRealPlayers: Set<Long> = emptySet()) {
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

    private fun makeApiCall(urlString: String): String? {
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

    private fun triggerTacticalFeedback(message: String) {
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
            "Tempo Real" -> 2000L
            "1.5x" -> 1333L
            "2x" -> 1000L
            else -> 2000L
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
    }

    // Watchlist StateFlow
    private val _watchlist = MutableStateFlow<Set<Long>>(emptySet())
    val watchlist: StateFlow<Set<Long>> = _watchlist.asStateFlow()

    private fun loadWatchlist() {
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
    private val _transferSearchPos = MutableStateFlow("TODOS")
    val transferSearchPos: StateFlow<String> = _transferSearchPos.asStateFlow()

    private val _transferSearchMinForce = MutableStateFlow(40)
    val transferSearchMinForce: StateFlow<Int> = _transferSearchMinForce.asStateFlow()

    private val _transferSearchMaxAge = MutableStateFlow(40)
    val transferSearchMaxAge: StateFlow<Int> = _transferSearchMaxAge.asStateFlow()

    private val _transferSearchMaxPrice = MutableStateFlow(500000000L)
    val transferSearchMaxPrice: StateFlow<Long> = _transferSearchMaxPrice.asStateFlow()

    private val _transferSearchSortBy = MutableStateFlow("FORCA_DESC")
    val transferSearchSortBy: StateFlow<String> = _transferSearchSortBy.asStateFlow()

    // State for transfer offers received for the player's squad
    private val _incomingOffers = MutableStateFlow<List<IncomingOffer>>(emptyList())
    val incomingOffers: StateFlow<List<IncomingOffer>> = _incomingOffers.asStateFlow()

    private val _selectedCountry = MutableStateFlow("Brasil")
    val selectedCountry: StateFlow<String> = _selectedCountry.asStateFlow()

    // Autosave config State
    private val _autoSaveEnabled = MutableStateFlow(true)
    val autoSaveEnabled: StateFlow<Boolean> = _autoSaveEnabled.asStateFlow()

    // Infinite stamina cheat/setting State
    private val _infiniteStaminaEnabled = MutableStateFlow(false)
    val infiniteStaminaEnabled: StateFlow<Boolean> = _infiniteStaminaEnabled.asStateFlow()

    // Auto lineup setting State
    private val _autoLineupEnabled = MutableStateFlow(false)
    val autoLineupEnabled: StateFlow<Boolean> = _autoLineupEnabled.asStateFlow()

    // Season simulation States
    private val _isSimulatingSeason = MutableStateFlow(false)
    val isSimulatingSeason: StateFlow<Boolean> = _isSimulatingSeason.asStateFlow()

    private val _simulationCurrentWeek = MutableStateFlow(0)
    val simulationCurrentWeek: StateFlow<Int> = _simulationCurrentWeek.asStateFlow()

    private val _simulationCompetitionName = MutableStateFlow("")
    val simulationCompetitionName: StateFlow<String> = _simulationCompetitionName.asStateFlow()

    private val _simulationMatchInfo = MutableStateFlow("")
    val simulationMatchInfo: StateFlow<String> = _simulationMatchInfo.asStateFlow()

    private val _simulationLogs = MutableStateFlow<List<String>>(emptyList())
    val simulationLogs: StateFlow<List<String>> = _simulationLogs.asStateFlow()

    val dashboardUiState: StateFlow<DashboardUiState> = combine(
        gameSave,
        playerTeam,
        playerNextFixture,
        playerRoster,
        _isSimulatingSeason,
        _simulationCurrentWeek,
        _simulationCompetitionName,
        _simulationMatchInfo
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

        DashboardUiState(
            save = save,
            playerTeam = team,
            nextFixture = nextFix,
            squadPlayers = roster,
            isSimulating = isSim,
            simulationWeek = simWeek,
            simulationCompName = simComp,
            simulationMatchInfo = simMatch
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DashboardUiState())

    // Save status discrete feedback message
    private val _saveStatus = MutableStateFlow<String?>(null)
    val saveStatus: StateFlow<String?> = _saveStatus.asStateFlow()

    // Database validation state
    private val _validationResult = MutableStateFlow<DatabaseValidationResult?>(null)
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

    private fun getFormationRoles(formation: String): List<String> {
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

    private suspend fun simulateSingleUserFixture(userFixture: Fixture, save: GameSave): Fixture {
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

    private suspend fun cleanupDuplicateUnplayedFixtures(season: Int) {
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

    suspend fun simulateOneWeek() {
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

    fun startSeasonSimulation() {
        if (_isSimulatingSeason.value) return
        _isSimulatingSeason.value = true
        _simulationLogs.value = emptyList()
        _simulationCompetitionName.value = "Iniciando simulação..."
        _simulationMatchInfo.value = "Processando rodada..."
        gameSave.value?.let { _simulationCurrentWeek.value = it.currentWeek }
        
        viewModelScope.launch(Dispatchers.IO) {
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
                            val logItem = "Semana $currentWeekNum | $compName: $resText"
                            _simulationLogs.value = (listOf(logItem) + _simulationLogs.value).take(25)
                            
                            delay(3000)
                        }
                    } else {
                        _simulationCompetitionName.value = "Sem Jogo / Descanso"
                        _simulationMatchInfo.value = "Seu clube esteve de folga."
                        val logItem = "Semana $currentWeekNum | Descanso: Seu clube esteve de folga."
                        _simulationLogs.value = (listOf(logItem) + _simulationLogs.value).take(25)
                        delay(3000)
                    }
                    
                    if (!_isSimulatingSeason.value) break
                    
                    simulateCpuMatchesForCurrentWeek()
                    processWeekEndEconomicAndEvolution()
                    
                    val updatedSave = repo.getGameSave() ?: break
                    if (updatedSave.currentWeek == 1 && currentWeekNum > 40) {
                        _simulationLogs.value = listOf("Temporada finalizada com sucesso! 🎉") + _simulationLogs.value
                        delay(2000)
                        _isSimulatingSeason.value = false
                        break
                    }
                }
            } catch (e: Exception) {
                android.util.Log.e("GameViewModel", "Erro durante a simulação de temporada", e)
                _simulationLogs.value = listOf("Erro na simulação: ${e.localizedMessage ?: "Erro desconhecido"}") + _simulationLogs.value
            } finally {
                _isSimulatingSeason.value = false
                if (_autoSaveEnabled.value) {
                    saveGame(manual = false)
                }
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

    fun saveGame(manual: Boolean, onComplete: (() -> Unit)? = null) {
        viewModelScope.launch(Dispatchers.IO) {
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

    private suspend fun seedAllDefaultTeams() {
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
                    if (countryKey == activeCountry) {
                        val roster = DefaultData.generateRosterForTeam(globalId, t.rating, t.name, countryKey)
                        newPlayersToSeed.addAll(roster)
                    }
                }
            }
        }
        if (newTeamsToSeed.isNotEmpty()) {
            repo.saveTeams(newTeamsToSeed)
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
            val targetTeam = if (save != null) repo.getTeam(save.playerTeamId) else teams.firstOrNull()
            if (targetTeam != null) {
                val resolvedCountry = DefaultData.getCountryForTeam(targetTeam.name)
                withContext(Dispatchers.Main) {
                    _selectedCountry.value = resolvedCountry
                }
            }
            // Always run robust roster repair to guarantee complete rosters for all clubs
            repairRostersIfNecessary()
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
                repo.runInTransaction {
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

    /**
     * Initializes a brand-new save game, pre-populating standard clubs and players,
     * and setting up all division fixtures, Cup, and State Cup schedules.
     */
    fun startNewGame(coachName: String, teamId: Long) {
        if (isStartingNewGame.value) return
        isStartingNewGame.value = true
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val activeCountry = _selectedCountry.value

                repo.runInTransaction {
                    // 1. Reset old save data
                    repo.deleteSave()
                    repo.deletePlayers()
                    repo.deleteFixtures()
                    repo.deleteOffers()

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

                    // 5. Create GameSave metadata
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
            } catch (e: Exception) {
                e.printStackTrace()
            } finally {
                isStartingNewGame.value = false
            }
        }
    }

    fun getExternalTeamsForContinental(activeCountry: String, count: Int, startRank: Int): List<Long> {
        val externalKeys = GlobalFootballSystem.keys.filter { it != activeCountry }
        val allExternal = mutableListOf<Pair<Long, Int>>() // Pair(globalId, rating)
        for (country in externalKeys) {
            val teams = DefaultData.countriesMap[country]?.teams ?: continue
            for (t in teams) {
                val globalId = GlobalFootballSystem.getGlobalId(country, t.name)
                allExternal.add(Pair(globalId, t.rating))
            }
        }
        val sorted = allExternal.sortedByDescending { it.second }
        return sorted.drop(startRank).take(count).map { it.first }
    }

    fun getSameConfederationExternalTeam(activeCountry: String): Long? {
        val conf = GlobalFootballSystem.countries.find { it.name == activeCountry }?.confederation ?: "CONMEBOL"
        val sameConfCountries = GlobalFootballSystem.countries
            .filter { it.confederation == conf && it.name != activeCountry }
            .map { it.name }

        val candidates = mutableListOf<Pair<Long, Int>>()
        for (country in sameConfCountries) {
            val teams = DefaultData.countriesMap[country]?.teams ?: continue
            for (t in teams) {
                val globalId = GlobalFootballSystem.getGlobalId(country, t.name)
                candidates.add(Pair(globalId, t.rating))
            }
        }
        return candidates.maxByOrNull { it.second }?.first
    }

    fun getOtherConfederationTeams(activeCountry: String, count: Int): List<Long> {
        val conf = GlobalFootballSystem.countries.find { it.name == activeCountry }?.confederation ?: "CONMEBOL"
        val otherConfCountries = GlobalFootballSystem.countries
            .filter { it.confederation != conf }
            .map { it.name }

        val candidates = mutableListOf<Pair<Long, Int>>()
        for (country in otherConfCountries) {
            val teams = DefaultData.countriesMap[country]?.teams ?: continue
            for (t in teams) {
                val globalId = GlobalFootballSystem.getGlobalId(country, t.name)
                candidates.add(Pair(globalId, t.rating))
            }
        }
        return candidates.sortedByDescending { it.second }.take(count).map { it.first }
    }

    private suspend fun generateFixturesForSeason(season: Int, currentTeams: List<Team>, playerTeamId: Long): List<Fixture> {
        val allGeneratedFixtures = mutableListOf<Fixture>()
        val activeCountry = _selectedCountry.value
        val countryTeams = currentTeams.filter { it.country == activeCountry }

        if (activeCountry == "Brasil") {
            // BRAZIL 2026 CALENDAR IMPLEMENTATION!
            val sortedA = countryTeams.filter { it.division == 1 }.sortedByDescending { it.rating }
            val topSerieATeamId = sortedA.getOrNull(0)?.id ?: 1L

            // 1. Série A & Série B (Weeks 1 to 38, double round-robin)
            val serieATeams = countryTeams.filter { it.division == 1 }.map { it.id }
            if (serieATeams.size >= 2) {
                allGeneratedFixtures.addAll(
                    GameEngine.generateRoundRobin(
                        teamIds = serieATeams,
                        season = season,
                        startWeek = 1,
                        competitionType = "SERIE_A",
                        doubleRound = true
                    )
                )
            }
            val serieBTeams = countryTeams.filter { it.division == 2 }.map { it.id }
            if (serieBTeams.size >= 2) {
                allGeneratedFixtures.addAll(
                    GameEngine.generateRoundRobin(
                        teamIds = serieBTeams,
                        season = season,
                        startWeek = 1,
                        competitionType = "SERIE_B",
                        doubleRound = true
                    )
                )
            }

            // 2. Série C Phase 1 (Weeks 1 to 19, single round-robin)
            val serieCTeams = countryTeams.filter { it.division == 3 }.map { it.id }
            if (serieCTeams.size >= 2) {
                allGeneratedFixtures.addAll(
                    GameEngine.generateRoundRobin(
                        teamIds = serieCTeams,
                        season = season,
                        startWeek = 1,
                        competitionType = "SERIE_C",
                        doubleRound = false
                    )
                )
            }

            // 3. Série D Phase 1 (Weeks 1 to 10, double round-robin)
            val serieDTeams = countryTeams.filter { it.division == 4 }
            val sortedDTeams = serieDTeams.sortedBy { it.id }.map { it.id }
            for (g in 0 until 16) {
                val groupStart = g * 6
                val groupEnd = (g + 1) * 6
                if (groupEnd <= sortedDTeams.size) {
                    val groupTeamIds = sortedDTeams.subList(groupStart, groupEnd)
                    allGeneratedFixtures.addAll(
                        GameEngine.generateRoundRobin(
                            teamIds = groupTeamIds,
                            season = season,
                            startWeek = 1,
                            competitionType = "SERIE_D",
                            doubleRound = true
                        )
                    )
                }
            }

            // 4. Copa do Brasil Phase 1 (Week 3, 14 matches)
            val copaNames = DefaultData.copaDoBrasilParticipants
            val copaTeams = countryTeams.filter { it.name in copaNames }.sortedByDescending { it.rating }
            val phase1Teams = copaTeams.takeLast(28).map { it.id }.shuffled()
            allGeneratedFixtures.addAll(
                generateKnockoutFixtures(phase1Teams, season, 3, "COPA")
            )

            // 5. CONMEBOL Competitions (Copa Libertadores & Copa Sudamericana)
            generateConmebolGroupStage(season, currentTeams, allGeneratedFixtures)

            // 6. WORLD_CUP (FIFA Club World Cup) (Weeks 41 and 42)
            if (sortedA.isNotEmpty()) {
                val otherConfOpponents = getOtherConfederationTeams("Brasil", 3)
                val wcTeams = listOf(
                    topSerieATeamId,
                    otherConfOpponents.getOrNull(0) ?: 82L,
                    otherConfOpponents.getOrNull(1) ?: 83L,
                    otherConfOpponents.getOrNull(2) ?: 84L
                )
                allGeneratedFixtures.addAll(
                    generateKnockoutFixtures(wcTeams.shuffled(), season, 41, "WORLD_CUP")
                )
            }

        } else {
            // STANDARD / DEFAULT CALENDAR FOR OTHER COUNTRIES
            val sortedA = countryTeams.filter { it.division == 1 }.sortedByDescending { it.rating }
            val topSerieATeamId = sortedA.getOrNull(0)?.id ?: 1L

            val totalTeamsCount = countryTeams.size
            val cupSize = if (totalTeamsCount >= 32) 32 else if (totalTeamsCount >= 16) 16 else if (totalTeamsCount >= 8) 8 else if (totalTeamsCount >= 4) 4 else 0
            val cupTeamIds = if (cupSize >= 4) countryTeams.sortedByDescending { it.rating }.take(cupSize).map { it.id }.shuffled() else emptyList()
            val numCupWeeks = when (cupSize) {
                32 -> 5
                16 -> 4
                8 -> 3
                4 -> 2
                else -> 0
            }
            val numConWeeks = 4
            val numWcWeeks = 2
            val totalKnockoutWeeks = numCupWeeks + numConWeeks + numWcWeeks
            val leagueBudget = 45 - totalKnockoutWeeks

            var maxDivSize = 0
            for (div in 1..4) {
                val divTeamIds = countryTeams.filter { it.division == div }.map { it.id }
                if (divTeamIds.size > maxDivSize) {
                    maxDivSize = divTeamIds.size
                }
            }

            val divWeeksSingle = if (maxDivSize >= 2) {
                if (maxDivSize % 2 == 0) maxDivSize - 1 else maxDivSize
            } else 0
            val divWeeksDouble = divWeeksSingle * 2

            val useDoubleRound = (divWeeksDouble <= leagueBudget)
            val numDivWeeks = if (useDoubleRound) divWeeksDouble else divWeeksSingle

            val estadualSize = if (totalTeamsCount >= 32) 32 else if (totalTeamsCount >= 16) 16 else if (totalTeamsCount >= 8) 8 else 0
            if (estadualSize >= 4) {
                val estadualTeamIds = countryTeams.sortedByDescending { it.rating }.take(estadualSize).map { it.id }.shuffled()
                val estadualFixtures = generateKnockoutFixtures(estadualTeamIds, season, 2, "ESTADUAL")
                allGeneratedFixtures.addAll(estadualFixtures)
            }

            val divStartWeek = 1
            val divEndWeek = divStartWeek + numDivWeeks - 1

            for (div in 1..4) {
                val divTeamIds = countryTeams.filter { it.division == div }.map { it.id }
                if (divTeamIds.size >= 2) {
                    val divFixtures = GameEngine.generateRoundRobin(
                        teamIds = divTeamIds,
                        season = season,
                        startWeek = divStartWeek,
                        competitionType = "SERIE_${if (div==1) "A" else if (div==2) "B" else if (div==3) "C" else "D"}",
                        doubleRound = useDoubleRound
                    ).filter { it.week <= divEndWeek }
                    allGeneratedFixtures.addAll(divFixtures)
                }
            }

            val cupStartWeek = divEndWeek + 1
            val cupEndWeek = cupStartWeek + numCupWeeks - 1

            if (cupTeamIds.size >= 4) {
                val cupFixtures = generateKnockoutFixtures(cupTeamIds, season, cupStartWeek, "COPA")
                allGeneratedFixtures.addAll(cupFixtures)
            }

            val conStartWeek = if (numCupWeeks > 0) cupEndWeek + 1 else divEndWeek + 1
            val conEndWeek = conStartWeek + numConWeeks - 1

            // CONMEBOL / UEFA / Continental Competitions
            generateConmebolGroupStage(season, currentTeams, allGeneratedFixtures)

            val wcStartWeek = conEndWeek + 1

            if (sortedA.isNotEmpty()) {
                val otherConfOpponents = getOtherConfederationTeams(activeCountry, 3)
                val wcTeams = listOf(
                    topSerieATeamId,
                    otherConfOpponents.getOrNull(0) ?: 82L,
                    otherConfOpponents.getOrNull(1) ?: 83L,
                    otherConfOpponents.getOrNull(2) ?: 84L
                )
                val wcFixtures = generateKnockoutFixtures(wcTeams.shuffled(), season, wcStartWeek, "WORLD_CUP")
                allGeneratedFixtures.addAll(wcFixtures)
            }
        }

        return allGeneratedFixtures
    }

    // --- CONMEBOL IMPLEMENTATION START ---

    private suspend fun getSortedTeamIdsForCountry(country: String, season: Int, activeCountry: String): List<Long> {
        if (country == activeCountry) {
            val dbTeams = repo.getAllTeams()
            val previousSeasonFixtures = repo.getAllFixtures().filter { 
                it.season == season - 1 && it.competitionType == "SERIE_A" && it.isPlayed 
            }
            if (previousSeasonFixtures.isNotEmpty()) {
                val div1Teams = dbTeams.filter { it.country == country && it.division == 1 }
                val map = div1Teams.associateWith { StandingRow(it.name) }.toMutableMap()
                for (f in previousSeasonFixtures) {
                    val homeT = div1Teams.find { it.id == f.homeTeamId }
                    val awayT = div1Teams.find { it.id == f.awayTeamId }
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
                        if (hG > aG) {
                            hRow.pts += 3
                            hRow.w += 1
                            aRow.l += 1
                        } else if (aG > hG) {
                            aRow.pts += 3
                            aRow.w += 1
                            hRow.l += 1
                        } else {
                            hRow.pts += 1
                            aRow.pts += 1
                            hRow.d += 1
                            aRow.d += 1
                        }
                    }
                }
                return map.entries.sortedWith(
                    compareByDescending<Map.Entry<Team, StandingRow>> { it.value.pts }
                        .thenByDescending { it.value.w }
                        .thenByDescending { it.value.gf - it.value.ga }
                        .thenByDescending { it.value.gf }
                ).map { it.key.id }
            } else {
                return dbTeams.filter { it.country == country && it.division == 1 }.sortedByDescending { it.rating }.map { it.id }
            }
        } else {
            val teams = DefaultData.countriesMap[country]?.teams ?: emptyList()
            val sortedTeams = teams.sortedByDescending { it.rating }
            return sortedTeams.map { t ->
                GlobalFootballSystem.getGlobalId(country, t.name)
            }
        }
    }

    private suspend fun allocateContinentalSlots(season: Int, activeCountry: String): Pair<List<Long>, List<Long>> {
        val conf = GlobalFootballSystem.countries.find { it.name == activeCountry }?.confederation ?: "CONMEBOL"
        val confCountries = GlobalFootballSystem.countries
            .filter { it.confederation == conf }
            .map { it.name }

        val tier1List = mutableListOf<Long>()
        val tier2List = mutableListOf<Long>()

        val topPowerhouses = listOf(
            "Inglaterra", "Espanha", "Itália", "Alemanha", "França",
            "Brasil", "Argentina", "México", "Japão", "Egito"
        )

        // Gather all available team IDs grouped by country
        val countryCandidates = mutableMapOf<String, MutableList<Long>>()
        countryCandidates[activeCountry] = getSortedTeamIdsForCountry(activeCountry, season, activeCountry).toMutableList()

        val otherCountries = confCountries.filter { it != activeCountry }
        for (country in otherCountries) {
            countryCandidates[country] = getSortedTeamIdsForCountry(country, season, activeCountry).toMutableList()
        }

        // 1. Primary Allocation for Tier 1
        for ((country, teams) in countryCandidates) {
            val count = if (country in topPowerhouses) 4 else 3
            val available = teams.take(count)
            for (id in available) {
                if (tier1List.size < 32 && !tier1List.contains(id)) {
                    tier1List.add(id)
                }
            }
        }

        // Remove allocated Tier 1 teams from candidate pools
        for ((_, teams) in countryCandidates) {
            teams.removeAll(tier1List)
        }

        // Fill remaining Tier 1 slots up to 32 if needed
        while (tier1List.size < 32) {
            var addedAny = false
            for ((_, teams) in countryCandidates) {
                if (teams.isNotEmpty() && tier1List.size < 32) {
                    val nextId = teams.removeAt(0)
                    if (!tier1List.contains(nextId)) {
                        tier1List.add(nextId)
                        addedAny = true
                    }
                }
            }
            if (!addedAny) break
        }

        // 2. Allocation for Tier 2 (from remaining candidate pools)
        for ((country, teams) in countryCandidates) {
            val count = if (country in topPowerhouses) 4 else 3
            val available = teams.take(count)
            for (id in available) {
                if (tier2List.size < 32 && !tier2List.contains(id) && !tier1List.contains(id)) {
                    tier2List.add(id)
                }
            }
        }

        // Remove allocated Tier 2 teams from candidate pools
        for ((_, teams) in countryCandidates) {
            teams.removeAll(tier2List)
        }

        // Fill remaining Tier 2 slots up to 32 if needed
        while (tier2List.size < 32) {
            var addedAny = false
            for ((_, teams) in countryCandidates) {
                if (teams.isNotEmpty() && tier2List.size < 32) {
                    val nextId = teams.removeAt(0)
                    if (!tier2List.contains(nextId) && !tier1List.contains(nextId)) {
                        tier2List.add(nextId)
                        addedAny = true
                    }
                }
            }
            if (!addedAny) break
        }

        // Final safety net: generate guaranteed unique fallback IDs if still below 32
        var uniqueFallback = 900000L
        while (tier1List.size < 32) {
            val id = uniqueFallback++
            if (!tier1List.contains(id) && !tier2List.contains(id)) {
                tier1List.add(id)
            }
        }
        while (tier2List.size < 32) {
            val id = uniqueFallback++
            if (!tier1List.contains(id) && !tier2List.contains(id)) {
                tier2List.add(id)
            }
        }

        return Pair(tier1List.distinct().take(32), tier2List.distinct().take(32))
    }

    private fun getTeamRating(teamId: Long, dbTeams: List<Team>): Int {
        val dbT = dbTeams.find { it.id == teamId }
        if (dbT != null) return dbT.rating
        return GlobalFootballSystem.getVirtualTeam(teamId).rating
    }

    private fun divideIntoPotes(teamIds: List<Long>, dbTeams: List<Team>): List<List<Long>> {
        val sorted = teamIds.distinct().sortedByDescending { getTeamRating(it, dbTeams) }
        val pote1 = sorted.subList(0, 8)
        val pote2 = sorted.subList(8, 16)
        val pote3 = sorted.subList(16, 24)
        val pote4 = sorted.subList(24, 32)
        return listOf(pote1, pote2, pote3, pote4)
    }

    private fun getTeamCountry(teamId: Long, dbTeams: List<Team>): String {
        val dbT = dbTeams.find { it.id == teamId }
        if (dbT != null) return dbT.country
        return GlobalFootballSystem.getVirtualTeam(teamId).country
    }

    private fun drawGroups(potes: List<List<Long>>, dbTeams: List<Team>): List<List<Long>> {
        val groups = List(8) { mutableListOf<Long>() }
        val pote1 = potes[0].shuffled()
        for (i in 0 until 8) {
            groups[i].add(pote1[i])
        }

        fun canPlace(teamId: Long, group: List<Long>): Boolean {
            val country = getTeamCountry(teamId, dbTeams)
            return group.none { getTeamCountry(it, dbTeams) == country }
        }

        for (poteIdx in 1..3) {
            var pote = potes[poteIdx].shuffled().toMutableList()
            var placedSuccessfully = false
            var attempts = 0

            while (!placedSuccessfully && attempts < 100) {
                attempts++
                val tempGroups = groups.map { it.toMutableList() }
                val tempPote = pote.toMutableList()
                var ok = true

                for (gIdx in 0 until 8) {
                    val candidateIdx = tempPote.indexOfFirst { canPlace(it, tempGroups[gIdx]) }
                    if (candidateIdx != -1) {
                        val team = tempPote.removeAt(candidateIdx)
                        tempGroups[gIdx].add(team)
                    } else {
                        ok = false
                        break
                    }
                }
                if (ok) {
                    for (gIdx in 0 until 8) {
                        groups[gIdx].clear()
                        groups[gIdx].addAll(tempGroups[gIdx])
                    }
                    placedSuccessfully = true
                } else {
                    pote = potes[poteIdx].shuffled().toMutableList()
                }
            }

            if (!placedSuccessfully) {
                val sortedPote = potes[poteIdx].shuffled()
                for (gIdx in 0 until 8) {
                    groups[gIdx].add(sortedPote[gIdx])
                }
            }
        }
        return groups
    }

    private suspend fun generateConmebolGroupStage(season: Int, dbTeams: List<Team>, allGeneratedFixtures: MutableList<Fixture>) {
        val activeCountry = _selectedCountry.value
        val (libTeams, sulaTeams) = allocateContinentalSlots(season, activeCountry)

        // Continental group stage weeks spaced evenly: weeks 4, 6, 8, 10, 12, 14
        val continentalGroupWeeks = listOf(4, 6, 8, 10, 12, 14)

        // 1. Libertadores (T1)
        val libPotes = divideIntoPotes(libTeams, dbTeams)
        val libGroups = drawGroups(libPotes, dbTeams)
        for (gIdx in 0 until 8) {
            val groupLetter = ('A' + gIdx).toString()
            val groupTeamIds = libGroups[gIdx]
            val groupFixtures = GameEngine.generateRoundRobin(
                teamIds = groupTeamIds,
                season = season,
                startWeek = 4,
                competitionType = "CONTINENTAL_T1_GP_$groupLetter",
                doubleRound = true,
                customWeeks = continentalGroupWeeks
            )
            allGeneratedFixtures.addAll(groupFixtures)
        }

        // 2. Sul-Americana (T2)
        val sulaPotes = divideIntoPotes(sulaTeams, dbTeams)
        val sulaGroups = drawGroups(sulaPotes, dbTeams)
        for (gIdx in 0 until 8) {
            val groupLetter = ('A' + gIdx).toString()
            val groupTeamIds = sulaGroups[gIdx]
            val groupFixtures = GameEngine.generateRoundRobin(
                teamIds = groupTeamIds,
                season = season,
                startWeek = 4,
                competitionType = "CONTINENTAL_T2_GP_$groupLetter",
                doubleRound = true,
                customWeeks = continentalGroupWeeks
            )
            allGeneratedFixtures.addAll(groupFixtures)
        }
    }

    private fun drawOitavas(leaders: List<Long>, runnersUp: List<Long>, dbTeams: List<Team>): List<Pair<Long, Long>> {
        var currentRunnersUp = runnersUp.shuffled()
        var attempts = 0
        var valid = false
        val pairings = mutableListOf<Pair<Long, Long>>()

        while (!valid && attempts < 200) {
            attempts++
            pairings.clear()
            val tempRunnersUp = currentRunnersUp.toMutableList()
            var ok = true
            for (i in 0 until 8) {
                val leader = leaders[i]
                val leaderCountry = getTeamCountry(leader, dbTeams)
                val candidateIdx = tempRunnersUp.indexOfFirst { runner ->
                    val runnerIdxInOriginal = runnersUp.indexOf(runner)
                    runnerIdxInOriginal != i && getTeamCountry(runner, dbTeams) != leaderCountry
                }
                if (candidateIdx != -1) {
                    pairings.add(Pair(leader, tempRunnersUp.removeAt(candidateIdx)))
                } else {
                    ok = false
                    break
                }
            }
            if (ok) {
                valid = true
            } else {
                currentRunnersUp = runnersUp.shuffled()
            }
        }

        if (!valid) {
            pairings.clear()
            val tempRunnersUp = runnersUp.shuffled().toMutableList()
            for (i in 0 until 8) {
                pairings.add(Pair(leaders[i], tempRunnersUp[i]))
            }
        }
        return pairings
    }

    private suspend fun getGroupCampaignPoints(season: Int, teamId: Long, compTypePrefix: String): Int {
        val groupFixtures = repo.getAllFixtures().filter {
            it.season == season && it.competitionType.startsWith(compTypePrefix) && it.isPlayed
        }
        var pts = 0
        for (f in groupFixtures) {
            if (f.homeTeamId == teamId || f.awayTeamId == teamId) {
                val isHome = f.homeTeamId == teamId
                val hG = f.homeScore ?: 0
                val aG = f.awayScore ?: 0
                val myG = if (isHome) hG else aG
                val oppG = if (isHome) aG else hG
                if (myG > oppG) pts += 3 else if (myG == oppG) pts += 1
            }
        }
        return pts
    }

    // --- CONMEBOL IMPLEMENTATION END ---

    private suspend fun resolveAggregateWinner(
        season: Int,
        leg1Week: Int,
        leg2Week: Int,
        compType: String
    ): List<Long> {
        val leg1Fixtures = repo.getFixturesForWeek(season, leg1Week).filter { it.competitionType == compType }
        val leg2Fixtures = repo.getFixturesForWeek(season, leg2Week).filter { it.competitionType == compType }
        val winners = mutableListOf<Long>()
        val fixturesToUpdate = mutableListOf<Fixture>()

        for (f2 in leg2Fixtures) {
            val f1 = leg1Fixtures.find {
                (it.homeTeamId == f2.awayTeamId && it.awayTeamId == f2.homeTeamId)
            } ?: continue

            val h1 = f1.homeScore ?: 0
            val a1 = f1.awayScore ?: 0
            val h2 = f2.homeScore ?: 0
            val a2 = f2.awayScore ?: 0

            val teamAGoals = h1 + a2
            val teamBGoals = a1 + h2

            if (teamAGoals > teamBGoals) {
                winners.add(f1.homeTeamId)
            } else if (teamBGoals > teamAGoals) {
                winners.add(f1.awayTeamId)
            } else {
                val pHome = f2.homePenalties
                val pAway = f2.awayPenalties
                if (pHome != null && pAway != null) {
                    if (pHome > pAway) {
                        winners.add(f2.homeTeamId)
                    } else {
                        winners.add(f2.awayTeamId)
                    }
                } else {
                    val penHome = Random.nextInt(4, 6)
                    val penAway = if (penHome == 5) listOf(3, 4).random() else 5
                    val updatedF2 = f2.copy(homePenalties = penHome, awayPenalties = penAway)
                    fixturesToUpdate.add(updatedF2)
                    if (penHome > penAway) {
                        winners.add(f2.homeTeamId)
                    } else {
                        winners.add(f2.awayTeamId)
                    }
                }
            }
        }

        if (fixturesToUpdate.isNotEmpty()) {
            repo.updateFixtures(fixturesToUpdate)
        }
        return winners
    }

    private suspend fun getSingleLegWinners(season: Int, week: Int, compType: String): List<Long> {
        val fixtures = repo.getFixturesForWeek(season, week).filter { it.competitionType == compType }
        val winners = mutableListOf<Long>()
        val fixturesToUpdate = mutableListOf<Fixture>()

        for (f in fixtures) {
            val hG = f.homeScore ?: 0
            val aG = f.awayScore ?: 0
            if (hG > aG) {
                winners.add(f.homeTeamId)
            } else if (aG > hG) {
                winners.add(f.awayTeamId)
            } else {
                val pHome = f.homePenalties
                val pAway = f.awayPenalties
                if (pHome != null && pAway != null) {
                    if (pHome > pAway) winners.add(f.homeTeamId) else winners.add(f.awayTeamId)
                } else {
                    val penHome = Random.nextInt(4, 6)
                    val penAway = if (penHome == 5) listOf(3, 4).random() else 5
                    fixturesToUpdate.add(f.copy(homePenalties = penHome, awayPenalties = penAway))
                    if (penHome > penAway) winners.add(f.homeTeamId) else winners.add(f.awayTeamId)
                }
            }
        }

        if (fixturesToUpdate.isNotEmpty()) {
            repo.updateFixtures(fixturesToUpdate)
        }
        return winners
    }

    private suspend fun getCopaDoBrasilCampaignPoints(season: Int, teamIds: List<Long>): List<Pair<Long, Int>> {
        val allFixtures = repo.getAllFixtures().filter { it.season == season && it.competitionType == "COPA" && it.isPlayed }
        val points = teamIds.associateWith { 0 }.toMutableMap()
        for (f in allFixtures) {
            val hG = f.homeScore ?: 0
            val aG = f.awayScore ?: 0
            if (f.homeTeamId in points) {
                points[f.homeTeamId] = points[f.homeTeamId]!! + (if (hG > aG) 3 else if (hG == aG) 1 else 0)
            }
            if (f.awayTeamId in points) {
                points[f.awayTeamId] = points[f.awayTeamId]!! + (if (aG > hG) 3 else if (hG == aG) 1 else 0)
            }
        }
        return points.toList().sortedByDescending { it.second }
    }

class StandingRow(val teamName: String) {
    var pts = 0
    var gp = 0
    var w = 0
    var d = 0
    var l = 0
    var gf = 0
    var ga = 0
}

data class GroupStandingRow(
    val teamId: Long,
    val name: String,
    val logoUrl: String?,
    val rating: Int,
    var gp: Int = 0,
    var pts: Int = 0,
    var w: Int = 0,
    var d: Int = 0,
    var l: Int = 0,
    var gf: Int = 0,
    var ga: Int = 0
)

    private suspend fun resolveConmebolAggregateWinner(
        season: Int,
        leg1Week: Int,
        leg2Week: Int,
        compType: String
    ): List<Long> {
        val leg1Fixtures = repo.getFixturesForWeek(season, leg1Week).filter { it.competitionType == compType }
        val leg2Fixtures = repo.getFixturesForWeek(season, leg2Week).filter { it.competitionType == compType }
        val winners = mutableListOf<Long>()
        val fixturesToUpdate = mutableListOf<Fixture>()

        for (f2 in leg2Fixtures) {
            val f1 = leg1Fixtures.find {
                (it.homeTeamId == f2.awayTeamId && it.awayTeamId == f2.homeTeamId)
            } ?: continue

            val h1 = f1.homeScore ?: 0
            val a1 = f1.awayScore ?: 0
            val h2 = f2.homeScore ?: 0
            val a2 = f2.awayScore ?: 0

            val teamAGoals = h1 + a2
            val teamBGoals = a1 + h2

            if (teamAGoals > teamBGoals) {
                winners.add(f1.homeTeamId)
            } else if (teamBGoals > teamAGoals) {
                winners.add(f1.awayTeamId)
            } else {
                if (a2 > a1) {
                    winners.add(f1.homeTeamId)
                } else if (a1 > a2) {
                    winners.add(f1.awayTeamId)
                } else {
                    val pHome = f2.homePenalties
                    val pAway = f2.awayPenalties
                    if (pHome != null && pAway != null) {
                        if (pHome > pAway) {
                            winners.add(f2.homeTeamId)
                        } else {
                            winners.add(f2.awayTeamId)
                        }
                    } else {
                        val penHome = Random.nextInt(4, 6)
                        val penAway = if (penHome == 5) listOf(3, 4).random() else 5
                        val updatedF2 = f2.copy(homePenalties = penHome, awayPenalties = penAway)
                        fixturesToUpdate.add(updatedF2)
                        if (penHome > penAway) {
                            winners.add(f2.homeTeamId)
                        } else {
                            winners.add(f2.awayTeamId)
                        }
                    }
                }
            }
        }

        if (fixturesToUpdate.isNotEmpty()) {
            repo.updateFixtures(fixturesToUpdate)
        }
        return winners
    }

    private suspend fun handleConmebolProgression(save: GameSave) {
        val season = save.currentSeason
        val week = save.currentWeek
        val dbTeams = repo.getAllTeams()

        when (week) {
            7 -> {
                val allFixtures = repo.getAllFixtures().filter { it.season == season }
                
                // 1. Libertadores (T1)
                val libLeaders = mutableListOf<Long>()
                val libRunnersUp = mutableListOf<Long>()
                for (g in 0 until 8) {
                    val letter = ('A' + g).toString()
                    val compType = "CONTINENTAL_T1_GP_$letter"
                    val groupFixtures = allFixtures.filter { it.competitionType == compType }
                    val teamIds = groupFixtures.flatMap { listOf(it.homeTeamId, it.awayTeamId) }.distinct()
                    
                    val standings = teamIds.map { teamId ->
                        val team = dbTeams.find { it.id == teamId } ?: GlobalFootballSystem.getVirtualTeam(teamId)
                        val row = GroupStandingRow(teamId, team.name, team.logoUrl, team.rating)
                        for (f in groupFixtures.filter { it.isPlayed }) {
                            if (f.homeTeamId == teamId || f.awayTeamId == teamId) {
                                val isHome = f.homeTeamId == teamId
                                val hG = f.homeScore ?: 0
                                val aG = f.awayScore ?: 0
                                val myG = if (isHome) hG else aG
                                val oppG = if (isHome) aG else hG
                                row.gp++
                                row.gf += myG
                                row.ga += oppG
                                if (myG > oppG) {
                                    row.pts += 3
                                    row.w++
                                } else if (myG == oppG) {
                                    row.pts += 1
                                    row.d++
                                } else {
                                    row.l++
                                }
                            }
                        }
                        row
                    }.sortedWith { a, b ->
                        if (a.pts != b.pts) return@sortedWith b.pts.compareTo(a.pts)
                        val gdA = a.gf - a.ga
                        val gdB = b.gf - b.ga
                        if (gdA != gdB) return@sortedWith gdB.compareTo(gdA)
                        if (a.gf != b.gf) return@sortedWith b.gf.compareTo(a.gf)
                        b.rating.compareTo(a.rating)
                    }
                    
                    if (standings.size >= 2) {
                        libLeaders.add(standings[0].teamId)
                        libRunnersUp.add(standings[1].teamId)
                    }
                }
                
                val libPairings = drawOitavas(libLeaders, libRunnersUp, dbTeams)
                val libLeg1 = mutableListOf<Fixture>()
                val libLeg2 = mutableListOf<Fixture>()
                for (pair in libPairings) {
                    libLeg1.add(Fixture(season = season, week = 21, homeTeamId = pair.second, awayTeamId = pair.first, competitionType = "CONTINENTAL_T1"))
                    libLeg2.add(Fixture(season = season, week = 22, homeTeamId = pair.first, awayTeamId = pair.second, competitionType = "CONTINENTAL_T1"))
                }
                
                // 2. Sul-Americana (T2)
                val sulaLeaders = mutableListOf<Long>()
                val sulaRunnersUp = mutableListOf<Long>()
                for (g in 0 until 8) {
                    val letter = ('A' + g).toString()
                    val compType = "CONTINENTAL_T2_GP_$letter"
                    val groupFixtures = allFixtures.filter { it.competitionType == compType }
                    val teamIds = groupFixtures.flatMap { listOf(it.homeTeamId, it.awayTeamId) }.distinct()
                    
                    val standings = teamIds.map { teamId ->
                        val team = dbTeams.find { it.id == teamId } ?: GlobalFootballSystem.getVirtualTeam(teamId)
                        val row = GroupStandingRow(teamId, team.name, team.logoUrl, team.rating)
                        for (f in groupFixtures.filter { it.isPlayed }) {
                            if (f.homeTeamId == teamId || f.awayTeamId == teamId) {
                                val isHome = f.homeTeamId == teamId
                                val hG = f.homeScore ?: 0
                                val aG = f.awayScore ?: 0
                                val myG = if (isHome) hG else aG
                                val oppG = if (isHome) aG else hG
                                row.gp++
                                row.gf += myG
                                row.ga += oppG
                                if (myG > oppG) {
                                    row.pts += 3
                                    row.w++
                                } else if (myG == oppG) {
                                    row.pts += 1
                                    row.d++
                                } else {
                                    row.l++
                                }
                            }
                        }
                        row
                    }.sortedWith { a, b ->
                        if (a.pts != b.pts) return@sortedWith b.pts.compareTo(a.pts)
                        val gdA = a.gf - a.ga
                        val gdB = b.gf - b.ga
                        if (gdA != gdB) return@sortedWith gdB.compareTo(gdA)
                        if (a.gf != b.gf) return@sortedWith b.gf.compareTo(a.gf)
                        b.rating.compareTo(a.rating)
                    }
                    
                    if (standings.size >= 2) {
                        sulaLeaders.add(standings[0].teamId)
                        sulaRunnersUp.add(standings[1].teamId)
                    }
                }
                
                val sulaPairings = drawOitavas(sulaLeaders, sulaRunnersUp, dbTeams)
                val sulaLeg1 = mutableListOf<Fixture>()
                val sulaLeg2 = mutableListOf<Fixture>()
                for (pair in sulaPairings) {
                    sulaLeg1.add(Fixture(season = season, week = 21, homeTeamId = pair.second, awayTeamId = pair.first, competitionType = "CONTINENTAL_T2"))
                    sulaLeg2.add(Fixture(season = season, week = 22, homeTeamId = pair.first, awayTeamId = pair.second, competitionType = "CONTINENTAL_T2"))
                }
                
                repo.saveFixtures(libLeg1 + libLeg2 + sulaLeg1 + sulaLeg2)
            }
            22 -> {
                val t1Winners = resolveConmebolAggregateWinner(season, 21, 22, "CONTINENTAL_T1")
                val t1Shuffled = t1Winners.shuffled()
                val t1Leg1 = mutableListOf<Fixture>()
                val t1Leg2 = mutableListOf<Fixture>()
                for (i in 0 until t1Shuffled.size step 2) {
                    if (i + 1 < t1Shuffled.size) {
                        val tA = t1Shuffled[i]
                        val tB = t1Shuffled[i+1]
                        t1Leg1.add(Fixture(season = season, week = 25, homeTeamId = tA, awayTeamId = tB, competitionType = "CONTINENTAL_T1"))
                        t1Leg2.add(Fixture(season = season, week = 26, homeTeamId = tB, awayTeamId = tA, competitionType = "CONTINENTAL_T1"))
                    }
                }

                val t2Winners = resolveConmebolAggregateWinner(season, 21, 22, "CONTINENTAL_T2")
                val t2Shuffled = t2Winners.shuffled()
                val t2Leg1 = mutableListOf<Fixture>()
                val t2Leg2 = mutableListOf<Fixture>()
                for (i in 0 until t2Shuffled.size step 2) {
                    if (i + 1 < t2Shuffled.size) {
                        val tA = t2Shuffled[i]
                        val tB = t2Shuffled[i+1]
                        t2Leg1.add(Fixture(season = season, week = 25, homeTeamId = tA, awayTeamId = tB, competitionType = "CONTINENTAL_T2"))
                        t2Leg2.add(Fixture(season = season, week = 26, homeTeamId = tB, awayTeamId = tA, competitionType = "CONTINENTAL_T2"))
                    }
                }

                repo.saveFixtures(t1Leg1 + t1Leg2 + t2Leg1 + t2Leg2)
            }
            26 -> {
                val t1Winners = resolveConmebolAggregateWinner(season, 25, 26, "CONTINENTAL_T1")
                val t1Shuffled = t1Winners.shuffled()
                val t1Leg1 = mutableListOf<Fixture>()
                val t1Leg2 = mutableListOf<Fixture>()
                for (i in 0 until t1Shuffled.size step 2) {
                    if (i + 1 < t1Shuffled.size) {
                        val tA = t1Shuffled[i]
                        val tB = t1Shuffled[i+1]
                        t1Leg1.add(Fixture(season = season, week = 31, homeTeamId = tA, awayTeamId = tB, competitionType = "CONTINENTAL_T1"))
                        t1Leg2.add(Fixture(season = season, week = 32, homeTeamId = tB, awayTeamId = tA, competitionType = "CONTINENTAL_T1"))
                    }
                }

                val t2Winners = resolveConmebolAggregateWinner(season, 25, 26, "CONTINENTAL_T2")
                val t2Shuffled = t2Winners.shuffled()
                val t2Leg1 = mutableListOf<Fixture>()
                val t2Leg2 = mutableListOf<Fixture>()
                for (i in 0 until t2Shuffled.size step 2) {
                    if (i + 1 < t2Shuffled.size) {
                        val tA = t2Shuffled[i]
                        val tB = t2Shuffled[i+1]
                        t2Leg1.add(Fixture(season = season, week = 31, homeTeamId = tA, awayTeamId = tB, competitionType = "CONTINENTAL_T2"))
                        t2Leg2.add(Fixture(season = season, week = 32, homeTeamId = tB, awayTeamId = tA, competitionType = "CONTINENTAL_T2"))
                    }
                }

                repo.saveFixtures(t1Leg1 + t1Leg2 + t2Leg1 + t2Leg2)
            }
            32 -> {
                val t1Winners = resolveConmebolAggregateWinner(season, 31, 32, "CONTINENTAL_T1")
                val t1Fixtures = mutableListOf<Fixture>()
                if (t1Winners.size >= 2) {
                    val tA = t1Winners[0]
                    val tB = t1Winners[1]
                    val ptsA = getGroupCampaignPoints(season, tA, "CONTINENTAL_T1_GP_")
                    val ptsB = getGroupCampaignPoints(season, tB, "CONTINENTAL_T1_GP_")
                    val (home, away) = if (ptsA >= ptsB) Pair(tA, tB) else Pair(tB, tA)
                    t1Fixtures.add(Fixture(season = season, week = 36, homeTeamId = home, awayTeamId = away, competitionType = "CONTINENTAL_T1"))
                }

                val t2Winners = resolveConmebolAggregateWinner(season, 31, 32, "CONTINENTAL_T2")
                val t2Fixtures = mutableListOf<Fixture>()
                if (t2Winners.size >= 2) {
                    val tA = t2Winners[0]
                    val tB = t2Winners[1]
                    val ptsA = getGroupCampaignPoints(season, tA, "CONTINENTAL_T2_GP_")
                    val ptsB = getGroupCampaignPoints(season, tB, "CONTINENTAL_T2_GP_")
                    val (home, away) = if (ptsA >= ptsB) Pair(tA, tB) else Pair(tB, tA)
                    t2Fixtures.add(Fixture(season = season, week = 36, homeTeamId = home, awayTeamId = away, competitionType = "CONTINENTAL_T2"))
                }

                repo.saveFixtures(t1Fixtures + t2Fixtures)
            }
            36 -> {
                val allFixtures = repo.getAllFixtures().filter { it.season == season && it.isPlayed }
                val allPlayersList = repo.getAllPlayers()
                
                val f1 = allFixtures.find { it.week == 36 && it.competitionType == "CONTINENTAL_T1" }
                if (f1 != null) {
                    val hG = f1.homeScore ?: 0
                    val aG = f1.awayScore ?: 0
                    val championId = if (hG > aG) f1.homeTeamId else if (aG > hG) f1.awayTeamId else {
                        if ((f1.homePenalties ?: 0) > (f1.awayPenalties ?: 0)) f1.homeTeamId else f1.awayTeamId
                    }
                    val runnerUpId = if (championId == f1.homeTeamId) f1.awayTeamId else f1.homeTeamId
                    val champ = dbTeams.find { it.id == championId }?.name ?: GlobalFootballSystem.getVirtualTeam(championId).name
                    val run = dbTeams.find { it.id == runnerUpId }?.name ?: GlobalFootballSystem.getVirtualTeam(runnerUpId).name
                    
                    val topScorer = allPlayersList.maxByOrNull { it.careerGoals }
                    val topScorerName = topScorer?.name ?: "Sem Gols"
                    val topScorerGoals = topScorer?.careerGoals ?: 0
                    val topScorerTeam = dbTeams.find { it.id == topScorer?.teamId }?.name ?: "Nenhum"

                    val record = HistoricalRecord(
                        season = season,
                        competitionName = DefaultData.getCompetitionName("CONTINENTAL_T1", _selectedCountry.value),
                        championTeamName = champ,
                        runnerUpTeamName = run,
                        topScorerName = topScorerName,
                        topScorerGoals = topScorerGoals,
                        topScorerTeam = topScorerTeam
                    )
                    saveHistoricalRecord(record)
                }

                val f2 = allFixtures.find { it.week == 36 && it.competitionType == "CONTINENTAL_T2" }
                if (f2 != null) {
                    val hG = f2.homeScore ?: 0
                    val aG = f2.awayScore ?: 0
                    val championId = if (hG > aG) f2.homeTeamId else if (aG > hG) f2.awayTeamId else {
                        if ((f2.homePenalties ?: 0) > (f2.awayPenalties ?: 0)) f2.homeTeamId else f2.awayTeamId
                    }
                    val runnerUpId = if (championId == f2.homeTeamId) f2.awayTeamId else f2.homeTeamId
                    val champ = dbTeams.find { it.id == championId }?.name ?: GlobalFootballSystem.getVirtualTeam(championId).name
                    val run = dbTeams.find { it.id == runnerUpId }?.name ?: GlobalFootballSystem.getVirtualTeam(runnerUpId).name
                    
                    val topScorer = allPlayersList.maxByOrNull { it.careerGoals }
                    val topScorerName = topScorer?.name ?: "Sem Gols"
                    val topScorerGoals = topScorer?.careerGoals ?: 0
                    val topScorerTeam = dbTeams.find { it.id == topScorer?.teamId }?.name ?: "Nenhum"

                    val record = HistoricalRecord(
                        season = season,
                        competitionName = DefaultData.getCompetitionName("CONTINENTAL_T2", _selectedCountry.value),
                        championTeamName = champ,
                        runnerUpTeamName = run,
                        topScorerName = topScorerName,
                        topScorerGoals = topScorerGoals,
                        topScorerTeam = topScorerTeam
                    )
                    saveHistoricalRecord(record)
                }
            }
        }
    }

    private suspend fun handleBrazilianProgression(save: GameSave) {
        val season = save.currentSeason
        val week = save.currentWeek
        val currentTeams = repo.getAllTeams()

        when (week) {
            3 -> {
                val winners1 = getSingleLegWinners(season, 3, "COPA")
                val copaNames = DefaultData.copaDoBrasilParticipants
                val copaTeams = currentTeams.filter { it.name in copaNames }.sortedByDescending { it.rating }
                val phase1Count = 28
                val phase2Entrants = copaTeams.dropLast(phase1Count).takeLast(66).map { it.id }
                val nextRoundTeams = (winners1 + phase2Entrants).shuffled()
                val nextRoundFixtures = generateKnockoutFixtures(nextRoundTeams, season, 7, "COPA")
                repo.saveFixtures(nextRoundFixtures)
            }
            7 -> {
                val winners2 = getSingleLegWinners(season, 7, "COPA")
                val copaNames = DefaultData.copaDoBrasilParticipants
                val copaTeams = currentTeams.filter { it.name in copaNames }.sortedByDescending { it.rating }
                val phase3Entrants = copaTeams.take(32).map { it.id }
                val nextRoundTeams = (winners2 + phase3Entrants).shuffled()
                val nextRoundFixtures = generateKnockoutFixtures(nextRoundTeams, season, 11, "COPA")
                repo.saveFixtures(nextRoundFixtures)
            }
            11 -> {
                val winners3 = getSingleLegWinners(season, 11, "COPA")
                val nextRoundFixtures = generateKnockoutFixtures(winners3.shuffled(), season, 15, "COPA")
                repo.saveFixtures(nextRoundFixtures)

                val serieDTeams = currentTeams.filter { it.country == _selectedCountry.value && it.division == 4 }
                val sortedDTeams = serieDTeams.sortedBy { it.id }.map { it.id }
                val qualifiedDTeams = mutableListOf<Long>()

                val allFixtures = repo.getAllFixtures().filter { it.season == season && it.competitionType == "SERIE_D" && it.isPlayed }

                for (g in 0 until 16) {
                    val groupStart = g * 6
                    val groupEnd = (g + 1) * 6
                    if (groupEnd <= sortedDTeams.size) {
                        val groupTeamIds = sortedDTeams.subList(groupStart, groupEnd)
                        val ptsMap = groupTeamIds.associateWith { 0 }.toMutableMap()
                        val wMap = groupTeamIds.associateWith { 0 }.toMutableMap()
                        val gdMap = groupTeamIds.associateWith { 0 }.toMutableMap()

                        for (f in allFixtures) {
                            if (f.homeTeamId in ptsMap && f.awayTeamId in ptsMap) {
                                val hG = f.homeScore ?: 0
                                val aG = f.awayScore ?: 0
                                gdMap[f.homeTeamId] = gdMap[f.homeTeamId]!! + (hG - aG)
                                gdMap[f.awayTeamId] = gdMap[f.awayTeamId]!! + (aG - hG)
                                if (hG > aG) {
                                    ptsMap[f.homeTeamId] = ptsMap[f.homeTeamId]!! + 3
                                    wMap[f.homeTeamId] = wMap[f.homeTeamId]!! + 1
                                } else if (aG > hG) {
                                    ptsMap[f.awayTeamId] = ptsMap[f.awayTeamId]!! + 3
                                    wMap[f.awayTeamId] = wMap[f.awayTeamId]!! + 1
                                } else {
                                    ptsMap[f.homeTeamId] = ptsMap[f.homeTeamId]!! + 1
                                    ptsMap[f.awayTeamId] = ptsMap[f.awayTeamId]!! + 1
                                }
                            }
                        }

                        val sortedGroup = groupTeamIds.sortedWith(
                            compareByDescending<Long> { ptsMap[it] ?: 0 }
                                .thenByDescending { wMap[it] ?: 0 }
                                .thenByDescending { gdMap[it] ?: 0 }
                        )
                        qualifiedDTeams.addAll(sortedGroup.take(4))
                    }
                }

                val shuffledD = qualifiedDTeams.shuffled()
                val leg1Fixtures = generateKnockoutFixtures(shuffledD, season, 12, "SERIE_D_O64")
                val leg2Fixtures = leg1Fixtures.map { f ->
                    f.copy(week = 13, homeTeamId = f.awayTeamId, awayTeamId = f.homeTeamId)
                }
                repo.saveFixtures(leg1Fixtures + leg2Fixtures)
            }
            13 -> {
                val winnersD64 = resolveAggregateWinner(season, 12, 13, "SERIE_D_O64")
                val shuffledD = winnersD64.shuffled()
                val leg1Fixtures = generateKnockoutFixtures(shuffledD, season, 14, "SERIE_D_O32")
                val leg2Fixtures = leg1Fixtures.map { f ->
                    f.copy(week = 15, homeTeamId = f.awayTeamId, awayTeamId = f.homeTeamId)
                }
                repo.saveFixtures(leg1Fixtures + leg2Fixtures)
            }
            15 -> {
                val winnersCopa4 = getSingleLegWinners(season, 15, "COPA")
                val leg1FixturesCopa = generateKnockoutFixtures(winnersCopa4.shuffled(), season, 19, "COPA")
                val leg2FixturesCopa = leg1FixturesCopa.map { f ->
                    f.copy(week = 20, homeTeamId = f.awayTeamId, awayTeamId = f.homeTeamId)
                }
                repo.saveFixtures(leg1FixturesCopa + leg2FixturesCopa)

                val winnersD32 = resolveAggregateWinner(season, 14, 15, "SERIE_D_O32")
                val shuffledD = winnersD32.shuffled()
                val leg1Fixtures = generateKnockoutFixtures(shuffledD, season, 16, "SERIE_D_O16")
                val leg2Fixtures = leg1Fixtures.map { f ->
                    f.copy(week = 17, homeTeamId = f.awayTeamId, awayTeamId = f.homeTeamId)
                }
                repo.saveFixtures(leg1Fixtures + leg2Fixtures)
            }
            17 -> {
                val winnersD16 = resolveAggregateWinner(season, 16, 17, "SERIE_D_O16")
                val shuffledD = winnersD16.shuffled()
                val leg1Fixtures = generateKnockoutFixtures(shuffledD, season, 18, "SERIE_D_QF")
                val leg2Fixtures = leg1Fixtures.map { f ->
                    f.copy(week = 19, homeTeamId = f.awayTeamId, awayTeamId = f.homeTeamId)
                }
                repo.saveFixtures(leg1Fixtures + leg2Fixtures)
            }
            20 -> {
                val winnersCopa5 = resolveAggregateWinner(season, 19, 20, "COPA")
                val leg2FixturesCopa = repo.getFixturesForWeek(season, 20).filter { it.competitionType == "COPA" }
                val losersCopa5 = leg2FixturesCopa.map { f ->
                    if (winnersCopa5.contains(f.homeTeamId)) f.awayTeamId else f.homeTeamId
                }
                val sortedLosersCampaign = getCopaDoBrasilCampaignPoints(season, losersCopa5)
                val rescuedCopa = sortedLosersCampaign.take(7).map { it.first }
                val oitavasCopaTeams = (winnersCopa5 + rescuedCopa).shuffled()

                val leg1FixturesCopaO = generateKnockoutFixtures(oitavasCopaTeams, season, 24, "COPA")
                val leg2FixturesCopaO = leg1FixturesCopaO.map { f ->
                    f.copy(week = 25, homeTeamId = f.awayTeamId, awayTeamId = f.homeTeamId)
                }
                repo.saveFixtures(leg1FixturesCopaO + leg2FixturesCopaO)

                val serieCTeams = currentTeams.filter { it.country == _selectedCountry.value && it.division == 3 }
                val allFixturesC = repo.getAllFixtures().filter { it.season == season && it.competitionType == "SERIE_C" && it.isPlayed }
                val ptsMapC = serieCTeams.associate { it.id to 0 }.toMutableMap()
                val wMapC = serieCTeams.associate { it.id to 0 }.toMutableMap()
                val gdMapC = serieCTeams.associate { it.id to 0 }.toMutableMap()
                for (f in allFixturesC) {
                    val hG = f.homeScore ?: 0
                    val aG = f.awayScore ?: 0
                    if (f.homeTeamId in ptsMapC && f.awayTeamId in ptsMapC) {
                        gdMapC[f.homeTeamId] = gdMapC[f.homeTeamId]!! + (hG - aG)
                        gdMapC[f.awayTeamId] = gdMapC[f.awayTeamId]!! + (aG - hG)
                        if (hG > aG) {
                            ptsMapC[f.homeTeamId] = ptsMapC[f.homeTeamId]!! + 3
                            wMapC[f.homeTeamId] = wMapC[f.homeTeamId]!! + 1
                        } else if (aG > hG) {
                            ptsMapC[f.awayTeamId] = ptsMapC[f.awayTeamId]!! + 3
                            wMapC[f.awayTeamId] = wMapC[f.awayTeamId]!! + 1
                        } else {
                            ptsMapC[f.homeTeamId] = ptsMapC[f.homeTeamId]!! + 1
                            ptsMapC[f.awayTeamId] = ptsMapC[f.awayTeamId]!! + 1
                        }
                    }
                }
                val sortedC = serieCTeams.sortedWith(
                    compareByDescending<Team> { ptsMapC[it.id] ?: 0 }
                        .thenByDescending { wMapC[it.id] ?: 0 }
                        .thenByDescending { gdMapC[it.id] ?: 0 }
                ).map { it.id }

                val top8C = sortedC.take(8)
                val groupAC = listOf(top8C[0], top8C[2], top8C[4], top8C[6])
                val groupBC = listOf(top8C[1], top8C[3], top8C[5], top8C[7])

                val groupAFixtures = GameEngine.generateRoundRobin(groupAC, season, 21, "SERIE_C_PH2_A", true)
                val groupBFixtures = GameEngine.generateRoundRobin(groupBC, season, 21, "SERIE_C_PH2_B", true)
                repo.saveFixtures(groupAFixtures + groupBFixtures)

                val winnersDQF = resolveAggregateWinner(season, 18, 19, "SERIE_D_QF")
                val leg2FixturesDQF = repo.getFixturesForWeek(season, 19).filter { it.competitionType == "SERIE_D_QF" }
                val losersDQF = leg2FixturesDQF.map { f ->
                    if (winnersDQF.contains(f.homeTeamId)) f.awayTeamId else f.homeTeamId
                }

                val leg1FixturesSF = generateKnockoutFixtures(winnersDQF.shuffled(), season, 21, "SERIE_D_SF")
                val leg2FixturesSF = leg1FixturesSF.map { f ->
                    f.copy(week = 22, homeTeamId = f.awayTeamId, awayTeamId = f.homeTeamId)
                }

                val leg1FixturesPE = generateKnockoutFixtures(losersDQF.shuffled(), season, 21, "SERIE_D_PE")
                val leg2FixturesPE = leg1FixturesPE.map { f ->
                    f.copy(week = 22, homeTeamId = f.awayTeamId, awayTeamId = f.homeTeamId)
                }
                repo.saveFixtures(leg1FixturesSF + leg2FixturesSF + leg1FixturesPE + leg2FixturesPE)
            }
            22 -> {
                val winnersSF = resolveAggregateWinner(season, 21, 22, "SERIE_D_SF")
                val leg1Fixtures = generateKnockoutFixtures(winnersSF, season, 23, "SERIE_D_F")
                val leg2Fixtures = leg1Fixtures.map { f ->
                    f.copy(week = 24, homeTeamId = f.awayTeamId, awayTeamId = f.homeTeamId)
                }
                repo.saveFixtures(leg1Fixtures + leg2Fixtures)
            }
            25 -> {
                val winnersCopaO = resolveAggregateWinner(season, 24, 25, "COPA")
                val leg1FixturesCopaQ = generateKnockoutFixtures(winnersCopaO.shuffled(), season, 29, "COPA")
                val leg2FixturesCopaQ = leg1FixturesCopaQ.map { f ->
                    f.copy(week = 30, homeTeamId = f.awayTeamId, awayTeamId = f.homeTeamId)
                }
                repo.saveFixtures(leg1FixturesCopaQ + leg2FixturesCopaQ)
            }
            26 -> {
                val allFixturesC2 = repo.getAllFixtures().filter { it.season == season && it.isPlayed }
                
                fun getGroupLeader(compType: String): Long {
                    val fixes = allFixturesC2.filter { it.competitionType == compType }
                    val teamIds = fixes.flatMap { listOf(it.homeTeamId, it.awayTeamId) }.distinct()
                    val ptsMap = teamIds.associateWith { 0 }.toMutableMap()
                    val wMap = teamIds.associateWith { 0 }.toMutableMap()
                    val gdMap = teamIds.associateWith { 0 }.toMutableMap()

                    for (f in fixes) {
                        val hG = f.homeScore ?: 0
                        val aG = f.awayScore ?: 0
                        gdMap[f.homeTeamId] = gdMap[f.homeTeamId]!! + (hG - aG)
                        gdMap[f.awayTeamId] = gdMap[f.awayTeamId]!! + (aG - hG)
                        if (hG > aG) {
                            ptsMap[f.homeTeamId] = ptsMap[f.homeTeamId]!! + 3
                            wMap[f.homeTeamId] = wMap[f.homeTeamId]!! + 1
                        } else if (aG > hG) {
                            ptsMap[f.awayTeamId] = ptsMap[f.awayTeamId]!! + 3
                            wMap[f.awayTeamId] = wMap[f.awayTeamId]!! + 1
                        } else {
                            ptsMap[f.homeTeamId] = ptsMap[f.homeTeamId]!! + 1
                            ptsMap[f.awayTeamId] = ptsMap[f.awayTeamId]!! + 1
                        }
                    }
                    return teamIds.sortedWith(
                        compareByDescending<Long> { ptsMap[it] ?: 0 }
                            .thenByDescending { wMap[it] ?: 0 }
                            .thenByDescending { gdMap[it] ?: 0 }
                    ).firstOrNull() ?: 1L
                }

                val leaderA = getGroupLeader("SERIE_C_PH2_A")
                val leaderB = getGroupLeader("SERIE_C_PH2_B")

                val leg1Fixtures = generateKnockoutFixtures(listOf(leaderA, leaderB), season, 27, "SERIE_C_F")
                val leg2Fixtures = leg1Fixtures.map { f ->
                    f.copy(week = 28, homeTeamId = f.awayTeamId, awayTeamId = f.homeTeamId)
                }
                repo.saveFixtures(leg1Fixtures + leg2Fixtures)
            }
            30 -> {
                val winnersCopaQ = resolveAggregateWinner(season, 29, 30, "COPA")
                val leg1FixturesCopaS = generateKnockoutFixtures(winnersCopaQ.shuffled(), season, 34, "COPA")
                val leg2FixturesCopaS = leg1FixturesCopaS.map { f ->
                    f.copy(week = 35, homeTeamId = f.awayTeamId, awayTeamId = f.homeTeamId)
                }
                repo.saveFixtures(leg1FixturesCopaS + leg2FixturesCopaS)
            }
            35 -> {
                val winnersCopaS = resolveAggregateWinner(season, 34, 35, "COPA")
                val finalFixtures = generateKnockoutFixtures(winnersCopaS, season, 38, "COPA")
                repo.saveFixtures(finalFixtures)
            }
        }
    }

    private fun generateKnockoutFixtures(teamIds: List<Long>, season: Int, week: Int, competitionType: String): List<Fixture> {
        val fixtures = mutableListOf<Fixture>()
        for (i in 0 until teamIds.size step 2) {
            if (i + 1 < teamIds.size) {
                fixtures.add(
                    Fixture(
                        season = season,
                        week = week,
                        homeTeamId = teamIds[i],
                        awayTeamId = teamIds[i+1],
                        competitionType = competitionType
                    )
                )
            }
        }
        return fixtures
    }

    /**
     * Set up detail for the match engine and starts the ticking simulation.
     */
    fun startLiveMatch(fixture: Fixture) {
        liveMatchJob?.cancel() // Cancel any prior active simulation
        viewModelScope.launch(Dispatchers.IO) {
            val teams = repo.getAllTeams()
            val home = teams.find { it.id == fixture.homeTeamId } ?: GlobalFootballSystem.getVirtualTeam(fixture.homeTeamId)
            val away = teams.find { it.id == fixture.awayTeamId } ?: GlobalFootballSystem.getVirtualTeam(fixture.awayTeamId)
            if (home.isPlayerControlled) {
                if (_autoLineupEnabled.value) {
                    autoLineup(home.id).join()
                } else {
                    autoReplaceSuspendedAndInjuredPlayers(home.id).join()
                }
            }
            if (away.isPlayerControlled) {
                if (_autoLineupEnabled.value) {
                    autoLineup(away.id).join()
                } else {
                    autoReplaceSuspendedAndInjuredPlayers(away.id).join()
                }
            }
            val homePls = repo.getPlayersByTeam(home.id)
            val awayPls = repo.getPlayersByTeam(away.id)
            val homeStarters = getStartingXIForTeam(homePls)
            val awayStarters = getStartingXIForTeam(awayPls)
            val homeReserves = homePls.filter { it !in homeStarters && it.injuryWeeksRemaining == 0 && it.suspensionWeeksRemaining == 0 }
            val awayReserves = awayPls.filter { it !in awayStarters && it.injuryWeeksRemaining == 0 && it.suspensionWeeksRemaining == 0 }

            liveMatchFixture = fixture
            liveMatchHomeTeam = home
            liveMatchAwayTeam = away
            liveMatchHomePlayers = homeStarters
            liveMatchAwayPlayers = awayStarters

            // Set initial live tactics
            liveHomeFormation.value = if (home.isPlayerControlled) playerFormation.value else "4-4-2"
            liveHomeStyle.value = if (home.isPlayerControlled) playerStyle.value else "Equilibrada"
            liveAwayFormation.value = if (away.isPlayerControlled) playerFormation.value else "4-4-2"
            liveAwayStyle.value = if (away.isPlayerControlled) playerStyle.value else "Equilibrada"
            liveMatchSpeed.value = "Tempo Real"
            liveTacticalFeedback.value = null

            // Calculate isRivalry
            val isRivalry = (home.rivalTeamId == away.id || away.rivalTeamId == home.id || (home.state == away.state && home.city == away.city))

            // Pre-generate full detailed events
            val generatedEvents = GameEngine.simulateMatchDetailed(
                homeTeam = home,
                awayTeam = away,
                homePlayers = homeStarters,
                awayPlayers = awayStarters,
                homeTactics = liveHomeFormation.value,
                homeStyle = liveHomeStyle.value,
                awayTactics = liveAwayFormation.value,
                awayStyle = liveAwayStyle.value,
                isRivalry = isRivalry,
                randomSeed = Random.nextLong(),
                homeReserves = homeReserves,
                awayReserves = awayReserves
            )
            currentMatchEvents = generatedEvents

            withContext(Dispatchers.Main) {
                _matchHomeScore.value = 0
                _matchAwayScore.value = 0
                _matchMinute.value = 0
                _matchEvents.value = emptyList()
                _matchState.value = MatchState.PLAYING
            }

            // Start live loop in background and assign to liveMatchJob
            liveMatchJob = viewModelScope.launch(Dispatchers.Main) {
                for (min in 1..90) {
                    if (_matchState.value != MatchState.PLAYING && _matchState.value != MatchState.PAUSED) {
                        break
                    }
                    if (_matchState.value == MatchState.PAUSED) {
                        // Wait if paused
                        while (_matchState.value == MatchState.PAUSED) {
                            delay(200)
                        }
                    }
                    if (_matchState.value != MatchState.PLAYING) {
                        break
                    }

                    _matchMinute.value = min
                    
                    // IA Tactical reactive changes checking
                    if (min == 55 || min == 70 || min == 80) {
                        // If Home is IA
                        if (!home.isPlayerControlled) {
                            val diff = _matchHomeScore.value - _matchAwayScore.value
                            if (diff < 0 && liveHomeStyle.value != "Ofensiva") {
                                // Losing -> switch to Ofensiva and offensive formation
                                val chosenFormation = listOf("4-3-3", "4-2-4", "3-4-3").random()
                                liveHomeFormation.value = chosenFormation
                                liveHomeStyle.value = "Ofensiva"
                                val aiEvent = GameEngine.MatchEventDetail(
                                    minute = min,
                                    type = "INFO",
                                    teamId = home.id,
                                    description = "📋 TÁTICA DA IA (${home.name}): O técnico muda para $chosenFormation Ofensiva tentando empatar!",
                                    isHomeEvent = true
                                )
                                _matchEvents.value = _matchEvents.value + aiEvent
                                recalculateRemainingEvents()
                            } else if (diff > 0 && min == 70 && liveHomeStyle.value != "Defensiva") {
                                // Winning -> switch to Defensiva and defensive formation
                                val chosenFormation = listOf("5-4-1", "5-3-2").random()
                                liveHomeFormation.value = chosenFormation
                                liveHomeStyle.value = "Defensiva"
                                val aiEvent = GameEngine.MatchEventDetail(
                                    minute = min,
                                    type = "INFO",
                                    teamId = home.id,
                                    description = "📋 TÁTICA DA IA (${home.name}): O técnico fecha o time no $chosenFormation Defensiva para manter a vantagem!",
                                    isHomeEvent = true
                                )
                                _matchEvents.value = _matchEvents.value + aiEvent
                                recalculateRemainingEvents()
                            }
                        }
                        // If Away is IA
                        if (!away.isPlayerControlled) {
                            val diff = _matchAwayScore.value - _matchHomeScore.value
                            if (diff < 0 && liveAwayStyle.value != "Ofensiva") {
                                // Losing -> switch to Ofensiva and offensive formation
                                val chosenFormation = listOf("4-3-3", "4-2-4", "3-4-3").random()
                                liveAwayFormation.value = chosenFormation
                                liveAwayStyle.value = "Ofensiva"
                                val aiEvent = GameEngine.MatchEventDetail(
                                    minute = min,
                                    type = "INFO",
                                    teamId = away.id,
                                    description = "📋 TÁTICA DA IA (${away.name}): O técnico muda para $chosenFormation Ofensiva para buscar o gol!",
                                    isHomeEvent = false
                                )
                                _matchEvents.value = _matchEvents.value + aiEvent
                                recalculateRemainingEvents()
                            } else if (diff > 0 && min == 70 && liveAwayStyle.value != "Defensiva") {
                                // Winning -> switch to Defensiva and defensive formation
                                val chosenFormation = listOf("5-4-1", "5-3-2").random()
                                liveAwayFormation.value = chosenFormation
                                liveAwayStyle.value = "Defensiva"
                                val aiEvent = GameEngine.MatchEventDetail(
                                    minute = min,
                                    type = "INFO",
                                    teamId = away.id,
                                    description = "📋 TÁTICA DA IA (${away.name}): O técnico adota postura $chosenFormation Defensiva segurando o placar!",
                                    isHomeEvent = false
                                )
                                _matchEvents.value = _matchEvents.value + aiEvent
                                recalculateRemainingEvents()
                            }
                        }
                    }

                    // Filter events for this minute from currentMatchEvents dynamically!
                    val activeEvents = currentMatchEvents.filter { it.minute == min }
                    for (event in activeEvents) {
                        if (event.type == "GOAL") {
                            if (event.isHomeEvent) {
                                _matchHomeScore.value += 1
                            } else {
                                _matchAwayScore.value += 1
                            }
                        }
                        
                        _matchEvents.value = _matchEvents.value + event
                    }

                    // Simulated pacing with dynamic speed
                    val delayMillis = when (liveMatchSpeed.value) {
                        "Tempo Real" -> 1600L
                        "1x" -> 800L
                        "2x" -> 400L
                        "3x" -> 200L
                        "4x" -> 80L
                        else -> 800L
                    }
                    delay(delayMillis)
                }

                if (_matchState.value == MatchState.PLAYING) {
                    finishLiveMatch()
                }
            }
        }
    }

    fun pauseLiveMatch() {
        if (_matchState.value == MatchState.PLAYING) {
            _matchState.value = MatchState.PAUSED
        }
    }

    fun resumeLiveMatch() {
        if (_matchState.value == MatchState.PAUSED) {
            _matchState.value = MatchState.PLAYING
        }
    }

    fun skipLiveMatch() {
        liveMatchJob?.cancel() // Stop the background ticks immediately
        viewModelScope.launch(Dispatchers.Default) {
            val fixture = liveMatchFixture
            if (fixture == null) {
                // User has no match this week (resting/of folga)!
                // We should still simulate cpu matches and advance the week!
                simulateCpuMatchesForCurrentWeek()
                processWeekEndEconomicAndEvolution()
                return@launch
            }
            val home = liveMatchHomeTeam ?: return@launch
            val away = liveMatchAwayTeam ?: return@launch

            val isRivalry = (home.rivalTeamId == away.id || away.rivalTeamId == home.id || (home.state == away.state && home.city == away.city))

            // Ensure currentMatchEvents are populated for correct injury and card processing
            if (currentMatchEvents.isEmpty()) {
                currentMatchEvents = GameEngine.simulateMatchDetailed(
                    homeTeam = home,
                    awayTeam = away,
                    homePlayers = liveMatchHomePlayers,
                    awayPlayers = liveMatchAwayPlayers,
                    homeTactics = if (home.isPlayerControlled) playerFormation.value else "4-4-2",
                    homeStyle = if (home.isPlayerControlled) playerStyle.value else "Equilibrado",
                    awayTactics = if (away.isPlayerControlled) playerFormation.value else "4-4-2",
                    awayStyle = if (away.isPlayerControlled) playerStyle.value else "Equilibrado",
                    isRivalry = isRivalry,
                    randomSeed = Random.nextLong()
                )
            }

            val hGoals = currentMatchEvents.count { it.type == "GOAL" && it.isHomeEvent }
            val aGoals = currentMatchEvents.count { it.type == "GOAL" && !it.isHomeEvent }

            withContext(Dispatchers.Main) {
                _matchHomeScore.value = hGoals
                _matchAwayScore.value = aGoals
                _matchMinute.value = 90
                _matchEvents.value = currentMatchEvents // Fill all events so the user can see them
                _matchState.value = MatchState.FINISHED
            }
            
            // Save and proceed
            saveCompletedMatch(fixture.copy(homeScore = hGoals, awayScore = aGoals, isPlayed = true))
        }
    }

    private fun finishLiveMatch() {
        liveMatchJob?.cancel()
        _matchState.value = MatchState.FINISHED
        val fixture = liveMatchFixture ?: return
        saveCompletedMatch(fixture.copy(homeScore = _matchHomeScore.value, awayScore = _matchAwayScore.value, isPlayed = true))
    }

    private fun isKnockoutSingleLeg(f: Fixture): Boolean {
        val comp = f.competitionType
        if (comp == "SUPER_COPA" || comp == "RECOPA") return true
        if ((comp.startsWith("CONTINENTAL_") || comp == "LIBERTADORES" || comp == "SULAMERICANA") && f.week == 36) return true
        if (comp == "WORLD" && f.week == 38) return true
        if (comp == "ESTADUAL" && f.week in listOf(2, 5, 8, 11, 14)) return true
        if (comp == "COPA" && f.week in listOf(3, 7, 11, 15)) return true
        return false
    }

    private fun saveCompletedMatch(updatedFixture: Fixture) {
        viewModelScope.launch(Dispatchers.Default) {
            var fixToSave = updatedFixture
            if (fixToSave.homeScore != null && fixToSave.homeScore == fixToSave.awayScore && isKnockoutSingleLeg(fixToSave) && fixToSave.homePenalties == null) {
                var hpCount = 0; var apCount = 0
                while (hpCount == apCount) {
                    hpCount = Random.nextInt(3, 6)
                    apCount = Random.nextInt(3, 6)
                }
                fixToSave = fixToSave.copy(homePenalties = hpCount, awayPenalties = apCount)
            }
            withContext(Dispatchers.IO) {
                repo.updateFixture(fixToSave)
            }

            // Process stats, injuries, and suspensions for this played user fixture!
            processMatchEventsAndStats(fixToSave, currentMatchEvents)
            currentMatchEvents = emptyList()

            val save = withContext(Dispatchers.IO) { repo.getGameSave() }
            if (save != null) {
                val remainingFixtures = withContext(Dispatchers.IO) {
                    repo.getFixturesForWeek(save.currentSeason, save.currentWeek)
                }.filter { !it.isPlayed && (it.homeTeamId == save.playerTeamId || it.awayTeamId == save.playerTeamId) }
                if (remainingFixtures.isEmpty()) {
                    // Simulate the rest of CPU games for the current week
                    simulateCpuMatchesForCurrentWeek()
                    
                    // Advance finances and update player states
                    processWeekEndEconomicAndEvolution()
                }
            } else {
                simulateCpuMatchesForCurrentWeek()
                processWeekEndEconomicAndEvolution()
            }
        }
    }

    private suspend fun processMatchEventsAndStats(fixture: Fixture, events: List<GameEngine.MatchEventDetail>) {
        val homePlayers = repo.getPlayersByTeam(fixture.homeTeamId)
        val awayPlayers = repo.getPlayersByTeam(fixture.awayTeamId)
        val allPlayers = homePlayers + awayPlayers

        val updatedPlayersMap = mutableMapOf<Long, Player>()

        fun getPlayerForUpdate(id: Long): Player? {
            if (updatedPlayersMap.containsKey(id)) return updatedPlayersMap[id]
            val original = allPlayers.find { it.id == id }
            if (original != null) {
                updatedPlayersMap[id] = original
                return original
            }
            return null
        }

        // 1. Mark appearances for active players
        // We assume the top XI available (uninjured, unsuspended) players are starting
        fun getStarters(players: List<Player>): List<Player> {
            val available = players.filter { it.injuryWeeksRemaining == 0 && it.suspensionWeeksRemaining == 0 }
            val gk = available.filter { it.position == "GOL" }.maxByOrNull { it.force }
            val dfs = available.filter { it.position == "ZAG" || it.position == "LAT" }.sortedByDescending { it.force }.take(4)
            val mfs = available.filter { it.position == "VOL" || it.position == "MEI" }.sortedByDescending { it.force }.take(4)
            val fwds = available.filter { it.position == "ATA" }.sortedByDescending { it.force }.take(2)
            
            val starters = mutableListOf<Player>()
            gk?.let { starters.add(it) }
            starters.addAll(dfs)
            starters.addAll(mfs)
            starters.addAll(fwds)

            if (starters.size < 11) {
                val remaining = available.filter { it !in starters }.sortedByDescending { it.force }.take(11 - starters.size)
                starters.addAll(remaining)
            }
            return starters
        }

        val homeStarters = getStarters(homePlayers)
        val awayStarters = getStarters(awayPlayers)

        val homeGoals = fixture.homeScore ?: 0
        val awayGoals = fixture.awayScore ?: 0

        // Determine scorers and assist providers
        val homeScorersList = events.filter { it.type == "GOAL" && it.isHomeEvent }.mapNotNull { it.scorerId }
        val awayScorersList = events.filter { it.type == "GOAL" && !it.isHomeEvent }.mapNotNull { it.scorerId }

        // Generate assists
        val homeAssistMap = mutableMapOf<Long, Int>()
        homeScorersList.forEach { scorerId ->
            if (Random.nextDouble() < 0.75) { // 75% chance goal has assist
                val eligible = homeStarters.filter { it.id != scorerId && it.position != "GOL" }
                if (eligible.isNotEmpty()) {
                    // Prefer MEI/LAT/ATA for assists
                    val assistProvider = eligible.sortedByDescending { 
                        when (it.position) {
                            "MEI" -> 4
                            "LAT", "ATA" -> 3
                            "VOL" -> 2
                            else -> 1
                        } + Random.nextInt(1, 5)
                    }.first()
                    homeAssistMap[assistProvider.id] = (homeAssistMap[assistProvider.id] ?: 0) + 1
                }
            }
        }

        val awayAssistMap = mutableMapOf<Long, Int>()
        awayScorersList.forEach { scorerId ->
            if (Random.nextDouble() < 0.75) {
                val eligible = awayStarters.filter { it.id != scorerId && it.position != "GOL" }
                if (eligible.isNotEmpty()) {
                    val assistProvider = eligible.sortedByDescending { 
                        when (it.position) {
                            "MEI" -> 4
                            "LAT", "ATA" -> 3
                            "VOL" -> 2
                            else -> 1
                        } + Random.nextInt(1, 5)
                    }.first()
                    awayAssistMap[assistProvider.id] = (awayAssistMap[assistProvider.id] ?: 0) + 1
                }
            }
        }

        fun updateStarterStats(p: Player, isHome: Boolean) {
            val pUp = getPlayerForUpdate(p.id) ?: return
            
            // Stats counts
            val goals = events.count { it.type == "GOAL" && it.playerId == p.id }
            val assists = if (isHome) (homeAssistMap[p.id] ?: 0) else (awayAssistMap[p.id] ?: 0)
            
            val tackles = when (p.position) {
                "ZAG", "LAT" -> Random.nextInt(2, 6)
                "VOL" -> Random.nextInt(2, 5)
                "MEI" -> Random.nextInt(1, 3)
                "ATA" -> Random.nextInt(0, 2)
                else -> 0
            }
            
            val saves = if (p.position == "GOL") {
                val opponentGoals = if (isHome) awayGoals else homeGoals
                (Random.nextInt(2, 6) + (opponentGoals / 2)).coerceIn(1, 9)
            } else 0

            // Rating calculation
            val teamGoals = if (isHome) homeGoals else awayGoals
            val oppGoals = if (isHome) awayGoals else homeGoals
            
            var matchRating = 6.0 + Random.nextDouble(0.0, 0.8)
            
            // Team performance impact
            if (teamGoals > oppGoals) {
                matchRating += 1.0 + Random.nextDouble(0.0, 0.4)
            } else if (teamGoals < oppGoals) {
                matchRating -= 0.8 - Random.nextDouble(0.0, 0.3)
            } else {
                matchRating += 0.2 + Random.nextDouble(-0.1, 0.2)
            }

            // Individual actions impact
            matchRating += goals * 1.5
            matchRating += assists * 1.0
            matchRating += tackles * 0.1
            
            if (p.position == "GOL") {
                matchRating += saves * 0.15
                if (oppGoals == 0) {
                    matchRating += 1.5
                } else if (oppGoals == 1) {
                    matchRating += 0.5
                } else if (oppGoals >= 3) {
                    matchRating -= 1.0
                }
            }

            // Cards impact
            val hasYellow = events.any { it.type == "CARD_YELLOW" && it.playerId == p.id }
            val hasRed = events.any { it.type == "CARD_RED" && it.playerId == p.id }
            if (hasYellow) matchRating -= 0.5
            if (hasRed) matchRating -= 1.8

            matchRating = matchRating.coerceIn(4.0, 10.0)

            // Update player model
            val nextMaxHistoricalForce = if (pUp.maxHistoricalForce == 0) pUp.force else pUp.maxHistoricalForce.coerceAtLeast(pUp.force)
            
            updatedPlayersMap[p.id] = pUp.copy(
                careerApps = pUp.careerApps + 1,
                careerGoals = pUp.careerGoals + goals,
                careerAssists = pUp.careerAssists + assists,
                careerTackles = pUp.careerTackles + tackles,
                careerSaves = pUp.careerSaves + saves,
                ratingSum = pUp.ratingSum + matchRating,
                ratingCount = pUp.ratingCount + 1,
                maxHistoricalForce = nextMaxHistoricalForce
            )
        }

        for (p in homeStarters) {
            updateStarterStats(p, isHome = true)
        }
        for (p in awayStarters) {
            updateStarterStats(p, isHome = false)
        }

        // 2. Process events (yellow cards, red cards, injuries)
        for (event in events) {
            val pId = event.playerId ?: continue
            val player = getPlayerForUpdate(pId) ?: continue

            when (event.type) {
                "CARD_YELLOW" -> {
                    val nextYellow = player.yellowCardsAccumulated + 1
                    if (nextYellow >= 3) {
                        updatedPlayersMap[pId] = player.copy(
                            yellowCardsAccumulated = 0,
                            suspensionWeeksRemaining = 2
                        )
                    } else {
                        updatedPlayersMap[pId] = player.copy(yellowCardsAccumulated = nextYellow)
                    }
                }
                "CARD_RED" -> {
                    updatedPlayersMap[pId] = player.copy(suspensionWeeksRemaining = 2)
                }
                "INJURY" -> {
                    val injuryWeeks = Random.nextInt(1, 5) // 1 to 4 weeks
                    updatedPlayersMap[pId] = player.copy(injuryWeeksRemaining = injuryWeeks)
                }
            }
        }

        if (updatedPlayersMap.isNotEmpty()) {
            repo.updatePlayers(updatedPlayersMap.values.toList())
        }
    }

    private suspend fun simulateCpuMatchesForCurrentWeek() = withContext(Dispatchers.Default) {
        val save = withContext(Dispatchers.IO) { repo.getGameSave() } ?: return@withContext
        val cpuFixtures = withContext(Dispatchers.IO) { repo.getFixturesForWeek(save.currentSeason, save.currentWeek) }
            .filter { !it.isPlayed && it.homeTeamId != save.playerTeamId && it.awayTeamId != save.playerTeamId }

        if (cpuFixtures.isEmpty()) return@withContext

        val dbTeams = withContext(Dispatchers.IO) { repo.getAllTeams() }
        val allPlayers = withContext(Dispatchers.IO) { repo.getAllPlayers() }
        val playersByTeamMap = allPlayers.groupBy { it.teamId }
        val updatedPlayersMap = mutableMapOf<Long, Player>()
        val updatedFixtures = mutableListOf<Fixture>()

        for (fixture in cpuFixtures) {
            val home = dbTeams.find { it.id == fixture.homeTeamId } ?: GlobalFootballSystem.getVirtualTeam(fixture.homeTeamId)
            val away = dbTeams.find { it.id == fixture.awayTeamId } ?: GlobalFootballSystem.getVirtualTeam(fixture.awayTeamId)

            val homePls = playersByTeamMap[home.id] ?: emptyList()
            val awayPls = playersByTeamMap[away.id] ?: emptyList()

            val isRivalry = (home.rivalTeamId == away.id || away.rivalTeamId == home.id || (home.state == away.state && home.city == away.city))

            val (hG, aG) = GameEngine.simulateMatchInstant(
                homeTeam = home,
                awayTeam = away,
                homePlayers = homePls,
                awayPlayers = awayPls,
                isRivalry = isRivalry
            )

            var hP: Int? = null
            var aP: Int? = null
            if (hG == aG && isKnockoutSingleLeg(fixture)) {
                var hpCount = 0; var apCount = 0
                while (hpCount == apCount) {
                    hpCount = Random.nextInt(3, 6)
                    apCount = Random.nextInt(3, 6)
                }
                hP = hpCount
                aP = apCount
            }

            val updatedFix = fixture.copy(homeScore = hG, awayScore = aG, homePenalties = hP, awayPenalties = aP, isPlayed = true)
            updatedFixtures.add(updatedFix)

            fastProcessCpuMatchStats(updatedFix, homePls, awayPls, updatedPlayersMap)
        }

        withContext(Dispatchers.IO) {
            repo.runInTransaction {
                if (updatedFixtures.isNotEmpty()) {
                    repo.updateFixtures(updatedFixtures)
                }
                if (updatedPlayersMap.isNotEmpty()) {
                    repo.updatePlayers(updatedPlayersMap.values.toList())
                }
            }
        }
    }

    private fun calculateFastCpuScore(homeRating: Int, awayRating: Int, isRivalry: Boolean): Pair<Int, Int> {
        val homeAdvantage = 4
        val diff = (homeRating + homeAdvantage) - awayRating
        val homeProb = (0.45 + (diff * 0.015)).coerceIn(0.15, 0.80)
        val awayProb = (0.30 - (diff * 0.012)).coerceIn(0.10, 0.65)

        val rand = Random.nextDouble()
        return when {
            rand < homeProb -> {
                val h = Random.nextInt(1, 4) + if (diff > 15) 1 else 0
                val a = Random.nextInt(0, minOf(h, 2))
                Pair(h, a)
            }
            rand < homeProb + awayProb -> {
                val a = Random.nextInt(1, 4) + if (diff < -15) 1 else 0
                val h = Random.nextInt(0, minOf(a, 2))
                Pair(h, a)
            }
            else -> {
                val drawGoals = Random.nextInt(0, 3)
                Pair(drawGoals, drawGoals)
            }
        }
    }

    private fun fastProcessCpuMatchStats(
        fixture: Fixture,
        homePlayers: List<Player>,
        awayPlayers: List<Player>,
        updatedPlayersMap: MutableMap<Long, Player>
    ) {
        val hG = fixture.homeScore ?: 0
        val aG = fixture.awayScore ?: 0

        fun getPlayer(id: Long, originalList: List<Player>): Player? {
            if (updatedPlayersMap.containsKey(id)) return updatedPlayersMap[id]
            return originalList.find { it.id == id }
        }

        if (hG > 0 && homePlayers.isNotEmpty()) {
            val forwardsAndMids = homePlayers.filter { it.position == "ATA" || it.position == "MEI" }
            val candidates = if (forwardsAndMids.isNotEmpty()) forwardsAndMids else homePlayers
            repeat(hG) {
                val scorer = candidates.random()
                val current = getPlayer(scorer.id, homePlayers) ?: scorer
                updatedPlayersMap[scorer.id] = current.copy(
                    careerGoals = current.careerGoals + 1,
                    careerApps = current.careerApps + 1
                )
            }
        }

        if (aG > 0 && awayPlayers.isNotEmpty()) {
            val forwardsAndMids = awayPlayers.filter { it.position == "ATA" || it.position == "MEI" }
            val candidates = if (forwardsAndMids.isNotEmpty()) forwardsAndMids else awayPlayers
            repeat(aG) {
                val scorer = candidates.random()
                val current = getPlayer(scorer.id, awayPlayers) ?: scorer
                updatedPlayersMap[scorer.id] = current.copy(
                    careerGoals = current.careerGoals + 1,
                    careerApps = current.careerApps + 1
                )
            }
        }

        if (Random.nextDouble() < 0.08 && homePlayers.isNotEmpty()) {
            val p = homePlayers.random()
            val current = getPlayer(p.id, homePlayers) ?: p
            updatedPlayersMap[p.id] = current.copy(
                yellowCardsAccumulated = current.yellowCardsAccumulated + 1
            )
        }
        if (Random.nextDouble() < 0.08 && awayPlayers.isNotEmpty()) {
            val p = awayPlayers.random()
            val current = getPlayer(p.id, awayPlayers) ?: p
            updatedPlayersMap[p.id] = current.copy(
                yellowCardsAccumulated = current.yellowCardsAccumulated + 1
            )
        }
    }

    private suspend fun processWeekEndEconomicAndEvolution() {
        val save = repo.getGameSave() ?: return
        val plTeam = repo.getTeam(save.playerTeamId) ?: return

        // 1. Calculate gate receipts if home game
        var revenue = 0L
        val weekFixtures = repo.getFixturesForWeek(save.currentSeason, save.currentWeek)
        val plFixture = weekFixtures.find { it.isPlayed && (it.homeTeamId == save.playerTeamId || it.awayTeamId == save.playerTeamId) } ?: weekFixtures.find { it.homeTeamId == save.playerTeamId || it.awayTeamId == save.playerTeamId }

        if (plFixture != null && plFixture.homeTeamId == save.playerTeamId) {
            // Home match! Compute attendance
            val baseAttendanceRate = 0.4 + (save.coachReputation / 200.0)
            val priceFactor = (1.5 - ((save.ticketPrice - 30.0) * 0.012)).coerceIn(0.35, 1.5)
            val maxCap = maxOf(1000, save.stadiumCapacity)
            val minCap = minOf(1000, maxCap)
            val finalAttendance = (save.stadiumCapacity * baseAttendanceRate * priceFactor)
                .toInt().coerceIn(minCap, maxCap)
            
            revenue += (finalAttendance * save.ticketPrice * 2.0).toLong() // Doubled ticket receipts
        }

        // 1.5 Sócio Torcedores dynamics and revenue
        var socioDelta = 0
        if (plFixture != null && plFixture.isPlayed) {
            val isHome = plFixture.homeTeamId == save.playerTeamId
            val pGoals = if (isHome) (plFixture.homeScore ?: 0) else (plFixture.awayScore ?: 0)
            val oGoals = if (isHome) (plFixture.awayScore ?: 0) else (plFixture.homeScore ?: 0)
            
            socioDelta = if (pGoals > oGoals) {
                val percentageGained = 0.02 + (pGoals - oGoals) * 0.01
                (save.socioTorcedoresCount * percentageGained).toInt().coerceAtLeast(100)
            } else if (pGoals == oGoals) {
                if (isHome) {
                    -(save.socioTorcedoresCount * 0.005).toInt()
                } else {
                    (save.socioTorcedoresCount * 0.005).toInt().coerceAtLeast(20)
                }
            } else {
                -(save.socioTorcedoresCount * (0.01 + (oGoals - pGoals) * 0.005)).toInt()
            }
        } else {
            socioDelta = if (save.coachReputation > 50) {
                (save.coachReputation - 50) * 4
            } else {
                -((50 - save.coachReputation) * 4)
            }
        }
        val updatedSocioCount = (save.socioTorcedoresCount + socioDelta).coerceIn(500, 200000)
        val socioRevenue = (updatedSocioCount * 45.0).toLong() // R$ 45 per member weekly (increased from 24L)
        revenue += socioRevenue

        // 2. Weekly Sponsor income (progressive with coach reputation if active)
        val sponsorIncome = if (save.sponsorWeeksRemaining > 0) {
            (300000.0 + (save.coachReputation * 15000.0)).toLong()
        } else {
            save.sponsorWeekly
        }
        revenue += sponsorIncome

        // 3. Weekly Player Wages expense (emergency 18% adjustment)
        val roster = repo.getPlayersByTeam(save.playerTeamId)
        val wageExpense = (roster.sumOf { it.salary } * 0.18).toLong()

        // 4. Loan Interest expense (if any)
        var loanCost = 0L
        if (save.loanAmount > 0) {
            loanCost = (save.loanAmount * 0.002).toLong() // 0.2% interest per week (reduced from 0.5%)
        }

        // 5. Sponsor timer tick & update
        var updatedSponsorName = save.sponsorName
        var updatedSponsorWeeks = save.sponsorWeeksRemaining
        var updatedSponsorWeekly = save.sponsorWeekly
        if (updatedSponsorWeeks > 0) {
            updatedSponsorWeeks--
            if (updatedSponsorWeeks == 0) {
                updatedSponsorName = "Nenhum"
                updatedSponsorWeekly = 200000L // Default base sponsor income (doubled from 100000L)
            }
        }

        // 6. Youth Academy Weekly Maintenance & Investment
        val academyMaintenance = when (save.academyLevel) {
            2 -> 25000L
            3 -> 50000L
            else -> 10000L
        }
        val academyWeeklyCost = academyMaintenance + save.academyWeeklyInvestment

        // Operational/overhead costs per division (stadium utilities, travel, coaching staff, etc.)
        val overheadCost = when (plTeam.division) {
            1 -> 500000L
            2 -> 150000L
            3 -> 50000L
            else -> 15000L
        }

        val netIncome = revenue - wageExpense - loanCost - academyWeeklyCost - overheadCost
        val newBalance = save.bankBalance + netIncome

        // 7. Evolve and refill Youth Academy prospects
        var updatedAcademyProspects = save.academyProspects
        try {
            val prospectsList = parseProspects(save.academyProspects).toMutableList()
            // Evolve existing prospects
            val evolvedList = prospectsList.map { p ->
                val growthChance = 0.15 + (save.academyLevel * 0.05) + (save.academyWeeklyInvestment.toDouble() / 150000.0)
                var currentForce = p.force
                if (Random.nextDouble() < growthChance && currentForce < p.potential) {
                    currentForce = (currentForce + 1).coerceAtMost(99)
                }
                val ageUpChance = 0.01
                val currentAge = if (Random.nextDouble() < ageUpChance && p.age < 18) p.age + 1 else p.age
                p.copy(force = currentForce, age = currentAge)
            }.toMutableList()

            // Refill empty spots if capacity allows
            val maxSpots = when (save.academyLevel) {
                2 -> 3
                3 -> 4
                else -> 2
            }
            if (evolvedList.size < maxSpots) {
                val refillChance = 0.20 + (save.academyLevel * 0.05)
                if (Random.nextDouble() < refillChance) {
                    val countryInfo = DefaultData.getCountryInfo(_selectedCountry.value)
                    val pName = "${countryInfo.firstNames.random()} ${countryInfo.lastNames.random()}"
                    val pPos = listOf("GOL", "ZAG", "LAT", "VOL", "MEI", "ATA").random()
                    val pAge = Random.nextInt(15, 17)
                    // Level impacts starting force and potential
                    val baseForce = 35 + (save.academyLevel * 3)
                    val pForce = Random.nextInt(baseForce, baseForce + 8)
                    val pPot = pForce + Random.nextInt(15, 28)
                    evolvedList.add(AcademyProspect(pName, pAge, pPos, pForce, pPot))
                }
            }
            updatedAcademyProspects = serializeProspects(evolvedList)
        } catch (e: Exception) {
            // Safe fallback on serialization errors
        }

        // 12.6 Installment deductions (calculated early to know if salary adjustment triggers)
        var finalBalance = newBalance
        var installmentWeeklyDeduction = save.installmentWeeklyDeduction
        var installmentWeeksRemaining = save.installmentWeeksRemaining
        if (installmentWeeksRemaining > 0) {
            finalBalance -= installmentWeeklyDeduction
            installmentWeeksRemaining--
            if (installmentWeeksRemaining == 0) {
                installmentWeeklyDeduction = 0L
            }
        }

        var activeNewsTitle: String? = null
        var activeNewsDesc: String? = null

        // 12.10 Economic Drainage check pre-calculated for unified update
        val shouldTriggerSalaryAdjustment = finalBalance > 150000000L && Random.nextBoolean()
        if (finalBalance > 150000000L) {
            if (shouldTriggerSalaryAdjustment) {
                activeNewsTitle = "Aumento Salarial Forçado! 💸"
                activeNewsDesc = "Para conter a insatisfação do elenco milionário, a diretoria impôs um reajuste forçado de 15% em todas as folhas salariais profissionais."
            } else {
                activeNewsTitle = "Reforma Geral no CT 🏗️"
                activeNewsDesc = "O corpo de bombeiros e a vigilância sanitária exigiram uma reforma geral nas instalações das categorias de base e do CT profissional, custando R$ 25.000.000."
                finalBalance -= 25000000L
            }
        }

        // 12.8 Decrement global scout reveal weeks remaining
        var globalScoutWeeks = if (save.globalScoutRevealWeeksRemaining > 0) {
            save.globalScoutRevealWeeksRemaining - 1
        } else {
            0
        }

        // 12.9 Random global scout event chance (5% chance of selection announcement)
        if (globalScoutWeeks == 0 && Random.nextDouble() < 0.05) {
            globalScoutWeeks = 3
            activeNewsTitle = "Convocação para a Seleção! 🇧🇷"
            activeNewsDesc = "A lista da Seleção foi divulgada! Todos os olheiros do mundo estão atentos e os atributos de todos os jogadores do mercado foram revelados temporariamente por 3 rodadas!"
        }

        // 9. Unified Player State Update (evolution, stamina, contracts, loans, scout levels, and salary adjustments)
        val allPls = repo.getAllPlayers()
        val coachBoost = save.hasHiredCoach
        val physioBoost = save.hasHiredPhysio
        val updatedPlayers = allPls.map { p ->
            var newEnergy = p.energy
            var newForce = p.force
            var newMoral = p.moral

            // Energy restoration (bench restores energy, playing drains it)
            val isPlayerOfActiveTeam = (p.teamId == save.playerTeamId)
            val isAvailable = p.injuryWeeksRemaining == 0 && p.suspensionWeeksRemaining == 0
            val playsThisWeek = if (isAvailable) {
                if (isPlayerOfActiveTeam) {
                    p.energy > 50
                } else {
                    Random.nextBoolean()
                }
            } else {
                false
            }

            if (isPlayerOfActiveTeam && _infiniteStaminaEnabled.value) {
                newEnergy = 100
            } else {
                if (playsThisWeek) {
                    newEnergy = (newEnergy - Random.nextInt(15, 25)).coerceAtLeast(10)
                } else {
                    newEnergy = (newEnergy + Random.nextInt(20, 35)).coerceAtMost(100)
                }
            }

            // Enhanced In-Season Evolution Logic for all players
            var finishing = p.finishing
            var passing = p.passing
            var pace = p.pace
            var strength = p.strength
            var vision = p.vision
            var defense = p.defense
            var maxHist = p.maxHistoricalForce

            if (p.force < 99) {
                val baseEvolChance = when {
                    p.age <= 21 -> 0.18
                    p.age <= 25 -> 0.12
                    p.age <= 28 -> 0.05
                    else -> 0.01
                }
                var multiplier = 1.0
                if (isPlayerOfActiveTeam) {
                    if (coachBoost) multiplier += 0.15
                    multiplier += (save.academyLevel * 0.10)
                }
                if (playsThisWeek) multiplier += 0.20
                if (p.isFromAcademy) multiplier += 0.25

                if (Random.nextDouble() < (baseEvolChance * multiplier)) {
                    newForce = (p.force + 1).coerceAtMost(99)
                    maxHist = maxOf(maxHist, newForce)
                    when (p.position) {
                        "ATA" -> { finishing = (finishing + 1).coerceAtMost(99); pace = (pace + 1).coerceAtMost(99) }
                        "MEI" -> { passing = (passing + 1).coerceAtMost(99); vision = (vision + 1).coerceAtMost(99) }
                        "VOL", "LAT" -> { passing = (passing + 1).coerceAtMost(99); defense = (defense + 1).coerceAtMost(99) }
                        "ZAG" -> { defense = (defense + 1).coerceAtMost(99); strength = (strength + 1).coerceAtMost(99) }
                        "GOL" -> { defense = (defense + 1).coerceAtMost(99) }
                    }
                }
            }

            // Physiotherapist acceleration (injured players recover faster)
            var newInjury = if (p.injuryWeeksRemaining > 0) p.injuryWeeksRemaining - 1 else 0
            if (p.injuryWeeksRemaining > 0 && physioBoost && Random.nextDouble() < 0.20) {
                newInjury = (newInjury - 1).coerceAtLeast(0)
            }
            
            // Suspension decrement (correctly decreases!)
            val newSuspension = if (p.suspensionWeeksRemaining > 0) p.suspensionWeeksRemaining - 1 else 0

            // Contract duration check (tick down for player team only)
            val newContractWeeks = if (isPlayerOfActiveTeam) {
                (p.contractDurationWeeks - 1).coerceAtLeast(0)
            } else {
                p.contractDurationWeeks
            }

            // Loan updates (decrement remaining loan weeks and return if expired)
            var nextIsOnLoan = p.isOnLoan
            var nextLoanWeeks = p.loanWeeksRemaining
            var nextTeamId = p.teamId
            if (p.isOnLoan && p.loanWeeksRemaining > 0) {
                val nextWeeks = p.loanWeeksRemaining - 1
                if (nextWeeks == 0) {
                    nextIsOnLoan = false
                    nextLoanWeeks = 0
                    nextTeamId = p.originalTeamId
                } else {
                    nextLoanWeeks = nextWeeks
                }
            }

            // Scouted levels check (Update scouted levels for pending players)
            val nextScoutedLevel = if (p.scoutedLevel < 0) -p.scoutedLevel else p.scoutedLevel

            // Salary adjustment check
            val nextSalary = if (isPlayerOfActiveTeam && shouldTriggerSalaryAdjustment) {
                (p.salary * 1.15).toLong()
            } else {
                p.salary
            }

            p.copy(
                energy = newEnergy,
                force = newForce,
                maxHistoricalForce = maxHist,
                finishing = finishing,
                passing = passing,
                pace = pace,
                strength = strength,
                vision = vision,
                defense = defense,
                moral = newMoral,
                injuryWeeksRemaining = newInjury,
                suspensionWeeksRemaining = newSuspension,
                contractDurationWeeks = newContractWeeks,
                isOnLoan = nextIsOnLoan,
                loanWeeksRemaining = nextLoanWeeks,
                teamId = nextTeamId,
                scoutedLevel = nextScoutedLevel,
                salary = nextSalary
            )
        }
        repo.updatePlayers(updatedPlayers)

        // 10. Handle next cup round generation
        if (_selectedCountry.value == "Brasil") {
            handleBrazilianProgression(save)
        } else {
            // EFL Carabao Cup (ESTADUAL) Knockout Progression (Weeks 2 -> 5 -> 8 -> 11 -> 14)
            if (save.currentWeek == 2) {
                generateNextKnockoutRound(save.currentSeason, 2, 5, "ESTADUAL")
            } else if (save.currentWeek == 5) {
                generateNextKnockoutRound(save.currentSeason, 5, 8, "ESTADUAL")
            } else if (save.currentWeek == 8) {
                generateNextKnockoutRound(save.currentSeason, 8, 11, "ESTADUAL")
            } else if (save.currentWeek == 11) {
                generateNextKnockoutRound(save.currentSeason, 11, 14, "ESTADUAL")
            } else if (save.currentWeek == 14) {
                // Record Historical Record for Carabao Cup (ESTADUAL)
                val completedFixtures = repo.getFixturesForWeek(save.currentSeason, 14)
                    .filter { it.competitionType == "ESTADUAL" }
                if (completedFixtures.isNotEmpty()) {
                    val f = completedFixtures[0]
                    val hG = f.homeScore ?: 0
                    val aG = f.awayScore ?: 0
                    val championId = if (hG > aG) f.homeTeamId else if (aG > hG) f.awayTeamId else {
                        val hP = f.homePenalties ?: 0
                        val aP = f.awayPenalties ?: 0
                        if (hP > aP) f.homeTeamId else if (aP > hP) f.awayTeamId else f.homeTeamId
                    }
                    val runnerUpId = if (championId == f.homeTeamId) f.awayTeamId else f.homeTeamId
                    val dbTeams = repo.getAllTeams()
                    val champ = dbTeams.find { it.id == championId }?.name ?: "Nenhum"
                    val run = dbTeams.find { it.id == runnerUpId }?.name ?: "Nenhum"
                    
                    val record = HistoricalRecord(
                        season = save.currentSeason,
                        competitionName = DefaultData.getCompetitionName("ESTADUAL", _selectedCountry.value),
                        championTeamName = champ,
                        runnerUpTeamName = run,
                        topScorerName = "Sem Gols",
                        topScorerGoals = 0,
                        topScorerTeam = "Nenhum"
                    )
                    saveHistoricalRecord(record)
                }
            }

            // FA Cup (COPA) and FIFA Club World Cup (WORLD_CUP) progression
            if (save.currentWeek in 28..31) {
                generateNextKnockoutRound(save.currentSeason, save.currentWeek, save.currentWeek + 1, "COPA")
            }
            if (save.currentWeek == 37) {
                generateNextKnockoutRound(save.currentSeason, save.currentWeek, save.currentWeek + 1, "WORLD_CUP")
            }
        }
        handleConmebolProgression(save)

        // 11. Sacking and career offers check
        var coachRep = save.coachReputation
        if (plFixture != null && plFixture.isPlayed) {
            val isWin = (plFixture.homeTeamId == save.playerTeamId && (plFixture.homeScore ?: 0) > (plFixture.awayScore ?: 0)) ||
                    (plFixture.awayTeamId == save.playerTeamId && (plFixture.awayScore ?: 0) > (plFixture.homeScore ?: 0))
            val isLoss = (plFixture.homeTeamId == save.playerTeamId && (plFixture.homeScore ?: 0) < (plFixture.awayScore ?: 0)) ||
                    (plFixture.awayTeamId == save.playerTeamId && (plFixture.awayScore ?: 0) < (plFixture.homeScore ?: 0))
            
            // Adjust coach reputation
            if (isWin) coachRep = (coachRep + 2).coerceAtMost(100)
            if (isLoss) coachRep = (coachRep - 2).coerceAtLeast(0)

            // Generate job offers occasionally if coach reputation grows
            if (Random.nextDouble() < 0.15) {
                generateJobOffers(coachRep, save.playerTeamId)
            }
        }

        // 13. Advance Week or complete Season
        var nextWeek = save.currentWeek + 1
        var nextSeason = save.currentSeason
        var isGameOver = save.isGameOver

        if (nextWeek > 45) {
            // End of season! Process promotions and relegation
            processSeasonEndStandingsAndReset()
            nextWeek = 1
            nextSeason += 1
        }

        val latestSave = repo.getGameSave() ?: save
        repo.saveGameSave(
            latestSave.copy(
                currentWeek = nextWeek,
                currentSeason = nextSeason,
                bankBalance = if (nextWeek == 1) latestSave.bankBalance else finalBalance,
                coachReputation = coachRep,
                isGameOver = isGameOver,
                sponsorName = updatedSponsorName,
                sponsorWeeksRemaining = updatedSponsorWeeks,
                sponsorWeekly = updatedSponsorWeekly,
                academyProspects = updatedAcademyProspects,
                socioTorcedoresCount = updatedSocioCount,
                globalScoutRevealWeeksRemaining = globalScoutWeeks,
                activeNewsTitle = activeNewsTitle,
                activeNewsDesc = activeNewsDesc,
                installmentWeeklyDeduction = installmentWeeklyDeduction,
                installmentWeeksRemaining = installmentWeeksRemaining
            )
        )

        if (_autoLineupEnabled.value) {
            autoLineup(save.playerTeamId).join()
        } else {
            autoReplaceSuspendedAndInjuredPlayers(save.playerTeamId).join()
        }

        // Generate incoming transfer offers for the player's roster if the transfer window is open
        generateIncomingOffersIfWindowOpen()
        if (nextWeek == 1) {
            triggerAutoSave("fim_temporada")
        }
    }

    private suspend fun generateNextKnockoutRound(season: Int, completedWeek: Int, nextWeek: Int, compType: String) {
        val completedFixtures = repo.getFixturesForWeek(season, completedWeek)
            .filter { it.competitionType == compType }

        if (completedFixtures.isEmpty()) return

        val winners = completedFixtures.map { f ->
            val hG = f.homeScore ?: 0
            val aG = f.awayScore ?: 0
            if (hG > aG) f.homeTeamId 
            else if (aG > hG) f.awayTeamId
            else {
                val hP = f.homePenalties ?: 0
                val aP = f.awayPenalties ?: 0
                if (hP > aP) f.homeTeamId
                else if (aP > hP) f.awayTeamId
                else if (Random.nextBoolean()) f.homeTeamId else f.awayTeamId
            }
        }

        if (winners.size >= 2) {
            val nextRoundFixtures = generateKnockoutFixtures(winners.shuffled(), season, nextWeek, compType)
            repo.saveFixtures(nextRoundFixtures)
        }
    }

    private suspend fun generateJobOffers(coachRep: Int, currentPlayerTeamId: Long) {
        val teams = repo.getAllTeams().filter { it.id != currentPlayerTeamId }
        val eligibleTeams = teams.filter { t ->
            val ratingReq = coachRep * 1.2
            t.rating <= ratingReq
        }.shuffled().take(2)

        val hierarchy = LeagueHierarchyLoader.getHierarchyForCountry(_selectedCountry.value)
        val offers = eligibleTeams.map { t ->
            val divName = hierarchy.divisions.find { it.divisionLevel == t.division }?.name ?: "Divisão ${t.division}"
            CoachOffer(
                teamId = t.id,
                teamName = t.name,
                rating = t.rating,
                weeklySalary = (t.rating * 1500L),
                description = "O ${t.name} ($divName) quer você como técnico!"
            )
        }
        repo.deleteOffers()
        repo.saveOffers(offers)
    }

    private suspend fun processSeasonEndStandingsAndReset() {
        // Calculate the actual final standings of each division based on completed fixtures!
        val teams = repo.getAllTeams()
        val allFixtures = repo.getAllFixtures()
        val updatedTeams = teams.toMutableList()

        val hierarchy = LeagueHierarchyLoader.getHierarchyForCountry(_selectedCountry.value)

        class TempStanding(val teamId: Long) {
            var pts = 0
            var w = 0
            var gf = 0
            var ga = 0
        }

        val teamStandings = teams.associate { it.id to TempStanding(it.id) }
        val leagueFixtures = allFixtures.filter { it.isPlayed && it.competitionType.startsWith("SERIE_") }

        for (f in leagueFixtures) {
            val homeTemp = teamStandings[f.homeTeamId]
            val awayTemp = teamStandings[f.awayTeamId]
            if (homeTemp != null && awayTemp != null) {
                val hG = f.homeScore ?: 0
                val aG = f.awayScore ?: 0

                homeTemp.gf += hG
                homeTemp.ga += aG
                awayTemp.gf += aG
                awayTemp.ga += hG

                when {
                    hG > aG -> {
                        homeTemp.pts += 3
                        homeTemp.w += 1
                    }
                    aG > hG -> {
                        awayTemp.pts += 3
                        awayTemp.w += 1
                    }
                    else -> {
                        homeTemp.pts += 1
                        awayTemp.pts += 1
                    }
                }
            }
        }

        val saveForLogging = repo.getGameSave()
        if (saveForLogging != null) {
            val allPlayersList = repo.getAllPlayers()
            logSeasonRecords(saveForLogging, teams, teamStandings, allPlayersList)
        }

        if (_selectedCountry.value == "Brasil") {
            // BRAZIL CUSTOM PROMOTION & RELEGATION
            val updatedTeams = teams.toMutableList()
            val save = repo.getGameSave() ?: return

            // 1. Serie A Standings (SERIE_A)
            val div1Teams = teams.filter { it.country == "Brasil" && it.division == 1 }
            val div1Standings = div1Teams.sortedWith(
                compareByDescending<Team> { teamStandings[it.id]?.pts ?: 0 }
                    .thenByDescending { teamStandings[it.id]?.w ?: 0 }
                    .thenByDescending { (teamStandings[it.id]?.gf ?: 0) - (teamStandings[it.id]?.ga ?: 0) }
                    .thenByDescending { teamStandings[it.id]?.gf ?: 0 }
            )
            // Relegate bottom 4 of Serie A
            val relegatedFromA = div1Standings.takeLast(4).map { it.id }

            // 2. Serie B Standings (SERIE_B)
            val div2Teams = teams.filter { it.country == "Brasil" && it.division == 2 }
            val div2Standings = div2Teams.sortedWith(
                compareByDescending<Team> { teamStandings[it.id]?.pts ?: 0 }
                    .thenByDescending { teamStandings[it.id]?.w ?: 0 }
                    .thenByDescending { (teamStandings[it.id]?.gf ?: 0) - (teamStandings[it.id]?.ga ?: 0) }
                    .thenByDescending { teamStandings[it.id]?.gf ?: 0 }
            )
            // Promote top 4 of Serie B
            val promotedFromB = div2Standings.take(4).map { it.id }
            // Relegate bottom 4 of Serie B
            val relegatedFromB = div2Standings.takeLast(4).map { it.id }

            // 3. Serie C Standings (SERIE_C)
            // Promotions from Phase 2 (top 2 of each group)
            fun getTop2OfGroup(compType: String): List<Long> {
                val fixes = allFixtures.filter { it.season == save.currentSeason && it.competitionType == compType }
                val teamIds = fixes.flatMap { listOf(it.homeTeamId, it.awayTeamId) }.distinct()
                val ptsMap = teamIds.associateWith { 0 }.toMutableMap()
                val wMap = teamIds.associateWith { 0 }.toMutableMap()
                val gdMap = teamIds.associateWith { 0 }.toMutableMap()
                for (f in fixes) {
                    val hG = f.homeScore ?: 0
                    val aG = f.awayScore ?: 0
                    gdMap[f.homeTeamId] = gdMap[f.homeTeamId]!! + (hG - aG)
                    gdMap[f.awayTeamId] = gdMap[f.awayTeamId]!! + (aG - hG)
                    if (hG > aG) {
                        ptsMap[f.homeTeamId] = ptsMap[f.homeTeamId]!! + 3
                        wMap[f.homeTeamId] = wMap[f.homeTeamId]!! + 1
                    } else if (aG > hG) {
                        ptsMap[f.awayTeamId] = ptsMap[f.awayTeamId]!! + 3
                        wMap[f.awayTeamId] = wMap[f.awayTeamId]!! + 1
                    } else {
                        ptsMap[f.homeTeamId] = ptsMap[f.homeTeamId]!! + 1
                        ptsMap[f.awayTeamId] = ptsMap[f.awayTeamId]!! + 1
                    }
                }
                return teamIds.sortedWith(
                    compareByDescending<Long> { ptsMap[it] ?: 0 }
                        .thenByDescending { wMap[it] ?: 0 }
                        .thenByDescending { gdMap[it] ?: 0 }
                ).take(2)
            }
            val promotedFromC = (getTop2OfGroup("SERIE_C_PH2_A") + getTop2OfGroup("SERIE_C_PH2_B")).distinct()

            // Relegations from Serie C Phase 1 (bottom 4 teams)
            val div3Teams = teams.filter { it.country == "Brasil" && it.division == 3 }
            val div3Standings = div3Teams.sortedWith(
                compareByDescending<Team> { teamStandings[it.id]?.pts ?: 0 }
                    .thenByDescending { teamStandings[it.id]?.w ?: 0 }
                    .thenByDescending { (teamStandings[it.id]?.gf ?: 0) - (teamStandings[it.id]?.ga ?: 0) }
                    .thenByDescending { teamStandings[it.id]?.gf ?: 0 }
            )
            val relegatedFromC = div3Standings.takeLast(4).map { it.id }

            // 4. Serie D Standings (SERIE_D)
            // Promotions from Serie D: the 4 semifinalists of QF
            val winnersQF = resolveAggregateWinner(save.currentSeason, 18, 19, "SERIE_D_QF")
            val promotedFromD = winnersQF.take(4)

            // Calculate and reward performance-based season prize money to player's team
            val playerTeamId = save.playerTeamId
            var prizeMoney = 0L
            var prizeReason = ""

            val plTeamInA = div1Standings.indexOfFirst { it.id == playerTeamId }
            val plTeamInB = div2Standings.indexOfFirst { it.id == playerTeamId }
            val plTeamInC = div3Standings.indexOfFirst { it.id == playerTeamId }
            
            if (plTeamInA != -1) {
                val rank = plTeamInA + 1
                prizeMoney = when {
                    rank == 1 -> 50000000L
                    rank <= 4 -> 30000000L
                    rank <= 10 -> 15000000L
                    rank <= 16 -> 8000000L
                    else -> 3000000L
                }
                val divName = DefaultData.getCompetitionName("SERIE_A", _selectedCountry.value)
                prizeReason = "Premiação do $divName (Posição: ${rank}º)"
            } else if (plTeamInB != -1) {
                val rank = plTeamInB + 1
                prizeMoney = when {
                    rank == 1 -> 15000000L
                    rank <= 4 -> 8000000L
                    rank <= 10 -> 4000000L
                    rank <= 16 -> 2000000L
                    else -> 800000L
                }
                val divName = DefaultData.getCompetitionName("SERIE_B", _selectedCountry.value)
                prizeReason = "Premiação do $divName (Posição: ${rank}º)"
            } else if (plTeamInC != -1) {
                val isPromoted = promotedFromC.contains(playerTeamId)
                val isRelegated = relegatedFromC.contains(playerTeamId)
                prizeMoney = when {
                    isPromoted -> 3000000L
                    isRelegated -> 300000L
                    else -> 1000000L
                }
                val divName = DefaultData.getCompetitionName("SERIE_C", _selectedCountry.value)
                prizeReason = if (isPromoted) "Premiação do $divName (Promovido)" else if (isRelegated) "Premiação do $divName (Rebaixado)" else "Premiação do $divName"
            } else {
                val isPromoted = promotedFromD.contains(playerTeamId)
                prizeMoney = if (isPromoted) 800000L else 100000L
                val divName = DefaultData.getCompetitionName("SERIE_D", _selectedCountry.value)
                prizeReason = if (isPromoted) "Premiação do $divName (Promovido)" else "Premiação do $divName"
            }

            if (prizeMoney > 0) {
                repo.saveGameSave(save.copy(bankBalance = save.bankBalance + prizeMoney))
                repo.saveTransaction(
                    TransactionRecord(
                        week = save.currentWeek,
                        season = save.currentSeason,
                        type = "PREMIACAO",
                        description = prizeReason,
                        amount = prizeMoney,
                        isIncome = true
                    )
                )
            }

            // Apply all updates to updatedTeams
            for (i in updatedTeams.indices) {
                val t = updatedTeams[i]
                val currentDiv = t.division
                var nextDiv = currentDiv

                if (currentDiv == 1) {
                    if (relegatedFromA.contains(t.id)) nextDiv = 2
                } else if (currentDiv == 2) {
                    if (promotedFromB.contains(t.id)) nextDiv = 1
                    else if (relegatedFromB.contains(t.id)) nextDiv = 3
                } else if (currentDiv == 3) {
                    if (promotedFromC.contains(t.id)) nextDiv = 2
                    else if (relegatedFromC.contains(t.id)) nextDiv = 4
                } else if (currentDiv == 4) {
                    if (promotedFromD.contains(t.id)) nextDiv = 3
                }

                if (nextDiv != currentDiv) {
                    updatedTeams[i] = t.copy(division = nextDiv)
                }
            }

            repo.deleteTeams()
            repo.saveTeams(updatedTeams)

            val updatedSave = accumulateSeasonCoachStats(save)

            // Process player aging, performance-based evolution, age-based decline and retirement
            processSeasonEndAgingAndEvolution(updatedSave)

            val nextSeason = updatedSave.currentSeason + 1
            val allGeneratedFixtures = generateFixturesForSeason(nextSeason, updatedTeams, updatedSave.playerTeamId)

            // Clear old fixtures and save new ones
            repo.deleteFixtures()
            repo.saveFixtures(allGeneratedFixtures)
            return
        }

        // Apply promotions and relegations dynamically based on the hierarchy loader
        for (div in 1..4) {
            val divTeams = teams.filter { it.country == _selectedCountry.value && it.division == div }
            val divDivision = hierarchy.getDivisionByLevel(div) ?: continue
            
            // Sort teams of this division based on computed standings
            val sortedTeams = divTeams.sortedWith(
                compareByDescending<Team> { teamStandings[it.id]?.pts ?: 0 }
                    .thenByDescending { teamStandings[it.id]?.w ?: 0 }
                    .thenByDescending { (teamStandings[it.id]?.gf ?: 0) - (teamStandings[it.id]?.ga ?: 0) }
                    .thenByDescending { teamStandings[it.id]?.gf ?: 0 }
            )

            // Relegate bottom relegationSpots of this division
            val relegationCount = divDivision.relegationSpots
            if (relegationCount > 0 && sortedTeams.size >= relegationCount) {
                val relegatedTeams = sortedTeams.takeLast(relegationCount)
                for (t in relegatedTeams) {
                    val idx = updatedTeams.indexOfFirst { it.id == t.id }
                    if (idx != -1) {
                        updatedTeams[idx] = updatedTeams[idx].copy(division = div + 1)
                    }
                }
            }

            // Promote top promotionSpots of this division
            val promotionCount = divDivision.promotionSpots
            if (promotionCount > 0 && sortedTeams.size >= promotionCount) {
                val promotedTeams = sortedTeams.take(promotionCount)
                for (t in promotedTeams) {
                    val idx = updatedTeams.indexOfFirst { it.id == t.id }
                    if (idx != -1) {
                        updatedTeams[idx] = updatedTeams[idx].copy(division = div - 1)
                    }
                }
            }
        }
        
        repo.deleteTeams()
        repo.saveTeams(updatedTeams)

        val currentSave = repo.getGameSave() ?: return
        val updatedSave = accumulateSeasonCoachStats(currentSave)

        // Clear and regenerate all fixtures for new season
        repo.deleteFixtures()
        
        // Process player aging, performance-based evolution, age-based decline and retirement
        processSeasonEndAgingAndEvolution(updatedSave)
        
        val nextSeason = updatedSave.currentSeason + 1
        val allGeneratedFixtures = generateFixturesForSeason(nextSeason, updatedTeams, updatedSave.playerTeamId)
        repo.saveFixtures(allGeneratedFixtures)
    }

    private suspend fun accumulateSeasonCoachStats(save: GameSave): GameSave {
        val plTeamId = save.playerTeamId
        val seasonFixtures = repo.getAllFixtures().filter { it.isPlayed && (it.homeTeamId == plTeamId || it.awayTeamId == plTeamId) }
        var w = 0; var d = 0; var l = 0; var gs = 0; var gc = 0
        for (f in seasonFixtures) {
            val isHome = f.homeTeamId == plTeamId
            val myS = if (isHome) f.homeScore ?: 0 else f.awayScore ?: 0
            val oppS = if (isHome) f.awayScore ?: 0 else f.homeScore ?: 0
            gs += myS
            gc += oppS
            when {
                myS > oppS -> w++
                myS < oppS -> l++
                else -> d++
            }
        }
        val updatedSave = save.copy(
            careerMatches = save.careerMatches + seasonFixtures.size,
            careerWins = save.careerWins + w,
            careerDraws = save.careerDraws + d,
            careerLosses = save.careerLosses + l,
            careerGoalsScored = save.careerGoalsScored + gs,
            careerGoalsConceded = save.careerGoalsConceded + gc
        )
        repo.saveGameSave(updatedSave)
        return updatedSave
    }

    private suspend fun logSeasonRecords(
        save: GameSave,
        teams: List<Team>,
        teamStandings: Map<Long, Any>,
        allPlayers: List<Player>
    ) {
        val fixtures = repo.getAllFixtures().filter { it.isPlayed && it.season == save.currentSeason }
        val pts = mutableMapOf<Long, Int>()
        val wins = mutableMapOf<Long, Int>()
        val gf = mutableMapOf<Long, Int>()
        val ga = mutableMapOf<Long, Int>()

        for (f in fixtures) {
            val hG = f.homeScore ?: 0
            val aG = f.awayScore ?: 0
            gf[f.homeTeamId] = (gf[f.homeTeamId] ?: 0) + hG
            ga[f.homeTeamId] = (ga[f.homeTeamId] ?: 0) + aG
            gf[f.awayTeamId] = (gf[f.awayTeamId] ?: 0) + aG
            ga[f.awayTeamId] = (ga[f.awayTeamId] ?: 0) + hG

            if (hG > aG) {
                pts[f.homeTeamId] = (pts[f.homeTeamId] ?: 0) + 3
                wins[f.homeTeamId] = (wins[f.homeTeamId] ?: 0) + 1
            } else if (aG > hG) {
                pts[f.awayTeamId] = (pts[f.awayTeamId] ?: 0) + 3
                wins[f.awayTeamId] = (wins[f.awayTeamId] ?: 0) + 1
            } else {
                pts[f.homeTeamId] = (pts[f.homeTeamId] ?: 0) + 1
                pts[f.awayTeamId] = (pts[f.awayTeamId] ?: 0) + 1
            }
        }

        val hierarchy = LeagueHierarchyLoader.getHierarchyForCountry(_selectedCountry.value)
        for (div in 1..4) {
            val divTeams = teams.filter { it.country == _selectedCountry.value && it.division == div }
            val divName = hierarchy.divisions.find { it.divisionLevel == div }?.name ?: "Série $div"
            if (divTeams.isEmpty()) continue

            val sortedTeams = divTeams.sortedWith(
                compareByDescending<Team> { pts[it.id] ?: 0 }
                    .thenByDescending { wins[it.id] ?: 0 }
                    .thenByDescending { (gf[it.id] ?: 0) - (ga[it.id] ?: 0) }
                    .thenByDescending { gf[it.id] ?: 0 }
            )

            val champion = sortedTeams.firstOrNull()?.name ?: "Nenhum"
            val runnerUp = sortedTeams.getOrNull(1)?.name ?: "Nenhum"

            // Get top scorer in this division
            val divPlayers = allPlayers.filter { p -> divTeams.any { it.id == p.teamId } }
            val topScorer = divPlayers.maxByOrNull { it.careerGoals }
            val topScorerName = topScorer?.name ?: "Sem Gols"
            val topScorerGoals = topScorer?.careerGoals ?: 0
            val topScorerTeam = divTeams.find { it.id == topScorer?.teamId }?.name ?: "Nenhum"

            val record = HistoricalRecord(
                season = save.currentSeason,
                competitionName = divName,
                championTeamName = champion,
                runnerUpTeamName = runnerUp,
                topScorerName = topScorerName,
                topScorerGoals = topScorerGoals,
                topScorerTeam = topScorerTeam
            )
            saveHistoricalRecord(record)
        }
    }

    private suspend fun saveHistoricalRecord(record: HistoricalRecord) {
        val all = repo.getAllHistoricalRecords()
        val existing = all.find { it.season == record.season && it.competitionName == record.competitionName }
        if (existing != null) {
            repo.saveRecord(record.copy(id = existing.id))
        } else {
            repo.saveRecord(record)
        }
    }

    /**
     * Process player aging, performance-based evolution, age-based decline and retirement at season end.
     */
    private suspend fun processSeasonEndAgingAndEvolution(save: GameSave) {
        val allPlayers = repo.allPlayersFlow.first()
        val updatedPlayers = mutableListOf<Player>()
        val retiredLegends = mutableListOf<ClubLegend>()
        val playersToDelete = mutableListOf<Long>()
        
        val teams = repo.getAllTeams()
        
        for (p in allPlayers) {
            val newAge = p.age + 1
            
            if (newAge >= 42) {
                // Player retires automatically at 42 years old!
                playersToDelete.add(p.id)
                // If they played for the user's team, add to club legends!
                if (p.teamId == save.playerTeamId) {
                    retiredLegends.add(
                        ClubLegend(
                            teamId = save.playerTeamId,
                            playerName = p.name,
                            position = p.position,
                            apps = p.careerApps,
                            goals = p.careerGoals
                        )
                    )
                }
                continue
            }
            
            val seasonApps = p.ratingCount
            val avgRating = p.getAverageRating()
            
            var newForce = p.force
            val maxForce = if (p.maxHistoricalForce == 0) p.force else p.maxHistoricalForce
            
            if (p.age < 34) {
                // EVOLUTION: Performance-based player growth
                val growthPotential = 99 - p.force
                if (growthPotential > 0) {
                    val baseGrowthChance = when {
                        avgRating >= 7.5 -> 0.75
                        avgRating >= 7.0 -> 0.50
                        avgRating >= 6.5 -> 0.25
                        avgRating >= 6.0 -> 0.10
                        else -> 0.02
                    }
                    
                    // Younger players grow faster
                    val ageMultiplier = when {
                        p.age < 21 -> 1.8
                        p.age < 24 -> 1.4
                        p.age < 28 -> 1.0
                        else -> 0.6
                    }
                    
                    // Higher activity in the season accelerates growth
                    val gamesMultiplier = when {
                        seasonApps >= 25 -> 1.3
                        seasonApps >= 15 -> 1.0
                        seasonApps >= 5 -> 0.5
                        else -> 0.1
                    }
                    
                    val finalChance = baseGrowthChance * ageMultiplier * gamesMultiplier
                    if (Random.nextDouble() < finalChance) {
                        newForce = (newForce + (if (avgRating >= 7.8 && p.age < 22) 2 else 1)).coerceAtMost(99)
                    }
                }
            } else {
                // AGE DECLINE (>= 34 years old)
                // The total decline until retirement (42) cannot exceed 30% of peak force (maxForce)
                val maxAllowedDecline = (maxForce * 0.30).toInt().coerceAtLeast(5)
                val minAllowedForce = (maxForce - maxAllowedDecline).coerceAtLeast(15)
                
                if (p.force > minAllowedForce) {
                    // Gradual decline depending on their performance
                    val baseDecline = when {
                        avgRating >= 7.2 -> 1
                        avgRating >= 6.5 -> 2
                        else -> 3
                    }
                    
                    // Default to 3 points if they played fewer than 5 games
                    val finalDecline = if (seasonApps < 5) 3 else baseDecline
                    
                    newForce = (p.force - finalDecline).coerceAtLeast(minAllowedForce)
                }
            }
            
            // Generate updated copy of the player
            val playerTeam = teams.find { it.id == p.teamId }
            val teamRating = playerTeam?.rating ?: 50
            val updatedP = p.copy(
                age = newAge,
                force = newForce,
                maxHistoricalForce = maxForce.coerceAtLeast(newForce),
                ratingSum = 0.0, // reset performance stats for next season
                ratingCount = 0,
                salary = p.copy(force = newForce, age = newAge).calculateSalary(teamRating.toDouble()) // Salary proportional to new ability
            )
            updatedPlayers.add(updatedP)
        }
        
        // Save legends
        for (legend in retiredLegends) {
            repo.saveLegend(legend)
        }
        
        // Delete retired players
        for (id in playersToDelete) {
            repo.deletePlayer(id)
        }
        
        // Save updated active players
        if (updatedPlayers.isNotEmpty()) {
            repo.updatePlayers(updatedPlayers)
        }
        
        // Replenish rosters with young talent to keep lists healthy
        val allRemainingPlayers = repo.allPlayersFlow.first()
        val newReplenishedPlayers = mutableListOf<Player>()
        for (t in teams) {
            val teamPlayers = allRemainingPlayers.filter { it.teamId == t.id }
            val missingCount = 18 - teamPlayers.size
            if (missingCount > 0) {
                val country = t.country
                for (i in 0 until missingCount) {
                    newReplenishedPlayers.add(generateNewYouthPlayer(t.id, country, t.rating))
                }
            }
        }
        if (newReplenishedPlayers.isNotEmpty()) {
            repo.savePlayers(newReplenishedPlayers)
        }
    }

    /**
     * Generates a realistic young prospect to replenish team roster space.
     */
    private fun generateNewYouthPlayer(teamId: Long, country: String, rating: Int): Player {
        val countryInfo = DefaultData.getCountryInfo(country)
        val name = "${countryInfo.firstNames.random()} ${countryInfo.lastNames.random()}"
        val pos = listOf("GOL", "ZAG", "LAT", "VOL", "MEI", "ATA").random()
        val force = (rating - 15 + Random.nextInt(0, 10)).coerceIn(35, 75)
        val youth = Player(
            teamId = teamId,
            name = name,
            age = Random.nextInt(16, 18),
            nationality = country,
            position = pos,
            force = force,
            energy = 100,
            moral = 85,
            contractDurationWeeks = Random.nextInt(52, 156),
            isFromAcademy = true,
            maxHistoricalForce = force
        )
        return youth.copy(salary = youth.calculateSalary(rating.toDouble()))
    }

    /**
     * Resigns current job and accepts a team's coaching offer.
     */
    fun acceptCoachOffer(offer: CoachOffer) {
        viewModelScope.launch(Dispatchers.IO) {
            val save = repo.getGameSave() ?: return@launch
            val updatedSave = save.copy(playerTeamId = offer.teamId, coachReputation = (save.coachReputation + 5).coerceAtMost(100))
            repo.saveGameSave(updatedSave)
            repo.deleteOffers()
            
            _selectedTeamId.value = offer.teamId
        }
    }

    /**
     * Purchase a player from the transfer market.
     */
    fun buyPlayer(player: Player, price: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            val save = repo.getGameSave() ?: return@launch
            if (!GameCalendar.isTransferWindowOpen(save.currentSeason, save.currentWeek)) {
                return@launch
            }
            val currentRoster = repo.getPlayersByTeam(save.playerTeamId)
            val result = processTransfersUseCase.executePurchase(save, player, price, currentRoster)
            when (result) {
                is ProcessTransfersUseCase.TransferResult.Error -> {
                    _toastMessage.emit(result.reason)
                }
                is ProcessTransfersUseCase.TransferResult.Success -> {
                    _toastMessage.emit(result.message)
                    triggerAutoSave("compra_jogador")
                    validateDatabase(silently = true)
                }
            }
        }
    }

    /**
     * Sell a player.
     */
    fun sellPlayer(player: Player, price: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            val save = repo.getGameSave() ?: return@launch
            if (!GameCalendar.isTransferWindowOpen(save.currentSeason, save.currentWeek)) {
                _toastMessage.emit("A janela de transferências está fechada! (Abre em Jan/Fev e Jul/Ago)")
                return@launch
            }
            val currentRoster = repo.getPlayersByTeam(save.playerTeamId)
            val result = processTransfersUseCase.executeSale(save, player, price, currentRoster)
            when (result) {
                is ProcessTransfersUseCase.TransferResult.Error -> {
                    _toastMessage.emit(result.reason)
                }
                is ProcessTransfersUseCase.TransferResult.Success -> {
                    _toastMessage.emit(result.message)
                }
            }
        }
    }

    fun quickSellPlayer(player: Player) {
        viewModelScope.launch(Dispatchers.IO) {
            val save = repo.getGameSave() ?: return@launch
            val currentRoster = repo.getPlayersByTeam(save.playerTeamId)
            if (currentRoster.size <= 16) {
                _toastMessage.emit("Não é possível vender. Seu elenco deve ter no mínimo 16 jogadores.")
                return@launch
            }
            val price = (player.calculateMarketValue() * 0.6).toLong()
            val otherTeams = repo.getAllTeams().filter { it.id != save.playerTeamId }
            val buyer = if (otherTeams.isNotEmpty()) otherTeams.random() else null
            val buyerId = buyer?.id ?: 0L

            val updatedSave = save.copy(bankBalance = save.bankBalance + price)
            val updatedPlayer = player.copy(teamId = buyerId, moral = 70, isStarter = false)

            repo.saveGameSave(updatedSave)
            repo.updatePlayer(updatedPlayer)

            repo.saveTransaction(
                TransactionRecord(
                    week = save.currentWeek,
                    season = save.currentSeason,
                    type = "VENDA",
                    description = "Venda rápida de ${player.name}",
                    amount = price,
                    isIncome = true
                )
            )

            val buyerName = buyer?.name ?: "Mercado de Transferências"
            _toastMessage.emit("${player.name} vendido rapidamente para o $buyerName por R$ %,d!".format(price))
        }
    }

    fun getClubProfile(team: Team): String {
        return when (team.id % 4) {
            0L -> "Tubarão"
            1L -> "Formador"
            2L -> "Sobrevivente"
            else -> "Equilibrado"
        }
    }

    fun getDynamicPlayerPrice(player: Player): Long {
        val allTeamsList = allTeams.value
        val sellerTeam = allTeamsList.find { it.id == player.teamId }
        
        // 1. Age correction: pico 24-28, desvalorização após
        val ageFactor = when {
            player.age < 24 -> 0.85 + (player.age - 15) * 0.015
            player.age in 24..28 -> 1.0
            else -> (1.0 - (player.age - 28) * 0.05).coerceAtLeast(0.2)
        }

        // 2. Remaining contract duration: se < 12 meses (48 semanas), desconto de 40%
        val contractFactor = if (player.contractDurationWeeks < 48) 0.6 else 1.0

        // 3. Recent performance
        val avgRating = if (player.ratingCount > 0) player.ratingSum / player.ratingCount else 6.5
        val performanceFactor = when {
            avgRating >= 7.2 -> 1.15
            avgRating < 6.0 -> 0.90
            else -> 1.0
        }

        // 4. Distressed financial state of seller (simulate deterministic distress, e.g. teamId % 5 == 0 -> -25%)
        val isFinanciallyDistressed = player.teamId % 5 == 0L
        val financialFactor = if (isFinanciallyDistressed) 0.75 else 1.0

        val baseValue = player.calculateMarketValue()
        return (baseValue * ageFactor * contractFactor * performanceFactor * financialFactor).toLong().coerceAtLeast(40000L)
    }

    data class IAOfferResult(
        val status: String, // "accepted", "declined", "counter"
        val counterPrice: Long = 0L,
        val message: String
    )

    fun evaluatePurchaseOffer(
        player: Player,
        offeredPrice: Long,
        paymentType: String,
        hasGoalBonus: Boolean,
        hasSolidarity: Boolean
    ): IAOfferResult {
        val marketPrice = getDynamicPlayerPrice(player)
        val allTeamsList = allTeams.value
        val sellerTeam = allTeamsList.find { it.id == player.teamId }
        val teamName = sellerTeam?.name ?: "Clube Vendedor"
        val profile = sellerTeam?.let { getClubProfile(it) } ?: "Equilibrado"

        // Check Tubarão constraint: only negotiates OVR > 82
        if (profile == "Tubarão" && player.force <= 82) {
            return IAOfferResult(
                status = "declined",
                message = "Proposta Recusada! O ${teamName} possui perfil 'Tubarão' e se recusa veementemente a negociar atletas com OVR <= 82."
            )
        }

        val idealPrice = when (profile) {
            "Tubarão" -> (marketPrice * 1.30).toLong()
            "Formador" -> {
                if (player.age < 23) {
                    marketPrice * 2 // sells for 200% for young players
                } else {
                    (marketPrice * 1.20).toLong()
                }
            }
            "Sobrevivente" -> (marketPrice * 0.90).toLong()
            else -> (marketPrice * 1.07).toLong() // Equilibrado
        }

        // Perceived valuation
        var perceivedValue = offeredPrice
        if (paymentType == "AVISTA") {
            perceivedValue = (perceivedValue * 1.05).toLong()
        } else if (paymentType == "PARCELADO_6X") {
            perceivedValue = (perceivedValue * 1.12).toLong()
        }
        if (hasGoalBonus) {
            perceivedValue += 1500000L
        }
        if (hasSolidarity) {
            perceivedValue = (perceivedValue * 0.95).toLong()
        }

        return if (perceivedValue >= idealPrice) {
            val discountText = if (paymentType == "AVISTA") " com desconto de 5% à vista" else ""
            IAOfferResult(
                status = "accepted",
                message = "Proposta Aceita! O ${teamName} (${profile}) aceitou sua oferta de R$ %,d${discountText}! As condições contratuais foram seladas com sucesso.".format(offeredPrice)
            )
        } else {
            val counterBasePrice = (offeredPrice + idealPrice) / 2
            IAOfferResult(
                status = "counter",
                counterPrice = counterBasePrice,
                message = "Contra-Proposta! O ${teamName} (${profile}) recusou R$ %,d, mas enviou uma contra-proposta de R$ %,d para fecharmos o negócio sob as mesmas condições!".format(offeredPrice, counterBasePrice)
            )
        }
    }

    fun submitPurchaseOffer(
        player: Player,
        offeredPrice: Long,
        paymentType: String,
        hasGoalBonus: Boolean,
        hasSolidarity: Boolean,
        onResult: (IAOfferResult) -> Unit
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            val save = repo.getGameSave() ?: return@launch
            val res = evaluatePurchaseOffer(player, offeredPrice, paymentType, hasGoalBonus, hasSolidarity)

            val order = TransferOrder(
                type = "COMPRA",
                playerId = player.id,
                buyerTeamId = save.playerTeamId ?: 0L,
                sellerTeamId = player.teamId,
                playerName = player.name,
                playerPosition = player.position,
                playerForce = player.force,
                offeredPrice = offeredPrice,
                demandLevel = player.demand_level,
                status = res.status,
                week = save.currentWeek,
                season = save.currentSeason
            )
            repo.saveOrder(order)

            withContext(Dispatchers.Main) {
                onResult(res)
            }
        }
    }

    fun buyPlayerAdvanced(player: Player, basePrice: Long, paymentType: String, hasGoalBonus: Boolean, hasSolidarity: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val save = repo.getGameSave() ?: return@launch
                if (!GameCalendar.isTransferWindowOpen(save.currentSeason, save.currentWeek)) {
                    _toastMessage.emit("A janela de transferências está fechada!")
                    return@launch
                }
                if (save.bankBalance < 0) {
                    _toastMessage.emit("Clubes endividados não podem comprar jogadores!")
                    return@launch
                }
                val currentRoster = repo.getPlayersByTeam(save.playerTeamId)
                if (currentRoster.size >= 35) {
                    _toastMessage.emit("Limite máximo de 35 jogadores no elenco atingido!")
                    return@launch
                }

                val socioRev = (save.socioTorcedoresCount * 45.0)
                val sponsRev = (300000.0 + (save.coachReputation * 15000.0))
                val baseAttendanceRate = 0.4 + (save.coachReputation / 200.0)
                val priceFactor = (1.5 - ((save.ticketPrice - 30.0) * 0.012)).coerceIn(0.35, 1.5)
                val maxCap = maxOf(1000, save.stadiumCapacity)
                val minCap = minOf(1000, maxCap)
                val estAttendance = (save.stadiumCapacity * baseAttendanceRate * priceFactor).toInt().coerceIn(minCap, maxCap)
                val estTicketRevenue = (estAttendance * save.ticketPrice * 2.0)
                val estWeeklyTicketRevenue = estTicketRevenue / 2.0
                val avgWeeklyRevenue = sponsRev + socioRev + estWeeklyTicketRevenue
                val cap = (avgWeeklyRevenue * 0.65).toLong()

                val currentWageBill = (currentRoster.sumOf { it.salary } * 0.18).toLong()
                val newPlayerSalary = player.calculateSalary(save.coachReputation.toDouble())
                if (currentWageBill + (newPlayerSalary * 0.18).toLong() > cap) {
                    _toastMessage.emit("A folha salarial excederia o limite máximo permitido de R$ %,d!".format(cap))
                    return@launch
                }

                val finalPrice = basePrice
                val (pricePaidNow, weeklyDeduction, weeksRemaining) = when (paymentType.uppercase()) {
                    "VISTA", "AVISTA" -> Triple((finalPrice * 0.95).toLong(), 0L, 0)
                    "PARCELADO", "PARCELADO_3X" -> Triple(finalPrice / 3L, finalPrice / 3L, 2)
                    "PARCELADO_6X" -> Triple((finalPrice * 1.12).toLong() / 6L, (finalPrice * 1.12).toLong() / 6L, 5)
                    else -> Triple(finalPrice, 0L, 0)
                }

                if (save.bankBalance >= pricePaidNow) {
                    val currentTotalDebt = save.installmentWeeklyDeduction * save.installmentWeeksRemaining
                    val newTotalDebt = currentTotalDebt + (weeklyDeduction * weeksRemaining)
                    val newWeeksRemaining = maxOf(save.installmentWeeksRemaining, weeksRemaining)
                    val newWeeklyDeduction = if (newWeeksRemaining > 0) newTotalDebt / newWeeksRemaining else 0L

                    val updatedSave = save.copy(
                        bankBalance = save.bankBalance - pricePaidNow,
                        installmentWeeklyDeduction = newWeeklyDeduction,
                        installmentWeeksRemaining = newWeeksRemaining
                    )
                    val updatedPlayer = player.copy(
                        teamId = save.playerTeamId,
                        moral = 90,
                        salary = newPlayerSalary,
                        isStarter = false,
                        scoutedLevel = 5 // Fully scouted once they are on our team!
                    )

                    repo.saveGameSave(updatedSave)
                    repo.updatePlayer(updatedPlayer)

                    repo.saveTransaction(
                        TransactionRecord(
                            week = save.currentWeek,
                            season = save.currentSeason,
                            type = "COMPRA",
                            description = "Contratação do jogador ${player.name} (${paymentType})",
                            amount = pricePaidNow,
                            isIncome = false
                        )
                    )

                    _toastMessage.emit("Sucesso! ${player.name} foi contratado!")
                    triggerAutoSave("compra_jogador")
                    validateDatabase(silently = true)
                } else {
                    _toastMessage.emit("Saldo insuficiente para pagar o valor de entrada de R$ %,d!".format(pricePaidNow))
                }
            } catch (e: Exception) {
                android.util.Log.e("GameViewModel", "Erro ao contratar jogador", e)
                _toastMessage.emit("Erro ao finalizar a contratação: ${e.localizedMessage ?: "Erro desconhecido"}")
            }
        }
    }

    fun scoutPlayer(player: Player, level: Int) {
        viewModelScope.launch(Dispatchers.IO) {
            val save = repo.getGameSave() ?: return@launch
            val cost = when (level) {
                1 -> 50000L
                3 -> 150000L
                5 -> 400000L
                else -> 50000L
            }

            if (save.bankBalance < cost) {
                _toastMessage.emit("Saldo insuficiente para contratar o Olheiro Nível $level!")
                return@launch
            }

            val updatedSave = save.copy(bankBalance = save.bankBalance - cost)
            val updatedPlayer = player.copy(scoutedLevel = -level) // Pending

            repo.saveGameSave(updatedSave)
            repo.updatePlayer(updatedPlayer)

            repo.saveTransaction(
                TransactionRecord(
                    week = save.currentWeek,
                    season = save.currentSeason,
                    type = "SCOUT",
                    description = "Envio de Olheiro Nv.$level para ${player.name}",
                    amount = cost,
                    isIncome = false
                )
            )

            _toastMessage.emit("Olheiro Nv.$level enviado! Detalhes do jogador serão revelados após a próxima simulação.")
        }
    }

    fun hireStaff(staffType: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val save = repo.getGameSave() ?: return@launch
            val cost = when (staffType) {
                "COACH" -> 8000000L
                "PHYSIO" -> 5000000L
                else -> 0L
            }

            if (save.bankBalance < cost) {
                _toastMessage.emit("Saldo insuficiente para contratar este profissional!")
                return@launch
            }

            val updatedSave = if (staffType == "COACH") {
                save.copy(bankBalance = save.bankBalance - cost, hasHiredCoach = true)
            } else {
                save.copy(bankBalance = save.bankBalance - cost, hasHiredPhysio = true)
            }

            repo.saveGameSave(updatedSave)

            repo.saveTransaction(
                TransactionRecord(
                    week = save.currentWeek,
                    season = save.currentSeason,
                    type = "STAFF",
                    description = "Contratação de ${if (staffType == "COACH") "Treinador Especializado" else "Fisioterapeuta Chefe"}",
                    amount = cost,
                    isIncome = false
                )
            )

            _toastMessage.emit("Profissional contratado e integrado ao seu Staff técnico!")
        }
    }

    fun executeInstantBuy(player: Player, onResult: (Boolean) -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            val save = repo.getGameSave() ?: return@launch
            val price = player.calculateMarketValue()

            if (save.bankBalance >= price) {
                buyPlayer(player, price)
                withContext(Dispatchers.Main) {
                    onResult(true)
                }
            } else {
                withContext(Dispatchers.Main) {
                    onResult(false)
                }
            }
        }
    }

    /**
     * Promotes a player from the youth categories of the base academy (costs standard cash).
     */
    data class AcademyProspect(
        val name: String,
        val age: Int,
        val position: String,
        val force: Int,
        val potential: Int
    )

    fun parseProspects(jsonStr: String): List<AcademyProspect> {
        if (jsonStr.isEmpty()) return emptyList()
        return try {
            jsonStr.split("|").filter { it.isNotEmpty() }.map { part ->
                val tokens = part.split(";")
                AcademyProspect(
                    name = tokens[0],
                    age = tokens[1].toInt(),
                    position = tokens[2],
                    force = tokens[3].toInt(),
                    potential = tokens[4].toInt()
                )
            }
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun serializeProspects(list: List<AcademyProspect>): String {
        return list.joinToString("|") { p ->
            "${p.name};${p.age};${p.position};${p.force};${p.potential}"
        }
    }

    fun upgradeAcademyLevel() {
        viewModelScope.launch(Dispatchers.IO) {
            val save = repo.getGameSave() ?: return@launch
            val nextLevel = save.academyLevel + 1
            if (nextLevel > 3) return@launch // Max level 3
            
            val upgradeCost = if (nextLevel == 2) 500000L else 1200000L
            if (save.bankBalance >= upgradeCost) {
                val updatedSave = save.copy(
                    academyLevel = nextLevel,
                    bankBalance = save.bankBalance - upgradeCost
                )
                repo.saveGameSave(updatedSave)
                repo.saveTransaction(
                    TransactionRecord(
                        week = save.currentWeek,
                        season = save.currentSeason,
                        type = "BASE",
                        description = "Melhoria do Centro de Treinamento Nível $nextLevel",
                        amount = upgradeCost,
                        isIncome = false
                    )
                )
            }
        }
    }

    fun adjustAcademyInvestment(investment: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            val save = repo.getGameSave() ?: return@launch
            val updatedSave = save.copy(academyWeeklyInvestment = investment)
            repo.saveGameSave(updatedSave)
        }
    }

    fun promoteAcademyProspect(prospect: AcademyProspect) {
        viewModelScope.launch(Dispatchers.IO) {
            val save = repo.getGameSave() ?: return@launch
            val currentRoster = repo.getPlayersByTeam(save.playerTeamId)
            if (currentRoster.size >= 35) {
                _toastMessage.emit("Limite máximo de 35 jogadores no elenco atingido!")
                return@launch
            }
            val fee = 50000L // promotion fee
            if (save.bankBalance >= fee) {
                // Remove from academy
                val prospects = parseProspects(save.academyProspects).filter { it.name != prospect.name }
                val serialized = serializeProspects(prospects)
                
                // Add to professional squad
                val dummyPlayer = Player(
                    teamId = save.playerTeamId,
                    name = "${prospect.name} [BASE]",
                    age = prospect.age,
                    position = prospect.position,
                    force = prospect.force,
                    energy = 100,
                    moral = 95,
                    salary = 0L,
                    contractDurationWeeks = 104,
                    isFromAcademy = true
                )
                val calculatedSalary = dummyPlayer.calculateSalary(save.coachReputation.toDouble())
                val newPlayer = dummyPlayer.copy(salary = calculatedSalary)
                
                val updatedSave = save.copy(
                    bankBalance = save.bankBalance - fee,
                    academyProspects = serialized
                )
                repo.saveGameSave(updatedSave)
                repo.savePlayers(listOf(newPlayer))
                repo.saveTransaction(
                    TransactionRecord(
                        week = save.currentWeek,
                        season = save.currentSeason,
                        type = "BASE",
                        description = "Promoção de promessa da base (${prospect.name})",
                        amount = fee,
                        isIncome = false
                    )
                )
                triggerAutoSave("conclusao_negociacao")
            }
        }
    }

    fun dismissAcademyProspect(prospect: AcademyProspect) {
        viewModelScope.launch(Dispatchers.IO) {
            val save = repo.getGameSave() ?: return@launch
            val prospects = parseProspects(save.academyProspects).filter { it.name != prospect.name }
            val serialized = serializeProspects(prospects)
            val updatedSave = save.copy(academyProspects = serialized)
            repo.saveGameSave(updatedSave)
        }
    }

    fun generateIncomingOffersIfWindowOpen() {
        viewModelScope.launch(Dispatchers.IO) {
            val save = repo.getGameSave() ?: return@launch
            // Check if transfer window is open
            if (!GameCalendar.isTransferWindowOpen(save.currentSeason, save.currentWeek)) {
                _incomingOffers.value = emptyList()
                return@launch
            }

            val roster = repo.getPlayersByTeam(save.playerTeamId)
            if (roster.isEmpty()) return@launch

            val otherTeams = repo.getAllTeams().filter { it.id != save.playerTeamId }
            if (otherTeams.isEmpty()) return@launch

            val rand = Random(System.currentTimeMillis())
            // 40% chance of generating 1-2 offers each week during open window
            if (rand.nextDouble() < 0.40) {
                val numOffers = rand.nextInt(1, 3)
                val newOffers = mutableListOf<IncomingOffer>()
                val candidates = roster.shuffled(rand)

                var count = 0
                for (i in 0 until candidates.size) {
                    if (count >= numOffers) break
                    val player = candidates[i]
                    // Skip if player is already on loan
                    if (player.isOnLoan) continue

                    val buyer = otherTeams.random(rand)
                    val isLoan = player.age <= 22 && rand.nextDouble() < 0.60
                    
                    val offerType = if (isLoan) "EMPRESTIMO" else "COMPRA"
                    val baseValue = player.force * 40000L
                    
                    // Modifiers
                    var multiplier = 1.0
                    if (player.age <= 22) multiplier *= rand.nextDouble(1.2, 1.6)
                    if (player.age >= 31) multiplier *= rand.nextDouble(0.6, 0.9)
                    if (player.isStarter) multiplier *= rand.nextDouble(1.1, 1.3)
                    multiplier *= rand.nextDouble(0.85, 1.15) // Random variance
                    
                    val price = (baseValue * multiplier).toLong()
                    val durationWeeks = if (isLoan) rand.nextInt(10, 25) else 0

                    newOffers.add(
                        IncomingOffer(
                            id = rand.nextLong(1, Long.MAX_VALUE),
                            player = player,
                            buyerTeamName = buyer.name,
                            offerType = offerType,
                            price = price,
                            durationWeeks = durationWeeks
                        )
                    )
                    count++
                }
                _incomingOffers.value = newOffers
            } else {
                _incomingOffers.value = emptyList()
            }
        }
    }

    fun acceptIncomingOffer(offer: IncomingOffer) {
        viewModelScope.launch(Dispatchers.IO) {
            val save = repo.getGameSave() ?: return@launch
            // Verification: window must be open to conclude!
            if (!GameCalendar.isTransferWindowOpen(save.currentSeason, save.currentWeek)) {
                _toastMessage.emit("A janela de transferências está fechada! (Abre em Jan/Fev e Jul/Ago)")
                return@launch
            }

            val player = repo.getPlayer(offer.player.id) ?: return@launch
            val otherTeams = repo.getAllTeams()
            val buyer = otherTeams.find { it.name == offer.buyerTeamName } ?: return@launch

            if (offer.offerType == "COMPRA") {
                // Remove player from user's squad
                val updatedPlayer = player.copy(
                    teamId = buyer.id,
                    isStarter = false,
                    isFromAcademy = false
                )
                val updatedSave = save.copy(bankBalance = save.bankBalance + offer.price)
                
                repo.updatePlayer(updatedPlayer)
                repo.saveGameSave(updatedSave)
                
                // Record transaction
                repo.saveTransaction(
                    TransactionRecord(
                        week = save.currentWeek,
                        season = save.currentSeason,
                        type = "VENDA",
                        description = "Venda de ${player.name} para ${offer.buyerTeamName}",
                        amount = offer.price,
                        isIncome = true
                    )
                )
            } else {
                // EMPRESTIMO
                val updatedPlayer = player.copy(
                    teamId = buyer.id,
                    isStarter = false,
                    isOnLoan = true,
                    loanWeeksRemaining = offer.durationWeeks,
                    originalTeamId = save.playerTeamId
                )
                // In a simple loan we can give a small upfront loan fee (e.g., 10% of player value)
                val loanFee = (offer.price * 0.1).toLong()
                val updatedSave = save.copy(bankBalance = save.bankBalance + loanFee)

                repo.updatePlayer(updatedPlayer)
                repo.saveGameSave(updatedSave)

                repo.saveTransaction(
                    TransactionRecord(
                        week = save.currentWeek,
                        season = save.currentSeason,
                        type = "EMPRESTIMO_PAGAR",
                        description = "Empréstimo de ${player.name} para ${offer.buyerTeamName} por ${offer.durationWeeks} sem.",
                        amount = loanFee,
                        isIncome = true
                    )
                )
            }

            // Remove from state list
            withContext(Dispatchers.Main) {
                _incomingOffers.value = _incomingOffers.value.filter { it.id != offer.id }
            }
            triggerAutoSave("conclusao_negociacao")
            validateDatabase(silently = true)
        }
    }

    fun declineIncomingOffer(offer: IncomingOffer) {
        _incomingOffers.value = _incomingOffers.value.filter { it.id != offer.id }
    }

    fun signSponsorContract(sponsorName: String, weeklyPayout: Long, weeks: Int, bonus: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            val save = repo.getGameSave() ?: return@launch
            if (save.sponsorWeeksRemaining > 0) return@launch // Already under contract
            
            val updatedSave = save.copy(
                sponsorName = sponsorName,
                sponsorWeekly = weeklyPayout,
                sponsorWeeksRemaining = weeks,
                bankBalance = save.bankBalance + bonus
            )
            repo.saveGameSave(updatedSave)
            if (bonus > 0) {
                repo.saveTransaction(
                    TransactionRecord(
                        week = save.currentWeek,
                        season = save.currentSeason,
                        type = "PATROCINIO",
                        description = "Bônus de assinatura do patrocinador $sponsorName",
                        amount = bonus,
                        isIncome = true
                    )
                )
            }
            triggerAutoSave("patrocinio_assinado")
        }
    }

    fun promoteYouthAcademy() {
        viewModelScope.launch(Dispatchers.IO) {
            val save = repo.getGameSave() ?: return@launch
            val currentRoster = repo.getPlayersByTeam(save.playerTeamId)
            if (currentRoster.size >= 30) {
                return@launch
            }
            val cost = 250000L
            if (save.bankBalance >= cost) {
                val updatedSave = save.copy(bankBalance = save.bankBalance - cost)
                
                val rand = Random.nextLong()
                val countryInfo = DefaultData.getCountryInfo(_selectedCountry.value)
                val firstName = countryInfo.firstNames.random()
                val lastName = countryInfo.lastNames.random()
                val positions = listOf("GOL", "ZAG", "LAT", "VOL", "MEI", "ATA")
                
                val newYouth = Player(
                    teamId = save.playerTeamId,
                    name = "$firstName $lastName [BASE]",
                    age = Random.nextInt(16, 19),
                    position = positions.random(),
                    force = Random.nextInt(40, 65), // Youth starting force range
                    energy = 100,
                    moral = 95,
                    salary = 2000L,
                    contractDurationWeeks = 104,
                    isFromAcademy = true
                )
                
                repo.saveGameSave(updatedSave)
                repo.savePlayers(listOf(newYouth))
                repo.saveTransaction(
                    TransactionRecord(
                        week = save.currentWeek,
                        season = save.currentSeason,
                        type = "BASE",
                        description = "Promoção de promessa da base (${newYouth.name})",
                        amount = cost,
                        isIncome = false
                    )
                )
                triggerAutoSave("promover_base_prospecto")
            }
        }
    }

    /**
     * Renews a player's contract in your squad.
     */
    fun renewContract(player: Player, durationWeeks: Int) {
        viewModelScope.launch(Dispatchers.IO) {
            val save = repo.getGameSave() ?: return@launch
            if (save.bankBalance < 0) {
                // Indebted clubs cannot renew contracts
                return@launch
            }
            val currentRoster = repo.getPlayersByTeam(save.playerTeamId)
            
            // Calculate cap based on 65% of average weekly revenue
            val socioRev = (save.socioTorcedoresCount * 45.0)
            val sponsRev = (300000.0 + (save.coachReputation * 15000.0))
            val baseAttendanceRate = 0.4 + (save.coachReputation / 200.0)
            val priceFactor = (1.5 - ((save.ticketPrice - 30.0) * 0.012)).coerceIn(0.35, 1.5)
            val maxCapWage = maxOf(1000, save.stadiumCapacity)
            val minCapWage = minOf(1000, maxCapWage)
            val estAttendance = (save.stadiumCapacity * baseAttendanceRate * priceFactor).toInt().coerceIn(minCapWage, maxCapWage)
            val estTicketRevenue = (estAttendance * save.ticketPrice * 2.0)
            val estWeeklyTicketRevenue = estTicketRevenue / 2.0
            val avgWeeklyRevenue = sponsRev + socioRev + estWeeklyTicketRevenue
            val cap = (avgWeeklyRevenue * 0.65).toLong()

            val currentWageBill = (currentRoster.sumOf { it.salary } * 0.18).toLong()
            val newPlayerSalary = player.calculateSalary(save.coachReputation.toDouble())
            
            // Check if contract renewal exceeds cap (adjusted)
            val finalWageBill = currentWageBill - (player.salary * 0.18).toLong() + (newPlayerSalary * 0.18).toLong()
            if (finalWageBill > cap) {
                _toastMessage.emit("A folha salarial excederia o limite máximo permitido de R$ %,d!".format(cap))
                return@launch
            }

            val updatedPlayer = player.copy(
                contractDurationWeeks = player.contractDurationWeeks + durationWeeks,
                salary = newPlayerSalary
            )
            repo.updatePlayer(updatedPlayer)
        }
    }

    fun calcularFolhaSalarial(rosterList: List<Player>): Long {
        return (rosterList.sumOf { it.salary } * 0.18).toLong()
    }

    /**
     * Financial operations
     */
    fun expandStadium(capacityIncrement: Int) {
        viewModelScope.launch(Dispatchers.IO) {
            val save = repo.getGameSave() ?: return@launch
            val cost = capacityIncrement * 250L // R$ 250 per seat
            if (save.bankBalance >= cost) {
                val updatedSave = save.copy(
                    bankBalance = save.bankBalance - cost,
                    stadiumCapacity = save.stadiumCapacity + capacityIncrement
                )
                repo.saveGameSave(updatedSave)
                repo.saveTransaction(
                    TransactionRecord(
                        week = save.currentWeek,
                        season = save.currentSeason,
                        type = "ESTADIO",
                        description = "Expansão de estádio (+${capacityIncrement} assentos)",
                        amount = cost,
                        isIncome = false
                    )
                )
                triggerAutoSave("estadio_expandido")
            }
        }
    }

    fun adjustTicketPrice(price: Double) {
        viewModelScope.launch(Dispatchers.IO) {
            val save = repo.getGameSave() ?: return@launch
            val roundedPrice = (Math.round(price * 2.0) / 2.0).coerceIn(10.0, 100.0)
            val updatedSave = save.copy(ticketPrice = roundedPrice)
            repo.saveGameSave(updatedSave)
        }
    }

    fun takeBankLoan(amount: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            val save = repo.getGameSave() ?: return@launch
            val updatedSave = save.copy(
                bankBalance = save.bankBalance + amount,
                loanAmount = save.loanAmount + amount
            )
            repo.saveGameSave(updatedSave)
            repo.saveTransaction(
                TransactionRecord(
                    week = save.currentWeek,
                    season = save.currentSeason,
                    type = "EMPRESTIMO",
                    description = "Empréstimo bancário tomado",
                    amount = amount,
                    isIncome = true
                )
            )
        }
    }

    fun repayBankLoan(amount: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            val save = repo.getGameSave() ?: return@launch
            val actualRepay = amount.coerceAtMost(save.loanAmount).coerceAtMost(save.bankBalance)
            if (actualRepay <= 0) return@launch
            val updatedSave = save.copy(
                bankBalance = save.bankBalance - actualRepay,
                loanAmount = save.loanAmount - actualRepay
            )
            repo.saveGameSave(updatedSave)
            repo.saveTransaction(
                TransactionRecord(
                    week = save.currentWeek,
                    season = save.currentSeason,
                    type = "EMPRESTIMO",
                    description = "Pagamento de empréstimo bancário",
                    amount = actualRepay,
                    isIncome = false
                )
            )
        }
    }

    /**
     * Import custom rosters / mods from JSON format!
     */
    fun importCustomData(jsonString: String, onSuccess: () -> Unit, onError: (String) -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val root = JSONObject(jsonString)
                val teamsArray = root.optJSONArray("teams") ?: throw Exception("JSON deve conter a chave 'teams'")
                
                val importedTeams = mutableListOf<Team>()
                val importedPlayers = mutableListOf<Player>()

                for (i in 0 until teamsArray.length()) {
                    val teamObj = teamsArray.getJSONObject(i)
                    val name = teamObj.getString("name")
                    val city = teamObj.optString("city", "Cidade")
                    val state = teamObj.optString("state", "MG")
                    val division = teamObj.optInt("division", 4)
                    val rating = teamObj.optInt("rating", 50)
                    val stadium = teamObj.optString("stadium", "Estádio")
                    val logoUrlOpt = if (teamObj.has("logoUrl")) teamObj.getString("logoUrl") else ""
                    val logoUrl = if (logoUrlOpt.isEmpty()) DefaultData.getLogoForTeam(name, _selectedCountry.value) else logoUrlOpt

                    val team = Team(
                        id = (i + 1).toLong(),
                        name = name,
                        city = city,
                        state = state,
                        country = _selectedCountry.value,
                        division = division,
                        rating = rating,
                        stadiumName = stadium,
                        logoUrl = logoUrl
                    )
                    importedTeams.add(team)

                    val playersArray = teamObj.optJSONArray("players")
                    if (playersArray != null) {
                        for (j in 0 until playersArray.length()) {
                            val pObj = playersArray.getJSONObject(j)
                            val pName = pObj.getString("name")
                            val age = pObj.optInt("age", 25)
                            val pos = pObj.getString("position")
                            val force = pObj.optInt("force", 50)
                            val salary = pObj.optLong("salary", 5000L)
                            val imageUrl = if (pObj.has("imageUrl")) pObj.getString("imageUrl") else null

                            importedPlayers.add(
                                Player(
                                    teamId = team.id,
                                    name = pName,
                                    age = age,
                                    position = pos,
                                    force = force,
                                    salary = salary,
                                    imageUrl = imageUrl
                                )
                            )
                        }
                    } else {
                        // Generate random roster if not defined
                        importedPlayers.addAll(DefaultData.generateRosterForTeam(team.id, team.rating, team.name, _selectedCountry.value))
                    }
                }

                if (importedTeams.isNotEmpty()) {
                    repo.deleteTeams()
                    repo.deletePlayers()
                    repo.deleteFixtures()
                    repo.deleteOffers()
                    repo.deleteSave()

                    repo.saveTeams(importedTeams)
                    
                    repo.savePlayers(importedPlayers)

                    // Re-schedule
                    val season = 2026
                    val allGeneratedFixtures = generateFixturesForSeason(season, importedTeams, importedTeams.firstOrNull()?.id ?: 1L)
                    repo.saveFixtures(allGeneratedFixtures)

                    withContext(Dispatchers.Main) {
                        onSuccess()
                    }
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    onError(e.message ?: "Erro desconhecido ao ler o JSON")
                }
            }
        }
    }

    data class ParsedPlayer(
        val name: String,
        val age: Int,
        val position: String,
        val force: Int,
        val salary: Long
    )

    data class ParsedTeam(
        val name: String,
        val coach: String,
        val stadium: String,
        val capacity: Int,
        val rating: Int,
        val colorHex: String?,
        val players: List<ParsedPlayer>
    )

    private fun cleanMetadataValue(value: String): String {
        var clean = value
        clean = clean.replace(Regex("^[\\s\\p{Cntrl}]+"), "") // leading control/spaces
        clean = clean.replace(Regex("[\\x00-\\x1F\\x7F-\\x9F]"), "") // any controls
        
        if (clean.contains("...") || clean.contains("..")) {
            val parts = clean.split(Regex("\\.{2,}")).map { it.trim() }.filter { it.isNotEmpty() }
            val bestPart = parts.firstOrNull { !it.contains(".") && !it.contains("_") } ?: parts.lastOrNull()
            if (bestPart != null) {
                clean = bestPart
            }
        }
        
        clean = clean.replace(Regex("(?i)\\.png|\\.ban|\\.gif|\\.jpg|\\.jpeg|_logo|logo_|_bra|_esp|_arg|_ita"), "")
        clean = clean.trim(' ', '.', '_', '-', ',')
        return clean
    }

    private fun cleanString(input: String): String {
        val allowedChars = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789áéíóúçãõâêîôûÁÉÍÓÚÇÃÕÂÊÎÔÛ .,;()*-+_/\\#@%:=?[]\"'\t\n\r"
        val filtered = input.filter { it in allowedChars }
        return filtered.replace(Regex("[\\x00-\\x08\\x0B\\x0C\\x0E-\\x1F\\x7F-\\x9F]"), "")
    }

    private fun parseSingleBanContent(banContent: String): ParsedTeam {
        val cleanContent = cleanString(banContent)
        val lines = cleanContent.lines().map { it.trim() }.filter { it.isNotEmpty() }
        
        val positionPrefixes = setOf(
            "G", "Z", "L", "V", "M", "A", 
            "GOL", "ZAG", "LAT", "VOL", "MEI", "ATA",
            "GK", "DF", "MF", "FW"
        )
        
        val playerLines = mutableListOf<String>()
        val metadataLines = mutableListOf<String>()
        
        var colorHex: String? = null
        
        // Find explicit Hex colors like #053e83 in the entire content
        val hexMatch = Regex("#([0-9a-fA-F]{6})\\b").find(cleanContent)
        if (hexMatch != null) {
            colorHex = hexMatch.value
        }
        
        for (line in lines) {
            val parts = line.split(Regex("[,;\\t]")).map { it.trim() }
            val hasPosition = parts.isNotEmpty() && positionPrefixes.contains(parts[0].uppercase())
            val hasNumericValue = parts.any { it.toIntOrNull() != null }
            if ((hasPosition && parts.size >= 3) || (parts.size >= 4 && hasNumericValue)) {
                playerLines.add(line)
            } else {
                if (line.startsWith("#") && line.length in 4..8) {
                    if (colorHex == null) colorHex = line
                    continue
                }
                metadataLines.add(line)
            }
        }
        
        // Heuristic fallback for players if empty
        if (playerLines.isEmpty()) {
            for (line in lines) {
                val parts = line.split(Regex("[,;\\t]")).map { it.trim() }
                val numbers = parts.filter { it.toIntOrNull() != null }
                if (parts.size >= 3 && numbers.size >= 2) {
                    playerLines.add(line)
                } else {
                    metadataLines.add(line)
                }
            }
        }
        
        val teamName = cleanMetadataValue(metadataLines.getOrNull(0) ?: "Time Customizado")
        val coachName = cleanMetadataValue(metadataLines.getOrNull(1) ?: "Técnico Customizado")
        val stadiumName = cleanMetadataValue(metadataLines.getOrNull(2) ?: "Estádio Municipal")
        
        var stadiumCapacity = 30000
        metadataLines.getOrNull(3)?.let { capStr ->
            val cleanCap = capStr.replace(".", "").replace(",", "").filter { it.isDigit() }
            cleanCap.toIntOrNull()?.let { stadiumCapacity = it }
        }
        
        var rating = 70
        for (line in metadataLines) {
            if (line.contains("*") || line.contains("★")) {
                val stars = line.count { it == '*' || it == '★' }
                rating = 50 + (stars * 10)
            } else if (line.lowercase().contains("reputação") || line.lowercase().contains("reputacao")) {
                val num = line.filter { it.isDigit() }.toIntOrNull()
                if (num != null && num in 1..5) {
                    rating = 50 + (num * 10)
                }
            }
        }
        
        // Scan metadata lines for standard 6-digit hex code with no hash
        if (colorHex == null) {
            for (line in metadataLines) {
                if (Regex("^[0-9a-fA-F]{6}$").matches(line)) {
                    colorHex = "#$line"
                    break
                }
            }
        }
        
        if (rating > 99) rating = 99
        if (rating < 30) rating = 50
        
        val parsedPlayers = mutableListOf<ParsedPlayer>()
        for (pLine in playerLines) {
            val parts = pLine.split(Regex("[,;\\t]")).map { it.trim() }
            if (parts.size < 2) continue
            
            var pos = "MEI"
            var name = ""
            var age = 25
            var force = 70
            
            val partsList = parts.toMutableList()
            
            // Match position
            val posIndex = partsList.indexOfFirst { positionPrefixes.contains(it.uppercase()) }
            if (posIndex != -1) {
                val rawPos = partsList[posIndex].uppercase()
                pos = when (rawPos) {
                    "G", "GOL", "GK" -> "GOL"
                    "Z", "ZAG", "DF", "C" -> "ZAG"
                    "L", "LAT", "SB", "LD", "LE" -> "LAT"
                    "V", "VOL", "DM" -> "VOL"
                    "M", "MEI", "AM", "CM" -> "MEI"
                    "A", "ATA", "FW", "CF" -> "ATA"
                    else -> "MEI"
                }
                partsList.removeAt(posIndex)
            }
            
            // Match age and force
            val numericIndices = partsList.mapIndexedNotNull { index, s -> if (s.toIntOrNull() != null) index else null }
            if (numericIndices.size >= 2) {
                val val1 = partsList[numericIndices[0]].toInt()
                val val2 = partsList[numericIndices[1]].toInt()
                if (val1 in 15..45) {
                    age = val1
                    force = val2
                } else {
                    force = val1
                    age = val2
                }
                partsList.removeAt(numericIndices[1])
                partsList.removeAt(numericIndices[0])
            } else if (numericIndices.size == 1) {
                val val1 = partsList[numericIndices[0]].toInt()
                if (val1 in 15..45) {
                    age = val1
                } else {
                    force = val1
                }
                partsList.removeAt(numericIndices[0])
            }
            
            // Longest remaining is the clean name
            val remainingNonEmpty = partsList.filter { it.isNotEmpty() }
            name = cleanMetadataValue(remainingNonEmpty.maxByOrNull { it.length } ?: "Jogador")
            
            parsedPlayers.add(
                ParsedPlayer(
                    name = name,
                    age = age,
                    position = pos,
                    force = force,
                    salary = force * 2200L
                )
            )
        }
        
        return ParsedTeam(
            name = teamName,
            coach = coachName,
            stadium = stadiumName,
            capacity = stadiumCapacity,
            rating = rating,
            colorHex = colorHex,
            players = parsedPlayers
        )
    }

    /**
     * Import custom rosters / teams from Elifoot / Brasfoot .BAN text format!
     */
    fun importBanData(banContent: String, onSuccess: (String) -> Unit, onError: (String) -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val parsed = parseSingleBanContent(banContent)
                
                val defaultTeams = DefaultData.getTeamsForCountry(_selectedCountry.value).mapIndexed { idx, t ->
                    Team(
                        id = (idx + 1).toLong(),
                        name = t.name,
                        city = t.city,
                        state = t.state,
                        country = _selectedCountry.value,
                        division = t.division,
                        rating = t.rating,
                        stadiumName = t.stadium,
                        logoUrl = DefaultData.getLogoForTeam(t.name, _selectedCountry.value),
                        isPlayerControlled = false,
                        colorHex = null
                    )
                }

                val finalTeams = defaultTeams.toMutableList()
                val importedPlayers = mutableListOf<Player>()

                val existingIdx = finalTeams.indexOfFirst { 
                    it.name.lowercase().trim() == parsed.name.lowercase().trim() 
                }

                val targetId: Long
                val targetDiv: Int
                val targetIsPlayerControlled: Boolean
                val replacedIndices = mutableSetOf<Int>()

                if (existingIdx != -1) {
                    targetId = finalTeams[existingIdx].id
                    targetDiv = finalTeams[existingIdx].division
                    targetIsPlayerControlled = finalTeams[existingIdx].isPlayerControlled
                    
                    finalTeams[existingIdx] = Team(
                        id = targetId,
                        name = parsed.name,
                        city = finalTeams[existingIdx].city,
                        state = finalTeams[existingIdx].state,
                        country = _selectedCountry.value,
                        division = targetDiv,
                        isPlayerControlled = targetIsPlayerControlled,
                        rating = parsed.rating,
                        stadiumName = parsed.stadium,
                        logoUrl = DefaultData.getLogoForTeam(parsed.name, _selectedCountry.value),
                        rivalTeamId = finalTeams[existingIdx].rivalTeamId,
                        colorHex = parsed.colorHex
                    )
                    replacedIndices.add(existingIdx)
                } else {
                    val replaceableIdx = finalTeams.indexOfFirst { team ->
                        !team.isPlayerControlled
                    }
                    if (replaceableIdx != -1) {
                        targetId = finalTeams[replaceableIdx].id
                        targetDiv = finalTeams[replaceableIdx].division
                        targetIsPlayerControlled = finalTeams[replaceableIdx].isPlayerControlled
                        
                        finalTeams[replaceableIdx] = Team(
                            id = targetId,
                            name = parsed.name,
                            city = finalTeams[replaceableIdx].city,
                            state = finalTeams[replaceableIdx].state,
                            country = _selectedCountry.value,
                            division = targetDiv,
                            isPlayerControlled = targetIsPlayerControlled,
                            rating = parsed.rating,
                            stadiumName = parsed.stadium,
                            logoUrl = DefaultData.getLogoForTeam(parsed.name, _selectedCountry.value),
                            rivalTeamId = finalTeams[replaceableIdx].rivalTeamId,
                            colorHex = parsed.colorHex
                        )
                        replacedIndices.add(replaceableIdx)
                    } else {
                        targetId = (finalTeams.size + 1).toLong()
                        targetDiv = 4
                        finalTeams.add(
                            Team(
                                id = targetId,
                                name = parsed.name,
                                city = "Cidade",
                                state = "UF",
                                country = _selectedCountry.value,
                                division = targetDiv,
                                rating = parsed.rating,
                                stadiumName = parsed.stadium,
                                logoUrl = DefaultData.getLogoForTeam(parsed.name, _selectedCountry.value),
                                colorHex = parsed.colorHex
                            )
                        )
                    }
                }

                for (p in parsed.players) {
                    importedPlayers.add(
                        Player(
                            teamId = targetId,
                            name = p.name,
                            age = p.age,
                            position = p.position,
                            force = p.force,
                            salary = p.salary
                        )
                    )
                }

                repo.deleteTeams()
                repo.deletePlayers()
                repo.deleteFixtures()
                repo.deleteOffers()
                repo.deleteSave()

                repo.saveTeams(finalTeams)

                val finalPlayersToSave = importedPlayers.toMutableList()
                for (t in finalTeams) {
                    val wasReplaced = finalTeams.indexOfFirst { it.id == t.id } in replacedIndices
                    if (!wasReplaced) {
                        val roster = DefaultData.generateRosterForTeam(t.id, t.rating, t.name, _selectedCountry.value)
                        finalPlayersToSave.addAll(roster)
                    }
                }

                repo.savePlayers(finalPlayersToSave)

                val season = 2026
                val allGeneratedFixtures = generateFixturesForSeason(season, finalTeams, finalTeams.firstOrNull()?.id ?: 1L)
                repo.saveFixtures(allGeneratedFixtures)

                withContext(Dispatchers.Main) {
                    onSuccess("Time '${parsed.name}' importado com sucesso! Estádio: ${parsed.stadium}, Técnico: ${parsed.coach}, ${parsed.players.size} jogadores carregados.")
                }

            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    onError("Erro ao ler o arquivo .BAN: ${e.message}")
                }
            }
        }
    }

    /**
     * Unified loader for MOD/PATCH files (either a single .BAN file or a .ZIP package containing BANs & PNGs).
     */
    fun importModFile(
        uri: android.net.Uri,
        context: android.content.Context,
        onSuccess: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                // Detect if it is a ZIP by reading the first 4 bytes
                val isZip = try {
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        val header = ByteArray(4)
                        val read = stream.read(header)
                        read == 4 && 
                        header[0] == 0x50.toByte() && 
                        header[1] == 0x4B.toByte() && 
                        header[2] == 0x03.toByte() && 
                        header[3] == 0x04.toByte()
                    } ?: false
                } catch (e: Exception) {
                    false
                }

                val parsedTeamsList = mutableListOf<ParsedTeam>()
                val localLogosMap = mutableMapOf<String, String>()

                if (isZip) {
                    // Extract ZIP entries using robust ZipInputStream
                    context.contentResolver.openInputStream(uri)?.use { inputStream ->
                        val zip = java.util.zip.ZipInputStream(inputStream)
                        while (true) {
                            val entry = zip.nextEntry ?: break
                            val entryName = entry.name
                            if (entry.isDirectory || entryName.contains("__MACOSX") || entryName.substringAfterLast("/").startsWith(".")) {
                                zip.closeEntry()
                                continue
                            }

                            val bytes = zip.readBytes()
                            val lowerName = entryName.lowercase()
                            
                            if (lowerName.endsWith(".ban")) {
                                val banContent = try {
                                    String(bytes, charset("Windows-1252"))
                                } catch (e: Exception) {
                                    String(bytes, Charsets.UTF_8)
                                }
                                val parsed = parseSingleBanContent(banContent)
                                parsedTeamsList.add(parsed)
                            } else if (lowerName.endsWith(".png")) {
                                val fileName = entryName.substringAfterLast("/").lowercase()
                                val key = fileName.substringBeforeLast(".").replace(Regex("[^a-z0-9]"), "")
                                
                                val logosDir = java.io.File(context.filesDir, "logos")
                                if (!logosDir.exists()) logosDir.mkdirs()
                                val logoFile = java.io.File(logosDir, fileName)
                                try {
                                    logoFile.writeBytes(bytes)
                                    localLogosMap[key] = logoFile.absolutePath
                                } catch (_: Exception) {
                                }
                            }
                            zip.closeEntry()
                        }
                    }
                } else {
                    // Standard single BAN file
                    val banContent = context.contentResolver.openInputStream(uri)?.use { stream ->
                        val bytes = stream.readBytes()
                        try {
                            String(bytes, charset("Windows-1252"))
                        } catch (e: Exception) {
                            String(bytes, Charsets.UTF_8)
                        }
                    } ?: throw Exception("Não foi possível ler o arquivo .ban")
                    val parsed = parseSingleBanContent(banContent)
                    parsedTeamsList.add(parsed)
                }

                if (parsedTeamsList.isEmpty()) {
                    throw Exception("Nenhum time válido (.ban) foi encontrado para importação.")
                }

                // 1. Load default teams for the active country to ensure a full 80-club league structure
                val defaultTeams = DefaultData.getTeamsForCountry(_selectedCountry.value).mapIndexed { idx, t ->
                    Team(
                        id = (idx + 1).toLong(),
                        name = t.name,
                        city = t.city,
                        state = t.state,
                        country = _selectedCountry.value,
                        division = t.division,
                        rating = t.rating,
                        stadiumName = t.stadium,
                        logoUrl = DefaultData.getLogoForTeam(t.name, _selectedCountry.value),
                        isPlayerControlled = false,
                        colorHex = null
                    )
                }

                val finalTeams = defaultTeams.toMutableList()
                val importedPlayers = mutableListOf<Player>()

                // Keep track of which default teams we replace
                val replacedIndices = mutableSetOf<Int>()

                for (customTeam in parsedTeamsList) {
                    val normalizedCustomName = customTeam.name.lowercase().replace(Regex("[^a-z0-9]"), "")
                    
                    // Match logo from our extracted ZIP files
                    var matchedLogoUrl = DefaultData.getLogoForTeam(customTeam.name, _selectedCountry.value)
                    val matchedPath = localLogosMap[normalizedCustomName] ?: localLogosMap.entries.firstOrNull { 
                        normalizedCustomName.contains(it.key) || it.key.contains(normalizedCustomName) 
                    }?.value
                    if (matchedPath != null) {
                        matchedLogoUrl = matchedPath
                    }

                    // Look up if a team with the same name already exists in the default league
                    val existingIdx = finalTeams.indexOfFirst { 
                        it.name.lowercase().trim() == customTeam.name.lowercase().trim() 
                    }

                    val targetId: Long
                    val targetDiv: Int
                    val targetIsPlayerControlled: Boolean

                    if (existingIdx != -1) {
                        targetId = finalTeams[existingIdx].id
                        targetDiv = finalTeams[existingIdx].division
                        targetIsPlayerControlled = finalTeams[existingIdx].isPlayerControlled
                        
                        finalTeams[existingIdx] = Team(
                            id = targetId,
                            name = customTeam.name,
                            city = finalTeams[existingIdx].city,
                            state = finalTeams[existingIdx].state,
                            country = _selectedCountry.value,
                            division = targetDiv,
                            isPlayerControlled = targetIsPlayerControlled,
                            rating = customTeam.rating,
                            stadiumName = customTeam.stadium,
                            logoUrl = matchedLogoUrl,
                            rivalTeamId = finalTeams[existingIdx].rivalTeamId,
                            colorHex = customTeam.colorHex
                        )
                        replacedIndices.add(existingIdx)
                    } else {
                        // Find a replaceable default team (one that isn't player-controlled and hasn't been replaced yet)
                        var replaceableIdx = -1
                        for (i in finalTeams.indices) {
                            if (i !in replacedIndices && !finalTeams[i].isPlayerControlled) {
                                replaceableIdx = i
                                break
                            }
                        }
                        if (replaceableIdx != -1) {
                            targetId = finalTeams[replaceableIdx].id
                            targetDiv = finalTeams[replaceableIdx].division
                            targetIsPlayerControlled = finalTeams[replaceableIdx].isPlayerControlled
                            
                            finalTeams[replaceableIdx] = Team(
                                id = targetId,
                                name = customTeam.name,
                                city = finalTeams[replaceableIdx].city,
                                state = finalTeams[replaceableIdx].state,
                                country = _selectedCountry.value,
                                division = targetDiv,
                                isPlayerControlled = targetIsPlayerControlled,
                                rating = customTeam.rating,
                                stadiumName = customTeam.stadium,
                                logoUrl = matchedLogoUrl,
                                rivalTeamId = finalTeams[replaceableIdx].rivalTeamId,
                                colorHex = customTeam.colorHex
                            )
                            replacedIndices.add(replaceableIdx)
                        } else {
                            // Fallback: append
                            targetId = (finalTeams.size + 1).toLong()
                            targetDiv = 4
                            val newTeam = Team(
                                id = targetId,
                                name = customTeam.name,
                                city = "Cidade",
                                state = "UF",
                                country = _selectedCountry.value,
                                division = targetDiv,
                                rating = customTeam.rating,
                                stadiumName = customTeam.stadium,
                                logoUrl = matchedLogoUrl,
                                colorHex = customTeam.colorHex
                            )
                            finalTeams.add(newTeam)
                        }
                    }

                    // Process players for this team
                    for (p in customTeam.players) {
                        importedPlayers.add(
                            Player(
                                teamId = targetId,
                                name = p.name,
                                age = p.age,
                                position = p.position,
                                force = p.force,
                                salary = p.salary
                            )
                        )
                    }
                }

                // 2. Clear old save game and overwrite the database with integrated teams/players
                repo.deleteTeams()
                repo.deletePlayers()
                repo.deleteFixtures()
                repo.deleteOffers()
                repo.deleteSave()

                repo.saveTeams(finalTeams)
                
                // Add default players for all other teams that were NOT replaced
                val finalPlayersToSave = importedPlayers.toMutableList()
                for (t in finalTeams) {
                    val wasReplaced = finalTeams.indexOfFirst { it.id == t.id } in replacedIndices
                    if (!wasReplaced) {
                        // Generate roster
                        val roster = DefaultData.generateRosterForTeam(t.id, t.rating, t.name, _selectedCountry.value)
                        finalPlayersToSave.addAll(roster)
                    }
                }

                repo.savePlayers(finalPlayersToSave)

                // Generate new fixtures schedule for the season
                val season = 2026
                val allGeneratedFixtures = generateFixturesForSeason(season, finalTeams, finalTeams.firstOrNull()?.id ?: 1L)
                repo.saveFixtures(allGeneratedFixtures)

                withContext(Dispatchers.Main) {
                    val message = if (isZip) {
                        "Patch (.ZIP) importado com sucesso! ${parsedTeamsList.size} times e seus escudos (.png) foram integrados perfeitamente."
                    } else {
                        "Time '${parsedTeamsList.first().name}' importado com sucesso do arquivo .BAN!"
                    }
                    onSuccess(message)
                }

            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    onError(e.message ?: "Erro desconhecido ao processar o arquivo")
                }
            }
        }
    }

    // EDITOR API
    fun ensureRosterForTeam(teamId: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val existingPlayers = repo.getPlayersByTeam(teamId)
                if (existingPlayers.isEmpty()) {
                    val team = repo.getTeam(teamId) ?: GlobalFootballSystem.getVirtualTeam(teamId)
                    val roster = DefaultData.generateRosterForTeam(team.id, team.rating, team.name, team.country)
                    repo.savePlayers(roster)
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    fun ensureSaveActiveForEditor() {
        if (_currentSaveId.value == null) {
            selectSaveSlot("1")
        }
    }

    fun saveTeamFromEditor(team: Team) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                if (team.id == 0L) {
                    repo.saveTeams(listOf(team))
                    _toastMessage.emit("Time '${team.name}' criado com sucesso!")
                } else {
                    repo.updateTeam(team)
                    _toastMessage.emit("Time '${team.name}' atualizado!")
                }
            } catch (e: Exception) {
                _toastMessage.emit("Erro ao salvar time: ${e.message}")
            }
        }
    }

    fun deleteTeamFromEditor(teamId: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val team = repo.getTeam(teamId)
                if (team != null) {
                    val players = repo.getPlayersByTeam(teamId)
                    players.forEach { repo.deletePlayer(it.id) }
                    repo.deleteTeam(teamId)
                    _toastMessage.emit("Time '${team.name}' e seus jogadores foram excluídos!")
                }
            } catch (e: Exception) {
                _toastMessage.emit("Erro ao excluir time: ${e.message}")
            }
        }
    }

    fun savePlayerFromEditor(player: Player) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                if (player.id == 0L) {
                    repo.savePlayers(listOf(player))
                    _toastMessage.emit("Jogador '${player.name}' criado com sucesso!")
                } else {
                    repo.updatePlayer(player)
                    _toastMessage.emit("Jogador '${player.name}' atualizado!")
                }
            } catch (e: Exception) {
                _toastMessage.emit("Erro ao salvar jogador: ${e.message}")
            }
        }
    }

    fun deletePlayerFromEditor(playerId: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val player = repo.getPlayer(playerId)
                if (player != null) {
                    repo.deletePlayer(playerId)
                    _toastMessage.emit("Jogador '${player.name}' excluído!")
                }
            } catch (e: Exception) {
                _toastMessage.emit("Erro ao excluir jogador: ${e.message}")
            }
        }
    }

    fun transferPlayerFromEditor(playerId: Long, newTeamId: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val player = repo.getPlayer(playerId)
                val newTeam = repo.getTeam(newTeamId)
                if (player != null && newTeam != null) {
                    val updated = player.copy(teamId = newTeamId, isStarter = false)
                    repo.updatePlayer(updated)
                    _toastMessage.emit("${player.name} transferido para ${newTeam.name}!")
                }
            } catch (e: Exception) {
                _toastMessage.emit("Erro ao transferir jogador: ${e.message}")
            }
        }
    }
}
