package com.example.ui.viewmodel

import com.example.data.DefaultData
import com.example.data.GameRepository
import com.example.data.GlobalFootballSystem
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
    val populatedTeams = getTeamsWithPlayers().toSet()
    val missingRosters = teams.filter { it.id !in populatedTeams }
    if (missingRosters.isNotEmpty()) {
        val occupiedIds = getPlayerIds().toMutableSet()
        val players = missingRosters.flatMap { team ->
            DefaultData.generateRosterForTeam(team.id, team.rating, team.name, team.country).map { player ->
                if (occupiedIds.add(player.id)) player else player.copy(id = 0)
            }
        }
        // Primeiro reserva os IDs explícitos. O SQLite atribui IDs livres aos conflitos depois.
        val (generatedIds, automaticIds) = players.partition { it.id != 0L }
        savePlayers(generatedIds)
        savePlayers(automaticIds)
    }
    writeCareer(selected, teams)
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
