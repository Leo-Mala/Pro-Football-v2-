package com.example.ui.viewmodel

import androidx.lifecycle.viewModelScope
import com.example.data.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

internal suspend fun GameViewModel.ensureSaveActiveForEditor() {
    if (_currentSaveId.value == null) _currentSaveId.value = "1"
    getActiveRepository()?.prepareCareerSelection()
}

internal suspend fun GameViewModel.prepareEditorPlayers(teamId: Long?) {
    val repository = getActiveRepository() ?: return
    if (teamId == null) {
        repository.prepareEditorPlayerCatalog()
    } else {
        repository.prepareEditorRoster(teamId)
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
internal fun GameViewModel.editorPlayerCount() = activeRepositoryFlow.flatMapLatest { repository ->
    repository?.countPlayersFlow() ?: flowOf(0)
}

@OptIn(ExperimentalCoroutinesApi::class)
internal fun GameViewModel.editorPlayers(teamId: Long?, position: String?, search: String) =
    activeRepositoryFlow.flatMapLatest { repository ->
        val query = search.trim()
        val limit = if (teamId == null && search.isBlank()) 100 else 300
        val players = repository?.getEditorPlayersFlow(teamId, position, if (query.isEmpty()) limit else -1)
            ?: flowOf(emptyList())
        if (query.isEmpty()) players else players.map { roster ->
            roster.asSequence().filter { it.name.contains(query, ignoreCase = true) }.take(limit).toList()
        }
    }.flowOn(dispatchers.default)

internal suspend fun GameViewModel.saveTeamFromEditor(team: Team) = commitEditorChange {
    saveEditedTeam(team)
}

internal suspend fun GameRepository.saveEditedTeam(team: Team) = withTransaction {
    val finalTeamId = if (team.id == 0L) System.currentTimeMillis() else team.id
    val teamToSave = team.copy(id = finalTeamId)
    val previousTeam = getTeam(finalTeamId)
    if (previousTeam == null) saveTeams(listOf(teamToSave)) else updateTeam(teamToSave)

    if (getPlayerCountByTeam(finalTeamId) == 0) {
        prepareEditorRoster(finalTeamId)
        return@withTransaction
    }
    if (teamToSave.rating == 99) {
        maximizeEditorRoster(finalTeamId)
        return@withTransaction
    }
    if (previousTeam?.rating == teamToSave.rating) return@withTransaction

    val existingPlayers = getPlayersByTeam(finalTeamId)
    val delta = teamToSave.rating - existingPlayers.map { it.force }.average().toInt()
    val edits = existingPlayers.mapNotNull { player ->
        val force = (player.force + delta).coerceIn(30, 99)
        if (player.force == force) null
        else player.copy(force = force, potential = maxOf(player.potential, force + 3).coerceIn(35, 99))
    }
    if (edits.isNotEmpty()) updatePlayers(edits)
}

fun GameViewModel.saveTeamStrength(teamId: Long, attack: Int, mid: Int, def: Int) {
    viewModelScope.launch(Dispatchers.IO) {
        val newRating = ((attack + mid + def) / 3).coerceIn(15, 99)
        val team = repo.getTeam(teamId) ?: return@launch
        repo.updateTeam(team.copy(rating = newRating))

        // Atualizar também os atributos individuais dos jogadores do time proporcionalmente
        val players = repo.getPlayersByTeam(teamId)
        val updatedPlayers = players.map { player ->
            val currentAttr = player.getAtributosObject()
            val oldForce = player.force.coerceAtLeast(1)
            val ratio = newRating.toDouble() / oldForce.toDouble()

            // Escala os atributos mantendo as proporções originais do atleta
            val scaledAttr = currentAttr.copy(
                finalizacao = (currentAttr.finalizacao * ratio).roundToInt().coerceIn(10, 99),
                passe = (currentAttr.passe * ratio).roundToInt().coerceIn(10, 99),
                velocidade = (currentAttr.velocidade * ratio).roundToInt().coerceIn(10, 99),
                forca = (currentAttr.forca * ratio).roundToInt().coerceIn(10, 99),
                visaoJogo = (currentAttr.visaoJogo * ratio).roundToInt().coerceIn(10, 99),
                desarme = (currentAttr.desarme * ratio).roundToInt().coerceIn(10, 99)
            )

            val newJson = AtributosConverter.atributosToJson(scaledAttr)
            player.copy(
                force = newRating,
                potential = maxOf(player.potential, newRating + 3).coerceIn(15, 99),
                atributosJson = newJson,
                finishing = scaledAttr.finalizacao,
                passing = scaledAttr.passe,
                pace = scaledAttr.velocidade,
                strength = scaledAttr.forca,
                vision = scaledAttr.visaoJogo,
                defense = scaledAttr.desarme
            )
        }
        repo.updatePlayers(updatedPlayers)
    }
}

fun GameViewModel.deleteTeamFromEditor(teamId: Long) {
    viewModelScope.launch(Dispatchers.IO) {
        repo.deleteTeam(teamId)
    }
}

internal suspend fun GameViewModel.savePlayerFromEditor(player: Player) = commitEditorChange {
    withTransaction {
        if (player.id == 0L) {
            savePlayers(listOf(player))
        } else {
            updatePlayer(player)
        }
        if (player.teamId != 0L) {
            val roster = getPlayersByTeam(player.teamId)
            val calculated = GameEngine.calculateTeamRating(roster)
            val team = getTeam(player.teamId)
            if (team != null && team.rating != calculated) {
                updateTeam(team.copy(rating = calculated))
            }
        }
    }
}

private suspend fun GameViewModel.commitEditorChange(write: suspend GameRepository.() -> Unit) {
    val repository = checkNotNull(getActiveRepository()) { "Nenhum slot ativo." }
    // Mantém a gravação iniciada se a tela for recriada durante a transação.
    viewModelScope.async { repository.write() }.await()
}

fun GameViewModel.deletePlayerFromEditor(playerId: Long) {
    viewModelScope.launch(Dispatchers.IO) {
        repo.deletePlayer(playerId)
    }
}

fun GameViewModel.transferPlayerFromEditor(playerId: Long, targetTeamId: Long) {
    viewModelScope.launch(Dispatchers.IO) {
        val player = repo.getPlayer(playerId) ?: return@launch
        val updated = player.copy(teamId = targetTeamId)
        repo.updatePlayer(updated)
    }
}
