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

    companion object {
        const val INSTALLMENT_COUNT = 3
    }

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
     * Oferta avançada de compra com parcelamento
     */
    suspend fun buyPlayerAdvanced(
        save: GameSave,
        player: Player,
        offerPrice: Long,
        installments: Int = INSTALLMENT_COUNT
    ): TransferResult {
        if (installments <= 1) {
            return buyPlayer(save, player, offerPrice)
        }

        if (offerPrice <= 0L) {
            return TransferResult.Error("O valor da oferta deve ser maior que zero!")
        }
        if (player.teamId == save.playerTeamId) {
            return TransferResult.Error("O jogador já pertence ao seu clube!")
        }

        val roster = repository.getPlayersByTeam(save.playerTeamId)
        if (roster.size >= 35) {
            return TransferResult.Error("Limite máximo de 35 jogadores no elenco atingido!")
        }

        val remainingWeeks = (installments - 1).coerceAtLeast(1)
        val weeklyInstallment = (offerPrice / installments).coerceAtLeast(1L)
        val downPayment = offerPrice - (weeklyInstallment * remainingWeeks)

        return repository.withTransaction {
            val freshPlayer = repository.getPlayer(player.id)
            if (freshPlayer != null && freshPlayer.teamId == save.playerTeamId) {
                return@withTransaction TransferResult.Error("O jogador já pertence ao seu clube!")
            }
            if (player.teamId == 0L && freshPlayer != null && freshPlayer.teamId != 0L) {
                return@withTransaction TransferResult.Error("Este agente livre já assinou com outro clube!")
            }
            val currentSave = repository.getGameSave() ?: save
            if (currentSave.bankBalance < downPayment) {
                return@withTransaction TransferResult.Error("Saldo insuficiente em caixa para pagar a entrada de R$ %,d!".format(downPayment))
            }

            val newPlayerSalary = player.calculateSalary(currentSave.coachReputation.toDouble())
            val newBalance = (currentSave.bankBalance - downPayment).coerceAtLeast(0L)
            val updatedSave = currentSave.copy(bankBalance = newBalance)
            val updatedPlayer = player.copy(
                teamId = currentSave.playerTeamId,
                moral = 90,
                salary = newPlayerSalary,
                contractDurationWeeks = if (player.contractDurationWeeks <= 0) 52 else player.contractDurationWeeks,
                isStarter = false
            )

            repository.saveGameSave(updatedSave)
            repository.updatePlayers(listOf(updatedPlayer))

            val (dueSeason, dueWeek) = FinanceUseCase.calcNextDueDate(currentSave.currentSeason, currentSave.currentWeek, 1)

            repository.saveInstallment(
                com.example.data.TransferInstallment(
                    transferId = System.currentTimeMillis(),
                    playerId = player.id,
                    buyerTeamId = currentSave.playerTeamId,
                    sellerTeamId = player.teamId,
                    totalAmount = offerPrice,
                    downPayment = downPayment,
                    installmentAmount = weeklyInstallment,
                    totalInstallments = remainingWeeks,
                    remainingInstallments = remainingWeeks,
                    nextDueWeek = dueWeek,
                    season = dueSeason,
                    status = "ACTIVE"
                )
            )

            repository.saveTransaction(
                TransactionRecord(
                    week = currentSave.currentWeek,
                    season = currentSave.currentSeason,
                    type = "COMPRA_PARCELADA",
                    description = "Entrada da compra parcelada do jogador ${player.name} (%dx de R$ %,d)".format(remainingWeeks, weeklyInstallment),
                    amount = downPayment,
                    isIncome = false
                )
            )

            TransferResult.Success(
                updatedSave = updatedSave,
                updatedPlayer = updatedPlayer,
                message = "Jogador ${player.name} contratado parcelado! Entrada: R$ %,d + %dx R$ %,d/sem.".format(downPayment, remainingWeeks, weeklyInstallment)
            )
        }
    }

    /**
     * Vende jogador por parcelamento para outro clube.
     */
    suspend fun executeInstallmentSale(
        save: GameSave,
        buyerTeamId: Long,
        player: Player,
        offerPrice: Long,
        installments: Int = INSTALLMENT_COUNT
    ): TransferResult {
        if (player.teamId != save.playerTeamId) {
            return TransferResult.Error("O jogador não pertence ao seu clube!")
        }
        if (installments < 1) {
            return TransferResult.Error("Número de parcelas inválido!")
        }
        if (offerPrice <= 0L) {
            return TransferResult.Error("O valor da oferta deve ser maior que zero!")
        }

        val remainingWeeks = (installments - 1).coerceAtLeast(1)
        val weeklyInstallment = (offerPrice / installments).coerceAtLeast(1L)
        val downPayment = offerPrice - (weeklyInstallment * remainingWeeks)

        return repository.withTransaction {
            val currentSave = repository.getGameSave() ?: save
            val newBalance = currentSave.bankBalance + downPayment
            val updatedSave = currentSave.copy(bankBalance = newBalance)
            val updatedPlayer = player.copy(
                teamId = buyerTeamId,
                isStarter = false,
                isOnLoan = false,
                loanWeeksRemaining = 0
            )

            repository.saveGameSave(updatedSave)
            repository.updatePlayers(listOf(updatedPlayer))

            if (remainingWeeks > 0) {
                val (dueSeason, dueWeek) = FinanceUseCase.calcNextDueDate(currentSave.currentSeason, currentSave.currentWeek, 1)

                repository.saveInstallment(
                    com.example.data.TransferInstallment(
                        transferId = System.currentTimeMillis(),
                        playerId = player.id,
                        buyerTeamId = buyerTeamId,
                        sellerTeamId = currentSave.playerTeamId,
                        totalAmount = offerPrice,
                        downPayment = downPayment,
                        installmentAmount = weeklyInstallment,
                        totalInstallments = remainingWeeks,
                        remainingInstallments = remainingWeeks,
                        nextDueWeek = dueWeek,
                        season = dueSeason,
                        status = "ACTIVE"
                    )
                )
            }

            repository.saveTransaction(
                TransactionRecord(
                    week = currentSave.currentWeek,
                    season = currentSave.currentSeason,
                    type = "VENDA_PARCELADA",
                    description = "Entrada da venda parcelada do jogador ${player.name} (%dx de R$ %,d)".format(remainingWeeks, weeklyInstallment),
                    amount = downPayment,
                    isIncome = true
                )
            )

            TransferResult.Success(
                updatedSave = updatedSave,
                updatedPlayer = updatedPlayer,
                message = "Jogador ${player.name} vendido parcelado! Recebido: R$ %,d + %dx R$ %,d/sem.".format(downPayment, remainingWeeks, weeklyInstallment)
            )
        }
    }

    /**
     * Contrata jogador por empréstimo por um determinado número de semanas.
     */
    suspend fun loanPlayer(
        save: GameSave,
        player: Player,
        loanWeeks: Int = 26,
        weeklyFee: Long = 15000L
    ): TransferResult {
        if (player.teamId == save.playerTeamId) {
            return TransferResult.Error("O jogador já pertence ao seu clube!")
        }
        val roster = repository.getPlayersByTeam(save.playerTeamId)
        if (roster.size >= 35) {
            return TransferResult.Error("Elenco cheio (máximo 35 jogadores)!")
        }

        return repository.withTransaction {
            val updatedPlayer = player.copy(
                originalTeamId = player.teamId,
                teamId = save.playerTeamId,
                isOnLoan = true,
                loanWeeksRemaining = loanWeeks,
                isStarter = false
            )
            repository.updatePlayers(listOf(updatedPlayer))

            repository.saveLoan(
                com.example.data.PlayerLoan(
                    playerId = player.id,
                    ownerTeamId = player.originalTeamId.takeIf { it != 0L } ?: player.teamId,
                    borrowerTeamId = save.playerTeamId,
                    startSeason = save.currentSeason,
                    startWeek = save.currentWeek,
                    durationWeeks = loanWeeks,
                    remainingWeeks = loanWeeks,
                    weeklyFee = weeklyFee,
                    status = "ACTIVE"
                )
            )

            TransferResult.Success(
                updatedSave = save,
                updatedPlayer = updatedPlayer,
                message = "Jogador ${player.name} contratado por empréstimo por %d semanas!".format(loanWeeks)
            )
        }
    }


    /**
     * Processa a regressão de contratos e o encerramento de empréstimos semanais.
     */
    suspend fun processWeeklyContractsAndLoans() {
        val allPlayers = repository.getAllPlayers()
        val updatedPlayers = mutableListOf<Player>()

        for (player in allPlayers) {
            var updated = player
            var modified = false

            if (updated.contractDurationWeeks > 0) {
                val newWeeks = updated.contractDurationWeeks - 1
                if (newWeeks <= 0) {
                    updated = updated.copy(
                        contractDurationWeeks = 0,
                        teamId = 0L, // Free Agent
                        isStarter = false,
                        salary = 0L
                    )
                } else {
                    updated = updated.copy(contractDurationWeeks = newWeeks)
                }
                modified = true
            }

            if (updated.isOnLoan && updated.loanWeeksRemaining > 0) {
                val newLoanWeeks = updated.loanWeeksRemaining - 1
                if (newLoanWeeks <= 0) {
                    updated = updated.copy(
                        teamId = if (updated.originalTeamId != 0L) updated.originalTeamId else updated.teamId,
                        isOnLoan = false,
                        loanWeeksRemaining = 0,
                        isStarter = false
                    )
                } else {
                    updated = updated.copy(loanWeeksRemaining = newLoanWeeks)
                }
                modified = true
            }

            if (modified) {
                updatedPlayers.add(updated)
            }
        }

        if (updatedPlayers.isNotEmpty()) {
            repository.updatePlayers(updatedPlayers)
        }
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
            val freshPlayer = repository.getPlayer(player.id)
            if (freshPlayer != null && freshPlayer.teamId == save.playerTeamId) {
                return@withTransaction TransferResult.Error("O jogador já pertence ao seu clube!")
            }
            if (player.teamId == 0L && freshPlayer != null && freshPlayer.teamId != 0L) {
                return@withTransaction TransferResult.Error("Este agente livre já assinou com outro clube!")
            }
            val currentSave = repository.getGameSave() ?: save
            val newBalance = (currentSave.bankBalance - safePrice).coerceAtLeast(0L)
            val updatedSave = currentSave.copy(bankBalance = newBalance)
            val updatedPlayer = player.copy(
                teamId = currentSave.playerTeamId,
                moral = 90,
                salary = newPlayerSalary,
                contractDurationWeeks = if (player.contractDurationWeeks <= 0) 52 else player.contractDurationWeeks,
                isStarter = false
            )

            repository.saveGameSave(updatedSave)
            repository.updatePlayers(listOf(updatedPlayer))

            repository.saveTransaction(
                TransactionRecord(
                    week = currentSave.currentWeek,
                    season = currentSave.currentSeason,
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
        if (player.teamId != save.playerTeamId) {
            return TransferResult.Error("O jogador não pertence ao seu clube!")
        }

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
            val freshPlayer = repository.getPlayer(player.id)
            if (freshPlayer != null && freshPlayer.teamId != save.playerTeamId) {
                return@withTransaction TransferResult.Error("O jogador não pertence mais ao seu clube!")
            }
            val currentSave = repository.getGameSave() ?: save
            val newBalance = try {
                Math.addExact(currentSave.bankBalance, safePrice)
            } catch (e: ArithmeticException) {
                Long.MAX_VALUE
            }

            val updatedSave = currentSave.copy(bankBalance = newBalance)
            val updatedPlayer = player.copy(
                teamId = buyer.id,
                moral = 70,
                isStarter = false
            )

            repository.saveGameSave(updatedSave)
            repository.updatePlayers(listOf(updatedPlayer))

            repository.saveTransaction(
                TransactionRecord(
                    week = currentSave.currentWeek,
                    season = currentSave.currentSeason,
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
