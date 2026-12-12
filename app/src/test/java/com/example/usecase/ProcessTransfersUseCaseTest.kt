package com.example.usecase

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.data.AppDatabase
import com.example.data.GameRepository
import com.example.data.GameSave
import com.example.data.Player
import com.example.data.Team
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(manifest = Config.NONE)
class ProcessTransfersUseCaseTest {

    private lateinit var db: AppDatabase
    private lateinit var repository: GameRepository
    private lateinit var useCase: ProcessTransfersUseCase

    @Before
    fun setup() {
        db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            AppDatabase::class.java
        ).allowMainThreadQueries().build()

        repository = GameRepository(db)
        useCase = ProcessTransfersUseCase(repository)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun concurrentInstallmentPurchasesShareTheLastRosterSpot() = runTest {
        val save = GameSave(playerTeamId = 1, bankBalance = 10_000_000L)
        val player = Player(id = 101, teamId = 2, name = "Alvo", age = 24, position = "ATA", force = 70)
        repository.saveGameSave(save)
        repository.savePlayers((1L..34L).map { player.copy(id = it, teamId = 1) })
        val candidates = listOf(player, player.copy(id = 102))
        repository.savePlayers(candidates)

        val results = candidates.map { candidate ->
            async { useCase.buyPlayerAdvanced(save, candidate, offerPrice = 300_000, installments = 3) }
        }.map { it.await() }

        assertEquals(1, results.count { it is ProcessTransfersUseCase.TransferResult.Success })
        assertEquals(1, results.count { it is ProcessTransfersUseCase.TransferResult.Error })
        assertEquals(35, repository.getPlayerCountByTeam(1))
        assertEquals(1, repository.getAllInstallments().size)
        assertEquals(9_900_000L, repository.getGameSave()?.bankBalance)
    }

    @Test
    fun cashPurchaseAndLoanCannotBothTakeTheLastRosterSpot() = runTest {
        val save = GameSave(playerTeamId = 1, bankBalance = 10_000_000L)
        val candidate = Player(id = 101, teamId = 2, name = "Alvo", age = 24, position = "ATA",
            force = 70, contractDurationWeeks = 52)
        repository.saveGameSave(save)
        repository.saveTeams(listOf(Team(id = 2, name = "Origem", city = "A", state = "MG", division = 1)))
        repository.savePlayers((1L..34L).map { candidate.copy(id = it, teamId = 1) })
        val loanCandidate = candidate.copy(id = 102)
        repository.savePlayers(listOf(candidate, loanCandidate))

        val cash = async { useCase.buyPlayer(save, candidate, 300_000) }
        val loan = async { useCase.loanPlayer(save, loanCandidate) }
        val results = listOf(cash.await(), loan.await())

        assertEquals(1, results.count { it is ProcessTransfersUseCase.TransferResult.Success })
        assertEquals(1, results.count { it is ProcessTransfersUseCase.TransferResult.Error })
        assertEquals(35, repository.getPlayerCountByTeam(1))
        assertTrue(repository.getAllInstallments().isEmpty())
        val cashSucceeded = cash.await() is ProcessTransfersUseCase.TransferResult.Success
        assertEquals(if (cashSucceeded) 9_700_000L else 10_000_000L, repository.getGameSave()?.bankBalance)
        assertEquals(if (cashSucceeded) 1 else 0, repository.getAllTransactions().size)
        assertEquals(if (cashSucceeded) 0 else 1, repository.getAllLoans().size)
    }

    @Test
    fun saleWithOnePaymentCreditsFirstWeekWithoutCreatingInstallments() = runTest {
        val save = GameSave(playerTeamId = 1, bankBalance = 1_000_000L)
        val player = Player(id = 10, teamId = 1, name = "Atleta", age = 24, position = "ATA", force = 70)
        repository.saveGameSave(save)
        repository.saveTeams(listOf(Team(id = 2, name = "Destino", city = "Recife", state = "PE", division = 1)))
        repository.savePlayers(listOf(player))

        val result = useCase.executeInstallmentSale(save, 2, player, 300_000, installments = 1)

        assertTrue(result is ProcessTransfersUseCase.TransferResult.Success)
        assertEquals(1_300_000L, repository.getGameSave()?.bankBalance)
        assertEquals(2L, repository.getPlayer(10)?.teamId)
        assertEquals(300_000L, repository.getAllTransactions().single().amount)
        assertTrue(repository.getAllInstallments().isEmpty())
    }

    @Test
    fun buyPlayer_succeeds_when_balance_is_sufficient() = runTest {
        val save = GameSave(id = 1, playerTeamId = 1L, bankBalance = 10_000_000L)
        repository.saveGameSave(save)

        val player = Player(
            id = 10L,
            teamId = 2L,
            name = "Craque",
            age = 25,
            position = "ATA",
            force = 80,
            market_value = 3_000_000L
        )
        repository.savePlayers(listOf(player))

        val result = useCase.buyPlayer(save, player, offerPrice = 3_000_000L)

        assertTrue(result is ProcessTransfersUseCase.TransferResult.Success)
        val success = result as ProcessTransfersUseCase.TransferResult.Success
        assertEquals(7_000_000L, success.updatedSave.bankBalance)
        assertEquals(1L, success.updatedPlayer.teamId)
    }

    @Test
    fun buyPlayer_fails_when_balance_is_insufficient() = runTest {
        val save = GameSave(id = 1, playerTeamId = 1L, bankBalance = 1_000_000L)
        repository.saveGameSave(save)

        val player = Player(
            id = 10L,
            teamId = 2L,
            name = "Craque Extraordinario",
            age = 26,
            position = "ATA",
            force = 88,
            market_value = 15_000_000L
        )
        repository.savePlayers(listOf(player))

        val result = useCase.buyPlayer(save, player, offerPrice = 15_000_000L)

        assertTrue(result is ProcessTransfersUseCase.TransferResult.Error)
        val error = result as ProcessTransfersUseCase.TransferResult.Error
        assertTrue(error.reason.contains("insuficiente"))
    }

    @Test
    fun sellPlayer_succeeds_when_buyer_exists() = runTest {
        val save = GameSave(id = 1, playerTeamId = 1L, bankBalance = 5_000_000L)
        repository.saveGameSave(save)

        val team1 = Team(id = 1L, name = "Time A", city = "Sp", state = "SP", division = 1)
        val team2 = Team(id = 2L, name = "Time B", city = "Rj", state = "RJ", division = 1)
        repository.saveTeams(listOf(team1, team2))

        val roster1 = (1..18).map { id ->
            Player(id = id.toLong(), teamId = 1L, name = "Jogador $id", age = 22, position = "MEI", force = 60)
        }
        repository.savePlayers(roster1)

        val playerToSell = roster1[0]
        val result = useCase.sellPlayer(save, playerToSell, offerPrice = 2_000_000L)

        assertTrue(result is ProcessTransfersUseCase.TransferResult.Success)
        val success = result as ProcessTransfersUseCase.TransferResult.Success
        assertEquals(7_000_000L, success.updatedSave.bankBalance)
    }
}
