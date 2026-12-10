package com.example

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.data.*
import com.example.data.repository.GameSaveRepository
import com.example.ui.viewmodel.LegacyBackupConverter
import com.example.ui.viewmodel.SaveCheckpointStore
import com.example.ui.viewmodel.SaveManagerViewModel
import com.example.util.DefaultDispatcherProvider
import com.example.usecase.FinanceUseCase
import com.example.usecase.GenerateCalendarUseCase
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.runBlocking
import com.google.gson.Gson
import com.example.ui.viewmodel.SaveManagerViewModel.SaveBackupData
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(manifest = Config.NONE)
class BackupRestoreRoundTripTest {

    private lateinit var dbSource: AppDatabase
    private lateinit var repositorySource: GameRepository

    private lateinit var dbRestored: AppDatabase
    private lateinit var repositoryRestored: GameRepository

    @Before
    fun setup() {
        dbSource = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            AppDatabase::class.java
        ).allowMainThreadQueries().build()

        dbRestored = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            AppDatabase::class.java
        ).allowMainThreadQueries().build()

        repositorySource = GameRepository(dbSource)
        repositoryRestored = GameRepository(dbRestored)
    }

    @After
    fun tearDown() {
        dbSource.close()
        dbRestored.close()
    }

    @Test
    fun restoredSmallStadiumCanProcessItsFirstHomeWeek() = runBlocking {
        val saveRepository = mockk<GameSaveRepository>()
        every { saveRepository.getRepositoryForSlot("2") } returns repositoryRestored
        val preferences = mockk<GamePreferencesRepository>()
        coEvery { preferences.loadSaveSlots() } returns emptyList()
        coEvery { preferences.updateSlotMetadata(any(), any(), any(), any(), any(), any()) } returns Unit
        val viewModel = SaveManagerViewModel(
            ApplicationProvider.getApplicationContext(), saveRepository, preferences, DefaultDispatcherProvider()
        )
        val original = checkNotNull(javaClass.getResourceAsStream("/backups/8e71708.json"))
            .bufferedReader().use { it.readText() }
        val converted = LegacyBackupConverter.convert(original, 1234).apply {
            getAsJsonObject("save").addProperty("stadiumCapacity", 999)
        }
        assertTrue(viewModel.restoreBackupInEmptySlot("2", converted.toString()).getOrThrow())
        val save = requireNotNull(repositoryRestored.getGameSave())
        assertEquals(999, save.stadiumCapacity)
        FinanceUseCase(repositoryRestored).processWeeklyFinances(save, isHomeMatch = true)

        val revenue = repositoryRestored.getAllTransactions().single { it.type == "RECEITA_SEMANAL" }
        assertEquals(135_000L + 750_000L + 999L * 25L, revenue.amount)
    }

    @Test
    fun recoveryRejectsInvalidStadiumAndFinancialRecordsBeforeOpeningTheSlot() = runBlocking {
        val saveRepository = mockk<GameSaveRepository>()
        val preferences = mockk<GamePreferencesRepository>()
        coEvery { preferences.loadSaveSlots() } returns emptyList()
        val viewModel = SaveManagerViewModel(
            ApplicationProvider.getApplicationContext(), saveRepository, preferences, DefaultDispatcherProvider()
        )
        val original = checkNotNull(javaClass.getResourceAsStream("/backups/8e71708.json"))
            .bufferedReader().use { it.readText() }
        val converted = LegacyBackupConverter.convert(original, 1234)
        val invalidBackups = listOf(
            converted.deepCopy().apply { getAsJsonObject("save").addProperty("stadiumCapacity", -1) },
            converted.deepCopy().apply { getAsJsonObject("save").addProperty("ticketPrice", -1.0) },
            converted.deepCopy().apply { getAsJsonObject("save").addProperty("ticketPrice", Double.MAX_VALUE) },
            converted.deepCopy().apply { getAsJsonArray("installments")[0].asJsonObject.addProperty("installmentAmount", -30) },
            converted.deepCopy().apply { getAsJsonArray("installments")[0].asJsonObject.addProperty("remainingInstallments", 0) },
            converted.deepCopy().apply { getAsJsonArray("loans")[0].asJsonObject.addProperty("status", "INVALID") },
            converted.deepCopy().apply { getAsJsonArray("loans")[0].asJsonObject.addProperty("remainingWeeks", 5) }
        )
        for (backup in invalidBackups) {
            assertTrue(viewModel.restoreBackupInEmptySlot("2", backup.toString()).isFailure)
        }
        verify(exactly = 0) { saveRepository.getRepositoryForSlot(any()) }
    }

    @Test
    fun checkpointAndRecoverySupportTheFullPlayerCatalog() = runBlocking {
        val application = ApplicationProvider.getApplicationContext<android.app.Application>()
        val saveRepository = mockk<GameSaveRepository>()
        every { saveRepository.getRepositoryForSlot("5") } returns repositoryRestored
        val preferences = mockk<GamePreferencesRepository>()
        coEvery { preferences.loadSaveSlots() } returns emptyList()
        coEvery { preferences.updateSlotMetadata(any(), any(), any(), any(), any(), any()) } returns Unit
        val viewModel = SaveManagerViewModel(application, saveRepository, preferences, DefaultDispatcherProvider())
        val teams = GlobalFootballSystem.keys.flatMap { country ->
            DefaultData.getTeamsForCountry(country).map { template ->
                val id = GlobalFootballSystem.getGlobalId(country, template.name)
                checkNotNull(GlobalFootballSystem.getTeamByGlobalId(id))
            }
        }
        val userTeam = teams.first { it.name == "Cruzeiro" && it.country == "Brasil" }
        val save = GameSave(coachName = "Treinadora", playerTeamId = userTeam.id, bankBalance = 987_654)
        val fixtures = GenerateCalendarUseCase(repositorySource)
            .generateSeasonFixtures(save.currentSeason, teams, userTeam.id, userTeam.country)
        val persistedTeams = teams.map { it.id }.toSet()
        assertEquals(48, fixtures.count { it.competitionType.startsWith("WORLD_CUP_GP_") })
        assertTrue(fixtures.any { it.homeTeamId !in persistedTeams || it.awayTeamId !in persistedTeams })
        repositorySource.withTransaction {
            repositorySource.saveGameSave(save)
            repositorySource.saveTeams(teams)
            for (team in teams) {
                repositorySource.savePlayers(
                    DefaultData.generateRosterForTeam(team.id, team.rating, team.name, team.country)
                )
            }
            repositorySource.saveFixtures(fixtures)
        }
        val player = repositorySource.getPlayersByTeam(userTeam.id).first()
        val sourceFixtures = repositorySource.getAllFixtures().sortedBy { it.id }

        val folder = java.nio.file.Files.createTempDirectory("full-catalog-checkpoint").toFile()
        try {
            val store = SaveCheckpointStore(folder)
            assertNotNull(store.capture("4", repositorySource))
            assertTrue(folder.resolve("slot-4.json").length() > 32_000_000)
            assertTrue(viewModel.restoreBackupInEmptySlot("5") { store.open("4") }.getOrThrow())
            assertEquals(save, repositoryRestored.getGameSave())
            assertEquals(teams.sortedBy { it.id }, repositoryRestored.getAllTeams().sortedBy { it.id })
            assertEquals(player, repositoryRestored.getPlayer(player.id))
            assertEquals(sourceFixtures, repositoryRestored.getAllFixtures().sortedBy { it.id })
            assertEquals(76_320, repositoryRestored.getAllPlayers().size)
            assertEquals(save, repositorySource.getGameSave())
        } finally {
            folder.deleteRecursively()
        }
    }

    @Test
    fun historicalConversionCanBeImportedWithRollbackAndSlotIsolation() = runBlocking {
        val saveRepository = mockk<GameSaveRepository>()
        every { saveRepository.getRepositoryForSlot("2") } returns repositoryRestored
        val preferences = mockk<GamePreferencesRepository>()
        coEvery { preferences.loadSaveSlots() } returns emptyList()
        coEvery { preferences.updateSlotMetadata(any(), any(), any(), any(), any(), any()) } returns Unit
        val viewModel = SaveManagerViewModel(
            ApplicationProvider.getApplicationContext(), saveRepository, preferences, DefaultDispatcherProvider()
        )
        val original = checkNotNull(javaClass.getResourceAsStream("/backups/8e71708.json"))
            .bufferedReader(Charsets.UTF_8).use { it.readText() }
        val existingSave = GameSave(coachName = "Carreira no destino")
        val otherSlotSave = GameSave(coachName = "Outra carreira")
        repositoryRestored.saveGameSave(existingSave)
        repositorySource.saveGameSave(otherSlotSave)

        assertTrue(viewModel.restoreBackupInEmptySlot("2", original).isFailure)
        verify(exactly = 0) { saveRepository.getRepositoryForSlot(any()) }

        val convertedBackup = LegacyBackupConverter.convert(original, 1234)
        val converted = convertedBackup.toString()
        val corrupt = convertedBackup.deepCopy().apply {
            getAsJsonArray("loans")[0].asJsonObject.remove("status")
        }
        assertTrue(viewModel.restoreBackupInEmptySlot("2", corrupt.toString()).isFailure)
        assertEquals(existingSave, repositoryRestored.getGameSave())
        assertEquals(otherSlotSave, repositorySource.getGameSave())
        verify(exactly = 0) { saveRepository.getRepositoryForSlot(any()) }

        assertTrue(viewModel.restoreBackupInEmptySlot("2", converted).isFailure)
        assertEquals(existingSave, repositoryRestored.getGameSave())

        // Exercita rollback após uma tentativa em destino vazio, com banco temporário.
        repositoryRestored.deleteSave()
        val database = dbRestored.openHelper.writableDatabase
        database.execSQL(
            "CREATE TRIGGER reject_loan BEFORE INSERT ON player_loans " +
                "BEGIN SELECT RAISE(ABORT, 'falha simulada'); END"
        )
        assertTrue(viewModel.restoreBackupInEmptySlot("2", converted).isFailure)
        assertNull(repositoryRestored.getGameSave())
        assertFalse(repositoryRestored.containsCareerData())
        assertTrue(repositoryRestored.getAllTeams().isEmpty())
        assertTrue(repositoryRestored.getAllInstallments().isEmpty())
        assertEquals(otherSlotSave, repositorySource.getGameSave())

        database.execSQL("DROP TRIGGER reject_loan")
        assertEquals(true, viewModel.restoreBackupInEmptySlot("2", converted).getOrThrow())
        assertEquals(9007199254740993L, repositoryRestored.getGameSave()!!.bankBalance)
        assertEquals(7L, repositoryRestored.getAllInstallments().single().id)
        assertEquals(8L, repositoryRestored.getAllLoans().single().id)
        assertEquals(otherSlotSave, repositorySource.getGameSave())
        verify(exactly = 3) { saveRepository.getRepositoryForSlot("2") }
        verify(exactly = 0) { saveRepository.getRepositoryForSlot("1") }
    }

    @Test
    fun recoveryUsesOnlyEmptySlotsAndPreservesLocalCheckpoint() = runBlocking {
        val application = ApplicationProvider.getApplicationContext<android.app.Application>()
        val empty = Room.inMemoryDatabaseBuilder(application, AppDatabase::class.java).build()
        try {
            val saveRepository = mockk<GameSaveRepository>()
            val emptyRepository = GameRepository(empty)
            every { saveRepository.getRepositoryForSlot("1") } returns repositorySource
            every { saveRepository.getRepositoryForSlot("2") } returns repositoryRestored
            every { saveRepository.getRepositoryForSlot("3") } returns emptyRepository
            val preferences = mockk<GamePreferencesRepository>()
            coEvery { preferences.loadSaveSlots() } returns emptyList()
            coEvery { preferences.updateSlotMetadata(any(), any(), any(), any(), any(), any()) } returns Unit
            val viewModel = SaveManagerViewModel(application, saveRepository, preferences, DefaultDispatcherProvider())
            val original = checkNotNull(javaClass.getResourceAsStream("/backups/8e71708.json"))
                .bufferedReader(Charsets.UTF_8).use { it.readText() }
            val converted = LegacyBackupConverter.convert(original, 1234).toString()

            assertEquals(true, viewModel.restoreBackupInEmptySlot("2", converted).getOrThrow())
            val store = SaveCheckpointStore.forApplication(application)
            assertNotNull(store.capture("2", repositoryRestored))
            val localOriginal = store.open("2").bufferedReader().use { it.readText() }
            assertTrue("2" in viewModel.listLocalCheckpointSlots())

            val marker = TransactionRecord(
                id = 99, week = 1, season = 2026, type = "RECEITA", description = "Dado preexistente",
                amount = 120, isIncome = true, timestamp = 123
            )
            repositorySource.saveTransaction(marker)
            assertNull(repositorySource.getGameSave())
            assertTrue(viewModel.restoreLocalCheckpoint("2", "1").isFailure)
            assertEquals(listOf(marker), repositorySource.getAllTransactions())
            assertNull(repositorySource.getGameSave())

            val emptyDb = empty.openHelper.writableDatabase
            emptyDb.execSQL(
                "CREATE TRIGGER reject_loan BEFORE INSERT ON player_loans " +
                    "BEGIN SELECT RAISE(ABORT, 'falha simulada'); END"
            )
            assertTrue(viewModel.restoreLocalCheckpoint("2", "3").isFailure)
            assertFalse(emptyRepository.containsCareerData())
            emptyDb.execSQL("DROP TRIGGER reject_loan")

            assertEquals(true, viewModel.restoreLocalCheckpoint("2", "3").getOrThrow())
            assertEquals(repositoryRestored.getGameSave(), emptyRepository.getGameSave())
            assertEquals(repositoryRestored.getAllPlayers(), emptyRepository.getAllPlayers())
            assertEquals(repositoryRestored.getAllLoans(), emptyRepository.getAllLoans())
            assertTrue(viewModel.restoreBackupInEmptySlot("3", converted).isFailure)
            assertEquals(localOriginal, store.open("2").bufferedReader().use { it.readText() })
            coVerify(exactly = 0) { preferences.updateSlotMetadata("1", any(), any(), any(), any(), any()) }
            coVerify(exactly = 1) { preferences.updateSlotMetadata("3", any(), any(), any(), any(), any()) }
        } finally {
            empty.close()
        }
    }

    @Test
    fun executeBackupRestoreRoundTripVerification() = runBlocking {
        // 1. Criar e popular uma carreira completa com todas as entidades
        val save = GameSave(
            id = 1,
            coachName = "Técnico Backup Teste",
            coachReputation = 85,
            currentWeek = 15,
            currentSeason = 2027,
            playerTeamId = 100L,
            bankBalance = 15000000L
        )
        repositorySource.saveGameSave(save)

        val team1 = Team(id = 100L, name = "Time Principal", city = "BH", state = "MG", division = 1, country = "Brasil", rating = 88)
        val team2 = Team(id = 101L, name = "Time Rival", city = "SP", state = "SP", division = 1, country = "Brasil", rating = 82)
        repositorySource.saveTeams(listOf(team1, team2))

        val p1 = Player(id = 1001L, teamId = 100L, name = "Craque 1", age = 24, position = "ATA", force = 90)
        val p2 = Player(id = 1002L, teamId = 101L, name = "Craque 2", age = 28, position = "MEI", force = 84)
        repositorySource.savePlayers(listOf(p1, p2))

        val f1 = Fixture(id = 501L, season = 2027, week = 1, homeTeamId = 100L, awayTeamId = 101L, competitionType = "SERIE_A", isPlayed = true, homeScore = 3, awayScore = 1)
        val previousSeasonFixture = f1.copy(id = 502L, season = 2026, homeScore = 1, awayScore = 2)
        repositorySource.saveFixtures(listOf(f1, previousSeasonFixture))

        val t1 = TransactionRecord(id = 1, week = 1, season = 2027, type = "PRIZE", description = "Prêmio de Vitória", amount = 100000, isIncome = true)
        repositorySource.saveTransaction(t1)

        val inst1 = TransferInstallment(id = 1, transferId = 88, playerId = 1001L, buyerTeamId = 100L, sellerTeamId = 101L, totalAmount = 10000000, downPayment = 2000000, installmentAmount = 2000000, totalInstallments = 4, remainingInstallments = 4, nextDueWeek = 16, season = 2027, status = "PENDING")
        repositorySource.saveInstallments(listOf(inst1))

        val loan1 = PlayerLoan(id = 1, playerId = 1002L, ownerTeamId = 101L, borrowerTeamId = 100L, startSeason = 2027, startWeek = 5, durationWeeks = 20, remainingWeeks = 10, weeklyFee = 5000, status = "ACTIVE")
        repositorySource.saveLoans(listOf(loan1))

        val record1 = HistoricalRecord(id = 1, season = 2026, competitionName = "Campeonato Brasileiro", championTeamName = "Time Principal", runnerUpTeamName = "Time Rival", topScorerName = "Artilheiro 1", topScorerGoals = 22, topScorerTeam = "Time Principal")
        repositorySource.saveRecord(record1)

        val legend = ClubLegend(id = 601L, teamId = 100L, playerName = "Lenda", position = "ATA", apps = 120, goals = 65)
        val offer = CoachOffer(id = 602L, teamId = 101L, teamName = "Time Rival", rating = 82, weeklySalary = 50000L, description = "Proposta")
        val order = TransferOrder(id = 603L, type = "COMPRA", playerId = 1002L, buyerTeamId = 100L, sellerTeamId = 101L, playerName = "Craque 2", playerPosition = "MEI", playerForce = 84, offeredPrice = 3000000L, demandLevel = "medium", status = "pending", week = 15, season = 2027)
        val history = HistoricoEvolucao(id = 604L, jogadorId = 1001L, data = "2027-03", atributo = "force", valorAntigo = 89, valorNovo = 90)
        repositorySource.saveLegends(listOf(legend))
        repositorySource.saveOffers(listOf(offer))
        repositorySource.saveOrder(order)
        repositorySource.saveHistoricoEvolucaoList(listOf(history))

        // 2. Leitura do Snapshot Original (Exportação)
        val sourceSave = repositorySource.getGameSave()
        val sourceTeams = repositorySource.getAllTeams()
        val sourcePlayers = repositorySource.getAllPlayers()
        val sourceFixtures = repositorySource.getAllFixtures()
        assertEquals(setOf(501L, 502L), sourceFixtures.map { it.id }.toSet())
        assertEquals(setOf(2026, 2027), sourceFixtures.map { it.season }.toSet())
        val sourceTransactions = repositorySource.getAllTransactions()
        val sourceInstallments = repositorySource.getAllInstallments()
        val sourceLoans = repositorySource.getAllLoans()
        val sourceRecords = repositorySource.getAllHistoricalRecords()

        val sourceLegends = repositorySource.getAllLegends()
        val sourceOffers = repositorySource.getAllOffers()
        val sourceOrders = repositorySource.getOrders()
        val sourceHistory = repositorySource.getAllHistorico()

        assertEquals(listOf(legend), sourceLegends)
        assertEquals(listOf(offer), sourceOffers)
        assertEquals(listOf(order), sourceOrders)
        assertEquals(listOf(history), sourceHistory)

        // 3. Simulação de Restauração em novo banco de dados
        val gson = Gson()
        val json = gson.toJson(SaveBackupData(
            save = sourceSave, teams = sourceTeams, players = sourcePlayers,
            fixtures = sourceFixtures, transactions = sourceTransactions,
            installments = sourceInstallments, loans = sourceLoans, records = sourceRecords,
            legends = sourceLegends, offers = sourceOffers, orders = sourceOrders,
            historicoEvolucao = sourceHistory
        ))
        val decoded = gson.fromJson(json, SaveBackupData::class.java)
        assertEquals(1, decoded.backupVersion)
        assertEquals(SAVE_DATABASE_VERSION, decoded.databaseVersion)
        repositoryRestored.withTransaction {
            repositoryRestored.saveGameSave(requireNotNull(decoded.save))
            repositoryRestored.saveTeams(requireNotNull(decoded.teams))
            repositoryRestored.savePlayers(requireNotNull(decoded.players))
            repositoryRestored.saveFixtures(requireNotNull(decoded.fixtures))
            requireNotNull(decoded.transactions).forEach { repositoryRestored.saveTransaction(it) }
            repositoryRestored.saveInstallments(requireNotNull(decoded.installments))
            repositoryRestored.saveLoans(requireNotNull(decoded.loans))
            requireNotNull(decoded.records).forEach { repositoryRestored.saveRecord(it) }
            repositoryRestored.saveLegends(requireNotNull(decoded.legends))
            repositoryRestored.saveOffers(requireNotNull(decoded.offers))
            requireNotNull(decoded.orders).forEach { repositoryRestored.saveOrder(it) }
            repositoryRestored.saveHistoricoEvolucaoList(requireNotNull(decoded.historicoEvolucao))
        }

        // 4. Verificação de Equivalência Pós-Restauração (100% igual ao estado pré-exportação)
        val restoredSave = repositoryRestored.getGameSave()
        val restoredTeams = repositoryRestored.getAllTeams()
        val restoredPlayers = repositoryRestored.getAllPlayers()
        val restoredFixtures = repositoryRestored.getAllFixtures()
        val restoredTransactions = repositoryRestored.getAllTransactions()
        val restoredInstallments = repositoryRestored.getAllInstallments()
        val restoredLoans = repositoryRestored.getAllLoans()
        val restoredRecords = repositoryRestored.getAllHistoricalRecords()

        assertEquals("GameSave deve ser exatamente igual", sourceSave, restoredSave)
        assertEquals("Teams devem ter o mesmo tamanho", sourceTeams.size, restoredTeams.size)
        assertEquals("Teams devem ser exatamente iguais", sourceTeams, restoredTeams)

        assertEquals("Players devem ter o mesmo tamanho", sourcePlayers.size, restoredPlayers.size)
        assertEquals("Players devem ser exatamente iguais", sourcePlayers, restoredPlayers)

        assertEquals("Fixtures devem ter o mesmo tamanho", sourceFixtures.size, restoredFixtures.size)
        assertEquals("Fixtures devem ser exatamente iguais", sourceFixtures, restoredFixtures)

        assertEquals("Transactions devem ter o mesmo tamanho", sourceTransactions.size, restoredTransactions.size)
        assertEquals("Transactions devem ser exatamente iguais", sourceTransactions, restoredTransactions)

        assertEquals("Installments devem ter o mesmo tamanho", sourceInstallments.size, restoredInstallments.size)
        assertEquals("Installments devem ser exatamente iguais", sourceInstallments, restoredInstallments)

        assertEquals("Loans devem ter o mesmo tamanho", sourceLoans.size, restoredLoans.size)
        assertEquals("Loans devem ser exatamente iguais", sourceLoans, restoredLoans)

        assertEquals("Records devem ter o mesmo tamanho", sourceRecords.size, restoredRecords.size)
        assertEquals("Records devem ser exatamente iguais", sourceRecords, restoredRecords)
        assertEquals(sourceLegends, repositoryRestored.getAllLegends())
        assertEquals(sourceOffers, repositoryRestored.getAllOffers())
        assertEquals(sourceOrders, repositoryRestored.getOrders())
        assertEquals(sourceHistory, repositoryRestored.getAllHistorico())
    }
}
