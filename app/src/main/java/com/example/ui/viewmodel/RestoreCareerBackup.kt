package com.example.ui.viewmodel

import com.example.data.GameRepository
import com.example.ui.viewmodel.SaveManagerViewModel.SaveBackupData

// Recebe o conteúdo que já passou pela validação do BackupJsonValidator.
internal suspend fun restoreValidatedCareerBackup(repository: GameRepository, backup: SaveBackupData) =
    repository.withTransaction {
        check(!repository.containsCareerData()) { "O slot contém dados. Escolha um slot vazio." }

        val save = requireNotNull(backup.save)
        repository.saveGameSave(save)
        repository.saveTeams(backup.teams ?: emptyList())
        repository.savePlayers(backup.players ?: emptyList())
        repository.saveFixtures(backup.fixtures ?: emptyList())

        val recordsList = backup.records ?: emptyList()
        if (recordsList.isNotEmpty()) {
            repository.saveRecords(recordsList)
        }
        val txList = backup.transactions ?: emptyList()
        for (tx in txList) {
            repository.saveTransaction(tx)
        }
        val instList = backup.installments ?: emptyList()
        if (instList.isNotEmpty()) {
            repository.saveInstallments(instList)
        }
        val loansList = backup.loans ?: emptyList()
        if (loansList.isNotEmpty()) {
            repository.saveLoans(loansList)
        }
        val legendsList = backup.legends ?: emptyList()
        if (legendsList.isNotEmpty()) {
            repository.saveLegends(legendsList)
        }
        val offersList = backup.offers ?: emptyList()
        if (offersList.isNotEmpty()) {
            repository.saveOffers(offersList)
        }
        val ordersList = backup.orders ?: emptyList()
        for (order in ordersList) {
            repository.saveOrder(order)
        }
        val histList = backup.historicoEvolucao ?: emptyList()
        if (histList.isNotEmpty()) {
            repository.saveHistoricoEvolucaoList(histList)
        }

        val restoredSave = repository.getGameSave()
        val restoredTeam = repository.getTeam(save.playerTeamId)
        if (restoredSave == null || restoredTeam == null || !repository.hasPlayers()) {
            throw IllegalStateException("Integridade pós-restauração falhou.")
        }
    }
