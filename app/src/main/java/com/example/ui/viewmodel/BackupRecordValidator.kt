package com.example.ui.viewmodel

import com.example.data.Atributos
import com.example.data.ClubLegend
import com.example.data.CoachOffer
import com.example.data.Fixture
import com.example.data.GameSave
import com.example.data.HistoricalRecord
import com.example.data.HistoricoEvolucao
import com.example.data.Player
import com.example.data.PlayerLoan
import com.example.data.SuperMundialSystem
import com.example.data.Team
import com.example.data.TransactionRecord
import com.example.data.TransferInstallment
import com.example.data.TransferOrder
import com.google.gson.JsonObject
import java.lang.reflect.Modifier

internal object BackupRecordValidator {
    // Gson omite os campos nulos nos exportadores documentados.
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

    val collections = mapOf(
        "teams" to Team::class.java,
        "players" to Player::class.java,
        "fixtures" to Fixture::class.java,
        "records" to HistoricalRecord::class.java,
        "transactions" to TransactionRecord::class.java,
        "installments" to TransferInstallment::class.java,
        "loans" to PlayerLoan::class.java,
        "legends" to ClubLegend::class.java,
        "offers" to CoachOffer::class.java,
        "orders" to TransferOrder::class.java,
        "historicoEvolucao" to HistoricoEvolucao::class.java
    )
    private val fields = (collections.values + listOf(GameSave::class.java, Atributos::class.java))
        .associateWith { type ->
            type.declaredFields.filterNot {
                it.isSynthetic || Modifier.isStatic(it.modifiers) || Modifier.isTransient(it.modifiers)
            }.associate { it.name to it.type }
        }

    fun validate(root: JsonObject, keys: List<String>) {
        val validation = Validation()
        validation.save(root.getAsJsonObject("save"))
        for (key in keys) {
            root.getAsJsonArray(key).forEachIndexed { index, element ->
                validation.record(key, index, element.asJsonObject)
            }
        }
        validation.finish()
    }

    private val installmentStatuses = setOf("ACTIVE", "COMPLETED", "DEFAULTED")
    private val loanStatuses = setOf("ACTIVE", "COMPLETED", "BOUGHT_OUT")

    class Validation {
        private val ids = collections.keys.associateWith { mutableSetOf<Long>() }
        private val referencedTeams = mutableSetOf<Long>()
        private val activeLoanPlayers = mutableSetOf<Long>()

        fun save(save: JsonObject) {
            validateFields(save, GameSave::class.java, "save")
            require(save.id() == 1L) { "Identificador inválido em save." }
            require(save.get("currentWeek").asInt >= 1 && save.get("currentSeason").asInt >= 2000) {
                "Semana ou temporada inválida."
            }
            require(save.get("stadiumCapacity").asInt > 0 && save.get("ticketPrice").asDouble in 0.0..300.0) {
                "Capacidade de estádio ou preço de ingresso inválido."
            }
            referencedTeams.add(save.get("playerTeamId").asLong)
        }

        fun record(key: String, index: Int, record: JsonObject) {
            validateFields(record, collections.getValue(key), "$key[$index]")
            require(record.id() > 0L && ids.getValue(key).add(record.id())) {
                "Identificador ausente ou duplicado em $key[$index]."
            }
            when (key) {
                "players" -> {
                    reference(record, "teamId", allowZero = true)
                    require(record.get("force").asInt in 1..99 && record.get("contractDurationWeeks").asInt >= 0) {
                        "Força ou duração de contrato inválida."
                    }
                }
                "fixtures" -> {
                    val season = record.get("season").asInt
                    val competition = record.get("competitionType").asString
                    for (field in listOf("homeTeamId", "awayTeamId")) {
                        val id = record.get(field).asLong
                        if (SuperMundialSystem.virtualParticipantForFixture(season, competition, id) == null) {
                            referencedTeams.add(id)
                        }
                    }
                }
                "installments" -> {
                    reference(record, "buyerTeamId")
                    reference(record, "sellerTeamId", allowZero = true)
                    validateInstallment(record, "$key[$index]")
                }
                "loans" -> {
                    reference(record, "borrowerTeamId")
                    reference(record, "ownerTeamId", allowZero = true)
                    validateLoan(record, "$key[$index]")
                    if (record.get("status").asString == "ACTIVE") {
                        require(activeLoanPlayers.add(record.get("playerId").asLong)) {
                            "Mais de um empréstimo ativo para o mesmo jogador em $key[$index]."
                        }
                    }
                }
                "legends", "offers" -> reference(record, "teamId")
            }
        }

        fun finish() {
            val players = ids.getValue("players")
            require(players.isNotEmpty()) { "Backup sem jogadores." }
            require(players.containsAll(activeLoanPlayers)) {
                "Jogador de empréstimo ativo não consta no backup."
            }
            require(ids.getValue("teams").containsAll(referencedTeams)) {
                "Clube referenciado não consta no backup."
            }
        }

        private fun reference(record: JsonObject, field: String, allowZero: Boolean = false) {
            val id = record.get(field).asLong
            if (id != 0L || !allowZero) referencedTeams.add(id)
        }
    }

    private fun validateInstallment(record: JsonObject, path: String) {
        val total = record.get("totalAmount").asLong
        val downPayment = record.get("downPayment").asLong
        val amount = record.get("installmentAmount").asLong
        val count = record.get("totalInstallments").asInt
        val remaining = record.get("remainingInstallments").asInt
        val status = record.get("status").asString
        require(total > 0 && downPayment in 0..total && amount in 1..total) {
            "Valor de transferência ou parcela inválido em $path."
        }
        require(count > 0 && remaining in 0..count &&
            record.get("season").asInt >= 2000 && record.get("nextDueWeek").asInt >= 1
        ) { "Prazo de parcelamento inválido em $path." }
        require(status in installmentStatuses && (status != "ACTIVE" || remaining > 0)) {
            "Estado de parcelamento inválido em $path."
        }
    }

    private fun validateLoan(record: JsonObject, path: String) {
        val duration = record.get("durationWeeks").asInt
        val remaining = record.get("remainingWeeks").asInt
        val status = record.get("status").asString
        val buyout = record.get("buyoutOptionPrice")?.takeUnless { it.isJsonNull }?.asLong
        require(record.get("weeklyFee").asLong >= 0 && (buyout == null || buyout >= 0)) {
            "Valor de empréstimo inválido em $path."
        }
        require(duration > 0 && remaining in 0..duration &&
            record.get("startSeason").asInt >= 2000 && record.get("startWeek").asInt >= 1
        ) { "Prazo de empréstimo inválido em $path." }
        require(status in loanStatuses && (status != "ACTIVE" || remaining > 0)) {
            "Estado de empréstimo inválido em $path."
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
