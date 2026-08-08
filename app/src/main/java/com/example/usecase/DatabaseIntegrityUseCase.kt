package com.example.usecase

import com.example.data.DefaultData
import com.example.data.GameRepository
import com.example.data.Player
import kotlin.random.Random

/**
 * UseCase responsável pela integridade e reparo automático do banco de dados Room.
 * Corrige elencos incompletos (<16 jogadores), atrela jogadores órfãos e repara dados ausentes.
 */
class DatabaseIntegrityUseCase(private val repository: GameRepository) {

    data class IntegrityCheckReport(
        val totalTeamsChecked: Int,
        val teamsRepaired: Int,
        val playersAddedCount: Int,
        val orphanPlayersFixedCount: Int,
        val issuesFound: List<String>
    )

    /**
     * Executa varredura e reparo preventivo no banco de dados ativo.
     */
    suspend fun validateAndRepairDatabase(): IntegrityCheckReport = repository.withTransaction {
        val teams = repository.getAllTeams()
        val allPlayers = repository.getAllPlayers()

        val teamIds = teams.map { it.id }.toSet()
        val issues = mutableListOf<String>()
        var repairedTeamsCount = 0
        var addedPlayersCount = 0
        var orphanFixedCount = 0

        // 1. Corrigir jogadores órfãos (com teamId inexistente)
        val orphanPlayers = allPlayers.filter { it.teamId !in teamIds }
        if (orphanPlayers.isNotEmpty() && teams.isNotEmpty()) {
            val fixedOrphans = mutableListOf<Player>()
            var teamIndex = 0
            for (orphan in orphanPlayers) {
                val targetTeam = teams[teamIndex % teams.size]
                fixedOrphans.add(orphan.copy(teamId = targetTeam.id))
                teamIndex++
            }
            repository.updatePlayers(fixedOrphans)
            orphanFixedCount = fixedOrphans.size
            issues.add("Corrigidos %d jogadores órfãos distribuídos entre os clubes.".format(orphanFixedCount))
        }

        // 2. Garantir que todo time tenha no mínimo 16 jogadores e 1 goleiro
        for (team in teams) {
            val roster = repository.getPlayersByTeam(team.id)
            var needsRepair = false
            val playersToInsert = mutableListOf<Player>()

            // Verificar se falta goleiro
            val hasGoleiro = roster.any { it.position == "GOL" }
            if (!hasGoleiro) {
                needsRepair = true
                val gk = Player(
                    teamId = team.id,
                    name = "Goleiro ${team.name.take(6)}",
                    age = Random.nextInt(20, 32),
                    position = "GOL",
                    force = team.rating.coerceIn(45, 90),
                    potential = (team.rating + 5).coerceIn(50, 95),
                    moral = 80,
                    energy = 100
                )
                playersToInsert.add(gk)
            }

            // Completar elenco se < 16 atletas
            val currentSize = roster.size + playersToInsert.size
            if (currentSize < 16) {
                needsRepair = true
                val missingCount = 16 - currentSize
                val generatedRoster = DefaultData.generateRosterForTeam(team.id, team.rating, team.name, team.country)
                val supplementary = generatedRoster.take(missingCount)
                playersToInsert.addAll(supplementary)
            }

            if (needsRepair) {
                repairedTeamsCount++
                addedPlayersCount += playersToInsert.size
                repository.savePlayers(playersToInsert)
                issues.add("Time %s (ID %d) reparado com +%d jogadores.".format(team.name, team.id, playersToInsert.size))
            }
        }

        IntegrityCheckReport(
            totalTeamsChecked = teams.size,
            teamsRepaired = repairedTeamsCount,
            playersAddedCount = addedPlayersCount,
            orphanPlayersFixedCount = orphanFixedCount,
            issuesFound = issues
        )
    }
}
