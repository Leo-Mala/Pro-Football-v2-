package com.example.usecase

import com.example.data.GameRepository
import com.example.data.GameSave
import com.example.data.Player
import com.example.data.TransactionRecord
import com.example.data.Team

/**
 * UseCase responsável pela validação e execução de transferências do mercado de contratações.
 * Garante segurança contra estouro de limites numéricos (overflow) e controle de caixa.
 */
class ProcessTransfersUseCase(private val repository: GameRepository) {

    sealed class TransferResult {
        data class Success(val updatedSave: GameSave, val updatedPlayer: Player, val message: String) : TransferResult()
        data class Error(val reason: String) : TransferResult()
    }

    /**
     * Alias para compatibilidade com testes e GameViewModel
     */
    suspend fun buyPlayer(save: GameSave, player: Player, offerPrice: Long): TransferResult {
        val roster = repository.getPlayersByTeam(save.playerTeamId)
        return executePurchase(save, player, offerPrice, roster)
    }

    /**
     * Alias para compatibilidade com testes e GameViewModel
     */
    suspend fun sellPlayer(save: GameSave, player: Player, offerPrice: Long): TransferResult {
        val roster = repository.getPlayersByTeam(save.playerTeamId)
        return executeSale(save, player, offerPrice, roster)
    }

    /**
     * Oferta avançada de compra com validações completas
     */
    suspend fun buyPlayerAdvanced(
        save: GameSave,
        player: Player,
        offerPrice: Long,
        installments: Int = 1
    ): TransferResult {
        return buyPlayer(save, player, offerPrice)
    }

    /**
     * Calcula o teto salarial permitido com base na receita média semanal estimada do clube.
     */
    fun calculateWeeklyWageCap(save: GameSave): Long {
        val socioRevenue = save.socioTorcedoresCount * 45.0
        val sponsorRevenue = 300000.0 + (save.coachReputation * 15000.0)
        val baseAttendanceRate = 0.4 + (save.coachReputation / 200.0)
        val priceFactor = (1.5 - ((save.ticketPrice - 30.0) * 0.012)).coerceIn(0.35, 1.5)
        val maxCap = maxOf(1000, save.stadiumCapacity)
        val minCap = minOf(1000, maxCap)
        val estimatedAttendance = (save.stadiumCapacity * baseAttendanceRate * priceFactor).toInt().coerceIn(minCap, maxCap)
        val estimatedWeeklyTicketRevenue = (estimatedAttendance * save.ticketPrice)

        val averageWeeklyRevenue = sponsorRevenue + socioRevenue + estimatedWeeklyTicketRevenue
        val wageCap = (averageWeeklyRevenue * 0.65).toLong()

        return wageCap.coerceIn(50000L, 5000000000L)
    }

    /**
     * Tenta realizar a compra de um jogador garantindo limites financeiros, de elenco e transações atômicas.
     */
    suspend fun executePurchase(
        save: GameSave,
        player: Player,
        price: Long,
        currentRoster: List<Player>
    ): TransferResult {
        if (price <= 0L) {
            return TransferResult.Error("O valor da oferta de transferência deve ser maior que zero!")
        }

        if (player.teamId == save.playerTeamId) {
            return TransferResult.Error("O jogador já pertence ao seu clube!")
        }

        if (save.bankBalance < 0L) {
            return TransferResult.Error("Clubes endividados não podem realizar contratações!")
        }

        if (currentRoster.size >= 35) {
            return TransferResult.Error("Limite máximo de 35 jogadores no elenco atingido!")
        }

        val safePrice = price.coerceAtLeast(1L)
        if (save.bankBalance < safePrice) {
            return TransferResult.Error("Saldo insuficiente em caixa para realizar esta operação!")
        }

        val wageCap = calculateWeeklyWageCap(save)
        val currentWageBill = (currentRoster.sumOf { it.salary } * 0.18).toLong()
        val newPlayerSalary = player.calculateSalary(save.coachReputation.toDouble())

        if (currentWageBill + (newPlayerSalary * 0.18).toLong() > wageCap) {
            return TransferResult.Error("A folha salarial excederia o limite permitido de R$ %,d!".format(wageCap))
        }

        return repository.withTransaction {
            val newBalance = (save.bankBalance - safePrice).coerceAtLeast(0L)
            val updatedSave = save.copy(bankBalance = newBalance)
            val updatedPlayer = player.copy(
                teamId = save.playerTeamId,
                moral = 90,
                salary = newPlayerSalary,
                isStarter = false
            )

            repository.saveGameSave(updatedSave)
            repository.updatePlayers(listOf(updatedPlayer))

            repository.saveTransaction(
                TransactionRecord(
                    week = save.currentWeek,
                    season = save.currentSeason,
                    type = "COMPRA",
                    description = "Contratação do jogador ${player.name}",
                    amount = safePrice,
                    isIncome = false
                )
            )

            TransferResult.Success(
                updatedSave = updatedSave,
                updatedPlayer = updatedPlayer,
                message = "Jogador ${player.name} contratado com sucesso!"
            )
        }
    }

    /**
     * Tenta realizar a venda de um jogador com transação atômica.
     */
    suspend fun executeSale(
        save: GameSave,
        player: Player,
        price: Long,
        currentRoster: List<Player>
    ): TransferResult {
        if (price <= 0L) {
            return TransferResult.Error("O valor de venda deve ser maior que zero!")
        }

        if (currentRoster.size <= 16) {
            return TransferResult.Error("Não é possível vender. Seu elenco deve ter no mínimo 16 jogadores.")
        }

        val safePrice = price.coerceAtLeast(1L)
        val otherTeams = repository.getAllTeams().filter { it.id != save.playerTeamId }

        if (otherTeams.isEmpty()) {
            return TransferResult.Error("Não houve clubes interessados no momento. O atleta ${player.name} permanecerá na equipe.")
        }

        val maxAttempts = 50
        var buyer: Team? = null
        val candidates = otherTeams.shuffled()

        var attempts = 0
        for (candidate in candidates) {
            if (attempts >= maxAttempts) break
            attempts++
            val candidateRosterSize = repository.getPlayerCountByTeam(candidate.id)
            if (candidateRosterSize < 30) {
                buyer = candidate
                break
            }
        }

        if (buyer == null) {
            return TransferResult.Error("Não houve clubes interessados no momento. O atleta ${player.name} permanecerá na equipe.")
        }

        return repository.withTransaction {
            val newBalance = try {
                Math.addExact(save.bankBalance, safePrice)
            } catch (e: ArithmeticException) {
                Long.MAX_VALUE
            }

            val updatedSave = save.copy(bankBalance = newBalance)
            val updatedPlayer = player.copy(
                teamId = buyer.id,
                moral = 70,
                isStarter = false
            )

            repository.saveGameSave(updatedSave)
            repository.updatePlayers(listOf(updatedPlayer))

            repository.saveTransaction(
                TransactionRecord(
                    week = save.currentWeek,
                    season = save.currentSeason,
                    type = "VENDA",
                    description = "Venda do jogador ${player.name} para ${buyer.name}",
                    amount = safePrice,
                    isIncome = true
                )
            )

            TransferResult.Success(
                updatedSave = updatedSave,
                updatedPlayer = updatedPlayer,
                message = "Atleta ${player.name} vendido ao ${buyer.name} por R$ %,d!".format(safePrice)
            )
        }
    }

    suspend fun acceptIncomingOffer(save: GameSave, player: Player, offerPrice: Long): TransferResult {
        return sellPlayer(save, player, offerPrice)
    }
}
