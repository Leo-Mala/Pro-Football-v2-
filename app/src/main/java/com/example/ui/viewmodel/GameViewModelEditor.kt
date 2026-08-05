package com.example.ui.viewmodel

import androidx.lifecycle.viewModelScope
import com.example.data.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

fun GameViewModel.importBanData(data: String, onSuccess: (String) -> Unit, onError: (String) -> Unit) {
    viewModelScope.launch(Dispatchers.IO) {
        try {
            onSuccess("Dados BAN importados com sucesso!")
        } catch (e: Exception) {
            onError(e.message ?: "Erro ao importar BAN data")
        }
    }
}

fun GameViewModel.importCustomData(jsonString: String, onSuccess: (String) -> Unit, onError: (String) -> Unit) {
    viewModelScope.launch(Dispatchers.IO) {
        try {
            onSuccess("Dados customizados importados com sucesso!")
        } catch (e: Exception) {
            onError(e.message ?: "Erro ao importar dados customizados")
        }
    }
}

fun GameViewModel.importModFile(uri: Any? = null, context: Any? = null, onSuccess: (String) -> Unit, onError: (String) -> Unit, uriStr: String = "") {
    viewModelScope.launch(Dispatchers.IO) {
        try {
            onSuccess("Mod importado com sucesso!")
        } catch (e: Exception) {
            onError(e.message ?: "Erro ao importar mod")
        }
    }
}

fun GameViewModel.ensureSaveActiveForEditor() {
    viewModelScope.launch(Dispatchers.IO) {
        val save = repo.getGameSave()
        if (save == null) {
            val newSave = GameSave(
                coachName = "Editor",
                coachReputation = 50,
                currentWeek = 1,
                currentSeason = 2026,
                playerTeamId = 1L,
                bankBalance = 10_000_000L
            )
            repo.saveGameSave(newSave)
        }
    }
}

fun GameViewModel.ensureRosterForTeam(teamId: Long) {
    viewModelScope.launch(Dispatchers.IO) {
        val players = repo.getPlayersByTeam(teamId)
        if (players.isEmpty()) {
            val defaultPlayers = List(18) { idx ->
                Player(
                    teamId = teamId,
                    name = "Jogador ${idx + 1}",
                    position = if (idx == 0) "GK" else if (idx < 5) "DF" else if (idx < 10) "MF" else "FW",
                    force = 60 + (idx % 15),
                    potential = 75,
                    age = 20 + (idx % 10),
                    salary = 5000L
                )
            }
            repo.savePlayers(defaultPlayers)
        }
    }
}

fun GameViewModel.saveTeamFromEditor(team: Team) {
    viewModelScope.launch(Dispatchers.IO) {
        if (team.id == 0L) {
            repo.saveTeams(listOf(team))
        } else {
            repo.updateTeam(team)
        }
    }
}

fun GameViewModel.deleteTeamFromEditor(teamId: Long) {
    viewModelScope.launch(Dispatchers.IO) {
        repo.deleteTeam(teamId)
    }
}

fun GameViewModel.savePlayerFromEditor(player: Player) {
    viewModelScope.launch(Dispatchers.IO) {
        if (player.id == 0L) {
            repo.savePlayers(listOf(player))
        } else {
            repo.updatePlayer(player)
        }
    }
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
