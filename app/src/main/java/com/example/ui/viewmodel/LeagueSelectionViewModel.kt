package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.League
import com.example.data.LeaguesRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class LeagueSelectionViewModel @Inject constructor(
    private val repository: LeaguesRepository,
    application: Application
) : AndroidViewModel(application) {

    private val _allLeagues = MutableStateFlow<List<League>>(emptyList())
    val allLeagues: StateFlow<List<League>> = _allLeagues.asStateFlow()

    private val _selectedLeagues = MutableStateFlow<List<String>>(emptyList())
    val selectedLeagues: StateFlow<List<String>> = _selectedLeagues.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    init {
        loadLeagues()
    }

    fun loadLeagues() {
        viewModelScope.launch {
            _isLoading.value = true
            try {
                val result = repository.fetchAllLeagues()
                _allLeagues.value = result.getOrDefault(emptyList())
                // Load previously saved selections
                _selectedLeagues.value = repository.getSelectedLeagues()
            } catch (_: Exception) {
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun toggleLeague(leagueName: String) {
        val current = _selectedLeagues.value.toMutableList()
        if (current.contains(leagueName)) {
            current.remove(leagueName)
        } else {
            current.add(leagueName)
        }
        _selectedLeagues.value = current
    }

    fun refreshTeams() {
        loadLeagues()
    }

    fun loadTeamsForLeague(leagueName: String) {
        viewModelScope.launch {
            loadLeagues()
        }
    }

    fun saveSelection() {
        viewModelScope.launch {
            repository.saveSelectedLeagues(_selectedLeagues.value)
        }
    }
}
