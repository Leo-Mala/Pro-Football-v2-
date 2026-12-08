package com.example.ui.viewmodel

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.AppDatabase
import com.example.data.GameRepository
import com.example.data.Player
import com.example.data.Team
import com.example.usecase.ProcessTransfersUseCase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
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
