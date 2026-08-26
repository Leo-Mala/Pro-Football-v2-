package com.example.ui.state

import androidx.compose.runtime.Immutable
import com.example.data.Fixture
import com.example.data.Team
import com.example.ui.viewmodel.LiveMatchEvent
import com.example.ui.viewmodel.MatchState
import com.example.ui.viewmodel.MatchStats

@Immutable
data class LiveMatchUiState(
    val matchState: MatchState = MatchState.IDLE,
    val fixture: Fixture? = null,
    val homeTeam: Team? = null,
    val awayTeam: Team? = null,
    val narration: List<LiveMatchEvent> = emptyList(),
    val stats: MatchStats = MatchStats(),
    val currentMinute: Int = 0
)
