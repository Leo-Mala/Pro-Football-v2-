package com.example.ui.viewmodel

import com.google.gson.Gson
import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.stream.JsonReader
import com.google.gson.stream.JsonToken
import java.io.StringReader

/** Validate the serialized envelope before Gson can supply defaults for missing fields. */
internal object BackupJsonValidator {
    val collections = listOf(
        "teams", "players", "fixtures", "records", "transactions", "installments",
        "loans", "legends", "offers", "orders", "historicoEvolucao"
    )

    fun parse(json: String): JsonObject {
        val root = parseObject(json)
        for (key in listOf("backupVersion", "databaseVersion")) {
            val value = root.get(key)
            require(value != null && value.isJsonPrimitive && value.asJsonPrimitive.isNumber &&
                value.asString.toIntOrNull() != null) { "Versão ausente ou inválida: $key" }
        }
        validateCollections(root, collections)
        return root
    }

    fun validateCollections(root: JsonObject, keys: List<String>) {
        require(root.get("save")?.isJsonObject == true) { "Save ausente ou inválido." }
        for (key in keys) {
            val value = root.get(key)
            require(value != null && value.isJsonArray) { "Coleção ausente ou inválida: $key" }
            require(value.asJsonArray.all { it.isJsonObject }) { "Registro inválido: $key" }
        }
    }

    fun parseObject(json: String): JsonObject = JsonReader(StringReader(json)).use { reader ->
        reader.isLenient = false
        val value = readValue(reader, 0)
        require(reader.peek() == JsonToken.END_DOCUMENT) { "Conteúdo extra no backup." }
        require(value.isJsonObject) { "Backup deve ser um objeto JSON." }
        value.asJsonObject
    }

    private val primitiveAdapter = Gson().getAdapter(JsonElement::class.java)

    private fun readValue(reader: JsonReader, depth: Int): JsonElement {
        require(depth <= 32) { "Estrutura do backup excede o limite de profundidade." }
        return when (reader.peek()) {
            JsonToken.BEGIN_OBJECT -> JsonObject().apply {
                reader.beginObject()
                while (reader.hasNext()) {
                    val name = reader.nextName()
                    require(!has(name)) { "Campo duplicado: ${reader.path}" }
                    add(name, readValue(reader, depth + 1))
                }
                reader.endObject()
            }
            JsonToken.BEGIN_ARRAY -> JsonArray().apply {
                reader.beginArray()
                while (reader.hasNext()) add(readValue(reader, depth + 1))
                reader.endArray()
            }
            else -> primitiveAdapter.read(reader)
        }
    }
}
