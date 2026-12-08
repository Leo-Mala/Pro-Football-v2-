package com.example.usecase

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.AppDatabase
import com.example.data.GameRepository
import com.example.data.GameSave
import com.example.data.Player
import com.example.data.TransferInstallment
import kotlinx.coroutines.runBlocking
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
class CloseWeekUseCaseTest {
    private lateinit var database: AppDatabase
    private lateinit var repository: GameRepository

    @Before
    fun openDatabase() {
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
    fun interruptedCloseRollsBackFinancesAndContractsAndRetryAppliesOnce() = runBlocking {
        val save = GameSave(playerTeamId = 1, bankBalance = 1_000_000)
        val player = Player(
            id = 1, teamId = 1, name = "Atleta", age = 25, position = "ATA", force = 85,
            salary = 40_000, contractDurationWeeks = 8
        )
        val installment = TransferInstallment(
            id = 1, playerId = 1, buyerTeamId = 1, sellerTeamId = 2, totalAmount = 1000,
            downPayment = 500, installmentAmount = 500, totalInstallments = 1,
            remainingInstallments = 1, nextDueWeek = save.currentWeek, season = save.currentSeason
        )
        repository.saveGameSave(save)
        repository.savePlayers(listOf(player))
        repository.saveInstallments(listOf(installment))
        val sqlite = database.openHelper.writableDatabase
        sqlite.execSQL(
            "CREATE TRIGGER reject_advance BEFORE INSERT ON game_save WHEN NEW.currentWeek = 2 " +
                "BEGIN SELECT RAISE(ABORT, 'falha simulada após financeiro'); END"
        )

        val closeWeek = CloseWeekUseCase(repository)
        assertTrue(runCatching { closeWeek.close(save) }.isFailure)
        assertEquals(save, repository.getGameSave())
        assertEquals(player, repository.getPlayer(1))
        assertEquals(listOf(installment), repository.getAllInstallments())
        assertTrue(repository.getAllTransactions().isEmpty())

        sqlite.execSQL("DROP TRIGGER reject_advance")
        assertTrue(closeWeek.close(save))
        assertFalse(closeWeek.close(save))
        val closedSave = requireNotNull(repository.getGameSave())
        assertEquals(2, closedSave.currentWeek)
        assertEquals(7, repository.getPlayer(1)?.contractDurationWeeks)
        assertEquals("COMPLETED", repository.getAllInstallments().single().status)
        val ledger = repository.getAllTransactions()
        assertEquals(setOf("RECEITA_SEMANAL", "DESPESA_SEMANAL"), ledger.map { it.type }.toSet())
        assertEquals(2, ledger.size)
        assertEquals(closedSave.bankBalance - save.bankBalance, ledger.sumOf { if (it.isIncome) it.amount else -it.amount })
    }

    @Test
    fun debtFloorRemainsAndLedgerIncludesTheAdjustment() = runBlocking {
        val save = GameSave(playerTeamId = 1, bankBalance = -999_999_990, academyWeeklyInvestment = 2_000_000)
        repository.saveGameSave(save)
        val result = FinanceUseCase(repository).processWeeklyFinances(save, isHomeMatch = false)
        val ledger = repository.getAllTransactions()
        assertEquals(-1_000_000_000L, result.bankBalance)
        assertTrue(ledger.single { it.type == "AJUSTE_LIMITE_DIVIDA" }.isIncome)
        assertEquals(result.bankBalance - save.bankBalance, ledger.sumOf { if (it.isIncome) it.amount else -it.amount })
    }

    @Test
    fun overflowingRevenueLeavesSaveAndLedgerUntouched() = runBlocking {
        val save = GameSave(
            playerTeamId = 1, sponsorWeekly = Long.MAX_VALUE, sponsorWeeksRemaining = 1,
            socioTorcedoresCount = 100
        )
        repository.saveGameSave(save)
        val result = runCatching { FinanceUseCase(repository).processWeeklyFinances(save, isHomeMatch = false) }
        assertTrue(result.exceptionOrNull() is ArithmeticException)
        assertEquals(save, repository.getGameSave())
        assertTrue(repository.getAllTransactions().isEmpty())
    }
}
