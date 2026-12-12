package com.example.ui.viewmodel

import androidx.lifecycle.viewModelScope
import com.example.data.*
import com.example.usecase.ProcessTransfersUseCase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

fun GameViewModel.acceptCoachOffer(offer: CoachOffer) {
    viewModelScope.launch(Dispatchers.IO) {
        val save = repo.getGameSave() ?: return@launch
        val updatedSave = save.copy(
            playerTeamId = offer.teamId,
                    )
        repo.saveGameSave(updatedSave)
        repo.deleteOffers()
        _selectedTeamId.value = offer.teamId
    }
}

fun GameViewModel.getDynamicPlayerPrice(player: Player): Long {
    val base = player.force * 150_000L + player.potential * 100_000L
    val ageFactor = when {
        player.age < 21 -> 1.5
        player.age < 28 -> 1.2
        player.age < 32 -> 0.9
        else -> 0.6
    }
    return (base * ageFactor).toLong().coerceAtLeast(100_000L)
}

fun GameViewModel.declineIncomingOffer(offer: IncomingOffer) {
    viewModelScope.launch(Dispatchers.IO) {
        _incomingOffers.update { list -> list.filterNot { it.id == offer.id } }
        _toastMessage.emit("Oferta por ${offer.player.name} recusada.")
    }
}

fun GameViewModel.acceptIncomingOffer(offer: IncomingOffer) {
    viewModelScope.launch(Dispatchers.IO) {
        val save = repo.getGameSave() ?: return@launch
        val result = processTransfersUseCase.acceptIncomingOffer(save, offer)
        if (result is com.example.usecase.ProcessTransfersUseCase.TransferResult.Success) {
            _incomingOffers.update { list -> list.filterNot { it.id == offer.id } }
            _toastMessage.emit(result.message)
        } else if (result is com.example.usecase.ProcessTransfersUseCase.TransferResult.Error) {
            _toastMessage.emit(result.reason)
        }
    }
}

fun GameViewModel.submitPurchaseOffer(
    player: Player,
    offeredPrice: Long,
    paymentType: String,
    hasGoalBonus: Boolean = false,
    hasSolidarity: Boolean = false,
    onResult: (GameViewModel.IAOfferResult) -> Unit
) {
    val playerPrice = getDynamicPlayerPrice(player)
    when {
        hasGoalBonus || hasSolidarity -> onResult(GameViewModel.IAOfferResult(
            "declined", 0L, "As cláusulas adicionais ainda não podem ser aplicadas à contratação."
        ))
        offeredPrice < playerPrice * 0.8 -> onResult(GameViewModel.IAOfferResult(
            "declined", 0L, "Oferta muito baixa recusada pela diretoria."
        ))
        offeredPrice < playerPrice -> {
            val counter = (playerPrice * 1.05).toLong()
            onResult(GameViewModel.IAOfferResult("counter", counter, "O clube fez uma contraproposta de R$ $counter."))
        }
        else -> buyPlayerAdvanced(player, offeredPrice, paymentType, onResult = onResult)
    }
}

fun GameViewModel.buyPlayerAdvanced(
    player: Player,
    price: Long,
    paymentType: String,
    onResult: (GameViewModel.IAOfferResult) -> Unit
) {
    val repository = getActiveRepository()
    if (repository == null) {
        onResult(GameViewModel.IAOfferResult("declined", 0L, "Carreira indisponível."))
        return
    }
    viewModelScope.launch(dispatchers.io) {
        val result = try {
            val save = repository.getGameSave()
            if (save == null) {
                ProcessTransfersUseCase.TransferResult.Error("Carreira indisponível.")
            } else {
                val payments = if (paymentType == "PARCELADO") ProcessTransfersUseCase.INSTALLMENT_COUNT else 1
                ProcessTransfersUseCase(repository).buyPlayerAdvanced(save, player, price, payments)
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            android.util.Log.e("GameViewModel", "Erro ao gravar contratação", failure)
            ProcessTransfersUseCase.TransferResult.Error("Não foi possível gravar a contratação.")
        }
        val response = when (result) {
            is ProcessTransfersUseCase.TransferResult.Error -> GameViewModel.IAOfferResult("declined", 0L, result.reason)
            is ProcessTransfersUseCase.TransferResult.Success -> GameViewModel.IAOfferResult("accepted", 0L, result.message)
        }
        withContext(dispatchers.main) { onResult(response) }
    }
}

fun GameViewModel.renewContract(player: Player, durationWeeks: Int = 52) {
    viewModelScope.launch(Dispatchers.IO) {
        val repository = getActiveRepository() ?: return@launch
        val save = repository.getGameSave() ?: return@launch
        if (durationWeeks <= 0) {
            _toastMessage.emit("Duração da renovação inválida!")
            return@launch
        }
        repository.withTransaction {
            val freshPlayer = repository.getPlayer(player.id)
            if (freshPlayer == null) {
                _toastMessage.emit("Jogador não encontrado no banco de dados!")
                return@withTransaction
            }
            if (freshPlayer.teamId != save.playerTeamId && freshPlayer.originalTeamId != save.playerTeamId) {
                _toastMessage.emit("O jogador não pertence ao seu clube!")
                return@withTransaction
            }
            if (freshPlayer.teamId == 0L && !freshPlayer.isOnLoan) {
                _toastMessage.emit("Agentes livres não podem ter contratos renovados!")
                return@withTransaction
            }
            val newDuration = freshPlayer.contractDurationWeeks + durationWeeks
            val newSalary = (freshPlayer.salary * 1.1).toLong().coerceAtLeast(3000L)
            val updatedPlayer = freshPlayer.copy(
                contractDurationWeeks = newDuration,
                salary = newSalary
            )
            repository.updatePlayer(updatedPlayer)
            _toastMessage.emit("Contrato de ${freshPlayer.name} renovado por mais $durationWeeks semanas!")
        }
    }
}

fun GameViewModel.sellPlayer(
    player: Player,
    price: Long = 0L,
    paymentType: String = "VISTA"
) {
    viewModelScope.launch(Dispatchers.IO) {
        val save = repo.getGameSave() ?: return@launch
        val salePrice = if (price > 0L) price else getDynamicPlayerPrice(player)
        val result = if (paymentType == "PARCELADO") {
            val otherTeams = repo.getAllTeams().filter { it.id != save.playerTeamId }
            val buyer = otherTeams.shuffled().find { repo.getPlayerCountByTeam(it.id) < 30 }
            if (buyer != null) {
                processTransfersUseCase.executeInstallmentSale(
                    save = save,
                    buyerTeamId = buyer.id,
                    player = player,
                    offerPrice = salePrice,
                    installments = com.example.usecase.ProcessTransfersUseCase.INSTALLMENT_COUNT
                )
            } else {
                com.example.usecase.ProcessTransfersUseCase.TransferResult.Error("Não houve clubes interessados no momento para compra parcelada.")
            }
        } else {
            processTransfersUseCase.sellPlayer(save, player, salePrice)
        }
        val msg = when (result) {
            is com.example.usecase.ProcessTransfersUseCase.TransferResult.Success -> result.message
            is com.example.usecase.ProcessTransfersUseCase.TransferResult.Error -> result.reason
        }
        _toastMessage.emit(msg)
    }
}

fun GameViewModel.promoteYouthAcademy(expected: GameSave) {
    runAcademyAction { repository -> youthAcademyUseCase.revealProspect(repository, expected) }
}

fun GameViewModel.parseProspects(raw: String): List<GameViewModel.AcademyProspect> =
    runCatching { youthAcademyUseCase.parseProspects(raw) }.getOrDefault(emptyList())

fun GameViewModel.upgradeAcademyLevel() {
    val repository = getActiveRepository() ?: return
    viewModelScope.launch(dispatchers.io) {
        val save = repository.getGameSave() ?: return@launch
        when (val result = com.example.usecase.FinanceUseCase(repository).upgradeAcademy(save)) {
            is com.example.usecase.FinanceUseCase.FinanceResult.Success -> _toastMessage.emit(result.message)
            is com.example.usecase.FinanceUseCase.FinanceResult.Error -> _toastMessage.emit(result.reason)
        }
    }
}

fun GameViewModel.adjustAcademyInvestment(amount: Long) {
    viewModelScope.launch(Dispatchers.IO) {
        val save = repo.getGameSave() ?: return@launch
        val updated = save.copy(academyWeeklyInvestment = amount)
        repo.saveGameSave(updated)
    }
}

internal fun GameViewModel.updateAcademyProspect(
    expected: GameSave, prospect: GameViewModel.AcademyProspect, promote: Boolean
) {
    runAcademyAction { repository -> youthAcademyUseCase.updateProspect(repository, expected, prospect, promote) }
}

private fun GameViewModel.runAcademyAction(action: suspend (GameRepository) -> String) {
    val repository = getActiveRepository() ?: return
    viewModelScope.launch(dispatchers.io) {
        val message = try {
            action(repository)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            android.util.Log.e("GameViewModel", "Erro ao alterar promessas da base", failure)
            "Não foi possível alterar a base. Tente novamente."
        }
        _toastMessage.emit(message)
    }
}
