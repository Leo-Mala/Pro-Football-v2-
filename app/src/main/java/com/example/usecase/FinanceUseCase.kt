package com.example.usecase

import com.example.data.GameRepository
import com.example.data.GameSave
import com.example.data.TransactionRecord

/**
 * UseCase responsável por toda a gestão financeira do clube, incluindo empréstimos,
 * expansão de estádio, receitas de bilheteria e patrocinadores, e despesas.
 */
class FinanceUseCase(private val repository: GameRepository) {

    sealed class FinanceResult {
        data class Success(val updatedSave: GameSave, val message: String) : FinanceResult()
        data class Error(val reason: String) : FinanceResult()
    }

    /**
     * Processa a renda semanal de bilheteria, sócios-torcedores e patrocinadores.
     */
    suspend fun processWeeklyFinances(save: GameSave, isHomeMatch: Boolean): GameSave {
        val socioRevenue = (save.socioTorcedoresCount * 45.0).toLong()
        val sponsorRevenue = (300000.0 + (save.coachReputation * 15000.0)).toLong()
        
        var ticketRevenue = 0L
        if (isHomeMatch) {
            val baseAttendanceRate = 0.4 + (save.coachReputation / 200.0)
            val priceFactor = (1.5 - ((save.ticketPrice - 30.0) * 0.012)).coerceIn(0.35, 1.5)
            val estimatedAttendance = (save.stadiumCapacity * baseAttendanceRate * priceFactor).toInt()
                .coerceIn(1000, save.stadiumCapacity)
            ticketRevenue = (estimatedAttendance * save.ticketPrice).toLong()
        }

        val totalWeeklyIncome = socioRevenue + sponsorRevenue + ticketRevenue
        
        // Pagamento de juros de empréstimo (5% semanal do valor devido)
        val loanInterest = if (save.loanAmount > 0L) (save.loanAmount * 0.05).toLong() else 0L

        // Manutenção de estádio
        val maintenanceCost = (save.stadiumCapacity * 2L)

        val netWeeklyBalance = totalWeeklyIncome - (loanInterest + maintenanceCost)
        val newBankBalance = (save.bankBalance + netWeeklyBalance).coerceAtLeast(-1000000000L)

        val updatedSave = save.copy(bankBalance = newBankBalance)
        repository.saveGameSave(updatedSave)

        if (totalWeeklyIncome > 0) {
            repository.saveTransaction(
                TransactionRecord(
                    week = save.currentWeek,
                    season = save.currentSeason,
                    type = "RECEITA_SEMANAL",
                    description = "Receita Semanal (Sócios: R$ %,d, Patrocínio: R$ %,d, Bilheteria: R$ %,d)".format(socioRevenue, sponsorRevenue, ticketRevenue),
                    amount = totalWeeklyIncome,
                    isIncome = true
                )
            )
        }

        if (maintenanceCost + loanInterest > 0) {
            repository.saveTransaction(
                TransactionRecord(
                    week = save.currentWeek,
                    season = save.currentSeason,
                    type = "DESPESA_MANUTENCAO",
                    description = "Despesas (Manutenção: R$ %,d, Juros Empréstimo: R$ %,d)".format(maintenanceCost, loanInterest),
                    amount = maintenanceCost + loanInterest,
                    isIncome = false
                )
            )
        }

        return updatedSave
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
}
