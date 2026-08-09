package com.example.ui.viewmodel

import android.content.Context
import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AppDatabase
import com.example.data.DefaultData
import com.example.data.Fixture
import com.example.data.GameCalendar
import com.example.data.GameRepository
import com.example.data.GameSave
import com.example.data.HistoricalRecord
import com.example.data.Player
import com.example.data.Team
import com.example.data.TransactionRecord
import com.example.data.ClubLegend
import com.example.data.CoachOffer
import com.example.data.HistoricoEvolucao
import com.example.data.TransferOrder
import com.example.data.TransferInstallment
import com.example.data.PlayerLoan
import com.google.gson.Gson
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SaveSlot(
    val id: String,
    val exists: Boolean,
    val coachName: String = "",
    val teamName: String = "",
    val season: Int = 2026,
    val week: Int = 1,
    val balance: Long = 0L
)

class SaveManagerViewModel(
    application: Application
) : AndroidViewModel(application) {

    private val defaultRepository by lazy {
        val db = AppDatabase.getDatabase(getApplication())
        GameRepository(db)
    }
    private val context: Context get() = getApplication()

    companion object {
        const val MAX_SAVE_SLOTS = 5
    }

    private val _currentSaveId = MutableStateFlow<String?>(null)
    val currentSaveId: StateFlow<String?> = _currentSaveId.asStateFlow()

    private val _saveSlots = MutableStateFlow<List<SaveSlot>>(emptyList())
    val saveSlots: StateFlow<List<SaveSlot>> = _saveSlots.asStateFlow()

    private val _gameSave = MutableStateFlow<GameSave?>(null)
    val gameSave: StateFlow<GameSave?> = _gameSave.asStateFlow()

    private val _availableTeams = MutableStateFlow<List<Team>>(emptyList())
    val availableTeams: StateFlow<List<Team>> = _availableTeams.asStateFlow()

    private val _toastMessage = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val toastMessage = _toastMessage.asSharedFlow()

    init {
        loadSaveSlots()
    }

    fun loadSaveSlots() {
        viewModelScope.launch(Dispatchers.IO) {
            val slots = mutableListOf<SaveSlot>()
            for (i in 1..MAX_SAVE_SLOTS) {
                val slotId = i.toString()
                val dbName = if (slotId == "1") "brasfut_retro_database" else "brasfut_retro_database_$slotId"
                val dbInstance = AppDatabase.getDatabaseWithName(context, dbName)
                val repo = GameRepository(dbInstance)
                val save = repo.getGameSave()

                if (save != null) {
                    val userTeam = repo.getTeam(save.playerTeamId)
                    slots.add(
                        SaveSlot(
                            id = slotId,
                            exists = true,
                            coachName = save.coachName,
                            teamName = userTeam?.name ?: "Time Desconhecido",
                            season = save.currentSeason,
                            week = save.currentWeek,
                            balance = save.bankBalance
                        )
                    )
                } else {
                    slots.add(
                        SaveSlot(
                            id = slotId,
                            exists = false
                        )
                    )
                }
            }
            _saveSlots.value = slots
        }
    }

    fun selectSaveSlot(slotId: String) {
        _currentSaveId.value = slotId
        viewModelScope.launch(Dispatchers.IO) {
            val dbName = if (slotId == "1") "brasfut_retro_database" else "brasfut_retro_database_$slotId"
            val dbInstance = AppDatabase.getDatabaseWithName(context, dbName)
            val repo = GameRepository(dbInstance)
            val save = repo.getGameSave()
            _gameSave.value = save

            val teams = repo.getAllTeams()
            _availableTeams.value = teams
        }
    }

    fun startNewGameInSlot(slotId: String, coachName: String, selectedTeam: Team) {
        viewModelScope.launch(Dispatchers.IO) {
            val dbName = if (slotId == "1") "brasfut_retro_database" else "brasfut_retro_database_$slotId"
            val dbInstance = AppDatabase.getDatabaseWithName(context, dbName)
            val repo = GameRepository(dbInstance)

            val newSave = GameSave(
                id = 1,
                coachName = coachName.ifBlank { "Técnico" },
                playerTeamId = selectedTeam.id,
                currentSeason = 2026,
                currentWeek = 1,
                bankBalance = 5_000_000L
            )

            repo.withTransaction {
                // Clear all old tables in slot for clean start
                repo.deleteSave()
                repo.deleteTeams()
                repo.deletePlayers()
                repo.deleteFixtures()
                repo.deleteTransactions()
                repo.deleteOrders()
                repo.deleteLegends()
                repo.deleteRecords()
                repo.deleteOffers()
                repo.deleteAllHistorico()
                repo.deleteInstallments()
                repo.deleteLoans()

                // Save Game State
                repo.saveGameSave(newSave)

                // Populate fresh immutable initial game data for all countries/leagues
                val initialTeams = mutableListOf<Team>()
                val initialPlayers = mutableListOf<Player>()

                for (countryKey in com.example.data.GlobalFootballSystem.keys) {
                    val countryTeams = DefaultData.getTeamsForCountry(countryKey)
                    for (t in countryTeams) {
                        val globalId = com.example.data.GlobalFootballSystem.getGlobalId(countryKey, t.name)
                        val isUserTeam = (globalId == selectedTeam.id)
                        val teamObj = Team(
                            id = globalId,
                            name = t.name,
                            city = t.city,
                            state = t.state,
                            country = countryKey,
                            division = t.division,
                            rating = t.rating,
                            stadiumName = t.stadium,
                            logoUrl = DefaultData.getLogoForTeam(t.name, countryKey),
                            isPlayerControlled = isUserTeam
                        )
                        initialTeams.add(teamObj)
                        val roster = DefaultData.generateRosterForTeam(globalId, t.rating, t.name, countryKey)
                        initialPlayers.addAll(roster)
                    }
                }

                repo.saveTeams(initialTeams)
                repo.savePlayers(initialPlayers)
            }

            // Generate initial fixtures for Season 2026
            val teams = repo.getAllTeams()
            if (teams.isNotEmpty()) {
                val calendarUseCase = com.example.usecase.GenerateCalendarUseCase(repo)
                val initialFixtures = mutableListOf<com.example.data.Fixture>()
                val groupedTeams = teams.groupBy { Pair(it.country, it.division) }
                for ((_, teamGroup) in groupedTeams) {
                    if (teamGroup.size >= 2) {
                        val divCode = when (teamGroup.firstOrNull()?.division) {
                            1 -> "SERIE_A"
                            2 -> "SERIE_B"
                            3 -> "SERIE_C"
                            else -> "SERIE_D"
                        }
                        val groupFixtures = calendarUseCase.generateRoundRobinFixtures(2026, teamGroup, divCode, 1)
                        initialFixtures.addAll(groupFixtures)
                    }
                }
                val worldCupFixtures = com.example.data.SuperMundialSystem.generateGroupStageFixtures(2026, teams, selectedTeam.id)
                initialFixtures.addAll(worldCupFixtures)
                repo.saveFixtures(initialFixtures)
            }

            _currentSaveId.value = slotId
            _gameSave.value = newSave

            _toastMessage.emit("Carreira iniciada com o ${selectedTeam.name}!")
            loadSaveSlots()
        }
    }

    fun deleteSaveSlot(slotId: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val dbName = if (slotId == "1") "brasfut_retro_database" else "brasfut_retro_database_$slotId"
            val dbInstance = AppDatabase.getDatabaseWithName(context, dbName)
            val repo = GameRepository(dbInstance)

            repo.deleteSave()
            repo.deleteTeams()
            repo.deletePlayers()
            repo.deleteFixtures()
            repo.deleteTransactions()
            repo.deleteOrders()
            repo.deleteLegends()
            repo.deleteRecords()
            repo.deleteOffers()
            repo.deleteAllHistorico()
            repo.deleteInstallments()
            repo.deleteLoans()

            AppDatabase.closeAndRemoveDatabase(dbName)

            if (_currentSaveId.value == slotId) {
                _currentSaveId.value = null
                _gameSave.value = null
            }

            _toastMessage.emit("Save deletado com sucesso.")
            loadSaveSlots()
        }
    }

    fun exitToSavesMenu() {
        _currentSaveId.value = null
        _gameSave.value = null
        loadSaveSlots()
    }

    private fun getRepositoryForSlot(slotId: String): GameRepository {
        val dbName = if (slotId == "1") "brasfut_retro_database" else "brasfut_retro_database_$slotId"
        val dbInstance = AppDatabase.getDatabaseWithName(context, dbName)
        return GameRepository(dbInstance)
    }

    data class SaveBackupData(
        val backupVersion: Int = 1,
        val databaseVersion: Int = 17,
        val appVersion: String = "1.0",
        val createdAt: Long = System.currentTimeMillis(),
        val save: GameSave,
        val teams: List<Team>,
        val players: List<Player>,
        val fixtures: List<Fixture>,
        val records: List<HistoricalRecord>? = emptyList(),
        val transactions: List<TransactionRecord>? = emptyList(),
        val installments: List<TransferInstallment>? = emptyList(),
        val loans: List<PlayerLoan>? = emptyList(),
        val legends: List<ClubLegend>? = emptyList(),
        val offers: List<CoachOffer>? = emptyList(),
        val orders: List<TransferOrder>? = emptyList(),
        val historicoEvolucao: List<HistoricoEvolucao>? = emptyList()
    )

    suspend fun exportSaveToJson(slotId: String): String {
        return try {
            val repo = getRepositoryForSlot(slotId)
            val save = repo.getGameSave() ?: return ""
            val teams = repo.getAllTeams()
            val players = repo.getAllPlayers()
            val fixtures = repo.getAllFixtures()
            val records = repo.getAllHistoricalRecords()
            val transactions = repo.getAllTransactions()
            val installments = repo.getAllInstallments()
            val loans = repo.getAllLoans()
            val legends = repo.getAllLegends()
            val offers = repo.getAllOffers()
            val orders = repo.getOrders()
            val historico = repo.getAllHistorico()

            val backup = SaveBackupData(
                backupVersion = 1,
                databaseVersion = 17,
                appVersion = "1.0",
                createdAt = System.currentTimeMillis(),
                save = save,
                teams = teams,
                players = players,
                fixtures = fixtures,
                records = records,
                transactions = transactions,
                installments = installments,
                loans = loans,
                legends = legends,
                offers = offers,
                orders = orders,
                historicoEvolucao = historico
            )
            Gson().toJson(backup)
        } catch (_: Exception) {
            ""
        }
    }

    fun validateBackupIntegrity(backup: SaveBackupData): Boolean {
        if (backup.backupVersion < 1) return false
        if (backup.databaseVersion <= 0) return false
        if (backup.save == null) return false
        if (backup.teams.isNullOrEmpty()) return false
        if (backup.players.isNullOrEmpty()) return false

        val teamIds = backup.teams.map { it.id }.toSet()
        if (teamIds.size != backup.teams.size) return false
        if (!teamIds.contains(backup.save.playerTeamId)) return false

        val playerIds = mutableSetOf<Long>()
        for (player in backup.players) {
            if (player.id != 0L && !playerIds.add(player.id)) return false
            if (player.teamId != 0L && !teamIds.contains(player.teamId)) return false
            if (player.contractDurationWeeks < 0) return false
            if (player.force !in 1..99) return false
        }

        val fixtureList = backup.fixtures ?: emptyList()
        for (fixture in fixtureList) {
            if (!teamIds.contains(fixture.homeTeamId) || !teamIds.contains(fixture.awayTeamId)) {
                return false
            }
        }

        if (backup.save.currentSeason < 2000 || backup.save.currentWeek < 1) return false

        return true
    }

    suspend fun importSaveFromJson(slotId: String, jsonStr: String): Boolean {
        return try {
            val gson = Gson()
            val backup = gson.fromJson(jsonStr, SaveBackupData::class.java) ?: return false

            if (!validateBackupIntegrity(backup)) {
                _toastMessage.emit("Backup inválido ou incompatível.")
                return false
            }

            val repo = getRepositoryForSlot(slotId)
            repo.withTransaction {
                repo.deleteSave()
                repo.deleteTeams()
                repo.deletePlayers()
                repo.deleteFixtures()
                repo.deleteRecords()
                repo.deleteTransactions()
                repo.deleteInstallments()
                repo.deleteLoans()
                repo.deleteLegends()
                repo.deleteOffers()
                repo.deleteOrders()
                repo.deleteAllHistorico()

                repo.saveGameSave(backup.save)
                repo.saveTeams(backup.teams)
                repo.savePlayers(backup.players)
                repo.saveFixtures(backup.fixtures)

                val recordsList = backup.records ?: emptyList()
                if (recordsList.isNotEmpty()) {
                    repo.saveRecords(recordsList)
                }
                val txList = backup.transactions ?: emptyList()
                for (tx in txList) {
                    repo.saveTransaction(tx)
                }
                val instList = backup.installments ?: emptyList()
                if (instList.isNotEmpty()) {
                    repo.saveInstallments(instList)
                }
                val loansList = backup.loans ?: emptyList()
                if (loansList.isNotEmpty()) {
                    repo.saveLoans(loansList)
                }
                val legendsList = backup.legends ?: emptyList()
                if (legendsList.isNotEmpty()) {
                    repo.saveLegends(legendsList)
                }
                val offersList = backup.offers ?: emptyList()
                if (offersList.isNotEmpty()) {
                    repo.saveOffers(offersList)
                }
                val ordersList = backup.orders ?: emptyList()
                for (order in ordersList) {
                    repo.saveOrder(order)
                }
                val histList = backup.historicoEvolucao ?: emptyList()
                if (histList.isNotEmpty()) {
                    repo.saveHistoricoEvolucaoList(histList)
                }

                val restoredSave = repo.getGameSave()
                val restoredTeams = repo.getAllTeams()
                val restoredPlayers = repo.getAllPlayers()
                if (restoredSave == null || restoredTeams.isEmpty() || restoredPlayers.isEmpty()) {
                    throw IllegalStateException("Integridade pós-restauração falhou.")
                }
            }
            loadSaveSlots()
            _toastMessage.emit("Save restaurado com sucesso!")
            true
        } catch (_: Exception) {
            _toastMessage.emit("Erro ao restaurar backup.")
            false
        }
    }

}
