package com.example.usecase

import com.example.data.GameRepository
import com.example.data.GameSave
import com.example.data.Player
import com.example.data.TransactionRecord

/**
 * UseCase responsável pela rede de olheiros (Scouting) e observação de jogadores.
 */
class ScoutingUseCase(private val repository: GameRepository) {

    sealed class ScoutingResult {
        data class Success(val updatedSave: GameSave, val message: String) : ScoutingResult()
        data class Error(val reason: String) : ScoutingResult()
    }

    /**
     * Eleva a cobertura de olheiros globais por um período de semanas.
     */
    suspend fun buyGlobalScoutReveal(save: GameSave, weeks: Int): ScoutingResult = repository.withTransaction {
        if (weeks <= 0) return@withTransaction ScoutingResult.Error("Duração de scouting inválida.")
        val current = repository.getGameSave() ?: return@withTransaction ScoutingResult.Error("Carreira indisponível.")
        if (current.playerTeamId != save.playerTeamId) {
            return@withTransaction ScoutingResult.Error("O clube da carreira mudou.")
        }
        val cost = weeks * 150000L
        if (current.bankBalance < cost) {
            return@withTransaction ScoutingResult.Error(
                "Saldo insuficiente para contratar olheiros. Custo: R$ %,d.".format(cost)
            )
        }
        if (current.globalScoutRevealWeeksRemaining > Int.MAX_VALUE - weeks) {
            return@withTransaction ScoutingResult.Error("A duração de scouting excede o limite permitido.")
        }

        val updatedSave = current.copy(
            globalScoutRevealWeeksRemaining = current.globalScoutRevealWeeksRemaining + weeks,
            bankBalance = current.bankBalance - cost
        )

        repository.saveGameSave(updatedSave)
        repository.saveTransaction(
            TransactionRecord(
                week = current.currentWeek,
                season = current.currentSeason,
                type = "MELHORIA_OLHEIROS",
                description = "Contratação de Rede de Olheiros (%d semanas)".format(weeks),
                amount = cost,
                isIncome = false
            )
        )

        ScoutingResult.Success(updatedSave, "Rede de olheiros contratada por +%d semanas!".format(weeks))
    }

    /**
     * Retorna a força observada de um atleta considerando o nível de olheiros.
     */
    fun getObservedForceRange(player: Player, isRevealed: Boolean): String {
        return player.getObservedForce(isRevealed)
    }
}
