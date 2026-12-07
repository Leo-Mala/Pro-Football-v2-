package com.example.ui.viewmodel

import com.example.data.Atributos
import com.example.data.Fixture
import com.example.data.GameSave
import com.example.data.HistoricalRecord
import com.example.data.Player
import com.example.data.PlayerLoan
import com.example.data.Team
import com.example.data.TransactionRecord
import com.example.data.TransferInstallment
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import java.lang.reflect.Modifier

internal object LegacyBackupConverter {
    // The serialized entity fields match d3c42f2 and 8e71708. Gson omits nulls.
    private val optionalFields = mapOf(
        GameSave::class.java to setOf(
            "captainPlayerId", "penaltyPlayerId", "freekickPlayerId", "cornerPlayerId",
            "activeNewsTitle", "activeNewsDesc"
        ),
        Team::class.java to setOf("logoUrl", "colorHex"),
        Player::class.java to setOf("imageUrl", "atributosJson", "focoTreino"),
        Fixture::class.java to setOf(
            "homeScore", "awayScore", "homePenalties", "awayPenalties", "matchEventsJson"
        ),
        PlayerLoan::class.java to setOf("buyoutOptionPrice")
    )

    private val collections = linkedMapOf(
        "teams" to Team::class.java,
        "players" to Player::class.java,
        "fixtures" to Fixture::class.java,
        "records" to HistoricalRecord::class.java,
        "transactions" to TransactionRecord::class.java,
        "installments" to TransferInstallment::class.java,
        "loans" to PlayerLoan::class.java
    )
    private val fields = (collections.values + listOf(GameSave::class.java, Atributos::class.java))
        .associateWith { type ->
            type.declaredFields.filterNot {
                it.isSynthetic || Modifier.isStatic(it.modifiers) || Modifier.isTransient(it.modifiers)
            }.associate { it.name to it.type }
        }

    fun convert(json: String, convertedAt: Long): JsonObject {
        val root = BackupJsonValidator.parseObject(json)
        val exportedCollections = when (root.keySet()) {
            collections.keys.take(5).toSet() + "save" -> collections.keys.take(5)
            collections.keys + "save" -> collections.keys.toList()
            else -> throw IllegalArgumentException("O JSON não corresponde a um dos formatos legados documentados.")
        }
        BackupJsonValidator.validateCollections(root, exportedCollections)
        val save = root.getAsJsonObject("save")
        validateFields(save, GameSave::class.java, "save")
        require(save.id() == 1L) { "Identificador inválido em save." }

        for (key in exportedCollections) {
            val ids = mutableSetOf<Long>()
            root.getAsJsonArray(key).forEachIndexed { index, element ->
                val record = element.asJsonObject
                validateFields(record, collections.getValue(key), "$key[$index]")
                require(record.id() > 0L && ids.add(record.id())) {
                    "Identificador ausente ou duplicado em $key[$index]."
                }
            }
        }
        val teams = root.getAsJsonArray("teams").map { it.asJsonObject.id() }.toSet()
        require(save.get("playerTeamId").asLong in teams) { "Clube do save não consta no backup." }
        require(!root.getAsJsonArray("players").isEmpty) { "Backup sem jogadores." }
        require(save.get("currentWeek").asInt >= 1 && save.get("currentSeason").asInt >= 2000) {
            "Semana ou temporada inválida."
        }
        for (element in root.getAsJsonArray("players")) {
            val player = element.asJsonObject
            val teamId = player.get("teamId").asLong
            require(teamId == 0L || teamId in teams) { "Clube de jogador não consta no backup." }
            require(player.get("force").asInt in 1..99 && player.get("contractDurationWeeks").asInt >= 0) {
                "Força ou duração de contrato inválida."
            }
        }
        for (element in root.getAsJsonArray("fixtures")) {
            val fixture = element.asJsonObject
            require(fixture.get("homeTeamId").asLong in teams && fixture.get("awayTeamId").asLong in teams) {
                "Clube de partida não consta no backup."
            }
        }

        validateFinanceClubs(root.getAsJsonArray("installments"), "buyerTeamId", "sellerTeamId", teams)
        validateFinanceClubs(root.getAsJsonArray("loans"), "borrowerTeamId", "ownerTeamId", teams)

        // These arrays describe the converted output. The source Room version is unknown.
        for (key in BackupJsonValidator.collections - exportedCollections.toSet()) {
            root.add(key, JsonArray())
        }
        root.addProperty("backupVersion", 1)
        root.addProperty("databaseVersion", 17)
        root.addProperty("createdAt", convertedAt)
        return root
    }

    private fun validateFinanceClubs(
        records: JsonArray?,
        destinationField: String,
        sourceField: String,
        teams: Set<Long>
    ) {
        records?.forEach { element ->
            val record = element.asJsonObject
            val source = record.get(sourceField).asLong
            // The historical transfer paths could use a free agent as the source.
            require(record.get(destinationField).asLong in teams && (source == 0L || source in teams)) {
                "Clube de parcela ou empréstimo não consta no backup."
            }
        }
    }

    private fun JsonObject.id(): Long = get("id").asLong

    private fun validateFields(record: JsonObject, type: Class<*>, path: String) {
        val expectedFields = fields.getValue(type)
        require(expectedFields.keys.containsAll(record.keySet())) { "Campo desconhecido em $path." }
        for ((name, fieldType) in expectedFields) {
            val value = record.get(name)
            if (value == null || value.isJsonNull) {
                require(name in optionalFields[type].orEmpty()) { "Campo obrigatório ausente em $path.$name." }
                continue
            }
            if (fieldType == Atributos::class.java) {
                require(value.isJsonObject) { "Objeto inválido em $path.$name." }
                validateFields(value.asJsonObject, fieldType, "$path.$name")
                continue
            }
            require(value.isJsonPrimitive) { "Valor inválido em $path.$name." }
            val primitive = value.asJsonPrimitive
            val valid = when (fieldType) {
                String::class.java -> primitive.isString
                Boolean::class.javaPrimitiveType -> primitive.isBoolean
                Int::class.javaPrimitiveType, Int::class.javaObjectType ->
                    primitive.isNumber && primitive.asString.toIntOrNull() != null
                Long::class.javaPrimitiveType, Long::class.javaObjectType ->
                    primitive.isNumber && primitive.asString.toLongOrNull() != null
                Double::class.javaPrimitiveType ->
                    primitive.isNumber && primitive.asString.toDoubleOrNull()?.isFinite() == true
                else -> false
            }
            require(valid) { "Tipo ou valor inválido em $path.$name." }
        }
    }
}
