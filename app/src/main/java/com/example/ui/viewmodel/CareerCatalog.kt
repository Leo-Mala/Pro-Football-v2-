package com.example.ui.viewmodel

import com.example.data.DefaultData
import com.example.data.GameRepository
import com.example.data.GlobalFootballSystem
import com.example.data.Player
import com.example.data.Team

internal suspend fun GameRepository.prepareCareerSelection(): Unit = withTransaction {
    if (!containsCareerProgress()) seedMissingClubs()
}

internal suspend fun <T> GameRepository.initializeCareer(
    teamId: Long,
    writeCareer: suspend GameRepository.(Team, List<Team>) -> T
): T = withTransaction {
    check(!containsCareerProgress()) { "O slot contém uma carreira ou dados de progresso." }
    val teams = seedMissingClubs().map { team ->
        val controlled = team.id == teamId
        if (team.isPlayerControlled == controlled) {
            team
        } else {
            team.copy(isPlayerControlled = controlled).also { updateTeam(it) }
        }
    }
    val selected = checkNotNull(teams.firstOrNull { it.id == teamId }) { "Clube selecionado indisponível." }
    seedMissingRosters(teams)
    writeCareer(selected, teams)
}

internal suspend fun GameRepository.prepareEditorRoster(teamId: Long) = withTransaction {
    val team = getTeam(teamId) ?: return@withTransaction
    if (getPlayerCountByTeam(teamId) != 0) return@withTransaction
    val generated = generateCatalogRoster(team)
    val occupiedIds = getPlayersByIds(generated.map { it.id }).mapTo(mutableSetOf()) { it.id }
    val roster = generated.map { player ->
        if (player.id in occupiedIds) player.copy(id = 0) else player
    }
    saveGeneratedPlayers(roster)
}

internal suspend fun GameRepository.prepareEditorPlayerCatalog() = withTransaction {
    if (!containsCareerProgress()) seedMissingRosters(getAllTeams())
}

internal fun generateCatalogRoster(team: Team) =
    DefaultData.generateRosterForTeam(team.id, team.rating, team.name, team.country).map { player ->
        if (team.rating == 99) player.copy(force = 99, potential = 99) else player
    }

internal suspend fun GameRepository.saveGeneratedPlayers(players: List<Player>) {
    // Reserva os IDs explícitos antes de deixar o SQLite atribuir IDs aos conflitos.
    val (generatedIds, automaticIds) = players.partition { it.id != 0L }
    savePlayers(generatedIds)
    savePlayers(automaticIds)
}

private suspend fun GameRepository.seedMissingRosters(teams: List<Team>) {
    val populatedTeams = getTeamsWithPlayers().toSet()
    val missingRosters = teams.filter { it.id !in populatedTeams }
    if (missingRosters.isEmpty()) return

    val occupiedIds = getPlayerIds().toMutableSet()
    val players = missingRosters.flatMap { team ->
        generateCatalogRoster(team).map { player ->
            if (occupiedIds.add(player.id)) player else player.copy(id = 0)
        }
    }
    saveGeneratedPlayers(players)
}

private suspend fun GameRepository.seedMissingClubs(): List<Team> {
    val existing = getAllTeams()
    val existingIds = existing.mapTo(mutableSetOf()) { it.id }
    val missing = GlobalFootballSystem.keys.flatMap { country ->
        DefaultData.getTeamsForCountry(country).mapNotNull { template ->
            val id = GlobalFootballSystem.getGlobalId(country, template.name)
            if (!existingIds.add(id)) null else Team(
                id = id, name = template.name, city = template.city, state = template.state,
                country = country, division = template.division, rating = template.rating,
                stadiumName = template.stadium, logoUrl = DefaultData.getLogoForTeam(template.name, country)
            )
        }
    }
    if (missing.isNotEmpty()) saveTeams(missing)
    return existing + missing
}
