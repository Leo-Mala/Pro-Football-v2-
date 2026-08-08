package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.example.data.AppDatabase
import com.example.data.GameRepository

class AppViewModelFactory(
    private val application: Application
) : ViewModelProvider.Factory {

    private val db by lazy { AppDatabase.getDatabase(application) }
    private val gameRepository by lazy { GameRepository(db) }

    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        return when {
            modelClass.isAssignableFrom(GameViewModel::class.java) -> {
                GameViewModel(application) as T
            }
            modelClass.isAssignableFrom(MatchViewModel::class.java) -> {
                MatchViewModel(gameRepository) as T
            }
            modelClass.isAssignableFrom(TransfersViewModel::class.java) -> {
                TransfersViewModel(gameRepository) as T
            }
            modelClass.isAssignableFrom(SquadViewModel::class.java) -> {
                SquadViewModel(gameRepository) as T
            }
            modelClass.isAssignableFrom(SaveManagerViewModel::class.java) -> {
                SaveManagerViewModel(gameRepository, application) as T
            }
            modelClass.isAssignableFrom(PlayerViewModel::class.java) -> {
                PlayerViewModel(gameRepository) as T
            }
            else -> throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}
