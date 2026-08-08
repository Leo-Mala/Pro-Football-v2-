package com.example.usecase

import com.example.data.Fixture
import com.example.data.GameRepository
import com.example.data.GlobalFootballSystem
import com.example.data.Team

/**
 * UseCase responsável por gerar o calendário de jogos, tabelas das divisões e mata-matas.
 */
class GenerateCalendarUseCase(private val repository: GameRepository) {

    /**
     * Gera todas as partidas em turno e returno para uma lista de times de uma divisão.
     */
    fun generateRoundRobinFixtures(
        season: Int,
        teams: List<Team>,
        competitionType: String,
        startWeek: Int = 1
    ): List<Fixture> {
        val fixtures = mutableListOf<Fixture>()
        if (teams.size < 2) return fixtures

        val n = if (teams.size % 2 == 0) teams.size else teams.size + 1
        val teamList = teams.map { it.id }.toMutableList()
        if (teams.size % 2 != 0) {
            teamList.add(-1L) // Bye team placeholder
        }

        val totalRounds = n - 1
        val matchesPerRound = n / 2

        // Turno
        for (round in 0 until totalRounds) {
            val weekNum = startWeek + round
            for (i in 0 until matchesPerRound) {
                val home = teamList[i]
                val away = teamList[n - 1 - i]

                if (home != -1L && away != -1L && home != 0L && away != 0L) {
                    val (h, a) = if (round % 2 == 0) Pair(home, away) else Pair(away, home)
                    fixtures.add(
                        Fixture(
                            season = season,
                            week = weekNum,
                            homeTeamId = h,
                            awayTeamId = a,
                            competitionType = competitionType,
                            isPlayed = false
                        )
                    )
                }
            }
            // Rotate list elements excluding index 0
            val last = teamList.removeAt(teamList.size - 1)
            teamList.add(1, last)
        }

        // Returno (inverted home/away)
        val returnoStartWeek = startWeek + totalRounds
        val turnoFixtures = fixtures.toList()
        for (f in turnoFixtures) {
            val returnoWeek = f.week + totalRounds
            fixtures.add(
                Fixture(
                    season = season,
                    week = returnoWeek,
                    homeTeamId = f.awayTeamId,
                    awayTeamId = f.homeTeamId,
                    competitionType = competitionType,
                    isPlayed = false
                )
            )
        }

        return fixtures
    }

    /**
     * Salva em lote a lista de partidas no repositório.
     */
    suspend fun saveCalendarFixtures(fixtures: List<Fixture>) {
        if (fixtures.isNotEmpty()) {
            repository.saveFixtures(fixtures)
        }
    }

    /**
     * Seleciona os times classificados para a Libertadores garantindo vagas únicas e sem conflitos.
     */
    fun selectLibertadoresTeams(
        brasilSerieATeams: List<Team>,
        brasilCopaTeams: List<Team>,
        remainingCandidates: List<Team> = emptyList()
    ): List<Team> {
        val topSerieA = brasilSerieATeams.sortedByDescending { it.rating }.take(6)

        // Garante que o slot da Copa não seja ocupado por um time que já está na Libertadores via Série A
        val topCopa = brasilCopaTeams
            .filter { it !in topSerieA }
            .maxByOrNull { it.rating }
            ?: brasilSerieATeams.filter { it !in topSerieA }.maxByOrNull { it.rating }

        val libBrasil = (topSerieA + listOfNotNull(topCopa)).distinct()

        val libertadoresTeams = libBrasil.toMutableList()

        var attempts = 0
        val maxAttempts = 1000

        while (libertadoresTeams.size < 32 && attempts < maxAttempts) {
            attempts++
            val candidate = remainingCandidates.firstOrNull { it !in libertadoresTeams }
            if (candidate != null) {
                libertadoresTeams.add(candidate)
            } else {
                // Interrompe o laço se não houver mais candidatos disponíveis
                break
            }
        }

        // Fallback: se ainda faltar vaga por algum motivo, preenche com time virtual
        var dummyIndex = 1
        while (libertadoresTeams.size < 32) {
            val virtualTeam = GlobalFootballSystem.getVirtualTeam(950000L + dummyIndex)
            if (libertadoresTeams.none { it.id == virtualTeam.id }) {
                libertadoresTeams.add(virtualTeam)
            }
            dummyIndex++
        }

        return libertadoresTeams
    }
}
