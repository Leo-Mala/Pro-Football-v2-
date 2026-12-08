package com.example.ui.viewmodel

import com.example.data.SAVE_DATABASE_VERSION
import com.google.gson.JsonArray
import com.google.gson.JsonObject

internal object LegacyBackupConverter {
    private val originalCollections = listOf("teams", "players", "fixtures", "records", "transactions")
    private val collectionsWithFinances = originalCollections + listOf("installments", "loans")

    fun convert(json: String, convertedAt: Long): JsonObject {
        val root = BackupJsonValidator.parseObject(json)
        val exportedCollections = when (root.keySet()) {
            originalCollections.toSet() + "save" -> originalCollections
            collectionsWithFinances.toSet() + "save" -> collectionsWithFinances
            else -> throw IllegalArgumentException("O JSON não corresponde a um dos formatos legados documentados.")
        }
        BackupJsonValidator.validateCollections(root, exportedCollections)
        BackupRecordValidator.validate(root, exportedCollections)

        // These arrays describe the converted output. The source Room version is unknown.
        for (key in BackupJsonValidator.collections - exportedCollections.toSet()) {
            root.add(key, JsonArray())
        }
        root.addProperty("backupVersion", 1)
        root.addProperty("databaseVersion", SAVE_DATABASE_VERSION)
        root.addProperty("createdAt", convertedAt)
        return root
    }
}
