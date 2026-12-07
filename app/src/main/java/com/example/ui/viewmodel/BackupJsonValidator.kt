package com.example.ui.viewmodel

import com.google.gson.Gson
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.stream.JsonReader
import com.google.gson.stream.JsonToken
import java.io.StringReader

/** Validate the serialized envelope before Gson can supply defaults for missing fields. */
internal object BackupJsonValidator {
    private val collections = listOf(
        "teams", "players", "fixtures", "records", "transactions", "installments",
        "loans", "legends", "offers", "orders", "historicoEvolucao"
    )

    fun parse(json: String): JsonObject {
        val root = JsonReader(StringReader(json)).use { reader ->
            reader.isLenient = false
            val value = Gson().getAdapter(JsonElement::class.java).read(reader)
            require(reader.peek() == JsonToken.END_DOCUMENT) { "Conteúdo extra no backup." }
            require(value != null && value.isJsonObject) { "Backup deve ser um objeto JSON." }
            value.asJsonObject
        }
        // Historical versioned exporters (since 550526c) always emitted these collections.
        // Unversioned legacy exports need a separate, verified conversion path.
        for (key in listOf("backupVersion", "databaseVersion")) {
            val value = root.get(key)
            require(value != null && value.isJsonPrimitive && value.asJsonPrimitive.isNumber &&
                value.asString.toIntOrNull() != null) { "Versão ausente ou inválida: $key" }
        }
        require(root.get("save")?.isJsonObject == true) { "Save ausente ou inválido." }
        for (key in collections) {
            val value = root.get(key)
            require(value != null && value.isJsonArray) { "Coleção ausente ou inválida: $key" }
            require(value.asJsonArray.all { it.isJsonObject }) { "Registro inválido: $key" }
        }
        return root
    }
}
