package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.viewModelScope
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.AppDatabase
import com.example.data.GameSave
import com.example.data.TransactionRecord
import com.example.data.GameRepository
import com.example.data.Player
import com.example.data.Team
import com.example.data.local.SlotDatabaseFactory
import com.example.data.repository.GameSaveRepository
import com.example.usecase.ProcessTransfersUseCase
import com.example.util.DefaultDispatcherProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class EditorAndCalendarRegressionTest {
    private lateinit var database: AppDatabase
    private lateinit var repository: GameRepository

    @Before
    fun setUp() {
        database = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(), AppDatabase::class.java
        ).build()
        repository = GameRepository(database)
    }

    @After
    fun closeDatabase() {
        database.close()
    }

    @Test
    fun newCareerKeepsEditedClubAndPlayersAndRejectsAnotherStart() = runBlocking {
        val cruzeiroId = com.example.data.GlobalFootballSystem.getGlobalId("Brasil", "Cruzeiro")
        repository.prepareCareerSelection()
        val club = requireNotNull(repository.getTeam(cruzeiroId)).copy(rating = 99)
        val editedPlayer = player(9, 99).copy(teamId = cruzeiroId, potential = 99)
        val customClub = club.copy(id = 42_000, name = "Clube personalizado")
        repository.updateTeam(club)
        repository.saveTeams(listOf(customClub))
        repository.savePlayers(listOf(editedPlayer))
        val save = GameSave(coachName = "Técnica", playerTeamId = cruzeiroId)

        repository.initializeCareer(cruzeiroId) { selected, _ ->
            assertEquals(club.copy(isPlayerControlled = true), selected)
            saveGameSave(save)
        }
        assertEquals(listOf(editedPlayer), repository.getPlayersByTeam(cruzeiroId))
        assertEquals(customClub, repository.getTeam(customClub.id))
        assertTrue(repository.getPlayersByTeam(customClub.id).isNotEmpty())

        val repeatedStart = runCatching {
            repository.initializeCareer(cruzeiroId) { _, _ ->
                error("Uma carreira ocupada não deve executar a inicialização.")
            }
        }
        assertTrue(repeatedStart.exceptionOrNull()?.message.orEmpty().contains("slot contém"))
        assertEquals(save, repository.getGameSave())
        assertEquals(editedPlayer, repository.getPlayer(editedPlayer.id))
    }

    @Test
    fun openingCruzeiroPreparesOnlyItsRosterAndKeepsAllThirtyEditsInNewCareer() = runBlocking {
        val cruzeiroId = com.example.data.GlobalFootballSystem.getGlobalId("Brasil", "Cruzeiro")
        repository.prepareCareerSelection()
        val club = requireNotNull(repository.getTeam(cruzeiroId))
        val conflictingId = cruzeiroId * 1000L + 1
        val existingPlayer = player(conflictingId, 73).copy(teamId = 0)
        repository.savePlayers(listOf(existingPlayer))

        repository.prepareEditorRoster(cruzeiroId)
        val originalRoster = repository.getPlayersByTeam(cruzeiroId)
        assertEquals(30, originalRoster.size)
        assertEquals(31, repository.countPlayersFlow().first())
        assertEquals(existingPlayer, repository.getPlayer(conflictingId))
        repository.prepareEditorRoster(cruzeiroId)
        assertEquals(originalRoster, repository.getPlayersByTeam(cruzeiroId))

        repository.saveEditedTeam(club.copy(rating = 99))
        val editedRoster = originalRoster.map { it.copy(force = 99, potential = 99) }.associateBy { it.id }
        repository.initializeCareer(cruzeiroId) { _, _ ->
            saveGameSave(GameSave(coachName = "Técnica", playerTeamId = cruzeiroId))
        }

        assertEquals(editedRoster, repository.getPlayersByTeam(cruzeiroId).associateBy { it.id })
        assertEquals(existingPlayer, repository.getPlayer(conflictingId))
        assertEquals(76_321, repository.countPlayersFlow().first())
    }

    @Test
    fun newCareerRejectsAuxiliaryProgressEvenWithoutGameSave() = runBlocking {
        val marker = TransactionRecord(
            id = 10, week = 1, season = 2026, type = "RECEITA", description = "Progresso existente",
            amount = 80, isIncome = true
        )
        repository.saveTransaction(marker)
        repository.prepareCareerSelection()
        var started = false
        val result = runCatching {
            repository.initializeCareer(1) { _, _ -> started = true }
        }
        assertTrue(result.isFailure)
        assertFalse(started)
        assertTrue(repository.getAllTeams().isEmpty())
        assertEquals(listOf(marker), repository.getAllTransactions())
    }

    @Test
    fun savingCruzeiroAt99RepairsPreviouslyUnevenRosterAndLeavesOtherTeamsUntouched() = runBlocking {
        val cruzeiro = Team(id = 1, name = "Cruzeiro", city = "Belo Horizonte", state = "MG", division = 1, rating = 99)
        val first = player(1, force = 97)
        val second = player(2, force = 98)
        val other = player(3, force = 71).copy(teamId = 2)
        repository.saveTeams(listOf(cruzeiro))
        repository.savePlayers(listOf(first, second, other))

        repository.saveEditedTeam(cruzeiro)
        assertEquals(99, repository.getTeam(cruzeiro.id)?.rating)
        assertEquals(first.copy(force = 99, potential = 99), repository.getPlayer(first.id))
        assertEquals(second.copy(force = 99, potential = 99), repository.getPlayer(second.id))
        assertEquals(other, repository.getPlayer(other.id))
    }

    @Test
    fun editorQueryFiltersBeforeLimitingAndKeepsTopPlayers() = runBlocking {
        val players = listOf(player(1, 98), player(2, 82), player(3, 86).copy(position = "GOL"),
            player(4, 99).copy(teamId = 2))
        repository.savePlayers(players)
        assertEquals(listOf(players.first()), repository.getEditorPlayersFlow(1, "ata", 1).first())
        assertEquals(4, repository.countPlayersFlow().first())
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun retroRosterReadsTheSelectedSlotAndLeavesAnEmptySlotEmpty() = runBlocking {
        val application = ApplicationProvider.getApplicationContext<Application>()
        val saves = GameSaveRepository(application, SlotDatabaseFactory(application))
        Dispatchers.setMain(Dispatchers.Unconfined)
        val viewModel = PlayerViewModel(application, saves, DefaultDispatcherProvider())
        try {
            val otherSlot = saves.getRepositoryForSlot("retro-test-other")
            val activeSlot = saves.getRepositoryForSlot("retro-test-active")
            val outsider = player(3, 98).copy(teamId = 2)
            val selected = player(2, 99)
            otherSlot.savePlayers(listOf(player(1, 97)))
            activeSlot.savePlayers(listOf(selected, outsider))

            viewModel.onTeamSelected(1)
            viewModel.setSlotId("retro-test-active")
            val club = withTimeout(5_000) {
                viewModel.uiState.first { it is PlayerListUiState.Success } as PlayerListUiState.Success
            }
            assertEquals(listOf(selected), club.filteredPlayers)

            viewModel.onTeamSelected(null)
            val all = withTimeout(5_000) {
                viewModel.uiState.first {
                    it is PlayerListUiState.Success && it.filteredPlayers.size == 2
                } as PlayerListUiState.Success
            }
            assertEquals(listOf(selected, outsider), all.filteredPlayers)

            viewModel.setSlotId("retro-test-empty")
            withTimeout(5_000) {
                viewModel.uiState.first { it is PlayerListUiState.Success && it.filteredPlayers.isEmpty() }
            }
            assertFalse(saves.getRepositoryForSlot("retro-test-empty").hasPlayers())
            assertEquals(listOf(player(1, 97)), otherSlot.getAllPlayers())
        } finally {
            viewModel.viewModelScope.cancel()
            saves.closeAllDatabases()
            Dispatchers.resetMain()
        }
    }

    @Test
    fun weeklyUpdatePreservesLoanAndFreeAgentRulesAndOtherPlayerData() = runBlocking {
        val expiring = player(1, 88).copy(contractDurationWeeks = 1, originalTeamId = 5, isStarter = true)
        val loan = expiring.copy(id = 2, isOnLoan = true, loanWeeksRemaining = 3)
        val active = expiring.copy(id = 3, contractDurationWeeks = 2)
        val expired = expiring.copy(id = 4, contractDurationWeeks = 0)
        repository.savePlayers(listOf(expiring, loan, active, expired))

        ProcessTransfersUseCase(repository).processWeeklyContractsAndLoans()

        assertEquals(expiring.copy(teamId = 0, originalTeamId = 0, contractDurationWeeks = 0, isStarter = false, salary = 0), repository.getPlayer(1))
        assertEquals(loan.copy(contractDurationWeeks = 0, isStarter = false, salary = 0), repository.getPlayer(2))
        assertEquals(active.copy(contractDurationWeeks = 1), repository.getPlayer(3))
        assertEquals(expired, repository.getPlayer(4))
    }

    private fun player(id: Long, force: Int) =
        Player(id = id, teamId = 1, name = "Atleta $id", age = 23, position = "ATA", force = force)
}
