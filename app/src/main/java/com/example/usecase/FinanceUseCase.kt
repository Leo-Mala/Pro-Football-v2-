package com.example.usecase

import com.example.data.GameRepository
import com.example.data.GameSave
import com.example.data.TransactionRecord

/**
 * UseCase responsável por toda a gestão financeira do clube, incluindo empréstimos,
 * expansão de estádio, receitas de bilheteria e patrocinadores, e despesas.
 */
class FinanceUseCase(private val repository: GameRepository) {

    companion object {
        const val BANK_LOAN_WEEKLY_INTEREST_RATE = 0.002
    }

    sealed class FinanceResult {
        data class Success(val updatedSave: GameSave, val message: String) : FinanceResult()
        data class Error(val reason: String) : FinanceResult()
    }

    /**
     * Processa a renda semanal de bilheteria, sócios-torcedores e patrocinadores,
     * bem como folha salarial, academia, parcelas e empréstimos.
     */
    suspend fun processWeeklyFinances(
        save: GameSave,
        isHomeMatch: Boolean,
        userPlayers: List<com.example.data.Player> = emptyList()
    ): GameSave {
        val effectiveSocios = save.socioTorcedoresCount.toLong().coerceAtLeast(save.coachReputation * 150L)
        val socioRevenue = (effectiveSocios * 30.0).toLong()
        
        // Sponsor processing
        var sponsorName = save.sponsorName
        var sponsorWeekly = save.sponsorWeekly
        var sponsorWeeksRemaining = save.sponsorWeeksRemaining
        val sponsorRevenue: Long
        
        if (sponsorWeeksRemaining > 0) {
            sponsorRevenue = sponsorWeekly
            sponsorWeeksRemaining--
            if (sponsorWeeksRemaining == 0) {
                sponsorName = "Nenhum"
                sponsorWeekly = 0L
            }
        } else {
            sponsorRevenue = (300000.0 + (save.coachReputation * 15000.0)).toLong()
        }
        
        var ticketRevenue = 0L
        if (isHomeMatch) {
            val baseAttendanceRate = 0.4 + (save.coachReputation / 200.0)
            val priceFactor = (1.5 - ((save.ticketPrice - 30.0) * 0.012)).coerceIn(0.35, 1.5)
            val estimatedAttendance = (save.stadiumCapacity * baseAttendanceRate * priceFactor).toInt()
                .coerceIn(1000, save.stadiumCapacity)
            ticketRevenue = (estimatedAttendance * save.ticketPrice).toLong()
        }

        val totalWeeklyIncome = socioRevenue + sponsorRevenue + ticketRevenue
        
        // Folha salarial semanal dos jogadores
        val roster = if (userPlayers.isNotEmpty()) userPlayers else repository.getPlayersByTeam(save.playerTeamId)
        val playerSalaries = roster.sumOf { it.salary }.coerceAtLeast(30000L)

        // Pagamento de juros de empréstimo (0.2% semanal do valor devido)
        val loanInterest = if (save.loanAmount > 0L) (save.loanAmount * BANK_LOAN_WEEKLY_INTEREST_RATE).toLong() else 0L

        // Manutenção de estádio
        val maintenanceCost = (save.stadiumCapacity * 2L)

        // Investimento em academia de base
        val academyCost = save.academyWeeklyInvestment.coerceAtLeast(0L)

        // Processar parcelas ativas de transferências do time do jogador
        var totalInstallmentPaid = 0L
        var totalInstallmentReceived = 0L
        val activeInstallments = repository.getActiveInstallments()
        val updatedInstallments = mutableListOf<com.example.data.TransferInstallment>()

        for (inst in activeInstallments) {
            var updated = inst
            if (inst.buyerTeamId == save.playerTeamId) {
                totalInstallmentPaid += inst.installmentAmount
                val rem = inst.remainingInstallments - 1
                updated = inst.copy(
                    remainingInstallments = rem,
                    status = if (rem <= 0) "COMPLETED" else "ACTIVE"
                )
                updatedInstallments.add(updated)
            } else if (inst.sellerTeamId == save.playerTeamId) {
                totalInstallmentReceived += inst.installmentAmount
                val rem = inst.remainingInstallments - 1
                updated = inst.copy(
                    remainingInstallments = rem,
                    status = if (rem <= 0) "COMPLETED" else "ACTIVE"
                )
                updatedInstallments.add(updated)
            }
        }

        // Processar empréstimos de jogadores ativos
        var loanFeesPaid = 0L
        val activeLoans = repository.getActiveLoans()
        val updatedLoans = mutableListOf<com.example.data.PlayerLoan>()

        for (loan in activeLoans) {
            if (loan.borrowerTeamId == save.playerTeamId) {
                loanFeesPaid += loan.weeklyFee
            }
            val rem = loan.remainingWeeks - 1
            val newStatus = if (rem <= 0) "COMPLETED" else "ACTIVE"
            val updated = loan.copy(remainingWeeks = rem, status = newStatus)
            updatedLoans.add(updated)

            if (rem <= 0) {
                // Atleta retorna ao clube de origem
                val player = repository.getPlayer(loan.playerId)
                if (player != null && player.teamId == loan.borrowerTeamId) {
                    repository.updatePlayer(
                        player.copy(
                            teamId = loan.ownerTeamId,
                            isOnLoan = false,
                            loanWeeksRemaining = 0,
                            isStarter = false
                        )
                    )
                }
            }
        }

        val totalExpenses = playerSalaries + loanInterest + maintenanceCost + academyCost + totalInstallmentPaid + loanFeesPaid
        val netWeeklyBalance = totalWeeklyIncome + totalInstallmentReceived - totalExpenses
        val newBankBalance = (save.bankBalance + netWeeklyBalance).coerceAtLeast(-1000000000L)

        val updatedSave = save.copy(
            bankBalance = newBankBalance,
            sponsorName = sponsorName,
            sponsorWeekly = sponsorWeekly,
            sponsorWeeksRemaining = sponsorWeeksRemaining
        )

        return repository.withTransaction {
            repository.saveGameSave(updatedSave)

            for (inst in updatedInstallments) {
                repository.updateInstallment(inst)
            }
            for (loan in updatedLoans) {
                repository.updateLoan(loan)
            }

            if (totalWeeklyIncome + totalInstallmentReceived > 0) {
                repository.saveTransaction(
                    TransactionRecord(
                        week = save.currentWeek,
                        season = save.currentSeason,
                        type = "RECEITA_SEMANAL",
                        description = "Receita Semanal (Sócios: R$ %,d, Patrocínio: R$ %,d, Bilheteria: R$ %,d, Parcelas Rec: R$ %,d)".format(
                            socioRevenue, sponsorRevenue, ticketRevenue, totalInstallmentReceived
                        ),
                        amount = totalWeeklyIncome + totalInstallmentReceived,
                        isIncome = true
                    )
                )
            }

            if (totalExpenses > 0) {
                repository.saveTransaction(
                    TransactionRecord(
                        week = save.currentWeek,
                        season = save.currentSeason,
                        type = "DESPESA_SEMANAL",
                        description = "Despesas (Salários: R$ %,d, Juros: R$ %,d, Estádio/Base: R$ %,d, Parcelas Pagas: R$ %,d)".format(
                            playerSalaries, loanInterest, maintenanceCost + academyCost, totalInstallmentPaid
                        ),
                        amount = totalExpenses,
                        isIncome = false
                    )
                )
            }

            updatedSave
        }
    }


    /**
     * Solicita um empréstimo bancário.
     */
    suspend fun requestLoan(save: GameSave, amount: Long): FinanceResult {
        if (amount <= 0) return FinanceResult.Error("Valor de empréstimo inválido.")
        val maxLoan = 50000000L // R$ 50M
        if (save.loanAmount + amount > maxLoan) {
            return FinanceResult.Error("O limite total de empréstimo bancário é de R$ %,d.".format(maxLoan))
        }

        val updatedSave = save.copy(
            bankBalance = save.bankBalance + amount,
            loanAmount = save.loanAmount + amount
        )
        repository.saveGameSave(updatedSave)
        repository.saveTransaction(
            TransactionRecord(
                week = save.currentWeek,
                season = save.currentSeason,
                type = "EMPRESTIMO",
                description = "Empréstimo Bancário Contratado",
                amount = amount,
                isIncome = true
            )
        )

        return FinanceResult.Success(updatedSave, "Empréstimo de R$ %,d concedido com sucesso!".format(amount))
    }

    /**
     * Quita um valor do empréstimo bancário.
     */
    suspend fun repayLoan(save: GameSave, amount: Long): FinanceResult {
        if (amount <= 0) return FinanceResult.Error("Valor inválido para quitação.")
        if (save.loanAmount <= 0L) return FinanceResult.Error("Você não possui empréstimos ativos.")
        
        val actualPay = minOf(amount, save.loanAmount)
        if (save.bankBalance < actualPay) {
            return FinanceResult.Error("Saldo bancário insuficiente para quitar este valor.")
        }

        val updatedSave = save.copy(
            bankBalance = save.bankBalance - actualPay,
            loanAmount = save.loanAmount - actualPay
        )
        repository.saveGameSave(updatedSave)
        repository.saveTransaction(
            TransactionRecord(
                week = save.currentWeek,
                season = save.currentSeason,
                type = "PAGAMENTO_EMPRESTIMO",
                description = "Amortização de Empréstimo",
                amount = actualPay,
                isIncome = false
            )
        )

        return FinanceResult.Success(updatedSave, "Quitação de R$ %,d realizada com sucesso!".format(actualPay))
    }

    /**
     * Expande a capacidade do estádio.
     */
    suspend fun upgradeStadium(save: GameSave, seatsToAdd: Int): FinanceResult {
        if (seatsToAdd <= 0) return FinanceResult.Error("Quantidade de assentos inválida.")
        val costPerSeat = 1200L
        val totalCost = seatsToAdd * costPerSeat

        if (save.bankBalance < totalCost) {
            return FinanceResult.Error("Saldo insuficiente para expandir o estádio. Custo: R$ %,d.".format(totalCost))
        }

        val newCapacity = save.stadiumCapacity + seatsToAdd
        val updatedSave = save.copy(
            stadiumCapacity = newCapacity,
            bankBalance = save.bankBalance - totalCost
        )
        repository.saveGameSave(updatedSave)
        repository.saveTransaction(
            TransactionRecord(
                week = save.currentWeek,
                season = save.currentSeason,
                type = "EXPANSAO_ESTADIO",
                description = "Expansão do Estádio (+%d lugares)".format(seatsToAdd),
                amount = totalCost,
                isIncome = false
            )
        )

        return FinanceResult.Success(updatedSave, "Estádio expandido para %,d lugares com sucesso!".format(newCapacity))
    }

    /**
     * Premiação por término de competição (Série A, Copa do Brasil, Libertadores, Super Mundial)
     */
    suspend fun awardCompetitionPrizeMoney(
        save: GameSave,
        competitionName: String,
        position: Int
    ): GameSave = repository.withTransaction {
        val prizeAmount = when {
            competitionName.contains("Série A") || competitionName.contains("Brasileiro") -> when (position) {
                1 -> 45_000_000L
                2 -> 30_000_000L
                3 -> 25_000_000L
                4 -> 20_000_000L
                else -> 10_000_000L
            }
            competitionName.contains("Copa do Brasil") -> when (position) {
                1 -> 70_000_000L
                2 -> 30_000_000L
                else -> 15_000_000L
            }
            competitionName.contains("Libertadores") -> when (position) {
                1 -> 100_000_000L
                2 -> 40_000_000L
                else -> 20_000_000L
            }
            competitionName.contains("Mundial") -> when (position) {
                1 -> 150_000_000L
                2 -> 70_000_000L
                else -> 30_000_000L
            }
            else -> 10_000_000L
        }

        val newSocios = (save.socioTorcedoresCount + (if (position == 1) 1500 else 500)).coerceAtMost(100_000)
        val newBalance = save.bankBalance + prizeAmount
        val updatedSave = save.copy(
            bankBalance = newBalance,
            socioTorcedoresCount = newSocios
        )

        repository.saveGameSave(updatedSave)
        repository.saveTransaction(
            TransactionRecord(
                week = save.currentWeek,
                season = save.currentSeason,
                type = "PREMIACAO",
                description = "Premiação $competitionName (Posição: ${position}º)",
                amount = prizeAmount,
                isIncome = true
            )
        )

        updatedSave
    }
}
