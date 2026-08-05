package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.example.data.AppDatabase
import com.example.data.GameRepository
import com.example.data.LeaguesRepository
import com.example.data.TheSportsDbService
import com.example.data.dataStore

class AppViewModelFactory(
    private val application: Application
) : ViewModelProvider.Factory {

    private val db by lazy { AppDatabase.getDatabase(application) }
    private val gameRepository by lazy { GameRepository(db) }
    private val apiService by lazy { TheSportsDbService.create() }
    private val leaguesRepository by lazy { LeaguesRepository(apiService, application.dataStore) }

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
                SaveManagerViewModel(gameRepository, leaguesRepository, application) as T
            }
            modelClass.isAssignableFrom(LeagueSelectionViewModel::class.java) -> {
                LeagueSelectionViewModel(leaguesRepository, application) as T
            }
            modelClass.isAssignableFrom(PlayerViewModel::class.java) -> {
                PlayerViewModel(gameRepository, application) as T
            }
            else -> throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}
