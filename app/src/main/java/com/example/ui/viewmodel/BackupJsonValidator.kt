package com.example.ui.viewmodel

import com.example.data.SAVE_DATABASE_VERSION
import com.google.gson.Gson
import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.stream.JsonReader
import com.google.gson.stream.JsonToken
import com.google.gson.stream.JsonWriter
import java.io.InputStream
import java.io.InputStreamReader
import java.io.StringReader
import java.io.FilterReader
import java.io.Reader
import java.io.Writer
import com.example.data.GameSave
import com.example.ui.viewmodel.SaveManagerViewModel.SaveBackupData

/** Validate the serialized envelope before Gson can supply defaults for missing fields. */
internal object BackupJsonValidator {
    val collections = listOf(
        "teams", "players", "fixtures", "records", "transactions", "installments",
        "loans", "legends", "offers", "orders", "historicoEvolucao"
    )

    private val legacyKeys = setOf("save", "teams", "players", "fixtures", "records", "transactions")
    private val legacyKeysWithFinances = legacyKeys + setOf("installments", "loans")

    private val envelopeKeys = collections.toSet() +
        setOf("save", "backupVersion", "databaseVersion", "appVersion", "createdAt")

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

    fun parseForRestore(json: String): JsonObject {
        val root = parse(json)
        validateHeader(root)
        require(envelopeKeys.containsAll(root.keySet())) { "Campo desconhecido no envelope do backup." }
        BackupRecordValidator.validate(root, collections)
        return root
    }

    private fun validateHeader(root: JsonObject) {
        for (key in listOf("backupVersion", "databaseVersion")) {
            val value = root.get(key)
            require(value != null && value.isJsonPrimitive && value.asJsonPrimitive.isNumber &&
                value.asString.toIntOrNull() != null) { "Versão ausente ou inválida: $key" }
        }
        val backupVersion = root.get("backupVersion").asInt
        val databaseVersion = root.get("databaseVersion").asInt
        require(backupVersion == 1 && databaseVersion in 1..SAVE_DATABASE_VERSION) { "Versão de backup incompatível." }
        root.get("appVersion")?.let {
            require(it.isJsonPrimitive && it.asJsonPrimitive.isString) { "Versão do aplicativo inválida." }
        }
        root.get("createdAt")?.let {
            require(it.isJsonPrimitive && it.asJsonPrimitive.isNumber && it.asString.toLongOrNull() != null) {
                "Data do backup inválida."
            }
        }
    }

    // A carreira inicial ultrapassa o teto legado. O leitor moderno retém apenas
    // um registro JSON por vez, com um limite independente para o documento.
    private const val MAX_CAREER_CHARS = 256_000_000

    fun utf8(input: InputStream): Reader = InputStreamReader(input, Charsets.UTF_8.newDecoder())

    fun validateCareer(input: Reader) {
        readCareer(input) { _, _ -> }
    }

    fun decodeCareer(input: Reader): SaveBackupData {
        val gson = Gson()
        var save: GameSave? = null
        val records = BackupRecordValidator.collections.keys.associateWith { mutableListOf<Any>() }
        val header = readCareer(input) { key, record ->
            if (key == "save") {
                save = gson.fromJson(record, GameSave::class.java)
            } else {
                records.getValue(key).add(gson.fromJson(record, BackupRecordValidator.collections.getValue(key)))
            }
        }.metadata
        // Os tipos são definidos pelo mesmo mapa usado para desserializar cada coleção.
        @Suppress("UNCHECKED_CAST")
        fun <T> list(key: String): List<T> = records.getValue(key) as List<T>
        return SaveBackupData(
            backupVersion = header.get("backupVersion").asInt,
            databaseVersion = header.get("databaseVersion").asInt,
            appVersion = header.get("appVersion")?.asString ?: "1.0",
            createdAt = header.get("createdAt")?.asLong ?: System.currentTimeMillis(),
            save = checkNotNull(save),
            teams = list("teams"), players = list("players"), fixtures = list("fixtures"),
            records = list("records"), transactions = list("transactions"),
            installments = list("installments"), loans = list("loans"),
            legends = list("legends"), offers = list("offers"), orders = list("orders"),
            historicoEvolucao = list("historicoEvolucao")
        )
    }

    fun convertLegacy(input: Reader, output: Writer, convertedAt: Long) {
        val writer = JsonWriter(output)
        writer.beginObject()
        val keys = readCareer(input, writer) { _, _ -> }.keys
        for (key in collections - keys) {
            writer.name(key).beginArray().endArray()
        }
        writer.name("backupVersion").value(1)
        writer.name("databaseVersion").value(SAVE_DATABASE_VERSION)
        writer.name("createdAt").value(convertedAt)
        writer.endObject()
        writer.flush()
    }

    private data class ParsedEnvelope(val metadata: JsonObject, val keys: Set<String>)

    private fun readCareer(
        input: Reader,
        legacyOutput: JsonWriter? = null,
        onRecord: (String, JsonObject) -> Unit
    ): ParsedEnvelope {
        val bounded = object : FilterReader(input) {
            private var count = 0

            override fun read(buffer: CharArray, offset: Int, length: Int): Int {
                val read = super.read(buffer, offset, length)
                if (read > 0) count += read
                require(count <= MAX_CAREER_CHARS) { "O backup excede o limite de 256 milhões de caracteres." }
                return read
            }
        }
        return JsonReader(bounded).use { reader ->
            val validation = BackupRecordValidator.Validation()
            val header = JsonObject()
            val keys = mutableSetOf<String>()
            reader.beginObject()
            while (reader.hasNext()) {
                val key = reader.nextName()
                require(keys.add(key)) { "Campo duplicado: ${reader.path}" }
                val allowedKeys = if (legacyOutput == null) envelopeKeys else legacyKeysWithFinances
                require(key in allowedKeys) { "Campo desconhecido no envelope do backup." }
                legacyOutput?.name(key)
                when (key) {
                    "save" -> {
                        val save = readObject(reader, 1)
                        validation.save(save)
                        onRecord(key, save)
                        if (legacyOutput != null) primitiveAdapter.write(legacyOutput, save)
                    }
                    in collections -> {
                        require(reader.peek() == JsonToken.BEGIN_ARRAY) { "Coleção ausente ou inválida: $key" }
                        reader.beginArray()
                        legacyOutput?.beginArray()
                        var index = 0
                        while (reader.hasNext()) {
                            val record = readObject(reader, 2)
                            validation.record(key, index++, record)
                            onRecord(key, record)
                            if (legacyOutput != null) primitiveAdapter.write(legacyOutput, record)
                        }
                        reader.endArray()
                        legacyOutput?.endArray()
                    }
                    else -> header.add(key, readValue(reader, 1))
                }
            }
            reader.endObject()
            require(reader.peek() == JsonToken.END_DOCUMENT) { "Conteúdo extra no backup." }
            if (legacyOutput == null) {
                require("save" in keys && keys.containsAll(collections)) { "Save ou coleção ausente no backup." }
                validateHeader(header)
            } else {
                require(keys == legacyKeys || keys == legacyKeysWithFinances) {
                    "O JSON não corresponde a um dos formatos legados documentados."
                }
            }
            validation.finish()
            ParsedEnvelope(header, keys)
        }
    }

    private fun readObject(reader: JsonReader, depth: Int): JsonObject {
        require(reader.peek() == JsonToken.BEGIN_OBJECT) { "Registro inválido: ${reader.path}." }
        return readValue(reader, depth).asJsonObject
    }

    fun validateCollections(root: JsonObject, keys: List<String>) {
        require(root.get("save")?.isJsonObject == true) { "Save ausente ou inválido." }
        for (key in keys) {
            val value = root.get(key)
            require(value != null && value.isJsonArray) { "Coleção ausente ou inválida: $key" }
            require(value.asJsonArray.all { it.isJsonObject }) { "Registro inválido: $key" }
        }
    }

    const val MAX_JSON_CHARS = 32_000_000

    fun parseObject(json: String): JsonObject {
        require(json.length <= MAX_JSON_CHARS) { "O backup excede o limite de 32 milhões de caracteres." }
        return JsonReader(StringReader(json)).use { reader ->
            reader.isLenient = false
            val value = readValue(reader, 0)
            require(reader.peek() == JsonToken.END_DOCUMENT) { "Conteúdo extra no backup." }
            require(value.isJsonObject) { "Backup deve ser um objeto JSON." }
            value.asJsonObject
        }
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
