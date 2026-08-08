package com.example.ui.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AppDatabase
import com.example.data.DefaultData
import com.example.data.GameCalendar
import com.example.data.GameRepository
import com.example.data.GameSave
import com.example.data.Team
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
    private val defaultRepository: GameRepository,
    private val context: Context
) : ViewModel() {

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

                // Save Game State
                repo.saveGameSave(newSave)

                // Populate default teams and players into the new save database
                var defaultTeams = defaultRepository.getAllTeams()
                var defaultPlayers = defaultRepository.getAllPlayers()

                if (defaultTeams.isEmpty()) {
                    val countryKey = selectedTeam.country ?: "Brasil"
                    val countryTeams = DefaultData.getTeamsForCountry(countryKey)
                    val generatedTeams = countryTeams.map { t ->
                        val globalId = com.example.data.GlobalFootballSystem.getGlobalId(countryKey, t.name)
                        Team(
                            id = globalId,
                            name = t.name,
                            city = t.city,
                            state = t.state,
                            country = countryKey,
                            division = t.division,
                            rating = t.rating,
                            stadiumName = t.stadium,
                            logoUrl = DefaultData.getLogoForTeam(t.name, countryKey)
                        )
                    }
                    val generatedPlayers = generatedTeams.flatMap { t ->
                        DefaultData.generateRosterForTeam(t.id, t.rating, t.name, countryKey)
                    }
                    defaultTeams = generatedTeams
                    defaultPlayers = generatedPlayers
                }

                repo.saveTeams(defaultTeams)
                repo.savePlayers(defaultPlayers)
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
}
