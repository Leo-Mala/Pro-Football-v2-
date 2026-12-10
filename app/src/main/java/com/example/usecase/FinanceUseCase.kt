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
        const val CANONICAL_SEASON_WEEKS = 40
        const val BANK_LOAN_WEEKLY_INTEREST_RATE = 0.002
        private const val DEBT_LIMIT = -1_000_000_000L

        internal fun academyUpgradeCost(level: Int): Long = (level.toLong() + 1) * 500_000L

        internal fun estimateHomeAttendance(save: GameSave): Int {
            val capacity = save.stadiumCapacity.coerceAtLeast(0)
            val baseAttendanceRate = 0.4 + (save.coachReputation / 200.0)
            val priceFactor = (1.5 - ((save.ticketPrice - 30.0) * 0.012)).coerceIn(0.35, 1.5)
            return (capacity * baseAttendanceRate * priceFactor).toInt()
                .coerceIn(minOf(1000, capacity), capacity)
        }

        fun calcNextDueDate(currentSeason: Int, currentWeek: Int, deltaWeeks: Int = 1): Pair<Int, Int> {
            var w = currentWeek + deltaWeeks
            var s = currentSeason
            while (w > CANONICAL_SEASON_WEEKS) {
                w -= CANONICAL_SEASON_WEEKS
                s += 1
            }
            return Pair(s, w)
        }
    }

    sealed class FinanceResult {
        data class Success(val updatedSave: GameSave, val message: String) : FinanceResult()
        data class Error(val reason: String) : FinanceResult()
    }

    internal suspend fun hireStaff(save: GameSave, staffType: String, cost: Long): FinanceResult =
        repository.withTransaction {
            if (cost < 0) return@withTransaction FinanceResult.Error("Custo de staff inválido.")
            val current = repository.getGameSave() ?: return@withTransaction FinanceResult.Error("Carreira indisponível.")
            if (current.playerTeamId != save.playerTeamId) {
                return@withTransaction FinanceResult.Error("O clube da carreira mudou.")
            }
            val withStaff = when (staffType.uppercase()) {
                "COACH", "MEDICO", "DOCTOR" -> {
                    if (current.hasHiredCoach) return@withTransaction FinanceResult.Error("O clube já contratou esse profissional.")
                    current.copy(hasHiredCoach = true)
                }
                "PREPARADOR", "PHYSICAL", "PHYSIO" -> {
                    if (current.hasHiredPhysio) return@withTransaction FinanceResult.Error("O clube já contratou esse profissional.")
                    current.copy(hasHiredPhysio = true)
                }
                else -> return@withTransaction FinanceResult.Error("Profissional inválido.")
            }
            if (current.bankBalance < cost) return@withTransaction FinanceResult.Error("Saldo insuficiente.")
            val updated = withStaff.copy(bankBalance = current.bankBalance - cost)
            saveClubExpense(updated, cost, "CONTRATACAO_STAFF", "Contratação de staff")
            FinanceResult.Success(updated, "Profissional contratado.")
        }

    internal suspend fun upgradeAcademy(save: GameSave): FinanceResult = repository.withTransaction {
        val current = repository.getGameSave() ?: return@withTransaction FinanceResult.Error("Carreira indisponível.")
        if (current.playerTeamId != save.playerTeamId) return@withTransaction FinanceResult.Error("O clube da carreira mudou.")
        if (current.academyLevel !in 1 until Int.MAX_VALUE) {
            return@withTransaction FinanceResult.Error("Nível da base inválido.")
        }
        val newLevel = current.academyLevel + 1
        val cost = academyUpgradeCost(current.academyLevel)
        if (current.bankBalance < cost) return@withTransaction FinanceResult.Error("Saldo insuficiente.")
        val updated = current.copy(academyLevel = newLevel, bankBalance = current.bankBalance - cost)
        saveClubExpense(updated, cost, "MELHORIA_BASE", "Melhoria da base para o nível $newLevel")
        FinanceResult.Success(updated, "Base atualizada para o nível $newLevel.")
    }

    private suspend fun saveClubExpense(save: GameSave, cost: Long, type: String, description: String) {
        repository.saveGameSave(save)
        if (cost > 0) {
            repository.saveTransaction(TransactionRecord(
                week = save.currentWeek, season = save.currentSeason, type = type,
                description = description, amount = cost, isIncome = false
            ))
        }
    }

    /**
     * Processa a renda semanal de bilheteria, sócios-torcedores e patrocinadores,
     * bem como folha salarial, academia, parcelas e empréstimos.
     */
    suspend fun processWeeklyFinances(
        save: GameSave,
        isHomeMatch: Boolean,
        userPlayers: List<com.example.data.Player> = emptyList()
    ): GameSave = repository.withTransaction {
        val currentSave = repository.getGameSave() ?: save

        val effectiveSocios = currentSave.socioTorcedoresCount.toLong().coerceAtLeast(currentSave.coachReputation * 150L)
        val socioRevenue = (effectiveSocios * 30.0).toLong()
        
        // Sponsor processing
        var sponsorName = currentSave.sponsorName
        var sponsorWeekly = currentSave.sponsorWeekly
        var sponsorWeeksRemaining = currentSave.sponsorWeeksRemaining
        val sponsorRevenue: Long
        
        if (sponsorWeeksRemaining > 0) {
            sponsorRevenue = sponsorWeekly
            sponsorWeeksRemaining--
            if (sponsorWeeksRemaining == 0) {
                sponsorName = "Nenhum"
                sponsorWeekly = 0L
            }
        } else {
            sponsorRevenue = (300000.0 + (currentSave.coachReputation * 15000.0)).toLong()
        }
        
        val ticketRevenue = if (isHomeMatch) {
            (estimateHomeAttendance(currentSave) * currentSave.ticketPrice).toLong()
        } else {
            0L
        }

        val totalWeeklyIncome = Math.addExact(Math.addExact(socioRevenue, sponsorRevenue), ticketRevenue)
        
        // Folha salarial semanal dos jogadores
        val roster = if (userPlayers.isNotEmpty()) userPlayers else repository.getPlayersByTeam(currentSave.playerTeamId)
        val playerSalaries = roster.fold(0L) { total, player -> Math.addExact(total, player.salary) }.coerceAtLeast(30000L)

        // Pagamento de juros de empréstimo (0.2% semanal do valor devido)
        val loanInterest = if (currentSave.loanAmount > 0L) (currentSave.loanAmount * BANK_LOAN_WEEKLY_INTEREST_RATE).toLong() else 0L

        // Manutenção de estádio
        val maintenanceCost = (currentSave.stadiumCapacity * 2L)

        // Investimento em academia de base
        val academyCost = currentSave.academyWeeklyInvestment.coerceAtLeast(0L)

        // Processar parcelas ativas de transferências do time do jogador que VENCEM na semana atual
        var totalInstallmentPaid = 0L
        var totalInstallmentReceived = 0L
        val activeInstallments = repository.getActiveInstallmentsForWeek(currentSave.currentSeason, currentSave.currentWeek)
        val updatedInstallments = mutableListOf<com.example.data.TransferInstallment>()

        for (inst in activeInstallments) {
            var updated = inst
            val rem = inst.remainingInstallments - 1
            val (nextSeason, nextWeek) = calcNextDueDate(currentSave.currentSeason, currentSave.currentWeek, 1)
            val newStatus = if (rem <= 0) "COMPLETED" else "ACTIVE"

            if (inst.buyerTeamId == currentSave.playerTeamId) {
                totalInstallmentPaid = Math.addExact(totalInstallmentPaid, inst.installmentAmount)
                updated = inst.copy(
                    remainingInstallments = rem,
                    nextDueWeek = nextWeek,
                    season = nextSeason,
                    status = newStatus
                )
                updatedInstallments.add(updated)
            } else if (inst.sellerTeamId == currentSave.playerTeamId) {
                totalInstallmentReceived = Math.addExact(totalInstallmentReceived, inst.installmentAmount)
                updated = inst.copy(
                    remainingInstallments = rem,
                    nextDueWeek = nextWeek,
                    season = nextSeason,
                    status = newStatus
                )
                updatedInstallments.add(updated)
            }
        }

        // Processar empréstimos de jogadores ativos
        var loanFeesPaid = 0L
        val activeLoans = repository.getActiveLoans()
        val updatedLoans = mutableListOf<com.example.data.PlayerLoan>()

        val loanPlayersById = repository.getPlayersByIds(activeLoans.map { it.playerId }.distinct()).associateBy { it.id }
        for (loan in activeLoans) {
            val player = loanPlayersById[loan.playerId]
            if (player == null) {
                updatedLoans.add(loan.copy(remainingWeeks = 0, status = "COMPLETED"))
                continue
            }
            if (loan.borrowerTeamId == currentSave.playerTeamId) {
                loanFeesPaid = Math.addExact(loanFeesPaid, loan.weeklyFee)
            }
            val rem = loan.remainingWeeks - 1
            val newStatus = if (rem <= 0) "COMPLETED" else "ACTIVE"
            val updated = loan.copy(remainingWeeks = rem, status = newStatus)
            updatedLoans.add(updated)

            if (rem <= 0) {
                val hasExpiredContract = player.contractDurationWeeks <= 0
                if (hasExpiredContract) {
                    // Contrato expirou durante o empréstimo: torna-se Agente Livre (teamId = 0L)
                    repository.updatePlayer(
                        player.copy(
                            teamId = 0L,
                            originalTeamId = 0L,
                            isOnLoan = false,
                            loanWeeksRemaining = 0,
                            isStarter = false,
                            salary = 0L
                        )
                    )
                } else {
                    // Contrato ainda ativo: devolve ao clube proprietário original
                    val ownerTeamId = if (player.originalTeamId != 0L) player.originalTeamId else loan.ownerTeamId
                    repository.updatePlayer(
                        player.copy(
                            teamId = ownerTeamId,
                            isOnLoan = false,
                            loanWeeksRemaining = 0,
                            isStarter = false
                        )
                    )
                }
            } else {
                repository.updatePlayer(
                    player.copy(
                        isOnLoan = true,
                        loanWeeksRemaining = rem
                    )
                )
            }
        }

        val infrastructureCost = Math.addExact(maintenanceCost, academyCost)
        val totalExpenses = listOf(playerSalaries, loanInterest, infrastructureCost, totalInstallmentPaid, loanFeesPaid)
            .fold(0L, Math::addExact)
        val totalIncome = Math.addExact(totalWeeklyIncome, totalInstallmentReceived)
        val netWeeklyBalance = Math.subtractExact(totalIncome, totalExpenses)
        val projectedBalance = Math.addExact(currentSave.bankBalance, netWeeklyBalance)
        val newBankBalance = projectedBalance.coerceAtLeast(DEBT_LIMIT)

        val updatedSave = currentSave.copy(
            bankBalance = newBankBalance,
            sponsorName = sponsorName,
            sponsorWeekly = sponsorWeekly,
            sponsorWeeksRemaining = sponsorWeeksRemaining
        )

        repository.saveGameSave(updatedSave)

        for (inst in updatedInstallments) {
            repository.updateInstallment(inst)
        }
        for (loan in updatedLoans) {
            repository.updateLoan(loan)
        }

        if (totalIncome > 0) {
            repository.saveTransaction(
                TransactionRecord(
                    week = currentSave.currentWeek,
                    season = currentSave.currentSeason,
                    type = "RECEITA_SEMANAL",
                    description = "Receita Semanal (Sócios: R$ %,d, Patrocínio: R$ %,d, Bilheteria: R$ %,d, Parcelas Rec: R$ %,d)".format(
                        socioRevenue, sponsorRevenue, ticketRevenue, totalInstallmentReceived
                    ),
                    amount = totalIncome,
                    isIncome = true
                )
            )
        }

        if (totalExpenses > 0) {
            repository.saveTransaction(
                TransactionRecord(
                    week = currentSave.currentWeek,
                    season = currentSave.currentSeason,
                    type = "DESPESA_SEMANAL",
                    description = "Despesas (Salários: R$ %,d, Juros: R$ %,d, Estádio/Base: R$ %,d, Parcelas Pagas: R$ %,d)".format(
                        playerSalaries, loanInterest, infrastructureCost, totalInstallmentPaid
                    ),
                    amount = totalExpenses,
                    isIncome = false
                )
            )
        }

        if (newBankBalance != projectedBalance) {
            repository.saveTransaction(
                TransactionRecord(
                    week = currentSave.currentWeek,
                    season = currentSave.currentSeason,
                    type = "AJUSTE_LIMITE_DIVIDA",
                    description = "Ajuste para o limite de endividamento",
                    amount = Math.subtractExact(newBankBalance, projectedBalance),
                    isIncome = true
                )
            )
        }

        updatedSave
    }


    /**
     * Solicita um empréstimo bancário.
     */
    suspend fun requestLoan(save: GameSave, amount: Long): FinanceResult = repository.withTransaction {
        val currentSave = repository.getGameSave() ?: save
        if (amount <= 0) return@withTransaction FinanceResult.Error("Valor de empréstimo inválido.")

        val team = repository.getTeam(currentSave.playerTeamId)
        val maxLoanByDiv = when (team?.division) {
            1 -> 50_000_000L
            2 -> 25_000_000L
            3 -> 10_000_000L
            else -> 5_000_000L
        }

        if (currentSave.loanAmount < 0L || currentSave.loanAmount > maxLoanByDiv || amount > maxLoanByDiv - currentSave.loanAmount) {
            return@withTransaction FinanceResult.Error("O limite total de empréstimo bancário para a sua divisão é de R$ %,d.".format(maxLoanByDiv))
        }

        if (currentSave.bankBalance > Long.MAX_VALUE - amount) {
            return@withTransaction FinanceResult.Error("O saldo resultante excede o limite permitido.")
        }
        val updatedSave = currentSave.copy(
            bankBalance = currentSave.bankBalance + amount,
            loanAmount = currentSave.loanAmount + amount
        )
        repository.saveGameSave(updatedSave)
        repository.saveTransaction(
            TransactionRecord(
                week = currentSave.currentWeek,
                season = currentSave.currentSeason,
                type = "EMPRESTIMO",
                description = "Empréstimo Bancário Contratado",
                amount = amount,
                isIncome = true
            )
        )

        FinanceResult.Success(updatedSave, "Empréstimo de R$ %,d concedido com sucesso!".format(amount))
    }

    /**
     * Quita um valor do empréstimo bancário.
     */
    suspend fun repayLoan(save: GameSave, amount: Long): FinanceResult = repository.withTransaction {
        val currentSave = repository.getGameSave() ?: save
        if (amount <= 0) return@withTransaction FinanceResult.Error("Valor inválido para quitação.")
        if (currentSave.loanAmount <= 0L) return@withTransaction FinanceResult.Error("Você não possui empréstimos ativos.")

        val actualPay = minOf(amount, currentSave.loanAmount)
        if (currentSave.bankBalance < actualPay) {
            return@withTransaction FinanceResult.Error("Saldo bancário insuficiente para quitar este valor.")
        }

        val updatedSave = currentSave.copy(
            bankBalance = currentSave.bankBalance - actualPay,
            loanAmount = currentSave.loanAmount - actualPay
        )
        repository.saveGameSave(updatedSave)
        repository.saveTransaction(
            TransactionRecord(
                week = currentSave.currentWeek,
                season = currentSave.currentSeason,
                type = "PAGAMENTO_EMPRESTIMO",
                description = "Amortização de Empréstimo Bancário",
                amount = actualPay,
                isIncome = false
            )
        )

        FinanceResult.Success(updatedSave, "Quitação de R$ %,d realizada com sucesso!".format(actualPay))
    }

    /**
     * Expande a capacidade do estádio.
     */
    suspend fun upgradeStadium(save: GameSave, seatsToAdd: Int): FinanceResult = repository.withTransaction {
        val currentSave = repository.getGameSave() ?: save
        if (seatsToAdd <= 0) return@withTransaction FinanceResult.Error("Quantidade de assentos inválida.")
        val costPerSeat = 1200L
        val totalCost = seatsToAdd * costPerSeat

        if (currentSave.bankBalance < totalCost) {
            return@withTransaction FinanceResult.Error("Saldo insuficiente para expandir o estádio. Custo: R$ %,d.".format(totalCost))
        }

        if (currentSave.stadiumCapacity > Int.MAX_VALUE - seatsToAdd) {
            return@withTransaction FinanceResult.Error("Capacidade do estádio excede o limite permitido.")
        }
        val newCapacity = currentSave.stadiumCapacity + seatsToAdd
        val updatedSave = currentSave.copy(
            stadiumCapacity = newCapacity,
            bankBalance = currentSave.bankBalance - totalCost
        )
        repository.saveGameSave(updatedSave)
        repository.saveTransaction(
            TransactionRecord(
                week = currentSave.currentWeek,
                season = currentSave.currentSeason,
                type = "EXPANSAO_ESTADIO",
                description = "Expansão do Estádio (+%d lugares)".format(seatsToAdd),
                amount = totalCost,
                isIncome = false
            )
        )

        FinanceResult.Success(updatedSave, "Estádio expandido para %,d lugares com sucesso!".format(newCapacity))
    }

    /**
     * Premiação por término de competição (Série A, Copa do Brasil, Libertadores, Super Mundial)
     */
    suspend fun awardCompetitionPrizeMoney(
        save: GameSave,
        competitionName: String,
        position: Int
    ): GameSave = repository.withTransaction {
        val currentSave = repository.getGameSave() ?: save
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

        val newSocios = (currentSave.socioTorcedoresCount + (if (position == 1) 1500 else 500)).coerceAtMost(100_000)
        val newBalance = Math.addExact(currentSave.bankBalance, prizeAmount)
        val updatedSave = currentSave.copy(
            bankBalance = newBalance,
            socioTorcedoresCount = newSocios
        )

        repository.saveGameSave(updatedSave)
        repository.saveTransaction(
            TransactionRecord(
                week = currentSave.currentWeek,
                season = currentSave.currentSeason,
                type = "PREMIACAO",
                description = "Premiação $competitionName (Posição: ${position}º)",
                amount = prizeAmount,
                isIncome = true
            )
        )

        updatedSave
    }

    /**
     * Ajusta o valor do ingresso dos jogos em casa.
     */
    suspend fun setTicketPrice(save: GameSave, price: Double): FinanceResult = repository.withTransaction {
        val currentSave = repository.getGameSave() ?: save
        if (!price.isFinite()) return@withTransaction FinanceResult.Error("Preço de ingresso inválido.")
        val clampedPrice = price.coerceIn(10.0, 300.0)
        val updatedSave = currentSave.copy(ticketPrice = clampedPrice)
        repository.saveGameSave(updatedSave)
        FinanceResult.Success(updatedSave, "Preço do ingresso atualizado para R$ %.2f".format(clampedPrice))
    }

    /**
     * Assina contrato de patrocínio com bônus de entrada e pagamento semanal.
     */
    suspend fun signSponsorshipContract(
        save: GameSave,
        sponsorName: String,
        weeklyPayment: Long,
        durationWeeks: Int,
        upFrontBonus: Long = 0L
    ): FinanceResult = repository.withTransaction {
        val currentSave = repository.getGameSave() ?: save
        if (sponsorName.isBlank()) return@withTransaction FinanceResult.Error("Nome do patrocinador inválido.")
        if (weeklyPayment <= 0L) return@withTransaction FinanceResult.Error("Valor semanal inválido.")
        if (durationWeeks <= 0) return@withTransaction FinanceResult.Error("Duração de contrato inválida.")

        if (upFrontBonus < 0L || currentSave.bankBalance > Long.MAX_VALUE - upFrontBonus) {
            return@withTransaction FinanceResult.Error("Bônus de patrocínio inválido.")
        }
        val newBalance = currentSave.bankBalance + upFrontBonus
        val updatedSave = currentSave.copy(
            bankBalance = newBalance,
            sponsorName = sponsorName,
            sponsorWeekly = weeklyPayment,
            sponsorWeeksRemaining = durationWeeks
        )
        repository.saveGameSave(updatedSave)

        if (upFrontBonus > 0L) {
            repository.saveTransaction(
                TransactionRecord(
                    week = currentSave.currentWeek,
                    season = currentSave.currentSeason,
                    type = "PATROCINIO_BONUS",
                    description = "Bônus Luvas de Patrocínio: $sponsorName",
                    amount = upFrontBonus,
                    isIncome = true
                )
            )
        }

        FinanceResult.Success(
            updatedSave,
            "Contrato fechado com $sponsorName! R$ %,d/semana por %d semanas.".format(weeklyPayment, durationWeeks)
        )
    }

    /**
     * Melhora o Centro de Treinamento do clube.
     */
    suspend fun upgradeTrainingCenter(save: GameSave): FinanceResult = repository.withTransaction {
        val currentSave = repository.getGameSave() ?: save
        val team = repository.getTeam(currentSave.playerTeamId)
            ?: return@withTransaction FinanceResult.Error("Time do jogador não encontrado.")

        val currentLevel = team.trainingCenterLevel
        if (currentLevel >= 5) {
            return@withTransaction FinanceResult.Error("Centro de Treinamento já está no nível máximo (Nível 5).")
        }

        val cost = currentLevel * 5_000_000L
        if (currentSave.bankBalance < cost) {
            return@withTransaction FinanceResult.Error("Saldo insuficiente. Custo de ampliação: R$ %,d.".format(cost))
        }

        val updatedTeam = team.copy(trainingCenterLevel = currentLevel + 1)
        repository.updateTeam(updatedTeam)

        val updatedSave = currentSave.copy(bankBalance = currentSave.bankBalance - cost)
        repository.saveGameSave(updatedSave)

        repository.saveTransaction(
            TransactionRecord(
                week = currentSave.currentWeek,
                season = currentSave.currentSeason,
                type = "MELHORIA_CT",
                description = "Ampliação do CT para Nível ${currentLevel + 1}",
                amount = cost,
                isIncome = false
            )
        )

        FinanceResult.Success(
            updatedSave,
            "Centro de Treinamento ampliado para o Nível ${currentLevel + 1}!"
        )
    }
}

