package com.example.ui.state

import androidx.compose.runtime.Immutable
import com.example.data.Fixture
import com.example.data.Player
import com.example.data.Team
import com.example.data.TransactionRecord

@Immutable
data class ImmutablePlayerList(val items: List<Player> = emptyList())

@Immutable
data class ImmutableFixtureList(val items: List<Fixture> = emptyList())

@Immutable
data class ImmutableTeamList(val items: List<Team> = emptyList())

@Immutable
data class ImmutableTransactionList(val items: List<TransactionRecord> = emptyList())

fun List<Player>.toImmutable(): ImmutablePlayerList = ImmutablePlayerList(this)
fun List<Fixture>.toImmutable(): ImmutableFixtureList = ImmutableFixtureList(this)
fun List<Team>.toImmutable(): ImmutableTeamList = ImmutableTeamList(this)
fun List<TransactionRecord>.toImmutable(): ImmutableTransactionList = ImmutableTransactionList(this)
