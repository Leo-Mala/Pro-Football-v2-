package com.example.usecase

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.AppDatabase
import com.example.data.Fixture
import com.example.data.GameRepository
import com.example.data.GameSave
import com.example.data.Player
import com.example.data.PlayerLoan
import com.example.data.Team
import com.example.data.TransferInstallment
import kotlinx.coroutines.flow.first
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
    fun advanceBlocksUnplayedUserFixturesAndDoesNotRepeatAfterReturning() = runBlocking {
        val save = GameSave(playerTeamId = 1, currentSeason = 2029, bankBalance = 1_000_000)
        val teams = (1L..4L).map { Team(id = it, name = "Clube $it", city = "Cidade", state = "MG", division = 1) }
        repository.saveTeams(teams)
        repository.saveGameSave(save)
        val away = Fixture(id = 1, season = 2029, week = 1, homeTeamId = 2, awayTeamId = 1,
            competitionType = "SERIE_A", isPlayed = true, homeScore = 0, awayScore = 2)
        val home = Fixture(id = 2, season = 2029, week = 1, homeTeamId = 1, awayTeamId = 3,
            competitionType = "CONTINENTAL_T1")
        val cpu = Fixture(id = 3, season = 2029, week = 1, homeTeamId = 3, awayTeamId = 4,
            competitionType = "SERIE_A")
        val future = home.copy(id = 4, season = 2030)
        repository.saveFixtures(listOf(away, home, cpu, future))

        val closeWeek = CloseWeekUseCase(repository)
        assertFalse(future.isPlayableIn(save))
        assertTrue(home.isPlayableIn(save))
        assertEquals(home, repository.getNextFixtureFlow(2029, 1, 1).first())
        assertFalse(closeWeek.advance(save))
        assertEquals(save, repository.getGameSave())
        assertFalse(repository.getFixturesForWeek(2029, 1).first { it.id == cpu.id }.isPlayed)
        assertTrue(repository.getAllTransactions().isEmpty())

        repository.updateFixture(home.copy(isPlayed = true, homeScore = 2, awayScore = 0))
        assertTrue(closeWeek.advance(save))
        val weekTwo = requireNotNull(repository.getGameSave())
        assertEquals(2, weekTwo.currentWeek)
        assertTrue(repository.getFixturesForWeek(2029, 1).all { it.isPlayed })
        assertEquals(future, repository.getFixturesForWeek(2030, 1).single())
        assertEquals(null, repository.getNextFixtureFlow(2029, 2, 1).first())
        val ledger = repository.getAllTransactions()
        assertFalse(closeWeek.advance(save))
        assertEquals(weekTwo, repository.getGameSave())
        assertEquals(ledger, repository.getAllTransactions())
    }

    @Test
    fun closing2029SchedulesThe2030WorldCup() = runBlocking {
        val save = GameSave(playerTeamId = 1, currentSeason = 2029, currentWeek = 40)
        repository.saveTeams(listOf(
            Team(id = 1, name = "Clube A", city = "A", state = "MG", division = 1),
            Team(id = 2, name = "Clube B", city = "B", state = "MG", division = 1)
        ))
        repository.saveGameSave(save)

        assertTrue(CloseWeekUseCase(repository).advance(save))

        val nextSeason = requireNotNull(repository.getGameSave())
        assertEquals(2030, nextSeason.currentSeason)
        assertEquals(1, nextSeason.currentWeek)
        val fixtures = repository.getFixturesForSeason(2030)
        val worldCup = fixtures.filter { it.competitionType.startsWith("WORLD_CUP_GP_") }
        assertEquals(48, worldCup.size)
        assertEquals(setOf(34, 35, 36), worldCup.map { it.week }.toSet())
        assertTrue(fixtures.any { it.competitionType == "SERIE_A" })
        assertFalse(CloseWeekUseCase(repository).advance(save))
        assertEquals(fixtures, repository.getFixturesForSeason(2030))
    }

    @Test
    fun staffAndAcademyPostEachExpenseAndCannotChargeTwiceForTheSameStaff() = runBlocking {
        val save = GameSave(playerTeamId = 1, bankBalance = 2_000_000)
        repository.saveGameSave(save)
        val finances = FinanceUseCase(repository)

        assertTrue(finances.hireStaff(save, "COACH", 20_000) is FinanceUseCase.FinanceResult.Success)
        assertTrue(finances.hireStaff(save, "COACH", 20_000) is FinanceUseCase.FinanceResult.Error)
        assertTrue(finances.upgradeAcademy(save) is FinanceUseCase.FinanceResult.Success)
        val updated = requireNotNull(repository.getGameSave())
        val ledger = repository.getAllTransactions()
        assertEquals(2, updated.academyLevel)
        assertTrue(updated.hasHiredCoach)
        assertEquals(setOf("CONTRATACAO_STAFF", "MELHORIA_BASE"), ledger.map { it.type }.toSet())
        assertEquals(1_020_000L, ledger.sumOf { it.amount })
        assertEquals(save.bankBalance - ledger.sumOf { it.amount }, updated.bankBalance)
    }

    @Test
    fun promotesLegacyProspectOnceAndKeepsTheOtherProspects() = runBlocking {
        val save = GameSave(playerTeamId = 1, bankBalance = 300_000,
            academyProspects = "Bruno;16;ATA;41;73|Maria;15;GOL;46;81")
        repository.saveGameSave(save)
        val academy = YouthAcademyUseCase()
        assertEquals(2, academy.parseProspects(academy.generateInitialProspects("Brasil")).size)
        val prospects = academy.parseProspects(save.academyProspects)
        val sqlite = database.openHelper.writableDatabase
        sqlite.execSQL("""
            CREATE TRIGGER reject_promotion BEFORE INSERT ON transaction_history
            BEGIN SELECT RAISE(ABORT, 'falha simulada'); END
        """.trimIndent())

        assertTrue(runCatching { academy.updateProspect(repository, save, prospects[0], promote = true) }.isFailure)
        assertEquals(save, repository.getGameSave())
        assertTrue(repository.getAllPlayers().isEmpty())
        sqlite.execSQL("DROP TRIGGER reject_promotion")
        academy.updateProspect(repository, save, prospects[0], promote = true)
        academy.updateProspect(repository, save, prospects[0], promote = true)

        assertEquals("Bruno", repository.getPlayersByTeam(1).single().name)
        val updated = requireNotNull(repository.getGameSave())
        assertEquals(250_000L, updated.bankBalance)
        assertEquals(listOf(prospects[1]), academy.parseProspects(updated.academyProspects))
        assertEquals(50_000L, repository.getAllTransactions().single().amount)
        academy.updateProspect(repository, updated, prospects[1], promote = false)
        assertTrue(academy.parseProspects(repository.getGameSave()!!.academyProspects).isEmpty())
        assertEquals(1, repository.getAllTransactions().size)
    }

    @Test
    fun revealingProspectHonorsTheQuotedCostAndLeavesTheExistingAcademyIntact() = runBlocking {
        val save = GameSave(playerTeamId = 1, bankBalance = 250_000, academyProspects = "Bruno;16;ATA;41;73")
        repository.saveGameSave(save)
        repository.saveTeams(listOf(Team(id = 1, name = "Clube", city = "A", state = "MG", division = 1)))
        val academy = YouthAcademyUseCase()

        academy.revealProspect(repository, save)
        academy.revealProspect(repository, save)

        assertEquals(save.copy(bankBalance = 0), repository.getGameSave())
        assertEquals(1, repository.getPlayerCountByTeam(1))
        assertEquals(250_000L, repository.getAllTransactions().single().amount)
    }

    @Test
    fun missingLoanPlayerClosesRecordWithoutChargingTheBorrower() = runBlocking {
        val save = GameSave(playerTeamId = 1, bankBalance = 1_000_000, coachReputation = 0,
            socioTorcedoresCount = 0, academyWeeklyInvestment = 0)
        val loan = PlayerLoan(id = 1, playerId = 99, borrowerTeamId = 1, ownerTeamId = 2,
            startSeason = save.currentSeason, startWeek = save.currentWeek,
            durationWeeks = 4, remainingWeeks = 3, weeklyFee = 500_000, status = "ACTIVE")
        repository.saveGameSave(save)
        repository.saveLoan(loan)

        assertTrue(CloseWeekUseCase(repository).advance(save))

        // Patrocínio de 300 mil, folha mínima de 30 mil e manutenção de 20 mil.
        assertEquals(1_250_000L, repository.getGameSave()?.bankBalance)
        assertEquals(listOf(loan.copy(remainingWeeks = 0, status = "COMPLETED")), repository.getAllLoans())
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
