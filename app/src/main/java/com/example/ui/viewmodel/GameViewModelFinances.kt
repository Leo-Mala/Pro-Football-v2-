package com.example.ui.viewmodel

import androidx.lifecycle.viewModelScope
import com.example.data.*
import com.example.usecase.FinanceUseCase
import com.example.usecase.ScoutingUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

fun GameViewModel.hireStaff(staffType: String, cost: Long = 0L) {
    val repository = getActiveRepository() ?: return
    viewModelScope.launch(dispatchers.io) {
        val save = repository.getGameSave() ?: return@launch
        when (val result = FinanceUseCase(repository).hireStaff(save, staffType, cost)) {
            is FinanceUseCase.FinanceResult.Success -> _toastMessage.emit(result.message)
            is FinanceUseCase.FinanceResult.Error -> _toastMessage.emit(result.reason)
        }
    }
}

fun GameViewModel.scoutPlayer(player: Player, level: Int = 1) {
    val repository = getActiveRepository() ?: return
    viewModelScope.launch(dispatchers.io) {
        val save = repository.getGameSave() ?: return@launch
        when (val result = ScoutingUseCase(repository).buyGlobalScoutReveal(save, 4)) {
            is ScoutingUseCase.ScoutingResult.Success -> _toastMessage.emit(result.message)
            is ScoutingUseCase.ScoutingResult.Error -> _toastMessage.emit(result.reason)
        }
    }
}

fun GameViewModel.signSponsorContract(sponsorName: String, weeklyPayout: Long, weeks: Int, bonus: Long) {
    viewModelScope.launch(Dispatchers.IO) {
        val save = repo.getGameSave() ?: return@launch
        val result = financeUseCase.signSponsorshipContract(save, sponsorName, weeklyPayout, weeks, bonus)
        if (result is FinanceUseCase.FinanceResult.Success) {
            repo.saveGameSave(result.updatedSave)
        }
    }
}

fun GameViewModel.adjustTicketPrice(newPrice: Double) {
    viewModelScope.launch(Dispatchers.IO) {
        val save = repo.getGameSave() ?: return@launch
        val result = financeUseCase.setTicketPrice(save, newPrice)
        if (result is FinanceUseCase.FinanceResult.Success) {
            repo.saveGameSave(result.updatedSave)
        }
    }
}

fun GameViewModel.upgradeTrainingCenter() {
    viewModelScope.launch(Dispatchers.IO) {
        val save = repo.getGameSave() ?: return@launch
        val result = financeUseCase.upgradeTrainingCenter(save)
        if (result is FinanceUseCase.FinanceResult.Success) {
            repo.saveGameSave(result.updatedSave)
        }
    }
}

fun GameViewModel.expandStadium(seatsToAdd: Int) {
    viewModelScope.launch(Dispatchers.IO) {
        val save = repo.getGameSave() ?: return@launch
        val result = financeUseCase.upgradeStadium(save, seatsToAdd)
        if (result is FinanceUseCase.FinanceResult.Success) {
            repo.saveGameSave(result.updatedSave)
        }
    }
}

fun GameViewModel.takeBankLoan(amount: Long) {
    viewModelScope.launch(Dispatchers.IO) {
        val save = repo.getGameSave() ?: return@launch
        val result = financeUseCase.requestLoan(save, amount)
        if (result is FinanceUseCase.FinanceResult.Success) {
            repo.saveGameSave(result.updatedSave)
        }
    }
}

fun GameViewModel.repayBankLoan(amount: Long) {
    viewModelScope.launch(Dispatchers.IO) {
        val save = repo.getGameSave() ?: return@launch
        val result = financeUseCase.repayLoan(save, amount)
        if (result is FinanceUseCase.FinanceResult.Success) {
            repo.saveGameSave(result.updatedSave)
        }
    }
}
