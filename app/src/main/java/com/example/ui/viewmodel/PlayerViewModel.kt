package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.Player
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch
import javax.inject.Inject
import dagger.hilt.android.lifecycle.HiltViewModel
import com.example.data.repository.GameSaveRepository
import com.example.util.DispatcherProvider

sealed interface PlayerListUiState {
    object Loading : PlayerListUiState
    data class Success(
        val filteredPlayers: List<Player>
    ) : PlayerListUiState
    data class Error(val message: String) : PlayerListUiState
}

@HiltViewModel
class PlayerViewModel @Inject constructor(
    application: Application,
    private val saveRepository: GameSaveRepository,
    private val dispatchers: DispatcherProvider
) : AndroidViewModel(application) {

    private val activeSlotId = MutableStateFlow<String?>(null)

    fun setSlotId(slotId: String) {
        activeSlotId.value = slotId
    }

    private val _searchQuery = MutableStateFlow("")
    val searchQuery = _searchQuery.asStateFlow()

    private val _selectedPosition = MutableStateFlow<String?>(null)
    val selectedPosition = _selectedPosition.asStateFlow()

    private val _selectedTeamId = MutableStateFlow<Long?>(null)
    val selectedTeamId = _selectedTeamId.asStateFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val uiState = activeSlotId.flatMapLatest { slotId ->
        if (slotId == null) return@flatMapLatest flowOf(PlayerListUiState.Loading)
        val repository = saveRepository.getRepositoryForSlot(slotId)
        _selectedTeamId.flatMapLatest { teamId ->
            val players = if (teamId == null) repository.allPlayersFlow
                else repository.getEditorPlayersFlow(teamId, position = null, limit = -1)
            combine(players, _searchQuery, _selectedPosition) { roster, query, position ->
                val filtered = if (query.isBlank() && position == null) {
                    roster
                } else {
                    roster.filter { player ->
                        (query.isBlank() || player.name.contains(query, ignoreCase = true) ||
                            player.nationality.contains(query, ignoreCase = true)) &&
                            (position == null || player.position.equals(position, ignoreCase = true))
                    }
                }
                val state: PlayerListUiState = PlayerListUiState.Success(filtered)
                state
            }.onStart { emit(PlayerListUiState.Loading) }
        }.catch { emit(PlayerListUiState.Error(it.message ?: "Erro desconhecido ao carregar jogadores")) }
    }.flowOn(dispatchers.default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(stopTimeoutMillis = 0, replayExpirationMillis = 0), PlayerListUiState.Loading)

    fun onSearchQueryChanged(query: String) {
        _searchQuery.value = query
    }

    fun onPositionSelected(position: String?) {
        _selectedPosition.value = position
    }

    fun onTeamSelected(teamId: Long?) {
        _selectedTeamId.value = teamId
    }

    fun addPlayer(player: Player) {
        val repository = activeSlotId.value?.let(saveRepository::getRepositoryForSlot) ?: return
        viewModelScope.launch(dispatchers.io) {
            repository.savePlayers(listOf(player))
        }
    }

    fun updatePlayer(player: Player) {
        val repository = activeSlotId.value?.let(saveRepository::getRepositoryForSlot) ?: return
        viewModelScope.launch(dispatchers.io) {
            repository.updatePlayer(player)
        }
    }

    fun deletePlayer(playerId: Long) {
        val repository = activeSlotId.value?.let(saveRepository::getRepositoryForSlot) ?: return
        viewModelScope.launch(dispatchers.io) {
            repository.deletePlayer(playerId)
        }
    }
}
