package com.example.ui.viewmodel

import com.example.data.AppDatabase
import com.example.data.GameRepository

data class SaveSession(
    val slotId: String,
    val dbName: String,
    val dbInstance: AppDatabase,
    val repository: GameRepository,
    val generation: Long,
    var hasSelfHealed: Boolean = false
)
