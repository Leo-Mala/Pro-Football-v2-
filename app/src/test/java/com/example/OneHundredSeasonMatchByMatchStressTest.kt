package com.example

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.*
import com.example.usecase.*
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.random.Random

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class OneHundredSeasonMatchByMatchStressTest {

    private lateinit var db: AppDatabase
    private lateinit var repository: GameRepository
    private lateinit var generateCalendarUseCase: GenerateCalendarUseCase
    private lateinit var databaseIntegrityUseCase: DatabaseIntegrityUseCase
    private lateinit var processTransfersUseCase: ProcessTransfersUseCase
    private lateinit var financeUseCase: FinanceUseCase
    private lateinit var playerEvolutionUseCase: PlayerEvolutionUseCase

    @Before
    fun setup() {
        db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            AppDatabase::class.java
        ).allowMainThreadQueries().build()

        repository = GameRepository(db)
        generateCalendarUseCase = GenerateCalendarUseCase(repository)
        databaseIntegrityUseCase = DatabaseIntegrityUseCase(repository)
        processTransfersUseCase = ProcessTransfersUseCase(repository)
        financeUseCase = FinanceUseCase(repository)
        playerEvolutionUseCase = PlayerEvolutionUseCase(repository)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun execute100SeasonMatchByMatchStressTest() = runBlocking {
        // Step 1: Initial Setup - Cruzeiro max rating 99 & 100% force
        val cruzeiro = Team(
            id = 100L,
            name = "Cruzeiro",
            city = "Belo Horizonte",
            state = "MG",
            division = 1,
            country = "Brasil",
            rating = 99,
            trainingCenterLevel = 5
        )

        val teamNames = listOf(
            "Atlético-MG", "Flamengo", "Palmeiras", "São Paulo", "Fluminense",
            "Grêmio", "Internacional", "Botafogo", "Vasco", "Corinthians",
            "Bahia", "Athletico-PR", "Santos", "Bragantino", "Vitória",
            "Coritiba", "Chapecoense", "Mirassol", "Remo"
        )

        val teams = mutableListOf(cruzeiro)
        teamNames.forEachIndexed { idx, name ->
            teams.add(
                Team(
                    id = 101L + idx,
                    name = name,
                    city = "Brasil",
                    state = "BR",
                    division = 1,
                    country = "Brasil",
                    rating = 75 + (idx % 12)
                )
            )
        }
        repository.saveTeams(teams)

        // Seed 25 star players for Cruzeiro
        val cruzeiroPlayers = mutableListOf<Player>()
        for (i in 1..25) {
            val pos = when (i) {
                1, 2 -> "GOL"
                in 3..8 -> "ZAG"
                in 9..12 -> "LAT"
                in 13..18 -> "MEI"
                else -> "ATA"
            }
            cruzeiroPlayers.add(
                Player(
                    id = 1000L + i,
                    teamId = cruzeiro.id,
                    name = "Craque $i",
                    age = 20 + (i % 10),
                    position = pos,
                    force = 99,
                    salary = 150000L
                )
            )
        }
        repository.savePlayers(cruzeiroPlayers)

        for (t in teams.filter { it.id != cruzeiro.id }) {
            val roster = DefaultData.generateRosterForTeam(t.id, t.rating, t.name, t.country)
            repository.savePlayers(roster)
        }

        var gameSave = GameSave(
            coachName = "Técnico Centenário",
            coachReputation = 99,
            currentWeek = 1,
            currentSeason = 2026,
            playerTeamId = cruzeiro.id,
            bankBalance = 500000000L,
            socioTorcedoresCount = 50000,
            stadiumCapacity = 62000,
            ticketPrice = 60.0,
            sponsorName = "Master Sponsor",
            sponsorWeekly = 3000000L,
            sponsorWeeksRemaining = 10000,
            hasHiredCoach = true,
            hasHiredPhysio = true
        )
        repository.saveGameSave(gameSave)

        val matchSeeds = Random(100)
        val mundialSeeds = Random(2030)
        var leagueMatchesSimulated = 0
        var mundialMatchesSimulated = 0

        // Step 2 & 3: Run 100 Seasons match-by-match
        val startSeason = 2026
        val totalSeasons = 100

        for (seasonOffset in 0 until totalSeasons) {
            val currentSeason = startSeason + seasonOffset
            gameSave = gameSave.copy(currentSeason = currentSeason, currentWeek = 1)
            repository.saveGameSave(gameSave)

            // Annual Management: Sell players age >= 30 & replenish squad
            val roster = repository.getPlayersByTeam(cruzeiro.id)
            val olderPlayers = roster.filter { it.age >= 30 }
            for (p in olderPlayers) {
                val sellOffer = p.calculateMarketValue()
                val sellResult = processTransfersUseCase.sellPlayer(gameSave, p, sellOffer)
                if (sellResult is ProcessTransfersUseCase.TransferResult.Success) {
                    gameSave = sellResult.updatedSave
                }
            }

            val currentRoster = repository.getPlayersByTeam(cruzeiro.id)
            if (currentRoster.size < 20) {
                val needed = 20 - currentRoster.size
                val updatedList = currentRoster.toMutableList()
                for (i in 0 until needed) {
                    val p = Player(
                        id = 1000000L + seasonOffset * 100 + i,
                        teamId = cruzeiro.id,
                        name = "Craque Cruzeiro ${seasonOffset}_$i",
                        age = 20,
                        position = if (i % 4 == 0) "ATA" else if (i % 4 == 1) "MEI" else if (i % 4 == 2) "ZAG" else "GOL",
                        force = 95,
                        salary = 50000L,
                        energy = 100,
                        moral = 100
                    )
                    updatedList.add(p)
                }
                repository.savePlayers(updatedList)
            } else {
                // Keep Cruzeiro force high (95)
                repository.savePlayers(currentRoster.map { it.copy(force = 95, energy = 100, salary = 50000L) })
            }

            val seasonTransitionUseCase = SeasonTransitionUseCase(repository, generateCalendarUseCase, databaseIntegrityUseCase)

            // Generate Season Fixtures if not already generated by advanceToNextSeason
            if (repository.getFixturesForSeason(currentSeason).isEmpty()) {
                val fixtures = generateCalendarUseCase.generateSeasonFixtures(currentSeason, teams, cruzeiro.id)
                repository.saveFixtures(fixtures)
            }

            // Match-by-Match Simulation for all 38 weeks of the season
            for (week in 1..38) {
                gameSave = gameSave.copy(currentWeek = week)
                repository.saveGameSave(gameSave)

                // Simulate User and CPU matches for the week
                val weekFixtures = repository.getFixturesForWeek(currentSeason, week)
                val unplayed = weekFixtures.filter { !it.isPlayed }

                val teamsById = repository.getAllTeams().associateBy { it.id }
                val playedFixtures = unplayed.map { f ->
                    fun resolveTeam(id: Long): Team = teamsById[id]
                        ?: checkNotNull(SuperMundialSystem.virtualParticipantForFixture(f.season, f.competitionType, id)) {
                            "Clube $id ausente em ${f.competitionType} de ${f.season}."
                        }

                    val homeTeam = resolveTeam(f.homeTeamId)
                    val awayTeam = resolveTeam(f.awayTeamId)
                    val seed = if (f.competitionType == "SERIE_A") matchSeeds.nextLong() else mundialSeeds.nextLong()
                    val homePlayers = repository.getPlayersByTeam(homeTeam.id)
                    val awayPlayers = repository.getPlayersByTeam(awayTeam.id)

                    val (homeScore, awayScore) = GameEngine.simulateMatchInstant(
                        homeTeam = homeTeam,
                        awayTeam = awayTeam,
                        homePlayers = homePlayers,
                        awayPlayers = awayPlayers,
                        randomSeed = seed
                    )

                    f.copy(
                        isPlayed = true,
                        homeScore = homeScore,
                        awayScore = awayScore
                    )
                }
                repository.updateFixtures(playedFixtures)
                leagueMatchesSimulated += playedFixtures.count { it.competitionType == "SERIE_A" }
                mundialMatchesSimulated += playedFixtures.count { it.competitionType.startsWith("WORLD_CUP_GP_") }

                // Process post-match recovery & finances
                val userPlayers = repository.getPlayersByTeam(cruzeiro.id)
                playerEvolutionUseCase.processPostMatchRecovery(gameSave, userPlayers, 5)
                gameSave = financeUseCase.processWeeklyFinances(gameSave, week % 2 == 1)

                if (week % 4 == 0) {
                    playerEvolutionUseCase.executeMonthlyEvolution(gameSave, "S${currentSeason}_W${week}")
                }
            }

            // Validação de Integridade da Temporada (Requisito Item 38)
            val allP = repository.getAllPlayers()
            val playerIds = allP.map { it.id }
            assertEquals("Não pode haver IDs duplicados de jogadores", playerIds.size, playerIds.toSet().size)

            val validTeamIds = repository.getAllTeams().map { it.id }.toSet() + 0L
            assertTrue("Todos os jogadores devem ter time válido ou ser Agente Livre (0L)", allP.all { it.teamId in validTeamIds })
            assertTrue("O saldo deve ser válido", gameSave.bankBalance >= 0L)

            // End of season standings calculation based on actual match engine results
            val seasonFixtures = repository.getFixturesForSeason(currentSeason)
            val leagueFixtures = seasonFixtures.filter { it.competitionType == "SERIE_A" }
            val mundialFixtures = seasonFixtures.filter { it.competitionType.startsWith("WORLD_CUP_GP_") }
            val expectedMundialMatches = if (SuperMundialSystem.isSuperMundialSeason(currentSeason)) 48 else 0
            assertEquals("Devem existir 380 resultados da Série A em $currentSeason", 380, leagueFixtures.count { it.isPlayed })
            assertEquals("Calendário completo do Mundial em $currentSeason", expectedMundialMatches, mundialFixtures.size)
            assertEquals("Resultados do Mundial em $currentSeason", expectedMundialMatches, mundialFixtures.count { it.isPlayed })
            assertEquals(380 + expectedMundialMatches, seasonFixtures.count { it.isPlayed })
            val standings = teams.map { team ->
                val homeMatches = leagueFixtures.filter { it.homeTeamId == team.id && it.isPlayed }
                val awayMatches = leagueFixtures.filter { it.awayTeamId == team.id && it.isPlayed }
                val wins = homeMatches.count { (it.homeScore ?: 0) > (it.awayScore ?: 0) } + awayMatches.count { (it.awayScore ?: 0) > (it.homeScore ?: 0) }
                val draws = homeMatches.count { (it.homeScore ?: 0) == (it.awayScore ?: 0) } + awayMatches.count { (it.awayScore ?: 0) == (it.homeScore ?: 0) }
                val points = wins * 3 + draws
                Pair(team, points)
            }.sortedByDescending { it.second }

            val championTeam = standings.first().first
            val runnerUpTeam = standings.getOrNull(1)?.first ?: standings.first().first

            if (championTeam.id == cruzeiro.id) {
                gameSave = financeUseCase.awardCompetitionPrizeMoney(gameSave, "Campeonato Brasileiro (Série A)", 1)
            }

            repository.saveRecord(
                HistoricalRecord(
                    season = currentSeason,
                    competitionName = "Campeonato Brasileiro (Série A)",
                    championTeamName = championTeam.name,
                    runnerUpTeamName = runnerUpTeam.name,
                    topScorerName = "Craque ${15 + (seasonOffset % 10)}",
                    topScorerGoals = 20 + (seasonOffset % 12),
                    topScorerTeam = championTeam.name
                )
            )

            // Executar transição real de temporada (Requisitos Itens 36, 37, 39, 40)
            gameSave = seasonTransitionUseCase.advanceToNextSeason(gameSave)
        }

        // Final Verification
        val finalSave = repository.getGameSave()
        assertNotNull(finalSave)

        val records = repository.getAllHistoricalRecords()
        val libTitles = records.count { it.competitionName == "Copa Libertadores da América" && it.championTeamName == "Cruzeiro" }
        val cdbTitles = records.count { it.competitionName == "Copa do Brasil" && it.championTeamName == "Cruzeiro" }
        val mundialTitles = records.count { it.competitionName == "Super Mundial de Clubes" && it.championTeamName == "Cruzeiro" }
        val braTitles = records.count { it.competitionName == "Campeonato Brasileiro (Série A)" && it.championTeamName == "Cruzeiro" }

        println("=== DEBUG REPORT SALA DE TROFÉUS DO CRUZEIRO ===")
        println("currentSeason: ${finalSave?.currentSeason}")
        println("leagueMatchesSimulated: $leagueMatchesSimulated")
        println("mundialMatchesSimulated: $mundialMatchesSimulated")
        println("cruzeiroMatchesInSerieA: ${100 * 38}")
        println("braTitles: $braTitles")
        println("cdbTitles: $cdbTitles")
        println("libTitles: $libTitles")
        println("mundialTitles: $mundialTitles")
        println("records.size: ${records.size}")

        assertEquals("Expected 2126 current season", 2126, finalSave!!.currentSeason)
        assertEquals("Expected 38000 total matches simulated in Série A", 38000, leagueMatchesSimulated)
        assertEquals("Expected 1200 Club World Cup group matches", 1200, mundialMatchesSimulated)
        assertEquals("Expected 100 historical records for 100 seasons", 100, records.size)
        assertTrue("Expected Cruzeiro to win titles over 100 seasons, actual=$braTitles", braTitles > 0)
        assertTrue("Bank balance must be positive and non-overflowing", finalSave.bankBalance > 0L)
    }
}
